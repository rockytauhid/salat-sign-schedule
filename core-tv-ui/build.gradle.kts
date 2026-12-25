// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

plugins {
    alias(libs.plugins.salatsign.android.library)
    alias(libs.plugins.salatsign.android.compose)
    alias(libs.plugins.roborazzi)
}

val generateScheduleThemeRegistry = tasks.register<GenerateCatalogRegistryTask>("generateScheduleThemeRegistry") {
    catalogDir.set(layout.projectDirectory.dir("src/main/java/com/salatsign/tv/ui/themes/catalog"))
    interfaceName.set("ScheduleTheme")
    interfaceFqn.set("com.salatsign.tv.ui.themes.contract.ScheduleTheme")
    generatedPackage.set("com.salatsign.tv.ui.themes")
    generatedObjectName.set("GeneratedScheduleThemeRegistry")
    outputDir.set(layout.buildDirectory.dir("generated/source/scheduleThemes"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.java?.addGeneratedSourceDirectory(
            generateScheduleThemeRegistry,
            GenerateCatalogRegistryTask::outputDir
        )
    }
}

android {
    namespace = "com.salatsign.core.tv"

    lint {
        error.add("MissingTranslation")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

tasks.withType<Test>().configureEach {
    project.findProperty("generateThemePreviews")?.toString()?.let {
        systemProperty("generateThemePreviews", it)
    }
}

dependencies {
    api(project(":core"))

    api(libs.androidx.core.ktx)
    api(libs.androidx.appcompat)
    api(libs.material)

    // Jetpack Compose
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    api(libs.androidx.compose.material.icons)

    // Jetpack Compose for TV (10-foot UI)
    api(libs.androidx.tv.foundation)
    api(libs.androidx.tv.material)

    // Lifecycle & Compose Integration
    api(libs.androidx.activity.compose)
    api(libs.androidx.lifecycle.runtime.ktx)
    api(libs.androidx.lifecycle.runtime.compose)
    api(libs.androidx.lifecycle.viewmodel.compose)

    // Coil 3 (Local internal storage & assets)
    api(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
