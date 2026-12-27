// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.sdk.agent

internal sealed interface AppDataSpec {
    /** All of the app's data, filtered by its Android backup rules ([rules] 0: found by name). */
    data class Everything(val rules: Int = 0) : AppDataSpec

    data class Selected(
        val databases: List<String>,
        val sharedPreferences: List<String>,
        val files: List<String>,
    ) : AppDataSpec
}
