// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.data.model

/**
 * Single source of truth for built-in quick Urgent Notice presets served to the
 * Phone Controller via `GET /api/v1/notices/presets`.
 */
data class UrgentNoticePreset(
    val id: String,
    val chipLabel: LocalizedText,
    val title: LocalizedText,
    val message: LocalizedText
)

val DefaultUrgentNoticePresets: List<UrgentNoticePreset> = listOf(
    UrgentNoticePreset(
        id = "driveway",
        chipLabel = LocalizedText(
            en = "Driveway blocked",
            id = "Jalan masuk terhalang"
        ),
        title = LocalizedText(
            en = "Parking Notice",
            id = "Pemberitahuan Parkir"
        ),
        message = LocalizedText(
            en = "Please move the vehicle blocking the driveway.",
            id = "Mohon pindahkan kendaraan yang menghalangi jalan masuk."
        )
    ),
    UrgentNoticePreset(
        id = "wudu",
        chipLabel = LocalizedText(
            en = "Wudu closed",
            id = "Tempat wudu tutup"
        ),
        title = LocalizedText(
            en = "Facility Notice",
            id = "Pemberitahuan Fasilitas"
        ),
        message = LocalizedText(
            en = "Wudu area is temporarily closed for cleaning.",
            id = "Area wudu ditutup sementara untuk dibersihkan."
        )
    ),
    UrgentNoticePreset(
        id = "safety",
        chipLabel = LocalizedText(
            en = "Keep clear",
            id = "Jaga jalur tetap bebas"
        ),
        title = LocalizedText(
            en = "Safety Notice",
            id = "Pemberitahuan Keselamatan"
        ),
        message = LocalizedText(
            en = "Please keep all exits and walkways clear.",
            id = "Mohon jaga agar semua pintu keluar dan jalur tetap kosong."
        )
    )
)
