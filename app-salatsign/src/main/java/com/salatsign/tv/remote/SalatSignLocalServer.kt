// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.remote

import android.util.Log
import com.salatsign.tv.data.api.AcceptPeerKeyRequest
import com.salatsign.tv.data.api.ApiConstants
import com.salatsign.tv.data.api.ApiErrorResponse
import com.salatsign.tv.data.api.AuthHandshakeRequest
import com.salatsign.tv.data.api.AuthHandshakeResponse
import com.salatsign.tv.data.api.AuthMeResponse
import com.salatsign.tv.data.api.AuthRequest
import com.salatsign.tv.data.api.AuthResponse
import com.salatsign.tv.data.api.BrowserPeerJoinRequest
import com.salatsign.tv.data.api.BrowserRemovePeerRequest
import com.salatsign.tv.data.api.CityPresetDto
import com.salatsign.tv.data.api.CreateSlideResponse
import com.salatsign.tv.data.api.CreateTemplateSlideRequest
import com.salatsign.tv.data.api.CreateTextSlideRequest
import com.salatsign.tv.data.api.DailySilentPrayerDto
import com.salatsign.tv.data.api.EncryptedAuthEnvelope
import com.salatsign.tv.data.api.EncryptedPeerSyncEnvelope
import com.salatsign.tv.data.api.EncryptedSessionEnvelope
import com.salatsign.tv.data.api.DeleteSlideResponse
import com.salatsign.tv.data.api.FullConfigResponse
import com.salatsign.tv.data.api.FullConfigWriteRequest
import com.salatsign.tv.data.api.LocationPresetsResponse
import com.salatsign.tv.data.api.LogoUploadResponse
import com.salatsign.tv.data.api.LogoutResponse
import com.salatsign.tv.data.api.ManualSilentResponse
import com.salatsign.tv.data.api.ManualSilentStartRequest
import com.salatsign.tv.data.api.PairExchangeRequest
import com.salatsign.tv.data.api.PairExchangeResponse
import com.salatsign.tv.data.api.PairedDeviceDto
import com.salatsign.tv.data.api.PairedDevicesResponse
import com.salatsign.tv.data.api.PatchSlideRequest
import com.salatsign.tv.data.api.PatchSlideResponse
import com.salatsign.tv.data.api.PeerDeliveryStatusDto
import com.salatsign.tv.data.api.PeerHealthDto
import com.salatsign.tv.data.api.PeerJoinRequest
import com.salatsign.tv.data.api.PeerJoinResponse
import com.salatsign.tv.data.api.PeerJoinSecretPayload
import com.salatsign.tv.data.api.PeerKeyMismatchDto
import com.salatsign.tv.data.api.PeerListResponse
import com.salatsign.tv.data.api.PeerNoticeMessage
import com.salatsign.tv.data.api.PeerRotationStatusDto
import com.salatsign.tv.data.api.PeerSecretRotatePayload
import com.salatsign.tv.data.api.PeerSecretRotateRequest
import com.salatsign.tv.data.api.PeerSyncAckResponse
import com.salatsign.tv.data.api.PeerSyncPayload
import com.salatsign.tv.data.api.PeerSyncPushResultResponse
import com.salatsign.tv.data.api.PhoneControllerJson
import com.salatsign.tv.data.api.RenamePairedDeviceRequest
import com.salatsign.tv.data.api.ResumeSessionRequest
import com.salatsign.tv.data.api.SetWebPasswordRequest
import com.salatsign.tv.data.api.SetWebPasswordResponse
import com.salatsign.tv.data.api.SettingsPatchRequest
import com.salatsign.tv.data.api.SettingsResponse
import com.salatsign.tv.data.api.SlideDto
import com.salatsign.tv.data.api.SlideLineDto
import com.salatsign.tv.data.api.SlidesResponse
import com.salatsign.tv.data.api.SlideTemplatesResponse
import com.salatsign.tv.data.api.StatusResponse
import com.salatsign.tv.data.api.UrgentNoticeRequest
import com.salatsign.tv.data.api.UrgentNoticeResponse
import com.salatsign.tv.data.importing.ImageImporter
import com.salatsign.tv.data.importing.ImageTargetType
import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.TemplateSchema
import com.salatsign.tv.data.repository.ContentRepository
import com.salatsign.tv.ui.templates.SlideTemplateRegistry
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.IslamicEventDefinitions
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerSilentConfig
import com.salatsign.tv.data.model.SilentAnchor
import com.salatsign.tv.data.model.SlideFontSize
import com.salatsign.tv.data.model.SlideTextAlign
import com.salatsign.tv.data.model.SlideTextLine
import com.salatsign.tv.data.model.SlideType
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.data.repository.IContentRepository
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.engine.SlideBudget
import com.salatsign.tv.security.GroupSyncConflictResolver
import com.salatsign.tv.security.JoinCodeRedeemResult
import com.salatsign.tv.security.LocalTlsCertGenerator
import com.salatsign.tv.security.PairCodeVerifyResult
import com.salatsign.tv.security.PairRedeemResult
import com.salatsign.tv.security.PairedDeviceRecord
import com.salatsign.tv.security.PairingManager
import com.salatsign.tv.security.PeerAssetValidator
import com.salatsign.tv.security.PeerHmacAuth
import com.salatsign.tv.security.PeerJoinCrypto
import com.salatsign.tv.security.PeerTvRecord
import com.salatsign.tv.security.PhoneSessionCrypto
import com.salatsign.tv.security.PinHasher
import com.salatsign.tv.security.PinVerifyResult
import com.salatsign.tv.security.RemoteRole
import com.salatsign.tv.security.UrgentNoticeRecord
import com.salatsign.tv.ui.mosque.BuiltInSlideRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket

data class HttpRequest(
    val method: String,
    val path: String,
    val queryParams: Map<String, String> = emptyMap(),
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray = ByteArray(0),
    val remoteAddress: String = "127.0.0.1",
    val pathWithQuery: String = path
)

data class HttpResponse(
    val statusCode: Int,
    val statusText: String,
    val contentType: String = "application/json; charset=utf-8",
    val body: ByteArray = ByteArray(0),
    val etag: String? = null,
    val extraHeaders: Map<String, String> = emptyMap()
)

private sealed interface ReadRequestOutcome {
    data class Success(val request: HttpRequest) : ReadRequestOutcome
    data class Error(val response: HttpResponse) : ReadRequestOutcome
    data object Closed : ReadRequestOutcome
}

/**
 * Offline-first local LAN HTTP server for SalatSign remote administration.
 * Uses pure Kotlin + java.net.ServerSocket (zero third-party HTTP dependencies, API 26+)
 * and typed kotlinx.serialization DTOs from :core.
 *
 * Security hardening:
 * - Serialized auth path (Mutex) + per-IP rate limiting + isolated remote PBKDF2 lockout.
 * - Remote login refused while the TV is still on the default 0000 PIN.
 * - Automatic transparent upgrade of legacy 10k PBKDF2 PIN hashes on successful login.
 * - Bounded concurrent connections (global + per-IP), request lines, headers, deadlines, and body sizes.
 * - Host header validation against all active local IPv4s / localhost / .local (mitigates DNS rebinding).
 * - Strict CSP / X-Frame-Options / X-Content-Type-Options / Referrer-Policy headers on all responses.
 * - Optimistic concurrency via ETag / If-Match (412 Precondition Failed) and idempotent slide UUID writes.
 */
