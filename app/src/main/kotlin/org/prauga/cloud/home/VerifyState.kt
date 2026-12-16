// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import org.prauga.cloud.core.model.VerifyOutcome

data class VerifyState(val running: Boolean = false, val outcome: VerifyOutcome? = null)
