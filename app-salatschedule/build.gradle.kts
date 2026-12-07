// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

import java.util.Properties

plugins {
    alias(libs.plugins.salatsign.android.application)
    alias(libs.plugins.salatsign.android.compose)
    alias(libs.plugins.roborazzi)
}

val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}

roborazzi {
    outputDir.set(file("src/test/snapshots"))
}

android {
    namespace = "com.salatschedule.tv"

    defaultConfig {
        applicationId = "com.salatschedule.tv"
        versionCode = versionProps.getProperty("salatschedule.versionCode").toInt()
        versionName = versionProps.getProperty("salatschedule.versionName")
    }

    configureSalatReleaseSigning(
        project = project,
        appDisplayName = "SalatSchedule",
        envPrefix = "SALATSCHEDULE"
    )

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":core-tv-ui"))

    // Background Scheduling & Resilience (SalatSchedule Adhan & Reminders)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(project(":core-testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
