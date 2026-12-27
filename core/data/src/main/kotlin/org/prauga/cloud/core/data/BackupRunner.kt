// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.OffsetDateTime
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.prauga.cloud.core.datastore.BackupFoldersDataSource
import org.prauga.cloud.core.datastore.BackupSettingsDataSource
import org.prauga.cloud.core.datastore.CloudAccountsDataSource
import org.prauga.cloud.core.keys.RecoveryPhraseStore
import org.prauga.cloud.core.model.AppRecord
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupFailure
import org.prauga.cloud.core.model.BackupOutcome
import org.prauga.cloud.core.model.BackupSettings
import org.prauga.cloud.core.model.CategoryCount
import org.prauga.cloud.core.model.RunProgress
import org.prauga.cloud.core.model.RunResult
import org.prauga.cloud.core.model.SavedLocation
import org.prauga.cloud.repo.Backend
import org.prauga.cloud.repo.FileType
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.RepositoryException
import org.prauga.cloud.repo.RepositoryLayout
import org.prauga.cloud.repo.StorageFullException
import org.prauga.cloud.repo.ZstdCompressor
import org.prauga.cloud.repo.backup.Backup
import org.prauga.cloud.repo.index.MasterIndex
import org.prauga.cloud.repo.snapshot.Snapshots
import org.prauga.cloud.repo.source.SourceDirectory
import org.prauga.cloud.repo.source.SourceEntry
import org.prauga.cloud.sdk.ResultCode
import org.prauga.cloud.sdk.host.AppBackup
import org.prauga.cloud.sdk.host.AppResult
import org.prauga.cloud.sources.MediaStoreSource
import org.prauga.cloud.sources.calendars.CalendarsSource
import org.prauga.cloud.sources.contacts.ContactsSource
import org.prauga.cloud.sources.folders.FolderSource
import org.prauga.cloud.sources.folders.FolderTally
import org.prauga.cloud.storage.SafDocumentTree

