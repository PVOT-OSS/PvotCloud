// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.restore

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.core.data.RestoreRepository
import org.prauga.cloud.core.model.BrowseItem
import org.prauga.cloud.core.model.RestoreOpen
import org.prauga.cloud.core.model.RestoreSummary
import org.prauga.cloud.core.model.SnapshotInfo

@OptIn(ExperimentalCoroutinesApi::class)
class RestoreViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private class FakeRestore(private val opens: RestoreOpen = RestoreOpen.OPENED) :
        RestoreRepository {
        var restored: Set<String> = emptySet()

        override suspend fun open() = opens

        override suspend fun snapshots() = listOf(SnapshotInfo("s1", Instant.EPOCH, "Phone"))

        override suspend fun children(snapshotId: String, path: String) =
            when (path) {
                "" -> listOf(BrowseItem("Photos", "Photos", isDirectory = true, size = 0))
                "Photos" -> listOf(BrowseItem("a.jpg", "Photos/a.jpg", isDirectory = false, 10))
                else -> emptyList()
            }

        override suspend fun restore(
            snapshotId: String,
            paths: Set<String>,
            targetTreeUri: String,
            onProgress: (restored: Int) -> Unit,
        ): RestoreSummary {
            restored = paths
            onProgress(paths.size)
            return RestoreSummary(paths.size, 0)
        }

        override suspend fun extract(snapshotId: String, path: String): java.io.File? = null

        override suspend fun hasAppData(snapshotId: String) = false

        override fun close() = Unit
    }

    @Test
    fun browsingASnapshotAndRestoringAFile() {
        val repository = FakeRestore()
        val testSubject = RestoreViewModel(repository)
        assertThat(testSubject.state.value.snapshots.map { it.id }).containsExactly("s1")

        testSubject.onEvent(RestoreEvent.OpenSnapshot("s1"))
        testSubject.onEvent(RestoreEvent.OpenFolder("Photos"))
        testSubject.onEvent(RestoreEvent.Toggle("Photos/a.jpg"))
        testSubject.onEvent(RestoreEvent.RestoreTo("content://tree"))

        assertThat(repository.restored).isEqualTo(setOf("Photos/a.jpg"))
        assertThat(testSubject.state.value.summary).isEqualTo(RestoreSummary(1, 0))
    }

    @Test
    fun backGoesUpAFolderThenToTheSnapshots() {
        val testSubject = RestoreViewModel(FakeRestore())
        testSubject.onEvent(RestoreEvent.OpenSnapshot("s1"))
        testSubject.onEvent(RestoreEvent.OpenFolder("Photos"))

        testSubject.onEvent(RestoreEvent.Back)
        assertThat(testSubject.state.value.path).isEqualTo("")

        testSubject.onEvent(RestoreEvent.Back)
        assertThat(testSubject.state.value.snapshot).isNull()
    }

    @Test
    fun aWrongPhraseIsShown() {
        val testSubject = RestoreViewModel(FakeRestore(RestoreOpen.WRONG_PHRASE))

        assertThat(testSubject.state.value.failure).isEqualTo(RestoreOpen.WRONG_PHRASE)
    }
}
