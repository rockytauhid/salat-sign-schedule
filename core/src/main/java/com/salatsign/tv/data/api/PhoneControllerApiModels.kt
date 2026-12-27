// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.data.api

import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateSlideData
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Typed JSON serializer and depth guard shared across the SalatSign Phone Controller API
 * (replaces the hand-rolled SimpleJson parser).
 */
object PhoneControllerJson {
    const val MAX_JSON_DEPTH: Int = 32

    @OptIn(ExperimentalSerializationApi::class)
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    /**
     * Validates JSON bracket/brace nesting depth before deserialization to prevent
     * stack exhaustion from deeply nested untrusted payloads.
     */
    fun validateDepth(raw: String, maxDepth: Int = MAX_JSON_DEPTH) {
        var depth = 0
        var inString = false
        var escaped = false
        for (ch in raw) {
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> {
                    inString = true
                }

                '{', '[' -> {
                    depth++
                    if (depth > maxDepth) {
                        throw IllegalArgumentException("JSON nesting exceeds maximum depth ($maxDepth)")
                    }
                }

                '}', ']' -> {
                    depth--
                    if (depth < 0) {
                        throw IllegalArgumentException("Malformed JSON brackets")
                    }
                }
            }
        }
    }

    inline fun <reified T> decode(raw: String): T {
        validateDepth(raw)
        return try {
            json.decodeFromString<T>(raw)
        } catch (e: SerializationException) {
            throw IllegalArgumentException("Malformed JSON payload", e)
        }
    }

    inline fun <reified T> encode(value: T): String = json.encodeToString(value)
}

@Serializable
data class ApiErrorResponse(
    val error: String,
    val message: String,
    val attemptsLeft: Int? = null,
    val remainingSeconds: Int? = null,
    val currentConfigVersion: Long? = null
)

@Serializable
data class StatusResponse(
    val app: String = "SalatSign",
    val apiVersion: Int = ApiConstants.API_VERSION,
    val version: String,
    val port: Int,
    val pinConfigured: Boolean,
    val deviceId: String,
    val deviceName: String,
    val roomGroup: String,
    val configVersion: Long,
    val pairedDeviceCount: Int = 0,
    val lanPinLoginEnabled: Boolean = true,
    val webPasswordConfigured: Boolean = false
)

@Serializable
data class AuthHandshakeRequest(
    val protocolVersion: Int = 2,
    val clientPublicKeyBase64: String = "",
    val clientNonceHex: String = ""
)

@Serializable
data class AuthHandshakeResponse(
    val protocolVersion: Int = 2,
    val challengeId: String,
    val serverPublicKeyBase64: String,
    val serverNonceHex: String,
    val identityPublicKeyBase64: String = "",
    val identityFingerprint: String = "",
    val identityFingerprintV2: String = "",
    val identityDisplayFingerprint: String = "",
    val handshakeSignatureBase64: String = ""
)

@Serializable
data class EncryptedAuthEnvelope(
    val challengeId: String = "",
    val ivBase64: String = "",
    val ciphertextBase64: String = ""
)

@Serializable
data class EncryptedSessionEnvelope(
    val ivBase64: String = "",
    val ciphertextBase64: String = ""
)

@Serializable
data class ResumeSessionRequest(
    val token: String = ""
)

@Serializable
data class PairExchangeRequest(
    val code: String = "",
    val deviceName: String = "",
    val password: String = "",
    val codeProofHex: String = ""
)

@Serializable
data class PairExchangeResponse(
    val deviceId: String,
    val deviceName: String,
    val role: String,
    val token: String = "",
    val sessionId: String = "",
    val sessionKeyBase64: String = "",
    val expiresInSeconds: Long = 0L
)

@Serializable
data class PairedDeviceDto(
    val deviceId: String,
    val deviceName: String,
    val role: String,
    val createdAtEpochMillis: Long,
    val lastSeenAtEpochMillis: Long,
    val revoked: Boolean = false
)

@Serializable
data class PairedDevicesResponse(
    val devices: List<PairedDeviceDto>,
    val lanPinLoginEnabled: Boolean,
    val tokenExpiryDays: Int
)

@Serializable
data class AuthMeResponse(
    val authType: String, // "PAIRED", "PASSWORD_SESSION", or "PIN_SESSION"
    val deviceId: String? = null,
    val deviceName: String? = null,
    val role: String,
    val webPasswordConfigured: Boolean = false
)

@Serializable
data class RenamePairedDeviceRequest(
    val deviceName: String = ""
)

@Serializable
data class AuthRequest(
    val pin: String = "",
    val password: String = "",
    val deviceId: String = ""
)

@Serializable
data class SetWebPasswordRequest(
    val currentPassword: String = "",
    val newPassword: String = ""
)

