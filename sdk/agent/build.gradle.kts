// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.pvot.android.library)
    `maven-publish`
}

group = "org.prauga.cloud"

kotlin {
    coreLibrariesVersion = providers.gradleProperty("pvot.sdkKotlin").get()
    compilerOptions {
        val version =
            KotlinVersion.fromVersion(
                providers.gradleProperty("pvot.sdkKotlin").get().substringBeforeLast('.')
            )
        languageVersion = version
        apiVersion = version
    }
}

version = providers.gradleProperty("pvot.sdkVersion").get()

android {
    publishing { singleVariant("release") { withSourcesJar() } }
    namespace = "org.prauga.cloud.sdk.agent"
    defaultConfig {
        minSdk = providers.gradleProperty("pvot.sdkMinSdk").get().toInt()
        consumerProguardFiles("consumer-rules.pro")
    }
}

dependencies {
    api(project(":sdk:api"))
    testImplementation(libs.assertk)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.assertk)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "sdk-agent"
            afterEvaluate { from(components["release"]) }
            pom {
                name.set("Pvot Cloud SDK agent")
                description.set(
                    "Lets an app be backed up and restored by Pvot Cloud, or any provider of the Pvot Cloud contract."
                )
                url.set("https://github.com/PVOT-OSS/PvotCloud")
                licenses {
                    license {
                        name.set("Apache License 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0")
                    }
                }
            }
        }
    }
    providers.gradleProperty("releaseRepo").orNull?.let { path ->
        repositories {
            maven {
                name = "release"
                url = uri(path)
            }
        }
    }
}
