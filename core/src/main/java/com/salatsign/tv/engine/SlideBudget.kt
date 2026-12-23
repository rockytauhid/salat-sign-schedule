// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.engine

import com.salatsign.tv.data.model.AnnouncementSlide

/**
 * Identifiers for optional built-in slide sources in SalatSign.
 * Adding a new built-in slide only requires adding its ID and registering a [BuiltInSlideRegistration].
 */
enum class BuiltInSlideId {
    ISLAMIC_CALENDAR,
    QURAN_VERSE
}

/**
 * Registration record for an optional built-in slide source.
 *
 * @property id Stable identifier for the built-in slide.
 * @property enabled Whether the admin enabled this slide (consumes 1 rotation slot when true).
 * @property hasContent Whether the slide currently has content to display (if false, skipped at runtime while still occupying its slot).
 * @property displayName Human-readable label for over-limit warnings and slot breakdown.
 */
data class BuiltInSlideRegistration(
    val id: BuiltInSlideId,
    val enabled: Boolean,
    val hasContent: Boolean = true,
    val displayName: String = ""
)

sealed interface RotationSlideItem {
    val slotKey: String

    data class Announcement(val slide: AnnouncementSlide) : RotationSlideItem {
        override val slotKey: String get() = SlideshowRotationBuilder.announcementKey(slide.id)
    }

    data class BuiltIn(val id: BuiltInSlideId) : RotationSlideItem {
        override val slotKey: String get() = SlideshowRotationBuilder.builtInKey(id)
    }
}

/**
 * Pure-Kotlin slideshow rotation budget and cycle-duration helpers shared across
 * TV Settings, Slideshow ViewModel, and Local Phone Controller API (no Android types).
 *
 * There is no hard cap on active slides beyond the 30-slide library capacity; instead,
 * [RECOMMENDED_MAX_CYCLE_SECONDS] drives a soft, non-blocking warning when the full
 * rotation loop becomes long.
 */
object SlideBudget {
    const val MAX_STORED_ANNOUNCEMENTS: Int = 30
    const val RECOMMENDED_MAX_CYCLE_SECONDS: Int = 180

    fun usedSlots(enabledAnnouncements: Int, enabledBuiltIns: Int): Int {
        return enabledAnnouncements.coerceAtLeast(0) + enabledBuiltIns.coerceAtLeast(0)
    }

    fun calculateTotalCycleSeconds(
        scheduleDurationSeconds: Int,
        returnToScheduleAfterEachSlide: Boolean,
        runtimeItems: List<RotationSlideItem>,
        islamicCalendarDurationSeconds: Int,
        quranVerseDurationSeconds: Int
    ): Int {
        val effectiveQuranSeconds = WallClockSlideshowScheduler.resolveQuranSlotDurationSeconds(
            quranVerseDurationSeconds
        )
        val slideSlots = runtimeItems.map { item ->
            val duration = when (item) {
                is RotationSlideItem.Announcement -> item.slide.durationSeconds.coerceAtLeast(1)

                is RotationSlideItem.BuiltIn -> when (item.id) {
                    BuiltInSlideId.ISLAMIC_CALENDAR -> islamicCalendarDurationSeconds.coerceAtLeast(1)
                    BuiltInSlideId.QURAN_VERSE -> effectiveQuranSeconds
                }
            }
            WallClockSlot(slotId = item.slotKey, durationSeconds = duration)
        }
        return WallClockSlideshowScheduler.buildSlots(
            scheduleDurationSeconds = scheduleDurationSeconds,
            slideSlots = slideSlots,
            returnToScheduleAfterEachSlide = returnToScheduleAfterEachSlide
        ).sumOf { it.durationSeconds }
    }

    fun formatCycleDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val minutes = safe / 60
        val seconds = safe % 60
        return when {
            minutes == 0 -> "${seconds}s"
            seconds == 0 -> "${minutes}m"
            else -> "${minutes}m ${seconds}s"
        }
    }
}

