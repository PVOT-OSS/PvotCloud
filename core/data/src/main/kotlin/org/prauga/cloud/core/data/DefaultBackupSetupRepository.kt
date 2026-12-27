// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.prauga.cloud.core.datastore.BackupSettingsDataSource
import org.prauga.cloud.core.datastore.CloudAccountsDataSource
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupCheck
import org.prauga.cloud.core.model.BackupSettings
import org.prauga.cloud.core.model.PhraseCheck
import org.prauga.cloud.core.model.SavedLocation
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.repo.FileType
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.RepositoryException
import org.prauga.cloud.repo.RepositoryLayout
import org.prauga.cloud.repo.ZstdCompressor

class DefaultBackupSetupRepository
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val dataSource: BackupSettingsDataSource,
    private val accounts: CloudAccountsDataSource,
    private val backends: BackupBackends,
    private val accountClients: AccountClients,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackupSetupRepository {

    override val settings: Flow<BackupSettings> = dataSource.settings

    override suspend fun chooseLocation(treeUri: String): SavedLocation? =
        withContext(ioDispatcher) {
            val uri = Uri.parse(treeUri)
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                return@withContext null
            }
            val location =
                SavedLocation.Folder(treeUri, context.contentResolver.treeDisplayName(uri))
            dataSource.setLocation(location)
            location
        }

    override suspend fun chooseCloud(accountId: String): SavedLocation? {
        val account = accounts.accounts.first().firstOrNull { it.id == accountId } ?: return null
        val name = account.email ?: Uri.parse(account.server).host ?: account.loginName
        return SavedLocation.Cloud(accountId, name).also { dataSource.setLocation(it) }
    }

    override suspend fun useLocation(location: SavedLocation) = dataSource.setLocation(location)

    override suspend fun setCategories(categories: Set<BackupCategory>) =
        dataSource.setCategories(categories)

    override suspend fun confirmPhrase() = dataSource.setPhraseConfirmed(true)

    override suspend fun findBackup(location: SavedLocation): BackupCheck =
        withContext(ioDispatcher) {
            try {
                val backend =
                    backends.forLocation(location) ?: return@withContext BackupCheck.UNREACHABLE
                if (backend.exists(FileType.CONFIG, RepositoryLayout.CONFIG_NAME)) BackupCheck.FOUND
                else BackupCheck.NONE
            } catch (_: IOException) {
                BackupCheck.UNREACHABLE
            } catch (_: SecurityException) {
                BackupCheck.UNREACHABLE
            }
        }

    override suspend fun checkPhrase(location: SavedLocation, words: List<String>): PhraseCheck =
        withContext(ioDispatcher) {
            try {
                val backend =
                    backends.forLocation(location) ?: return@withContext PhraseCheck.UNREACHABLE
                Repository.open(backend, ZstdCompressor(), words.joinToString(" "))
                PhraseCheck.OPENS
            } catch (_: RepositoryException.WrongPassword) {
                PhraseCheck.WRONG
            } catch (_: RepositoryException) {
                PhraseCheck.UNREACHABLE
            } catch (_: IOException) {
                PhraseCheck.UNREACHABLE
            } catch (_: SecurityException) {
                PhraseCheck.UNREACHABLE
            }
        }

    override suspend fun cloudBackups(location: SavedLocation.Cloud): List<SavedLocation.Cloud> {
        val listed =
            accountClients.forAccount(location.accountId)?.let { client ->
                withContext(ioDispatcher) { client.storageBreakdown() } as? ProviderResult.Success
            }
        val shared = SavedLocation.Cloud.DEFAULT_FOLDER
        return listed
            ?.value
            .orEmpty()
            .filter { it.isFolder && (it.name == shared || isPhoneFolder(it.name)) }
            .map { it.name }
            .sortedWith(compareBy({ it != shared }, { it }))
            .map { location.copy(folder = it) }
            .filter { findBackup(it) == BackupCheck.FOUND }
    }

    private fun isPhoneFolder(name: String): Boolean =
        name.startsWith("${SavedLocation.Cloud.DEFAULT_FOLDER} (") && name.endsWith(")")

    override suspend fun chooseSeparateBackup(location: SavedLocation.Cloud): SavedLocation.Cloud =
        location.copy(folder = "${SavedLocation.Cloud.DEFAULT_FOLDER} (${Build.MODEL})").also {
            dataSource.setLocation(it)
        }
}
