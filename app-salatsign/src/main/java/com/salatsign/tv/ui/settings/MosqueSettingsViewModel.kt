// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.CityPreset
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerSilentConfig
import com.salatsign.tv.data.model.QuranVerseItem
import com.salatsign.tv.data.model.SlideContainer
import com.salatsign.tv.data.model.SlideTextAlign
import com.salatsign.tv.data.model.SlideType
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.data.repository.IContentRepository
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.engine.CopyPrayerSilentResult
import com.salatsign.tv.engine.QuranShuffleBag
import com.salatsign.tv.engine.QuranVerseRepository
import com.salatsign.tv.engine.SilentScreenCalculator
import com.salatsign.tv.engine.SlideBudget
import com.salatsign.tv.engine.SlideshowRotationBuilder
import com.salatsign.tv.remote.PhoneControllerBridge
import com.salatsign.tv.security.ActivePairingCode
import com.salatsign.tv.security.RemoteRole
import com.salatsign.tv.ui.mosque.BuiltInSlideRegistry
import com.salatsign.tv.util.AppClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Strictly silent signage Settings ViewModel for SalatSign.
 * No alarm scheduler, no adhan audio, no notification reminders.
 */
class MosqueSettingsViewModel(
    private val repository: ISettingsRepository,
    private val contentRepository: IContentRepository,
    private val quranRepository: QuranVerseRepository,
    private val phoneController: PhoneControllerBridge,
    private val clock: AppClock = AppClock.Default()
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.appSettingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val isSettingsLoaded: StateFlow<Boolean> = repository.appSettingsFlow
        .map { true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    val slides: StateFlow<SlideContainer> = contentRepository.slidesFlow

    private val _slideLimitError = MutableStateFlow(false)
    val slideLimitError: StateFlow<Boolean> = _slideLimitError.asStateFlow()

    val isPhoneControllerRunning: StateFlow<Boolean> = phoneController.isRunning
    val phoneControllerUrl: StateFlow<String?> = phoneController.controllerUrl
    val tvFingerprintV2: String? get() = phoneController.tvFingerprintV2

    fun clearSlideLimitError() {
        _slideLimitError.value = false
    }

    private fun currentEnabledBuiltInCount(): Int =
        BuiltInSlideRegistry.registrationsFor(settings.value).count { it.enabled }

    private fun currentEnabledAnnouncementCount(): Int =
        contentRepository.slidesFlow.value.slides.count { it.enabled }

    fun setPhoneControllerEnabled(enabled: Boolean) {
        if (enabled && !settings.value.hasCustomPin) {
            return
        }
        viewModelScope.launch {
            repository.setPhoneControllerAlwaysOn(enabled)
        }
        phoneController.setEnabled(enabled)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun selectCity(city: CityPreset) {
        viewModelScope.launch { repository.selectCity(city) }
    }

    fun setCalculationMethod(methodName: String) {
        viewModelScope.launch { repository.setCalculationMethod(methodName) }
    }

    fun setMadhab(madhab: String) {
        viewModelScope.launch { repository.setMadhab(madhab) }
    }

    fun setHighLatitudeRule(rule: String?) {
        viewModelScope.launch { repository.setHighLatitudeRule(rule) }
    }

    fun setPrayerOffset(prayer: Prayer, minutes: Int) {
        viewModelScope.launch { repository.setPrayerOffset(prayer, minutes) }
    }

    fun setSunriseOffset(minutes: Int) {
        viewModelScope.launch { repository.setSunriseOffset(minutes) }
    }

    fun setIqamahOffset(prayer: Prayer, minutes: Int) {
        viewModelScope.launch { repository.setIqamahOffset(prayer, minutes) }
    }

    fun setHijriOffset(offsetDays: Int) {
        viewModelScope.launch { repository.updateHijriOffset(offsetDays) }
    }

    fun setHijriChangeAtMidnight(changeAtMidnight: Boolean) {
        viewModelScope.launch { repository.setHijriChangeAtMidnight(changeAtMidnight) }
    }

    fun setShowStrikeHighlight(enabled: Boolean) {
        viewModelScope.launch { repository.setShowStrikeHighlight(enabled) }
    }

    fun setMosqueName(name: String) {
        viewModelScope.launch {
            repository.updateMosqueBranding(name, settings.value.mosqueSubtitle, settings.value.mosqueLogoUri)
        }
    }

    fun setMosqueSubtitle(subtitle: String) {
        viewModelScope.launch {
            repository.updateMosqueBranding(settings.value.mosqueName, subtitle, settings.value.mosqueLogoUri)
        }
    }

    fun setMosqueIconPreset(preset: MosqueIconPreset) {
        viewModelScope.launch { repository.setMosqueIconPreset(preset) }
    }

    fun setMosqueFontPreset(preset: MosqueFontPreset) {
        viewModelScope.launch { repository.setMosqueFontPreset(preset) }
    }

    fun setScheduleDuration(seconds: Int) {
        viewModelScope.launch { repository.updateScheduleDuration(seconds) }
    }

    fun setReturnToScheduleAfterEachSlide(enabled: Boolean) {
        viewModelScope.launch { repository.setReturnToScheduleAfterEachSlide(enabled) }
    }

    fun setSlideRotationOrder(order: List<String>) {
        viewModelScope.launch { repository.setSlideRotationOrder(order) }
    }

    fun moveRotationSlide(slotKey: String, delta: Int) {
        val currentSettings = settings.value
        val currentSlides = contentRepository.slidesFlow.value.slides
        val builtIns = BuiltInSlideRegistry.registrationsFor(currentSettings)
        val plan = SlideshowRotationBuilder.build(
            announcements = currentSlides,
            builtIns = builtIns,
            customOrder = currentSettings.slideRotationOrder
        )
        val orderedKeys = plan.runtimeItems.map { it.slotKey }.toMutableList()
        val fromIdx = orderedKeys.indexOf(slotKey)
        if (fromIdx < 0) return
        val toIdx = (fromIdx + delta).coerceIn(0, orderedKeys.lastIndex)
        if (fromIdx == toIdx) return
        val moved = orderedKeys.removeAt(fromIdx)
        orderedKeys.add(toIdx, moved)
        viewModelScope.launch { repository.setSlideRotationOrder(orderedKeys) }
    }

    fun updateSlideDuration(slideId: String, durationSeconds: Int) {
        val current = contentRepository.slidesFlow.value.slides.firstOrNull { it.id == slideId } ?: return
        viewModelScope.launch {
            contentRepository.updateSlide(
                current.copy(durationSeconds = durationSeconds.coerceIn(3, 120))
            )
        }
    }

    fun clearSlides() {
        _slideLimitError.value = false
        viewModelScope.launch {
            val current = contentRepository.slidesFlow.value
            contentRepository.replaceAll(current.revision, emptyList())
        }
    }

    fun deleteSlide(slideId: String) {
        _slideLimitError.value = false
        viewModelScope.launch { contentRepository.deleteSlide(slideId) }
    }

    fun toggleSlideEnabled(slideId: String): Boolean {
        val current = contentRepository.slidesFlow.value.slides.firstOrNull { it.id == slideId } ?: return false
        val targetEnabled = !current.enabled
        if (targetEnabled && !SlideBudget.canEnableOrAddAnnouncement(
                enabledAnnouncements = currentEnabledAnnouncementCount(),
                enabledBuiltIns = currentEnabledBuiltInCount()
            )
        ) {
            _slideLimitError.value = true
            return false
        }
        _slideLimitError.value = false
        viewModelScope.launch { contentRepository.updateSlide(current.copy(enabled = targetEnabled)) }
        return true
    }

    fun addTextSlide(
        title: String,
        body: String,
        durationSeconds: Int,
        enabled: Boolean = true,
        textAlign: SlideTextAlign = SlideTextAlign.CENTER,
        lines: List<com.salatsign.tv.data.model.SlideTextLine> = emptyList()
    ): Boolean {
        if (enabled && !SlideBudget.canEnableOrAddAnnouncement(
                enabledAnnouncements = currentEnabledAnnouncementCount(),
                enabledBuiltIns = currentEnabledBuiltInCount()
            )
        ) {
            _slideLimitError.value = true
            return false
        }
        _slideLimitError.value = false
        viewModelScope.launch {
            val nextOrder = (contentRepository.slidesFlow.value.slides.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val slide = AnnouncementSlide(
                id = "slide_${UUID.randomUUID()}",
                type = SlideType.TEXT,
                title = title,
                body = body,
                lines = lines,
                durationSeconds = durationSeconds.coerceIn(3, 120),
                enabled = enabled,
                textAlign = textAlign,
                sortOrder = nextOrder
            )
            contentRepository.addSlide(slide)
        }
        return true
    }

    fun addTemplateSlide(
        templateId: String,
        templateData: com.salatsign.tv.data.model.TemplateSlideData,
        durationSeconds: Int,
        enabled: Boolean = true
    ): Boolean {
        val template = com.salatsign.tv.ui.templates.SlideTemplateRegistry.findById(templateId) ?: return false
        val effectiveEnabled = if (enabled && !SlideBudget.canEnableOrAddAnnouncement(
                enabledAnnouncements = currentEnabledAnnouncementCount(),
                enabledBuiltIns = currentEnabledBuiltInCount()
            )
        ) {
            _slideLimitError.value = true
            false
        } else {
            _slideLimitError.value = false
            enabled
        }
        viewModelScope.launch {
            val nextOrder = (contentRepository.slidesFlow.value.slides.maxOfOrNull { it.sortOrder } ?: -1) + 1
            contentRepository.addSlide(
                com.salatsign.tv.ui.templates.SlideTemplateRegistry.buildAnnouncementSlide(
                    slideId = "slide_${UUID.randomUUID()}",
                    template = template,
                    rawData = templateData,
                    durationSeconds = durationSeconds,
                    enabled = effectiveEnabled,
                    sortOrder = nextOrder,
                    language = settings.value.appLanguage.takeIf { it != AppLanguage.SYSTEM } ?: AppLanguage.EN
                )
            )
        }
        return effectiveEnabled
    }

    fun updateTemplateSlide(
        existing: AnnouncementSlide,
        templateData: com.salatsign.tv.data.model.TemplateSlideData,
        durationSeconds: Int
    ) {
        val template = com.salatsign.tv.ui.templates.SlideTemplateRegistry.findById(existing.templateId) ?: return
        viewModelScope.launch {
            contentRepository.updateSlide(
                com.salatsign.tv.ui.templates.SlideTemplateRegistry.buildAnnouncementSlide(
                    slideId = existing.id,
                    template = template,
                    rawData = templateData,
                    durationSeconds = durationSeconds,
                    enabled = existing.enabled,
                    sortOrder = existing.sortOrder,
                    language = settings.value.appLanguage.takeIf { it != AppLanguage.SYSTEM } ?: AppLanguage.EN
                )
            )
        }
    }

    fun addImageSlide(title: String, imageFile: String, durationSeconds: Int, enabled: Boolean = true): Boolean {
        val effectiveEnabled = if (enabled && !SlideBudget.canEnableOrAddAnnouncement(
                enabledAnnouncements = currentEnabledAnnouncementCount(),
                enabledBuiltIns = currentEnabledBuiltInCount()
            )
        ) {
            _slideLimitError.value = true
            false
        } else {
            _slideLimitError.value = false
            enabled
        }
        viewModelScope.launch {
            val nextOrder = (contentRepository.slidesFlow.value.slides.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val slide = AnnouncementSlide(
                id = "slide_${UUID.randomUUID()}",
                type = SlideType.IMAGE,
                title = title,
                imageFile = imageFile,
                durationSeconds = durationSeconds.coerceIn(3, 120),
                enabled = effectiveEnabled,
                sortOrder = nextOrder
            )
            contentRepository.addSlide(slide)
        }
        return effectiveEnabled
    }

    fun updateSlide(slide: AnnouncementSlide) {
        _slideLimitError.value = false
        viewModelScope.launch {
            contentRepository.updateSlide(
                slide.copy(durationSeconds = slide.durationSeconds.coerceIn(3, 120))
            )
        }
    }

    fun setCustomLogo(relativeFileName: String) {
        viewModelScope.launch {
            repository.setMosqueIconPreset(MosqueIconPreset.CUSTOM)
            repository.updateMosqueBranding(settings.value.mosqueName, settings.value.mosqueSubtitle, relativeFileName)
        }
    }

    fun setAdminPin(newPin: String) {
        viewModelScope.launch { repository.setCustomPin(newPin) }
    }

    fun recordPinSuccess() {
        viewModelScope.launch { repository.recordPinSuccess() }
    }

    fun recordPinFailure(newFailedAttempts: Int, lockedUntilEpochMillis: Long) {
        viewModelScope.launch { repository.recordPinFailure(newFailedAttempts, lockedUntilEpochMillis) }
    }

    fun dismissDefaultPinPrompt() {
        viewModelScope.launch { repository.dismissDefaultPinPrompt() }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.setAppLanguage(language) }
    }

    fun set24HourFormat(enabled: Boolean) {
        viewModelScope.launch { repository.set24HourFormat(enabled) }
    }

    fun setShowArabicPrayerNames(enabled: Boolean) {
        viewModelScope.launch { repository.setShowArabicPrayerNames(enabled) }
    }

    fun setJumuahMode(mode: JumuahMode) {
        viewModelScope.launch { repository.setJumuahMode(mode) }
    }

    fun setJumuahTimes(times: List<String>) {
        viewModelScope.launch { repository.setJumuahTimes(times) }
    }

    fun setSilentJumuahEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSilentJumuahEnabled(enabled) }
    }

    fun setSilentJumuahLeadMinutes(minutes: Int) {
        viewModelScope.launch { repository.setSilentJumuahLeadMinutes(minutes) }
    }

    fun setSilentJumuahDurationMinutes(minutes: Int) {
        viewModelScope.launch { repository.setSilentJumuahDurationMinutes(minutes) }
    }

    fun setSilentDailyPrayerConfig(prayer: Prayer, config: PrayerSilentConfig) {
        val currentIqamah = settings.value.iqamahFor(prayer)
        val canEnable = SilentScreenCalculator.canEnableDailySilent(config.anchor, currentIqamah)
        val safeConfig = config.sanitized().let { if (!canEnable) it.copy(enabled = false) else it }
        viewModelScope.launch { repository.setSilentDailyPrayerConfig(prayer, safeConfig) }
    }

    fun copySilentSettingsToAllPrayers(source: PrayerSilentConfig): CopyPrayerSilentResult {
        val result = SilentScreenCalculator.copySettingsToAllPrayers(source, settings.value.iqamahOffsets())
        viewModelScope.launch { repository.setSilentDailyPrayerConfigs(result.updatedPrayers) }
        return result
    }

    fun startManualSilentScreen(durationMinutes: Int) {
        val clamped = durationMinutes.coerceIn(1, 120)
        val until = clock.nowEpochMillis() + clamped * 60_000L
        viewModelScope.launch { repository.setManualSilentUntil(until) }
    }

    fun stopManualSilentScreen() {
        viewModelScope.launch { repository.setManualSilentUntil(0L) }
    }

    fun setIslamicCalendarSlideEnabled(enabled: Boolean): Boolean {
        if (enabled && !settings.value.islamicCalendarSlideEnabled) {
            if (!SlideBudget.canEnableBuiltIn(
                    enabledAnnouncements = currentEnabledAnnouncementCount(),
                    enabledBuiltIns = currentEnabledBuiltInCount()
                )
            ) {
                _slideLimitError.value = true
                return false
            }
        }
        _slideLimitError.value = false
        viewModelScope.launch { repository.setIslamicCalendarSlideEnabled(enabled) }
        return true
    }

    fun setIslamicCalendarSlideDurationSeconds(seconds: Int) {
        viewModelScope.launch { repository.setIslamicCalendarSlideDurationSeconds(seconds) }
    }

    fun toggleIslamicEvent(eventId: String) {
        val current = settings.value.enabledIslamicEventIds
        val updated = if (eventId in current) current - eventId else current + eventId
        viewModelScope.launch { repository.setEnabledIslamicEventIds(updated) }
    }

    fun setQuranVerseEnabled(enabled: Boolean): Boolean {
        if (enabled && !settings.value.quranVerseEnabled) {
            if (!SlideBudget.canEnableBuiltIn(
                    enabledAnnouncements = currentEnabledAnnouncementCount(),
                    enabledBuiltIns = currentEnabledBuiltInCount()
                )
            ) {
                _slideLimitError.value = true
                return false
            }
        }
        _slideLimitError.value = false
        viewModelScope.launch { repository.setQuranVerseEnabled(enabled) }
        return true
    }

    fun setQuranShowTranslation(show: Boolean) {
        viewModelScope.launch { repository.setQuranShowTranslation(show) }
    }

    fun setQuranVerseDurationSeconds(seconds: Int) {
        viewModelScope.launch { repository.setQuranVerseDurationSeconds(seconds) }
    }

    fun getAllQuranVerses(): List<QuranVerseItem> {
        val lang = settings.value.appLanguage
        return quranRepository.allReferences().mapNotNull { ref -> quranRepository.getVerse(ref, lang) }
    }

    fun drawPreviewQuranVerse(): QuranVerseItem? {
        val refs = quranRepository.allReferences()
        if (refs.isEmpty()) return null
        val bag = QuranShuffleBag.deserialize(settings.value.quranShuffleBagState, refs)
        val (ref, _) = bag.next(refs) ?: return null
        return quranRepository.getVerse(ref, settings.value.appLanguage)
    }

    fun completeSetup() {
        viewModelScope.launch {
            repository.setSetupCompleted(true)
        }
    }

    fun restartSetupWizard() {
        viewModelScope.launch { repository.setSetupCompleted(false) }
    }

    fun generatePairingCode(role: RemoteRole): ActivePairingCode {
        return phoneController.generatePairingCode(role)
    }

    fun cancelPairingCode() {
        phoneController.cancelPairingCode()
    }

    fun revokePairedDevice(deviceId: String) {
        viewModelScope.launch {
            repository.revokePairedDevice(deviceId, clock.nowEpochMillis())
            // Review 4 H4: Immediately propagate revocation to all linked peer TVs
            phoneController.notifyDeviceRevoked()
        }
    }

    fun setLanPinLoginEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setLanPinLoginEnabled(enabled)
        }
    }

    fun setPairedTokenExpiryDays(days: Int) {
        viewModelScope.launch {
            repository.setPairedTokenExpiryDays(days)
        }
    }

    fun setPhoneControllerAlwaysOn(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPhoneControllerAlwaysOn(enabled)
        }
        if (enabled) {
            phoneController.setEnabled(true)
        }
    }
}
