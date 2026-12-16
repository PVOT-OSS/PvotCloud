// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.keys

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class KeystoreAccountSecretStore internal constructor(private val directory: File, alias: String) :
    AccountSecretStore {

    private val cipher = KeystoreCipher(alias)

    @Inject
    constructor(
        @ApplicationContext context: Context
    ) : this(File(context.noBackupFilesDir, DIRECTORY_NAME), KEY_ALIAS)

    override suspend fun save(accountId: String, secret: String) =
        withContext(Dispatchers.IO) {
            directory.mkdirs()
            cipher.write(fileFor(accountId), secret.toByteArray(Charsets.UTF_8))
        }

    override suspend fun load(accountId: String): String? =
        withContext(Dispatchers.IO) { cipher.read(fileFor(accountId))?.toString(Charsets.UTF_8) }

    override suspend fun delete(accountId: String) {
        withContext(Dispatchers.IO) { fileFor(accountId).delete() }
    }

    private fun fileFor(accountId: String): File {
        require(accountId.matches(ID_PATTERN)) { "not an account id" }
        return File(directory, accountId)
    }

    private companion object {
        const val KEY_ALIAS = "pvot_cloud_account_secrets"
        const val DIRECTORY_NAME = "account_secrets"
        val ID_PATTERN = Regex("[a-z0-9-]{1,64}")
    }
}
