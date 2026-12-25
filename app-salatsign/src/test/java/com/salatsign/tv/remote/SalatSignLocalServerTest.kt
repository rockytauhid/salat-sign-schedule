// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.remote

import com.salatsign.tv.data.api.ApiErrorResponse
import com.salatsign.tv.data.api.AuthHandshakeRequest
import com.salatsign.tv.data.api.AuthHandshakeResponse
import com.salatsign.tv.data.api.AuthMeResponse
import com.salatsign.tv.data.api.AuthResponse
import com.salatsign.tv.data.api.CreateSlideResponse
import com.salatsign.tv.data.api.EncryptedAuthEnvelope
import com.salatsign.tv.data.api.FullConfigResponse
import com.salatsign.tv.data.api.PairExchangeResponse
import com.salatsign.tv.data.api.PairedDevicesResponse
import com.salatsign.tv.data.api.PeerJoinResponse
import com.salatsign.tv.data.api.PeerJoinSecretPayload
import com.salatsign.tv.data.api.PeerListResponse
import com.salatsign.tv.data.api.PeerSecretRotatePayload
import com.salatsign.tv.data.api.PeerSecretRotateRequest
import com.salatsign.tv.data.api.PeerSyncAckResponse
import com.salatsign.tv.data.api.PeerSyncPayload
import com.salatsign.tv.data.api.PhoneControllerJson
import com.salatsign.tv.data.api.SettingsPatchRequest
import com.salatsign.tv.data.api.SlideDto
import com.salatsign.tv.data.api.StatusResponse
import com.salatsign.tv.data.api.UrgentNoticeResponse
import com.salatsign.tv.data.importing.ImageImporter
import com.salatsign.tv.data.model.AdhanAudioOption
import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.CityPreset
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerSilentConfig
import com.salatsign.tv.data.model.SlideContainer
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.data.repository.IContentRepository
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.security.PairingManager
import com.salatsign.tv.security.PeerJoinCrypto
import com.salatsign.tv.security.PhoneSessionCrypto
import com.salatsign.tv.security.PinHasher
import com.salatsign.tv.security.RemoteRole
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.time.LocalDate
import java.util.Base64
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import kotlin.io.path.createTempDirectory

class SalatSignLocalServerTest {

    private class FakeSettingsRepository(initial: AppSettings = AppSettings()) : ISettingsRepository {
        private val state = MutableStateFlow(initial)
        override val appSettingsFlow: Flow<AppSettings> = state
        val current: AppSettings get() = state.value

        override suspend fun setSetupCompleted(completed: Boolean) { state.value = state.value.copy(isSetupCompleted = completed) }
        override suspend fun setThemeMode(mode: ThemeMode) { state.value = state.value.copy(themeMode = mode) }
        override suspend fun setScheduleThemeId(themeId: String) { state.value = state.value.copy(scheduleThemeId = themeId.trim()) }
        override suspend fun selectCity(city: CityPreset) { state.value = state.value.copy(cityName = city.name) }
        override suspend fun updateLocation(latitude: Double, longitude: Double, cityName: String, method: String?, zoneId: String?) {
            state.value = state.value.copy(
                latitude = latitude,
                longitude = longitude,
                cityName = cityName,
                calculationMethodName = method ?: state.value.calculationMethodName,
                zoneId = zoneId ?: state.value.zoneId
            )
        }
        override suspend fun setZoneId(zoneId: String) { state.value = state.value.copy(zoneId = zoneId) }
        override suspend fun setCalculationMethod(method: String) { state.value = state.value.copy(calculationMethodName = method) }
        override suspend fun setMadhab(madhab: String) { state.value = state.value.copy(madhab = madhab) }
        override suspend fun setHighLatitudeRule(rule: String?) { state.value = state.value.copy(highLatitudeRule = rule) }
        override suspend fun updateHijriOffset(offsetDays: Int) { state.value = state.value.copy(hijriOffsetDays = offsetDays) }
        override suspend fun setHijriChangeAtMidnight(atMidnight: Boolean) { state.value = state.value.copy(hijriChangeAtMidnight = atMidnight) }
        override suspend fun setPrePrayerReminder(enabled: Boolean) {}
        override suspend fun setPrayerTimeNotification(enabled: Boolean) {}
        override suspend fun updatePrayerOffset(prayer: Prayer, offsetMinutes: Int) { setPrayerOffset(prayer, offsetMinutes) }
        override suspend fun setPrayerOffset(prayer: Prayer, offsetMinutes: Int) {
            state.value = when (prayer) {
                Prayer.SUBUH -> state.value.copy(offsetSubuh = offsetMinutes)
                Prayer.ZUHUR -> state.value.copy(offsetZuhur = offsetMinutes)
                Prayer.ASHR -> state.value.copy(offsetAshr = offsetMinutes)
                Prayer.MAGRIB -> state.value.copy(offsetMagrib = offsetMinutes)
                Prayer.ISYA -> state.value.copy(offsetIsya = offsetMinutes)
            }
        }
        override suspend fun updateSunriseOffset(offsetMinutes: Int) { setSunriseOffset(offsetMinutes) }
        override suspend fun setSunriseOffset(offsetMinutes: Int) { state.value = state.value.copy(offsetSunrise = offsetMinutes) }
        override suspend fun updateIqamahOffset(prayer: Prayer, minutesAfter: Int) { setIqamahOffset(prayer, minutesAfter) }
        override suspend fun setIqamahOffset(prayer: Prayer, minutesAfter: Int) {
            state.value = when (prayer) {
                Prayer.SUBUH -> state.value.copy(iqamahSubuh = minutesAfter)
                Prayer.ZUHUR -> state.value.copy(iqamahZuhur = minutesAfter)
                Prayer.ASHR -> state.value.copy(iqamahAshr = minutesAfter)
                Prayer.MAGRIB -> state.value.copy(iqamahMagrib = minutesAfter)
                Prayer.ISYA -> state.value.copy(iqamahIsya = minutesAfter)
            }
        }
        override suspend fun setShowStrikeHighlight(show: Boolean) { state.value = state.value.copy(showStrikeHighlight = show) }
        override suspend fun updateAdhanOption(prayer: Prayer, option: AdhanAudioOption) {}
        override suspend fun updateMosqueBranding(name: String, subtitle: String, logoUri: String?) {
            state.value = state.value.copy(mosqueName = name, mosqueSubtitle = subtitle, mosqueLogoUri = logoUri)
        }
        override suspend fun setMosqueIconPreset(preset: MosqueIconPreset) { state.value = state.value.copy(mosqueIconPreset = preset) }
        override suspend fun setMosqueFontPreset(preset: MosqueFontPreset) { state.value = state.value.copy(mosqueFontPreset = preset) }
        override suspend fun updateScheduleDuration(seconds: Int) { state.value = state.value.copy(scheduleDurationSeconds = seconds) }
        override suspend fun setReturnToScheduleAfterEachSlide(enabled: Boolean) { state.value = state.value.copy(returnToScheduleAfterEachSlide = enabled) }
        override suspend fun setSlideRotationOrder(order: List<String>) { state.value = state.value.copy(slideRotationOrder = order.map { it.trim() }.filter { it.isNotEmpty() }.distinct()) }
        override suspend fun setCustomPin(pin: String) {
            val hashed = PinHasher.createHashedPin(pin)
            state.value = state.value.copy(hasCustomPin = true, pinSaltHex = hashed.saltHex, pinHashHex = hashed.hashHex)
        }
        override suspend fun resetToDefaultPin() { state.value = state.value.copy(hasCustomPin = false, pinSaltHex = "", pinHashHex = "") }
        override suspend fun setHomeModePinRequired(required: Boolean) {}
        override suspend fun recordPinSuccess() { state.value = state.value.copy(pinFailedAttempts = 0, pinLockedUntilEpochMillis = 0L) }
        override suspend fun recordPinFailure(newFailedAttempts: Int, lockedUntilEpochMillis: Long) {
            state.value = state.value.copy(pinFailedAttempts = newFailedAttempts, pinLockedUntilEpochMillis = lockedUntilEpochMillis)
        }
        override suspend fun dismissDefaultPinPrompt() {}
        override suspend fun dismissAdhanHint() {}
        override suspend fun setAppLanguage(language: AppLanguage) {}
        override suspend fun set24HourFormat(enabled: Boolean) { state.value = state.value.copy(is24HourFormat = enabled) }
        override suspend fun setShowArabicPrayerNames(enabled: Boolean) { state.value = state.value.copy(showArabicPrayerNames = enabled) }
        override suspend fun setJumuahMode(mode: JumuahMode) { state.value = state.value.copy(jumuahMode = mode) }
        override suspend fun setJumuahTimes(times: List<String>) { state.value = state.value.copy(jumuahTimes = times) }
        override suspend fun setSilentJumuahEnabled(enabled: Boolean) {
            state.value = state.value.copy(silentScreen = state.value.silentScreen.copy(jumuahEnabled = enabled))
        }
        override suspend fun setSilentJumuahLeadMinutes(minutes: Int) {
            state.value = state.value.copy(silentScreen = state.value.silentScreen.copy(jumuahLeadMinutes = minutes))
        }
        override suspend fun setSilentJumuahDurationMinutes(minutes: Int) {
            state.value = state.value.copy(silentScreen = state.value.silentScreen.copy(jumuahDurationMinutes = minutes))
        }
        override suspend fun setSilentDailyPrayerConfig(prayer: Prayer, config: PrayerSilentConfig) {
            val updated = state.value.silentScreen.dailyPrayers.toMutableMap().apply { put(prayer, config) }
            state.value = state.value.copy(silentScreen = state.value.silentScreen.copy(dailyPrayers = updated))
        }
        override suspend fun setSilentDailyPrayerConfigs(configs: Map<Prayer, PrayerSilentConfig>) {
            state.value = state.value.copy(silentScreen = state.value.silentScreen.copy(dailyPrayers = configs))
        }
        override suspend fun setManualSilentUntil(epochMillis: Long) {
            state.value = state.value.copy(silentScreen = state.value.silentScreen.copy(manualSilentUntilEpochMillis = epochMillis))
        }
        override suspend fun setEnabledIslamicEventIds(ids: Set<String>) {
            state.value = state.value.copy(enabledIslamicEventIds = ids)
        }
        override suspend fun setShowNextEventOnHome(show: Boolean) {
            state.value = state.value.copy(showNextEventOnHome = show)
        }
        override suspend fun setIslamicCalendarSlideEnabled(enabled: Boolean) {
            state.value = state.value.copy(islamicCalendarSlideEnabled = enabled)
        }
        override suspend fun setIslamicCalendarSlideDurationSeconds(seconds: Int) {
            state.value = state.value.copy(islamicCalendarSlideDurationSeconds = seconds)
        }
        override suspend fun setQuranVerseEnabled(enabled: Boolean) {
            state.value = state.value.copy(quranVerseEnabled = enabled)
        }
        override suspend fun setQuranShowTranslation(show: Boolean) {
            state.value = state.value.copy(quranShowTranslation = show)
        }
        override suspend fun setQuranVerseDurationSeconds(seconds: Int) {
            state.value = state.value.copy(quranVerseDurationSeconds = seconds)
        }
        override suspend fun setQuranShuffleBagState(serializedState: String) {
            state.value = state.value.copy(quranShuffleBagState = serializedState)
        }
        override suspend fun setScreensaverScheduleEnabled(enabled: Boolean) {
            state.value = state.value.copy(screensaverScheduleEnabled = enabled)
        }
        override suspend fun setScreensaverCalendarEnabled(enabled: Boolean) {
            state.value = state.value.copy(screensaverCalendarEnabled = enabled)
        }
        override suspend fun setScreensaverQuranEnabled(enabled: Boolean) {
            state.value = state.value.copy(screensaverQuranEnabled = enabled)
        }
        override suspend fun setScreensaverScheduleDurationSeconds(seconds: Int) {
            state.value = state.value.copy(screensaverScheduleDurationSeconds = seconds)
        }
        override suspend fun setScreensaverCalendarDurationSeconds(seconds: Int) {
            state.value = state.value.copy(screensaverCalendarDurationSeconds = seconds)
        }
        override suspend fun setScreensaverCalendarFirst(calendarFirst: Boolean) {
            state.value = state.value.copy(screensaverCalendarFirst = calendarFirst)
        }
        override suspend fun ensureDeviceId(): String {
            val existing = state.value.deviceId
            if (existing.isNotBlank()) return existing
            val created = "tv-test-uuid-0001"
            state.value = state.value.copy(deviceId = created)
            return created
        }
        override suspend fun ensureDeviceEcKeyPair(): Pair<String, String> {
            val cur = state.value
            if (cur.deviceEcPublicKeyBase64.isNotBlank() && cur.deviceEcPrivateKeyBase64.isNotBlank()) {
                return cur.deviceEcPublicKeyBase64 to cur.deviceEcPrivateKeyBase64
            }
            val kp = com.salatsign.tv.security.PeerJoinCrypto.generateEphemeralKeyPair()
            val pub = com.salatsign.tv.security.PeerJoinCrypto.encodePublicKey(kp)
            val priv = com.salatsign.tv.security.PeerJoinCrypto.encodePrivateKey(kp)
            state.value = cur.copy(deviceEcPublicKeyBase64 = pub, deviceEcPrivateKeyBase64 = priv)
            return pub to priv
        }
        override suspend fun setDeviceIdentity(name: String, roomGroup: String) {
            state.value = state.value.copy(deviceName = name.trim(), roomGroup = roomGroup.trim())
        }
        override suspend fun bumpConfigVersion(): Long {
            val next = state.value.configVersion + 1L
            state.value = state.value.copy(configVersion = next)
            return next
        }
        override suspend fun setConfigVersion(version: Long) {
            state.value = state.value.copy(configVersion = version.coerceAtLeast(1L))
        }
        override suspend fun addPairedDevice(record: com.salatsign.tv.security.PairedDeviceRecord) {
            val hadActive = state.value.pairedDevices.any { !it.isRevoked }
            val updated = state.value.pairedDevices.filterNot { it.deviceId == record.deviceId } + record
            state.value = state.value.copy(
                pairedDevices = updated,
                lanPinLoginEnabled = if (!hadActive) false else state.value.lanPinLoginEnabled,
                configVersion = state.value.configVersion + 1L
            )
        }
        override suspend fun revokePairedDevice(deviceId: String, revokedAtEpochMillis: Long) {
            val updated = state.value.pairedDevices.map {
                if (it.deviceId == deviceId && !it.isRevoked) {
                    it.copy(
                        revokedAtEpochMillis = revokedAtEpochMillis,
                        passwordSaltHex = "",
                        passwordHashHex = "",
                        passwordUpdatedAtEpochMillis = 0L
                    )
                } else {
                    it
                }
            }
            state.value = state.value.copy(
                pairedDevices = updated,
                configVersion = state.value.configVersion + 1L
            )
        }
        override suspend fun renamePairedDevice(deviceId: String, newName: String) {
            val clean = newName.trim().take(48)
            if (clean.isEmpty()) return
            val updated = state.value.pairedDevices.map {
                if (it.deviceId == deviceId) it.copy(deviceName = clean) else it
            }
            state.value = state.value.copy(
                pairedDevices = updated,
                configVersion = state.value.configVersion + 1L
            )
        }
        override suspend fun setPairedDevicePassword(deviceId: String, password: String, updatedAtEpochMillis: Long) {
            val hashed = PinHasher.createHashedWebPassword(password)
            val updated = state.value.pairedDevices.map {
                if (it.deviceId == deviceId && !it.isRevoked) {
                    it.copy(
                        passwordSaltHex = hashed.saltHex,
                        passwordHashHex = hashed.hashHex,
                        passwordUpdatedAtEpochMillis = updatedAtEpochMillis
                    )
                } else {
                    it
                }
            }
            state.value = state.value.copy(pairedDevices = updated)
        }
        override suspend fun touchPairedDeviceLastSeen(deviceId: String, lastSeenAtEpochMillis: Long) {
            val updated = state.value.pairedDevices.map {
                if (it.deviceId == deviceId) it.copy(lastSeenAtEpochMillis = lastSeenAtEpochMillis) else it
            }
            state.value = state.value.copy(pairedDevices = updated)
        }
        override suspend fun setLanPinLoginEnabled(enabled: Boolean) {
            state.value = state.value.copy(lanPinLoginEnabled = enabled)
        }
        override suspend fun setPairedTokenExpiryDays(days: Int) {
            state.value = state.value.copy(pairedTokenExpiryDays = days)
        }
        override suspend fun setPhoneControllerAlwaysOn(enabled: Boolean) {
            state.value = state.value.copy(phoneControllerAlwaysOn = enabled)
        }
        override suspend fun setGroupSecretHex(secretHex: String) {
            state.value = state.value.copy(groupSecretHex = secretHex)
        }
        override suspend fun upsertPeerTv(peer: com.salatsign.tv.security.PeerTvRecord) {
            val updated = state.value.peerTvs.filterNot { it.deviceId == peer.deviceId } + peer
            state.value = state.value.copy(peerTvs = updated)
        }
        override suspend fun setPeerTvs(peers: List<com.salatsign.tv.security.PeerTvRecord>) {
            state.value = state.value.copy(peerTvs = peers)
        }
        override suspend fun setPairedDevices(devices: List<com.salatsign.tv.security.PairedDeviceRecord>) {
            state.value = state.value.copy(pairedDevices = devices)
        }
        override suspend fun setActiveUrgentNotice(notice: com.salatsign.tv.security.UrgentNoticeRecord?) {
            state.value = state.value.copy(activeUrgentNotice = notice)
        }
        private var persistedTlsCertBase64: String = ""
        override suspend fun getPersistedTlsCertBase64(): String = persistedTlsCertBase64
        override suspend fun savePersistedTlsCertBase64(certDerBase64: String) {
            persistedTlsCertBase64 = certDerBase64.trim()
        }
        override suspend fun resetCorruptedSecrets(): Pair<String, String> {
            val kp = PeerJoinCrypto.generateEphemeralKeyPair()
            val pub = PeerJoinCrypto.encodePublicKey(kp)
            val priv = PeerJoinCrypto.encodePrivateKey(kp)
            persistedTlsCertBase64 = ""
            state.value = state.value.copy(
                deviceEcPublicKeyBase64 = pub,
                deviceEcPrivateKeyBase64 = priv,
                groupSecretHex = "",
                peerTvs = emptyList(),
                secretStorageKeyLost = false
            )
            return pub to priv
        }
    }

