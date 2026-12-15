// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

plugins {
    alias(libs.plugins.pvot.jvm.library)
    alias(libs.plugins.kotlin.serialization)
    `java-test-fixtures`
}

dependencies {
    implementation(libs.bouncycastle.bcprov)
    implementation(libs.kotlinx.serialization.json)
    compileOnly(libs.zstd.jni)
    testImplementation(libs.zstd.jni)
}
