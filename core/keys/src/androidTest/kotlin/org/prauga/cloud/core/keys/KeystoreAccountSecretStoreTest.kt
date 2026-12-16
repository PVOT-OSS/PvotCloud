// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.keys

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeystoreAccountSecretStoreTest {

    private val directory =
        File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "secrets-test")
    private val store = KeystoreAccountSecretStore(directory, ALIAS)

    @After
    fun cleanUp() {
        directory.deleteRecursively()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
    }

    @Test
    fun storesEachSecretEncrypted() = runBlocking {
        assertNull(store.load(ACCOUNT))

        store.save(ACCOUNT, SECRET)
        store.save(OTHER, "other-secret")

        assertEquals(SECRET, store.load(ACCOUNT))
        assertEquals("other-secret", store.load(OTHER))
        val stored = File(directory, ACCOUNT).readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(stored.contains(SECRET))
    }

    @Test
    fun deleteForgetsOnlyThatAccount() = runBlocking {
        store.save(ACCOUNT, SECRET)
        store.save(OTHER, "other-secret")

        store.delete(ACCOUNT)

        assertNull(store.load(ACCOUNT))
        assertEquals("other-secret", store.load(OTHER))
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesIdsThatLeaveTheDirectory() {
        runBlocking { store.save("../recovery_phrase", SECRET) }
    }

    private companion object {
        const val ALIAS = "pvot_cloud_secrets_test"
        const val ACCOUNT = "6f1c0d3e-account"
        const val OTHER = "second-account"
        const val SECRET = "app-password-123"
    }
}
