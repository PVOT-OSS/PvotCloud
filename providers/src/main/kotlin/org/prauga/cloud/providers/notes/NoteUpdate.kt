// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.notes

sealed interface NoteUpdate {
    data class Saved(val note: Note) : NoteUpdate

    data class Conflict(val server: Note) : NoteUpdate
}
