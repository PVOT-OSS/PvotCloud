// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import org.prauga.cloud.core.model.ConnectedApp

/** Two installed builds of one app share a label; the package name tells them apart. */
internal fun List<ConnectedApp>.withDistinctLabels(): List<ConnectedApp> {
    val shared = groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
    return map {
        if (it.label in shared) it.copy(label = "${it.label} (${it.packageName})") else it
    }
}
