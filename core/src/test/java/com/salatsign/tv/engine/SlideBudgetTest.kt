// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.engine

import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.SlideType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideBudgetTest {

    private fun slide(id: String, enabled: Boolean = true, sortOrder: Int = 0): AnnouncementSlide =
        AnnouncementSlide(
            id = id,
            type = SlideType.TEXT,
            title = "Slide $id",
            body = "Body $id",
            enabled = enabled,
            sortOrder = sortOrder
        )

    @Test
    fun usedSlots_sumsEnabledAnnouncementsAndBuiltIns() {
        assertEquals(0, SlideBudget.usedSlots(0, 0))
        assertEquals(3, SlideBudget.usedSlots(2, 1))
        assertEquals(10, SlideBudget.usedSlots(8, 2))
        assertEquals(2, SlideBudget.usedSlots(-1, 2))
    }

    @Test
    fun formatCycleDuration_formatsSecondsAndMinutes() {
        assertEquals("0s", SlideBudget.formatCycleDuration(0))
        assertEquals("45s", SlideBudget.formatCycleDuration(45))
        assertEquals("2m", SlideBudget.formatCycleDuration(120))
        assertEquals("3m 20s", SlideBudget.formatCycleDuration(200))
    }

    @Test
    fun calculateTotalCycleSeconds_respectsReturnToSchedule() {
        val slides = listOf(
            RotationSlideItem.Announcement(slide("a1", enabled = true, sortOrder = 1).copy(durationSeconds = 20)),
            RotationSlideItem.BuiltIn(BuiltInSlideId.ISLAMIC_CALENDAR),
            RotationSlideItem.BuiltIn(BuiltInSlideId.QURAN_VERSE)
        )
        // Normal cycle: 60 + 20 + 15 + 25 (auto Quran) = 120s
        assertEquals(
            120,
            SlideBudget.calculateTotalCycleSeconds(
                scheduleDurationSeconds = 60,
                returnToScheduleAfterEachSlide = false,
                runtimeItems = slides,
                islamicCalendarDurationSeconds = 15,
                quranVerseDurationSeconds = 0
            )
        )
        // Return-to-schedule cycle: (60+20) + (60+15) + (60+25) = 240s
        assertEquals(
            240,
            SlideBudget.calculateTotalCycleSeconds(
                scheduleDurationSeconds = 60,
                returnToScheduleAfterEachSlide = true,
                runtimeItems = slides,
                islamicCalendarDurationSeconds = 15,
                quranVerseDurationSeconds = 0
            )
        )
    }

    @Test
    fun disabledAnnouncements_doNotCountTowardBudget() {
        val slides = listOf(
            slide("a1", enabled = true, sortOrder = 1),
            slide("a2", enabled = true, sortOrder = 2),
            slide("d1", enabled = false, sortOrder = 3),
            slide("d2", enabled = false, sortOrder = 4),
            slide("d3", enabled = false, sortOrder = 5),
            slide("d4", enabled = false, sortOrder = 6),
            slide("d5", enabled = false, sortOrder = 7)
        )
        val builtIns = listOf(
            BuiltInSlideRegistration(BuiltInSlideId.ISLAMIC_CALENDAR, enabled = true, hasContent = true),
            BuiltInSlideRegistration(BuiltInSlideId.QURAN_VERSE, enabled = true, hasContent = true)
        )
        val plan = SlideshowRotationBuilder.build(slides, builtIns)

        assertEquals(2, plan.enabledAnnouncementCount)
        assertEquals(2, plan.enabledBuiltInCount)
        assertEquals(4, plan.allocatedCount)
        assertFalse(plan.isOverLimit)
        assertEquals(4, plan.runtimeItems.size)
    }

    @Test
    fun rotationOrder_announcementsBySortOrder_thenIslamicCalendar_thenQuranVerse() {
        val slides = listOf(
            slide("s3", enabled = true, sortOrder = 30),
            slide("s1", enabled = true, sortOrder = 10),
            slide("s2", enabled = true, sortOrder = 20)
        )
        val builtIns = listOf(
            BuiltInSlideRegistration(BuiltInSlideId.ISLAMIC_CALENDAR, enabled = true, hasContent = true),
            BuiltInSlideRegistration(BuiltInSlideId.QURAN_VERSE, enabled = true, hasContent = true)
        )

        val plan = SlideshowRotationBuilder.build(slides, builtIns)
        assertEquals(5, plan.runtimeItems.size)
        assertEquals("s1", (plan.runtimeItems[0] as RotationSlideItem.Announcement).slide.id)
        assertEquals("s2", (plan.runtimeItems[1] as RotationSlideItem.Announcement).slide.id)
        assertEquals("s3", (plan.runtimeItems[2] as RotationSlideItem.Announcement).slide.id)
        assertEquals(BuiltInSlideId.ISLAMIC_CALENDAR, (plan.runtimeItems[3] as RotationSlideItem.BuiltIn).id)
        assertEquals(BuiltInSlideId.QURAN_VERSE, (plan.runtimeItems[4] as RotationSlideItem.BuiltIn).id)
    }

    @Test
    fun customRotationOrder_freelyMixesAnnouncementsAndBuiltIns_andAppendsNewSlides() {
        val slides = listOf(
            slide("a1", enabled = true, sortOrder = 1),
            slide("a2", enabled = true, sortOrder = 2)
        )
        val builtIns = listOf(
            BuiltInSlideRegistration(BuiltInSlideId.ISLAMIC_CALENDAR, enabled = true, hasContent = true),
            BuiltInSlideRegistration(BuiltInSlideId.QURAN_VERSE, enabled = true, hasContent = true)
        )
        val customOrder = listOf(
            SlideshowRotationBuilder.builtInKey(BuiltInSlideId.QURAN_VERSE),
            SlideshowRotationBuilder.announcementKey("a2"),
            SlideshowRotationBuilder.builtInKey(BuiltInSlideId.ISLAMIC_CALENDAR)
            // a1 intentionally omitted -> should append cleanly at the end
        )

        val plan = SlideshowRotationBuilder.build(slides, builtIns, customOrder)
        assertEquals(
            listOf(
                "builtin:QURAN_VERSE",
                "announcement:a2",
                "builtin:ISLAMIC_CALENDAR",
                "announcement:a1"
            ),
            plan.runtimeItems.map { it.slotKey }
        )
    }

    @Test
    fun emptyBuiltIn_skippedAtRuntime_withoutHidingOtherSlides() {
        val slides = (1..5).map { slide("a$it", enabled = true, sortOrder = it) }
        val builtIns = listOf(
            BuiltInSlideRegistration(BuiltInSlideId.ISLAMIC_CALENDAR, enabled = true, hasContent = false, displayName = "Islamic Calendar"),
            BuiltInSlideRegistration(BuiltInSlideId.QURAN_VERSE, enabled = true, hasContent = true, displayName = "Quran Verse")
        )

        val plan = SlideshowRotationBuilder.build(slides, builtIns)
        assertEquals(7, plan.allocatedCount)
        assertEquals(6, plan.runtimeItems.size) // Islamic calendar skipped at runtime
        assertFalse(plan.isOverLimit)
        assertTrue(plan.hiddenBuiltIns.isEmpty())
    }

    @Test
    fun moreThanSixEnabledSlides_allIncludedInRotation() {
        val slides = (1..8).map { slide("slide$it", enabled = true, sortOrder = it) }
        val builtIns = listOf(
            BuiltInSlideRegistration(BuiltInSlideId.ISLAMIC_CALENDAR, enabled = true, hasContent = true, displayName = "Islamic Calendar")
        )

        val plan = SlideshowRotationBuilder.build(slides, builtIns)
        assertEquals(9, plan.allocatedCount)
        assertEquals(9, plan.runtimeItems.size)
        assertEquals(9, plan.totalEnabledCount)
        assertFalse(plan.isOverLimit)
        assertEquals(0, plan.hiddenCount)
    }
}
