// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.keys

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class KeystoreRecoveryPhraseStore internal constructor(private val file: File, alias: String) :
    RecoveryPhraseStore {

    private val cipher = KeystoreCipher(alias)

    @Inject
    constructor(
        @ApplicationContext context: Context
    ) : this(File(context.noBackupFilesDir, FILE_NAME), KEY_ALIAS)

    override suspend fun save(words: List<String>) =
        withContext(Dispatchers.IO) {
            require(RecoveryPhrase.isValid(words)) { "not a valid recovery phrase" }
            cipher.write(file, words.joinToString(" ").toByteArray(Charsets.UTF_8))
        }

    override suspend fun load(): List<String>? =
        withContext(Dispatchers.IO) { cipher.read(file)?.toString(Charsets.UTF_8)?.split(" ") }

    override suspend fun exists(): Boolean = withContext(Dispatchers.IO) { file.exists() }

    private companion object {
        const val KEY_ALIAS = "pvot_cloud_recovery_phrase"
        const val FILE_NAME = "recovery_phrase"
    }
}
