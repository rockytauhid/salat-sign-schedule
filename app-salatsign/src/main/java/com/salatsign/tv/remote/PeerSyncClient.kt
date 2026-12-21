// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.remote

import android.util.Log
import com.salatsign.tv.data.api.ApiErrorResponse
import com.salatsign.tv.data.api.EncryptedPeerSyncEnvelope
import com.salatsign.tv.data.api.PeerDeliveryStatusDto
import com.salatsign.tv.data.api.PeerJoinRequest
import com.salatsign.tv.data.api.PeerJoinResponse
import com.salatsign.tv.data.api.PeerJoinSecretPayload
import com.salatsign.tv.data.api.PeerNoticeMessage
import com.salatsign.tv.data.api.PeerSecretRotatePayload
import com.salatsign.tv.data.api.PeerSecretRotateRequest
import com.salatsign.tv.data.api.PeerSyncAckResponse
import com.salatsign.tv.data.api.PeerSyncPayload
import com.salatsign.tv.data.api.PhoneControllerJson
import com.salatsign.tv.security.PairingManager
import com.salatsign.tv.security.PeerAssetValidator
import com.salatsign.tv.security.PeerHmacAuth
import com.salatsign.tv.security.PeerJoinCrypto
import com.salatsign.tv.security.PeerTvRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/**
 * Pure-JVM HTTP client for HMAC-signed TV-to-TV group sync, ECDH-encrypted join,
 * authenticated asset pull, secret rotation, and Urgent Notice fan-out (Phase 3 + Review 4 H1/H2/H3/M3/L3).
 * Uses java.net.HttpURLConnection (zero extra dependencies, API 26+).
 */
