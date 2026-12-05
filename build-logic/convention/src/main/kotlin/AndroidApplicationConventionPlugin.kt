// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.GradleException
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")

            tasks.withType<KotlinCompile>().configureEach {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_17)
                }
            }

            extensions.configure<ApplicationExtension> {
                compileSdk = 37
                compileSdkMinor = 1

                defaultConfig {
                    minSdk = 26
                    targetSdk = 36
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }

                androidResources {
                    localeFilters += listOf("en", "in", "id")
                }

                buildTypes {
                    release {
                        isMinifyEnabled = true
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro"
                        )
                    }
                    debug {
                        isMinifyEnabled = false
                        isPseudoLocalesEnabled = true
                    }
                }

                lint {
                    error.add("NewApi")
                    error.add("MissingTranslation")
                    abortOnError = true
                    checkReleaseBuilds = false
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }

                buildFeatures {
                    buildConfig = true
                }

                testOptions {
                    unitTests.isReturnDefaultValues = true
                }
            }
        }
    }
}

/**
 * Shared release keystore configuration used by both :app-salatsign and :app-salatschedule.
 * Eliminates duplicated signing logic while keeping per-app env/property prefixes intact.
 */
fun ApplicationExtension.configureSalatReleaseSigning(
    project: Project,
    appDisplayName: String,
    envPrefix: String
) {
    val isReleaseTaskRequested = project.gradle.startParameter.taskNames.any { task ->
        val name = task.substringAfterLast(':')
        (name.startsWith("assemble", ignoreCase = true) || name.startsWith("bundle", ignoreCase = true)) &&
            name.endsWith("Release", ignoreCase = true)
    }

    fun resolvePropOrEnv(vararg names: String): String? =
        names.firstNotNullOfOrNull { name ->
            project.findProperty(name)?.toString()?.takeIf { it.isNotBlank() }
                ?: System.getenv(name)?.takeIf { it.isNotBlank() }
        }

    val storeFilePath = resolvePropOrEnv("${envPrefix}_STORE_FILE", "RELEASE_STORE_FILE", "KEYSTORE_PATH")
    val storePassword = resolvePropOrEnv("${envPrefix}_STORE_PASSWORD", "RELEASE_STORE_PASSWORD", "KEYSTORE_PASSWORD")
    val keyAlias = resolvePropOrEnv("${envPrefix}_KEY_ALIAS", "RELEASE_KEY_ALIAS", "KEY_ALIAS")
    val keyPassword = resolvePropOrEnv("${envPrefix}_KEY_PASSWORD", "RELEASE_KEY_PASSWORD", "KEY_PASSWORD")

    val hasReleaseKeystore = storeFilePath != null &&
        project.file(storeFilePath).exists() &&
        !storePassword.isNullOrBlank() &&
        !keyAlias.isNullOrBlank() &&
        !keyPassword.isNullOrBlank()

    if (isReleaseTaskRequested && !hasReleaseKeystore) {
        throw GradleException(
            "$appDisplayName release keystore is not configured. Define ${envPrefix}_STORE_FILE (or RELEASE_STORE_FILE), " +
                "${envPrefix}_STORE_PASSWORD, ${envPrefix}_KEY_ALIAS, and ${envPrefix}_KEY_PASSWORD as Gradle properties or environment variables."
        )
    }

    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                storeFile = project.file(storeFilePath!!)
                this.storePassword = storePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
