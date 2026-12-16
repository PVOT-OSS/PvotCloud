// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.keys

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class KeysModule {
    @Binds
    @Singleton
    abstract fun recoveryPhraseStore(store: KeystoreRecoveryPhraseStore): RecoveryPhraseStore

    @Binds
    @Singleton
    abstract fun accountSecretStore(store: KeystoreAccountSecretStore): AccountSecretStore
}
