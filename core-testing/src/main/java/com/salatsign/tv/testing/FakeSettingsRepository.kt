// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.testing

import com.salatsign.tv.data.model.AdhanAudioOption
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.CityPreset
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerSilentConfig
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.security.PairedDeviceRecord
import com.salatsign.tv.security.PeerJoinCrypto
import com.salatsign.tv.security.PeerTvRecord
import com.salatsign.tv.security.PinHasher
import com.salatsign.tv.security.UrgentNoticeRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Reusable in-memory [ISettingsRepository] fake for deterministic JVM tests across modules.
 */
class FakeSettingsRepository(
    initial: AppSettings = AppSettings()
) : ISettingsRepository {

    private val state = MutableStateFlow(initial)
    override val appSettingsFlow: Flow<AppSettings> = state
    val current: AppSettings get() = state.value

    fun setSettings(settings: AppSettings) {
        state.value = settings
    }

    override suspend fun setSetupCompleted(completed: Boolean) {
        state.value = state.value.copy(isSetupCompleted = completed)
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }

    override suspend fun setScheduleThemeId(themeId: String) {
        state.value = state.value.copy(scheduleThemeId = themeId.trim())
    }

    override suspend fun selectCity(city: CityPreset) {
        state.value = state.value.copy(
            cityName = city.name,
            latitude = city.latitude,
            longitude = city.longitude,
            calculationMethodName = city.calculationMethod,
            zoneId = city.zoneId
        )
    }

    override suspend fun updateLocation(
        latitude: Double,
        longitude: Double,
        cityName: String,
        method: String?,
        zoneId: String?
    ) {
        state.value = state.value.copy(
            latitude = latitude,
            longitude = longitude,
            cityName = cityName,
            calculationMethodName = method ?: state.value.calculationMethodName,
            zoneId = zoneId ?: state.value.zoneId
        )
    }

    override suspend fun setZoneId(zoneId: String) {
        state.value = state.value.copy(zoneId = zoneId)
    }

    override suspend fun setCalculationMethod(method: String) {
        state.value = state.value.copy(calculationMethodName = method)
    }

    override suspend fun setMadhab(madhab: String) {
        state.value = state.value.copy(madhab = madhab)
    }

    override suspend fun setHighLatitudeRule(rule: String?) {
        state.value = state.value.copy(highLatitudeRule = rule)
    }

    override suspend fun updateHijriOffset(offsetDays: Int) {
        state.value = state.value.copy(hijriOffsetDays = offsetDays)
    }

    override suspend fun setHijriChangeAtMidnight(atMidnight: Boolean) {
        state.value = state.value.copy(hijriChangeAtMidnight = atMidnight)
    }

    override suspend fun setPrePrayerReminder(enabled: Boolean) {
        state.value = state.value.copy(prePrayerReminderEnabled = enabled)
    }

    override suspend fun setPrayerTimeNotification(enabled: Boolean) {
        state.value = state.value.copy(prayerTimeNotificationEnabled = enabled)
    }

    override suspend fun updatePrayerOffset(prayer: Prayer, offsetMinutes: Int) =
        setPrayerOffset(prayer, offsetMinutes)

    override suspend fun setPrayerOffset(prayer: Prayer, offsetMinutes: Int) {
        state.value = when (prayer) {
            Prayer.SUBUH -> state.value.copy(offsetSubuh = offsetMinutes)
            Prayer.ZUHUR -> state.value.copy(offsetZuhur = offsetMinutes)
            Prayer.ASHR -> state.value.copy(offsetAshr = offsetMinutes)
            Prayer.MAGRIB -> state.value.copy(offsetMagrib = offsetMinutes)
            Prayer.ISYA -> state.value.copy(offsetIsya = offsetMinutes)
        }
    }

    override suspend fun updateSunriseOffset(offsetMinutes: Int) = setSunriseOffset(offsetMinutes)

    override suspend fun setSunriseOffset(offsetMinutes: Int) {
        state.value = state.value.copy(offsetSunrise = offsetMinutes)
    }

    override suspend fun updateIqamahOffset(prayer: Prayer, minutesAfter: Int) =
        setIqamahOffset(prayer, minutesAfter)

    override suspend fun setIqamahOffset(prayer: Prayer, minutesAfter: Int) {
        state.value = when (prayer) {
            Prayer.SUBUH -> state.value.copy(iqamahSubuh = minutesAfter)
            Prayer.ZUHUR -> state.value.copy(iqamahZuhur = minutesAfter)
            Prayer.ASHR -> state.value.copy(iqamahAshr = minutesAfter)
            Prayer.MAGRIB -> state.value.copy(iqamahMagrib = minutesAfter)
            Prayer.ISYA -> state.value.copy(iqamahIsya = minutesAfter)
        }
    }

    override suspend fun setShowStrikeHighlight(show: Boolean) {
        state.value = state.value.copy(showStrikeHighlight = show)
    }

    override suspend fun updateAdhanOption(prayer: Prayer, option: AdhanAudioOption) {
        state.value = when (prayer) {
            Prayer.SUBUH -> state.value.copy(adhanSubuh = option)
            Prayer.ZUHUR -> state.value.copy(adhanZuhur = option)
            Prayer.ASHR -> state.value.copy(adhanAshr = option)
            Prayer.MAGRIB -> state.value.copy(adhanMagrib = option)
            Prayer.ISYA -> state.value.copy(adhanIsya = option)
        }
    }

    override suspend fun updateMosqueBranding(name: String, subtitle: String, logoUri: String?) {
        state.value = state.value.copy(mosqueName = name, mosqueSubtitle = subtitle, mosqueLogoUri = logoUri)
    }

    override suspend fun setMosqueIconPreset(preset: MosqueIconPreset) {
        state.value = state.value.copy(mosqueIconPreset = preset)
    }

    override suspend fun setMosqueFontPreset(preset: MosqueFontPreset) {
        state.value = state.value.copy(mosqueFontPreset = preset)
    }

    override suspend fun updateScheduleDuration(seconds: Int) {
        state.value = state.value.copy(scheduleDurationSeconds = seconds)
    }

    override suspend fun setReturnToScheduleAfterEachSlide(enabled: Boolean) {
        state.value = state.value.copy(returnToScheduleAfterEachSlide = enabled)
    }

    override suspend fun setSlideRotationOrder(order: List<String>) {
        val cleaned = order.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        state.value = state.value.copy(slideRotationOrder = cleaned)
    }

    override suspend fun setCustomPin(pin: String) {
        val hashed = PinHasher.createHashedPin(pin)
        state.value = state.value.copy(hasCustomPin = true, pinSaltHex = hashed.saltHex, pinHashHex = hashed.hashHex)
    }

    override suspend fun resetToDefaultPin() {
        state.value = state.value.copy(hasCustomPin = false, pinSaltHex = "", pinHashHex = "")
    }

    override suspend fun setHomeModePinRequired(required: Boolean) {
        state.value = state.value.copy(homeModePinRequired = required)
    }

    override suspend fun recordPinSuccess() {
        state.value = state.value.copy(pinFailedAttempts = 0, pinLockedUntilEpochMillis = 0L)
    }

    override suspend fun recordPinFailure(newFailedAttempts: Int, lockedUntilEpochMillis: Long) {
        state.value = state.value.copy(
            pinFailedAttempts = newFailedAttempts,
            pinLockedUntilEpochMillis = lockedUntilEpochMillis
        )
    }

    override suspend fun dismissDefaultPinPrompt() {
        state.value = state.value.copy(defaultPinPromptDismissed = true)
    }

    override suspend fun dismissAdhanHint() {
        state.value = state.value.copy(adhanHintDismissed = true)
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        state.value = state.value.copy(appLanguage = language)
    }

    override suspend fun set24HourFormat(enabled: Boolean) {
        state.value = state.value.copy(is24HourFormat = enabled)
    }

    override suspend fun setShowArabicPrayerNames(enabled: Boolean) {
        state.value = state.value.copy(showArabicPrayerNames = enabled)
    }

    override suspend fun setJumuahMode(mode: JumuahMode) {
        state.value = state.value.copy(jumuahMode = mode)
    }

    override suspend fun setJumuahTimes(times: List<String>) {
        state.value = state.value.copy(jumuahTimes = times)
    }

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
        state.value = state.value.copy(
            silentScreen = state.value.silentScreen.copy(manualSilentUntilEpochMillis = epochMillis)
        )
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
        val kp = PeerJoinCrypto.generateEphemeralKeyPair()
        val pub = PeerJoinCrypto.encodePublicKey(kp)
        val priv = PeerJoinCrypto.encodePrivateKey(kp)
        state.value = cur.copy(deviceEcPublicKeyBase64 = pub, deviceEcPrivateKeyBase64 = priv)
        return pub to priv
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

    override suspend fun addPairedDevice(record: PairedDeviceRecord) {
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

    override suspend fun setAutoBootEnabled(enabled: Boolean) {
        state.value = state.value.copy(autoBootEnabled = enabled)
    }

    override suspend fun clearAllSettings() {
        state.value = AppSettings()
    }

    override suspend fun setGroupSecretHex(secretHex: String) {
        state.value = state.value.copy(groupSecretHex = secretHex)
    }

    override suspend fun upsertPeerTv(peer: PeerTvRecord) {
        val updated = state.value.peerTvs.filterNot { it.deviceId == peer.deviceId } + peer
        state.value = state.value.copy(peerTvs = updated)
    }

    override suspend fun setPeerTvs(peers: List<PeerTvRecord>) {
        state.value = state.value.copy(peerTvs = peers)
    }

    override suspend fun setPairedDevices(devices: List<PairedDeviceRecord>) {
        state.value = state.value.copy(pairedDevices = devices)
    }

    override suspend fun setActiveUrgentNotice(notice: UrgentNoticeRecord?) {
        state.value = state.value.copy(activeUrgentNotice = notice)
    }
}
