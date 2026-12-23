// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.TemplateSchema
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.theme.SalatSignTheme
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Opt-in 1080p PNG preview generator for every registered slide template.
 * Skipped during normal CI tests; run with:
 * `./gradlew :app-salatsign:testDebugUnitTest --tests "*SlideTemplatePreviewTest*" -PgenerateTemplatePreviews=true`
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = Application::class,
    qualifiers = "w960dp-h540dp-land-television-xhdpi-notouch-dpad"
)
class SlideTemplatePreviewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun generateTemplatePreviews() {
        Assume.assumeTrue(System.getProperty("generateTemplatePreviews") == "true")
        val outDir = File("build/outputs/template-previews").apply { mkdirs() }
        val baseContext = TemplateRenderContext(
            mosqueName = "Islamic Society of Jamboree Heights",
            mosqueSubtitle = "Welcome to our community",
            appLanguage = AppLanguage.EN
        )
        val templates = SlideTemplateRegistry.all

        data class PreviewFrame(val template: SlideTemplate, val data: TemplateSlideData, val isDark: Boolean)

        var current by mutableStateOf(
            PreviewFrame(templates.first(), TemplateSchema.defaultDataFor(templates.first().fields), true)
        )

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            val frame = current
            SalatSignTheme(isDark = frame.isDark) {
                frame.template.Render(
                    data = frame.data,
                    context = baseContext.copy(isDarkTheme = frame.isDark),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        for (t in templates) {
            val data = TemplateSchema.defaultDataFor(t.fields)
            current = PreviewFrame(t, data, true)
            composeTestRule.runOnIdle {}
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitForIdle()
            composeTestRule.onRoot().captureRoboImage(File(outDir, "${t.id}_dark.png"))

            current = PreviewFrame(t, data, false)
            composeTestRule.runOnIdle {}
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.waitForIdle()
            composeTestRule.onRoot().captureRoboImage(File(outDir, "${t.id}_light.png"))
        }
    }

    @Test
    fun generateFundraisingProgressWithQrDarkPreview() {
        captureFundraisingProgressWithQr(isDark = true, filename = "fundraising_progress_qr_dark.png")
    }

    @Test
    fun generateFundraisingProgressWithQrLightPreview() {
        captureFundraisingProgressWithQr(isDark = false, filename = "fundraising_progress_qr_light.png")
    }

    private fun captureFundraisingProgressWithQr(isDark: Boolean, filename: String) {
        Assume.assumeTrue(System.getProperty("generateTemplatePreviews") == "true")
        val outDir = File("build/outputs/template-previews").apply { mkdirs() }
        val baseContext = TemplateRenderContext(
            mosqueName = "Islamic Society of Jamboree Heights",
            mosqueSubtitle = "Welcome to our community",
            appLanguage = AppLanguage.EN,
            isDarkTheme = isDark
        )
        val template = SlideTemplateRegistry.all.first { it.id == "fundraising_progress" }
        val baseData = TemplateSchema.defaultDataFor(template.fields)
        val dataWithQr = baseData.copy(fields = baseData.fields + ("qrPayload" to "https://example.org/donate"))

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            SalatSignTheme(isDark = isDark) {
                template.Render(
                    data = dataWithQr,
                    context = baseContext,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onRoot().captureRoboImage(File(outDir, filename))
    }
}
