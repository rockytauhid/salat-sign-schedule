// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.testing

import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.SlideContainer
import com.salatsign.tv.data.repository.IContentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.LocalDate

class FakeContentRepository(
    initialSlides: List<AnnouncementSlide> = emptyList(),
    private val tempDir: File = File(System.getProperty("java.io.tmpdir"), "salatsign-test-slides")
) : IContentRepository {

    private val _slides = MutableStateFlow(SlideContainer(revision = 1, slides = initialSlides))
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

    override fun getActiveSlides(slides: List<AnnouncementSlide>, today: LocalDate): List<AnnouncementSlide> =
        slides.filter { it.enabled }

    override fun getImageFile(fileName: String): File = File(tempDir, fileName)
}
