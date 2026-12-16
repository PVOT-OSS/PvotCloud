// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.prauga.cloud.providers.AccountClient
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.AccountProfile
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.RemoteFolder
import org.prauga.cloud.providers.ServiceSummary
import org.prauga.cloud.providers.StorageItem
import org.prauga.cloud.providers.fetch
import org.prauga.cloud.providers.flatMap
import org.prauga.cloud.providers.map
import org.prauga.cloud.providers.webdav.DavProperty
import org.prauga.cloud.providers.webdav.DavResource
import org.prauga.cloud.providers.webdav.WebDav
import org.prauga.cloud.providers.webdav.WebDavBackend
import org.prauga.cloud.providers.webdav.WebDavFolder
import org.prauga.cloud.repo.Backend

class OcsAccountClient(
    private val credentials: AccountCredentials,
    private val client: OkHttpClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AccountClient {

    private val authorization =
        Credentials.basic(credentials.loginName, credentials.secret, Charsets.UTF_8)

    private val webDav = WebDav(client, authorization, dispatcher)
    private val files = NextcloudFiles(credentials.server)

    override suspend fun profile(): ProviderResult<AccountProfile> = user().map { it.toProfile() }

    override suspend fun storageBreakdown(): ProviderResult<List<StorageItem>> =
        user().flatMap { user ->
            user.id?.let { folderSizes(it) } ?: ProviderResult.Failed(HTTP_OK)
        }

    override suspend fun services(): ProviderResult<List<ServiceSummary>> =
        user().flatMap { user ->
            val id = user.id ?: return@flatMap ProviderResult.Failed(HTTP_OK)
            ProviderResult.Success(
                NextcloudServices(credentials.server, id, client, authorization, webDav, dispatcher)
                    .all()
            )
        }

    override suspend fun filesFolder(folder: String): ProviderResult<RemoteFolder> =
        user().flatMap { user ->
            val id = user.id ?: return@flatMap ProviderResult.Failed(HTTP_OK)
            ProviderResult.Success(
                WebDavFolder(client, authorization, files.folder(id, folder), atomicPut = true)
            )
        }

    override suspend fun backupBackend(folder: String): ProviderResult<Backend> =
        user().flatMap { user ->
            val id = user.id ?: return@flatMap ProviderResult.Failed(HTTP_OK)
            ProviderResult.Success(WebDavBackend(client, authorization, files.folder(id, folder)))
        }

    private suspend fun folderSizes(userId: String): ProviderResult<List<StorageItem>> {
        val root = files.root(userId)
        return webDav.propfind(root, 1, SIZE_PROPERTIES).map { listed ->
            listed.mapNotNull { it.toStorageItem(root) }
        }
    }

    private fun DavResource.toStorageItem(root: HttpUrl): StorageItem? {
        val url = root.resolve(href)
        val name = url?.pathSegments?.lastOrNull(String::isNotEmpty)
        val bytes =
            (this[DavProperty.OC_SIZE]
                    ?: this[DavProperty.QUOTA_USED]
                    ?: this[DavProperty.CONTENT_LENGTH])
                ?.toLongOrNull()
        return if (
            url == null ||
                name == null ||
                url.pathSegments.filter(String::isNotEmpty) ==
                    root.pathSegments.filter(String::isNotEmpty)
        )
            null
        else StorageItem(name, bytes?.coerceAtLeast(0) ?: 0, isCollection)
    }

    private suspend fun user(): ProviderResult<OcsUserJson> =
        call(request("ocs/v2.php/cloud/user").get()) { response ->
            decodeUser(response.body.string())?.let { ProviderResult.Success(it) }
                ?: ProviderResult.Failed(response.code)
        }

    override suspend fun revoke(): ProviderResult<Unit> =
        call(request("ocs/v2.php/core/apppassword").delete()) {
            ProviderResult.Success(Unit)
        }

    private fun request(path: String): Request.Builder =
        Request.Builder()
            .url(
                credentials.server
                    .resolve(path)
                    .newBuilder()
                    .addQueryParameter("format", "json")
                    .build()
            )
            .header("OCS-APIRequest", "true")
            .header("Accept", "application/json")
            .header(
                "Authorization",
                authorization,
            )

    private suspend fun <T> call(
        request: Request.Builder,
        onSuccess: (Response) -> ProviderResult<T>,
    ): ProviderResult<T> =
        try {
            client.newCall(request.build()).fetch(dispatcher) { response ->
                when {
                    response.code == HTTP_UNAUTHORIZED -> ProviderResult.SignedOut
                    response.isSuccessful -> onSuccess(response)
                    else -> ProviderResult.Failed(response.code)
                }
            }
        } catch (_: IOException) {
            ProviderResult.Unreachable
        }

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_UNAUTHORIZED = 401
        val SIZE_PROPERTIES =
            listOf(
                DavProperty.RESOURCE_TYPE,
                DavProperty.OC_SIZE,
                DavProperty.QUOTA_USED,
                DavProperty.CONTENT_LENGTH,
            )
    }
}