data class SlideshowRotationPlan(
    val runtimeItems: List<RotationSlideItem>,
    val allocatedCount: Int,
    val totalEnabledCount: Int,
    val enabledAnnouncementCount: Int,
    val enabledBuiltInCount: Int,
    val hiddenAnnouncements: List<AnnouncementSlide>,
    val hiddenBuiltIns: List<BuiltInSlideRegistration>
) {
    val isOverLimit: Boolean
        get() = hiddenAnnouncements.isNotEmpty() || hiddenBuiltIns.isNotEmpty()

    val hiddenCount: Int
        get() = hiddenAnnouncements.size + hiddenBuiltIns.size
}

/**
 * Single source of truth for SalatSign slideshow rotation order:
 * Prayer schedule screen (outside this list) -> enabled announcements (by sortOrder)
 * -> enabled built-in slides in registration order (Islamic Calendar, then Quran Verse).
 *
 * All enabled slides are included in the rotation (no hard active-slide cap).
 */
object SlideshowRotationBuilder {

    fun announcementKey(id: String): String = "announcement:$id"

    fun builtInKey(id: BuiltInSlideId): String = "builtin:${id.name}"

    private sealed interface Candidate {
        val slotKey: String
        data class Ann(val slide: AnnouncementSlide) : Candidate {
            override val slotKey: String get() = announcementKey(slide.id)
        }
        data class Bi(val reg: BuiltInSlideRegistration) : Candidate {
            override val slotKey: String get() = builtInKey(reg.id)
        }
    }

    fun build(
        announcements: List<AnnouncementSlide>,
        builtIns: List<BuiltInSlideRegistration>,
        customOrder: List<String> = emptyList()
    ): SlideshowRotationPlan {
        val enabledAnnouncements = announcements
            .filter { it.enabled }
            .sortedBy { it.sortOrder }
        val enabledBuiltIns = builtIns.filter { it.enabled }

        val defaultCandidates: List<Candidate> = buildList {
            enabledAnnouncements.forEach { add(Candidate.Ann(it)) }
            enabledBuiltIns.forEach { add(Candidate.Bi(it)) }
        }

        val orderedCandidates: List<Candidate> = if (customOrder.isEmpty()) {
            defaultCandidates
        } else {
            val rank = HashMap<String, Int>(customOrder.size)
            customOrder.forEachIndexed { idx, key ->
                rank.putIfAbsent(key, idx)
            }
            defaultCandidates.withIndex()
                .sortedWith(compareBy<IndexedValue<Candidate>> { rank[it.value.slotKey] ?: Int.MAX_VALUE }.thenBy { it.index })
                .map { it.value }
        }

        val runtimeItems = mutableListOf<RotationSlideItem>()
        val hiddenAnnouncements = mutableListOf<AnnouncementSlide>()
        val hiddenBuiltIns = mutableListOf<BuiltInSlideRegistration>()
        var slotsUsed = 0

        for (candidate in orderedCandidates) {
            slotsUsed++
            when (candidate) {
                is Candidate.Ann -> {
                    runtimeItems.add(RotationSlideItem.Announcement(candidate.slide))
                }

                is Candidate.Bi -> {
                    // Built-in occupies 1 active slot while enabled; skip at runtime if it has nothing to show
                    if (candidate.reg.hasContent) {
                        runtimeItems.add(RotationSlideItem.BuiltIn(candidate.reg.id))
                    }
                }
            }
        }

        return SlideshowRotationPlan(
            runtimeItems = runtimeItems,
            allocatedCount = slotsUsed,
            totalEnabledCount = enabledAnnouncements.size + enabledBuiltIns.size,
            enabledAnnouncementCount = enabledAnnouncements.size,
            enabledBuiltInCount = enabledBuiltIns.size,
            hiddenAnnouncements = hiddenAnnouncements,
            hiddenBuiltIns = hiddenBuiltIns
        )
    }
}
