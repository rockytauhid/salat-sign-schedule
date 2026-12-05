// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            extensions.findByType(ApplicationExtension::class.java)?.apply {
                buildFeatures.compose = true
            }
            extensions.findByType(LibraryExtension::class.java)?.apply {
                buildFeatures.compose = true
            }

            extensions.configure<ComposeCompilerGradlePluginExtension> {
                val stabilityConfig = rootProject.layout.projectDirectory.file("compose_compiler_config.conf")
                stabilityConfigurationFiles.add(stabilityConfig)

                val enableReports = providers.gradleProperty("enableComposeCompilerReports")
                    .map(String::toBoolean)
                    .orElse(false)
                if (enableReports.get()) {
                    val metricsDir = layout.buildDirectory.dir("compose-metrics")
                    metricsDestination.set(metricsDir)
                    reportsDestination.set(metricsDir)
                }
            }
        }
    }
}
