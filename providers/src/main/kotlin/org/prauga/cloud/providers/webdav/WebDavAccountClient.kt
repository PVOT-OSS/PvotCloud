// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.Credentials
import okhttp3.OkHttpClient
import org.prauga.cloud.providers.AccountClient
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.AccountProfile
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.RemoteFolder
import org.prauga.cloud.providers.ServiceSummary
import org.prauga.cloud.providers.StorageItem
import org.prauga.cloud.providers.StorageUsage
import org.prauga.cloud.providers.flatMap
import org.prauga.cloud.providers.map
import org.prauga.cloud.repo.Backend

class WebDavAccountClient(
    private val credentials: AccountCredentials,
    private val client: OkHttpClient,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AccountClient {
    private val authorization =
        Credentials.basic(credentials.loginName, credentials.secret, Charsets.UTF_8)
    private val webDav = WebDav(client, authorization, dispatcher)
    private val root = credentials.server.url

    override suspend fun profile(): ProviderResult<AccountProfile> =
        webDav.propfind(root, 0, QUOTA).flatMap { listed ->
            val self = listed.firstOrNull { it.isAt(root, root) } ?: listed.firstOrNull()
            if (self == null) {
                ProviderResult.Failed(HTTP_MULTI_STATUS)
            } else {
                val used = self[DavProperty.QUOTA_USED]?.toLongOrNull()?.coerceAtLeast(0) ?: 0
                val available =
                    self[DavProperty.QUOTA_AVAILABLE]?.toLongOrNull()?.takeIf { it >= 0 }
                ProviderResult.Success(
                    AccountProfile(null, null, StorageUsage(used, available?.let { used + it }))
                )
            }
        }

    override suspend fun storageBreakdown(): ProviderResult<List<StorageItem>> =
        webDav.propfind(root, 1, SIZES).map { listed ->
            listed
                .filterNot { it.isAt(root, root) }
                .mapNotNull { resource ->
                    root
                        .resolve(resource.href)
                        ?.pathSegments
                        ?.lastOrNull(String::isNotEmpty)
                        ?.let { name ->
                            StorageItem(name, resource.bytes(), resource.isCollection)
                        }
                }
        }

    override suspend fun services(): ProviderResult<List<ServiceSummary>> =
        ProviderResult.Success(emptyList())

    override suspend fun filesFolder(folder: String): ProviderResult<RemoteFolder> =
        ProviderResult.Success(WebDavFolder(client, authorization, child(folder)))

    override suspend fun backupBackend(folder: String): ProviderResult<Backend> =
        ProviderResult.Success(WebDavBackend(client, authorization, child(folder)))

    override suspend fun revoke(): ProviderResult<Unit> = ProviderResult.Success(Unit)

    private fun child(folder: String) =
        root.newBuilder().addPathSegment(folder).addPathSegment("").build()

    private companion object {
        const val HTTP_MULTI_STATUS = 207
        val QUOTA = listOf(DavProperty.QUOTA_USED, DavProperty.QUOTA_AVAILABLE)
        val SIZES =
            listOf(DavProperty.RESOURCE_TYPE, DavProperty.QUOTA_USED, DavProperty.CONTENT_LENGTH)
    }
}