class BackupRunner
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val settings: BackupSettingsDataSource,
    private val folders: BackupFoldersDataSource,
    private val phraseStore: RecoveryPhraseStore,
    private val appBackup: AppBackup,
    private val backends: BackupBackends,
    private val cloudAccounts: CloudAccountsDataSource,
    private val maintenance: BackupMaintenance,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun run(onProgress: (RunProgress) -> Unit): RunResult =
        withContext(ioDispatcher) {
            val current = settings.settings.first()
            val location = current.location
            val words = phraseStore.load()
            if (location == null || words == null || !current.phraseConfirmed) {
                return@withContext RunResult.Failure(BackupFailure.NOT_SET_UP)
            }
            val failure =
                try {
                    val backend =
                        backends.forLocation(location)
                            ?: return@withContext failed(BackupFailure.ACCOUNT_SIGNED_OUT)
                    return@withContext backUp(backend, words.joinToString(" "), current, onProgress)
                } catch (_: StorageFullException) {
                    BackupFailure.STORAGE_FULL
                } catch (_: SecurityException) {
                    BackupFailure.LOCATION_UNAVAILABLE
                } catch (_: IOException) {
                    BackupFailure.LOCATION_UNAVAILABLE
                } catch (_: RepositoryException.WrongPassword) {
                    BackupFailure.WRONG_PHRASE
                } catch (_: RepositoryException) {
                    BackupFailure.DAMAGED_REPOSITORY
                }
            failed(failure)
        }

    private suspend fun failed(failure: BackupFailure): RunResult {
        settings.recordFailure(Instant.now())
        return RunResult.Failure(failure)
    }

    private suspend fun backUp(
        backend: Backend,
        password: String,
        current: BackupSettings,
        onProgress: (RunProgress) -> Unit,
    ): RunResult {
        val categories = current.categories
        val compressor = ZstdCompressor()
        val repository =
            if (backend.exists(FileType.CONFIG, RepositoryLayout.CONFIG_NAME)) {
                Repository.open(backend, compressor, password)
            } else {
                Repository.create(
                    backend,
                    compressor,
                    password,
                    hostname = Build.MODEL,
                    username = USERNAME,
                )
            }
        val roots = mutableListOf<SourceEntry>()
        val counts = mutableMapOf<BackupCategory, CategoryCount>()
        val photosInCloud = cloudAccounts.accounts.first().any { it.photos.enabled }
        if (BackupCategory.PHOTOS in categories && !photosInCloud && canReadMedia()) {
            val media = MediaStoreSource(context)
            val items = media.items()
            roots += media.tree(items)
            counts[BackupCategory.PHOTOS] = CategoryCount(items.size, items.sumOf { it.size })
        }
        addPersonalData(categories, roots, counts)
        val folderTally = addFolders(current, roots)
        val appResults = exportApps(current, roots, counts)
        val totalFiles = counts.values.sumOf { it.items }
        val totalBytes = counts.values.sumOf { it.bytes }
        val parent =
            Snapshots(repository).list().lastOrNull {
                it.snapshot.hostname == Build.MODEL && TAG in it.snapshot.tags
            }
        val result =
            Backup(repository, MasterIndex.load(repository))
                .run(
                    root = Root(roots),
                    hostname = Build.MODEL,
                    paths = listOf("/"),
                    tags = listOf(TAG),
                    parent = parent?.id,
                    programVersion = TAG,
                    progress = {
                        onProgress(RunProgress(it.files, totalFiles, it.bytes, totalBytes))
                    },
                )
        folderTally?.let { counts[BackupCategory.FOLDERS] = CategoryCount(it.files, it.bytes) }
        val finished = Instant.now()
        settings.recordSuccess(finished, counts)
        maintenance.afterBackup(repository, Build.MODEL, finished)
        recordApps(appResults, finished)
        File(context.cacheDir, APP_EXPORT_DIR).deleteRecursively()
        return RunResult.Success(result.files, result.bytes)
    }

    private fun addPersonalData(
        categories: Set<BackupCategory>,
        roots: MutableList<SourceEntry>,
        counts: MutableMap<BackupCategory, CategoryCount>,
    ) {
        if (BackupCategory.CONTACTS in categories && granted(Manifest.permission.READ_CONTACTS)) {
            val source = ContactsSource(context.contentResolver)
            val cards = source.cards()
            if (cards.isNotEmpty()) {
                roots += source.tree(cards)
                counts[BackupCategory.CONTACTS] = CategoryCount(cards.size, 0)
            }
        }
        if (BackupCategory.CALENDARS in categories && granted(Manifest.permission.READ_CALENDAR)) {
            val source = CalendarsSource(context.contentResolver)
            val calendars = source.calendars()
            if (calendars.isNotEmpty()) {
                roots += source.tree(calendars)
                counts[BackupCategory.CALENDARS] = CategoryCount(calendars.sumOf { it.events }, 0)
            }
        }
    }

    private suspend fun addFolders(
        current: BackupSettings,
        roots: MutableList<SourceEntry>,
    ): FolderTally? {
        val chosen = folders.folders.first()
        if (BackupCategory.FOLDERS !in current.categories || chosen.isEmpty()) return null
        val tally = FolderTally()
        val backupFolder =
            (current.location as? SavedLocation.Folder)?.let {
                SafDocumentTree(context.contentResolver, Uri.parse(it.uri)).rootId
            }
        roots +=
            FolderSource.tree(
                chosen.map {
                    it.name to SafDocumentTree(context.contentResolver, Uri.parse(it.uri))
                },
                skip = setOfNotNull(backupFolder),
                tally = tally,
            )
        return tally
    }

    private fun granted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private suspend fun exportApps(
        current: BackupSettings,
        roots: MutableList<SourceEntry>,
        counts: MutableMap<BackupCategory, CategoryCount>,
    ): List<AppResult> {
        if (BackupCategory.APPS !in current.categories || current.includedApps.isEmpty())
            return emptyList()
        val export =
            appBackup.export(
                current.includedApps.associate { it.packageName to it.certificate },
                File(context.cacheDir, APP_EXPORT_DIR),
            )
        export.root?.let(roots::add)
        val exported = export.results.filter { it.code == ResultCode.OK }
        counts[BackupCategory.APPS] = CategoryCount(exported.size, exported.sumOf { it.bytes })
        return export.results
    }

    private suspend fun recordApps(results: List<AppResult>, finished: Instant) {
        results.forEach { app ->
            settings.recordApp(
                AppRecord(
                    packageName = app.packageName,
                    finishedAt = finished,
                    outcome =
                        when (app.code) {
                            ResultCode.OK -> BackupOutcome.SUCCESS
                            ResultCode.SKIPPED -> BackupOutcome.SKIPPED
                            else -> BackupOutcome.FAILED
                        },
                    detail = app.detail,
                    bytes = app.bytes.takeIf { app.code == ResultCode.OK },
                )
            )
        }
    }

    private fun canReadMedia(): Boolean {
        fun granted(permission: String) =
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                    granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                granted(Manifest.permission.READ_MEDIA_IMAGES)
            else -> granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private class Root(private val entries: List<SourceEntry>) : SourceDirectory {
        override val name: String = ""
        override val modTime: OffsetDateTime = OffsetDateTime.now()

        override fun children(): List<SourceEntry> = entries
    }

    private companion object {
        const val TAG = "pvot-cloud"
        const val USERNAME = "pvot-cloud"
        const val APP_EXPORT_DIR = "sdk-export"
    }
}