@Serializable
data class SetWebPasswordResponse(
    val webPasswordConfigured: Boolean = true
)

@Serializable
data class AuthResponse(
    val token: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val expiresInSeconds: Long,
    val sessionId: String = "",
    val sessionKeyBase64: String = ""
)

@Serializable
data class LogoutResponse(
    val loggedOut: Boolean = true
)

@Serializable
data class DailySilentPrayerDto(
    val enabled: Boolean? = null,
    val anchor: String? = null,
    val leadMinutes: Int? = null,
    val durationMinutes: Int? = null
)

@Serializable
data class SettingsResponse(
    val deviceId: String,
    val deviceName: String,
    val roomGroup: String,
    val configVersion: Long,
    val mosqueName: String,
    val mosqueSubtitle: String,
    val mosqueLogoUri: String? = null,
    val mosqueIconPreset: String,
    val mosqueFontPreset: String,
    val scheduleThemeId: String = com.salatsign.tv.data.model.DEFAULT_SCHEDULE_THEME_ID,
    val appLanguage: String,
    val cityName: String,
    val latitude: Double = -35.2809,
    val longitude: Double = 149.1300,
    val zoneId: String,
    val calculationMethodName: String,
    val madhab: String,
    val highLatitudeRule: String? = null,
    val offsetSubuh: Int = 0,
    val offsetSunrise: Int = 0,
    val offsetZuhur: Int = 0,
    val offsetAshr: Int = 0,
    val offsetMagrib: Int = 0,
    val offsetIsya: Int = 0,
    val themeMode: String,
    val scheduleDurationSeconds: Int,
    val returnToScheduleAfterEachSlide: Boolean = false,
    val slideRotationOrder: List<String> = emptyList(),
    val hijriOffsetDays: Int,
    val hijriChangeAtMidnight: Boolean,
    val is24HourFormat: Boolean,
    val showArabicPrayerNames: Boolean,
    val showStrikeHighlight: Boolean,
    val jumuahMode: String,
    val jumuahTimes: List<String>,
    val iqamahSubuh: Int,
    val iqamahZuhur: Int,
    val iqamahAshr: Int,
    val iqamahMagrib: Int,
    val iqamahIsya: Int,
    val islamicCalendarSlideEnabled: Boolean,
    val islamicCalendarSlideDurationSeconds: Int,
    val enabledIslamicEventIds: List<String> = emptyList(),
    val quranVerseEnabled: Boolean,
    val quranShowTranslation: Boolean,
    val quranVerseDurationSeconds: Int,
    val silentJumuahEnabled: Boolean,
    val silentJumuahLeadMinutes: Int,
    val silentJumuahDurationMinutes: Int,
    val silentDailyPrayers: Map<String, DailySilentPrayerDto>,
    val manualSilentUntilEpochMillis: Long,
    val manualSilentActive: Boolean,
    val manualSilentRemainingMinutes: Long,
    val autoBootEnabled: Boolean = false
)

@Serializable
data class CityPresetDto(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val calculationMethod: String,
    val zoneId: String
)

@Serializable
data class LocationPresetsResponse(
    val cities: List<CityPresetDto>
)

@Serializable
data class SettingsPatchRequest(
    val deviceName: String? = null,
    val roomGroup: String? = null,
    val mosqueName: String? = null,
    val mosqueSubtitle: String? = null,
    val mosqueIconPreset: String? = null,
    val mosqueFontPreset: String? = null,
    val scheduleThemeId: String? = null,
    val appLanguage: String? = null,
    val cityName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val zoneId: String? = null,
    val calculationMethodName: String? = null,
    val madhab: String? = null,
    val highLatitudeRule: String? = null,
    val offsetSubuh: Int? = null,
    val offsetSunrise: Int? = null,
    val offsetZuhur: Int? = null,
    val offsetAshr: Int? = null,
    val offsetMagrib: Int? = null,
    val offsetIsya: Int? = null,
    val themeMode: String? = null,
    val scheduleDurationSeconds: Int? = null,
    val returnToScheduleAfterEachSlide: Boolean? = null,
    val slideRotationOrder: List<String>? = null,
    val hijriOffsetDays: Int? = null,
    val hijriChangeAtMidnight: Boolean? = null,
    val is24HourFormat: Boolean? = null,
    val showArabicPrayerNames: Boolean? = null,
    val showStrikeHighlight: Boolean? = null,
    val jumuahMode: String? = null,
    val jumuahTimes: List<String>? = null,
    val iqamahSubuh: Int? = null,
    val iqamahZuhur: Int? = null,
    val iqamahAshr: Int? = null,
    val iqamahMagrib: Int? = null,
    val iqamahIsya: Int? = null,
    val islamicCalendarSlideEnabled: Boolean? = null,
    val islamicCalendarSlideDurationSeconds: Int? = null,
    val enabledIslamicEventIds: List<String>? = null,
    val quranVerseEnabled: Boolean? = null,
    val quranShowTranslation: Boolean? = null,
    val quranVerseDurationSeconds: Int? = null,
    val silentJumuahEnabled: Boolean? = null,
    val silentJumuahLeadMinutes: Int? = null,
    val silentJumuahDurationMinutes: Int? = null,
    val silentDailyPrayers: Map<String, DailySilentPrayerDto>? = null,
    val autoBootEnabled: Boolean? = null
)

