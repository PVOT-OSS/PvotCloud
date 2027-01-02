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
import org.prauga.cloud.storage.SafDocumentTree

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

    override suspend fun backups(location: SavedLocation): List<SavedLocation> {
        val folders = backupFolders(location)
        val candidates =
            when (location) {
                is SavedLocation.Cloud -> folders.map { location.copy(folder = it) }
                is SavedLocation.Folder ->
                    listOf(location.copy(folder = null)) +
                        folders.map { location.copy(folder = it) }
            }
        return candidates.filter { findBackup(it) == BackupCheck.FOUND }
    }

    /** Top-level folders at [location] named like backups, the shared one first. */
    private suspend fun backupFolders(location: SavedLocation): List<String> {
        val names =
            when (location) {
                is SavedLocation.Cloud -> {
                    val listed =
                        accountClients.forAccount(location.accountId)?.let { client ->
                            withContext(ioDispatcher) { client.storageBreakdown() }
                                as? ProviderResult.Success
                        }
                    listed?.value.orEmpty().filter { it.isFolder }.map { it.name }
                }
                is SavedLocation.Folder ->
                    withContext(ioDispatcher) {
                        try {
                            val tree =
                                SafDocumentTree(context.contentResolver, Uri.parse(location.uri))
                            tree.children(tree.rootId).filter { it.isDirectory }.map { it.name }
                        } catch (_: IOException) {
                            emptyList()
                        } catch (_: SecurityException) {
                            emptyList()
                        }
                    }
            }
        return names
            .filter { it == SavedLocation.SHARED_FOLDER || SavedLocation.isPhoneFolder(it) }
            .sortedWith(compareBy({ it != SavedLocation.SHARED_FOLDER }, { it }))
    }

    override suspend fun chooseSeparateBackup(location: SavedLocation): SavedLocation {
        val folder = SavedLocation.phoneFolder(Build.MODEL)
        val separate =
            when (location) {
                is SavedLocation.Cloud -> location.copy(folder = folder)
                is SavedLocation.Folder -> location.copy(folder = folder)
            }
        dataSource.setLocation(separate)
        return separate
    }
}
