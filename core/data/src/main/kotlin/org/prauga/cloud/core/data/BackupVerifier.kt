// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.prauga.cloud.core.datastore.BackupSettingsDataSource
import org.prauga.cloud.core.datastore.VerificationDataSource
import org.prauga.cloud.core.keys.RecoveryPhraseStore
import org.prauga.cloud.core.model.VerifyOutcome
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.RepositoryException
import org.prauga.cloud.repo.ZstdCompressor
import org.prauga.cloud.repo.check.Check
import org.prauga.cloud.repo.index.MasterIndex

class BackupVerifier
@Inject
constructor(
    private val settings: BackupSettingsDataSource,
    private val verification: VerificationDataSource,
    private val phraseStore: RecoveryPhraseStore,
    private val backends: BackupBackends,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackupVerification {
    override suspend fun verify(): VerifyOutcome =
        withContext(ioDispatcher) {
            val location = settings.settings.first().location
            val words = phraseStore.load()
            val backend = location?.let { backends.forLocation(it) }
            when {
                location == null || words == null -> VerifyOutcome.NOT_SET_UP
                backend == null -> VerifyOutcome.ACCOUNT_SIGNED_OUT
                else ->
                    try {
                        val repository =
                            Repository.open(backend, ZstdCompressor(), words.joinToString(" "))
                        val result =
                            Check(repository, MasterIndex.load(repository))
                                .run(readDataPercent = ALL)
                        if (result.ok) {
                            verification.recordVerified(clock.instant())
                            VerifyOutcome.VERIFIED
                        } else {
                            VerifyOutcome.PROBLEMS_FOUND
                        }
                    } catch (_: IOException) {
                        VerifyOutcome.LOCATION_UNAVAILABLE
                    } catch (_: SecurityException) {
                        VerifyOutcome.LOCATION_UNAVAILABLE
                    } catch (_: RepositoryException.WrongPassword) {
                        VerifyOutcome.WRONG_PHRASE
                    } catch (_: RepositoryException) {
                        VerifyOutcome.PROBLEMS_FOUND
                    }
            }
        }

    private companion object {
        const val ALL = 100
    }
}