class SalatSignLocalServer(
    private val settingsRepository: ISettingsRepository,
    private val contentRepository: IContentRepository,
    private val slideImageImporter: ImageImporter,
    private val logoImageImporter: ImageImporter,
    val port: Int = ApiConstants.DEFAULT_HTTP_PORT,
    private val appVersionName: String = "1.0",
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val allowedHostProvider: () -> Set<String> = {
        buildSet {
            add("127.0.0.1")
            add("localhost")
            add("[::1]")
            addAll(LocalNetworkUtils.getAllLocalIpv4Addresses())
        }
    },
    private val webAssetProvider: () -> ByteArray = defaultJvmWebAssetProvider,
    private val staticAssetProvider: (String) -> ByteArray? = defaultJvmStaticAssetProvider,
    private val maxConcurrentConnections: Int = MAX_CONCURRENT_CONNECTIONS,
    private val maxConnectionsPerIp: Int = MAX_CONNECTIONS_PER_IP,
    private val headerDeadlineMillis: Long = HEADER_DEADLINE_MILLIS,
    private val jsonBodyDeadlineMillis: Long = JSON_BODY_DEADLINE_MILLIS,
    private val uploadBodyDeadlineMillis: Long = UPLOAD_BODY_DEADLINE_MILLIS,
    val pairingManager: PairingManager = PairingManager(nowMillisProvider),
    private val peerHmacAuth: PeerHmacAuth = PeerHmacAuth(nowMillisProvider),
    private val peerSyncClient: PeerSyncClient = PeerSyncClient(nowMillisProvider),
    private val slideImagesDir: File? = null,
    private val logoImagesDir: File? = null,
    private val onDevicePaired: (PairedDeviceRecord) -> Unit = {},
    private val slideTemplatesProvider: () -> List<SlideTemplate> = { SlideTemplateRegistry.all }
) {
    companion object {
        private const val TAG = "SalatSignLocalServer"
        private const val MAX_PRE_AUTH_BODY_BYTES = 2 * 1024 // 2 KB for /api/v1/auth
        private const val MAX_JSON_BODY_BYTES = 256 * 1024 // 256 KB for authenticated JSON
        private const val MAX_UPLOAD_BODY_BYTES = 15 * 1024 * 1024 // 15 MB for image/logo uploads
        private const val MAX_REQUEST_LINE_BYTES = 4096
        private const val MAX_HEADER_LINE_BYTES = 8192
        private const val MAX_HEADERS = 64
        private const val MAX_CONCURRENT_CONNECTIONS = 16
        private const val MAX_CONNECTIONS_PER_IP = 8
        private const val HEADER_DEADLINE_MILLIS = 10_000L
        private const val JSON_BODY_DEADLINE_MILLIS = 30_000L
        private const val UPLOAD_BODY_DEADLINE_MILLIS = 120_000L
        private const val PASSWORD_SESSION_TTL_MILLIS = 7L * 24 * 60 * 60 * 1000L
        private const val HANDSHAKE_TTL_MILLIS = 60_000L
        private const val MAX_PENDING_HANDSHAKES = 32
        private const val MAX_ACTIVE_SESSIONS = 32
        private const val SESSION_TIMESTAMP_SKEW_MILLIS = 5 * 60 * 1000L
        private const val SESSION_NONCE_TTL_MILLIS = 10 * 60 * 1000L
        private const val MAX_SEEN_NONCES_PER_SESSION = 2048
        private const val PAIR_COOKIE_NAME = "salatsign_pair"
        private const val RATE_LIMIT_WINDOW_MILLIS = 60_000L
        private const val RATE_LIMIT_MAX_AUTH_PER_IP = 15
        private const val LOCKOUT_STALE_PRUNE_MILLIS = 60 * 60 * 1000L
        private const val GLOBAL_PIN_LOCKOUT_THRESHOLD = 30
        private const val GLOBAL_PIN_LOCKOUT_MILLIS = 5 * 60 * 1000L
        internal const val MAX_ROTATION_RETRY_ATTEMPTS = 6

        private val defaultJvmWebAssetProvider: () -> ByteArray = {
            val candidates = listOf(
                File("src/main/assets/phone_controller/index.html"),
                File("app-salatsign/src/main/assets/phone_controller/index.html")
            )
            val found = candidates.firstOrNull { it.exists() && it.isFile }
            found?.readBytes()
                ?: "<!DOCTYPE html><html><body>SalatSign Remote</body></html>".toByteArray(StandardCharsets.UTF_8)
        }

        private val defaultJvmStaticAssetProvider: (String) -> ByteArray? = { assetName ->
            val candidates = listOf(
                File("src/main/assets/phone_controller/$assetName"),
                File("app-salatsign/src/main/assets/phone_controller/$assetName")
            )
            candidates.firstOrNull { it.exists() && it.isFile }?.readBytes()
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secureRandom = SecureRandom()
    private val authMutex = Mutex()
    private val autoPushMutex = Mutex()
    private val connectionSemaphore = Semaphore(maxConcurrentConnections)
    private val uploadSemaphore = Semaphore(1)
    private data class PendingHandshake(
        val challengeId: String,
        val keys: PhoneSessionCrypto.HandshakeKeys,
        val clientPublicKeyBase64: String,
        val serverPublicKeyBase64: String,
        val identityPublicKeyBase64: String,
        val expiresAtEpochMillis: Long
    )

    private data class ActiveSession(
        val sessionId: String,
        val sessionKey: ByteArray,
        val sessionKeys: PhoneSessionCrypto.SessionKeys,
        val deviceId: String,
        val authType: String,
        val expiresAtEpochMillis: Long
    )

    private val activeConnectionsByIp = ConcurrentHashMap<String, Int>()
    private val pendingHandshakes = ConcurrentHashMap<String, PendingHandshake>()
    private val activeSessions = ConcurrentHashMap<String, ActiveSession>()
    private val seenNoncesBySession = ConcurrentHashMap<String, ConcurrentHashMap<String, Long>>()
    private val authAttemptsByIp = ConcurrentHashMap<String, MutableList<Long>>()
    private val lastTouchByDeviceId = ConcurrentHashMap<String, Long>()
    private val peerHealthById = ConcurrentHashMap<String, PeerHealthDto>()

    // Review 5 R5-4: Cache slide image SHA-256 by (length, lastModified) to avoid repeated disk hashing
    private val slideSha256Cache = ConcurrentHashMap<String, Triple<Long, Long, String>>()

    // Review 6 R6-4 + Review 7 R7-2: Retry queue & visible status for undelivered ECIES secret rotations
    private data class PendingRotation(
        val peer: PeerTvRecord,
        val payload: PeerSecretRotatePayload,
        val oldGroupSecretHex: String,
        val attempts: Int = 1,
        val updatedAtEpochMillis: Long = 0L
    )
    private val pendingRotationsByPeerId = ConcurrentHashMap<String, PendingRotation>()
    private val rotationGaveUpByPeerId = ConcurrentHashMap<String, PeerRotationStatusDto>()

    // Review 7 R7-1: Track mismatched peer EC keys so a MANAGE admin can explicitly accept a reset TV's new key
    private val pendingKeyMismatchesByPeerId = ConcurrentHashMap<String, PeerKeyMismatchDto>()

    private data class AuthContext(
        val session: ActiveSession,
        val device: PairedDeviceRecord,
        val requestTs: String,
        val requestNonce: String
    ) {
        val role: RemoteRole get() = device.role
        val authType: String get() = session.authType
    }

    // Per-IP isolated remote lockout state (with a high global ceiling) so a single LAN device
    // guessing PINs cannot lock out the TV's own Settings PIN dialog or another admin's phone (P2-1).
    private data class RemotePinLockoutState(
        val failedAttempts: Int = 0,
        val lockedUntilEpochMillis: Long = 0L,
        val lastAttemptEpochMillis: Long = 0L
    )
    private val remoteLockoutByIp = ConcurrentHashMap<String, RemotePinLockoutState>()
    private var globalRemoteFailedAttempts: Int = 0
    private var globalRemoteLockedUntilEpochMillis: Long = 0L

    internal val currentRemoteFailedAttempts: Int
        get() = remoteLockoutByIp.values.maxOfOrNull { it.failedAttempts } ?: 0

    internal fun currentRemoteFailedAttemptsForIp(ip: String): Int =
        remoteLockoutByIp[ip]?.failedAttempts ?: 0

    internal fun tryAcquireUploadSlotForTest(): Boolean = uploadSemaphore.tryAcquire()
    internal fun releaseUploadSlotForTest() = uploadSemaphore.release()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val activeClientSockets = ConcurrentHashMap.newKeySet<Socket>()

    @Volatile
    var tlsMaterial: LocalTlsCertGenerator.TlsServerMaterial? = null
        private set

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private fun isPrivateOrLoopbackIp(rawIp: String): Boolean {
        val clean = rawIp.trim().removePrefix("/")
        if (clean.isEmpty() || clean == "unknown") return false
        return runCatching {
            val addr = InetAddress.getByName(clean)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress ||
                (addr is Inet6Address && ((addr.address[0].toInt() and 0xFE) == 0xFC))
        }.getOrDefault(false)
    }

    @Synchronized
    fun start(): Boolean {
        if (_isRunning.value) return true
        return try {
            val (identityPub, identityPriv) = runBlocking { settingsRepository.ensureDeviceEcKeyPair() }
            if (identityPub.isBlank() || identityPriv.isBlank()) {
                Log.e(TAG, "Cannot start HTTPS SalatSignLocalServer: TV identity keys unavailable")
                _isRunning.value = false
                return false
            }
            val existingCertB64 = runBlocking { settingsRepository.getPersistedTlsCertBase64() }
            val localIps = LocalNetworkUtils.getAllLocalIpv4Addresses().toSet()
            val material = LocalTlsCertGenerator.buildServerTlsMaterial(
                identityPrivateKeyBase64 = identityPriv,
                identityPublicKeyBase64 = identityPub,
                sanIpv4Addresses = localIps,
                existingCertDerBase64 = existingCertB64,
                nowEpochMillis = nowMillisProvider()
            )
            if (material.certDerBase64 != existingCertB64) {
                runBlocking { settingsRepository.savePersistedTlsCertBase64(material.certDerBase64) }
            }
            tlsMaterial = material
            val sslServer = (material.sslContext.serverSocketFactory.createServerSocket() as SSLServerSocket).apply {
                reuseAddress = true
                bind(InetSocketAddress(port))
                val supported = supportedProtocols.toSet()
                val preferred = listOf("TLSv1.3", "TLSv1.2").filter { it in supported }
                if (preferred.isNotEmpty()) {
                    enabledProtocols = preferred.toTypedArray()
                }
                val strongCiphers = supportedCipherSuites.filter { cipher ->
                    cipher.startsWith("TLS_AES_") ||
                        cipher.startsWith("TLS_CHACHA20_") ||
                        (cipher.startsWith("TLS_ECDHE_ECDSA_WITH_") && (cipher.contains("_GCM_") || cipher.contains("_CHACHA20_")))
                }
                if (strongCiphers.isNotEmpty()) {
                    enabledCipherSuites = strongCiphers.toTypedArray()
                }
            }
            serverSocket = sslServer
            _isRunning.value = true
            acceptJob = scope.launch {
                Log.d(TAG, "SalatSign HTTPS Phone Controller listening on port ${sslServer.localPort} (TV Key: ${material.identityDisplayFingerprint})")
                var consecutiveAcceptErrors = 0
                while (isActive && !sslServer.isClosed && _isRunning.value) {
                    try {
                        val client = sslServer.accept()
                        consecutiveAcceptErrors = 0
                        val remoteIp = client.inetAddress?.hostAddress ?: "unknown"
                        if (!isPrivateOrLoopbackIp(remoteIp)) {
                            Log.w(TAG, "Rejected non-LAN client connection from $remoteIp")
                            runCatching { client.close() }
                            continue
                        }
                        if (!connectionSemaphore.tryAcquire()) {
                            rejectBusyOffAcceptLoop(client, "too_many_connections", "Server busy")
                            continue
                        }
                        if (!tryAcquireIpSlot(remoteIp)) {
                            connectionSemaphore.release()
                            rejectBusyOffAcceptLoop(client, "too_many_connections_per_ip", "Too many concurrent connections from this device")
                            continue
                        }
                        activeClientSockets.add(client)
                        launch {
                            try {
                                handleClient(client, remoteIp)
                            } finally {
                                activeClientSockets.remove(client)
                                runCatching { client.close() }
                                releaseIpSlot(remoteIp)
                                connectionSemaphore.release()
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (sslServer.isClosed || !_isRunning.value || !isActive) {
                            break
                        }
                        consecutiveAcceptErrors++
                        Log.w(TAG, "Error accepting LAN TLS client (attempt $consecutiveAcceptErrors)", e)
                        if (consecutiveAcceptErrors >= 10) {
                            Log.e(TAG, "Too many consecutive accept errors; shutting down listener for watchdog restart")
                            runCatching { sslServer.close() }
                            if (serverSocket === sslServer) {
                                serverSocket = null
                                _isRunning.value = false
                            }
                            break
                        }
                        delay(250L)
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start HTTPS local server on port $port", e)
            _isRunning.value = false
            false
        }
    }

    @Synchronized
    fun refreshTlsCertificateIfNetworkChanged() {
        if (!_isRunning.value) return
        val current = tlsMaterial ?: return
        val localIps = LocalNetworkUtils.getAllLocalIpv4Addresses().toSet()
        if (localIps.isEmpty()) return
        val existingSans = current.certificate.subjectAlternativeNames
            ?.mapNotNull { it.getOrNull(1)?.toString()?.trim() }
            ?.toSet()
            .orEmpty()
        if (localIps.all { it in existingSans }) return
        Log.i(TAG, "LAN IP addresses changed; rotating TLS certificate SANs and restarting listener")
        stop(clearSessions = false)
        start()
    }

    private fun tryAcquireIpSlot(ip: String): Boolean {
        var acquired = false
        activeConnectionsByIp.compute(ip) { _, existing ->
            val current = existing ?: 0
            if (current >= maxConnectionsPerIp) {
                current
            } else {
                acquired = true
                current + 1
            }
        }
        return acquired
    }

    private fun releaseIpSlot(ip: String) {
        activeConnectionsByIp.compute(ip) { _, existing ->
            val next = (existing ?: 0) - 1
            if (next <= 0) null else next
        }
    }

    private fun rejectBusyOffAcceptLoop(client: Socket, errorCode: String, message: String) {
        scope.launch {
            runCatching {
                client.use { s ->
                    s.soTimeout = 2_000
                    writeHttpResponse(
                        s.getOutputStream(),
                        errorResponse(503, "Service Unavailable", errorCode, message)
                    )
                }
            }
        }
    }

    @Synchronized
    fun stop(clearSessions: Boolean = true) {
        _isRunning.value = false
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        // Close any active client sockets so blocked reads unblock immediately and release permits
        val snapshot = activeClientSockets.toList()
        activeClientSockets.clear()
        snapshot.forEach { sock -> runCatching { sock.close() } }
        if (clearSessions) {
            pendingHandshakes.clear()
            activeSessions.clear()
            seenNoncesBySession.clear()
            authAttemptsByIp.clear()
            remoteLockoutByIp.clear()
            globalRemoteFailedAttempts = 0
            globalRemoteLockedUntilEpochMillis = 0L
        }
        Log.d(TAG, "SalatSign Local Phone Controller stopped")
    }

    private suspend fun handleClient(client: Socket, remoteIp: String) {
        var acquiredUploadSlot = false
        try {
            client.use { socket ->
                socket.soTimeout = headerDeadlineMillis.coerceIn(500L, 15_000L).toInt()
                val response = when (
                    val outcome = readHttpRequest(
                        socket = socket,
                        input = socket.getInputStream(),
                        remoteIp = remoteIp,
                        acquireUploadSlot = {
                            if (uploadSemaphore.tryAcquire()) {
                                acquiredUploadSlot = true
                                true
                            } else {
                                false
                            }
                        }
                    )
                ) {
                    is ReadRequestOutcome.Closed -> {
                        return
                    }

                    is ReadRequestOutcome.Error -> {
                        outcome.response
                    }

                    is ReadRequestOutcome.Success -> {
                        val req = outcome.request
                        val hostHeader = req.headers["host"]
                        if (hostHeader == null || !isValidHostHeader(hostHeader)) {
                            errorResponse(403, "Forbidden", "invalid_host", "Host header not allowed")
                        } else {
                            val headerError = validateOriginHeader(req)
                                ?: validateContentType(req, requireOnWire = true)
                            if (headerError != null) {
                                headerError
                            } else {
                                try {
                                    handleRequest(req, holdsUploadSlot = acquiredUploadSlot)
                                } catch (e: IllegalArgumentException) {
                                    Log.w(TAG, "Bad request on ${req.method} ${req.path}", e)
                                    errorResponse(400, "Bad Request", "bad_request", "Malformed request payload")
                                } catch (e: Exception) {
                                    Log.w(TAG, "Unhandled error processing ${req.method} ${req.path}", e)
                                    errorResponse(500, "Internal Server Error", "internal_error", "Internal server error")
                                }
                            }
                        }
                    }
                }
                runCatching { writeHttpResponse(socket.getOutputStream(), response) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SSLException) {
            Log.d(TAG, "TLS handshake/connection closed by $remoteIp: ${e.message}")
        } catch (e: IOException) {
            Log.d(TAG, "Client connection closed by $remoteIp: ${e.message}")
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected error handling client $remoteIp", e)
        } finally {
            if (acquiredUploadSlot) {
                uploadSemaphore.release()
            }
        }
    }

    internal fun isValidHostHeader(rawHost: String): Boolean {
        val trimmed = rawHost.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return false
        val hostOnly = if (trimmed.startsWith("[")) {
            val endBracket = trimmed.indexOf(']')
            if (endBracket < 0) return false
            trimmed.substring(0, endBracket + 1)
        } else {
            trimmed.substringBefore(':')
        }
        if (hostOnly.endsWith(".local")) return true
        val allowed = allowedHostProvider().map { it.lowercase(Locale.ROOT) }.toSet()
        return hostOnly in allowed
    }

    internal fun validateOriginHeader(req: HttpRequest): HttpResponse? {
        val secFetchSite = req.headers["sec-fetch-site"]?.trim()?.lowercase(Locale.ROOT)
        val secFetchMode = req.headers["sec-fetch-mode"]?.trim()?.lowercase(Locale.ROOT)
        val secFetchDest = req.headers["sec-fetch-dest"]?.trim()?.lowercase(Locale.ROOT)
        val isTopLevelDocumentNav = (req.method.equals("GET", ignoreCase = true) || req.method.equals("HEAD", ignoreCase = true)) &&
            (req.path == "/" || req.path == "/index.html") &&
            (secFetchDest == "document" || (secFetchDest.isNullOrEmpty() && (secFetchMode == "navigate" || secFetchMode.isNullOrEmpty())))
        if (!isTopLevelDocumentNav && !secFetchSite.isNullOrEmpty() && secFetchSite != "same-origin" && secFetchSite != "none") {
            return errorResponse(403, "Forbidden", "invalid_origin", "Cross-site request rejected")
        }
        val rawOrigin = req.headers["origin"]?.trim() ?: return null
        if (rawOrigin.isEmpty() || rawOrigin.equals("null", ignoreCase = true)) {
            return errorResponse(403, "Forbidden", "invalid_origin", "Origin header not allowed")
        }
        val parsed = runCatching { URI(rawOrigin) }.getOrNull()
            ?: return errorResponse(403, "Forbidden", "invalid_origin", "Malformed Origin header")
        if (!parsed.scheme.equals("https", ignoreCase = true)) {
            return errorResponse(403, "Forbidden", "invalid_origin", "Origin scheme must be https")
        }
        val originHost = parsed.host?.lowercase(Locale.ROOT)
            ?: return errorResponse(403, "Forbidden", "invalid_origin", "Malformed Origin header")
        val originAuthority = if (parsed.port != -1) "$originHost:${parsed.port}" else originHost
        val hostHeader = req.headers["host"]?.trim()?.lowercase(Locale.ROOT)
        if (hostHeader != null) {
            if (originAuthority != hostHeader) {
                return errorResponse(403, "Forbidden", "invalid_origin", "Cross-origin request rejected")
            }
        } else if (!isValidHostHeader(originAuthority)) {
            return errorResponse(403, "Forbidden", "invalid_origin", "Cross-origin request rejected")
        }
        return null
    }

    internal fun validateContentType(req: HttpRequest, requireOnWire: Boolean): HttpResponse? {
        val method = req.method.uppercase(Locale.ROOT)
        if (method != "POST" && method != "PUT" && method != "PATCH") return null
        val path = req.path
        val isUploadRoute = path == "/api/v1/logo" || path == "/api/v1/slides/image"
        val rawContentType = req.headers["content-type"]?.trim()
        val mediaType = rawContentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)

        if (isUploadRoute) {
            if (mediaType != null &&
                !mediaType.startsWith("image/") &&
                mediaType != "application/octet-stream"
            ) {
                return errorResponse(
                    415,
                    "Unsupported Media Type",
                    "unsupported_media_type",
                    "Image uploads must use an image/* or application/octet-stream Content-Type"
                )
            }
            return null
        }

        val isBodylessAllowed = path == "/api/v1/logout" ||
            path == "/api/v1/peers/push" ||
            path == "/api/v1/peers/leave" ||
            path == "/api/v1/silent/stop"
        if (isBodylessAllowed && req.body.isEmpty() && mediaType == null) {
            return null
        }

        if (mediaType == null) {
            if (requireOnWire) {
                return errorResponse(
                    415,
                    "Unsupported Media Type",
                    "unsupported_media_type",
                    "Content-Type: application/json is required"
                )
            }
            return null
        }

        if (mediaType != "application/json") {
            return errorResponse(
                415,
                "Unsupported Media Type",
                "unsupported_media_type",
                "Content-Type must be application/json"
            )
        }
        return null
    }

    internal suspend fun handleRequest(req: HttpRequest, holdsUploadSlot: Boolean = false): HttpResponse {
        req.headers["host"]?.let { host ->
            if (!isValidHostHeader(host)) {
                return errorResponse(403, "Forbidden", "invalid_host", "Host header not allowed")
            }
        }
        validateOriginHeader(req)?.let { return it }
        validateContentType(req, requireOnWire = false)?.let { return it }

        val method = req.method.uppercase(Locale.ROOT)
        val path = req.path

        if (method == "OPTIONS") {
            return HttpResponse(204, "No Content", "text/plain", ByteArray(0))
        }

        // Public endpoints & static web assets (strict CSP, SRI-protected scripts/styles)
        if (method == "GET" && (path == "/" || path == "/index.html")) {
            val rawHtml = webAssetProvider().toString(StandardCharsets.UTF_8)
            val htmlWithSri = injectAssetSubresourceIntegrity(rawHtml)
            return HttpResponse(
                statusCode = 200,
                statusText = "OK",
                contentType = "text/html; charset=utf-8",
                body = htmlWithSri.toByteArray(StandardCharsets.UTF_8)
            )
        }
        if (method == "GET" && path == "/app.js") {
            val bytes = staticAssetProvider("app.js")
                ?: return errorResponse(404, "Not Found", "not_found", "Asset not found")
            return HttpResponse(200, "OK", "application/javascript; charset=utf-8", bytes)
        }
        if (method == "GET" && path == "/crypto.js") {
            val bytes = staticAssetProvider("crypto.js")
                ?: return errorResponse(404, "Not Found", "not_found", "Asset not found")
            return HttpResponse(200, "OK", "application/javascript; charset=utf-8", bytes)
        }
        if (method == "GET" && path == "/theme-init.js") {
            val bytes = staticAssetProvider("theme-init.js")
                ?: return errorResponse(404, "Not Found", "not_found", "Asset not found")
            return HttpResponse(200, "OK", "application/javascript; charset=utf-8", bytes)
        }
        if (method == "GET" && path == "/app.css") {
            val bytes = staticAssetProvider("app.css")
                ?: return errorResponse(404, "Not Found", "not_found", "Asset not found")
            return HttpResponse(200, "OK", "text/css; charset=utf-8", bytes)
        }

        if (method == "GET" && path == "/api/v1/status") {
            val deviceId = settingsRepository.ensureDeviceId()
            val settings = settingsRepository.appSettingsFlow.first()
            val now = nowMillisProvider()
            val activePairedCount = settings.pairedDevices.count { !it.isRevoked }
            val hasAnyPhonePassword = settings.pairedDevices.any {
                !it.isRevoked && !it.isExpired(now, settings.pairedTokenExpiryDays) && it.hasPassword
            }
            return typedJsonResponse(
                200, "OK",
                StatusResponse(
                    app = "SalatSign",
                    apiVersion = ApiConstants.API_VERSION,
                    version = appVersionName,
                    port = port,
                    pinConfigured = settings.hasCustomPin,
                    deviceId = deviceId,
                    deviceName = settings.deviceName,
                    roomGroup = settings.roomGroup,
                    configVersion = settings.configVersion,
                    pairedDeviceCount = activePairedCount,
                    lanPinLoginEnabled = false,
                    webPasswordConfigured = hasAnyPhonePassword
                ),
                etag = "\"${settings.configVersion}\""
            )
        }

        if (method == "POST" && path == "/api/v1/auth/handshake") {
            if (req.body.size > MAX_PRE_AUTH_BODY_BYTES) {
                return errorResponse(413, "Payload Too Large", "payload_too_large", "Request body exceeds limit")
            }
            return try {
                handleAuthHandshake(req)
            } catch (_: IllegalArgumentException) {
                errorResponse(400, "Bad Request", "invalid_json", "Malformed JSON payload")
            }
        }

        if (method == "POST" && path == "/api/v1/pair") {
            if (req.body.size > MAX_PRE_AUTH_BODY_BYTES) {
                return errorResponse(413, "Payload Too Large", "payload_too_large", "Request body exceeds limit")
            }
            return try {
                handlePairExchange(req)
            } catch (_: IllegalArgumentException) {
                errorResponse(400, "Bad Request", "invalid_json", "Malformed JSON payload")
            }
        }

        // Phase 3a/3b/3c: TV-to-TV peer endpoints (join code or HMAC-SHA256 signed — browser never calls these)
        if (method == "POST" && path == "/api/v1/peer/join") {
            if (req.body.size > MAX_PRE_AUTH_BODY_BYTES) {
                return errorResponse(413, "Payload Too Large", "payload_too_large", "Request body exceeds limit")
            }
            return try {
                handlePeerJoin(req)
            } catch (_: IllegalArgumentException) {
                errorResponse(400, "Bad Request", "invalid_json", "Malformed JSON payload")
            }
        }
        if (path.startsWith("/api/v1/peer/")) {
            return handleSignedPeerRequest(method, path, req)
        }

        if (method == "POST" && path == "/api/v1/auth") {
            if (req.body.size > MAX_PRE_AUTH_BODY_BYTES) {
                return errorResponse(413, "Payload Too Large", "payload_too_large", "Request body exceeds limit")
            }
            return try {
                handlePasswordAuth(req)
            } catch (_: IllegalArgumentException) {
                errorResponse(400, "Bad Request", "invalid_json", "Malformed JSON payload")
            }
        }

        if (method == "POST" && path == "/api/v1/auth/resume") {
            if (req.body.size > MAX_PRE_AUTH_BODY_BYTES) {
                return errorResponse(413, "Payload Too Large", "payload_too_large", "Request body exceeds limit")
            }
            return try {
                handleResumeSession(req)
            } catch (_: IllegalArgumentException) {
                errorResponse(400, "Bad Request", "invalid_json", "Malformed JSON payload")
            }
        }

        // All remaining /api/v1/* endpoints require a replay-protected HMAC-SHA256 Phone Controller session
        val currentSettings = settingsRepository.appSettingsFlow.first()
        val authCtx = authenticate(req, currentSettings)
            ?: return errorResponse(401, "Unauthorized", "unauthorized", "Valid authenticated session required")

        val encryptSession = req.headers["x-salatsign-encrypted"]?.trim() == "1"
        val effectiveReq = if (encryptSession && req.body.isNotEmpty()) {
            val env = try {
                PhoneControllerJson.decode<EncryptedSessionEnvelope>(req.body.toString(StandardCharsets.UTF_8))
            } catch (_: Exception) {
                return errorResponse(400, "Bad Request", "invalid_encrypted_envelope", "Malformed encrypted request envelope")
            }
            if (env.ivBase64.isBlank() || env.ciphertextBase64.isBlank()) {
                return errorResponse(400, "Bad Request", "invalid_encrypted_envelope", "Incomplete encrypted request envelope")
            }
            val aad = "$method:${req.pathWithQuery}:${authCtx.session.sessionId}:${authCtx.requestTs}:${authCtx.requestNonce}"
            val plainBytes = try {
                PhoneSessionCrypto.open(
                    encKey = authCtx.session.sessionKeys.reqEncKey,
                    aad = aad,
                    ivBase64 = env.ivBase64,
                    ciphertextBase64 = env.ciphertextBase64
                )
            } catch (_: Exception) {
                return errorResponse(401, "Unauthorized", "decryption_failed", "Encrypted request failed authentication")
            }
            req.copy(body = plainBytes)
        } else {
            req
        }

        return try {
            val rawResponse = when {
                method == "GET" && path == "/api/v1/auth/me" -> {
                    typedJsonResponse(
                        200, "OK",
                        AuthMeResponse(
                            authType = authCtx.authType,
                            deviceId = authCtx.device.deviceId,
                            deviceName = authCtx.device.deviceName,
                            role = authCtx.role.name,
                            webPasswordConfigured = authCtx.device.hasPassword
                        )
                    )
                }

                method == "PATCH" && path == "/api/v1/auth/me" -> {
                    val device = authCtx.device
                    val body = PhoneControllerJson.decode<RenamePairedDeviceRequest>(effectiveReq.body.toString(StandardCharsets.UTF_8))
                    val cleanName = body.deviceName.trim().take(48)
                    if (cleanName.isEmpty()) {
                        errorResponse(400, "Bad Request", "empty_name", "Device name cannot be empty")
                    } else {
                        settingsRepository.renamePairedDevice(device.deviceId, cleanName)
                        typedJsonResponse(
                            200, "OK",
                            AuthMeResponse(
                                authType = authCtx.authType,
                                deviceId = device.deviceId,
                                deviceName = cleanName,
                                role = authCtx.role.name,
                                webPasswordConfigured = device.hasPassword
                            )
                        )
                    }
                }

                method == "POST" && path == "/api/v1/logout" -> {
                    activeSessions.remove(authCtx.session.sessionId)
                    seenNoncesBySession.remove(authCtx.session.sessionId)
                    typedJsonResponse(200, "OK", LogoutResponse(loggedOut = true))
                        .copy(extraHeaders = mapOf("Set-Cookie" to clearPairCookieHeader()))
                }

                method == "GET" && path == "/api/v1/peers" -> {
                    handleGetPeers(currentSettings)
                }

                method == "GET" && path == "/api/v1/notices" -> {
                    handleGetNotice(currentSettings)
                }

                method == "POST" && path == "/api/v1/notices" -> {
                    handleSendNotice(effectiveReq, currentSettings)
                }

                method == "DELETE" && path == "/api/v1/notices" -> {
                    handleClearNotice(currentSettings)
                }

                !authCtx.role.hasPermission(RemoteRole.MANAGE) -> {
                    errorResponse(403, "Forbidden", "insufficient_role", "This device only has Notify permission")
                }

                method == "POST" && path == "/api/v1/auth/password" -> {
                    handleSetWebPassword(effectiveReq, authCtx, currentSettings)
                }

                method == "POST" && path == "/api/v1/peers/join" -> {
                    handleBrowserJoinGroup(effectiveReq, currentSettings)
                }

                method == "POST" && path == "/api/v1/peers/push" -> {
                    handlePushConfigToPeers(currentSettings)
                }

                method == "POST" && path == "/api/v1/peers/remove" -> {
                    handleRemovePeerAndRotate(effectiveReq, currentSettings)
                }

                method == "POST" && path == "/api/v1/peers/accept-key" -> {
                    handleAcceptPeerKey(effectiveReq, currentSettings)
                }

                method == "POST" && path == "/api/v1/peers/leave" -> {
                    handleLeaveGroup()
                }

                method == "GET" && path == "/api/v1/devices" -> {
                    handleGetDevices(currentSettings)
                }

                method == "DELETE" && path.startsWith("/api/v1/devices/") -> {
                    val devId = URLDecoder.decode(path.removePrefix("/api/v1/devices/"), "UTF-8")
                    handleRevokeDevice(devId)
                }

                method == "GET" && path == "/api/v1/config" -> {
                    handleGetFullConfig()
                }

                method == "PUT" && path == "/api/v1/config" -> {
                    handlePutFullConfig(effectiveReq)
                }

                method == "GET" && path == "/api/v1/settings" -> {
                    handleGetSettings()
                }

                method == "PATCH" && path == "/api/v1/settings" -> {
                    handlePatchSettings(effectiveReq)
                }

                method == "POST" && path == "/api/v1/silent/start" -> {
                    handleStartManualSilent(effectiveReq)
                }

                method == "POST" && path == "/api/v1/silent/stop" -> {
                    handleStopManualSilent()
                }

                method == "GET" && path == "/api/v1/slides" -> {
                    handleGetSlides()
                }

                method == "GET" && path == "/api/v1/slide-templates" -> {
                    handleGetSlideTemplates()
                }

                method == "GET" && path == "/api/v1/location-presets" -> {
                    handleGetLocationPresets()
                }

                method == "POST" && path == "/api/v1/slides/text" -> {
                    handleAddTextSlide(effectiveReq)
                }

                method == "POST" && path == "/api/v1/slides/template" -> {
                    handleAddTemplateSlide(effectiveReq)
                }

                method == "POST" && path == "/api/v1/slides/image" -> {
                    if (holdsUploadSlot) {
                        handleAddImageSlide(effectiveReq)
                    } else if (!uploadSemaphore.tryAcquire()) {
                        errorResponse(503, "Service Unavailable", "upload_busy", "Another image upload is already in progress. Please retry in a moment.")
                    } else {
                        try {
                            handleAddImageSlide(effectiveReq)
                        } finally {
                            uploadSemaphore.release()
                        }
                    }
                }

                method == "PUT" && path.startsWith("/api/v1/slides/") -> {
                    val id = URLDecoder.decode(path.removePrefix("/api/v1/slides/"), "UTF-8")
                    handlePutSlide(id, effectiveReq)
                }

                method == "PATCH" && path.startsWith("/api/v1/slides/") -> {
                    val id = URLDecoder.decode(path.removePrefix("/api/v1/slides/"), "UTF-8")
                    handlePatchSlide(id, effectiveReq)
                }

                method == "DELETE" && path.startsWith("/api/v1/slides/") -> {
                    val id = URLDecoder.decode(path.removePrefix("/api/v1/slides/"), "UTF-8")
                    handleDeleteSlide(id)
                }

                method == "POST" && path == "/api/v1/logo" -> {
                    if (holdsUploadSlot) {
                        handleUploadLogo(effectiveReq)
                    } else if (!uploadSemaphore.tryAcquire()) {
                        errorResponse(503, "Service Unavailable", "upload_busy", "Another image upload is already in progress. Please retry in a moment.")
                    } else {
                        try {
                            handleUploadLogo(effectiveReq)
                        } finally {
                            uploadSemaphore.release()
                        }
                    }
                }

                else -> {
                    errorResponse(404, "Not Found", "not_found", "Unknown endpoint")
                }
            }
            val shouldAutoSync = rawResponse.statusCode in 200..299 && (
                (method == "PUT" && path == "/api/v1/config") ||
                    (method == "PATCH" && path == "/api/v1/settings") ||
                    (
                        method == "POST" && (
                            path == "/api/v1/slides/text" ||
                                path == "/api/v1/slides/template" ||
                                path == "/api/v1/slides/image" ||
                                path == "/api/v1/logo" ||
                                path == "/api/v1/silent/start" ||
                                path == "/api/v1/silent/stop"
                            )
                        ) ||
                    ((method == "PUT" || method == "PATCH" || method == "DELETE") && path.startsWith("/api/v1/slides/")) ||
                    (method == "PATCH" && path == "/api/v1/auth/me")
                )
            if (shouldAutoSync) {
                pushConfigToPeersAsync()
            }
            if (!encryptSession || !rawResponse.contentType.startsWith("application/json")) {
                rawResponse
            } else {
                val respAad = "RESP:$method:${req.pathWithQuery}:${authCtx.session.sessionId}:${authCtx.requestTs}:${authCtx.requestNonce}"
                val sealed = PhoneSessionCrypto.seal(
                    encKey = authCtx.session.sessionKeys.respEncKey,
                    aad = respAad,
                    plaintext = rawResponse.body
                )
                val wrappedBody = PhoneControllerJson.encode(
                    EncryptedSessionEnvelope(
                        ivBase64 = sealed.ivBase64,
                        ciphertextBase64 = sealed.ciphertextBase64
                    )
                ).toByteArray(StandardCharsets.UTF_8)
                rawResponse.copy(
                    body = wrappedBody,
                    extraHeaders = rawResponse.extraHeaders + ("X-SalatSign-Encrypted" to "1")
                )
            }
        } catch (_: IllegalArgumentException) {
            errorResponse(400, "Bad Request", "invalid_json", "Malformed JSON payload")
        }
    }

    private fun checkIfMatch(req: HttpRequest, currentConfigVersion: Long): HttpResponse? {
        val raw = req.headers["if-match"]?.trim() ?: return null
        if (raw == "*") return null
        val cleaned = raw.removePrefix("W/").removePrefix("w/").trim().trim('"')
        val expected = cleaned.toLongOrNull()
        if (expected == null || expected != currentConfigVersion) {
            return typedJsonResponse(
                412, "Precondition Failed",
                ApiErrorResponse(
                    error = "precondition_failed",
                    message = "Config version mismatch (expected $currentConfigVersion)",
                    currentConfigVersion = currentConfigVersion
                ),
                etag = "\"$currentConfigVersion\""
            )
        }
        return null
    }

    private suspend fun handlePairExchange(req: HttpRequest): HttpResponse {
        val now = nowMillisProvider()
        val envelope = PhoneControllerJson.decode<EncryptedAuthEnvelope>(req.body.toString(StandardCharsets.UTF_8))
        if (envelope.challengeId.isBlank() || envelope.ivBase64.isBlank() || envelope.ciphertextBase64.isBlank()) {
            return errorResponse(
                400, "Bad Request",
                "encrypted_payload_required",
                "Pairing requires an encrypted handshake envelope"
            )
        }
        val handshake = authMutex.withLock {
            if (isRateLimited(req.remoteAddress, now)) {
                return@handlePairExchange errorResponse(429, "Too Many Requests", "rate_limited", "Too many requests; slow down")
            }
            consumeHandshake(envelope.challengeId, now)
        } ?: return errorResponse(
            401, "Unauthorized",
            "invalid_challenge",
            "Pairing handshake expired or already used; retry"
        )
        val plainBytes = try {
            PhoneSessionCrypto.open(
                encKey = handshake.keys.reqEncKey,
                aad = "POST:/api/v1/pair:${handshake.challengeId}",
                ivBase64 = envelope.ivBase64,
                ciphertextBase64 = envelope.ciphertextBase64
            )
        } catch (_: Exception) {
            return errorResponse(401, "Unauthorized", "decryption_failed", "Encrypted pairing payload failed authentication")
        }

        val pairReq = PhoneControllerJson.decode<PairExchangeRequest>(plainBytes.toString(StandardCharsets.UTF_8))
        if (!PinHasher.validateWebPasswordFormat(pairReq.password)) {
            return errorResponse(
                400, "Bad Request",
                "invalid_password",
                "Create an 8+ character password before pairing this phone."
            )
        }

        val verifyResult = pairingManager.verifyPairCodeProof(
            codeProofHex = pairReq.codeProofHex,
            challengeId = handshake.challengeId,
            clientPublicKeyBase64 = handshake.clientPublicKeyBase64,
            serverPublicKeyBase64 = handshake.serverPublicKeyBase64,
            identityPublicKeyBase64 = handshake.identityPublicKeyBase64,
            remoteIp = req.remoteAddress
        )
        val verifiedCode = when (verifyResult) {
            is PairCodeVerifyResult.Valid -> verifyResult.normalizedCode

            is PairCodeVerifyResult.NoActivePairing -> return errorResponse(
                400, "Bad Request", "pairing_inactive",
                "Open Settings → PIN & Remote → Pair Phone on the TV first."
            )

            is PairCodeVerifyResult.Expired -> return errorResponse(
                400, "Bad Request", "pairing_expired",
                "Pairing code expired. Generate a new code on the TV."
            )

            is PairCodeVerifyResult.InvalidCode -> return errorResponse(
                401, "Unauthorized", "invalid_pairing_code",
                "Incorrect pairing code."
            )

            is PairCodeVerifyResult.RateLimited -> return typedJsonResponse(
                429, "Too Many Requests",
                ApiErrorResponse(
                    error = "rate_limited",
                    message = "Too many wrong pairing codes from this device. Try again in ${verifyResult.remainingSeconds} seconds.",
                    remainingSeconds = verifyResult.remainingSeconds
                )
            )
        }

        val hashedPw = PinHasher.createHashedWebPassword(pairReq.password)
        return authMutex.withLock {
            when (
                val res = pairingManager.completeVerifiedPairing(
                    expectedCode = verifiedCode,
                    deviceName = pairReq.deviceName,
                    remoteIp = req.remoteAddress,
                    hashedPassword = hashedPw
                )
            ) {
                is PairRedeemResult.Success -> {
                    settingsRepository.addPairedDevice(res.record)
                    pushConfigToPeersAsync()
                    runCatching { onDevicePaired(res.record) }
                    val settings = settingsRepository.appSettingsFlow.first()
                    val session = createActiveSession(res.record.deviceId, "PAIRED", now)
                    encryptedHandshakeResponse(
                        handshake = handshake,
                        aad = "RESP:/api/v1/pair:${handshake.challengeId}",
                        payload = PairExchangeResponse(
                            deviceId = res.record.deviceId,
                            deviceName = res.record.deviceName,
                            role = res.record.role.name,
                            token = "",
                            sessionId = session.sessionId,
                            sessionKeyBase64 = Base64.getEncoder().encodeToString(session.sessionKey),
                            expiresInSeconds = PASSWORD_SESSION_TTL_MILLIS / 1000L
                        ),
                        extraHeaders = mapOf(
                            "Set-Cookie" to buildPairCookieHeader(res.rawToken, settings.pairedTokenExpiryDays)
                        )
                    )
                }

                is PairRedeemResult.NoActivePairing -> {
                    errorResponse(
                    400, "Bad Request", "pairing_inactive",
                    "Open Settings → PIN & Remote → Pair Phone on the TV first."
                )
                }

                is PairRedeemResult.Expired -> {
                    errorResponse(
                    400, "Bad Request", "pairing_expired",
                    "Pairing code expired. Generate a new code on the TV."
                )
                }

                is PairRedeemResult.InvalidCode -> {
                    errorResponse(
                    401, "Unauthorized", "invalid_pairing_code",
                    "Incorrect pairing code."
                )
                }

                is PairRedeemResult.RateLimited -> {
                    typedJsonResponse(
                    429, "Too Many Requests",
                    ApiErrorResponse(
                        error = "rate_limited",
                        message = "Too many wrong pairing codes from this device. Try again in ${res.remainingSeconds} seconds.",
                        remainingSeconds = res.remainingSeconds
                    )
                )
                }
            }
        }
    }

    private fun handleGetDevices(settings: AppSettings): HttpResponse {
        val list = settings.pairedDevices.filterNot { it.isRevoked }.map { d ->
            PairedDeviceDto(
                deviceId = d.deviceId,
                deviceName = d.deviceName,
                role = d.role.name,
                createdAtEpochMillis = d.createdAtEpochMillis,
                lastSeenAtEpochMillis = d.lastSeenAtEpochMillis,
                revoked = d.isRevoked
            )
        }
        return typedJsonResponse(
            200, "OK",
            PairedDevicesResponse(
                devices = list,
                lanPinLoginEnabled = settings.lanPinLoginEnabled,
                tokenExpiryDays = settings.pairedTokenExpiryDays
            )
        )
    }

    private suspend fun handleRevokeDevice(deviceId: String): HttpResponse {
        if (deviceId.isBlank()) {
            return errorResponse(400, "Bad Request", "missing_id", "Device ID is required")
        }
        val now = nowMillisProvider()
        settingsRepository.revokePairedDevice(deviceId, now)
        invalidateSessionsForDevice(deviceId)
        val refreshed = settingsRepository.appSettingsFlow.first()
        // Review 4 H4: Immediately propagate revocation tombstones to all linked peers
        pushRevocationToPeersAsync()
        return handleGetDevices(refreshed)
    }

    fun invalidateSessionsForDevice(deviceId: String) {
        activeSessions.entries.removeIf { entry ->
            val match = entry.value.deviceId == deviceId
            if (match) seenNoncesBySession.remove(entry.key)
            match
        }
    }

    fun invalidateSessionsForRevokedDevices() {
        val current = runBlocking { settingsRepository.appSettingsFlow.first() }
        val activeIds = current.pairedDevices.filterNot { it.isRevoked }.map { it.deviceId }.toSet()
        activeSessions.entries.removeIf { entry ->
            val revoked = entry.value.deviceId !in activeIds
            if (revoked) seenNoncesBySession.remove(entry.key)
            revoked
        }
    }

    /**
     * Review 4 H4: Called after revoking a paired device on the TV or via the Phone Controller
     * so all linked peer TVs immediately receive the revocation tombstone.
     */
    fun notifyDeviceRevoked() {
        invalidateSessionsForRevokedDevices()
        pushRevocationToPeersAsync()
    }

    private fun pushRevocationToPeersAsync() {
        pushConfigToPeersAsync()
    }

    private fun pushConfigToPeersAsync() {
        scope.launch {
            runCatching {
                autoPushMutex.withLock {
                    val settings = settingsRepository.appSettingsFlow.first()
                    val selfId = settingsRepository.ensureDeviceId()
                    val peers = settings.peerTvs.filterNot { it.deviceId == selfId }
                    if (peers.isNotEmpty() && settings.groupSecretHex.isNotBlank()) {
                        pushConfigWithAuthoritativeBump(settings)
                    }
                }
            }
        }
    }

    // --- Phase 3: Multi-TV Group Sync & Urgent Notice Handlers ---

    private suspend fun selfPeerRecord(settings: AppSettings): PeerTvRecord {
        val id = settingsRepository.ensureDeviceId()
        val (pubKey, _) = settingsRepository.ensureDeviceEcKeyPair()
        val host = LocalNetworkUtils.getLocalIpv4Address() ?: "127.0.0.1"
        return PeerTvRecord(
            deviceId = id,
            deviceName = settings.deviceName.ifBlank { "SalatSign TV" },
            roomGroup = settings.roomGroup,
            lastKnownHost = host,
            port = port,
            lastSeenEpochMillis = nowMillisProvider(),
            publicKeyBase64 = pubKey
        )
    }

    private suspend fun buildPeerSyncPayload(settings: AppSettings): PeerSyncPayload {
        val self = selfPeerRecord(settings)
        val dailyMap = listOf(Prayer.SUBUH, Prayer.ZUHUR, Prayer.ASHR, Prayer.MAGRIB, Prayer.ISYA).associate { p ->
            val cfg = settings.silentScreen.dailyPrayers[p] ?: PrayerSilentConfig()
            p.name to DailySilentPrayerDto(cfg.enabled, cfg.anchor.name, cfg.leadMinutes, cfg.durationMinutes)
        }
        // Group-syncable mosque fields: everything shared across linked mosque displays
        // (excludes per-TV identity/local state: deviceName, roomGroup, Admin PIN, phoneControllerAlwaysOn)
        val groupPatch = SettingsPatchRequest(
            mosqueName = settings.mosqueName.takeIf { it.isNotBlank() },
            mosqueSubtitle = settings.mosqueSubtitle,
            mosqueIconPreset = settings.mosqueIconPreset.name,
            mosqueFontPreset = settings.mosqueFontPreset.name,
            appLanguage = settings.appLanguage.name,
            cityName = settings.cityName,
            latitude = settings.latitude,
            longitude = settings.longitude,
            zoneId = settings.zoneId,
            calculationMethodName = settings.calculationMethodName,
            madhab = settings.madhab,
            highLatitudeRule = settings.highLatitudeRule ?: "NONE",
            offsetSubuh = settings.offsetSubuh,
            offsetSunrise = settings.offsetSunrise,
            offsetZuhur = settings.offsetZuhur,
            offsetAshr = settings.offsetAshr,
            offsetMagrib = settings.offsetMagrib,
            offsetIsya = settings.offsetIsya,
            themeMode = settings.themeMode.name,
            scheduleDurationSeconds = settings.scheduleDurationSeconds,
            returnToScheduleAfterEachSlide = settings.returnToScheduleAfterEachSlide,
            slideRotationOrder = settings.slideRotationOrder,
            hijriOffsetDays = settings.hijriOffsetDays,
            hijriChangeAtMidnight = settings.hijriChangeAtMidnight,
            is24HourFormat = settings.is24HourFormat,
            showArabicPrayerNames = settings.showArabicPrayerNames,
            showStrikeHighlight = settings.showStrikeHighlight,
            jumuahMode = settings.jumuahMode.name,
            jumuahTimes = settings.jumuahTimes,
            iqamahSubuh = settings.iqamahSubuh,
            iqamahZuhur = settings.iqamahZuhur,
            iqamahAshr = settings.iqamahAshr,
            iqamahMagrib = settings.iqamahMagrib,
            iqamahIsya = settings.iqamahIsya,
            islamicCalendarSlideEnabled = settings.islamicCalendarSlideEnabled,
            islamicCalendarSlideDurationSeconds = settings.islamicCalendarSlideDurationSeconds,
            enabledIslamicEventIds = settings.enabledIslamicEventIds.sorted(),
            quranVerseEnabled = settings.quranVerseEnabled,
            quranShowTranslation = settings.quranShowTranslation,
            quranVerseDurationSeconds = settings.quranVerseDurationSeconds,
            silentJumuahEnabled = settings.silentScreen.jumuahEnabled,
            silentJumuahLeadMinutes = settings.silentScreen.jumuahLeadMinutes,
            silentJumuahDurationMinutes = settings.silentScreen.jumuahDurationMinutes,
            silentDailyPrayers = dailyMap
        )
        val allPeers = (settings.peerTvs.filterNot { it.deviceId == self.deviceId } + self)
        return PeerSyncPayload(
            originDeviceId = self.deviceId,
            configVersion = settings.configVersion,
            serverTimeEpochMillis = nowMillisProvider(),
            settings = groupPatch,
            slides = contentRepository.slidesFlow.value.slides.map(::slideToDto),
            pairedDevices = settings.pairedDevices,
            peers = allPeers
        )
    }

    private suspend fun handlePeerJoin(req: HttpRequest): HttpResponse {
        val joinReq = PhoneControllerJson.decode<PeerJoinRequest>(req.body.toString(StandardCharsets.UTF_8))
        if (joinReq.deviceId.isBlank()) {
            return errorResponse(400, "Bad Request", "missing_device_id", "Joining TV must supply deviceId")
        }
        if (joinReq.clientPublicKeyBase64.isBlank()) {
            return errorResponse(400, "Bad Request", "missing_public_key", "ECDH public key is required for secure group join")
        }
        // Verify PBKDF2-HMAC proof of this TV's active 6-digit Pair Phone code
        val normalizedCode = when (
            val res = pairingManager.redeemByProof(
                deviceId = joinReq.deviceId.trim(),
                clientPublicKeyBase64 = joinReq.clientPublicKeyBase64.trim(),
                codeProofHex = joinReq.codeProofHex,
                remoteIp = req.remoteAddress,
                identityPublicKeyBase64 = joinReq.identityPublicKeyBase64.trim()
            )
        ) {
            is JoinCodeRedeemResult.Success -> {
                res.normalizedCode
            }

            is JoinCodeRedeemResult.RateLimited -> {
                return typedJsonResponse(
                    429, "Too Many Requests",
                    ApiErrorResponse(
                        error = "rate_limited",
                        message = "Too many wrong codes. Try again in ${res.remainingSeconds} seconds.",
                        remainingSeconds = res.remainingSeconds
                    )
                )
            }

            is JoinCodeRedeemResult.Expired -> {
                return errorResponse(
                    401, "Unauthorized", "join_code_expired",
                    "The 6-digit code on the other TV expired. Tap New Code on that TV and try again."
                )
            }

            is JoinCodeRedeemResult.NoActiveCode,
            is JoinCodeRedeemResult.InvalidCode -> {
                return errorResponse(
                    401, "Unauthorized", "invalid_join_code",
                    "Invalid code. On the other TV, open Settings → PIN & Remote → Pair Phone and enter the 6-digit code shown."
                )
            }
        }
        var settings = settingsRepository.appSettingsFlow.first()
        var secret = settings.groupSecretHex
        if (secret.isBlank()) {
            secret = PeerHmacAuth.generateGroupSecretHex()
            settingsRepository.setGroupSecretHex(secret)
            settings = settingsRepository.appSettingsFlow.first()
        }
        val peerHost = joinReq.host.trim().ifBlank { req.remoteAddress }
        val joinedPeer = PeerTvRecord(
            deviceId = joinReq.deviceId.trim(),
            deviceName = joinReq.deviceName.trim().take(48),
            roomGroup = joinReq.roomGroup.trim().take(48),
            lastKnownHost = peerHost,
            port = joinReq.port.coerceIn(1024, 65535),
            lastSeenEpochMillis = nowMillisProvider(),
            publicKeyBase64 = joinReq.identityPublicKeyBase64.trim()
        )
        settingsRepository.upsertPeerTv(joinedPeer)
        val updatedSettings = settingsRepository.appSettingsFlow.first()
        val self = selfPeerRecord(updatedSettings)
        val peersForJoiner = (updatedSettings.peerTvs.filterNot { it.deviceId == self.deviceId } + self)
        val secretPayloadBytes = PhoneControllerJson.encode(
            PeerJoinSecretPayload(groupSecretHex = secret, peers = peersForJoiner)
        ).toByteArray(StandardCharsets.UTF_8)
        // Review 4 H1 + Review 5 R5-2: Encrypt group secret with ephemeral ECDH + PBKDF2 + AES-256-GCM
        val envelope = try {
            PeerJoinCrypto.encryptForPeer(
                clientPublicKeyBase64 = joinReq.clientPublicKeyBase64.trim(),
                normalizedJoinCode = normalizedCode,
                plaintextUtf8 = secretPayloadBytes
            )
        } catch (_: Exception) {
            return errorResponse(400, "Bad Request", "invalid_public_key", "Invalid ECDH public key")
        }
        return typedJsonResponse(
            200, "OK",
            PeerJoinResponse(
                serverPublicKeyBase64 = envelope.serverPublicKeyBase64,
                ivBase64 = envelope.ivBase64,
                ciphertextBase64 = envelope.ciphertextBase64
            )
        )
    }

    private suspend fun handleBrowserJoinGroup(req: HttpRequest, settings: AppSettings): HttpResponse {
        val body = PhoneControllerJson.decode<BrowserPeerJoinRequest>(req.body.toString(StandardCharsets.UTF_8))
        val host = body.host.trim()
        val normalizedCode = PairingManager.normalizeCode(body.code)
        if (host.isBlank() || normalizedCode.length != PairingManager.CODE_LENGTH) {
            return errorResponse(
                400, "Bad Request", "invalid_join_request",
                "Enter the other TV's IP address and the 6-digit code from its Pair Phone screen."
            )
        }
        val self = selfPeerRecord(settings)
        val result = peerSyncClient.joinGroup(host, body.port.coerceIn(1024, 65535), normalizedCode, self)
        val joined = result.getOrElse { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && !it.startsWith("Failed to connect") && !it.startsWith("failed to connect") }
                ?: "Could not reach TV at $host. Check that both TVs are on the same Wi-Fi and Phone Controller is turned on."
            return errorResponse(502, "Bad Gateway", "peer_join_failed", msg)
        }
        val existingPeers = settings.peerTvs.filterNot { it.deviceId == self.deviceId }
        val oldSecret = settings.groupSecretHex
        if (oldSecret.isNotBlank() && oldSecret != joined.groupSecretHex && existingPeers.isNotEmpty()) {
            peerSyncClient.rotateSecretOnPeers(
                peers = existingPeers,
                oldGroupSecretHex = oldSecret,
                payload = PeerSecretRotatePayload(
                    newGroupSecretHex = joined.groupSecretHex,
                    removedDeviceId = "",
                    peers = joined.peers
                ),
                selfDeviceId = self.deviceId
            )
        }
        settingsRepository.setGroupSecretHex(joined.groupSecretHex)
        val mergedPeerMap = linkedMapOf<String, PeerTvRecord>()
        for (p in existingPeers) mergedPeerMap[p.deviceId] = p
        for (p in joined.peers) {
            if (p.deviceId.isNotBlank() && p.deviceId != self.deviceId) {
                mergedPeerMap[p.deviceId] = p
            }
        }
        settingsRepository.setPeerTvs(mergedPeerMap.values.toList())
        val afterLink = settingsRepository.appSettingsFlow.first()
        val deliveries = pushConfigWithAuthoritativeBump(afterLink)
        val refreshed = settingsRepository.appSettingsFlow.first()
        return handleGetPeers(refreshed, deliveries = deliveries)
    }

    private suspend fun handleGetPeers(
        settings: AppSettings,
        deliveries: List<PeerDeliveryStatusDto> = emptyList()
    ): HttpResponse {
        val self = selfPeerRecord(settings)
        val peers = settings.peerTvs.filterNot { it.deviceId == self.deviceId }
        val groups = (listOf(self.roomGroup) + peers.map { it.roomGroup })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val health = peers.mapNotNull { peerHealthById[it.deviceId] }
        val peerIds = peers.map { it.deviceId }.toSet()
        val keyMismatches = peerIds.mapNotNull { pendingKeyMismatchesByPeerId[it] }
        val rotationStatuses = buildList {
            for (id in peerIds) {
                val pending = pendingRotationsByPeerId[id]
                if (pending != null) {
                    add(
                        PeerRotationStatusDto(
                            deviceId = id,
                            state = "pending",
                            attempts = pending.attempts,
                            maxAttempts = MAX_ROTATION_RETRY_ATTEMPTS,
                            updatedAtEpochMillis = pending.updatedAtEpochMillis
                        )
                    )
                } else {
                    rotationGaveUpByPeerId[id]?.let { add(it) }
                }
            }
        }
        return typedJsonResponse(
            200, "OK",
            PeerListResponse(
                self = self,
                peers = peers,
                roomGroups = groups,
                groupLinked = settings.groupSecretHex.isNotBlank(),
                configVersion = settings.configVersion,
                peerHealth = health,
                deliveries = deliveries,
                keyMismatches = keyMismatches,
                rotationStatuses = rotationStatuses
            )
        )
    }

    private suspend fun pushConfigWithAuthoritativeBump(settings: AppSettings): List<PeerDeliveryStatusDto> {
        val selfId = settingsRepository.ensureDeviceId()
        val peers = settings.peerTvs.filterNot { it.deviceId == selfId }
        if (peers.isEmpty() || settings.groupSecretHex.isBlank()) return emptyList()

        // Explicit admin Push always wins: bump configVersion above local and all known peer versions
        val knownMaxPeerVer = peers.mapNotNull { peerHealthById[it.deviceId]?.configVersion }.maxOrNull() ?: 0L
        var targetVersion = maxOf(settings.configVersion, knownMaxPeerVer) + 1L
        settingsRepository.setConfigVersion(targetVersion)
        var current = settingsRepository.appSettingsFlow.first()
        var deliveries = peerSyncClient.pushConfigToPeers(peers, buildPeerSyncPayload(current), current.groupSecretHex, selfId)

        // If any peer was ahead of our cached peerHealth (e.g. edited directly on that TV),
        // bump above the highest reported peer version and retry those peers once automatically.
        val higherPeerVer = deliveries
            .filter { it.status == "not_adopted" }
            .mapNotNull { it.configVersion }
            .maxOrNull()
        if (higherPeerVer != null && higherPeerVer >= targetVersion) {
            targetVersion = higherPeerVer + 1L
            settingsRepository.setConfigVersion(targetVersion)
            current = settingsRepository.appSettingsFlow.first()
            val retryIds = deliveries.filter { it.status == "not_adopted" }.map { it.deviceId }.toSet()
            val retryPeers = peers.filter { it.deviceId in retryIds }
            val retried = peerSyncClient.pushConfigToPeers(retryPeers, buildPeerSyncPayload(current), current.groupSecretHex, selfId)
            val retriedById = retried.associateBy { it.deviceId }
            deliveries = deliveries.map { retriedById[it.deviceId] ?: it }
        }

        val now = nowMillisProvider()
        for (d in deliveries) {
            val reachable = d.status != "failed"
            val peerVer = d.configVersion
            val synced = d.status == "delivered" && d.missingAssets.isEmpty() &&
                (peerVer == null || peerVer == targetVersion)
            peerHealthById[d.deviceId] = PeerHealthDto(
                deviceId = d.deviceId,
                reachable = reachable,
                configVersion = peerVer ?: peerHealthById[d.deviceId]?.configVersion,
                inSync = synced,
                clockSkewSeconds = peerHealthById[d.deviceId]?.clockSkewSeconds,
                checkedAtEpochMillis = now
            )
        }
        return deliveries
    }

    private suspend fun handlePushConfigToPeers(settings: AppSettings): HttpResponse {
        val deliveries = pushConfigWithAuthoritativeBump(settings)
        val refreshed = settingsRepository.appSettingsFlow.first()
        return typedJsonResponse(
            200, "OK",
            PeerSyncPushResultResponse(configVersion = refreshed.configVersion, deliveries = deliveries)
        )
    }

    /**
     * Review 4 M3 + Review 5 R5-1: Removes a peer TV from the group and ECIES-encrypts the rotated
     * group secret individually to each remaining peer's long-term EC public key, reporting per-TV deliveries.
     */
    private suspend fun handleRemovePeerAndRotate(req: HttpRequest, settings: AppSettings): HttpResponse {
        val body = PhoneControllerJson.decode<BrowserRemovePeerRequest>(req.body.toString(StandardCharsets.UTF_8))
        val targetId = body.deviceId.trim()
        if (targetId.isBlank()) {
            return errorResponse(400, "Bad Request", "missing_device_id", "Peer deviceId is required")
        }
        val self = selfPeerRecord(settings)
        val remainingPeers = settings.peerTvs.filterNot { it.deviceId == self.deviceId || it.deviceId == targetId }
        val oldSecret = settings.groupSecretHex
        val newSecret = PeerHmacAuth.generateGroupSecretHex()
        val allRemaining = remainingPeers + self

        val deliveries = if (oldSecret.isNotBlank() && remainingPeers.isNotEmpty()) {
            val rotatePayload = PeerSecretRotatePayload(
                newGroupSecretHex = newSecret,
                removedDeviceId = targetId,
                peers = allRemaining
            )
            peerSyncClient.rotateSecretOnPeers(
                peers = remainingPeers,
                payload = rotatePayload,
                oldGroupSecretHex = oldSecret,
                selfDeviceId = self.deviceId
            ).also { results ->
                // Review 6 R6-4 + Review 7 R7-2: Queue unreachable peers for retry and track gave-up state
                val now = nowMillisProvider()
                for (r in results) {
                    if (r.status == "delivered") {
                        pendingRotationsByPeerId.remove(r.deviceId)
                        rotationGaveUpByPeerId.remove(r.deviceId)
                    } else {
                        val failedPeer = remainingPeers.firstOrNull { it.deviceId == r.deviceId }
                        if (failedPeer != null && failedPeer.publicKeyBase64.isNotBlank()) {
                            rotationGaveUpByPeerId.remove(r.deviceId)
                            pendingRotationsByPeerId[r.deviceId] = PendingRotation(
                                peer = failedPeer,
                                payload = rotatePayload,
                                oldGroupSecretHex = oldSecret,
                                attempts = 1,
                                updatedAtEpochMillis = now
                            )
                        } else if (failedPeer != null) {
                            pendingRotationsByPeerId.remove(r.deviceId)
                            rotationGaveUpByPeerId[r.deviceId] = PeerRotationStatusDto(
                                deviceId = r.deviceId,
                                state = "gave_up",
                                attempts = 1,
                                maxAttempts = MAX_ROTATION_RETRY_ATTEMPTS,
                                updatedAtEpochMillis = now
                            )
                        }
                    }
                }
            }
        } else {
            emptyList()
        }
        settingsRepository.setPeerTvs(remainingPeers)
        settingsRepository.setGroupSecretHex(if (remainingPeers.isEmpty()) "" else newSecret)
        peerHealthById.remove(targetId)
        pendingRotationsByPeerId.remove(targetId)
        rotationGaveUpByPeerId.remove(targetId)
        pendingKeyMismatchesByPeerId.remove(targetId)
        val refreshed = settingsRepository.appSettingsFlow.first()
        return handleGetPeers(refreshed, deliveries = deliveries)
    }

    /**
     * Review 7 R7-1 + Review 8 R8-1: Explicitly accepts a changed EC public key for a known peer
     * (e.g. after factory reset) when confirmed by a MANAGE admin with a matching key fingerprint.
     */
    private suspend fun handleAcceptPeerKey(req: HttpRequest, settings: AppSettings): HttpResponse {
        val body = PhoneControllerJson.decode<AcceptPeerKeyRequest>(req.body.toString(StandardCharsets.UTF_8))
        val targetId = body.deviceId.trim()
        if (targetId.isBlank()) {
            return errorResponse(400, "Bad Request", "missing_device_id", "Peer deviceId is required")
        }
        val mismatch = pendingKeyMismatchesByPeerId[targetId]
            ?: return errorResponse(404, "Not Found", "no_key_mismatch", "No pending key change for this peer")
        val expectedFp = body.expectedFingerprint.trim().uppercase(Locale.ROOT)
        val actualFp = mismatch.candidateFingerprint.ifBlank {
            PeerJoinCrypto.keyFingerprint(mismatch.candidatePublicKeyBase64)
        }.uppercase(Locale.ROOT)
        if (expectedFp.isEmpty() || expectedFp != actualFp) {
            return errorResponse(
                409,
                "Conflict",
                "key_fingerprint_mismatch",
                "Candidate key changed since page load. Reload and verify the TV's Key Fingerprint before accepting."
            )
        }
        pendingKeyMismatchesByPeerId.remove(targetId)
        val updatedPeers = settings.peerTvs.map { peer ->
            if (peer.deviceId == targetId) {
                peer.copy(publicKeyBase64 = mismatch.candidatePublicKeyBase64)
            } else {
                peer
            }
        }
        settingsRepository.setPeerTvs(updatedPeers)
        val refreshed = settingsRepository.appSettingsFlow.first()
        return handleGetPeers(refreshed)
    }

    /**
     * Review 4 M3 + Review 5 R5-5: Notifies peers via signed /peer/leave before unlinking locally.
     */
    private suspend fun handleLeaveGroup(): HttpResponse {
        val current = settingsRepository.appSettingsFlow.first()
        val selfId = settingsRepository.ensureDeviceId()
        val peers = current.peerTvs.filterNot { it.deviceId == selfId }
        if (peers.isNotEmpty() && current.groupSecretHex.isNotBlank()) {
            runCatching {
                peerSyncClient.notifyLeaveToPeers(peers, current.groupSecretHex, selfId)
            }
        }
        settingsRepository.setGroupSecretHex("")
        settingsRepository.setPeerTvs(emptyList())
        peerHealthById.clear()
        pendingRotationsByPeerId.clear()
        rotationGaveUpByPeerId.clear()
        pendingKeyMismatchesByPeerId.clear()
        val refreshed = settingsRepository.appSettingsFlow.first()
        return handleGetPeers(refreshed)
    }

    /**
     * Review 4 H2: Verifies a candidate mDNS host:port via a signed ping challenge before updating
     * a known peer's address, preventing LAN mDNS spoofing/redirection.
     */
    suspend fun verifyAndUpdatePeerAddress(
        peerId: String,
        peerName: String,
        peerGroup: String,
        candidateHost: String,
        candidatePort: Int
    ): Boolean {
        val settings = settingsRepository.appSettingsFlow.first()
        if (settings.groupSecretHex.isBlank()) return false
        val existing = settings.peerTvs.firstOrNull { it.deviceId == peerId } ?: return false
        val selfId = settingsRepository.ensureDeviceId()
        if (peerId == selfId) return false
        val ok = peerSyncClient.verifyPeerAddress(
            expectedPeerId = peerId,
            candidateHost = candidateHost,
            candidatePort = candidatePort,
            groupSecretHex = settings.groupSecretHex,
            selfDeviceId = selfId,
            expectedPeerPublicKeyBase64 = existing.publicKeyBase64
        )
        if (!ok) return false
        settingsRepository.upsertPeerTv(
            existing.copy(
                deviceName = peerName.ifBlank { existing.deviceName },
                roomGroup = peerGroup.ifBlank { existing.roomGroup },
                lastKnownHost = candidateHost,
                port = candidatePort,
                lastSeenEpochMillis = nowMillisProvider()
            )
        )
        return true
    }

    private suspend fun handleSignedPeerRequest(method: String, path: String, req: HttpRequest): HttpResponse {
        val settings = settingsRepository.appSettingsFlow.first()
        val selfId = settingsRepository.ensureDeviceId()
        val requestNonce = req.headers[PeerHmacAuth.HEADER_NONCE]?.trim().orEmpty()
        val senderPeerId = req.headers[PeerHmacAuth.HEADER_PEER_ID]?.trim().orEmpty()
        val verified = peerHmacAuth.verifyRequest(
            groupSecretHex = settings.groupSecretHex,
            method = method,
            path = path,
            expectedTargetDeviceId = selfId,
            peerIdHeader = senderPeerId,
            targetIdHeader = req.headers[PeerHmacAuth.HEADER_TARGET_ID],
            timestampHeader = req.headers[PeerHmacAuth.HEADER_TIMESTAMP],
            nonceHeader = requestNonce,
            signatureHeader = req.headers[PeerHmacAuth.HEADER_SIGNATURE],
            body = req.body,
            remoteIp = req.remoteAddress
        )
        if (!verified) {
            return errorResponse(401, "Unauthorized", "invalid_peer_signature", "Invalid or replayed peer HMAC signature")
        }
        val secretForSigningResponse = settings.groupSecretHex
        val baseResponse = try {
            when {
                method == "GET" && path == "/api/v1/peer/ping" -> {
                    typedJsonResponse(
                        200, "OK",
                        mapOf("ok" to 1L, "serverTimeEpochMillis" to nowMillisProvider(), "configVersion" to settings.configVersion)
                    )
                }

                method == "GET" && path == "/api/v1/peer/sync" -> {
                    val plainBytes = PhoneControllerJson.encode(buildPeerSyncPayload(settings)).toByteArray(StandardCharsets.UTF_8)
                    val (ivBase64, ctBase64) = PeerJoinCrypto.encryptGroupPayload(plainBytes, settings.groupSecretHex)
                    typedJsonResponse(
                        200, "OK",
                        EncryptedPeerSyncEnvelope(encrypted = true, ivBase64 = ivBase64, ciphertextBase64 = ctBase64)
                    )
                }

                method == "POST" && path == "/api/v1/peer/sync" -> {
                    val rawBody = req.body.toString(StandardCharsets.UTF_8)
                    val env = runCatching { PhoneControllerJson.decode<EncryptedPeerSyncEnvelope>(rawBody) }.getOrNull()
                    if (env == null || !env.encrypted || env.ivBase64.isBlank() || env.ciphertextBase64.isBlank()) {
                        errorResponse(
                            400, "Bad Request",
                            "encryption_required",
                            "Encrypted peer sync payload required. Update all TVs in the group to the same version."
                        )
                    } else {
                        val incoming = try {
                            val plain = PeerJoinCrypto.decryptGroupPayload(env.ivBase64, env.ciphertextBase64, settings.groupSecretHex)
                            PhoneControllerJson.decode<PeerSyncPayload>(plain.toString(StandardCharsets.UTF_8))
                        } catch (_: Exception) {
                            return errorResponse(
                                400, "Bad Request",
                                "decryption_failed",
                                "Could not decrypt peer sync payload. Verify group secret and app version on all TVs."
                            )
                        }
                        val knownPeer = settings.peerTvs.firstOrNull { it.deviceId == senderPeerId }
                            ?: settings.peerTvs.firstOrNull { it.deviceId == incoming.originDeviceId }
                        val ack = applyIncomingPeerSync(incoming, settings, authenticatedPeer = knownPeer)
                        typedJsonResponse(200, "OK", ack)
                    }
                }

                method == "POST" && path == "/api/v1/peer/notice" -> {
                    val msg = PhoneControllerJson.decode<PeerNoticeMessage>(req.body.toString(StandardCharsets.UTF_8))
                    applyIncomingPeerNotice(msg)
                    typedJsonResponse(200, "OK", LogoutResponse(loggedOut = false))
                }

                method == "POST" && path == "/api/v1/peer/rotate" -> {
                    // Review 5 R5-1: Decrypt ECIES-encrypted secret rotation payload with this TV's EC private key
                    val env = PhoneControllerJson.decode<PeerSecretRotateRequest>(req.body.toString(StandardCharsets.UTF_8))
                    val (_, ownPrivKey) = settingsRepository.ensureDeviceEcKeyPair()
                    val rot = try {
                        val plain = PeerJoinCrypto.decryptWithRecipientPrivateKey(
                            ownPrivateKeyBase64 = ownPrivKey,
                            ephemeralPublicKeyBase64 = env.ephemeralPublicKeyBase64,
                            ivBase64 = env.ivBase64,
                            ciphertextBase64 = env.ciphertextBase64,
                            ownDeviceId = selfId
                        )
                        PhoneControllerJson.decode<PeerSecretRotatePayload>(plain.toString(StandardCharsets.UTF_8))
                    } catch (_: Exception) {
                        return@handleSignedPeerRequest errorResponse(400, "Bad Request", "invalid_rotation_envelope", "Failed to decrypt rotated group secret")
                    }
                    val newSecret = rot.newGroupSecretHex.trim()
                    if (newSecret.length != 64 || !newSecret.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                        errorResponse(400, "Bad Request", "invalid_secret", "Invalid rotated group secret")
                    } else {
                        settingsRepository.setGroupSecretHex(newSecret)
                        if (rot.peers.isNotEmpty()) {
                            settingsRepository.setPeerTvs(rot.peers.filterNot { it.deviceId == selfId || it.deviceId == rot.removedDeviceId })
                        } else if (rot.removedDeviceId.isNotBlank()) {
                            settingsRepository.setPeerTvs(settings.peerTvs.filterNot { it.deviceId == rot.removedDeviceId })
                        }
                        peerHealthById.remove(rot.removedDeviceId)
                        typedJsonResponse(200, "OK", LogoutResponse(loggedOut = false))
                    }
                }

                method == "POST" && path == "/api/v1/peer/leave" -> {
                    // Review 5 R5-5: Remove peer cleanly when it leaves the group
                    if (senderPeerId.isNotBlank()) {
                        settingsRepository.setPeerTvs(settings.peerTvs.filterNot { it.deviceId == senderPeerId })
                        peerHealthById.remove(senderPeerId)
                    }
                    typedJsonResponse(200, "OK", LogoutResponse(loggedOut = false))
                }

                method == "GET" && path.startsWith("/api/v1/peer/asset/") -> {
                    handleServePeerAsset(path.removePrefix("/api/v1/peer/asset/"))
                }

                else -> {
                    errorResponse(404, "Not Found", "not_found", "Unknown peer endpoint")
                }
            }
        } catch (_: IllegalArgumentException) {
            errorResponse(400, "Bad Request", "invalid_json", "Malformed peer JSON payload")
        }
        return signPeerResponse(baseResponse, secretForSigningResponse, selfId, requestNonce)
    }

    private fun signPeerResponse(
        response: HttpResponse,
        groupSecretHex: String,
        selfDeviceId: String,
        requestNonce: String
    ): HttpResponse {
        if (groupSecretHex.isBlank() || requestNonce.isBlank()) return response
        val respTs = nowMillisProvider()
        val respSig = PeerHmacAuth.computeResponseSignature(
            groupSecretHex = groupSecretHex,
            responderDeviceId = selfDeviceId,
            requestNonce = requestNonce,
            responseTimestampMillis = respTs,
            responseBody = response.body
        )
        return response.copy(
            extraHeaders = response.extraHeaders + mapOf(
                PeerHmacAuth.HEADER_RESP_TIMESTAMP to respTs.toString(),
                PeerHmacAuth.HEADER_RESP_SIGNATURE to respSig
            )
        )
    }

    internal suspend fun applyIncomingPeerSync(
        incoming: PeerSyncPayload,
        current: AppSettings,
        authenticatedPeer: PeerTvRecord? = null
    ): PeerSyncAckResponse {
        val selfId = settingsRepository.ensureDeviceId()

        // 1. Always merge paired devices with revocation-wins tombstones (D24)
        val mergedDevices = GroupSyncConflictResolver.mergePairedDevices(current.pairedDevices, incoming.pairedDevices)
        if (mergedDevices != current.pairedDevices) {
            settingsRepository.setPairedDevices(mergedDevices)
            invalidateSessionsForRevokedDevices()
        }

        // 2. Merge peer list (excluding self) — Review 6 R6-2 + Review 7 R7-1:
        // Pin non-blank EC public keys on first sight, and record mismatches for explicit admin acceptance.
        if (incoming.peers.isNotEmpty()) {
            val peerMap = current.peerTvs.associateBy { it.deviceId }.toMutableMap()
            val now = nowMillisProvider()
            for (p in incoming.peers) {
                if (p.deviceId.isNotBlank() && p.deviceId != selfId) {
                    val prev = peerMap[p.deviceId]
                    val prevKey = prev?.publicKeyBase64?.takeIf { it.isNotBlank() }
                    val incomingKey = p.publicKeyBase64.takeIf { it.isNotBlank() }
                    if (prevKey != null && incomingKey != null && incomingKey != prevKey) {
                        pendingKeyMismatchesByPeerId[p.deviceId] = PeerKeyMismatchDto(
                            deviceId = p.deviceId,
                            candidatePublicKeyBase64 = incomingKey,
                            candidateFingerprint = PeerJoinCrypto.keyFingerprint(incomingKey),
                            detectedAtEpochMillis = now
                        )
                    } else if (prevKey != null && incomingKey == prevKey) {
                        pendingKeyMismatchesByPeerId.remove(p.deviceId)
                    }
                    val pinnedKey = prevKey ?: p.publicKeyBase64
                    peerMap[p.deviceId] = p.copy(publicKeyBase64 = pinnedKey)
                }
            }
            settingsRepository.setPeerTvs(peerMap.values.toList())
        }

        // 3. Adopt group config & slides only if incoming wins conflict resolution
        if (!GroupSyncConflictResolver.shouldAdoptPeerConfig(
                localVersion = current.configVersion,
                localDeviceId = selfId,
                peerVersion = incoming.configVersion,
                peerDeviceId = incoming.originDeviceId
            )
        ) {
            return PeerSyncAckResponse(
                configVersion = current.configVersion,
                adopted = false,
                missingAssets = emptyList()
            )
        }

        // Strip local-only fields (D24) so peer sync never overwrites TV identity or theme
        val safeGroupPatch = incoming.settings.copy(
            deviceName = null,
            roomGroup = null,
            themeMode = null
        )
        applySettingsPatch(safeGroupPatch, current, bumpVersion = false)

        // Review 4 H3 + Review 5 R5-3: Sanitize every imageFile, download only from authenticated known peer,
        // verify canonical path + SHA-256 + image bytes, and report exact missing assets.
        val sourcePeer = authenticatedPeer
            ?: current.peerTvs.firstOrNull { it.deviceId == incoming.originDeviceId }
        val missingAssets = mutableListOf<String>()

        val mappedSlides = incoming.slides.mapIndexed { idx, dto ->
            val slideType = runCatching { SlideType.valueOf(dto.type.uppercase(Locale.ROOT)) }.getOrDefault(SlideType.TEXT)
            val parsedLines = parseSlideLineDtos(dto.lines)
            val textBody = if (parsedLines.isNotEmpty()) parsedLines.joinToString("\n") { it.text } else dto.body.trim()
            val align = runCatching { SlideTextAlign.valueOf(dto.textAlign.uppercase(Locale.ROOT)) }.getOrNull()
                ?: parsedLines.firstOrNull()?.align
                ?: SlideTextAlign.CENTER
            val safeImageFile = dto.imageFile?.takeIf { PeerAssetValidator.isSafeFileName(it) }
            val safeTemplateId = dto.templateId?.trim()?.takeIf { ContentRepository.TEMPLATE_ID_REGEX.matches(it) }
            val effectiveType = if (slideType == SlideType.TEMPLATE && safeTemplateId == null) SlideType.TEXT else slideType
            val matchedTemplate = if (effectiveType == SlideType.TEMPLATE) {
                slideTemplatesProvider().firstOrNull { it.id == safeTemplateId }
            } else {
                null
            }
            val safeTemplateData = if (effectiveType == SlideType.TEMPLATE) {
                if (matchedTemplate != null) {
                    TemplateSchema.sanitizeAndMergeDefaults(dto.templateData, matchedTemplate.fields)
                } else {
                    TemplateSchema.sanitizeUntrustedBounded(dto.templateData)
                }
            } else {
                null
            }
            val targetSlideDir = slideImagesDir
            if (effectiveType == SlideType.IMAGE && safeImageFile != null && targetSlideDir != null) {
                val ok = ensureLocalSlideAsset(
                    targetSlideDir = targetSlideDir,
                    fileName = safeImageFile,
                    expectedSha256 = dto.imageSha256,
                    sourcePeer = sourcePeer,
                    groupSecretHex = current.groupSecretHex,
                    selfId = selfId
                )
                if (!ok) missingAssets.add(safeImageFile)
            }
            AnnouncementSlide(
                id = dto.id.trim().ifEmpty { "slide_${UUID.randomUUID()}" },
                type = effectiveType,
                title = dto.title.trim(),
                body = if (effectiveType == SlideType.TEXT || effectiveType == SlideType.TEMPLATE) textBody else dto.body,
                lines = if (effectiveType == SlideType.TEXT || effectiveType == SlideType.TEMPLATE) parsedLines else emptyList(),
                imageFile = if (effectiveType == SlideType.IMAGE) safeImageFile else null,
                durationSeconds = dto.durationSeconds.coerceIn(3, 120),
                enabled = dto.enabled,
                textAlign = align,
                sortOrder = idx,
                templateId = if (effectiveType == SlideType.TEMPLATE) safeTemplateId else null,
                templateData = safeTemplateData
            )
        }
        val rev = contentRepository.slidesFlow.value.revision
        contentRepository.replaceAll(rev, mappedSlides)
        // Review 4 M4 + Review 5 R5-3: Only mark configVersion caught up if all image assets succeeded
        val fullyAdopted = missingAssets.isEmpty()
        if (fullyAdopted) {
            settingsRepository.setConfigVersion(incoming.configVersion)
        }
        val finalVersion = settingsRepository.appSettingsFlow.first().configVersion
        return PeerSyncAckResponse(
            configVersion = finalVersion,
            adopted = fullyAdopted,
            missingAssets = missingAssets
        )
    }

    private suspend fun ensureLocalSlideAsset(
        targetSlideDir: File,
        fileName: String,
        expectedSha256: String?,
        sourcePeer: PeerTvRecord?,
        groupSecretHex: String,
        selfId: String
    ): Boolean {
        if (!PeerAssetValidator.isSafeFileName(fileName)) return false
        targetSlideDir.mkdirs()
        val localFile = File(targetSlideDir, fileName)
        val canonicalDir = targetSlideDir.canonicalPath + File.separator
        if (!localFile.canonicalPath.startsWith(canonicalDir)) return false
        if (localFile.exists() && localFile.isFile) return true
        if (sourcePeer == null || groupSecretHex.isBlank()) return false

        val bytes = peerSyncClient.downloadPeerAsset(
            peer = sourcePeer,
            kind = "slide",
            fileName = fileName,
            groupSecretHex = groupSecretHex,
            selfDeviceId = selfId,
            expectedSha256 = expectedSha256
        ) ?: return false
        if (bytes.isEmpty() || !isLikelyValidImageBytes(bytes)) return false
        return runCatching {
            localFile.writeBytes(bytes)
            true
        }.getOrDefault(false)
    }

    private fun isLikelyValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        // JPEG: FF D8 FF
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        // WEBP: RIFF....WEBP
        val isWebp = bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        return isPng || isJpeg || isWebp
    }

    internal suspend fun retryPendingRotations(selfId: String) {
        if (pendingRotationsByPeerId.isEmpty()) return
        val now = nowMillisProvider()
        for ((peerId, pending) in pendingRotationsByPeerId.entries.toList()) {
            val res = peerSyncClient.rotateSecretOnPeers(
                peers = listOf(pending.peer),
                payload = pending.payload,
                oldGroupSecretHex = pending.oldGroupSecretHex,
                selfDeviceId = selfId
            ).firstOrNull()
            if (res?.status == "delivered") {
                pendingRotationsByPeerId.remove(peerId)
                rotationGaveUpByPeerId.remove(peerId)
            } else if (pending.attempts >= MAX_ROTATION_RETRY_ATTEMPTS) {
                pendingRotationsByPeerId.remove(peerId)
                rotationGaveUpByPeerId[peerId] = PeerRotationStatusDto(
                    deviceId = peerId,
                    state = "gave_up",
                    attempts = pending.attempts,
                    maxAttempts = MAX_ROTATION_RETRY_ATTEMPTS,
                    updatedAtEpochMillis = now
                )
            } else {
                pendingRotationsByPeerId[peerId] = pending.copy(
                    attempts = pending.attempts + 1,
                    updatedAtEpochMillis = now
                )
            }
        }
    }

    suspend fun pullNewerConfigFromPeers() {
        val settings = settingsRepository.appSettingsFlow.first()
        if (settings.groupSecretHex.isBlank() || settings.peerTvs.isEmpty()) return
        val selfId = settingsRepository.ensureDeviceId()

        // Review 6 R6-4 + Review 7 R7-2: Retry any pending secret rotations for previously-offline peers
        retryPendingRotations(selfId)

        val targetSlideDir = slideImagesDir

        for (peer in settings.peerTvs) {
            if (peer.deviceId == selfId) continue
            val now = nowMillisProvider()
            val pulled = peerSyncClient.pullConfigFromPeer(peer, settings.groupSecretHex, selfId).getOrNull()
            if (pulled == null) {
                peerHealthById[peer.deviceId] = PeerHealthDto(
                    deviceId = peer.deviceId,
                    reachable = false,
                    configVersion = peerHealthById[peer.deviceId]?.configVersion,
                    inSync = false,
                    clockSkewSeconds = null,
                    checkedAtEpochMillis = now
                )
                continue
            }
            val latestLocal = settingsRepository.appSettingsFlow.first()
            applyIncomingPeerSync(pulled, latestLocal, authenticatedPeer = peer)

            // Review 4 M4: Retry any missing local image assets even if configVersion already matched
            if (targetSlideDir != null) {
                val slides = contentRepository.slidesFlow.value.slides
                val shaByFile = pulled.slides.mapNotNull { s ->
                    s.imageFile?.let { it to s.imageSha256 }
                }.toMap()
                for (slide in slides) {
                    val fileName = slide.imageFile
                    if (slide.type == SlideType.IMAGE && fileName != null && PeerAssetValidator.isSafeFileName(fileName)) {
                        ensureLocalSlideAsset(
                            targetSlideDir = targetSlideDir,
                            fileName = fileName,
                            expectedSha256 = shaByFile[fileName],
                            sourcePeer = peer,
                            groupSecretHex = latestLocal.groupSecretHex,
                            selfId = selfId
                        )
                    }
                }
            }

            val afterSync = settingsRepository.appSettingsFlow.first()
            val skewSeconds = if (pulled.serverTimeEpochMillis > 0L) {
                (pulled.serverTimeEpochMillis - nowMillisProvider()) / 1000L
            } else null
            peerHealthById[peer.deviceId] = PeerHealthDto(
                deviceId = peer.deviceId,
                reachable = true,
                configVersion = pulled.configVersion,
                inSync = pulled.configVersion == afterSync.configVersion,
                clockSkewSeconds = skewSeconds,
                checkedAtEpochMillis = nowMillisProvider()
            )
        }
    }

    private fun handleServePeerAsset(relative: String): HttpResponse {
        val parts = relative.split("/", limit = 2)
        if (parts.size != 2) return errorResponse(404, "Not Found", "not_found", "Asset not found")
        val kind = parts[0]
        val fileName = parts[1]
        if (!PeerAssetValidator.isSafeFileName(fileName)) {
            return errorResponse(400, "Bad Request", "invalid_file", "Invalid asset filename")
        }
        val dir = when (kind) {
            "slide" -> slideImagesDir
            "logo" -> logoImagesDir
            else -> null
        } ?: return errorResponse(404, "Not Found", "not_found", "Asset directory unavailable")
        val target = File(dir, fileName)
        val canonicalDir = dir.canonicalPath + File.separator
        if (!target.canonicalPath.startsWith(canonicalDir) || !target.exists() || !target.isFile) {
            return errorResponse(404, "Not Found", "not_found", "Asset not found")
        }
        if (target.length() > PeerAssetValidator.MAX_PEER_ASSET_BYTES) {
            return errorResponse(413, "Payload Too Large", "asset_too_large", "Asset exceeds size limit")
        }
        return HttpResponse(200, "OK", "application/octet-stream", target.readBytes())
    }

    private suspend fun applyIncomingPeerNotice(msg: PeerNoticeMessage) {
        if (msg.clear) {
            settingsRepository.setActiveUrgentNotice(null)
            return
        }
        val now = nowMillisProvider()
        val duration = msg.durationMinutes.coerceIn(1, 60)
        val record = UrgentNoticeRecord(
            id = msg.id.ifBlank { "notice_${UUID.randomUUID()}" },
            title = msg.title.trim().take(60).ifBlank { "Urgent Notice" },
            message = msg.message.trim().take(240),
            createdAtEpochMillis = if (msg.createdAtEpochMillis > 0L) msg.createdAtEpochMillis else now,
            durationMinutes = duration,
            // Enforce expiry from LOCAL receive time so clock drift between TVs cannot extend it
            receivedAtEpochMillis = now,
            expiresAtEpochMillis = now + duration * 60_000L,
            originDeviceId = msg.originDeviceId
        )
        if (record.message.isNotBlank()) {
            settingsRepository.setActiveUrgentNotice(record)
        }
    }

    private fun handleGetNotice(settings: AppSettings): HttpResponse {
        val now = nowMillisProvider()
        val notice = settings.activeUrgentNotice?.takeIf { it.isActive(now) }
        return typedJsonResponse(
            200, "OK",
            UrgentNoticeResponse(
                active = notice != null,
                notice = notice,
                remainingMinutes = notice?.remainingMinutes(now) ?: 0L
            )
        )
    }

    private suspend fun handleSendNotice(req: HttpRequest, settings: AppSettings): HttpResponse {
        val body = PhoneControllerJson.decode<UrgentNoticeRequest>(req.body.toString(StandardCharsets.UTF_8))
        val cleanMsg = body.message.trim().take(240)
        if (cleanMsg.isBlank()) {
            return errorResponse(400, "Bad Request", "empty_notice", "Urgent notice message is required")
        }
        val now = nowMillisProvider()
        val selfId = settingsRepository.ensureDeviceId()
        val duration = body.durationMinutes.coerceIn(1, 60)
        val noticeId = body.id?.trim()?.takeIf { it.isNotEmpty() } ?: "notice_${UUID.randomUUID()}"
        val cleanTitle = body.title.trim().take(60).ifBlank { "Urgent Notice" }

        val scope = body.targetScope.uppercase(Locale.ROOT)
        val targetRoom = body.targetRoomGroup?.trim().orEmpty()
        val targetIds = body.targetDeviceIds?.toSet().orEmpty()

        val includeSelf = when (scope) {
            "ROOM" -> targetRoom.isEmpty() || settings.roomGroup.equals(targetRoom, ignoreCase = true)
            "SELECTED" -> targetIds.isEmpty() || selfId in targetIds
            else -> true
        }
        val targetPeers = settings.peerTvs.filter { peer ->
            peer.deviceId != selfId && when (scope) {
                "ROOM" -> targetRoom.isEmpty() || peer.roomGroup.equals(targetRoom, ignoreCase = true)
                "SELECTED" -> peer.deviceId in targetIds
                else -> true
            }
        }

        val deliveries = mutableListOf<PeerDeliveryStatusDto>()
        var localRecord: UrgentNoticeRecord? = null
        if (includeSelf) {
            localRecord = UrgentNoticeRecord(
                id = noticeId,
                title = cleanTitle,
                message = cleanMsg,
                createdAtEpochMillis = now,
                durationMinutes = duration,
                receivedAtEpochMillis = now,
                expiresAtEpochMillis = now + duration * 60_000L,
                originDeviceId = selfId
            )
            settingsRepository.setActiveUrgentNotice(localRecord)
            deliveries.add(
                PeerDeliveryStatusDto(
                    deviceId = selfId,
                    deviceName = settings.deviceName.ifBlank { "This TV" },
                    status = "delivered"
                )
            )
        }

        if (targetPeers.isNotEmpty() && settings.groupSecretHex.isNotBlank()) {
            val peerMsg = PeerNoticeMessage(
                clear = false,
                id = noticeId,
                title = cleanTitle,
                message = cleanMsg,
                createdAtEpochMillis = now,
                durationMinutes = duration,
                originDeviceId = selfId
            )
            deliveries.addAll(peerSyncClient.pushNoticeToPeers(targetPeers, peerMsg, settings.groupSecretHex, selfId))
        }

        return typedJsonResponse(
            200, "OK",
            UrgentNoticeResponse(
                active = localRecord != null,
                notice = localRecord,
                remainingMinutes = localRecord?.remainingMinutes(now) ?: 0L,
                deliveries = deliveries
            )
        )
    }

    private suspend fun handleClearNotice(settings: AppSettings): HttpResponse {
        val selfId = settingsRepository.ensureDeviceId()
        settingsRepository.setActiveUrgentNotice(null)
        val deliveries = mutableListOf(
            PeerDeliveryStatusDto(
                deviceId = selfId,
                deviceName = settings.deviceName.ifBlank { "This TV" },
                status = "delivered"
            )
        )
        val peers = settings.peerTvs.filterNot { it.deviceId == selfId }
        if (peers.isNotEmpty() && settings.groupSecretHex.isNotBlank()) {
            deliveries.addAll(
                peerSyncClient.pushNoticeToPeers(peers, PeerNoticeMessage(clear = true, originDeviceId = selfId), settings.groupSecretHex, selfId)
            )
        }
        return typedJsonResponse(
            200, "OK",
            UrgentNoticeResponse(active = false, notice = null, remainingMinutes = 0L, deliveries = deliveries)
        )
    }

    private fun isRateLimited(remoteAddress: String, now: Long): Boolean {
        val attempts = authAttemptsByIp.computeIfAbsent(remoteAddress) { mutableListOf() }
        attempts.removeAll { now - it > RATE_LIMIT_WINDOW_MILLIS }
        if (attempts.size >= RATE_LIMIT_MAX_AUTH_PER_IP) return true
        attempts.add(now)
        return false
    }

    private suspend fun handleAuthHandshake(req: HttpRequest): HttpResponse = authMutex.withLock {
        val now = nowMillisProvider()
        pruneExpiredSessions(now)
        if (isRateLimited(req.remoteAddress, now)) {
            return@withLock errorResponse(429, "Too Many Requests", "rate_limited", "Too many requests; slow down")
        }
        val body = PhoneControllerJson.decode<AuthHandshakeRequest>(req.body.toString(StandardCharsets.UTF_8))
        val clientPubB64 = body.clientPublicKeyBase64.trim()
        val clientNonceHex = body.clientNonceHex.trim()
        val clientPubBytes = try {
            Base64.getDecoder().decode(clientPubB64)
        } catch (_: Exception) {
            return@withLock errorResponse(400, "Bad Request", "invalid_handshake", "Invalid client public key")
        }
        if (clientPubBytes.isEmpty() || clientNonceHex.length !in 16..128) {
            return@withLock errorResponse(400, "Bad Request", "invalid_handshake", "Invalid handshake parameters")
        }

        pendingHandshakes.entries.removeIf { now > it.value.expiresAtEpochMillis }
        if (pendingHandshakes.size >= MAX_PENDING_HANDSHAKES) {
            val oldest = pendingHandshakes.entries.minByOrNull { it.value.expiresAtEpochMillis }?.key
            if (oldest != null) pendingHandshakes.remove(oldest)
        }

        val serverKp = PhoneSessionCrypto.generateKeyPair()
        val sharedSecret = try {
            PhoneSessionCrypto.computeSharedSecret(serverKp.privateKey, clientPubBytes)
        } catch (_: Exception) {
            return@withLock errorResponse(400, "Bad Request", "invalid_handshake", "Rejected client public key")
        }
        val challengeId = PhoneSessionCrypto.randomHex(16)
        val serverNonceHex = PhoneSessionCrypto.randomHex(16)
        val serverPubB64 = serverKp.publicKeySpkiBase64
        val (identityPubB64, identityPrivB64) = settingsRepository.ensureDeviceEcKeyPair()
        if (identityPubB64.isBlank() || identityPrivB64.isBlank()) {
            return@withLock errorResponse(503, "Service Unavailable", "identity_unavailable", "TV identity keys unavailable")
        }
        val identityFingerprint = PeerJoinCrypto.keyFingerprint(identityPubB64)
        val identityFingerprintV2 = PeerJoinCrypto.keyFingerprintV2(identityPubB64)
        val identityDisplayFingerprint = PeerJoinCrypto.displayKeyFingerprint(identityPubB64)
        val transcript = PhoneSessionCrypto.buildHandshakeTranscript(
            challengeId = challengeId,
            clientPublicKeyBase64 = clientPubB64,
            clientNonceHex = clientNonceHex,
            serverPublicKeyBase64 = serverPubB64,
            serverNonceHex = serverNonceHex,
            identityPublicKeyBase64 = identityPubB64
        )
        val handshakeSignatureBase64 = PhoneSessionCrypto.signHandshakeTranscript(identityPrivB64, transcript)
        val keys = PhoneSessionCrypto.deriveHandshakeKeys(
            sharedSecret = sharedSecret,
            transcriptBytes = transcript
        )
        pendingHandshakes[challengeId] = PendingHandshake(
            challengeId = challengeId,
            keys = keys,
            clientPublicKeyBase64 = clientPubB64,
            serverPublicKeyBase64 = serverPubB64,
            identityPublicKeyBase64 = identityPubB64,
            expiresAtEpochMillis = now + HANDSHAKE_TTL_MILLIS
        )
        typedJsonResponse(
            200, "OK",
            AuthHandshakeResponse(
                protocolVersion = PhoneSessionCrypto.PROTOCOL_VERSION,
                challengeId = challengeId,
                serverPublicKeyBase64 = serverPubB64,
                serverNonceHex = serverNonceHex,
                identityPublicKeyBase64 = identityPubB64,
                identityFingerprint = identityFingerprint,
                identityFingerprintV2 = identityFingerprintV2,
                identityDisplayFingerprint = identityDisplayFingerprint,
                handshakeSignatureBase64 = handshakeSignatureBase64
            )
        )
    }

    private fun consumeHandshake(challengeId: String, now: Long): PendingHandshake? {
        if (challengeId.isBlank()) return null
        val pending = pendingHandshakes.remove(challengeId) ?: return null
        if (now > pending.expiresAtEpochMillis) return null
        return pending
    }

    private fun createActiveSession(deviceId: String, authType: String, now: Long): ActiveSession {
        activeSessions.entries.removeIf { entry ->
            val expired = now > entry.value.expiresAtEpochMillis
            if (expired) seenNoncesBySession.remove(entry.key)
            expired
        }
        while (activeSessions.size >= MAX_ACTIVE_SESSIONS) {
            val oldest = activeSessions.entries.minByOrNull { it.value.expiresAtEpochMillis }?.key ?: break
            activeSessions.remove(oldest)
            seenNoncesBySession.remove(oldest)
        }
        val sessionId = PhoneSessionCrypto.randomHex(16)
        val sessionKey = PhoneSessionCrypto.randomBytes(PhoneSessionCrypto.KEY_BYTES)
        val session = ActiveSession(
            sessionId = sessionId,
            sessionKey = sessionKey,
            sessionKeys = PhoneSessionCrypto.deriveSessionKeys(sessionKey, sessionId),
            deviceId = deviceId,
            authType = authType,
            expiresAtEpochMillis = now + PASSWORD_SESSION_TTL_MILLIS
        )
        activeSessions[sessionId] = session
        return session
    }

    private fun buildPairCookieHeader(rawToken: String, expiryDays: Int): String {
        val maxAgeSec = if (expiryDays <= 0) 365L * 24L * 60L * 60L else expiryDays.toLong() * 24L * 60L * 60L
        return "$PAIR_COOKIE_NAME=$rawToken; Path=/api/v1/auth; HttpOnly; Secure; SameSite=Strict; Max-Age=$maxAgeSec"
    }

    private fun clearPairCookieHeader(): String =
        "$PAIR_COOKIE_NAME=; Path=/api/v1/auth; HttpOnly; Secure; SameSite=Strict; Max-Age=0"

    private fun extractCookieValue(req: HttpRequest, cookieName: String): String {
        val rawCookie = req.headers["cookie"] ?: return ""
        return rawCookie.split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("$cookieName=") }
            ?.substringAfter('=')
            ?.trim()
            .orEmpty()
    }

    private inline fun <reified T> encryptedHandshakeResponse(
        handshake: PendingHandshake,
        aad: String,
        payload: T,
        extraHeaders: Map<String, String> = emptyMap()
    ): HttpResponse {
        val plainBytes = PhoneControllerJson.encode(payload).toByteArray(StandardCharsets.UTF_8)
        val sealed = PhoneSessionCrypto.seal(
            encKey = handshake.keys.respEncKey,
            aad = aad,
            plaintext = plainBytes
        )
        return typedJsonResponse(
            200, "OK",
            EncryptedAuthEnvelope(
                challengeId = handshake.challengeId,
                ivBase64 = sealed.ivBase64,
                ciphertextBase64 = sealed.ciphertextBase64
            )
        ).copy(extraHeaders = extraHeaders)
    }

    private suspend fun handlePasswordAuth(req: HttpRequest): HttpResponse {
        val now = nowMillisProvider()
        val envelope = PhoneControllerJson.decode<EncryptedAuthEnvelope>(req.body.toString(StandardCharsets.UTF_8))
        if (envelope.challengeId.isBlank() || envelope.ivBase64.isBlank() || envelope.ciphertextBase64.isBlank()) {
            return errorResponse(
                400, "Bad Request",
                "encrypted_payload_required",
                "Sign-in requires an encrypted handshake envelope"
            )
        }
        val (handshake, lockState) = authMutex.withLock {
            pruneExpiredSessions(now)
            if (isRateLimited(req.remoteAddress, now)) {
                return@handlePasswordAuth errorResponse(
                    429, "Too Many Requests",
                    "rate_limited",
                    "Too many login attempts from this device. Try again in a minute."
                )
            }
            if (globalRemoteLockedUntilEpochMillis > now) {
                val rem = (((globalRemoteLockedUntilEpochMillis - now) + 999L) / 1000L).toInt().coerceAtLeast(1)
                return@handlePasswordAuth typedJsonResponse(
                    429, "Too Many Requests",
                    ApiErrorResponse(
                        error = "locked_out",
                        message = "Remote login temporarily locked. Try again in $rem seconds.",
                        remainingSeconds = rem
                    )
                )
            }
            val ls = remoteLockoutByIp[req.remoteAddress] ?: RemotePinLockoutState()
            if (now < ls.lockedUntilEpochMillis) {
                val rem = (((ls.lockedUntilEpochMillis - now) + 999L) / 1000L).toInt().coerceAtLeast(1)
                return@handlePasswordAuth typedJsonResponse(
                    429, "Too Many Requests",
                    ApiErrorResponse(
                        error = "locked_out",
                        message = "Remote login locked. Try again in $rem seconds.",
                        remainingSeconds = rem
                    )
                )
            }
            val hs = consumeHandshake(envelope.challengeId, now)
                ?: return@handlePasswordAuth errorResponse(
                    401, "Unauthorized",
                    "invalid_challenge",
                    "Sign-in handshake expired or already used; retry"
                )
            hs to ls
        }

        val plainBytes = try {
            PhoneSessionCrypto.open(
                encKey = handshake.keys.reqEncKey,
                aad = "POST:/api/v1/auth:${handshake.challengeId}",
                ivBase64 = envelope.ivBase64,
                ciphertextBase64 = envelope.ciphertextBase64
            )
        } catch (_: Exception) {
            return errorResponse(401, "Unauthorized", "decryption_failed", "Encrypted sign-in payload failed authentication")
        }

        val authReq = PhoneControllerJson.decode<AuthRequest>(plainBytes.toString(StandardCharsets.UTF_8))
        if (!PinHasher.validateWebPasswordFormat(authReq.password)) {
            return errorResponse(
                400, "Bad Request",
                "invalid_password",
                "Password must be at least ${PinHasher.MIN_WEB_PASSWORD_LENGTH} characters."
            )
        }

        val settings = settingsRepository.appSettingsFlow.first()
        val requestedDeviceId = authReq.deviceId.trim()
        val candidates = settings.pairedDevices.filter { dev ->
            !dev.isRevoked && !dev.isExpired(now, settings.pairedTokenExpiryDays) && dev.hasPassword &&
                (requestedDeviceId.isEmpty() || dev.deviceId == requestedDeviceId)
        }
        if (candidates.isEmpty()) {
            return errorResponse(
                403, "Forbidden",
                "web_password_not_set",
                "No paired phone has a password set yet. Pair from TV Settings → PIN & Remote → Pair Phone first."
            )
        }

        // Run PBKDF2 password verification OUTSIDE authMutex.
        val matched = candidates.firstOrNull { dev ->
            PinHasher.verifyWebPassword(
                enteredPassword = authReq.password,
                saltHex = dev.passwordSaltHex,
                hashHex = dev.passwordHashHex,
                nowEpochMillis = now,
                currentFailedAttempts = 0,
                lockedUntilEpochMillis = 0L
            ) is PinVerifyResult.Success
        }

        if (matched == null) {
            val left = authMutex.withLock {
                val latest = remoteLockoutByIp[req.remoteAddress] ?: lockState
                val nextLock = PinHasher.calculateLockout(latest.failedAttempts, now)
                remoteLockoutByIp[req.remoteAddress] = RemotePinLockoutState(
                    failedAttempts = nextLock.newFailedAttempts,
                    lockedUntilEpochMillis = nextLock.lockedUntilEpochMillis,
                    lastAttemptEpochMillis = now
                )
                globalRemoteFailedAttempts++
                if (globalRemoteFailedAttempts >= GLOBAL_PIN_LOCKOUT_THRESHOLD) {
                    globalRemoteLockedUntilEpochMillis = now + GLOBAL_PIN_LOCKOUT_MILLIS
                    globalRemoteFailedAttempts = 0
                }
                (PinHasher.MAX_FAILED_ATTEMPTS_BEFORE_LOCK - nextLock.newFailedAttempts).coerceAtLeast(0)
            }
            return typedJsonResponse(
                401, "Unauthorized",
                ApiErrorResponse(
                    error = "invalid_password",
                    message = "Incorrect password ($left attempts remaining)",
                    attemptsLeft = left
                )
            )
        }

        val session = authMutex.withLock {
            remoteLockoutByIp.remove(req.remoteAddress)
            globalRemoteFailedAttempts = 0
            globalRemoteLockedUntilEpochMillis = 0L
            createActiveSession(matched.deviceId, "PASSWORD_SESSION", now)
        }
        settingsRepository.touchPairedDeviceLastSeen(matched.deviceId, now)

        return encryptedHandshakeResponse(
            handshake = handshake,
            aad = "RESP:/api/v1/auth:${handshake.challengeId}",
            payload = AuthResponse(
                token = "",
                deviceId = matched.deviceId,
                deviceName = matched.deviceName,
                expiresInSeconds = PASSWORD_SESSION_TTL_MILLIS / 1000L,
                sessionId = session.sessionId,
                sessionKeyBase64 = Base64.getEncoder().encodeToString(session.sessionKey)
            )
        )
    }

    private suspend fun handleResumeSession(req: HttpRequest): HttpResponse = authMutex.withLock {
        val now = nowMillisProvider()
        pruneExpiredSessions(now)
        if (isRateLimited(req.remoteAddress, now)) {
            return@withLock errorResponse(429, "Too Many Requests", "rate_limited", "Too many requests")
        }
        val envelope = PhoneControllerJson.decode<EncryptedAuthEnvelope>(req.body.toString(StandardCharsets.UTF_8))
        if (envelope.challengeId.isBlank() || envelope.ivBase64.isBlank() || envelope.ciphertextBase64.isBlank()) {
            return@withLock errorResponse(
                400, "Bad Request",
                "encrypted_payload_required",
                "Session resume requires an encrypted handshake envelope"
            )
        }
        val handshake = consumeHandshake(envelope.challengeId, now)
            ?: return@withLock errorResponse(
                401, "Unauthorized",
                "invalid_challenge",
                "Handshake expired or already used; retry"
            )
        val plainBytes = try {
            PhoneSessionCrypto.open(
                encKey = handshake.keys.reqEncKey,
                aad = "POST:/api/v1/auth/resume:${handshake.challengeId}",
                ivBase64 = envelope.ivBase64,
                ciphertextBase64 = envelope.ciphertextBase64
            )
        } catch (_: Exception) {
            return@withLock errorResponse(401, "Unauthorized", "decryption_failed", "Encrypted resume payload failed authentication")
        }

        val body = PhoneControllerJson.decode<ResumeSessionRequest>(plainBytes.toString(StandardCharsets.UTF_8))
        val cookieToken = extractCookieValue(req, PAIR_COOKIE_NAME)
        val rawToken = cookieToken.ifBlank { body.token.trim() }
        val settings = settingsRepository.appSettingsFlow.first()
        val paired = PairingManager.findMatchingActiveDevice(
            rawToken = rawToken,
            devices = settings.pairedDevices,
            nowEpochMillis = now,
            expiryDays = settings.pairedTokenExpiryDays
        ) ?: return@withLock errorResponse(401, "Unauthorized", "unauthorized", "Paired device token invalid or revoked")

        val session = createActiveSession(paired.deviceId, "PAIRED", now)
        settingsRepository.touchPairedDeviceLastSeen(paired.deviceId, now)
        val cookieHeaders = if (cookieToken.isBlank() && rawToken.isNotBlank()) {
            mapOf("Set-Cookie" to buildPairCookieHeader(rawToken, settings.pairedTokenExpiryDays))
        } else {
            emptyMap()
        }
        encryptedHandshakeResponse(
            handshake = handshake,
            aad = "RESP:/api/v1/auth/resume:${handshake.challengeId}",
            payload = AuthResponse(
                token = "",
                deviceId = paired.deviceId,
                deviceName = paired.deviceName,
                expiresInSeconds = PASSWORD_SESSION_TTL_MILLIS / 1000L,
                sessionId = session.sessionId,
                sessionKeyBase64 = Base64.getEncoder().encodeToString(session.sessionKey)
            ),
            extraHeaders = cookieHeaders
        )
    }

    private suspend fun handleSetWebPassword(
        req: HttpRequest,
        authCtx: AuthContext,
        settings: AppSettings
    ): HttpResponse = authMutex.withLock {
        val device = authCtx.device

        val now = nowMillisProvider()
        val body = PhoneControllerJson.decode<SetWebPasswordRequest>(req.body.toString(StandardCharsets.UTF_8))
        if (!PinHasher.validateWebPasswordFormat(body.newPassword)) {
            return errorResponse(
                400, "Bad Request",
                "invalid_password",
                "Password must be ${PinHasher.MIN_WEB_PASSWORD_LENGTH}–${PinHasher.MAX_WEB_PASSWORD_LENGTH} characters."
            )
        }

        if (device.hasPassword) {
            if (globalRemoteLockedUntilEpochMillis > now) {
                val remainingSeconds = (((globalRemoteLockedUntilEpochMillis - now) + 999L) / 1000L).toInt()
                return typedJsonResponse(
                    429, "Too Many Requests",
                    ApiErrorResponse(
                        error = "locked_out",
                        message = "Temporarily locked. Try again in $remainingSeconds seconds.",
                        remainingSeconds = remainingSeconds
                    )
                )
            }
            val ipState = remoteLockoutByIp[req.remoteAddress] ?: RemotePinLockoutState()
            val verify = PinHasher.verifyWebPassword(
                enteredPassword = body.currentPassword,
                saltHex = device.passwordSaltHex,
                hashHex = device.passwordHashHex,
                nowEpochMillis = now,
                currentFailedAttempts = ipState.failedAttempts,
                lockedUntilEpochMillis = ipState.lockedUntilEpochMillis
            )
            when (verify) {
                is PinVerifyResult.Success -> {
                    remoteLockoutByIp.remove(req.remoteAddress)
                    globalRemoteFailedAttempts = 0
                    globalRemoteLockedUntilEpochMillis = 0L
                }

                is PinVerifyResult.Incorrect -> {
                    val lockout = PinHasher.calculateLockout(ipState.failedAttempts, now)
                    remoteLockoutByIp[req.remoteAddress] = RemotePinLockoutState(
                        failedAttempts = lockout.newFailedAttempts,
                        lockedUntilEpochMillis = lockout.lockedUntilEpochMillis,
                        lastAttemptEpochMillis = now
                    )
                    return typedJsonResponse(
                        401, "Unauthorized",
                        ApiErrorResponse(
                            error = "invalid_password",
                            message = "Current password is incorrect (${verify.attemptsLeftBeforeLockout} attempts remaining).",
                            attemptsLeft = verify.attemptsLeftBeforeLockout
                        )
                    )
                }

                is PinVerifyResult.LockedOut -> {
                    return typedJsonResponse(
                        429, "Too Many Requests",
                        ApiErrorResponse(
                            error = "locked_out",
                            message = "Too many attempts. Try again in ${verify.remainingSeconds} seconds.",
                            remainingSeconds = verify.remainingSeconds
                        )
                    )
                }

                is PinVerifyResult.InvalidFormat -> {
                    return errorResponse(400, "Bad Request", "invalid_password", "Enter your current password.")
                }

                is PinVerifyResult.ResetRequired -> {
                    // Corrupted stored hash — allow authenticated paired phone to overwrite it
                }
            }
        }

        settingsRepository.setPairedDevicePassword(device.deviceId, body.newPassword, now)
        val keepSessionId = authCtx.session.sessionId
        activeSessions.entries.removeIf { (sid, sess) ->
            val remove = sess.deviceId == device.deviceId && sid != keepSessionId
            if (remove) seenNoncesBySession.remove(sid)
            remove
        }
        pushRevocationToPeersAsync()
        typedJsonResponse(200, "OK", SetWebPasswordResponse(webPasswordConfigured = true))
    }

    private fun pruneExpiredSessions(now: Long) {
        pendingHandshakes.entries.removeIf { now > it.value.expiresAtEpochMillis }
        activeSessions.entries.removeIf { entry ->
            val expired = now > entry.value.expiresAtEpochMillis
            if (expired) seenNoncesBySession.remove(entry.key)
            expired
        }
        val ipIterator = authAttemptsByIp.entries.iterator()
        while (ipIterator.hasNext()) {
            val entry = ipIterator.next()
            entry.value.removeAll { now - it > RATE_LIMIT_WINDOW_MILLIS }
            if (entry.value.isEmpty()) {
                ipIterator.remove()
            }
        }
        val lockoutIterator = remoteLockoutByIp.entries.iterator()
        while (lockoutIterator.hasNext()) {
            val state = lockoutIterator.next().value
            if (state.lockedUntilEpochMillis <= now && now - state.lastAttemptEpochMillis > LOCKOUT_STALE_PRUNE_MILLIS) {
                lockoutIterator.remove()
            }
        }
    }

    private fun hasFreshSessionHeaders(headers: Map<String, String>): Boolean {
        val sessionId = headers["x-salatsign-session"]?.trim() ?: return false
        val ts = headers["x-salatsign-ts"]?.trim()?.toLongOrNull() ?: return false
        val nonce = headers["x-salatsign-nonce"]?.trim() ?: return false
        val sig = headers["x-salatsign-sig"]?.trim() ?: return false
        if (sessionId.isBlank() || nonce.length !in 16..128 || sig.length != 64) return false
        val now = nowMillisProvider()
        if (kotlin.math.abs(now - ts) > SESSION_TIMESTAMP_SKEW_MILLIS) return false
        val session = activeSessions[sessionId] ?: return false
        if (now > session.expiresAtEpochMillis) {
            activeSessions.remove(sessionId)
            seenNoncesBySession.remove(sessionId)
            return false
        }
        return true
    }

    private fun isTokenLikelyAuthenticatedForBodyLimit(headers: Map<String, String>): Boolean {
        if (!headers[PeerHmacAuth.HEADER_SIGNATURE].isNullOrBlank()) return true
        return hasFreshSessionHeaders(headers)
    }

    private suspend fun authenticate(req: HttpRequest, settings: AppSettings): AuthContext? {
        val sessionId = req.headers["x-salatsign-session"]?.trim() ?: return null
        val tsRaw = req.headers["x-salatsign-ts"]?.trim() ?: return null
        val nonce = req.headers["x-salatsign-nonce"]?.trim() ?: return null
        val sig = req.headers["x-salatsign-sig"]?.trim()?.lowercase(Locale.ROOT) ?: return null
        if (sessionId.isBlank() || nonce.length !in 16..128 || sig.length != 64) return null

        val ts = tsRaw.toLongOrNull() ?: return null
        val now = nowMillisProvider()
        if (kotlin.math.abs(now - ts) > SESSION_TIMESTAMP_SKEW_MILLIS) return null

        val session = activeSessions[sessionId] ?: return null
        if (now > session.expiresAtEpochMillis) {
            activeSessions.remove(sessionId)
            seenNoncesBySession.remove(sessionId)
            return null
        }

        val bodySha256Hex = PhoneSessionCrypto.sha256Hex(req.body)
        val expectedSig = PhoneSessionCrypto.computeRequestSignature(
            sigMacKey = session.sessionKeys.sigMacKey,
            method = req.method.uppercase(Locale.ROOT),
            pathWithQuery = req.pathWithQuery,
            timestampMillis = tsRaw,
            nonceHex = nonce,
            bodySha256Hex = bodySha256Hex
        )
        if (!MessageDigest.isEqual(
                sig.toByteArray(StandardCharsets.US_ASCII),
                expectedSig.toByteArray(StandardCharsets.US_ASCII)
            )
        ) {
            return null
        }

        val sessionNonces = seenNoncesBySession.computeIfAbsent(sessionId) { ConcurrentHashMap() }
        sessionNonces.entries.removeIf { now > it.value }
        if (sessionNonces.containsKey(nonce) || sessionNonces.size >= MAX_SEEN_NONCES_PER_SESSION) {
            return null
        }
        if (sessionNonces.putIfAbsent(nonce, now + SESSION_NONCE_TTL_MILLIS) != null) {
            return null
        }

        val activeDev = settings.pairedDevices.firstOrNull {
            it.deviceId == session.deviceId && !it.isRevoked && !it.isExpired(now, settings.pairedTokenExpiryDays)
        }
        if (activeDev == null) {
            activeSessions.remove(sessionId)
            seenNoncesBySession.remove(sessionId)
            return null
        }

        val lastTouch = lastTouchByDeviceId[activeDev.deviceId] ?: 0L
        if (now - lastTouch >= 60_000L) {
            lastTouchByDeviceId[activeDev.deviceId] = now
            settingsRepository.touchPairedDeviceLastSeen(activeDev.deviceId, now)
        }
        return AuthContext(session = session, device = activeDev, requestTs = tsRaw, requestNonce = nonce)
    }

    private fun buildSettingsDto(
        s: AppSettings,
        deviceId: String
    ): SettingsResponse {
        val now = nowMillisProvider()
        val manualUntil = s.silentScreen.manualSilentUntilEpochMillis
        val manualActive = manualUntil > now
        val dailySilentMap = listOf(Prayer.SUBUH, Prayer.ZUHUR, Prayer.ASHR, Prayer.MAGRIB, Prayer.ISYA).associate { p ->
            val cfg = s.silentScreen.dailyPrayers[p] ?: PrayerSilentConfig()
            p.name to DailySilentPrayerDto(
                enabled = cfg.enabled,
                anchor = cfg.anchor.name,
                leadMinutes = cfg.leadMinutes,
                durationMinutes = cfg.durationMinutes
            )
        }
        return SettingsResponse(
            deviceId = deviceId,
            deviceName = s.deviceName,
            roomGroup = s.roomGroup,
            configVersion = s.configVersion,
            mosqueName = s.mosqueName,
            mosqueSubtitle = s.mosqueSubtitle,
            mosqueLogoUri = s.mosqueLogoUri,
            mosqueIconPreset = s.mosqueIconPreset.name,
            mosqueFontPreset = s.mosqueFontPreset.name,
            appLanguage = s.appLanguage.name,
            cityName = s.cityName,
            latitude = s.latitude,
            longitude = s.longitude,
            zoneId = s.zoneId,
            calculationMethodName = s.calculationMethodName,
            madhab = s.madhab,
            highLatitudeRule = s.highLatitudeRule,
            offsetSubuh = s.offsetSubuh,
            offsetSunrise = s.offsetSunrise,
            offsetZuhur = s.offsetZuhur,
            offsetAshr = s.offsetAshr,
            offsetMagrib = s.offsetMagrib,
            offsetIsya = s.offsetIsya,
            themeMode = s.themeMode.name,
            scheduleDurationSeconds = s.scheduleDurationSeconds,
            returnToScheduleAfterEachSlide = s.returnToScheduleAfterEachSlide,
            slideRotationOrder = s.slideRotationOrder,
            hijriOffsetDays = s.hijriOffsetDays,
            hijriChangeAtMidnight = s.hijriChangeAtMidnight,
            is24HourFormat = s.is24HourFormat,
            showArabicPrayerNames = s.showArabicPrayerNames,
            showStrikeHighlight = s.showStrikeHighlight,
            jumuahMode = s.jumuahMode.name,
            jumuahTimes = s.jumuahTimes,
            iqamahSubuh = s.iqamahSubuh,
            iqamahZuhur = s.iqamahZuhur,
            iqamahAshr = s.iqamahAshr,
            iqamahMagrib = s.iqamahMagrib,
            iqamahIsya = s.iqamahIsya,
            islamicCalendarSlideEnabled = s.islamicCalendarSlideEnabled,
            islamicCalendarSlideDurationSeconds = s.islamicCalendarSlideDurationSeconds,
            enabledIslamicEventIds = s.enabledIslamicEventIds.sorted(),
            quranVerseEnabled = s.quranVerseEnabled,
            quranShowTranslation = s.quranShowTranslation,
            quranVerseDurationSeconds = s.quranVerseDurationSeconds,
            silentJumuahEnabled = s.silentScreen.jumuahEnabled,
            silentJumuahLeadMinutes = s.silentScreen.jumuahLeadMinutes,
            silentJumuahDurationMinutes = s.silentScreen.jumuahDurationMinutes,
            silentDailyPrayers = dailySilentMap,
            manualSilentUntilEpochMillis = if (manualActive) manualUntil else 0L,
            manualSilentActive = manualActive,
            manualSilentRemainingMinutes = if (manualActive) (((manualUntil - now) + 59_999L) / 60_000L) else 0L
        )
    }

    private fun slideToDto(slide: AnnouncementSlide): SlideDto {
        val sha256 = slide.imageFile?.takeIf { PeerAssetValidator.isSafeFileName(it) }?.let { fileName ->
            val dir = slideImagesDir ?: return@let null
            val f = File(dir, fileName)
            if (f.exists() && f.isFile && f.length() <= PeerAssetValidator.MAX_PEER_ASSET_BYTES) {
                val len = f.length()
                val mtime = f.lastModified()
                val cached = slideSha256Cache[fileName]
                if (cached != null && cached.first == len && cached.second == mtime) {
                    cached.third
                } else {
                    runCatching { PeerAssetValidator.sha256Hex(f.readBytes()) }.getOrNull()?.also { hash ->
                        slideSha256Cache[fileName] = Triple(len, mtime, hash)
                    }
                }
            } else null
        }
        return SlideDto(
            id = slide.id,
            type = slide.type.name,
            title = slide.title,
            body = slide.body,
            lines = slide.effectiveLines().map { line ->
                SlideLineDto(text = line.text, align = line.align.name, fontSize = line.fontSize.name)
            },
            imageFile = slide.imageFile,
            imageSha256 = sha256,
            durationSeconds = slide.durationSeconds,
            enabled = slide.enabled,
            textAlign = slide.textAlign.name,
            sortOrder = slide.sortOrder,
            templateId = slide.templateId,
            templateData = slide.templateData
        )
    }

    private suspend fun handleGetFullConfig(): HttpResponse {
        val deviceId = settingsRepository.ensureDeviceId()
        val s = settingsRepository.appSettingsFlow.first()
        val slides = contentRepository.slidesFlow.value.slides.map(::slideToDto)
        return typedJsonResponse(
            200, "OK",
            FullConfigResponse(
                apiVersion = ApiConstants.API_VERSION,
                configVersion = s.configVersion,
                deviceId = deviceId,
                deviceName = s.deviceName,
                roomGroup = s.roomGroup,
                settings = buildSettingsDto(s, deviceId),
                slides = slides
            ),
            etag = "\"${s.configVersion}\""
        )
    }

    private suspend fun handlePutFullConfig(req: HttpRequest): HttpResponse {
        val current = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, current.configVersion)?.let { return it }

        val writeReq = PhoneControllerJson.decode<FullConfigWriteRequest>(req.body.toString(StandardCharsets.UTF_8))

        writeReq.settings?.let { patch ->
            applySettingsPatch(patch, current, bumpVersion = false)?.let { return it }
        }

        writeReq.slides?.let { incomingSlides ->
            val currentSettings = settingsRepository.appSettingsFlow.first()
            val enabledBuiltIns = BuiltInSlideRegistry.registrationsFor(currentSettings).count { it.enabled }
            val enabledAnnouncements = incomingSlides.count { it.enabled }
            if (SlideBudget.usedSlots(enabledAnnouncements, enabledBuiltIns) > SlideBudget.MAX_ROTATION_SLIDES) {
                return errorResponse(
                    409, "Conflict",
                    "slide_limit_reached",
                    "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
                )
            }
            val mapped = incomingSlides.mapIndexed { idx, dto ->
                val slideType = runCatching { SlideType.valueOf(dto.type.uppercase(Locale.ROOT)) }.getOrDefault(SlideType.TEXT)
                val parsedLines = parseSlideLineDtos(dto.lines)
                val textBody = if (parsedLines.isNotEmpty()) parsedLines.joinToString("\n") { it.text } else dto.body.trim()
                val align = runCatching { SlideTextAlign.valueOf(dto.textAlign.uppercase(Locale.ROOT)) }.getOrNull()
                    ?: parsedLines.firstOrNull()?.align
                    ?: SlideTextAlign.CENTER
                val safeImageFile = dto.imageFile?.trim()?.takeIf { it.isNotEmpty() }
                if (safeImageFile != null && !PeerAssetValidator.isSafeFileName(safeImageFile)) {
                    return errorResponse(400, "Bad Request", "invalid_image_file", "Invalid slide image filename")
                }
                val safeTemplateId = dto.templateId?.trim()?.takeIf { ContentRepository.TEMPLATE_ID_REGEX.matches(it) }
                val effectiveType = if (slideType == SlideType.TEMPLATE && safeTemplateId == null) SlideType.TEXT else slideType
                val matchedTemplate = if (effectiveType == SlideType.TEMPLATE) {
                    slideTemplatesProvider().firstOrNull { it.id == safeTemplateId }
                } else {
                    null
                }
                val safeTemplateData = if (effectiveType == SlideType.TEMPLATE) {
                    if (matchedTemplate != null) {
                        TemplateSchema.sanitizeAndMergeDefaults(dto.templateData, matchedTemplate.fields)
                    } else {
                        TemplateSchema.sanitizeUntrustedBounded(dto.templateData)
                    }
                } else {
                    null
                }
                AnnouncementSlide(
                    id = dto.id.trim().ifEmpty { "slide_${UUID.randomUUID()}" },
                    type = effectiveType,
                    title = dto.title.trim(),
                    body = if (effectiveType == SlideType.TEXT || effectiveType == SlideType.TEMPLATE) textBody else dto.body,
                    lines = if (effectiveType == SlideType.TEXT || effectiveType == SlideType.TEMPLATE) parsedLines else emptyList(),
                    imageFile = if (effectiveType == SlideType.IMAGE) safeImageFile else null,
                    durationSeconds = dto.durationSeconds.coerceIn(3, 120),
                    enabled = dto.enabled,
                    textAlign = align,
                    sortOrder = idx,
                    templateId = if (effectiveType == SlideType.TEMPLATE) safeTemplateId else null,
                    templateData = safeTemplateData
                )
            }
            val rev = contentRepository.slidesFlow.value.revision
            val res = contentRepository.replaceAll(rev, mapped)
            if (res.isFailure) {
                return errorResponse(400, "Bad Request", "replace_failed", res.exceptionOrNull()?.message ?: "Failed to replace slides")
            }
        }

        settingsRepository.bumpConfigVersion()
        return handleGetFullConfig()
    }

    private suspend fun handleGetSettings(): HttpResponse {
        val deviceId = settingsRepository.ensureDeviceId()
        val s = settingsRepository.appSettingsFlow.first()
        return typedJsonResponse(200, "OK", buildSettingsDto(s, deviceId), etag = "\"${s.configVersion}\"")
    }

    private suspend fun handleStartManualSilent(req: HttpRequest): HttpResponse {
        val body = PhoneControllerJson.decode<ManualSilentStartRequest>(req.body.toString(StandardCharsets.UTF_8))
        val durationMinutes = body.durationMinutes.coerceIn(1, 120)
        val until = nowMillisProvider() + durationMinutes * 60_000L
        settingsRepository.setManualSilentUntil(until)
        return typedJsonResponse(
            200, "OK",
            ManualSilentResponse(
                manualSilentActive = true,
                manualSilentUntilEpochMillis = until,
                manualSilentRemainingMinutes = durationMinutes.toLong(),
                durationMinutes = durationMinutes
            )
        )
    }

    private suspend fun handleStopManualSilent(): HttpResponse {
        settingsRepository.setManualSilentUntil(0L)
        return typedJsonResponse(
            200, "OK",
            ManualSilentResponse(
                manualSilentActive = false,
                manualSilentUntilEpochMillis = 0L,
                manualSilentRemainingMinutes = 0L
            )
        )
    }

    private suspend fun handlePatchSettings(req: HttpRequest): HttpResponse {
        val current = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, current.configVersion)?.let { return it }

        val patch = PhoneControllerJson.decode<SettingsPatchRequest>(req.body.toString(StandardCharsets.UTF_8))
        applySettingsPatch(patch, current, bumpVersion = true)?.let { return it }
        return handleGetSettings()
    }

    private suspend fun applySettingsPatch(
        patch: SettingsPatchRequest,
        current: AppSettings,
        bumpVersion: Boolean
    ): HttpResponse? {
        // Enforce 6-slide rotation budget if enabling built-in slides via PATCH
        val wantCalEnabled = patch.islamicCalendarSlideEnabled
        val wantQuranEnabled = patch.quranVerseEnabled
        if (wantCalEnabled == true || wantQuranEnabled == true) {
            val enabledAnnouncements = contentRepository.slidesFlow.value.slides.count { it.enabled }
            val nextCal = wantCalEnabled ?: current.islamicCalendarSlideEnabled
            val nextQuran = wantQuranEnabled ?: current.quranVerseEnabled
            val nextBuiltIns = (if (nextCal) 1 else 0) + (if (nextQuran) 1 else 0)
            val currentBuiltIns = (if (current.islamicCalendarSlideEnabled) 1 else 0) + (if (current.quranVerseEnabled) 1 else 0)
            if (nextBuiltIns > currentBuiltIns &&
                SlideBudget.usedSlots(enabledAnnouncements, nextBuiltIns) > SlideBudget.MAX_ROTATION_SLIDES
            ) {
                return errorResponse(
                    409, "Conflict",
                    "slide_limit_reached",
                    "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
                )
            }
        }

        if (patch.deviceName != null || patch.roomGroup != null) {
            settingsRepository.setDeviceIdentity(
                name = patch.deviceName ?: current.deviceName,
                roomGroup = patch.roomGroup ?: current.roomGroup
            )
        }

        val patchedMosqueName = patch.mosqueName
        if (patchedMosqueName != null && patchedMosqueName.trim().isBlank()) {
            return errorResponse(400, "Bad Request", "mosque_name_required", "Mosque name cannot be empty.")
        }
        if (patchedMosqueName != null || patch.mosqueSubtitle != null) {
            val newName = patchedMosqueName?.trim() ?: current.mosqueName
            val newSubtitle = patch.mosqueSubtitle ?: current.mosqueSubtitle
            settingsRepository.updateMosqueBranding(newName, newSubtitle, current.mosqueLogoUri)
        }
        patch.appLanguage?.let { raw ->
            runCatching { AppLanguage.valueOf(raw.uppercase(Locale.ROOT)) }
                .getOrNull()
                ?.takeIf { it in AppLanguage.ShippedLanguages }
                ?.let { settingsRepository.setAppLanguage(it) }
        }
        val validZoneId = patch.zoneId?.trim()?.takeIf { candidate ->
            candidate.isNotEmpty() && runCatching { java.time.ZoneId.of(candidate) }.isSuccess
        }
        if (patch.latitude != null || patch.longitude != null || patch.cityName != null) {
            val lat = (patch.latitude ?: current.latitude).coerceIn(-90.0, 90.0)
            val lon = (patch.longitude ?: current.longitude).coerceIn(-180.0, 180.0)
            val city = patch.cityName?.trim()?.takeIf { it.isNotEmpty() } ?: current.cityName
            settingsRepository.updateLocation(
                latitude = lat,
                longitude = lon,
                cityName = city,
                method = patch.calculationMethodName?.trim()?.takeIf { it.isNotEmpty() },
                zoneId = validZoneId
            )
        } else if (validZoneId != null) {
            settingsRepository.setZoneId(validZoneId)
        }
        patch.calculationMethodName?.trim()?.takeIf { it.isNotEmpty() }?.let {
            settingsRepository.setCalculationMethod(it)
        }
        patch.madhab?.trim()?.takeIf { it == "SHAFI" || it == "HANAFI" }?.let {
            settingsRepository.setMadhab(it)
        }
        patch.highLatitudeRule?.trim()?.let { raw ->
            val normalized = when (raw.uppercase(Locale.ROOT)) {
                "", "NONE" -> null
                "MIDDLE_OF_THE_NIGHT", "SEVENTH_OF_THE_NIGHT", "TWILIGHT_ANGLE" -> raw.uppercase(Locale.ROOT)
                else -> current.highLatitudeRule
            }
            settingsRepository.setHighLatitudeRule(normalized)
        }
        patch.offsetSubuh?.let { settingsRepository.setPrayerOffset(Prayer.SUBUH, it.coerceIn(-30, 30)) }
        patch.offsetSunrise?.let { settingsRepository.setSunriseOffset(it.coerceIn(-30, 30)) }
        patch.offsetZuhur?.let { settingsRepository.setPrayerOffset(Prayer.ZUHUR, it.coerceIn(-30, 30)) }
        patch.offsetAshr?.let { settingsRepository.setPrayerOffset(Prayer.ASHR, it.coerceIn(-30, 30)) }
        patch.offsetMagrib?.let { settingsRepository.setPrayerOffset(Prayer.MAGRIB, it.coerceIn(-30, 30)) }
        patch.offsetIsya?.let { settingsRepository.setPrayerOffset(Prayer.ISYA, it.coerceIn(-30, 30)) }
        patch.mosqueIconPreset?.let { raw ->
            runCatching { MosqueIconPreset.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()?.let {
                settingsRepository.setMosqueIconPreset(it)
            }
        }
        patch.mosqueFontPreset?.let { raw ->
            runCatching { MosqueFontPreset.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()?.let {
                settingsRepository.setMosqueFontPreset(it)
            }
        }
        patch.themeMode?.let { raw ->
            runCatching { ThemeMode.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()?.let {
                settingsRepository.setThemeMode(it)
            }
        }
        patch.scheduleDurationSeconds?.let { settingsRepository.updateScheduleDuration(it.coerceIn(10, 600)) }
        patch.returnToScheduleAfterEachSlide?.let { settingsRepository.setReturnToScheduleAfterEachSlide(it) }
        patch.slideRotationOrder?.let { settingsRepository.setSlideRotationOrder(it) }
        patch.hijriOffsetDays?.let { settingsRepository.updateHijriOffset(it.coerceIn(-2, 2)) }
        patch.hijriChangeAtMidnight?.let { settingsRepository.setHijriChangeAtMidnight(it) }
        patch.is24HourFormat?.let { settingsRepository.set24HourFormat(it) }
        patch.showArabicPrayerNames?.let { settingsRepository.setShowArabicPrayerNames(it) }
        patch.showStrikeHighlight?.let { settingsRepository.setShowStrikeHighlight(it) }
        patch.jumuahMode?.let { raw ->
            runCatching { JumuahMode.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()?.let {
                settingsRepository.setJumuahMode(it)
            }
        }
        patch.jumuahTimes?.let { rawList ->
            val cleaned = rawList.map { it.trim() }.filter(String::isNotEmpty).take(3)
            if (cleaned.isNotEmpty()) {
                settingsRepository.setJumuahTimes(cleaned)
            }
        }
        patch.iqamahSubuh?.let { settingsRepository.setIqamahOffset(Prayer.SUBUH, it.coerceIn(0, 60)) }
        patch.iqamahZuhur?.let { settingsRepository.setIqamahOffset(Prayer.ZUHUR, it.coerceIn(0, 60)) }
        patch.iqamahAshr?.let { settingsRepository.setIqamahOffset(Prayer.ASHR, it.coerceIn(0, 60)) }
        patch.iqamahMagrib?.let { settingsRepository.setIqamahOffset(Prayer.MAGRIB, it.coerceIn(0, 60)) }
        patch.iqamahIsya?.let { settingsRepository.setIqamahOffset(Prayer.ISYA, it.coerceIn(0, 60)) }

        wantCalEnabled?.let { settingsRepository.setIslamicCalendarSlideEnabled(it) }
        patch.islamicCalendarSlideDurationSeconds?.let {
            settingsRepository.setIslamicCalendarSlideDurationSeconds(it.coerceIn(10, 60))
        }
        patch.enabledIslamicEventIds?.let { rawIds ->
            val valid = rawIds.filter { it in IslamicEventDefinitions.byId }.toSet()
            settingsRepository.setEnabledIslamicEventIds(valid)
        }
        wantQuranEnabled?.let { settingsRepository.setQuranVerseEnabled(it) }
        patch.quranShowTranslation?.let { settingsRepository.setQuranShowTranslation(it) }
        patch.quranVerseDurationSeconds?.let {
            settingsRepository.setQuranVerseDurationSeconds(if (it <= 0) 0 else it.coerceIn(10, 60))
        }

        patch.silentJumuahEnabled?.let { settingsRepository.setSilentJumuahEnabled(it) }
        patch.silentJumuahLeadMinutes?.let { settingsRepository.setSilentJumuahLeadMinutes(it.coerceIn(0, 15)) }
        patch.silentJumuahDurationMinutes?.let { settingsRepository.setSilentJumuahDurationMinutes(it.coerceIn(30, 90)) }
        patch.silentDailyPrayers?.let { rawMap ->
            for ((k, dto) in rawMap) {
                val prayer = runCatching { Prayer.valueOf(k.uppercase(Locale.ROOT)) }.getOrNull() ?: continue
                val existing = current.silentScreen.dailyPrayers[prayer] ?: PrayerSilentConfig()
                val anchor = dto.anchor?.let {
                    runCatching { SilentAnchor.valueOf(it.uppercase(Locale.ROOT)) }.getOrNull()
                } ?: existing.anchor
                val updated = PrayerSilentConfig(
                    enabled = dto.enabled ?: existing.enabled,
                    anchor = anchor,
                    leadMinutes = (dto.leadMinutes ?: existing.leadMinutes).coerceIn(0, 10),
                    durationMinutes = (dto.durationMinutes ?: existing.durationMinutes).coerceIn(5, 45)
                )
                settingsRepository.setSilentDailyPrayerConfig(prayer, updated)
            }
        }

        if (bumpVersion) {
            settingsRepository.bumpConfigVersion()
        }
        return null
    }

    private suspend fun handleGetSlides(): HttpResponse {
        val container = contentRepository.slidesFlow.value
        val settings = settingsRepository.appSettingsFlow.first()
        val enabledBuiltIns = BuiltInSlideRegistry.registrationsFor(settings).count { it.enabled }
        val enabledAnnouncements = container.slides.count { it.enabled }
        return typedJsonResponse(
            200, "OK",
            SlidesResponse(
                revision = container.revision,
                configVersion = settings.configVersion,
                usedSlots = SlideBudget.usedSlots(enabledAnnouncements, enabledBuiltIns),
                maxRotationSlides = SlideBudget.MAX_ROTATION_SLIDES,
                slides = container.slides.map(::slideToDto)
            ),
            etag = "\"${settings.configVersion}\""
        )
    }

    private fun parseSlideLineDtos(raw: List<SlideLineDto>?): List<SlideTextLine> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.take(10).mapNotNull { entry ->
            val maxLen = if (entry.text.trimStart().startsWith("qrc:", ignoreCase = true)) 240 else 100
            val text = entry.text.replace("\n", " ").trimEnd().take(maxLen)
            if (text.isBlank()) return@mapNotNull null
            val align = runCatching { SlideTextAlign.valueOf(entry.align.uppercase(Locale.ROOT)) }.getOrDefault(SlideTextAlign.CENTER)
            val fontSize = runCatching { SlideFontSize.valueOf(entry.fontSize.uppercase(Locale.ROOT)) }.getOrDefault(SlideFontSize.MEDIUM)
            SlideTextLine(text = text, align = align, fontSize = fontSize)
        }
    }

    private fun handleGetSlideTemplates(): HttpResponse {
        val schemas = slideTemplatesProvider().map(SlideTemplateRegistry::toSchemaDto)
        return typedJsonResponse(200, "OK", SlideTemplatesResponse(templates = schemas))
    }

    private fun handleGetLocationPresets(): HttpResponse {
        val cities = com.salatsign.tv.data.model.PopularCityPresets.map {
            CityPresetDto(
                name = it.name,
                latitude = it.latitude,
                longitude = it.longitude,
                calculationMethod = it.calculationMethod,
                zoneId = it.zoneId
            )
        }
        return typedJsonResponse(200, "OK", LocationPresetsResponse(cities = cities))
    }

    private suspend fun handleAddTemplateSlide(req: HttpRequest): HttpResponse {
        val settings = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, settings.configVersion)?.let { return it }

        val body = PhoneControllerJson.decode<CreateTemplateSlideRequest>(req.body.toString(StandardCharsets.UTF_8))
        val templateId = body.templateId.trim()
        val template = slideTemplatesProvider().firstOrNull { it.id == templateId }
            ?: return errorResponse(400, "Bad Request", "unknown_template", "Unknown slide template: $templateId")

        val requestedId = body.id?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 }
        val slideId = requestedId ?: "slide_${UUID.randomUUID()}"
        val existingSlides = contentRepository.slidesFlow.value.slides
        val existing = existingSlides.firstOrNull { it.id == slideId }
        val enabled = body.enabled ?: existing?.enabled ?: true
        val enabledBuiltIns = BuiltInSlideRegistry.registrationsFor(settings).count { it.enabled }
        val enabledAnnouncements = existingSlides.count { it.enabled }
        val duration = (body.durationSeconds ?: existing?.durationSeconds ?: template.defaultDurationSeconds).coerceIn(3, 120)
        val sortOrder = existing?.sortOrder ?: ((existingSlides.maxOfOrNull { it.sortOrder } ?: -1) + 1)
        val language = settings.appLanguage.takeIf { it != AppLanguage.SYSTEM } ?: AppLanguage.EN

        if (existing != null) {
            if (enabled && !existing.enabled && !SlideBudget.canEnableOrAddAnnouncement(enabledAnnouncements, enabledBuiltIns)) {
                return errorResponse(
                    409, "Conflict",
                    "slide_limit_reached",
                    "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
                )
            }
            val updated = SlideTemplateRegistry.buildAnnouncementSlide(
                slideId = slideId,
                template = template,
                rawData = body.templateData ?: existing.templateData,
                durationSeconds = duration,
                enabled = enabled,
                sortOrder = sortOrder,
                language = language
            )
            if (updated == existing) {
                return typedJsonResponse(
                    200, "OK",
                    CreateSlideResponse(
                        id = existing.id,
                        enabled = existing.enabled,
                        slideCount = existingSlides.size,
                        configVersion = settings.configVersion
                    ),
                    etag = "\"${settings.configVersion}\""
                )
            }
            val res = contentRepository.updateSlide(updated)
            return if (res.isSuccess) {
                val nextVersion = settingsRepository.bumpConfigVersion()
                typedJsonResponse(
                    200, "OK",
                    CreateSlideResponse(
                        id = updated.id,
                        enabled = updated.enabled,
                        slideCount = res.getOrThrow().slides.size,
                        configVersion = nextVersion
                    ),
                    etag = "\"$nextVersion\""
                )
            } else {
                errorResponse(400, "Bad Request", "update_failed", res.exceptionOrNull()?.message ?: "Failed to update slide")
            }
        }

        if (enabled && !SlideBudget.canEnableOrAddAnnouncement(enabledAnnouncements, enabledBuiltIns)) {
            return errorResponse(
                409, "Conflict",
                "slide_limit_reached",
                "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
            )
        }
        val slide = SlideTemplateRegistry.buildAnnouncementSlide(
            slideId = slideId,
            template = template,
            rawData = body.templateData,
            durationSeconds = duration,
            enabled = enabled,
            sortOrder = sortOrder,
            language = language
        )
        val result = contentRepository.addSlide(slide)
        return if (result.isSuccess) {
            val nextVersion = settingsRepository.bumpConfigVersion()
            typedJsonResponse(
                201, "Created",
                CreateSlideResponse(
                    id = slide.id,
                    enabled = slide.enabled,
                    slideCount = result.getOrThrow().slides.size,
                    configVersion = nextVersion
                ),
                etag = "\"$nextVersion\""
            )
        } else {
            errorResponse(400, "Bad Request", "add_failed", result.exceptionOrNull()?.message ?: "Failed to add slide")
        }
    }

    private suspend fun handleAddTextSlide(req: HttpRequest): HttpResponse {
        val settings = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, settings.configVersion)?.let { return it }

        val body = PhoneControllerJson.decode<CreateTextSlideRequest>(req.body.toString(StandardCharsets.UTF_8))
        val requestedId = body.id?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 }
        return upsertTextSlide(
            slideId = requestedId ?: "slide_${UUID.randomUUID()}",
            titleRaw = body.title,
            bodyRaw = body.body,
            linesRaw = body.lines,
            durationRaw = body.durationSeconds,
            enabledRaw = body.enabled,
            textAlignRaw = body.textAlign,
            settings = settings,
            isExplicitPut = false
        )
    }

    private suspend fun handlePutSlide(slideId: String, req: HttpRequest): HttpResponse {
        if (slideId.isBlank() || slideId.length > 80) {
            return errorResponse(400, "Bad Request", "invalid_id", "Slide ID must be 1–80 characters")
        }
        val settings = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, settings.configVersion)?.let { return it }

        val body = PhoneControllerJson.decode<CreateTextSlideRequest>(req.body.toString(StandardCharsets.UTF_8))
        return upsertTextSlide(
            slideId = slideId,
            titleRaw = body.title,
            bodyRaw = body.body,
            linesRaw = body.lines,
            durationRaw = body.durationSeconds,
            enabledRaw = body.enabled,
            textAlignRaw = body.textAlign,
            settings = settings,
            isExplicitPut = true
        )
    }

    private suspend fun upsertTextSlide(
        slideId: String,
        titleRaw: String,
        bodyRaw: String,
        linesRaw: List<SlideLineDto>?,
        durationRaw: Int?,
        enabledRaw: Boolean?,
        textAlignRaw: String?,
        settings: AppSettings,
        isExplicitPut: Boolean
    ): HttpResponse {
        val title = titleRaw.trim()
        val parsedLines = parseSlideLineDtos(linesRaw)
        val rawText = bodyRaw.trim()
        val text = if (parsedLines.isNotEmpty()) parsedLines.joinToString("\n") { it.text } else rawText
        if (title.isEmpty() && text.isEmpty()) {
            return errorResponse(400, "Bad Request", "empty_slide", "Slide title or body is required")
        }

        val existingSlides = contentRepository.slidesFlow.value.slides
        val existing = existingSlides.firstOrNull { it.id == slideId }
        val enabled = enabledRaw ?: existing?.enabled ?: true
        val enabledBuiltIns = BuiltInSlideRegistry.registrationsFor(settings).count { it.enabled }
        val enabledAnnouncements = existingSlides.count { it.enabled }

        if (existing != null) {
            if (enabled && !existing.enabled && !SlideBudget.canEnableOrAddAnnouncement(enabledAnnouncements, enabledBuiltIns)) {
                return errorResponse(
                    409, "Conflict",
                    "slide_limit_reached",
                    "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
                )
            }
            val duration = (durationRaw ?: existing.durationSeconds).coerceIn(3, 120)
            val textAlign = textAlignRaw?.let { raw ->
                runCatching { SlideTextAlign.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()
            } ?: parsedLines.firstOrNull()?.align ?: existing.textAlign
            val updated = existing.copy(
                title = title,
                body = text,
                lines = parsedLines,
                durationSeconds = duration,
                enabled = enabled,
                textAlign = textAlign
            )
            // Idempotent no-op if identical on retry (avoids unnecessary configVersion bump)
            if (!isExplicitPut && updated == existing) {
                return typedJsonResponse(
                    200, "OK",
                    CreateSlideResponse(
                        id = existing.id,
                        enabled = existing.enabled,
                        slideCount = existingSlides.size,
                        configVersion = settings.configVersion
                    ),
                    etag = "\"${settings.configVersion}\""
                )
            }
            val res = contentRepository.updateSlide(updated)
            return if (res.isSuccess) {
                val nextVersion = settingsRepository.bumpConfigVersion()
                typedJsonResponse(
                    200, "OK",
                    CreateSlideResponse(
                        id = updated.id,
                        enabled = updated.enabled,
                        slideCount = res.getOrThrow().slides.size,
                        configVersion = nextVersion
                    ),
                    etag = "\"$nextVersion\""
                )
            } else {
                errorResponse(400, "Bad Request", "update_failed", res.exceptionOrNull()?.message ?: "Failed to update slide")
            }
        }

        if (enabled && !SlideBudget.canEnableOrAddAnnouncement(enabledAnnouncements, enabledBuiltIns)) {
            return errorResponse(
                409, "Conflict",
                "slide_limit_reached",
                "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
            )
        }
        val duration = (durationRaw ?: 15).coerceIn(3, 120)
        val textAlign = textAlignRaw?.let { raw ->
            runCatching { SlideTextAlign.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()
        } ?: parsedLines.firstOrNull()?.align ?: SlideTextAlign.CENTER
        val nextOrder = (existingSlides.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val slide = AnnouncementSlide(
            id = slideId,
            type = SlideType.TEXT,
            title = title,
            body = text,
            lines = parsedLines,
            durationSeconds = duration,
            enabled = enabled,
            textAlign = textAlign,
            sortOrder = nextOrder
        )
        val result = contentRepository.addSlide(slide)
        return if (result.isSuccess) {
            val nextVersion = settingsRepository.bumpConfigVersion()
            typedJsonResponse(
                201, "Created",
                CreateSlideResponse(
                    id = slide.id,
                    enabled = slide.enabled,
                    slideCount = result.getOrThrow().slides.size,
                    configVersion = nextVersion
                ),
                etag = "\"$nextVersion\""
            )
        } else {
            errorResponse(400, "Bad Request", "add_failed", result.exceptionOrNull()?.message ?: "Failed to add slide")
        }
    }

    private suspend fun handleAddImageSlide(req: HttpRequest): HttpResponse {
        val settings = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, settings.configVersion)?.let { return it }

        if (req.body.isEmpty()) {
            return errorResponse(400, "Bad Request", "empty_image", "Image payload is empty")
        }
        val requestedId = req.queryParams["id"]?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 }
        val replaceExisting = req.queryParams["replace"]?.equals("true", ignoreCase = true) == true
        if (requestedId != null) {
            val existing = contentRepository.slidesFlow.value.slides.firstOrNull { it.id == requestedId }
            if (existing != null) {
                if (replaceExisting && existing.type == SlideType.IMAGE) {
                    val title = req.queryParams["title"]?.takeIf { it.isNotBlank() } ?: existing.title
                    val duration = (req.queryParams["duration"]?.toIntOrNull() ?: existing.durationSeconds).coerceIn(3, 120)
                    val imported = slideImageImporter.importImage(req.body, ImageTargetType.SLIDE)
                    val processed = imported.getOrElse { err ->
                        return errorResponse(400, "Bad Request", "image_invalid", err.message ?: "Invalid image")
                    }
                    val updated = existing.copy(
                        title = title,
                        durationSeconds = duration,
                        imageFile = processed.relativeFileName
                    )
                    val res = contentRepository.updateSlide(updated)
                    return if (res.isSuccess) {
                        val nextVersion = settingsRepository.bumpConfigVersion()
                        typedJsonResponse(
                            200, "OK",
                            CreateSlideResponse(
                                id = updated.id,
                                enabled = updated.enabled,
                                imageFile = processed.relativeFileName,
                                configVersion = nextVersion
                            ),
                            etag = "\"$nextVersion\""
                        )
                    } else {
                        errorResponse(400, "Bad Request", "update_failed", res.exceptionOrNull()?.message ?: "Failed to update slide")
                    }
                }
                return typedJsonResponse(
                    200, "OK",
                    CreateSlideResponse(
                        id = existing.id,
                        enabled = existing.enabled,
                        imageFile = existing.imageFile,
                        configVersion = settings.configVersion
                    ),
                    etag = "\"${settings.configVersion}\""
                )
            }
        }
        val enabled = req.queryParams["enabled"]?.equals("false", ignoreCase = true)?.not() ?: true
        val enabledBuiltIns = BuiltInSlideRegistry.registrationsFor(settings).count { it.enabled }
        val enabledAnnouncements = contentRepository.slidesFlow.value.slides.count { it.enabled }
        if (enabled && !SlideBudget.canEnableOrAddAnnouncement(enabledAnnouncements, enabledBuiltIns)) {
            return errorResponse(
                409, "Conflict",
                "slide_limit_reached",
                "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
            )
        }
        val title = req.queryParams["title"]?.takeIf { it.isNotBlank() } ?: "Poster"
        val duration = (req.queryParams["duration"]?.toIntOrNull() ?: 15).coerceIn(3, 120)
        val imported = slideImageImporter.importImage(req.body, ImageTargetType.SLIDE)
        val processed = imported.getOrElse { err ->
            return errorResponse(400, "Bad Request", "image_invalid", err.message ?: "Invalid image")
        }
        val nextOrder = (contentRepository.slidesFlow.value.slides.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val slide = AnnouncementSlide(
            id = requestedId ?: "slide_${UUID.randomUUID()}",
            type = SlideType.IMAGE,
            title = title,
            imageFile = processed.relativeFileName,
            durationSeconds = duration,
            enabled = enabled,
            sortOrder = nextOrder
        )
        val added = contentRepository.addSlide(slide)
        return if (added.isSuccess) {
            val nextVersion = settingsRepository.bumpConfigVersion()
            typedJsonResponse(
                201, "Created",
                CreateSlideResponse(
                    id = slide.id,
                    enabled = slide.enabled,
                    imageFile = processed.relativeFileName,
                    configVersion = nextVersion
                ),
                etag = "\"$nextVersion\""
            )
        } else {
            errorResponse(400, "Bad Request", "add_failed", added.exceptionOrNull()?.message ?: "Failed to add slide")
        }
    }

    private suspend fun handlePatchSlide(slideId: String, req: HttpRequest): HttpResponse {
        val settings = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, settings.configVersion)?.let { return it }

        val current = contentRepository.slidesFlow.value.slides.firstOrNull { it.id == slideId }
            ?: return errorResponse(404, "Not Found", "not_found", "Slide not found")
        val patch = PhoneControllerJson.decode<PatchSlideRequest>(req.body.toString(StandardCharsets.UTF_8))
        val targetEnabled = patch.enabled ?: current.enabled
        if (targetEnabled && !current.enabled) {
            val enabledBuiltIns = BuiltInSlideRegistry.registrationsFor(settings).count { it.enabled }
            val enabledAnnouncements = contentRepository.slidesFlow.value.slides.count { it.enabled }
            if (!SlideBudget.canEnableOrAddAnnouncement(enabledAnnouncements, enabledBuiltIns)) {
                return errorResponse(
                    409, "Conflict",
                    "slide_limit_reached",
                    "The slideshow is limited to 6 slides, including built-in slides. Disable or remove a slide first."
                )
            }
        }
        val targetTitle = patch.title?.trim() ?: current.title
        val hasLinesPatch = patch.lines != null
        val targetLines = if (hasLinesPatch) parseSlideLineDtos(patch.lines) else current.lines
        val targetBody = if (hasLinesPatch) {
            targetLines.joinToString("\n") { it.text }
        } else {
            patch.body?.trim() ?: current.body
        }
        val targetDuration = (patch.durationSeconds ?: current.durationSeconds).coerceIn(3, 120)
        val targetAlign = patch.textAlign?.let { raw ->
            runCatching { SlideTextAlign.valueOf(raw.uppercase(Locale.ROOT)) }.getOrNull()
        } ?: targetLines.firstOrNull()?.align ?: current.textAlign
        val updated = if (current.type == SlideType.TEMPLATE) {
            val tpl = slideTemplatesProvider().firstOrNull { it.id == current.templateId }
            val safeData = if (tpl != null) {
                TemplateSchema.sanitizeAndMergeDefaults(patch.templateData ?: current.templateData, tpl.fields)
            } else {
                TemplateSchema.sanitizeUntrustedBounded(patch.templateData ?: current.templateData)
            }
            val lang = settings.appLanguage.takeIf { it != AppLanguage.SYSTEM } ?: AppLanguage.EN
            val summary = if (tpl != null) {
                TemplateSchema.buildFallbackSummary(tpl.name.resolve(lang), tpl.fields, safeData)
            } else {
                current.title to current.lines
            }
            val resolvedTitle = patch.title?.trim()?.takeIf { it.isNotEmpty() } ?: summary.first
            current.copy(
                title = resolvedTitle,
                body = summary.second.joinToString("\n") { it.text }.take(1000),
                lines = summary.second,
                durationSeconds = targetDuration,
                enabled = targetEnabled,
                templateData = safeData
            )
        } else {
            current.copy(
                title = targetTitle,
                body = if (current.type == SlideType.TEXT) targetBody else current.body,
                lines = if (current.type == SlideType.TEXT) targetLines else current.lines,
                durationSeconds = targetDuration,
                enabled = targetEnabled,
                textAlign = targetAlign
            )
        }
        val res = contentRepository.updateSlide(updated)
        return if (res.isSuccess) {
            val nextVersion = settingsRepository.bumpConfigVersion()
            typedJsonResponse(
                200, "OK",
                PatchSlideResponse(
                    id = updated.id,
                    title = updated.title,
                    body = updated.body,
                    durationSeconds = updated.durationSeconds,
                    enabled = updated.enabled,
                    configVersion = nextVersion
                ),
                etag = "\"$nextVersion\""
            )
        } else {
            errorResponse(400, "Bad Request", "update_failed", res.exceptionOrNull()?.message ?: "Failed to update slide")
        }
    }

    private suspend fun handleDeleteSlide(slideId: String): HttpResponse {
        if (slideId.isBlank()) {
            return errorResponse(400, "Bad Request", "missing_id", "Slide ID is required")
        }
        val result = contentRepository.deleteSlide(slideId)
        return if (result.isSuccess) {
            val nextVersion = settingsRepository.bumpConfigVersion()
            typedJsonResponse(
                200, "OK",
                DeleteSlideResponse(
                    deleted = slideId,
                    slideCount = result.getOrThrow().slides.size,
                    configVersion = nextVersion
                ),
                etag = "\"$nextVersion\""
            )
        } else {
            errorResponse(400, "Bad Request", "delete_failed", result.exceptionOrNull()?.message ?: "Failed to delete slide")
        }
    }

    private suspend fun handleUploadLogo(req: HttpRequest): HttpResponse {
        val current = settingsRepository.appSettingsFlow.first()
        checkIfMatch(req, current.configVersion)?.let { return it }

        if (req.body.isEmpty()) {
            return errorResponse(400, "Bad Request", "empty_logo", "Logo image payload is empty")
        }
        val processed = logoImageImporter.importImage(req.body, ImageTargetType.LOGO).getOrElse { err ->
            return errorResponse(400, "Bad Request", "logo_invalid", err.message ?: "Invalid logo image")
        }
        settingsRepository.setMosqueIconPreset(MosqueIconPreset.CUSTOM)
        settingsRepository.updateMosqueBranding(current.mosqueName, current.mosqueSubtitle, processed.relativeFileName)
        val nextVersion = settingsRepository.bumpConfigVersion()
        return typedJsonResponse(
            200, "OK",
            LogoUploadResponse(logoFile = processed.relativeFileName, configVersion = nextVersion),
            etag = "\"$nextVersion\""
        )
    }

    private inline fun <reified T> typedJsonResponse(
        code: Int,
        text: String,
        payload: T,
        etag: String? = null
    ): HttpResponse {
        return HttpResponse(
            statusCode = code,
            statusText = text,
            contentType = "application/json; charset=utf-8",
            body = PhoneControllerJson.encode(payload).toByteArray(StandardCharsets.UTF_8),
            etag = etag
        )
    }

    private fun errorResponse(code: Int, text: String, error: String, message: String): HttpResponse {
        return typedJsonResponse(code, text, ApiErrorResponse(error = error, message = message))
    }

    private fun readHttpRequest(
        socket: Socket,
        input: InputStream,
        remoteIp: String,
        acquireUploadSlot: () -> Boolean = { true }
    ): ReadRequestOutcome {
        val headerDeadline = System.currentTimeMillis() + headerDeadlineMillis
        val buffered = BufferedInputStream(input)

        fun applyRemainingTimeout(deadlineMillis: Long): Boolean {
            val remaining = deadlineMillis - System.currentTimeMillis()
            if (remaining <= 0L) return false
            socket.soTimeout = remaining.coerceIn(1L, 15_000L).toInt()
            return true
        }

        return try {
            if (!applyRemainingTimeout(headerDeadline)) {
                return ReadRequestOutcome.Error(errorResponse(408, "Request Timeout", "request_timeout", "Request headers timed out"))
            }
            val requestLine = readBoundedLine(buffered, MAX_REQUEST_LINE_BYTES, headerDeadline) {
                applyRemainingTimeout(headerDeadline)
            } ?: return ReadRequestOutcome.Closed
            if (requestLine == LINE_TIMED_OUT) {
                return ReadRequestOutcome.Error(errorResponse(408, "Request Timeout", "request_timeout", "Request headers timed out"))
            }
            if (requestLine == LINE_TOO_LONG) {
                return ReadRequestOutcome.Error(errorResponse(414, "URI Too Long", "uri_too_long", "Request line too long"))
            }

            val parts = requestLine.trim().split(" ")
            if (parts.size < 2) {
                return ReadRequestOutcome.Error(errorResponse(400, "Bad Request", "bad_request", "Invalid HTTP request line"))
            }

            val method = parts[0]
            val rawTarget = parts[1]
            val qIdx = rawTarget.indexOf('?')
            val path = if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget
            val queryParams = mutableMapOf<String, String>()
            if (qIdx >= 0 && qIdx + 1 < rawTarget.length) {
                rawTarget.substring(qIdx + 1).split("&").forEach { pair ->
                    val eq = pair.indexOf('=')
                    if (eq > 0) {
                        runCatching {
                            val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8")
                            val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                            queryParams[k] = v
                        }
                    }
                }
            }

            val headers = mutableMapOf<String, String>()
            var headerCount = 0
            while (true) {
                val line = readBoundedLine(buffered, MAX_HEADER_LINE_BYTES, headerDeadline) {
                    applyRemainingTimeout(headerDeadline)
                } ?: break
                if (line == LINE_TIMED_OUT) {
                    return ReadRequestOutcome.Error(errorResponse(408, "Request Timeout", "request_timeout", "Request headers timed out"))
                }
                if (line == LINE_TOO_LONG) {
                    return ReadRequestOutcome.Error(errorResponse(431, "Request Header Fields Too Large", "header_too_large", "Header line too large"))
                }
                if (line.isEmpty()) break
                headerCount++
                if (headerCount > MAX_HEADERS) {
                    return ReadRequestOutcome.Error(errorResponse(431, "Request Header Fields Too Large", "too_many_headers", "Too many headers"))
                }
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase(Locale.ROOT)] =
                        line.substring(colon + 1).trim()
                }
            }

            val contentLengthRaw = headers["content-length"]
            val contentLength = if (contentLengthRaw != null) {
                contentLengthRaw.toIntOrNull() ?: return ReadRequestOutcome.Error(
                    errorResponse(400, "Bad Request", "invalid_content_length", "Invalid Content-Length")
                )
            } else 0

            if (contentLength < 0) {
                return ReadRequestOutcome.Error(errorResponse(400, "Bad Request", "invalid_content_length", "Negative Content-Length"))
            }

            val isAuthed = isTokenLikelyAuthenticatedForBodyLimit(headers)
            val isUploadRoute = path == "/api/v1/logo" || path == "/api/v1/slides/image"
            val maxAllowedBytes = when {
                !isAuthed -> MAX_PRE_AUTH_BODY_BYTES
                isUploadRoute -> MAX_UPLOAD_BODY_BYTES
                else -> MAX_JSON_BODY_BYTES
            }
            if (contentLength > maxAllowedBytes) {
                return ReadRequestOutcome.Error(errorResponse(413, "Payload Too Large", "payload_too_large", "Request body exceeds limit"))
            }

            if (isUploadRoute && contentLength > 0 && !acquireUploadSlot()) {
                return ReadRequestOutcome.Error(
                    errorResponse(
                        503,
                        "Service Unavailable",
                        "upload_busy",
                        "Another image upload is already in progress. Please retry in a moment."
                    )
                )
            }

            val body = if (contentLength > 0) {
                val bodyDeadline = System.currentTimeMillis() +
                    if (isUploadRoute) uploadBodyDeadlineMillis else jsonBodyDeadlineMillis
                val buf = ByteArray(contentLength)
                var offset = 0
                while (offset < contentLength) {
                    if (!applyRemainingTimeout(bodyDeadline)) {
                        return ReadRequestOutcome.Error(errorResponse(408, "Request Timeout", "request_timeout", "Request body timed out"))
                    }
                    val read = buffered.read(buf, offset, contentLength - offset)
                    if (read <= 0) break
                    offset += read
                }
                if (offset < contentLength) {
                    return ReadRequestOutcome.Error(errorResponse(400, "Bad Request", "truncated_body", "Request body shorter than Content-Length"))
                }
                buf
            } else {
                ByteArray(0)
            }

            ReadRequestOutcome.Success(
                HttpRequest(
                    method = method,
                    path = path,
                    queryParams = queryParams,
                    headers = headers,
                    body = body,
                    remoteAddress = remoteIp,
                    pathWithQuery = rawTarget
                )
            )
        } catch (_: SocketTimeoutException) {
            ReadRequestOutcome.Error(errorResponse(408, "Request Timeout", "request_timeout", "Request timed out"))
        }
    }

    private val LINE_TOO_LONG = "\u0000__LINE_TOO_LONG__"
    private val LINE_TIMED_OUT = "\u0000__LINE_TIMED_OUT__"

    private fun readBoundedLine(
        input: InputStream,
        maxBytes: Int,
        deadlineMillis: Long,
        refreshTimeout: () -> Boolean
    ): String? {
        if (!refreshTimeout()) {
            return LINE_TIMED_OUT
        }
        val out = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            if (System.currentTimeMillis() >= deadlineMillis) {
                return LINE_TIMED_OUT
            }
            val b = input.read()
            if (b == -1) {
                return if (out.size() == 0) null else out.toString(StandardCharsets.UTF_8.name())
            }
            if (b == '\n'.code) {
                val bytes = out.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, StandardCharsets.UTF_8)
            }
            if (out.size() >= maxBytes) {
                return LINE_TOO_LONG
            }
            out.write(b)
            prev = b
        }
    }

    private fun writeHttpResponse(output: OutputStream, response: HttpResponse) {
        val header = buildString {
            append("HTTP/1.1 ${response.statusCode} ${response.statusText}\r\n")
            append("Content-Type: ${response.contentType}\r\n")
            append("Content-Length: ${response.body.size}\r\n")
            response.etag?.let { append("ETag: $it\r\n") }
            for ((k, v) in response.extraHeaders) {
                append("$k: $v\r\n")
            }
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("X-Frame-Options: DENY\r\n")
            append("Referrer-Policy: no-referrer\r\n")
            // Review 4 L1: Strict CSP with zero 'unsafe-inline' (JS/CSS served from /app.js and /app.css)
            append("Content-Security-Policy: default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; frame-ancestors 'none'; base-uri 'none'; form-action 'self'\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(header.toByteArray(StandardCharsets.US_ASCII))
        if (response.body.isNotEmpty()) {
            output.write(response.body)
        }
        output.flush()
    }

    private fun injectAssetSubresourceIntegrity(html: String): String {
        var out = html
        val cssBytes = staticAssetProvider("app.css")
        if (cssBytes != null) {
            val sri = sriSha256(cssBytes)
            out = out.replace(
                """href="/app.css"""",
                """href="/app.css" integrity="$sri""""
            )
        }
        val themeInitBytes = staticAssetProvider("theme-init.js")
        if (themeInitBytes != null) {
            val sri = sriSha256(themeInitBytes)
            out = out.replace(
                """src="/theme-init.js"""",
                """src="/theme-init.js" integrity="$sri""""
            )
        }
        val cryptoBytes = staticAssetProvider("crypto.js")
        if (cryptoBytes != null) {
            val sri = sriSha256(cryptoBytes)
            out = out.replace(
                """src="/crypto.js"""",
                """src="/crypto.js" integrity="$sri""""
            )
        }
        val appBytes = staticAssetProvider("app.js")
        if (appBytes != null) {
            val sri = sriSha256(appBytes)
            out = out.replace(
                """src="/app.js"""",
                """src="/app.js" integrity="$sri""""
            )
        }
        return out
    }

    private fun sriSha256(bytes: ByteArray): String {
        val digest = PhoneSessionCrypto.sha256(bytes)
        return "sha256-" + Base64.getEncoder().encodeToString(digest)
    }
}
