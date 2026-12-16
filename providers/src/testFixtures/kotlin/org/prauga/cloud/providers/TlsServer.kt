// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import java.net.InetAddress
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate

class TlsServer : AutoCloseable {
    private val certificate =
        HeldCertificate.Builder()
            .addSubjectAlternativeName(InetAddress.getByName("localhost").canonicalHostName)
            .build()
    private val serverCertificates =
        HandshakeCertificates.Builder().heldCertificate(certificate).build()
    private val clientCertificates =
        HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()

    val server = MockWebServer().apply { useHttps(serverCertificates.sslSocketFactory()) }

    val client: OkHttpClient =
        OkHttpClient.Builder()
            .sslSocketFactory(
                clientCertificates.sslSocketFactory(),
                clientCertificates.trustManager,
            )
            .build()

    val address: ServerAddress
        get() = requireNotNull(ServerAddress.parse(server.url("/").toString()))

    fun start() = server.start()

    fun url(path: String): String = server.url(path).toString()

    override fun close() = server.close()
}