@Serializable
data class ManualSilentStartRequest(
    val durationMinutes: Int = 15
)

@Serializable
data class ManualSilentResponse(
    val manualSilentActive: Boolean,
    val manualSilentUntilEpochMillis: Long,
    val manualSilentRemainingMinutes: Long,
    val durationMinutes: Int? = null
)

@Serializable
data class SlideLineDto(
    val text: String = "",
    val align: String = "CENTER",
    val fontSize: String = "MEDIUM"
)

@Serializable
data class SlideDto(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val lines: List<SlideLineDto> = emptyList(),
    val imageFile: String? = null,
    val imageSha256: String? = null,
    val durationSeconds: Int,
    val enabled: Boolean,
    val textAlign: String = "CENTER",
    val sortOrder: Int = 0,
    val templateId: String? = null,
    val templateData: TemplateSlideData? = null
)

@Serializable
data class SlidesResponse(
    val revision: Int,
    val configVersion: Long,
    val usedSlots: Int,
    val maxRotationSlides: Int,
    val recommendedMaxCycleSeconds: Int = 180,
    val slides: List<SlideDto>
)

@Serializable
data class CreateTextSlideRequest(
    val id: String? = null,
    val title: String = "",
    val body: String = "",
    val lines: List<SlideLineDto>? = null,
    val durationSeconds: Int? = null,
    val enabled: Boolean? = null,
    val textAlign: String? = null
)

@Serializable
data class CreateSlideResponse(
    val id: String,
    val enabled: Boolean,
    val slideCount: Int? = null,
    val imageFile: String? = null,
    val configVersion: Long
)

@Serializable
data class PatchSlideRequest(
    val title: String? = null,
    val body: String? = null,
    val lines: List<SlideLineDto>? = null,
    val durationSeconds: Int? = null,
    val enabled: Boolean? = null,
    val textAlign: String? = null,
    val templateData: TemplateSlideData? = null
)

@Serializable
data class SlideTemplateSchemaDto(
    val id: String,
    val name: LocalizedText,
    val description: LocalizedText,
    val category: String,
    val defaultDurationSeconds: Int,
    val fields: List<TemplateField>,
    val defaultData: TemplateSlideData
)

@Serializable
data class SlideTemplatesResponse(
    val templates: List<SlideTemplateSchemaDto>
)

@Serializable
data class CreateTemplateSlideRequest(
    val id: String? = null,
    val templateId: String = "",
    val templateData: TemplateSlideData? = null,
    val durationSeconds: Int? = null,
    val enabled: Boolean? = null
)

@Serializable
data class PatchSlideResponse(
    val id: String,
    val title: String,
    val body: String,
    val durationSeconds: Int,
    val enabled: Boolean,
    val configVersion: Long
)

@Serializable
data class DeleteSlideResponse(
    val deleted: String,
    val slideCount: Int,
    val configVersion: Long
)

@Serializable
data class LogoUploadResponse(
    val logoFile: String,
    val configVersion: Long
)

@Serializable
data class FullConfigResponse(
    val apiVersion: Int = ApiConstants.API_VERSION,
    val configVersion: Long,
    val deviceId: String,
    val deviceName: String,
    val roomGroup: String,
    val settings: SettingsResponse,
    val slides: List<SlideDto>
)

@Serializable
data class FullConfigWriteRequest(
    val settings: SettingsPatchRequest? = null,
    val slides: List<SlideDto>? = null
)

// --- Phase 3: Multi-TV Group Sync & Urgent Notice DTOs ---

@Serializable
data class PeerJoinRequest(
    val codeProofHex: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val roomGroup: String = "",
    val host: String = "",
    val port: Int = ApiConstants.DEFAULT_HTTP_PORT,
    val clientPublicKeyBase64: String = "",
    val identityPublicKeyBase64: String = ""
)

@Serializable
data class PeerJoinSecretPayload(
    val groupSecretHex: String,
    val peers: List<com.salatsign.tv.security.PeerTvRecord>
)

@Serializable
data class PeerJoinResponse(
    val serverPublicKeyBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String
)

