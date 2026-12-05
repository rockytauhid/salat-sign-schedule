// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

plugins {
    alias(libs.plugins.salatsign.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.salatsign.core"
}

dependencies {
    implementation(libs.androidx.core.ktx)

    // Offline Prayer Time Calculation Engine
    api(libs.adhan)

    // DataStore (Preferences Storage)
    api(libs.androidx.datastore.preferences)

    // Coroutines & JSON Serialization
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.coroutines.android)
    api(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
