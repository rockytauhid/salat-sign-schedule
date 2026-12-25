// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.themes.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.ui.themes.contract.ScheduleHost
import com.salatsign.tv.ui.themes.contract.ScheduleTheme
import com.salatsign.tv.ui.themes.contract.ScheduleThemeSlots
import com.salatsign.tv.ui.themes.contract.ScheduleThemeState

/**
 * The default SalatSign & SalatSchedule theme reproducing the classic horizontal cards layout
 * with the shared emerald & gold palettes.
 */
object ClassicTheme : ScheduleTheme {
    override val id: String = "classic"
    override val name: LocalizedText = LocalizedText(
        en = "Classic Emerald",
        id = "Klasik Zamrud"
    )
    override val description: LocalizedText = LocalizedText(
        en = "Next prayer hero banner above a horizontal row of prayer cards.",
        id = "Banner jadwal berikutnya di atas deretan kartu sholat mendatar."
    )

    @Composable
    override fun Render(
        state: ScheduleThemeState,
        slots: ScheduleThemeSlots,
        modifier: Modifier
    ) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            slots.header(Modifier.fillMaxWidth())
            slots.extras(Modifier.fillMaxWidth())

            if (state.prayerTimesDay != null) {
                val heroWeight = if (state.host == ScheduleHost.SALATSCHEDULE && !state.isViewingToday) {
                    0.7f
                } else {
                    1.3f
                }
                slots.hero(
                    Modifier
                        .fillMaxWidth()
                        .weight(heroWeight)
                )

                Spacer(modifier = Modifier.height(16.dp))

                slots.prayerCards(
                    Modifier
                        .fillMaxWidth()
                        .weight(1.0f)
                )
            }
        }
    }
}
