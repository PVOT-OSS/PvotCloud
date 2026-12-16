// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.prop
import org.junit.Test

class ServerAddressTest {
    @Test
    fun parse_bareHost_assumesHttps() {
        assertThat(ServerAddress.parse("murena.io")).isEqualTo(address("https://murena.io/"))
    }

    @Test
    fun parse_trimsSpacesAndTrailingSlashes() {
        assertThat(ServerAddress.parse("  https://cloud.example.org//  "))
            .isEqualTo(address("https://cloud.example.org/"))
    }

    @Test
    fun parse_keepsSubdirectoryInstalls() {
        assertThat(ServerAddress.parse("example.org/nextcloud"))
            .isEqualTo(address("https://example.org/nextcloud/"))
    }

    @Test
    fun parse_dropsPathsCopiedFromTheBrowser() {
        val testSubject = ServerAddress.parse("https://example.org/nc/index.php/apps/files/?dir=/")
        assertThat(testSubject).isEqualTo(address("https://example.org/nc/"))
    }

    @Test
    fun parse_dropsWebDavPaths() {
        assertThat(ServerAddress.parse("https://example.org/remote.php/dav/files/me"))
            .isEqualTo(address("https://example.org/"))
    }

    @Test
    fun parse_dropsCredentialsQueryAndFragment() {
        assertThat(ServerAddress.parse("https://me:secret@example.org:8443/?a=b#c"))
            .isEqualTo(address("https://example.org:8443/"))
    }

    @Test
    fun parse_refusesPlainHttp() {
        assertThat(ServerAddress.parse("http://example.org")).isNull()
    }

    @Test
    fun parse_refusesBlankAndSpacedInput() {
        assertThat(ServerAddress.parse("   ")).isNull()
        assertThat(ServerAddress.parse("example .org")).isNull()
    }

    @Test
    fun resolve_appendsBelowTheBase() {
        val testSubject = requireNotNull(address("https://example.org/nc/"))
        assertThat(testSubject.resolve("/status.php"))
            .prop("url") { it.toString() }
            .isEqualTo("https://example.org/nc/status.php")
    }

    private fun address(url: String): ServerAddress? = ServerAddress.parse(url)
}
