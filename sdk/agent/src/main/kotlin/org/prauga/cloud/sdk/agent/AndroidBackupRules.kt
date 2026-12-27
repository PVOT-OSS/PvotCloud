// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.sdk.agent

import android.annotation.SuppressLint
import android.content.Context

/** Finds and reads the app's Android backup rules, so one set of rules covers both backups. */
internal object AndroidBackupRules {
    private val NAMES = listOf("data_extraction_rules", "backup_rules")

    fun load(context: Context, resource: Int): BackupRules {
        val id =
            if (resource != 0) resource
            else NAMES.firstNotNullOfOrNull { find(context, it) } ?: return BackupRules.NONE
        val parser = context.resources.getXml(id)
        return try {
            BackupRules.parse(parser)
        } finally {
            parser.close()
        }
    }

    // The manifest's rule resources aren't public API, so look for the names apps use for them.
    @SuppressLint("DiscouragedApi")
    private fun find(context: Context, name: String): Int? =
        context.resources.getIdentifier(name, "xml", context.packageName).takeIf { it != 0 }
}