    private class FakeContentRepository(private val tempDir: File) : IContentRepository {
        private val _slides = MutableStateFlow(SlideContainer())
        override val slidesFlow: StateFlow<SlideContainer> = _slides.asStateFlow()

        override suspend fun replaceAll(expectedRevision: Int, slides: List<AnnouncementSlide>): Result<SlideContainer> {
            val next = SlideContainer(revision = expectedRevision + 1, slides = slides)
            _slides.value = next
            return Result.success(next)
        }

        override suspend fun addSlide(slide: AnnouncementSlide): Result<SlideContainer> {
            val next = SlideContainer(revision = _slides.value.revision + 1, slides = _slides.value.slides + slide)
            _slides.value = next
            return Result.success(next)
        }

        override suspend fun updateSlide(slide: AnnouncementSlide): Result<SlideContainer> {
            val next = SlideContainer(
                revision = _slides.value.revision + 1,
                slides = _slides.value.slides.map { if (it.id == slide.id) slide else it }
            )
            _slides.value = next
            return Result.success(next)
        }

        override suspend fun deleteSlide(slideId: String): Result<SlideContainer> {
            val next = SlideContainer(
                revision = _slides.value.revision + 1,
                slides = _slides.value.slides.filterNot { it.id == slideId }
            )
            _slides.value = next
            return Result.success(next)
        }

        override fun getActiveSlides(slides: List<AnnouncementSlide>, today: LocalDate): List<AnnouncementSlide> = slides
        override fun getImageFile(fileName: String): File = File(tempDir, fileName)
    }

    private fun createServer(
        customPin: String? = "2468",
        port: Int = 0,
        nowProvider: () -> Long = { 1_700_000_000_000L },
        maxConnectionsPerIp: Int = 4,
        headerDeadlineMillis: Long = 10_000L
    ): Triple<SalatSignLocalServer, FakeSettingsRepository, FakeContentRepository> {
        val initial = if (customPin != null) {
            val hashed = PinHasher.createHashedPin(customPin)
            AppSettings(
                hasCustomPin = true,
                pinSaltHex = hashed.saltHex,
                pinHashHex = hashed.hashHex,
                lanPinLoginEnabled = true
            )
        } else {
            AppSettings(hasCustomPin = false, lanPinLoginEnabled = true)
        }
        val settingsRepo = FakeSettingsRepository(initial)
        val dir = createTempDirectory("salatsign-remote-test").toFile()
        val slidesRepo = FakeContentRepository(dir)
        val server = SalatSignLocalServer(
            settingsRepository = settingsRepo,
            contentRepository = slidesRepo,
            slideImageImporter = ImageImporter(File(dir, "images")),
            logoImageImporter = ImageImporter(File(dir, "logo")),
            port = port,
            appVersionName = "1.0-test",
            nowMillisProvider = nowProvider,
            allowedHostProvider = { setOf("127.0.0.1", "localhost", "[::1]", "192.168.4.34") },
            maxConnectionsPerIp = maxConnectionsPerIp,
            headerDeadlineMillis = headerDeadlineMillis
        )
        return Triple(server, settingsRepo, slidesRepo)
    }

    private data class TestSession(
        val sessionId: String,
        val sessionKey: ByteArray,
        val deviceId: String,
        val pairedToken: String = ""
    )

    private data class HandshakeClientState(
        val hs: AuthHandshakeResponse,
        val keys: PhoneSessionCrypto.HandshakeKeys,
        val clientPublicKeyBase64: String
    )

    private suspend fun performHandshake(server: SalatSignLocalServer): HandshakeClientState {
        val kp = PhoneSessionCrypto.generateKeyPair()
        val clientPubB64 = kp.publicKeySpkiBase64
        val clientNonce = PhoneSessionCrypto.randomHex(16)
        val hsReq = HttpRequest(
            method = "POST",
            path = "/api/v1/auth/handshake",
            headers = mapOf("content-type" to "application/json"),
            body = PhoneControllerJson.encode(
                AuthHandshakeRequest(
                    protocolVersion = PhoneSessionCrypto.PROTOCOL_VERSION,
                    clientPublicKeyBase64 = clientPubB64,
                    clientNonceHex = clientNonce
                )
            ).toByteArray(StandardCharsets.UTF_8)
        )
        val hsRes = server.handleRequest(hsReq)
        assertEquals(200, hsRes.statusCode)
        val hs = PhoneControllerJson.decode<AuthHandshakeResponse>(hsRes.body.toString(StandardCharsets.UTF_8))
        assertTrue(hs.identityPublicKeyBase64.isNotBlank())
        assertTrue(hs.identityFingerprintV2.startsWith("v2:"))
        assertTrue(hs.identityDisplayFingerprint.isNotBlank())
        assertTrue(hs.handshakeSignatureBase64.isNotBlank())
        val transcript = PhoneSessionCrypto.buildHandshakeTranscript(
            challengeId = hs.challengeId,
            clientPublicKeyBase64 = clientPubB64,
            clientNonceHex = clientNonce,
            serverPublicKeyBase64 = hs.serverPublicKeyBase64,
            serverNonceHex = hs.serverNonceHex,
            identityPublicKeyBase64 = hs.identityPublicKeyBase64
        )
        assertTrue(
            PhoneSessionCrypto.verifyHandshakeTranscript(
                hs.identityPublicKeyBase64,
                transcript,
                hs.handshakeSignatureBase64
            )
        )
        val shared = PhoneSessionCrypto.computeSharedSecret(kp.privateKey, Base64.getDecoder().decode(hs.serverPublicKeyBase64))
        val keys = PhoneSessionCrypto.deriveHandshakeKeys(shared, transcript)
        return HandshakeClientState(hs = hs, keys = keys, clientPublicKeyBase64 = clientPubB64)
    }