class PeerSyncClient(
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val connectTimeoutMs: Int = 3_500,
    private val readTimeoutMs: Int = 8_000
) {
    companion object {
        private const val TAG = "PeerSyncClient"
        private const val MAX_JSON_RESPONSE_BYTES = 512 * 1024

        /**
         * Review 6 R6-1: Maps a peer's [PeerSyncAckResponse] to [PeerDeliveryStatusDto].
         * An equal-version peer with zero missing assets is treated as delivered & in sync.
         */
        internal fun mapSyncAckToDeliveryStatus(
            peer: PeerTvRecord,
            ack: PeerSyncAckResponse,
            pushedConfigVersion: Long
        ): PeerDeliveryStatusDto {
            val alreadyInSync = ack.configVersion == pushedConfigVersion && ack.missingAssets.isEmpty()
            val st = when {
                ack.missingAssets.isNotEmpty() -> "missing_assets"
                ack.adopted || alreadyInSync -> "delivered"
                else -> "not_adopted"
            }
            val msg = when {
                ack.missingAssets.isNotEmpty() -> "Missing ${ack.missingAssets.size} image(s)"
                st == "not_adopted" -> "Peer at v${ack.configVersion}"
                else -> null
            }
            return PeerDeliveryStatusDto(
                deviceId = peer.deviceId,
                deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                status = st,
                message = msg,
                configVersion = ack.configVersion,
                adopted = ack.adopted || alreadyInSync,
                missingAssets = ack.missingAssets
            )
        }
    }

    /**
     * Review 4 H1: Joins a TV group using an ephemeral ECDH (P-256) key exchange bound to the
     * one-time join code. The group secret is AES-256-GCM encrypted in transit.
     */
    suspend fun joinGroup(
        targetHost: String,
        targetPort: Int,
        joinCode: String,
        selfPeer: PeerTvRecord
    ): Result<PeerJoinSecretPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedCode = PairingManager.normalizeCode(joinCode)
            require(normalizedCode.length == PairingManager.CODE_LENGTH) {
                "Enter the 6-digit code shown on the other TV's Pair Phone screen."
            }
            val clientKeyPair = PeerJoinCrypto.generateEphemeralKeyPair()
            val clientPubB64 = PeerJoinCrypto.encodePublicKey(clientKeyPair)
            // Review 5 R5-2 + Review 6 R6-3: Prove knowledge of join code bound to deviceId, ephemeral key, AND identity key
            val codeProof = PeerJoinCrypto.computeJoinCodeProof(
                normalizedJoinCode = normalizedCode,
                deviceId = selfPeer.deviceId,
                clientPublicKeyBase64 = clientPubB64,
                identityPublicKeyBase64 = selfPeer.publicKeyBase64
            )
            val req = PeerJoinRequest(
                codeProofHex = codeProof,
                deviceId = selfPeer.deviceId,
                deviceName = selfPeer.deviceName,
                roomGroup = selfPeer.roomGroup,
                host = selfPeer.lastKnownHost,
                port = selfPeer.port,
                clientPublicKeyBase64 = clientPubB64,
                identityPublicKeyBase64 = selfPeer.publicKeyBase64
            )
            val body = PhoneControllerJson.encode(req).toByteArray(StandardCharsets.UTF_8)
            val conn = openBootstrapPeerHttpsConnection("https://$targetHost:$targetPort/api/v1/peer/join").apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(body) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val respBytes = stream?.use { readBoundedBytes(it, MAX_JSON_RESPONSE_BYTES) } ?: ByteArray(0)
                val text = respBytes.toString(StandardCharsets.UTF_8)
                if (code !in 200..299) {
                    val friendly = runCatching {
                        PhoneControllerJson.decode<ApiErrorResponse>(text).message
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "The other TV rejected the link request (HTTP $code)."
                    error(friendly)
                }
                val envelope = PhoneControllerJson.decode<PeerJoinResponse>(text)
                val plaintext = PeerJoinCrypto.decryptFromServer(
                    clientKeyPair = clientKeyPair,
                    serverPublicKeyBase64 = envelope.serverPublicKeyBase64,
                    ivBase64 = envelope.ivBase64,
                    ciphertextBase64 = envelope.ciphertextBase64,
                    normalizedJoinCode = normalizedCode
                )
                PhoneControllerJson.decode<PeerJoinSecretPayload>(plaintext.toString(StandardCharsets.UTF_8))
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Review 4 H2: Verifies that a candidate mDNS host:port actually holds the group secret
     * and matches [expectedPeerId] via a signed challenge/response before updating peer routing.
     */
    suspend fun verifyPeerAddress(
        expectedPeerId: String,
        candidateHost: String,
        candidatePort: Int,
        groupSecretHex: String,
        selfDeviceId: String,
        expectedPeerPublicKeyBase64: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (groupSecretHex.isBlank() || expectedPeerId.isBlank() || candidateHost.isBlank() || expectedPeerPublicKeyBase64.isBlank()) {
            return@withContext false
        }
        runCatching {
            val path = "/api/v1/peer/ping"
            val ts = nowMillisProvider()
            val nonce = PeerHmacAuth.generateNonce()
            val sig = PeerHmacAuth.computeSignature(
                groupSecretHex = groupSecretHex,
                method = "GET",
                path = path,
                peerId = selfDeviceId,
                targetDeviceId = expectedPeerId,
                timestampMillis = ts,
                nonce = nonce,
                body = ByteArray(0)
            )
            val conn = openPinnedPeerHttpsConnection(
                urlString = "https://$candidateHost:$candidatePort$path",
                requiredPeerPublicKeyBase64 = expectedPeerPublicKeyBase64
            ).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty(PeerHmacAuth.HEADER_PEER_ID, selfDeviceId)
                setRequestProperty(PeerHmacAuth.HEADER_TARGET_ID, expectedPeerId)
                setRequestProperty(PeerHmacAuth.HEADER_TIMESTAMP, ts.toString())
                setRequestProperty(PeerHmacAuth.HEADER_NONCE, nonce)
                setRequestProperty(PeerHmacAuth.HEADER_SIGNATURE, sig)
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) return@runCatching false
                val respBytes = conn.inputStream.use { readBoundedBytes(it, MAX_JSON_RESPONSE_BYTES) } ?: return@runCatching false
                verifySignedResponse(conn, groupSecretHex, expectedPeerId, nonce, respBytes)
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
    }

    suspend fun pushConfigToPeers(
        peers: List<PeerTvRecord>,
        payload: PeerSyncPayload,
        groupSecretHex: String,
        selfDeviceId: String
    ): List<PeerDeliveryStatusDto> = coroutineScope {
        if (groupSecretHex.isBlank() || peers.isEmpty()) return@coroutineScope emptyList()
        val plainBytes = PhoneControllerJson.encode(payload).toByteArray(StandardCharsets.UTF_8)
        val (ivBase64, ctBase64) = PeerJoinCrypto.encryptGroupPayload(plainBytes, groupSecretHex)
        val body = PhoneControllerJson.encode(
            EncryptedPeerSyncEnvelope(encrypted = true, ivBase64 = ivBase64, ciphertextBase64 = ctBase64)
        ).toByteArray(StandardCharsets.UTF_8)
        peers.map { peer ->
            async(Dispatchers.IO) {
                sendSignedPost(
                    peer = peer,
                    path = "/api/v1/peer/sync",
                    body = body,
                    groupSecretHex = groupSecretHex,
                    selfDeviceId = selfDeviceId,
                    pushedConfigVersion = payload.configVersion
                )
            }
        }.awaitAll()
    }

    suspend fun pushNoticeToPeers(
        peers: List<PeerTvRecord>,
        notice: PeerNoticeMessage,
        groupSecretHex: String,
        selfDeviceId: String
    ): List<PeerDeliveryStatusDto> = coroutineScope {
        if (groupSecretHex.isBlank() || peers.isEmpty()) return@coroutineScope emptyList()
        val body = PhoneControllerJson.encode(notice).toByteArray(StandardCharsets.UTF_8)
        peers.map { peer ->
            async(Dispatchers.IO) {
                sendSignedPost(peer, "/api/v1/peer/notice", body, groupSecretHex, selfDeviceId)
            }
        }.awaitAll()
    }

    /**
     * Review 5 R5-1: ECIES-encrypts the rotated group secret individually to each remaining peer's
     * long-term EC public key so neither LAN sniffers nor a removed TV can decrypt the new secret.
     */
    suspend fun rotateSecretOnPeers(
        peers: List<PeerTvRecord>,
        payload: PeerSecretRotatePayload,
        oldGroupSecretHex: String,
        selfDeviceId: String
    ): List<PeerDeliveryStatusDto> = coroutineScope {
        if (oldGroupSecretHex.isBlank() || peers.isEmpty()) return@coroutineScope emptyList()
        val plaintext = PhoneControllerJson.encode(payload).toByteArray(StandardCharsets.UTF_8)
        peers.map { peer ->
            async(Dispatchers.IO) {
                if (peer.publicKeyBase64.isBlank()) {
                    PeerDeliveryStatusDto(
                        deviceId = peer.deviceId,
                        deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                        status = "failed",
                        message = "Peer missing EC key — re-join required"
                    )
                } else {
                    val env = runCatching {
                        PeerJoinCrypto.encryptForRecipientPublicKey(
                            recipientPublicKeyBase64 = peer.publicKeyBase64,
                            recipientDeviceId = peer.deviceId,
                            plaintextUtf8 = plaintext
                        )
                    }.getOrElse { err ->
                        return@async PeerDeliveryStatusDto(
                            deviceId = peer.deviceId,
                            deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                            status = "failed",
                            message = "ECIES encrypt failed: ${err.message}"
                        )
                    }
                    val req = PeerSecretRotateRequest(
                        ephemeralPublicKeyBase64 = env.serverPublicKeyBase64,
                        ivBase64 = env.ivBase64,
                        ciphertextBase64 = env.ciphertextBase64
                    )
                    val body = PhoneControllerJson.encode(req).toByteArray(StandardCharsets.UTF_8)
                    sendSignedPost(peer, "/api/v1/peer/rotate", body, oldGroupSecretHex, selfDeviceId)
                }
            }
        }.awaitAll()
    }

    /**
     * Review 5 R5-5: Best-effort signed notification to peers before a TV leaves the group locally.
     */
    suspend fun notifyLeaveToPeers(
        peers: List<PeerTvRecord>,
        groupSecretHex: String,
        selfDeviceId: String
    ): List<PeerDeliveryStatusDto> = coroutineScope {
        if (groupSecretHex.isBlank() || peers.isEmpty()) return@coroutineScope emptyList()
        val body = "{}".toByteArray(StandardCharsets.UTF_8)
        peers.map { peer ->
            async(Dispatchers.IO) {
                sendSignedPost(peer, "/api/v1/peer/leave", body, groupSecretHex, selfDeviceId)
            }
        }.awaitAll()
    }

    suspend fun pullConfigFromPeer(
        peer: PeerTvRecord,
        groupSecretHex: String,
        selfDeviceId: String
    ): Result<PeerSyncPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val path = "/api/v1/peer/sync"
            val ts = nowMillisProvider()
            val nonce = PeerHmacAuth.generateNonce()
            val sig = PeerHmacAuth.computeSignature(
                groupSecretHex = groupSecretHex,
                method = "GET",
                path = path,
                peerId = selfDeviceId,
                targetDeviceId = peer.deviceId,
                timestampMillis = ts,
                nonce = nonce,
                body = ByteArray(0)
            )
            val conn = openPinnedPeerHttpsConnection(
                urlString = "https://${peer.lastKnownHost}:${peer.port}$path",
                requiredPeerPublicKeyBase64 = peer.publicKeyBase64
            ).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty(PeerHmacAuth.HEADER_PEER_ID, selfDeviceId)
                setRequestProperty(PeerHmacAuth.HEADER_TARGET_ID, peer.deviceId)
                setRequestProperty(PeerHmacAuth.HEADER_TIMESTAMP, ts.toString())
                setRequestProperty(PeerHmacAuth.HEADER_NONCE, nonce)
                setRequestProperty(PeerHmacAuth.HEADER_SIGNATURE, sig)
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val respBytes = stream?.use { readBoundedBytes(it, MAX_JSON_RESPONSE_BYTES) }
                    ?: error("Response exceeded size limit")
                if (code !in 200..299) error("HTTP $code")
                // Review 4 H2: Authenticate peer response before adopting config
                if (!verifySignedResponse(conn, groupSecretHex, peer.deviceId, nonce, respBytes)) {
                    error("Unauthenticated or tampered peer response from ${peer.deviceId}")
                }
                val rawResp = respBytes.toString(StandardCharsets.UTF_8)
                val env = PhoneControllerJson.decode<EncryptedPeerSyncEnvelope>(rawResp)
                if (!env.encrypted || env.ivBase64.isBlank() || env.ciphertextBase64.isBlank()) {
                    error("Peer returned unencrypted sync payload (encryption_required); update all TVs in the group.")
                }
                val plain = PeerJoinCrypto.decryptGroupPayload(env.ivBase64, env.ciphertextBase64, groupSecretHex)
                PhoneControllerJson.decode<PeerSyncPayload>(plain.toString(StandardCharsets.UTF_8))
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Review 4 H2 & H3: Downloads an asset only from an authenticated known [peer] with strict filename
     * validation, hard 10 MB size cap, response HMAC verification, and optional SHA-256 verification.
     */
    suspend fun downloadPeerAsset(
        peer: PeerTvRecord,
        kind: String, // "slide" or "logo"
        fileName: String,
        groupSecretHex: String,
        selfDeviceId: String,
        expectedSha256: String? = null
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (!PeerAssetValidator.isSafeFileName(fileName)) return@withContext null
        if (kind != "slide" && kind != "logo") return@withContext null
        runCatching {
            val path = "/api/v1/peer/asset/$kind/$fileName"
            val ts = nowMillisProvider()
            val nonce = PeerHmacAuth.generateNonce()
            val sig = PeerHmacAuth.computeSignature(
                groupSecretHex = groupSecretHex,
                method = "GET",
                path = path,
                peerId = selfDeviceId,
                targetDeviceId = peer.deviceId,
                timestampMillis = ts,
                nonce = nonce,
                body = ByteArray(0)
            )
            val conn = openPinnedPeerHttpsConnection(
                urlString = "https://${peer.lastKnownHost}:${peer.port}$path",
                requiredPeerPublicKeyBase64 = peer.publicKeyBase64
            ).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = 15_000
                setRequestProperty(PeerHmacAuth.HEADER_PEER_ID, selfDeviceId)
                setRequestProperty(PeerHmacAuth.HEADER_TARGET_ID, peer.deviceId)
                setRequestProperty(PeerHmacAuth.HEADER_TIMESTAMP, ts.toString())
                setRequestProperty(PeerHmacAuth.HEADER_NONCE, nonce)
                setRequestProperty(PeerHmacAuth.HEADER_SIGNATURE, sig)
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) return@runCatching null
                val bytes = conn.inputStream.use { readBoundedBytes(it, PeerAssetValidator.MAX_PEER_ASSET_BYTES) }
                    ?: return@runCatching null
                if (!verifySignedResponse(conn, groupSecretHex, peer.deviceId, nonce, bytes)) {
                    Log.w(TAG, "Rejected unauthenticated asset response for $fileName from ${peer.deviceId}")
                    return@runCatching null
                }
                if (!expectedSha256.isNullOrBlank()) {
                    val actualSha = PeerAssetValidator.sha256Hex(bytes)
                    if (!actualSha.equals(expectedSha256.trim(), ignoreCase = true)) {
                        Log.w(TAG, "Rejected asset $fileName: SHA-256 mismatch")
                        return@runCatching null
                    }
                }
                bytes
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun sendSignedPost(
        peer: PeerTvRecord,
        path: String,
        body: ByteArray,
        groupSecretHex: String,
        selfDeviceId: String,
        pushedConfigVersion: Long? = null
    ): PeerDeliveryStatusDto {
        return try {
            val ts = nowMillisProvider()
            val nonce = PeerHmacAuth.generateNonce()
            val sig = PeerHmacAuth.computeSignature(
                groupSecretHex = groupSecretHex,
                method = "POST",
                path = path,
                peerId = selfDeviceId,
                targetDeviceId = peer.deviceId,
                timestampMillis = ts,
                nonce = nonce,
                body = body
            )
            val conn = openPinnedPeerHttpsConnection(
                urlString = "https://${peer.lastKnownHost}:${peer.port}$path",
                requiredPeerPublicKeyBase64 = peer.publicKeyBase64
            ).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty(PeerHmacAuth.HEADER_PEER_ID, selfDeviceId)
                setRequestProperty(PeerHmacAuth.HEADER_TARGET_ID, peer.deviceId)
                setRequestProperty(PeerHmacAuth.HEADER_TIMESTAMP, ts.toString())
                setRequestProperty(PeerHmacAuth.HEADER_NONCE, nonce)
                setRequestProperty(PeerHmacAuth.HEADER_SIGNATURE, sig)
            }
            try {
                conn.outputStream.use { it.write(body) }
                val code = conn.responseCode
                val respBytes = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.use { readBoundedBytes(it, MAX_JSON_RESPONSE_BYTES) } ?: ByteArray(0)
                if (code in 200..299) {
                    if (!verifySignedResponse(conn, groupSecretHex, peer.deviceId, nonce, respBytes)) {
                        PeerDeliveryStatusDto(
                            deviceId = peer.deviceId,
                            deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                            status = "failed",
                            message = "Unauthenticated peer response"
                        )
                    } else if (pushedConfigVersion != null) {
                        // Review 5 R5-3 + Review 6 R6-1: Report actual post-apply adoption and treat
                        // equal-version peers with zero missing assets as delivered & in sync.
                        val ack = runCatching {
                            PhoneControllerJson.decode<PeerSyncAckResponse>(respBytes.toString(StandardCharsets.UTF_8))
                        }.getOrNull()
                        if (ack == null) {
                            PeerDeliveryStatusDto(
                                deviceId = peer.deviceId,
                                deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                                status = "delivered"
                            )
                        } else {
                            mapSyncAckToDeliveryStatus(peer, ack, pushedConfigVersion)
                        }
                    } else {
                        PeerDeliveryStatusDto(
                            deviceId = peer.deviceId,
                            deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                            status = "delivered"
                        )
                    }
                } else {
                    PeerDeliveryStatusDto(
                        deviceId = peer.deviceId,
                        deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                        status = "failed",
                        message = "HTTP $code"
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Peer push to ${peer.lastKnownHost}:${peer.port}$path failed: ${e.message}")
            PeerDeliveryStatusDto(
                deviceId = peer.deviceId,
                deviceName = peer.deviceName.ifBlank { peer.lastKnownHost },
                status = "failed",
                message = e.message ?: "Unreachable"
            )
        }
    }

    internal fun openPinnedPeerHttpsConnection(
        urlString: String,
        requiredPeerPublicKeyBase64: String
    ): HttpURLConnection {
        val cleanKey = requiredPeerPublicKeyBase64.trim()
        if (cleanKey.isEmpty()) {
            throw CertificateException("Pinned peer public key is missing — refusing unpinned TLS connection")
        }
        val expectedPubBytes = runCatching { Base64.getDecoder().decode(cleanKey) }.getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: throw CertificateException("Pinned peer public key is malformed Base64")
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull() ?: throw CertificateException("Missing peer TLS certificate")
                leaf.checkValidity()
                val actualPubBytes = leaf.publicKey.encoded
                if (!MessageDigest.isEqual(expectedPubBytes, actualPubBytes)) {
                    throw CertificateException("Peer TLS certificate public key does not match pinned TV identity")
                }
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustManager), SecureRandom())
        }
        val conn = URL(urlString).openConnection() as HttpsURLConnection
        conn.sslSocketFactory = sslContext.socketFactory
        conn.hostnameVerifier = HostnameVerifier { _, _ -> true }
        return conn
    }

    private fun openBootstrapPeerHttpsConnection(urlString: String): HttpURLConnection {
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull() ?: throw CertificateException("Missing peer TLS certificate")
                leaf.checkValidity()
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustManager), SecureRandom())
        }
        val conn = URL(urlString).openConnection() as HttpsURLConnection
        conn.sslSocketFactory = sslContext.socketFactory
        conn.hostnameVerifier = HostnameVerifier { _, _ -> true }
        return conn
    }

    private fun verifySignedResponse(
        conn: HttpURLConnection,
        groupSecretHex: String,
        expectedResponderDeviceId: String,
        requestNonce: String,
        responseBytes: ByteArray
    ): Boolean {
        val respTs = conn.getHeaderField(PeerHmacAuth.HEADER_RESP_TIMESTAMP)
        val respSig = conn.getHeaderField(PeerHmacAuth.HEADER_RESP_SIGNATURE)
        return PeerHmacAuth.verifyResponse(
            groupSecretHex = groupSecretHex,
            expectedResponderDeviceId = expectedResponderDeviceId,
            requestNonce = requestNonce,
            responseTimestampHeader = respTs,
            responseSignatureHeader = respSig,
            responseBody = responseBytes,
            nowEpochMillis = nowMillisProvider()
        )
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}