@Serializable
data class BrowserPeerJoinRequest(
    val host: String = "",
    val port: Int = ApiConstants.DEFAULT_HTTP_PORT,
    val code: String = ""
)

@Serializable
data class BrowserRemovePeerRequest(
    val deviceId: String = ""
)

@Serializable
data class PeerSecretRotatePayload(
    val newGroupSecretHex: String,
    val removedDeviceId: String = "",
    val peers: List<com.salatsign.tv.security.PeerTvRecord> = emptyList()
)

@Serializable
data class PeerSecretRotateRequest(
    val ephemeralPublicKeyBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String
)

@Serializable
data class PeerHealthDto(
    val deviceId: String,
    val reachable: Boolean = false,
    val configVersion: Long? = null,
    val inSync: Boolean = false,
    val clockSkewSeconds: Long? = null,
    val checkedAtEpochMillis: Long = 0L
)

@Serializable
data class PeerKeyMismatchDto(
    val deviceId: String,
    val candidatePublicKeyBase64: String,
    val candidateFingerprint: String = "",
    val detectedAtEpochMillis: Long = 0L
)

@Serializable
data class AcceptPeerKeyRequest(
    val deviceId: String,
    val expectedFingerprint: String = ""
)

@Serializable
data class PeerRotationStatusDto(
    val deviceId: String,
    val state: String, // "pending" or "gave_up"
    val attempts: Int,
    val maxAttempts: Int = 6,
    val updatedAtEpochMillis: Long = 0L
)

@Serializable
data class PeerListResponse(
    val self: com.salatsign.tv.security.PeerTvRecord,
    val peers: List<com.salatsign.tv.security.PeerTvRecord>,
    val roomGroups: List<String>,
    val groupLinked: Boolean,
    val configVersion: Long = 1L,
    val peerHealth: List<PeerHealthDto> = emptyList(),
    val deliveries: List<PeerDeliveryStatusDto> = emptyList(),
    val keyMismatches: List<PeerKeyMismatchDto> = emptyList(),
    val rotationStatuses: List<PeerRotationStatusDto> = emptyList()
)

@Serializable
data class PeerSyncAckResponse(
    val configVersion: Long,
    val adopted: Boolean,
    val missingAssets: List<String> = emptyList()
)

@Serializable
data class PeerDeliveryStatusDto(
    val deviceId: String,
    val deviceName: String,
    val status: String, // "delivered", "not_adopted", "missing_assets", "failed"
    val message: String? = null,
    val configVersion: Long? = null,
    val adopted: Boolean? = null,
    val missingAssets: List<String> = emptyList()
)

@Serializable
data class PeerSyncPayload(
    val originDeviceId: String,
    val configVersion: Long,
    val serverTimeEpochMillis: Long = 0L,
    val settings: SettingsPatchRequest,
    val slides: List<SlideDto>,
    val pairedDevices: List<com.salatsign.tv.security.PairedDeviceRecord> = emptyList(),
    val peers: List<com.salatsign.tv.security.PeerTvRecord> = emptyList()
)

@Serializable
data class EncryptedPeerSyncEnvelope(
    val encrypted: Boolean = false,
    val syncVersion: Int = ApiConstants.PEER_SYNC_VERSION,
    val ivBase64: String = "",
    val ciphertextBase64: String = ""
)

@Serializable
data class PeerSyncPushResultResponse(
    val configVersion: Long,
    val deliveries: List<PeerDeliveryStatusDto>
)

@Serializable
data class UrgentNoticeRequest(
    val id: String? = null,
    val title: String = "Urgent Notice",
    val message: String = "",
    val durationMinutes: Int = 10,
    val targetScope: String = "ALL", // "ALL", "ROOM", "SELECTED"
    val targetRoomGroup: String? = null,
    val targetDeviceIds: List<String>? = null
)

@Serializable
data class PeerNoticeMessage(
    val clear: Boolean = false,
    val id: String = "",
    val title: String = "Urgent Notice",
    val message: String = "",
    val createdAtEpochMillis: Long = 0L,
    val durationMinutes: Int = 10,
    val originDeviceId: String = ""
)

@Serializable
data class UrgentNoticePresetDto(
    val id: String,
    val chipLabel: LocalizedText,
    val title: LocalizedText,
    val message: LocalizedText
)

@Serializable
data class UrgentNoticePresetsResponse(
    val presets: List<UrgentNoticePresetDto>
)

@Serializable
data class UrgentNoticeResponse(
    val active: Boolean,
    val notice: com.salatsign.tv.security.UrgentNoticeRecord? = null,
    val remainingMinutes: Long = 0L,
    val deliveries: List<PeerDeliveryStatusDto> = emptyList()
)
