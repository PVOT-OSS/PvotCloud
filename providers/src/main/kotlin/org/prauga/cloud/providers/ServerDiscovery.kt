// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request

class ServerDiscovery(
    client: OkHttpClient,
    private val probe: ServerProbe,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val hostedClouds: Map<String, String> = HOSTED_CLOUDS,
) {
    private val noRedirects =
        client.newBuilder().followRedirects(false).followSslRedirects(false).build()

    suspend fun discover(input: String): DiscoveryResult {
        val trimmed = input.trim()
        val domain = trimmed.substringAfterLast('@', "").lowercase()
        return when {
            '@' !in trimmed -> fromAddress(trimmed)
            !EMAIL.matches(trimmed) -> DiscoveryResult.InvalidInput
            else -> fromDomain(domain)
        }
    }

    private suspend fun fromAddress(input: String): DiscoveryResult {
        val address = ServerAddress.parse(input) ?: return DiscoveryResult.InvalidInput
        return when (val probed = probe.probe(address)) {
            is ProbeResult.Found -> DiscoveryResult.Found(probed.server)
            ProbeResult.InMaintenance -> DiscoveryResult.InMaintenance
            ProbeResult.Unreachable -> DiscoveryResult.Unreachable
        }
    }

    private suspend fun fromDomain(domain: String): DiscoveryResult = coroutineScope {
        val probes =
            candidates(domain).map { candidate ->
                async { resolve(candidate)?.let { probe.probe(it) } ?: ProbeResult.Unreachable }
            }
        val results = probes.awaitAll()
        val found =
            results.filterIsInstance<ProbeResult.Found>().firstOrNull {
                it.server.kind != ProviderKind.WEBDAV
            }
        when {
            found != null -> DiscoveryResult.Found(found.server)
            ProbeResult.InMaintenance in results -> DiscoveryResult.InMaintenance
            else -> DiscoveryResult.NotFound
        }
    }

    private fun candidates(domain: String): List<Candidate> =
        listOfNotNull(hostedClouds[domain]?.let(Candidate::Direct)) +
            Candidate.Direct(domain) +
            WELL_KNOWN.map { Candidate.WellKnown(domain, it) } +
            SUBDOMAINS.map { Candidate.Direct("$it.$domain") }

    private suspend fun resolve(candidate: Candidate): ServerAddress? =
        when (candidate) {
            is Candidate.Direct -> ServerAddress.parse(candidate.host)
            is Candidate.WellKnown -> wellKnown(candidate.domain, candidate.service)
        }

    private suspend fun wellKnown(domain: String, service: String): ServerAddress? {
        val start = ServerAddress.parse(domain)?.resolve(".well-known/$service") ?: return null
        val request = Request.Builder().url(start).head().build()
        return try {
            noRedirects.newCall(request).fetch(dispatcher) { response ->
                response
                    .header("Location")
                    ?.let(start::resolve)
                    ?.toString()
                    ?.let(ServerAddress::parse)
            }
        } catch (_: IOException) {
            null
        }
    }

    private sealed interface Candidate {
        data class Direct(val host: String) : Candidate

        data class WellKnown(val domain: String, val service: String) : Candidate
    }

    private companion object {
        val WELL_KNOWN = listOf("caldav", "carddav")
        val EMAIL = Regex("[^@\\s]+@[^@\\s]+")
        val SUBDOMAINS = listOf("cloud", "nextcloud", "owncloud")
        val HOSTED_CLOUDS = mapOf("e.email" to "murena.io", "ecloud.global" to "murena.io")
    }
}