    private suspend fun encryptedAuthPost(
        server: SalatSignLocalServer,
        endpoint: String,
        extraHeaders: Map<String, String> = emptyMap(),
        remoteAddress: String = "127.0.0.1",
        plainJsonBuilder: (HandshakeClientState) -> String
    ): Pair<HttpResponse, ByteArray?> {
        val state = performHandshake(server)
        val plainJson = plainJsonBuilder(state)
        val sealed = PhoneSessionCrypto.seal(
            encKey = state.keys.reqEncKey,
            aad = "POST:$endpoint:${state.hs.challengeId}",
            plaintext = plainJson.toByteArray(StandardCharsets.UTF_8)
        )
        val envJson = PhoneControllerJson.encode(
            EncryptedAuthEnvelope(
                challengeId = state.hs.challengeId,
                ivBase64 = sealed.ivBase64,
                ciphertextBase64 = sealed.ciphertextBase64
            )
        )
        val res = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = endpoint,
                headers = mapOf("content-type" to "application/json") + extraHeaders,
                body = envJson.toByteArray(StandardCharsets.UTF_8),
                remoteAddress = remoteAddress
            )
        )
        if (res.statusCode != 200) return res to null
        val respEnv = PhoneControllerJson.decode<EncryptedAuthEnvelope>(res.body.toString(StandardCharsets.UTF_8))
        val plainResp = PhoneSessionCrypto.open(
            encKey = state.keys.respEncKey,
            aad = "RESP:$endpoint:${state.hs.challengeId}",
            ivBase64 = respEnv.ivBase64,
            ciphertextBase64 = respEnv.ciphertextBase64
        )
        return res to plainResp
    }

    private fun extractPairCookieToken(res: HttpResponse): String {
        val setCookie = res.extraHeaders["Set-Cookie"].orEmpty()
        return setCookie.substringAfter("salatsign_pair=", "")
            .substringBefore(';')
            .trim()
    }

    private fun buildPairJson(state: HandshakeClientState, code: String, deviceName: String, password: String): String {
        val proof = PhoneSessionCrypto.computePairCodeProof(
            normalizedCode = PairingManager.normalizeCode(code),
            challengeId = state.hs.challengeId,
            clientPublicKeyBase64 = state.clientPublicKeyBase64,
            serverPublicKeyBase64 = state.hs.serverPublicKeyBase64,
            identityPublicKeyBase64 = state.hs.identityPublicKeyBase64
        )
        return """{"codeProofHex":"$proof","deviceName":"$deviceName","password":"$password"}"""
    }

    private suspend fun pairSession(
        server: SalatSignLocalServer,
        role: RemoteRole = RemoteRole.MANAGE,
        deviceName: String = "Test Phone",
        password: String = "TestPassword2026!",
        remoteAddress: String = "127.0.0.1"
    ): TestSession {
        val code = server.pairingManager.generatePairingCode(role).code
        val (res, plain) = encryptedAuthPost(server, "/api/v1/pair", remoteAddress = remoteAddress) { hs ->
            buildPairJson(hs, code, deviceName, password)
        }
        assertEquals(200, res.statusCode)
        val body = PhoneControllerJson.decode<PairExchangeResponse>(plain!!.toString(StandardCharsets.UTF_8))
        return TestSession(
            sessionId = body.sessionId,
            sessionKey = Base64.getDecoder().decode(body.sessionKeyBase64),
            deviceId = body.deviceId,
            pairedToken = extractPairCookieToken(res)
        )
    }

    private fun signedHeaders(
        session: TestSession,
        method: String,
        pathWithQuery: String,
        body: ByteArray = ByteArray(0),
        extraHeaders: Map<String, String> = emptyMap(),
        tsMillis: Long = 1_700_000_000_000L
    ): Map<String, String> {
        val keys = PhoneSessionCrypto.deriveSessionKeys(session.sessionKey, session.sessionId)
        val ts = tsMillis.toString()
        val nonce = PhoneSessionCrypto.randomHex(16)
        val bodyHash = PhoneSessionCrypto.sha256Hex(body)
        val sig = PhoneSessionCrypto.computeRequestSignature(
            sigMacKey = keys.sigMacKey,
            method = method.uppercase(),
            pathWithQuery = pathWithQuery,
            timestampMillis = ts,
            nonceHex = nonce,
            bodySha256Hex = bodyHash
        )
        return extraHeaders + mapOf(
            "x-salatsign-session" to session.sessionId,
            "x-salatsign-ts" to ts,
            "x-salatsign-nonce" to nonce,
            "x-salatsign-sig" to sig
        )
    }

    private fun signedReq(
        session: TestSession,
        method: String,
        path: String,
        body: ByteArray = ByteArray(0),
        extraHeaders: Map<String, String> = emptyMap(),
        tsMillis: Long = 1_700_000_000_000L
    ): HttpRequest {
        return HttpRequest(
            method = method,
            path = path,
            headers = signedHeaders(session, method, path, body, extraHeaders, tsMillis),
            body = body
        )
    }

    private suspend fun authenticate(server: SalatSignLocalServer): TestSession =
        pairSession(server, RemoteRole.MANAGE, "Test Admin", "AdminPass2026!")

    @Test
    fun publicStatusAndWebControllerHtml_areAccessibleWithoutAuth_andDoNotLeakMosqueDetails() = runBlocking {
        val (server, _, _) = createServer()

        val htmlResp = server.handleRequest(HttpRequest("GET", "/"))
        assertEquals(200, htmlResp.statusCode)
        assertTrue(htmlResp.contentType.startsWith("text/html"))
        val html = htmlResp.body.toString(StandardCharsets.UTF_8)
        assertTrue(html.contains("Salat<span>Sign</span> Remote"))
        assertTrue(html.contains("""src="/crypto.js" integrity="sha256-"""))
        assertTrue(html.contains("""src="/app.js" integrity="sha256-"""))
        assertTrue(html.contains("""href="/app.css" integrity="sha256-"""))

        val statusResp = server.handleRequest(HttpRequest("GET", "/api/v1/status"))
        assertEquals(200, statusResp.statusCode)
        val rawBody = statusResp.body.toString(StandardCharsets.UTF_8)
        val status = PhoneControllerJson.decode<StatusResponse>(rawBody)
        assertEquals("SalatSign", status.app)
        assertEquals(com.salatsign.tv.data.api.ApiConstants.API_VERSION, status.apiVersion)
        assertEquals(true, status.pinConfigured)
        assertTrue(status.deviceId.isNotBlank())
        assertEquals(1L, status.configVersion)
        assertFalse(rawBody.contains("mosqueName"))
        assertFalse(rawBody.contains("cityName"))
    }

    @Test
    fun auth_requiresEncryptedHandshakeEnvelope() = runBlocking {
        val (server, _, _) = createServer(customPin = null)
        val resp = server.handleRequest(
            HttpRequest("POST", "/api/v1/auth", body = """{"password":"SomePassword123"}""".toByteArray())
        )
        assertEquals(400, resp.statusCode)
        val err = PhoneControllerJson.decode<ApiErrorResponse>(resp.body.toString(StandardCharsets.UTF_8))
        assertEquals("encrypted_payload_required", err.error)
    }

    @Test
    fun protectedEndpoints_rejectUnauthenticatedRequests() = runBlocking {
        val (server, _, _) = createServer()
        val resp = server.handleRequest(HttpRequest("GET", "/api/v1/settings"))
        assertEquals(401, resp.statusCode)
    }

    @Test
    fun securityHardening_rejectsDeepJsonOversizedPreAuthAndInvalidHost() = runBlocking {
        val (server, _, _) = createServer()

        // Deeply nested JSON does not StackOverflow — returns 400 cleanly
        val deepJson = "[".repeat(80) + "]".repeat(80)
        val deepResp = server.handleRequest(
            HttpRequest("POST", "/api/v1/auth", body = deepJson.toByteArray())
        )
        assertEquals(400, deepResp.statusCode)

        // Oversized pre-auth body returns 413
        val hugePreAuth = ByteArray(4096) { 'a'.code.toByte() }
        val hugeResp = server.handleRequest(HttpRequest("POST", "/api/v1/auth", body = hugePreAuth))
        assertEquals(413, hugeResp.statusCode)

        // DNS rebinding Host header is rejected with 403
        val badHost = server.handleRequest(
            HttpRequest("GET", "/api/v1/status", headers = mapOf("host" to "evil.attacker.com:8787"))
        )
        assertEquals(403, badHost.statusCode)

        // Local IP / localhost / .local are accepted
        assertTrue(server.isValidHostHeader("192.168.4.34:8787"))
        assertTrue(server.isValidHostHeader("localhost:8787"))
        assertTrue(server.isValidHostHeader("salatsign.local:8787"))
        assertFalse(server.isValidHostHeader("evil.com:8787"))
    }

    @Test
    fun authenticatedSettingsPatchAndSlideEditCrud_persistChanges() = runBlocking {
        val (server, settingsRepo, contentRepo) = createServer()
        val session = authenticate(server)

        val patchBody = """{"mosqueName":"Masjid Al-Noor","mosqueSubtitle":"Canberra","themeMode":"ALWAYS_LIGHT","mosqueIconPreset":"MINARET","mosqueFontPreset":"TRADITIONAL_SERIF","scheduleDurationSeconds":45,"hijriOffsetDays":1,"hijriChangeAtMidnight":true,"is24HourFormat":true,"showArabicPrayerNames":false,"jumuahMode":"FIXED","jumuahTimes":["13:00","13:45"],"iqamahSubuh":15,"islamicCalendarSlideEnabled":true,"islamicCalendarSlideDurationSeconds":30,"quranVerseEnabled":true,"quranShowTranslation":false,"quranVerseDurationSeconds":25,"silentJumuahEnabled":true,"silentJumuahLeadMinutes":10,"silentJumuahDurationMinutes":60}""".toByteArray()
        val patchResp = server.handleRequest(signedReq(session, "PATCH", "/api/v1/settings", patchBody))
        assertEquals(200, patchResp.statusCode)
        assertEquals("Masjid Al-Noor", settingsRepo.current.mosqueName)
        assertEquals(ThemeMode.ALWAYS_LIGHT, settingsRepo.current.themeMode)
        assertEquals(MosqueIconPreset.MINARET, settingsRepo.current.mosqueIconPreset)
        assertEquals(MosqueFontPreset.TRADITIONAL_SERIF, settingsRepo.current.mosqueFontPreset)
        assertEquals(45, settingsRepo.current.scheduleDurationSeconds)
        assertEquals(1, settingsRepo.current.hijriOffsetDays)
        assertTrue(settingsRepo.current.hijriChangeAtMidnight)
        assertTrue(settingsRepo.current.is24HourFormat)
        assertFalse(settingsRepo.current.showArabicPrayerNames)
        assertEquals(listOf("13:00", "13:45"), settingsRepo.current.jumuahTimes)
        assertEquals(15, settingsRepo.current.iqamahSubuh)
        assertTrue(settingsRepo.current.islamicCalendarSlideEnabled)
        assertEquals(30, settingsRepo.current.islamicCalendarSlideDurationSeconds)
        assertTrue(settingsRepo.current.quranVerseEnabled)
        assertFalse(settingsRepo.current.quranShowTranslation)
        assertEquals(25, settingsRepo.current.quranVerseDurationSeconds)
        assertEquals(10, settingsRepo.current.silentScreen.jumuahLeadMinutes)
        assertEquals(60, settingsRepo.current.silentScreen.jumuahDurationMinutes)

        // Add text slide
        val addBody = """{"title":"Community Dinner","body":"Saturday 7pm","durationSeconds":20}""".toByteArray()
        val addResp = server.handleRequest(signedReq(session, "POST", "/api/v1/slides/text", addBody))
        assertEquals(201, addResp.statusCode)
        val slideId = PhoneControllerJson.decode<CreateSlideResponse>(addResp.body.toString(StandardCharsets.UTF_8)).id
        assertEquals(1, contentRepo.slidesFlow.value.slides.size)

        // Edit slide title, body, and duration
        val editBody = """{"title":"Updated Dinner","body":"Sunday 6pm","durationSeconds":30}""".toByteArray()
        val editResp = server.handleRequest(signedReq(session, "PATCH", "/api/v1/slides/$slideId", editBody))
        assertEquals(200, editResp.statusCode)
        assertEquals("Updated Dinner", contentRepo.slidesFlow.value.slides.first().title)
        assertEquals("Sunday 6pm", contentRepo.slidesFlow.value.slides.first().body)
        assertEquals(30, contentRepo.slidesFlow.value.slides.first().durationSeconds)

        // Delete slide
        val delResp = server.handleRequest(signedReq(session, "DELETE", "/api/v1/slides/$slideId"))
        assertEquals(200, delResp.statusCode)
        assertEquals(0, contentRepo.slidesFlow.value.slides.size)
    }

    @Test
    fun manualSilentScreen_requiresAuthAndStartsStopsCleanly() = runBlocking {
        val now = 1_700_000_000_000L
        val (server, settingsRepo, _) = createServer(nowProvider = { now })

        assertEquals(401, server.handleRequest(HttpRequest("POST", "/api/v1/silent/start")).statusCode)
        assertEquals(401, server.handleRequest(HttpRequest("POST", "/api/v1/silent/stop")).statusCode)

        val session = authenticate(server)

        val startResp = server.handleRequest(
            signedReq(session, "POST", "/api/v1/silent/start", """{"durationMinutes":30}""".toByteArray())
        )
        assertEquals(200, startResp.statusCode)
        val expectedUntil = now + 30 * 60_000L
        assertEquals(expectedUntil, settingsRepo.current.silentScreen.manualSilentUntilEpochMillis)

        val stopResp = server.handleRequest(signedReq(session, "POST", "/api/v1/silent/stop"))
        assertEquals(200, stopResp.statusCode)
        assertEquals(0L, settingsRepo.current.silentScreen.manualSilentUntilEpochMillis)
    }

    @Test
    fun slideBudget_allowsSeventhEnabledSlide_andReportsLibraryCapacityAndSoftCycleLimit() = runBlocking {
        val (server, _, contentRepo) = createServer()
        val session = authenticate(server)

        var firstSlideId = ""
        repeat(6) { idx ->
            val r = server.handleRequest(
                signedReq(session, "POST", "/api/v1/slides/text", """{"title":"S$idx","body":"B$idx"}""".toByteArray())
            )
            assertEquals(201, r.statusCode)
            if (idx == 0) {
                firstSlideId = PhoneControllerJson.decode<CreateSlideResponse>(r.body.toString(StandardCharsets.UTF_8)).id
            }
        }

        // 7th enabled slide is now allowed (no hard 6-slide cap; soft cycle warning applies instead)
        val seventh = server.handleRequest(
            signedReq(session, "POST", "/api/v1/slides/text", """{"title":"S7","body":"B7","enabled":true}""".toByteArray())
        )
        assertEquals(201, seventh.statusCode)
        val seventhId = PhoneControllerJson.decode<CreateSlideResponse>(seventh.body.toString(StandardCharsets.UTF_8)).id
        assertEquals(7, contentRepo.slidesFlow.value.slides.size)

        // GET /api/v1/slides reports library capacity and recommended max cycle seconds
        val listResp = server.handleRequest(signedReq(session, "GET", "/api/v1/slides"))
        assertEquals(200, listResp.statusCode)
        val listed = PhoneControllerJson.decode<com.salatsign.tv.data.api.SlidesResponse>(
            listResp.body.toString(StandardCharsets.UTF_8)
        )
        assertEquals(com.salatsign.tv.engine.SlideBudget.MAX_STORED_ANNOUNCEMENTS, listed.maxRotationSlides)
        assertEquals(com.salatsign.tv.engine.SlideBudget.RECOMMENDED_MAX_CYCLE_SECONDS, listed.recommendedMaxCycleSeconds)
        assertEquals(7, listed.usedSlots)

        // Disabling and re-enabling slides succeeds
        assertEquals(
            200,
            server.handleRequest(signedReq(session, "PATCH", "/api/v1/slides/$firstSlideId", """{"enabled":false}""".toByteArray())).statusCode
        )
        assertEquals(
            200,
            server.handleRequest(signedReq(session, "PATCH", "/api/v1/slides/$seventhId", """{"enabled":false}""".toByteArray())).statusCode
        )
        assertEquals(
            200,
            server.handleRequest(signedReq(session, "PATCH", "/api/v1/slides/$seventhId", """{"enabled":true}""".toByteArray())).statusCode
        )
    }

    private fun createTestClientSslContext(): SSLContext {
        val tm = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull() ?: throw CertificateException("Missing cert")
                leaf.checkValidity()
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        return SSLContext.getInstance("TLS").apply { init(null, arrayOf(tm), null) }
    }

    @Test
    fun tcpLoopbackRoundTrip_servesStatusAndSecurityHeadersOverRealSocket() {
        val freePort = ServerSocket(0).use { it.localPort }
        val (server, _, _) = createServer(port = freePort, nowProvider = { System.currentTimeMillis() })
        assertTrue(server.start())
        try {
            val sslCtx = createTestClientSslContext()
            val conn = (URL("https://127.0.0.1:$freePort/api/v1/status").openConnection() as HttpsURLConnection).apply {
                sslSocketFactory = sslCtx.socketFactory
                hostnameVerifier = HostnameVerifier { _, _ -> true }
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, conn.responseCode)
            assertEquals("nosniff", conn.getHeaderField("X-Content-Type-Options"))
            assertEquals("DENY", conn.getHeaderField("X-Frame-Options"))
            assertNotNull(conn.getHeaderField("Content-Security-Policy"))
            val body = conn.inputStream.bufferedReader().readText()
            val status = PhoneControllerJson.decode<StatusResponse>(body)
            assertEquals("SalatSign", status.app)
            assertEquals(freePort, status.port)
        } finally {
            server.stop()
        }
    }

    private fun sendRawHttp(port: Int, rawRequest: String, shutdownOutput: Boolean = false): String {
        val sslFactory = createTestClientSslContext().socketFactory
        (sslFactory.createSocket("127.0.0.1", port) as SSLSocket).use { sock ->
            sock.soTimeout = 3000
            sock.startHandshake()
            val out = sock.getOutputStream()
            out.write(rawRequest.toByteArray(StandardCharsets.US_ASCII))
            out.flush()
            if (shutdownOutput) {
                sock.shutdownOutput()
            }
            return sock.getInputStream().bufferedReader(StandardCharsets.UTF_8).readText()
        }
    }

    @Test
    fun requestReaderLimits_enforce414_431_truncated400_timeout408_andPerIpCap503() {
        val freePort = ServerSocket(0).use { it.localPort }
        val (server, _, _) = createServer(
            port = freePort,
            nowProvider = { System.currentTimeMillis() },
            maxConnectionsPerIp = 2,
            headerDeadlineMillis = 600L
        )
        assertTrue(server.start())
        try {
            val clientFactory = createTestClientSslContext().socketFactory
            // 1. 414 URI Too Long (request line > 4096 bytes)
            val longUri = "GET /" + "a".repeat(4200) + " HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n"
            val resp414 = sendRawHttp(freePort, longUri)
            assertTrue("Expected 414, got: $resp414", resp414.startsWith("HTTP/1.1 414"))

            // 2. 431 Request Header Fields Too Large (> 64 headers)
            val manyHeaders = buildString {
                append("GET /api/v1/status HTTP/1.1\r\nHost: 127.0.0.1\r\n")
                repeat(70) { idx -> append("X-Test-$idx: val\r\n") }
                append("\r\n")
            }
            val resp431 = sendRawHttp(freePort, manyHeaders)
            assertTrue("Expected 431, got: $resp431", resp431.startsWith("HTTP/1.1 431"))

            // 3. 400 Bad Request on truncated body (EOF before Content-Length bytes)
            val truncated = "POST /api/v1/auth HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Type: application/json\r\nContent-Length: 50\r\n\r\n{\"pin\":\"2468\"}"
            val resp400 = sendRawHttp(freePort, truncated, shutdownOutput = true)
            assertTrue("Expected 400 truncated_body, got: $resp400", resp400.startsWith("HTTP/1.1 400") && resp400.contains("truncated_body"))

            // 4. 408 Request Timeout when client trickles headers past deadline
            (clientFactory.createSocket("127.0.0.1", freePort) as SSLSocket).use { slow ->
                slow.soTimeout = 3000
                slow.startHandshake()
                slow.getOutputStream().write("GET /api/v1/status HTTP/1.1\r\n".toByteArray(StandardCharsets.US_ASCII))
                slow.getOutputStream().flush()
                val resp408 = slow.getInputStream().bufferedReader(StandardCharsets.UTF_8).readText()
                assertTrue("Expected 408 timeout, got: $resp408", resp408.startsWith("HTTP/1.1 408"))
            }

            // 5. 503 Service Unavailable when per-IP connection cap (2) is exceeded
            val held1 = (clientFactory.createSocket("127.0.0.1", freePort) as SSLSocket).apply { startHandshake() }
            val held2 = (clientFactory.createSocket("127.0.0.1", freePort) as SSLSocket).apply { startHandshake() }
            try {
                // Give the accept loop a moment to register the 2 held sockets
                Thread.sleep(100)
                val resp503 = sendRawHttp(freePort, "GET /api/v1/status HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
                assertTrue("Expected 503 per-IP cap, got: $resp503", resp503.startsWith("HTTP/1.1 503"))
            } finally {
                runCatching { held1.close() }
                runCatching { held2.close() }
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun phase0_fullConfigIfMatchAndIdempotentClientUuidSlides() = runBlocking {
        val (server, settingsRepo, contentRepo) = createServer()
        val session = authenticate(server)

        // 1. GET /api/v1/config returns device identity, configVersion (2 after pairing), and ETag
        val initialCfgResp = server.handleRequest(signedReq(session, "GET", "/api/v1/config"))
        assertEquals(200, initialCfgResp.statusCode)
        assertEquals("\"2\"", initialCfgResp.etag)
        val initialCfg = PhoneControllerJson.decode<FullConfigResponse>(initialCfgResp.body.toString(StandardCharsets.UTF_8))
        assertEquals(2L, initialCfg.configVersion)
        assertTrue(initialCfg.deviceId.isNotBlank())

        // 2. Stale If-Match returns 412 Precondition Failed
        val stalePatch = server.handleRequest(
            signedReq(session, "PATCH", "/api/v1/settings", """{"deviceName":"Upstairs Left","roomGroup":"Upstairs"}""".toByteArray(), mapOf("if-match" to "\"999\""))
        )
        assertEquals(412, stalePatch.statusCode)
        assertEquals("", settingsRepo.current.deviceName)

        // 3. Matching If-Match succeeds and bumps configVersion to 3
        val goodPatch = server.handleRequest(
            signedReq(session, "PATCH", "/api/v1/settings", """{"deviceName":"Upstairs Left","roomGroup":"Upstairs","mosqueName":"Masjid Al-Huda"}""".toByteArray(), mapOf("if-match" to "\"2\""))
        )
        assertEquals(200, goodPatch.statusCode)
        assertEquals("\"3\"", goodPatch.etag)
        assertEquals("Upstairs Left", settingsRepo.current.deviceName)
        assertEquals("Upstairs", settingsRepo.current.roomGroup)
        assertEquals(3L, settingsRepo.current.configVersion)

        // 4. Client-supplied UUID on POST /api/v1/slides/text is idempotent on retry (no duplicate created)
        val clientUuid = "client-slide-uuid-1234"
        val slidePayload = """{"id":"$clientUuid","title":"Friday Khutbah","body":"1:00 PM sharp","durationSeconds":20}""".toByteArray()
        val firstPost = server.handleRequest(signedReq(session, "POST", "/api/v1/slides/text", slidePayload))
        assertEquals(201, firstPost.statusCode)
        assertEquals(1, contentRepo.slidesFlow.value.slides.size)
        assertEquals(4L, settingsRepo.current.configVersion)

        val retryPost = server.handleRequest(signedReq(session, "POST", "/api/v1/slides/text", slidePayload))
        assertEquals(200, retryPost.statusCode)
        assertEquals(1, contentRepo.slidesFlow.value.slides.size)
        assertEquals(4L, settingsRepo.current.configVersion)

        // 5. PUT /api/v1/slides/{id} upserts cleanly
        val putResp = server.handleRequest(
            signedReq(session, "PUT", "/api/v1/slides/$clientUuid", """{"title":"Friday Khutbah Updated","body":"1:15 PM","durationSeconds":25}""".toByteArray(), mapOf("if-match" to "\"4\""))
        )
        assertEquals(200, putResp.statusCode)
        assertEquals("Friday Khutbah Updated", contentRepo.slidesFlow.value.slides.first().title)
        assertEquals(5L, settingsRepo.current.configVersion)

        // 6. PUT /api/v1/config replaces settings & slides atomically with If-Match
        val putConfig = server.handleRequest(
            signedReq(session, "PUT", "/api/v1/config", """{"settings":{"mosqueName":"Masjid Al-Noor"},"slides":[{"id":"s-1","type":"TEXT","title":"Welcome","body":"Assalamu alaikum","durationSeconds":15,"enabled":true}]}""".toByteArray(), mapOf("if-match" to "\"5\""))
        )
        assertEquals(200, putConfig.statusCode)
        val updatedCfg = PhoneControllerJson.decode<FullConfigResponse>(putConfig.body.toString(StandardCharsets.UTF_8))
        assertEquals(6L, updatedCfg.configVersion)
        assertEquals("Masjid Al-Noor", updatedCfg.settings.mosqueName)
        assertEquals(1, updatedCfg.slides.size)
        assertEquals("s-1", updatedCfg.slides.first().id)
    }

    @Test
    fun phase1_browserPairingRoleEnforcementRevocationAndPinDisable() = runBlocking {
        val (server, settingsRepo, _) = createServer()

        // 1. Generate a MANAGE pairing code on the TV and pair a browser via ECDH handshake
        val manageSession = pairSession(server, RemoteRole.MANAGE, "Imam iPhone", "ImamPassword2026!", "192.168.4.50")
        assertTrue(manageSession.pairedToken.isNotBlank())
        assertFalse(settingsRepo.current.lanPinLoginEnabled)

        // 2. Paired MANAGE device can access settings and list devices
        assertEquals(200, server.handleRequest(signedReq(manageSession, "GET", "/api/v1/settings")).statusCode)
        val devicesResp = server.handleRequest(signedReq(manageSession, "GET", "/api/v1/devices"))
        assertEquals(200, devicesResp.statusCode)
        val devicesList = PhoneControllerJson.decode<PairedDevicesResponse>(devicesResp.body.toString(StandardCharsets.UTF_8))
        assertEquals(1, devicesList.devices.size)

        // 3. Pair a NOTIFY-only device -> allowed on /auth/me, blocked (403) on management endpoints
        val notifySession = pairSession(server, RemoteRole.NOTIFY, "Volunteer Phone", "VolunteerPass2026!")

        val meResp = server.handleRequest(signedReq(notifySession, "GET", "/api/v1/auth/me"))
        assertEquals(200, meResp.statusCode)
        assertEquals("NOTIFY", PhoneControllerJson.decode<AuthMeResponse>(meResp.body.toString(StandardCharsets.UTF_8)).role)
        assertEquals(
            403,
            server.handleRequest(signedReq(notifySession, "PATCH", "/api/v1/settings", """{"mosqueName":"X"}""".toByteArray())).statusCode
        )

        // 4. Revoking a paired device makes its session fail immediately (401)
        val revokeResp = server.handleRequest(
            signedReq(manageSession, "DELETE", "/api/v1/devices/${manageSession.deviceId}")
        )
        assertEquals(200, revokeResp.statusCode)
        assertEquals(401, server.handleRequest(signedReq(manageSession, "GET", "/api/v1/settings")).statusCode)
    }

    @Test
    fun phase3_urgentNoticeForNotifyRoleAndHmacSignedPeerSyncPreservesLocalIdentity() = runBlocking {
        val now = 1_700_000_000_000L
        val (server, settingsRepo, _) = createServer(nowProvider = { now })
        settingsRepo.setDeviceIdentity("Upstairs Left", "Upstairs")
        settingsRepo.setThemeMode(ThemeMode.ALWAYS_LIGHT)

        // 1. Pair a NOTIFY-only phone -> CAN send and clear Urgent Notices!
        val notifySession = pairSession(server, RemoteRole.NOTIFY, "Volunteer", "VolunteerPass2026!")

        val sendResp = server.handleRequest(
            signedReq(
                notifySession,
                "POST",
                "/api/v1/notices",
                """{"title":"Parking","message":"Move silver car ABC-123","durationMinutes":10}""".toByteArray()
            )
        )
        assertEquals(200, sendResp.statusCode)
        val noticeBody = PhoneControllerJson.decode<UrgentNoticeResponse>(sendResp.body.toString(StandardCharsets.UTF_8))
        assertTrue(noticeBody.active)
        assertEquals("Move silver car ABC-123", noticeBody.notice?.message)
        assertEquals(now + 10 * 60_000L, settingsRepo.current.activeUrgentNotice?.expiresAtEpochMillis)

        // Clear notice
        assertEquals(200, server.handleRequest(signedReq(notifySession, "DELETE", "/api/v1/notices")).statusCode)
        assertNull(settingsRepo.current.activeUrgentNotice)

        // Paired device (even NOTIFY role) can rename itself via PATCH /api/v1/auth/me
        val renameResp = server.handleRequest(
            signedReq(
                notifySession,
                "PATCH",
                "/api/v1/auth/me",
                """{"deviceName":"Rocky Pixel 9"}""".toByteArray()
            )
        )
        assertEquals(200, renameResp.statusCode)
        val renamedMe = PhoneControllerJson.decode<AuthMeResponse>(renameResp.body.toString(StandardCharsets.UTF_8))
        assertEquals("Rocky Pixel 9", renamedMe.deviceName)
        assertTrue(settingsRepo.current.pairedDevices.any { it.deviceName == "Rocky Pixel 9" })

        // 2. Pair a MANAGE phone -> create group join code & join peer TV B
        val manageSession = pairSession(server, RemoteRole.MANAGE, "Admin", "AdminPass2026!")

        // Generate 6-digit Pair Phone code on this TV (shared for phone pairing & Multi-TV linking)
        val joinCode = server.pairingManager.generatePairingCode(com.salatsign.tv.security.RemoteRole.MANAGE).code
        assertEquals(6, joinCode.length)

        // Review 4 H1 + Review 5 R5-2: Peer join uses PBKDF2-HMAC code proof (zero cleartext code!)
        // and ephemeral ECDH + AES-256-GCM so groupSecretHex is never sent in cleartext.
        val clientKp = com.salatsign.tv.security.PeerJoinCrypto.generateEphemeralKeyPair()
        val clientPubB64 = com.salatsign.tv.security.PeerJoinCrypto.encodePublicKey(clientKp)
        val identityKp = com.salatsign.tv.security.PeerJoinCrypto.generateEphemeralKeyPair()
        val identityPubB64 = com.salatsign.tv.security.PeerJoinCrypto.encodePublicKey(identityKp)
        val codeProofHex = com.salatsign.tv.security.PeerJoinCrypto.computeJoinCodeProof(
            joinCode, "tv-downstairs-1", clientPubB64, identityPubB64
        )
        val peerJoinResp = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/peer/join",
                body = """{"codeProofHex":"$codeProofHex","deviceId":"tv-downstairs-1","deviceName":"Downstairs Left","roomGroup":"Downstairs","host":"192.168.4.40","port":8088,"clientPublicKeyBase64":"$clientPubB64","identityPublicKeyBase64":"$identityPubB64"}""".toByteArray()
            )
        )
        assertEquals(200, peerJoinResp.statusCode)
        val rawJoinJson = peerJoinResp.body.toString(StandardCharsets.UTF_8)
        assertFalse("Group secret must NOT appear in cleartext", rawJoinJson.contains(settingsRepo.current.groupSecretHex))
        val envelope = PhoneControllerJson.decode<PeerJoinResponse>(rawJoinJson)
        val decryptedBytes = com.salatsign.tv.security.PeerJoinCrypto.decryptFromServer(
            clientKp, envelope.serverPublicKeyBase64, envelope.ivBase64, envelope.ciphertextBase64, joinCode
        )
        val joined = PhoneControllerJson.decode<PeerJoinSecretPayload>(decryptedBytes.toString(StandardCharsets.UTF_8))
        assertTrue(joined.groupSecretHex.length == 64)

        val peersResp = server.handleRequest(signedReq(manageSession, "GET", "/api/v1/peers"))
        assertEquals(200, peersResp.statusCode)
        val peerList = PhoneControllerJson.decode<PeerListResponse>(peersResp.body.toString(StandardCharsets.UTF_8))
        assertTrue(peerList.groupLinked)
        assertEquals(1, peerList.peers.size)

        // 3. Unsigned peer sync is rejected (401)
        val unsignedSync = server.handleRequest(HttpRequest("GET", "/api/v1/peer/sync"))
        assertEquals(401, unsignedSync.statusCode)

        // 4. Valid HMAC-signed peer sync (bound to target deviceId) adopts newer config, strips unsafe imageFile (H3),
        // preserves local TV identity + ThemeMode (D24), and returns an authenticated response signature (H2)!
        val selfDeviceId = settingsRepo.ensureDeviceId()
        val syncPayload = PeerSyncPayload(
            originDeviceId = "tv-downstairs-1",
            configVersion = 99L,
            settings = SettingsPatchRequest(
                deviceName = "SHOULD_NOT_OVERWRITE",
                roomGroup = "SHOULD_NOT_OVERWRITE",
                themeMode = "ALWAYS_DARK",
                mosqueName = "Masjid Al-Falah"
            ),
            slides = listOf(
                SlideDto(
                    id = "slide-evil",
                    type = "IMAGE",
                    title = "Traversal",
                    body = "",
                    imageFile = "../../evil.pb",
                    durationSeconds = 15,
                    enabled = true
                )
            )
        )
        val (syncIv, syncCt) = com.salatsign.tv.security.PeerJoinCrypto.encryptGroupPayload(
            PhoneControllerJson.encode(syncPayload).toByteArray(StandardCharsets.UTF_8),
            joined.groupSecretHex
        )
        val syncBytes = PhoneControllerJson.encode(
            com.salatsign.tv.data.api.EncryptedPeerSyncEnvelope(
                encrypted = true,
                ivBase64 = syncIv,
                ciphertextBase64 = syncCt
            )
        ).toByteArray(StandardCharsets.UTF_8)
        val nonce = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val sig = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            joined.groupSecretHex, "POST", "/api/v1/peer/sync", "tv-downstairs-1", selfDeviceId, now, nonce, syncBytes
        )
        val signedSyncResp = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/peer/sync",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "tv-downstairs-1",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfDeviceId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to nonce,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to sig
                ),
                body = syncBytes
            )
        )
        assertEquals(200, signedSyncResp.statusCode)
        val syncAck = PhoneControllerJson.decode<PeerSyncAckResponse>(signedSyncResp.body.toString(StandardCharsets.UTF_8))
        assertTrue(syncAck.adopted)
        assertEquals(99L, syncAck.configVersion)
        assertTrue(syncAck.missingAssets.isEmpty())

        // Review 5 R5-3: Older incoming version returns adopted=false without downgrading configVersion
        val stalePayload = syncPayload.copy(configVersion = 50L)
        val (staleIv, staleCt) = com.salatsign.tv.security.PeerJoinCrypto.encryptGroupPayload(
            PhoneControllerJson.encode(stalePayload).toByteArray(StandardCharsets.UTF_8),
            joined.groupSecretHex
        )
        val staleBytes = PhoneControllerJson.encode(
            com.salatsign.tv.data.api.EncryptedPeerSyncEnvelope(
                encrypted = true,
                ivBase64 = staleIv,
                ciphertextBase64 = staleCt
            )
        ).toByteArray(StandardCharsets.UTF_8)
        val staleNonce = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val staleSig = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            joined.groupSecretHex, "POST", "/api/v1/peer/sync", "tv-downstairs-1", selfDeviceId, now, staleNonce, staleBytes
        )
        val staleResp = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/peer/sync",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "tv-downstairs-1",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfDeviceId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to staleNonce,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to staleSig
                ),
                body = staleBytes
            )
        )
        assertEquals(200, staleResp.statusCode)
        val staleAck = PhoneControllerJson.decode<PeerSyncAckResponse>(staleResp.body.toString(StandardCharsets.UTF_8))
        assertFalse(staleAck.adopted)
        assertEquals(99L, staleAck.configVersion)

        // Review 5 R5-6: Signed /peer/ping returns signed response
        val pingNonce = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val pingSig = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            joined.groupSecretHex, "GET", "/api/v1/peer/ping", "tv-downstairs-1", selfDeviceId, now, pingNonce, ByteArray(0)
        )
        val pingResp = server.handleRequest(
            HttpRequest(
                method = "GET",
                path = "/api/v1/peer/ping",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "tv-downstairs-1",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfDeviceId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to pingNonce,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to pingSig
                )
            )
        )
        assertEquals(200, pingResp.statusCode)
        assertTrue(
            com.salatsign.tv.security.PeerHmacAuth.verifyResponse(
                joined.groupSecretHex, selfDeviceId, pingNonce,
                pingResp.extraHeaders[com.salatsign.tv.security.PeerHmacAuth.HEADER_RESP_TIMESTAMP],
                pingResp.extraHeaders[com.salatsign.tv.security.PeerHmacAuth.HEADER_RESP_SIGNATURE],
                pingResp.body, now
            )
        )

        // Review 5 R5-1: ECIES-encrypted /peer/rotate updates local groupSecretHex cleanly
        val (selfEcPub, _) = settingsRepo.ensureDeviceEcKeyPair()
        val rotatedSecret = com.salatsign.tv.security.PeerHmacAuth.generateGroupSecretHex()
        val rotPayloadBytes = PhoneControllerJson.encode(
            PeerSecretRotatePayload(newGroupSecretHex = rotatedSecret, removedDeviceId = "tv-retired")
        ).toByteArray(StandardCharsets.UTF_8)
        val rotEnv = com.salatsign.tv.security.PeerJoinCrypto.encryptForRecipientPublicKey(selfEcPub, selfDeviceId, rotPayloadBytes)
        val rotReqBytes = PhoneControllerJson.encode(
            PeerSecretRotateRequest(rotEnv.serverPublicKeyBase64, rotEnv.ivBase64, rotEnv.ciphertextBase64)
        ).toByteArray(StandardCharsets.UTF_8)
        assertFalse("Rotated secret must NOT appear in cleartext", rotReqBytes.toString(StandardCharsets.UTF_8).contains(rotatedSecret))
        val rotNonce = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val rotSig = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            joined.groupSecretHex, "POST", "/api/v1/peer/rotate", "tv-downstairs-1", selfDeviceId, now, rotNonce, rotReqBytes
        )
        val rotResp = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/peer/rotate",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "tv-downstairs-1",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfDeviceId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to rotNonce,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to rotSig
                ),
                body = rotReqBytes
            )
        )
        assertEquals(200, rotResp.statusCode)
        assertEquals(rotatedSecret, settingsRepo.current.groupSecretHex)

        // Review 6 R6-2: Peer list sync MUST NOT overwrite an already-pinned EC public key
        val evilKeySwapPayload = syncPayload.copy(
            configVersion = 99L,
            peers = listOf(
                com.salatsign.tv.security.PeerTvRecord(
                    deviceId = "tv-downstairs-1",
                    deviceName = "Downstairs Left",
                    roomGroup = "Downstairs",
                    lastKnownHost = "192.168.4.40",
                    port = 8088,
                    publicKeyBase64 = "EVIL_SUBSTITUTED_PUBLIC_KEY"
                )
            )
        )
        server.applyIncomingPeerSync(evilKeySwapPayload, settingsRepo.current)
        val pinnedPeer = settingsRepo.current.peerTvs.first { it.deviceId == "tv-downstairs-1" }
        assertEquals(identityPubB64, pinnedPeer.publicKeyBase64)

        // Review 6 R6-1: Equal-version ack with zero missing assets maps to delivered (in sync)
        val equalAck = PeerSyncAckResponse(configVersion = 99L, adopted = false, missingAssets = emptyList())
        val equalDelivery = PeerSyncClient.mapSyncAckToDeliveryStatus(pinnedPeer, equalAck, pushedConfigVersion = 99L)
        assertEquals("delivered", equalDelivery.status)
        assertEquals(true, equalDelivery.adopted)

        val missingAssetAck = PeerSyncAckResponse(configVersion = 98L, adopted = false, missingAssets = listOf("poster.jpg"))
        val missingDelivery = PeerSyncClient.mapSyncAckToDeliveryStatus(pinnedPeer, missingAssetAck, pushedConfigVersion = 99L)
        assertEquals("missing_assets", missingDelivery.status)

        // Review 5 R5-5: Signed /peer/leave removes leaving peer from peerTvs
        val leaveNonce = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val leaveSig = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            rotatedSecret, "POST", "/api/v1/peer/leave", "tv-downstairs-1", selfDeviceId, now, leaveNonce, "{}".toByteArray()
        )
        val peerLeaveResp = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/peer/leave",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "tv-downstairs-1",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfDeviceId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to leaveNonce,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to leaveSig
                ),
                body = "{}".toByteArray()
            )
        )
        assertEquals(200, peerLeaveResp.statusCode)
        assertTrue(settingsRepo.current.peerTvs.isEmpty())

        // Review 4 H2: Response must carry a valid HMAC signature bound to request nonce + responder deviceId
        assertTrue(
            com.salatsign.tv.security.PeerHmacAuth.verifyResponse(
                groupSecretHex = joined.groupSecretHex,
                expectedResponderDeviceId = selfDeviceId,
                requestNonce = nonce,
                responseTimestampHeader = signedSyncResp.extraHeaders[com.salatsign.tv.security.PeerHmacAuth.HEADER_RESP_TIMESTAMP],
                responseSignatureHeader = signedSyncResp.extraHeaders[com.salatsign.tv.security.PeerHmacAuth.HEADER_RESP_SIGNATURE],
                responseBody = signedSyncResp.body,
                nowEpochMillis = now
            )
        )
        assertEquals(99L, settingsRepo.current.configVersion)
        assertEquals("Masjid Al-Falah", settingsRepo.current.mosqueName)
        // Local-only fields MUST remain untouched (D24)
        assertEquals("Upstairs Left", settingsRepo.current.deviceName)
        assertEquals("Upstairs", settingsRepo.current.roomGroup)
        assertEquals(ThemeMode.ALWAYS_LIGHT, settingsRepo.current.themeMode)

        // 5. Review 4 M3: Remove TV & Rotate Secret + Leave Group
        val removeResp = server.handleRequest(
            signedReq(manageSession, "POST", "/api/v1/peers/remove", """{"deviceId":"tv-downstairs-1"}""".toByteArray())
        )
        assertEquals(200, removeResp.statusCode)
        assertTrue(settingsRepo.current.peerTvs.isEmpty())
        assertEquals("", settingsRepo.current.groupSecretHex)
    }

    @Test
    fun review4_staticAssetsServedAndPutConfigRejectsTraversalImageFile() = runBlocking {
        val (server, _, _) = createServer()
        val session = authenticate(server)

        // Review 4 L1: /app.js, /crypto.js, /theme-init.js, and /app.css served cleanly for strict CSP
        val jsResp = server.handleRequest(HttpRequest("GET", "/app.js"))
        assertEquals(200, jsResp.statusCode)
        assertTrue(jsResp.contentType.contains("javascript"))
        val cryptoResp = server.handleRequest(HttpRequest("GET", "/crypto.js"))
        assertEquals(200, cryptoResp.statusCode)
        assertTrue(cryptoResp.contentType.contains("javascript"))
        val themeInitResp = server.handleRequest(HttpRequest("GET", "/theme-init.js"))
        assertEquals(200, themeInitResp.statusCode)
        assertTrue(themeInitResp.contentType.contains("javascript"))
        val cssResp = server.handleRequest(HttpRequest("GET", "/app.css"))
        assertEquals(200, cssResp.statusCode)
        assertTrue(cssResp.contentType.contains("text/css"))

        // Review 4 H3: PUT /api/v1/config rejects unsafe imageFile path traversal
        val badConfigResp = server.handleRequest(
            signedReq(session, "PUT", "/api/v1/config", """{"slides":[{"id":"s1","type":"IMAGE","title":"Bad","body":"","imageFile":"../pin.dat","durationSeconds":15,"enabled":true}]}""".toByteArray())
        )
        assertEquals(400, badConfigResp.statusCode)
    }

    @Test
    fun review7_peerKeyMismatchFlaggedAndAcceptedByManageAdmin() = runBlocking {
        val (server, settingsRepo, _) = createServer()
        val session = authenticate(server)
        val selfId = settingsRepo.ensureDeviceId()
        val peerA = com.salatsign.tv.security.PeerTvRecord(
            deviceId = "tv-hall-a",
            deviceName = "Hall A",
            lastKnownHost = "127.0.0.1",
            port = 8088,
            publicKeyBase64 = "ORIGINAL_PINNED_KEY_A"
        )
        settingsRepo.setGroupSecretHex(com.salatsign.tv.security.PeerHmacAuth.generateGroupSecretHex())
        settingsRepo.setPeerTvs(listOf(peerA))

        val syncPayload = PeerSyncPayload(
            originDeviceId = "tv-hall-b",
            configVersion = 2L,
            settings = SettingsPatchRequest(),
            slides = emptyList(),
            peers = listOf(peerA.copy(publicKeyBase64 = "NEW_RESET_KEY_A"))
        )
        server.applyIncomingPeerSync(syncPayload, settingsRepo.current)
        assertEquals("ORIGINAL_PINNED_KEY_A", settingsRepo.current.peerTvs.first().publicKeyBase64)

        val expectedFp = com.salatsign.tv.security.PeerJoinCrypto.keyFingerprint("NEW_RESET_KEY_A")
        val peersResp = server.handleRequest(signedReq(session, "GET", "/api/v1/peers"))
        assertEquals(200, peersResp.statusCode)
        val peersDto = PhoneControllerJson.decode<PeerListResponse>(String(peersResp.body))
        assertEquals(1, peersDto.keyMismatches.size)
        assertEquals("tv-hall-a", peersDto.keyMismatches.first().deviceId)
        assertEquals("NEW_RESET_KEY_A", peersDto.keyMismatches.first().candidatePublicKeyBase64)
        assertEquals(expectedFp, peersDto.keyMismatches.first().candidateFingerprint)

        val badAcceptResp = server.handleRequest(
            signedReq(session, "POST", "/api/v1/peers/accept-key", """{"deviceId":"tv-hall-a","expectedFingerprint":"0000-0000-0000"}""".toByteArray())
        )
        assertEquals(409, badAcceptResp.statusCode)
        assertEquals("ORIGINAL_PINNED_KEY_A", settingsRepo.current.peerTvs.first().publicKeyBase64)

        val acceptResp = server.handleRequest(
            signedReq(session, "POST", "/api/v1/peers/accept-key", """{"deviceId":"tv-hall-a","expectedFingerprint":"$expectedFp"}""".toByteArray())
        )
        assertEquals(200, acceptResp.statusCode)
        val afterDto = PhoneControllerJson.decode<PeerListResponse>(String(acceptResp.body))
        assertTrue(afterDto.keyMismatches.isEmpty())
        assertEquals("NEW_RESET_KEY_A", settingsRepo.current.peerTvs.first().publicKeyBase64)
        assertTrue(selfId != "tv-hall-a")
    }

    @Test
    fun review7_rotationRetryQueueExposesPendingAndGaveUpStates() = runBlocking {
        val (server, settingsRepo, _) = createServer()
        val session = authenticate(server)
        val selfId = settingsRepo.ensureDeviceId()
        val oldSecret = com.salatsign.tv.security.PeerHmacAuth.generateGroupSecretHex()
        val offlineKey = com.salatsign.tv.security.PeerJoinCrypto.encodePublicKey(
            com.salatsign.tv.security.PeerJoinCrypto.generateEphemeralKeyPair()
        )
        val offlinePeer = com.salatsign.tv.security.PeerTvRecord(
            deviceId = "tv-offline-1",
            deviceName = "Offline Hall",
            lastKnownHost = "127.0.0.1",
            port = 1,
            publicKeyBase64 = offlineKey
        )
        val removedPeer = com.salatsign.tv.security.PeerTvRecord(
            deviceId = "tv-removed-1",
            deviceName = "Removed Hall",
            lastKnownHost = "127.0.0.1",
            port = 1,
            publicKeyBase64 = "REMOVED_KEY"
        )
        settingsRepo.setGroupSecretHex(oldSecret)
        settingsRepo.setPeerTvs(listOf(offlinePeer, removedPeer))

        val removeResp = server.handleRequest(
            signedReq(session, "POST", "/api/v1/peers/remove", """{"deviceId":"tv-removed-1"}""".toByteArray())
        )
        assertEquals(200, removeResp.statusCode)
        val pendingDto = PhoneControllerJson.decode<PeerListResponse>(String(removeResp.body))
        val pendingRot = pendingDto.rotationStatuses.firstOrNull { it.deviceId == "tv-offline-1" }
        assertNotNull(pendingRot)
        assertEquals("pending", pendingRot!!.state)
        assertEquals(1, pendingRot.attempts)

        repeat(SalatSignLocalServer.MAX_ROTATION_RETRY_ATTEMPTS) {
            server.retryPendingRotations(selfId)
        }
        val finalResp = server.handleRequest(signedReq(session, "GET", "/api/v1/peers"))
        assertEquals(200, finalResp.statusCode)
        val finalDto = PhoneControllerJson.decode<PeerListResponse>(String(finalResp.body))
        val gaveUpRot = finalDto.rotationStatuses.firstOrNull { it.deviceId == "tv-offline-1" }
        assertNotNull(gaveUpRot)
        assertEquals("gave_up", gaveUpRot!!.state)
        assertEquals(SalatSignLocalServer.MAX_ROTATION_RETRY_ATTEMPTS, gaveUpRot.attempts)
    }

    @Test
    fun passwordLockoutIsIsolatedPerIpAndDoesNotBlockOtherAdmins() = runBlocking {
        val (server, _, _) = createServer()
        val paired = pairSession(server, RemoteRole.MANAGE, "Admin Phone", "AdminSecret2026!")

        // Attacker IP exhausts 5 failed password attempts and gets locked out
        repeat(5) {
            val (resp, _) = encryptedAuthPost(server, "/api/v1/auth", remoteAddress = "192.168.1.99") {
                """{"password":"WrongPassword99!","deviceId":"${paired.deviceId}"}"""
            }
            assertEquals(401, resp.statusCode)
        }
        assertEquals(5, server.currentRemoteFailedAttemptsForIp("192.168.1.99"))

        // Attacker IP is now locked out (429)
        val (lockedResp, _) = encryptedAuthPost(server, "/api/v1/auth", remoteAddress = "192.168.1.99") {
            """{"password":"AdminSecret2026!","deviceId":"${paired.deviceId}"}"""
        }
        assertEquals(429, lockedResp.statusCode)

        // Legitimate mosque admin on another phone IP can still log in immediately
        val (adminResp, _) = encryptedAuthPost(server, "/api/v1/auth", remoteAddress = "192.168.1.42") {
            """{"password":"AdminSecret2026!","deviceId":"${paired.deviceId}"}"""
        }
        assertEquals(200, adminResp.statusCode)
        assertEquals(0, server.currentRemoteFailedAttemptsForIp("192.168.1.42"))
        // Attacker IP remains locked out
        assertEquals(5, server.currentRemoteFailedAttemptsForIp("192.168.1.99"))
    }

    @Test
    fun contentTypeAndOriginHeadersEnforceCsrfProtection() = runBlocking {
        val (server, _, _) = createServer()

        // text/plain simple cross-site POST to /api/v1/auth is rejected with 415
        val wrongCt = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/auth",
                headers = mapOf("content-type" to "text/plain"),
                body = """{"password":"AdminSecret2026!"}""".toByteArray()
            )
        )
        assertEquals(415, wrongCt.statusCode)

        // Cross-origin Origin header is rejected with 403
        val badOrigin = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/auth",
                headers = mapOf(
                    "host" to "127.0.0.1:8787",
                    "origin" to "https://evil.example.com",
                    "content-type" to "application/json"
                ),
                body = """{"password":"AdminSecret2026!"}""".toByteArray()
            )
        )
        assertEquals(403, badOrigin.statusCode)

        // Cross-site Sec-Fetch-Site header is rejected with 403
        val badFetchSite = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/auth/handshake",
                headers = mapOf(
                    "host" to "127.0.0.1:8787",
                    "sec-fetch-site" to "cross-site",
                    "content-type" to "application/json"
                ),
                body = "{}".toByteArray()
            )
        )
        assertEquals(403, badFetchSite.statusCode)

        // Same-origin HTTPS Origin + application/json succeeds on handshake
        val kp = PhoneSessionCrypto.generateKeyPair()
        val goodReq = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/auth/handshake",
                headers = mapOf(
                    "host" to "127.0.0.1:8787",
                    "origin" to "https://127.0.0.1:8787",
                    "sec-fetch-site" to "same-origin",
                    "content-type" to "application/json; charset=utf-8"
                ),
                body = """{"protocolVersion":2,"clientPublicKeyBase64":"${kp.publicKeySpkiBase64}","clientNonceHex":"0102030405060708090a0b0c0d0e0f10"}""".toByteArray()
            )
        )
        assertEquals(200, goodReq.statusCode)
    }

    @Test
    fun concurrentImageUploadReturns503WhenUploadSlotIsBusy() = runBlocking {
        val (server, _, _) = createServer()
        val session = authenticate(server)

        assertTrue(server.tryAcquireUploadSlotForTest())
        try {
            val busyLogo = server.handleRequest(
                signedReq(session, "POST", "/api/v1/logo", byteArrayOf(1, 2, 3), mapOf("content-type" to "image/png"))
            )
            assertEquals(503, busyLogo.statusCode)

            val busySlide = server.handleRequest(
                signedReq(session, "POST", "/api/v1/slides/image", byteArrayOf(1, 2, 3), mapOf("content-type" to "image/png"))
            )
            assertEquals(503, busySlide.statusCode)
        } finally {
            server.releaseUploadSlotForTest()
        }
    }

    @Test
    fun peerSyncPayloadIsEncryptedOnWireAndNeverExposesPasswordHash() = runBlocking {
        val now = 1_700_000_000_000L
        val (server, settingsRepo, _) = createServer(nowProvider = { now })
        val secret = com.salatsign.tv.security.PeerHmacAuth.generateGroupSecretHex()
        settingsRepo.setGroupSecretHex(secret)
        val selfId = settingsRepo.ensureDeviceId()

        val pair = pairSession(server, RemoteRole.MANAGE, "Admin", "UniqueMosquePass99!")

        val nonce = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val sig = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            groupSecretHex = secret,
            method = "GET",
            path = "/api/v1/peer/sync",
            peerId = "peer-tv-2",
            targetDeviceId = selfId,
            timestampMillis = now,
            nonce = nonce,
            body = ByteArray(0)
        )
        val resp = server.handleRequest(
            HttpRequest(
                method = "GET",
                path = "/api/v1/peer/sync",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "peer-tv-2",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to nonce,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to sig
                )
            )
        )
        assertEquals(200, resp.statusCode)
        val wireBody = String(resp.body)
        assertFalse(wireBody.contains("passwordHashHex"))
        assertTrue(wireBody.contains("\"ciphertextBase64\""))

        val env = PhoneControllerJson.decode<com.salatsign.tv.data.api.EncryptedPeerSyncEnvelope>(wireBody)
        val plain = com.salatsign.tv.security.PeerJoinCrypto.decryptGroupPayload(env.ivBase64, env.ciphertextBase64, secret)
        val payload = PhoneControllerJson.decode<com.salatsign.tv.data.api.PeerSyncPayload>(String(plain))
        assertTrue(payload.pairedDevices.any { it.deviceId == pair.deviceId && it.hasPassword })
    }

    @Test
    fun validateOriginHeaderRejectsMismatchedSchemeOrPort() {
        val (server, _, _) = createServer()
        val wrongPort = server.validateOriginHeader(
            HttpRequest("POST", "/api/v1/settings", headers = mapOf("host" to "192.168.1.10:8088", "origin" to "https://192.168.1.10:9999"))
        )
        assertEquals(403, wrongPort?.statusCode)
        val wrongScheme = server.validateOriginHeader(
            HttpRequest("POST", "/api/v1/settings", headers = mapOf("host" to "192.168.1.10:8088", "origin" to "http://192.168.1.10:8088"))
        )
        assertEquals(403, wrongScheme?.statusCode)
        val exactMatch = server.validateOriginHeader(
            HttpRequest("POST", "/api/v1/settings", headers = mapOf("host" to "192.168.1.10:8088", "origin" to "https://192.168.1.10:8088"))
        )
        assertEquals(null, exactMatch)
    }

    @Test
    fun plaintextPeerSyncIsRejectedAndLiteralCiphertextBase64SlideRoundTrips() = runBlocking {
        val now = 1_700_000_000_000L
        val (server, settingsRepo, _) = createServer(nowProvider = { now })
        val secret = com.salatsign.tv.security.PeerHmacAuth.generateGroupSecretHex()
        settingsRepo.setGroupSecretHex(secret)
        val selfId = settingsRepo.ensureDeviceId()

        val plainPayload = PeerSyncPayload(
            originDeviceId = "peer-tv-2",
            configVersion = 5L,
            serverTimeEpochMillis = now,
            settings = SettingsPatchRequest(mosqueName = "Masjid Test"),
            slides = listOf(
                SlideDto(
                    id = "slide-lit",
                    type = "TEXT",
                    title = "Literal ciphertextBase64 test",
                    body = "Body mentioning ciphertextBase64 text",
                    durationSeconds = 15,
                    enabled = true
                )
            )
        )
        val plainBytes = PhoneControllerJson.encode(plainPayload).toByteArray(StandardCharsets.UTF_8)
        val nonce1 = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val sig1 = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            secret, "POST", "/api/v1/peer/sync", "peer-tv-2", selfId, now, nonce1, plainBytes
        )
        val plainResp = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/peer/sync",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "peer-tv-2",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to nonce1,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to sig1
                ),
                body = plainBytes
            )
        )
        assertEquals(400, plainResp.statusCode)
        assertTrue(String(plainResp.body).contains("encryption_required"))

        // Encrypted payload containing literal "ciphertextBase64" inside a slide round-trips cleanly
        val (iv, ct) = com.salatsign.tv.security.PeerJoinCrypto.encryptGroupPayload(plainBytes, secret)
        val encBytes = PhoneControllerJson.encode(
            com.salatsign.tv.data.api.EncryptedPeerSyncEnvelope(encrypted = true, ivBase64 = iv, ciphertextBase64 = ct)
        ).toByteArray(StandardCharsets.UTF_8)
        val nonce2 = com.salatsign.tv.security.PeerHmacAuth.generateNonce()
        val sig2 = com.salatsign.tv.security.PeerHmacAuth.computeSignature(
            secret, "POST", "/api/v1/peer/sync", "peer-tv-2", selfId, now, nonce2, encBytes
        )
        val encResp = server.handleRequest(
            HttpRequest(
                method = "POST",
                path = "/api/v1/peer/sync",
                headers = mapOf(
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_PEER_ID to "peer-tv-2",
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TARGET_ID to selfId,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_TIMESTAMP to now.toString(),
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_NONCE to nonce2,
                    com.salatsign.tv.security.PeerHmacAuth.HEADER_SIGNATURE to sig2
                ),
                body = encBytes
            )
        )
        assertEquals(200, encResp.statusCode)

        // Wrong key fails HKDF-SHA256 + AES-GCM decryption
        val wrongSecret = com.salatsign.tv.security.PeerHmacAuth.generateGroupSecretHex()
        var failed = false
        try {
            com.salatsign.tv.security.PeerJoinCrypto.decryptGroupPayload(iv, ct, wrongSecret)
        } catch (_: Exception) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun concurrentWrongPasswordsCountAllFailuresAndDeviceIdChecksSinglePhone() = runBlocking {
        val (server, _, _) = createServer()

        val pairA = pairSession(server, RemoteRole.MANAGE, "Phone A", "PhoneASecret2026!")
        pairSession(server, RemoteRole.MANAGE, "Phone B", "PhoneBSecret2026!")

        // Passing Phone A's deviceId with Phone B's password MUST fail (verifies only Phone A)
        val (crossDeviceResp, _) = encryptedAuthPost(server, "/api/v1/auth", remoteAddress = "192.168.1.77") {
            """{"password":"PhoneBSecret2026!","deviceId":"${pairA.deviceId}"}"""
        }
        assertEquals(401, crossDeviceResp.statusCode)

        // 4 concurrent wrong-password attempts from a fresh IP all reserve their failures upfront -> 5th is 429
        val results = coroutineScope {
            (1..4).map {
                async(Dispatchers.Default) {
                    val (r, _) = encryptedAuthPost(server, "/api/v1/auth", remoteAddress = "192.168.1.88") {
                        """{"password":"WrongPass9999!","deviceId":"${pairA.deviceId}"}"""
                    }
                    r.statusCode
                }
            }.map { it.await() }
        }
        assertEquals(listOf(401, 401, 401, 401), results)

        val (fifth, _) = encryptedAuthPost(server, "/api/v1/auth", remoteAddress = "192.168.1.88") {
            """{"password":"WrongPass9999!","deviceId":"${pairA.deviceId}"}"""
        }
        assertEquals(401, fifth.statusCode)
        val (sixth, _) = encryptedAuthPost(server, "/api/v1/auth", remoteAddress = "192.168.1.88") {
            """{"password":"WrongPass9999!","deviceId":"${pairA.deviceId}"}"""
        }
        assertEquals(429, sixth.statusCode)
    }

    @Test
    fun patchSettingsUpdatesEnabledIslamicEventIdsAndFiltersInvalidIds() = runBlocking {
        val (server, _, _) = createServer()
        val session = authenticate(server)

        val patchResp = server.handleRequest(
            signedReq(session, "PATCH", "/api/v1/settings", """{"enabledIslamicEventIds":["ramadan_start","eid_fitr","not_a_real_event"]}""".toByteArray())
        )
        assertEquals(200, patchResp.statusCode)

        val getResp = server.handleRequest(signedReq(session, "GET", "/api/v1/settings"))
        assertEquals(200, getResp.statusCode)
        val dto = PhoneControllerJson.decode<com.salatsign.tv.data.api.SettingsResponse>(String(getResp.body))
        assertEquals(listOf("eid_fitr", "ramadan_start"), dto.enabledIslamicEventIds)
    }

    @Test
    fun perPhonePasswordSetupLoginChangeAndRevokeRemovesPassword() = runBlocking {
        val (server, settingsRepo, _) = createServer()

        // Pairing without an 8+ char password is rejected and does NOT add the phone or consume the code
        val codeA = server.pairingManager.generatePairingCode(RemoteRole.MANAGE).code
        val (badPair, _) = encryptedAuthPost(server, "/api/v1/pair") { hs ->
            buildPairJson(hs, codeA, "Phone A", "short77")
        }
        assertEquals(400, badPair.statusCode)
        assertTrue(settingsRepo.current.pairedDevices.isEmpty())

        // Pairing Phone A with an 8+ char password succeeds atomically
        val pairA = pairSession(server, RemoteRole.MANAGE, "Phone A", "PhoneAPass2026!")
        assertTrue(settingsRepo.current.pairedDevices.first { it.deviceId == pairA.deviceId }.hasPassword)

        // Pair Phone B with a different password
        val pairB = pairSession(server, RemoteRole.MANAGE, "Phone B", "PhoneBPass2026!")

        // Sign Out on Phone A does NOT revoke Phone A
        assertEquals(200, server.handleRequest(signedReq(pairA, "POST", "/api/v1/logout")).statusCode)
        assertFalse(settingsRepo.current.pairedDevices.first { it.deviceId == pairA.deviceId }.isRevoked)

        // Phone A logs back in with its password -> authenticated AS Phone A
        val (loginA, loginAPlain) = encryptedAuthPost(server, "/api/v1/auth") {
            """{"password":"PhoneAPass2026!"}"""
        }
        assertEquals(200, loginA.statusCode)
        val authRespA = PhoneControllerJson.decode<AuthResponse>(loginAPlain!!.toString(StandardCharsets.UTF_8))
        val pwSessionA = TestSession(authRespA.sessionId, Base64.getDecoder().decode(authRespA.sessionKeyBase64), authRespA.deviceId)
        val meA = PhoneControllerJson.decode<AuthMeResponse>(
            String(server.handleRequest(signedReq(pwSessionA, "GET", "/api/v1/auth/me")).body)
        )
        assertEquals("PASSWORD_SESSION", meA.authType)
        assertEquals(pairA.deviceId, meA.deviceId)
        assertEquals("Phone A", meA.deviceName)
        assertTrue(meA.webPasswordConfigured)

        // Revoking Phone A kills its session AND removes its password so it cannot log back in
        assertEquals(
            200,
            server.handleRequest(signedReq(pairB, "DELETE", "/api/v1/devices/${pairA.deviceId}")).statusCode
        )
        assertEquals(401, server.handleRequest(signedReq(pwSessionA, "GET", "/api/v1/auth/me")).statusCode)
        val (revokedLoginA, _) = encryptedAuthPost(server, "/api/v1/auth") {
            """{"password":"PhoneAPass2026!"}"""
        }
        assertEquals(401, revokedLoginA.statusCode)

        // Phone B can still log in with its own password
        val (loginB, _) = encryptedAuthPost(server, "/api/v1/auth") {
            """{"password":"PhoneBPass2026!"}"""
        }
        assertEquals(200, loginB.statusCode)

        // Revoking Phone B leaves no active phone with a password -> /api/v1/auth returns 403
        assertEquals(
            200,
            server.handleRequest(signedReq(pairB, "DELETE", "/api/v1/devices/${pairB.deviceId}")).statusCode
        )
        val statusAfterAllRevoked = PhoneControllerJson.decode<StatusResponse>(
            String(server.handleRequest(HttpRequest("GET", "/api/v1/status")).body)
        )
        assertFalse(statusAfterAllRevoked.webPasswordConfigured)
        val (noPwLogin, _) = encryptedAuthPost(server, "/api/v1/auth") {
            """{"password":"PhoneBPass2026!"}"""
        }
        assertEquals(403, noPwLogin.statusCode)
    }

    @Test
    fun topLevelDocumentNav_allowsCrossSiteGet_whileBlockingIframeAndApi() = runBlocking {
        val (server, _, _) = createServer()

        val navResp = server.handleRequest(
            HttpRequest(
                method = "GET",
                path = "/",
                headers = mapOf(
                    "host" to "127.0.0.1:8787",
                    "sec-fetch-site" to "cross-site",
                    "sec-fetch-mode" to "navigate",
                    "sec-fetch-dest" to "document"
                )
            )
        )
        assertEquals(200, navResp.statusCode)

        val iframeResp = server.handleRequest(
            HttpRequest(
                method = "GET",
                path = "/",
                headers = mapOf(
                    "host" to "127.0.0.1:8787",
                    "sec-fetch-site" to "cross-site",
                    "sec-fetch-mode" to "navigate",
                    "sec-fetch-dest" to "iframe"
                )
            )
        )
        assertEquals(403, iframeResp.statusCode)

        val apiResp = server.handleRequest(
            HttpRequest(
                method = "GET",
                path = "/api/v1/settings",
                headers = mapOf(
                    "host" to "127.0.0.1:8787",
                    "sec-fetch-site" to "cross-site",
                    "sec-fetch-mode" to "cors",
                    "sec-fetch-dest" to "empty"
                )
            )
        )
        assertEquals(403, apiResp.statusCode)
    }

    @Test
    fun locationPresetsAndExtendedSettingsFields_roundTrip() = runBlocking {
        val (server, settingsRepo, _) = createServer()
        val session = authenticate(server)

        val presetsResp = server.handleRequest(signedReq(session, "GET", "/api/v1/location-presets"))
        assertEquals(200, presetsResp.statusCode)
        val presets = PhoneControllerJson.decode<com.salatsign.tv.data.api.LocationPresetsResponse>(
            String(presetsResp.body, StandardCharsets.UTF_8)
        )
        assertTrue(presets.cities.any { it.name.contains("Brisbane") })

        val patchBody = """{"cityName":"Brisbane, QLD, Australia","latitude":-27.4698,"longitude":153.0251,"zoneId":"Australia/Brisbane","calculationMethodName":"MUSLIM_WORLD_LEAGUE","madhab":"HANAFI","highLatitudeRule":"TWILIGHT_ANGLE","offsetSubuh":2,"offsetMagrib":-1}"""
        val patchResp = server.handleRequest(signedReq(session, "PATCH", "/api/v1/settings", patchBody.toByteArray()))
        assertEquals(200, patchResp.statusCode)
        val s = PhoneControllerJson.decode<com.salatsign.tv.data.api.SettingsResponse>(
            String(patchResp.body, StandardCharsets.UTF_8)
        )
        assertEquals("Brisbane, QLD, Australia", s.cityName)
        assertEquals(-27.4698, s.latitude, 0.0001)
        assertEquals(153.0251, s.longitude, 0.0001)
        assertEquals("HANAFI", s.madhab)
        assertEquals("TWILIGHT_ANGLE", s.highLatitudeRule)
        assertEquals(2, s.offsetSubuh)
        assertEquals(-1, s.offsetMagrib)
        assertEquals("Australia/Brisbane", settingsRepo.current.zoneId)
    }

    @Test
    fun slideTemplates_listsCreatesPatchesAndSyncsTemplateSlide() = runBlocking {
        val (server, _, contentRepo) = createServer()
        val session = authenticate(server)

        // List auto-discovered templates
        val listResp = server.handleRequest(signedReq(session, "GET", "/api/v1/slide-templates"))
        assertEquals(200, listResp.statusCode)
        val listed = PhoneControllerJson.decode<com.salatsign.tv.data.api.SlideTemplatesResponse>(
            String(listResp.body, StandardCharsets.UTF_8)
        )
        assertTrue(listed.templates.any { it.id == "text_announcement" })
        assertTrue(listed.templates.any { it.id == "donation_qr" })

        // Unknown template rejected
        val badResp = server.handleRequest(
            signedReq(session, "POST", "/api/v1/slides/template", """{"templateId":"does_not_exist"}""".toByteArray())
        )
        assertEquals(400, badResp.statusCode)

        // Create template slide
        val createJson = """{"templateId":"donation_qr","durationSeconds":25,"templateData":{"fields":{"heading":"Ramadan Appeal","qrPayload":"https://example.org/ramadan"}}}"""
        val createResp = server.handleRequest(signedReq(session, "POST", "/api/v1/slides/template", createJson.toByteArray()))
        assertEquals(201, createResp.statusCode)
        val createdId = PhoneControllerJson.decode<CreateSlideResponse>(String(createResp.body, StandardCharsets.UTF_8)).id
        val stored = contentRepo.slidesFlow.value.slides.single { it.id == createdId }
        assertEquals(com.salatsign.tv.data.model.SlideType.TEMPLATE, stored.type)
        assertEquals("donation_qr", stored.templateId)
        assertEquals("Ramadan Appeal", stored.title)
        assertEquals(25, stored.durationSeconds)

        // Patch template slide
        val patchJson = """{"durationSeconds":35,"templateData":{"fields":{"heading":"Eid Appeal","qrPayload":"https://example.org/eid"}}}"""
        val patchResp = server.handleRequest(signedReq(session, "PATCH", "/api/v1/slides/$createdId", patchJson.toByteArray()))
        assertEquals(200, patchResp.statusCode)
        val patched = contentRepo.slidesFlow.value.slides.single { it.id == createdId }
        assertEquals("Eid Appeal", patched.title)
        assertEquals(35, patched.durationSeconds)
        assertEquals("https://example.org/eid", patched.templateData?.text("qrPayload"))
    }

    @Test
    fun urgentNoticePresets_returnsCorePresets() = runBlocking {
        val (server, _, _) = createServer()
        val session = authenticate(server)

        val resp = server.handleRequest(signedReq(session, "GET", "/api/v1/notices/presets"))
        assertEquals(200, resp.statusCode)
        val body = PhoneControllerJson.decode<com.salatsign.tv.data.api.UrgentNoticePresetsResponse>(
            String(resp.body, StandardCharsets.UTF_8)
        )
        assertEquals(
            com.salatsign.tv.data.model.DefaultUrgentNoticePresets.map { it.id },
            body.presets.map { it.id }
        )
        val driveway = body.presets.first { it.id == "driveway" }
        assertEquals("Driveway blocked", driveway.chipLabel.en)
        assertEquals("Parking Notice", driveway.title.en)
        assertTrue(driveway.message.en.isNotBlank())
        assertTrue(driveway.message.id.isNotBlank())
    }

    @Test
    fun meta_returnsOptionsDefaultsAndBoundsMatchingCore() = runBlocking {
        val (server, _, _) = createServer()
        val session = authenticate(server)

        val resp = server.handleRequest(signedReq(session, "GET", "/api/v1/meta"))
        assertEquals(200, resp.statusCode)
        val meta = PhoneControllerJson.decode<com.salatsign.tv.data.api.PhoneControllerMetaResponse>(
            String(resp.body, StandardCharsets.UTF_8)
        )
        assertEquals(com.salatsign.tv.data.api.ApiConstants.API_VERSION, meta.apiVersion)
        assertEquals(com.salatsign.tv.data.model.MAX_MOSQUE_NAME_LENGTH, meta.bounds.mosqueNameMaxLength)
        assertEquals(com.salatsign.tv.data.model.MAX_MOSQUE_TAGLINE_LENGTH, meta.bounds.mosqueSubtitleMaxLength)
        assertEquals(
            com.salatsign.tv.data.model.ThemeMode.entries.map { it.name },
            meta.themeModes.map { it.value }
        )
        assertEquals(
            com.salatsign.tv.data.model.JumuahMode.entries.map { it.name },
            meta.jumuahModes.map { it.value }
        )
        assertEquals(
            com.salatsign.tv.data.model.MosqueIconPreset.entries.map { it.name },
            meta.mosqueIconPresets.map { it.value }
        )
        assertEquals(
            com.salatsign.tv.data.model.MosqueFontPreset.entries.map { it.name },
            meta.mosqueFontPresets.map { it.value }
        )
        assertEquals(
            com.salatsign.tv.data.model.AppLanguage.ShippedLanguages.map { it.name },
            meta.appLanguages.map { it.value }
        )
        assertTrue(meta.calculationMethods.any { it.value == meta.defaults.calculationMethodName })
        assertTrue(meta.madhabs.any { it.value == meta.defaults.madhab })
        assertTrue(meta.highLatitudeRules.any { it.value == meta.defaults.highLatitudeRule })
        assertTrue(meta.slideDurations.any { it.value == meta.defaults.slideDurationSeconds.toString() })
        assertTrue(meta.noticeDurations.any { it.value == meta.defaults.noticeDurationMinutes.toString() })
    }
}
