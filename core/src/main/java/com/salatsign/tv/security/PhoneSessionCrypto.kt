// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.security

import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Standard JCA (API 26+) application-layer ephemeral ECDH (P-256) + HKDF-SHA256 + AES-256-GCM
 * cryptography for the TV-hosted Phone Controller over local LAN HTTPS.
 *
 * Mirrors standard browser Web Crypto API (`window.crypto.subtle`) in
 * `app-salatsign/src/main/assets/phone_controller/crypto.js` with zero custom cryptographic primitives:
 * - Ephemeral ECDH on NIST P-256 (`secp256r1`) with SPKI DER public keys
 * - Length-prefixed handshake transcript signed with the TV's persistent ECDSA P-256 identity key
 * - Transcript-bound HKDF-SHA256 key derivation with strict key separation (`reqEncKey`, `respEncKey`, `sigMacKey`)
 * - Native AES-256-GCM AEAD (12-byte random IV, 128-bit auth tag appended to ciphertext)
 */
object PhoneSessionCrypto {

    const val KEY_BYTES: Int = 32
    const val IV_BYTES: Int = 12
    const val GCM_TAG_BITS: Int = 128
    const val PROTOCOL_VERSION: Int = 2

    private const val CURVE: String = "secp256r1"
    private const val AES_GCM: String = "AES/GCM/NoPadding"
    private val secureRandom = SecureRandom()

    data class EcKeyPair(
        val keyPair: KeyPair,
        val publicKeySpkiBase64: String
    ) {
        val privateKey: PrivateKey get() = keyPair.private
    }

    data class HandshakeKeys(
        val reqEncKey: ByteArray,
        val respEncKey: ByteArray
    )

    data class SessionKeys(
        val reqEncKey: ByteArray,
        val respEncKey: ByteArray,
        val sigMacKey: ByteArray
    )

    data class SealedEnvelope(
        val ivBase64: String,
        val ciphertextBase64: String
    )

    fun randomBytes(length: Int): ByteArray {
        val out = ByteArray(length)
        secureRandom.nextBytes(out)
        return out
    }

    fun randomHex(byteLength: Int): String = PinHasher.bytesToHex(randomBytes(byteLength))

