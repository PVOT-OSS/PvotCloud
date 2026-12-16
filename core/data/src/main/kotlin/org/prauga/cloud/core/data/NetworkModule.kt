// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.os.Build
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.OkHttpClient
import org.prauga.cloud.providers.ServerDiscovery
import org.prauga.cloud.providers.ServerProbe
import org.prauga.cloud.providers.nextcloud.NextcloudLoginFlow

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    private const val CONNECT_TIMEOUT_SECONDS = 15L
    private const val READ_TIMEOUT_SECONDS = 30L

    @Provides
    @Singleton
    fun client(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                // Nextcloud names the app password after this, in the account's list of devices.
                chain.proceed(
                    chain
                        .request()
                        .newBuilder()
                        .header("User-Agent", "Pvot Cloud (${Build.MODEL})")
                        .build()
                )
            }
            .build()

    @Provides
    fun probe(client: OkHttpClient, @IoDispatcher io: CoroutineDispatcher) = ServerProbe(client, io)

    @Provides
    fun discovery(client: OkHttpClient, probe: ServerProbe, @IoDispatcher io: CoroutineDispatcher) =
        ServerDiscovery(client, probe, io)

    @Provides
    fun loginFlow(client: OkHttpClient, @IoDispatcher io: CoroutineDispatcher) =
        NextcloudLoginFlow(client, io)

    @Provides fun clock(): Clock = Clock.systemUTC()
}
