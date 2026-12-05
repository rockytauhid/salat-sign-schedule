// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.testing

import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.QuranVerseItem
import com.salatsign.tv.engine.QuranVerseRepository

class FakeQuranVerseRepository(
    private val verses: List<QuranVerseItem> = defaultVerses
) : QuranVerseRepository {

    override fun allReferences(): List<String> = verses.map { it.reference }

    override fun getVerse(reference: String, language: AppLanguage): QuranVerseItem? =
        verses.firstOrNull { it.reference == reference }

    companion object {
        val defaultVerses = listOf(
            QuranVerseItem(
                reference = "2:286",
                surahNumber = 2,
                ayahNumber = 286,
                surahArabicName = "البقرة",
                surahTransliteration = "Al-Baqarah",
                arabicText = "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا",
                translationText = "Allah does not charge a soul except [with that within] its capacity."
            ),
            QuranVerseItem(
                reference = "4:103",
                surahNumber = 4,
                ayahNumber = 103,
                surahArabicName = "النساء",
                surahTransliteration = "An-Nisa",
                arabicText = "إِنَّ الصَّلَاةَ كَانَتْ عَلَى الْمُؤْمِنِينَ كِتَابًا مَّوْقُوتًا",
                translationText = "Indeed, prayer has been decreed upon the believers a decree of specified times."
            )
        )
    }
}