    fun generateKeyPair(): EcKeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec(CURVE), secureRandom)
        val kp = kpg.generateKeyPair()
        val pubB64 = Base64.getEncoder().encodeToString(kp.public.encoded)
        return EcKeyPair(keyPair = kp, publicKeySpkiBase64 = pubB64)
    }

    /**
     * Computes an ephemeral ECDH (P-256) shared secret against a DER SPKI-encoded peer public key.
     */
    fun computeSharedSecret(privateKey: PrivateKey, peerPublicKeySpkiBytes: ByteArray): ByteArray {
        val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(peerPublicKeySpkiBytes))
        val ecPub = pub as? ECPublicKey ?: throw IllegalArgumentException("Peer key is not an EC public key")
        require(ecPub.params.curve.field.fieldSize == 256) { "Peer EC key must use P-256" }
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(privateKey)
        ka.doPhase(ecPub, true)
        val shared = ka.generateSecret()
        var acc = 0
        for (b in shared) {
            acc = acc or (b.toInt() and 0xFF)
        }
        require(acc != 0) { "Degenerate ECDH shared secret rejected" }
        return shared
    }

    fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

    fun sha256Hex(data: ByteArray): String = PinHasher.bytesToHex(sha256(data))

    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    fun hmacSha256Hex(key: ByteArray, data: ByteArray): String = PinHasher.bytesToHex(hmacSha256(key, data))

    fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: String): ByteArray {
        return PeerJoinCrypto.hkdfSha256(
            ikm = ikm,
            salt = salt,
            info = info.toByteArray(StandardCharsets.UTF_8),
            lengthBytes = KEY_BYTES
        )
    }

    /**
     * Length-prefixed canonical framing to eliminate delimiter ambiguity across transcript & proof fields.
     */
    fun frameFields(domain: String, vararg fields: String): ByteArray {
        val sb = StringBuilder(domain)
        for (field in fields) {
            val utf8Len = field.toByteArray(StandardCharsets.UTF_8).size
            sb.append('|').append(utf8Len).append(':').append(field)
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    /**
     * Canonical length-prefixed handshake transcript signed by the TV's persistent EC P-256 identity key
     * and mixed into handshake HKDF key derivation.
     */
    fun buildHandshakeTranscript(
        challengeId: String,
        clientPublicKeyBase64: String,
        clientNonceHex: String,
        serverPublicKeyBase64: String,
        serverNonceHex: String,
        identityPublicKeyBase64: String
    ): ByteArray {
        return frameFields(
            "salatsign-hs-v3",
            challengeId,
            clientPublicKeyBase64,
            clientNonceHex,
            serverPublicKeyBase64,
            serverNonceHex,
            identityPublicKeyBase64
        )
    }

    /**
     * Derives directional AES-256-GCM handshake keys bound to the full handshake transcript hash.
     */
    fun deriveHandshakeKeys(
        sharedSecret: ByteArray,
        transcriptBytes: ByteArray
    ): HandshakeKeys {
        val salt = sha256(transcriptBytes)
        return HandshakeKeys(
            reqEncKey = hkdfSha256(sharedSecret, salt, "salatsign-phone-hs-v3-req-enc"),
            respEncKey = hkdfSha256(sharedSecret, salt, "salatsign-phone-hs-v3-resp-enc")
        )
    }

    /**
     * Derives strictly separated session keys for request encryption, response encryption,
     * and request header HMAC signing (`sigMacKey`), so the master `sessionKey` is never used directly.
     */
    fun deriveSessionKeys(sessionKey: ByteArray, sessionId: String): SessionKeys {
        val salt = sha256("salatsign-phone-sess-salt-v2:$sessionId".toByteArray(StandardCharsets.UTF_8))
        return SessionKeys(
            reqEncKey = hkdfSha256(sessionKey, salt, "salatsign-phone-sess-v2-req-enc"),
            respEncKey = hkdfSha256(sessionKey, salt, "salatsign-phone-sess-v2-resp-enc"),
            sigMacKey = hkdfSha256(sessionKey, salt, "salatsign-phone-sess-v2-req-sig")
        )
    }

    fun computeRequestSignature(
        sigMacKey: ByteArray,
        method: String,
        pathWithQuery: String,
        timestampMillis: String,
        nonceHex: String,
        bodySha256Hex: String
    ): String {
        val canonical = frameFields(
            "salatsign-req-v2",
            method,
            pathWithQuery,
            timestampMillis,
            nonceHex,
            bodySha256Hex
        )
        return hmacSha256Hex(sigMacKey, canonical)
    }

    /**
     * Signs [transcript] with the TV's persistent EC P-256 identity private key and returns
     * a Base64-encoded 64-byte IEEE P1363 `(r || s)` signature compatible with Web Crypto ECDSA.
     */
    fun signHandshakeTranscript(identityPrivateKeyBase64: String, transcript: ByteArray): String {
        val privBytes = Base64.getDecoder().decode(identityPrivateKeyBase64.trim())
        val privKey = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(privBytes))
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(privKey, secureRandom)
        sig.update(transcript)
        val der = sig.sign()
        val p1363 = ecdsaDerToP1363(der)
        return Base64.getEncoder().encodeToString(p1363)
    }

    /**
     * Verifies a Base64-encoded 64-byte IEEE P1363 `(r || s)` ECDSA P-256 signature over [transcript].
     */
    fun verifyHandshakeTranscript(
        identityPublicKeyBase64: String,
        transcript: ByteArray,
        signatureP1363Base64: String
    ): Boolean {
        return runCatching {
            val pubBytes = Base64.getDecoder().decode(identityPublicKeyBase64.trim())
            val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
            val p1363 = Base64.getDecoder().decode(signatureP1363Base64.trim())
            if (p1363.size != 64) return false
            val der = ecdsaP1363ToDer(p1363)
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(pubKey)
            sig.update(transcript)
            sig.verify(der)
        }.getOrDefault(false)
    }

    /**
     * Out-of-band pairing code proof binding the 6-digit code shown on the TV screen to the exact
     * handshake keys (`challengeId`, `clientPub`, `serverPub`, `identityPub`). Verified server-side
     * against the active code so the raw 6-digit code never needs to be sent in the request payload.
     */
    fun computePairCodeProof(
        normalizedCode: String,
        challengeId: String,
        clientPublicKeyBase64: String,
        serverPublicKeyBase64: String,
        identityPublicKeyBase64: String
    ): String {
        val msg = frameFields(
            "pair-v3",
            challengeId,
            clientPublicKeyBase64,
            serverPublicKeyBase64,
            identityPublicKeyBase64
        )
        return hmacSha256Hex(
            key = normalizedCode.toByteArray(StandardCharsets.UTF_8),
            data = msg
        )
    }

    /**
     * Encrypts [plaintext] using AES-256-GCM with [aad] bound as Additional Authenticated Data.
     * The 128-bit GCM authentication tag is appended to the ciphertext (standard JCA & Web Crypto layout).
     */
    fun seal(
        encKey: ByteArray,
        aad: String,
        plaintext: ByteArray,
        ivOverride: ByteArray? = null
    ): SealedEnvelope {
        require(encKey.size == KEY_BYTES) { "AES-256-GCM key must be $KEY_BYTES bytes" }
        val iv = ivOverride ?: randomBytes(IV_BYTES)
        require(iv.size == IV_BYTES) { "IV must be $IV_BYTES bytes" }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
        val ciphertextWithTag = cipher.doFinal(plaintext)
        val b64 = Base64.getEncoder()
        return SealedEnvelope(
            ivBase64 = b64.encodeToString(iv),
            ciphertextBase64 = b64.encodeToString(ciphertextWithTag)
        )
    }

    /**
     * Decrypts and authenticates an AES-256-GCM envelope with [aad].
     */
    fun open(
        encKey: ByteArray,
        aad: String,
        ivBase64: String,
        ciphertextBase64: String
    ): ByteArray {
        require(encKey.size == KEY_BYTES) { "AES-256-GCM key must be $KEY_BYTES bytes" }
        val decoder = Base64.getDecoder()
        val iv = decoder.decode(ivBase64)
        val ciphertextWithTag = decoder.decode(ciphertextBase64)
        require(iv.size == IV_BYTES) { "Invalid IV length" }
        require(ciphertextWithTag.size >= GCM_TAG_BITS / 8) { "Ciphertext shorter than GCM tag" }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(encKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
        return try {
            cipher.doFinal(ciphertextWithTag)
        } catch (e: Exception) {
            throw IllegalArgumentException("Envelope authentication failed", e)
        }
    }

    private fun ecdsaDerToP1363(der: ByteArray): ByteArray {
        require(der.size >= 8 && der[0] == 0x30.toByte()) { "Invalid ECDSA DER signature" }
        var offset = 2
        if ((der[1].toInt() and 0x80) != 0) {
            offset += (der[1].toInt() and 0x7F)
        }
        require(der[offset] == 0x02.toByte()) { "Invalid DER r tag" }
        val rLen = der[offset + 1].toInt() and 0xFF
        val rStart = offset + 2
        val sTagIdx = rStart + rLen
        require(der[sTagIdx] == 0x02.toByte()) { "Invalid DER s tag" }
        val sLen = der[sTagIdx + 1].toInt() and 0xFF
        val sStart = sTagIdx + 2

        val out = ByteArray(64)
        copyUnsignedIntToFixed32(der, rStart, rLen, out, 0)
        copyUnsignedIntToFixed32(der, sStart, sLen, out, 32)
        return out
    }

    private fun copyUnsignedIntToFixed32(src: ByteArray, start: Int, len: Int, dst: ByteArray, dstOffset: Int) {
        var s = start
        var l = len
        while (l > 0 && src[s] == 0.toByte()) {
            s++
            l--
        }
        require(l <= 32) { "ECDSA integer exceeds 32 bytes" }
        System.arraycopy(src, s, dst, dstOffset + (32 - l), l)
    }

    private fun ecdsaP1363ToDer(p1363: ByteArray): ByteArray {
        val rDer = encodeDerUnsignedInt(p1363.copyOfRange(0, 32))
        val sDer = encodeDerUnsignedInt(p1363.copyOfRange(32, 64))
        val total = rDer.size + sDer.size
        val out = ByteArray(2 + total)
        out[0] = 0x30
        out[1] = total.toByte()
        System.arraycopy(rDer, 0, out, 2, rDer.size)
        System.arraycopy(sDer, 0, out, 2 + rDer.size, sDer.size)
        return out
    }

    private fun encodeDerUnsignedInt(bytes32: ByteArray): ByteArray {
        var start = 0
        while (start < bytes32.size - 1 && bytes32[start] == 0.toByte()) {
            start++
        }
        val needsZeroPad = (bytes32[start].toInt() and 0x80) != 0
        val valLen = (bytes32.size - start) + if (needsZeroPad) 1 else 0
        val out = ByteArray(2 + valLen)
        out[0] = 0x02
        out[1] = valLen.toByte()
        var dst = 2
        if (needsZeroPad) out[dst++] = 0
        System.arraycopy(bytes32, start, out, dst, bytes32.size - start)
        return out
    }
}
