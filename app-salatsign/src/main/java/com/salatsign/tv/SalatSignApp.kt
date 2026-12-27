// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv

import android.app.Application
import com.salatsign.tv.data.api.ApiConstants
import com.salatsign.tv.data.importing.ImageImporter
import com.salatsign.tv.data.migration.LegacySlideMigration
import com.salatsign.tv.data.repository.ContentRepository
import com.salatsign.tv.data.repository.SettingsRepository
import com.salatsign.tv.engine.QuranVerseRepository
import com.salatsign.tv.quran.AssetQuranVerseRepository
import com.salatsign.tv.remote.LocalNetworkUtils
import com.salatsign.tv.remote.PhoneControllerBridge
import com.salatsign.tv.remote.SalatSignLocalServer
import com.salatsign.tv.remote.SalatSignNsdHelper
import com.salatsign.tv.security.ActivePairingCode
import com.salatsign.tv.security.RemoteRole
import com.salatsign.tv.ui.common.ResourceHijriMonthNamesProvider
import com.salatsign.tv.util.AppClock
import com.salatsign.tv.util.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * SalatSign (Mosque Digital Signage) Application.
 * Strictly silent: manages mosque settings, announcement slides, and optional LAN phone controller
 * without any audio or alarm services.
 */
class SalatSignApp : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var contentRepository: ContentRepository
        private set

    lateinit var quranVerseRepository: QuranVerseRepository
        private set

    lateinit var localServer: SalatSignLocalServer
        private set

    lateinit var container: SalatSignAppContainer
        private set

    val dispatchers: AppDispatchers = AppDispatchers()
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)

    private lateinit var nsdHelper: SalatSignNsdHelper

    private val _phoneControllerUrl = MutableStateFlow<String?>(null)
    val phoneControllerUrl: StateFlow<String?> = _phoneControllerUrl.asStateFlow()

    private val _lastPairedDeviceNotice = MutableStateFlow<com.salatsign.tv.security.PairedDeviceRecord?>(null)
    val lastPairedDeviceNotice: StateFlow<com.salatsign.tv.security.PairedDeviceRecord?> = _lastPairedDeviceNotice.asStateFlow()

    private var ipRefreshJob: Job? = null
    private val phoneControllerMutex = Mutex()

    @Volatile
    private var desiredPhoneControllerEnabled: Boolean = false

    fun clearPairedDeviceNotice() {
        _lastPairedDeviceNotice.value = null
    }

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        contentRepository = ContentRepository(this)
        quranVerseRepository = AssetQuranVerseRepository(this)

        val slideImagesDir = File(filesDir, "content/images")
        val logoImagesDir = File(filesDir, "content/logo")
        localServer = SalatSignLocalServer(
            settingsRepository = settingsRepository,
            contentRepository = contentRepository,
            slideImageImporter = ImageImporter(slideImagesDir),
            logoImageImporter = ImageImporter(logoImagesDir),
            port = ApiConstants.DEFAULT_HTTP_PORT,
            appVersionName = BuildConfig.VERSION_NAME,
            webAssetProvider = {
                assets.open("phone_controller/index.html").use { it.readBytes() }
            },
            staticAssetProvider = { assetName ->
                runCatching {
                    assets.open("phone_controller/$assetName").use { it.readBytes() }
                }.getOrNull()
            },
            slideImagesDir = slideImagesDir,
            logoImagesDir = logoImagesDir,
            onDevicePaired = { record ->
                _lastPairedDeviceNotice.value = record
            }
        )
        nsdHelper = SalatSignNsdHelper(this)

        val phoneControllerBridge = object : PhoneControllerBridge {
            override val isRunning: StateFlow<Boolean> get() = localServer.isRunning
            override val controllerUrl: StateFlow<String?> get() = phoneControllerUrl
            override val tvFingerprintV2: String? get() = localServer.tlsMaterial?.identityFingerprintV2
            override fun setEnabled(enabled: Boolean) = setPhoneControllerEnabled(enabled)
            override fun generatePairingCode(role: RemoteRole): ActivePairingCode {
                if (!localServer.isRunning.value) {
                    setPhoneControllerEnabled(true)
                }
                return localServer.pairingManager.generatePairingCode(role)
            }
            override fun cancelPairingCode() = localServer.pairingManager.cancelPairingCode()
            override fun notifyDeviceRevoked() = localServer.notifyDeviceRevoked()
            override suspend fun resetAppData() = this@SalatSignApp.resetAppData()
        }

        container = SalatSignAppContainer(
            settingsRepository = settingsRepository,
            contentRepository = contentRepository,
            quranVerseRepository = quranVerseRepository,
            hijriMonthNamesProvider = ResourceHijriMonthNamesProvider(this),
            phoneControllerBridge = phoneControllerBridge,
            dispatchers = dispatchers,
            clock = AppClock.Default()
        )

        // Ensure stable TV device ID, any legacy slide migration, and Always-On auto-start
        applicationScope.launch(dispatchers.io) {
            LegacySlideMigration.migrateIfNeeded(this@SalatSignApp, contentRepository)
            settingsRepository.ensureDeviceId()
            val settings = settingsRepository.appSettingsFlow.first()
            if (settings.phoneControllerAlwaysOn && settings.hasCustomPin) {
                setPhoneControllerEnabled(true)
            }
        }
    }

    fun setPhoneControllerEnabled(enabled: Boolean) {
        desiredPhoneControllerEnabled = enabled
        ipRefreshJob?.cancel()
        ipRefreshJob = null
        applicationScope.launch(dispatchers.io) {
            phoneControllerMutex.withLock {
                // Re-check latest desired state in case another toggle arrived while waiting for the lock
                val targetEnabled = desiredPhoneControllerEnabled
                if (targetEnabled) {
                    if (localServer.start()) {
                        val initialIp = LocalNetworkUtils.getLocalIpv4Address()
                        _phoneControllerUrl.value = initialIp?.let { "https://$it:${localServer.port}" }
                        val deviceId = settingsRepository.ensureDeviceId()
                        val s = settingsRepository.appSettingsFlow.first()
                        nsdHelper.register(
                            port = localServer.port,
                            deviceId = deviceId,
                            deviceName = s.deviceName,
                            roomGroup = s.roomGroup
                        )
                        // Phase 3a + Review 4 H2: Verify mDNS peer address changes via signed challenge before adopting
                        nsdHelper.startPeerDiscovery(deviceId) { peerId, peerName, peerGroup, peerHost, peerPort ->
                            applicationScope.launch(dispatchers.io) {
                                localServer.verifyAndUpdatePeerAddress(
                                    peerId = peerId,
                                    peerName = peerName,
                                    peerGroup = peerGroup,
                                    candidateHost = peerHost,
                                    candidatePort = peerPort
                                )
                            }
                        }
                        // Phase 3b: Offline catch-up on startup
                        runCatching { localServer.pullNewerConfigFromPeers() }

                        startPhoneControllerWatchdog(deviceId = deviceId, initialIp = initialIp)
                    } else {
                        _phoneControllerUrl.value = null
                    }
                } else {
                    nsdHelper.unregister()
                    localServer.stop()
                    _phoneControllerUrl.value = null
                }
            }
        }
    }

    suspend fun resetAppData() {
        desiredPhoneControllerEnabled = false
        ipRefreshJob?.cancel()
        ipRefreshJob = null
        phoneControllerMutex.withLock {
            runCatching { nsdHelper.unregister() }
            runCatching { localServer.stop(clearSessions = true) }
            _phoneControllerUrl.value = null
            _lastPairedDeviceNotice.value = null
        }
        val currentRevision = contentRepository.slidesFlow.value.revision
        runCatching { contentRepository.replaceAll(currentRevision, emptyList()) }
        runCatching {
            val contentDir = java.io.File(filesDir, "content")
            contentDir.listFiles()?.forEach { child -> child.deleteRecursively() }
            java.io.File(contentDir, "images").mkdirs()
            java.io.File(contentDir, "logo").mkdirs()
        }
        settingsRepository.clearAllSettings()
        settingsRepository.ensureDeviceId()
    }

    private fun startPhoneControllerWatchdog(deviceId: String, initialIp: String?) {
        ipRefreshJob?.cancel()
        ipRefreshJob = applicationScope.launch(dispatchers.io) {
            var lastKnownIp = initialIp
            var lastPeerSyncAt = System.currentTimeMillis()
            while (isActive && desiredPhoneControllerEnabled) {
                // Poll more frequently until we have our first IP (e.g. cold boot), then every 15s
                val delayMs = if (lastKnownIp == null) 2_000L else 15_000L
                delay(delayMs)
                if (!desiredPhoneControllerEnabled) break

                phoneControllerMutex.withLock {
                    if (!desiredPhoneControllerEnabled) return@withLock

                    // Restart server automatically if the listener died while Phone Controller is enabled
                    if (!localServer.isRunning.value) {
                        localServer.start()
                    }

                    val currentIp = LocalNetworkUtils.getLocalIpv4Address()
                    if (currentIp != lastKnownIp) {
                        lastKnownIp = currentIp
                        _phoneControllerUrl.value = currentIp?.let { "https://$it:${localServer.port}" }
                        if (currentIp != null) {
                            localServer.refreshTlsCertificateIfNetworkChanged()
                            val s = settingsRepository.appSettingsFlow.first()
                            nsdHelper.reregister(
                                port = localServer.port,
                                deviceId = deviceId,
                                deviceName = s.deviceName,
                                roomGroup = s.roomGroup
                            )
                        }
                    }
                }

                // Review 4 M4: Periodic background sync check & missing-asset retry every 5 minutes
                val now = System.currentTimeMillis()
                if (now - lastPeerSyncAt >= 5 * 60_000L) {
                    lastPeerSyncAt = now
                    runCatching { localServer.pullNewerConfigFromPeers() }
                }
            }
        }
    }
}
