// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.repo.forget

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.prauga.cloud.repo.Id
import org.prauga.cloud.repo.snapshot.Snapshot
import org.prauga.cloud.repo.snapshot.SnapshotEntry

class RetentionPolicyTest {

    private fun entry(time: String, host: String = "phone", paths: List<String> = listOf("/a")) =
        SnapshotEntry(
            Id.hash(("$time$host$paths").toByteArray()),
            Snapshot(OffsetDateTime.parse(time), Id.hash("tree".toByteArray()), paths, host),
        )

    private fun times(entries: List<SnapshotEntry>) =
        entries.map { it.snapshot.time.toString() }.toSet()

    private val week =
        listOf(
            entry("2026-12-01T10:00Z"),
            entry("2026-12-01T18:00Z"),
            entry("2026-12-02T10:00Z"),
            entry("2026-12-03T10:00Z"),
            entry("2026-12-03T20:00Z"),
        )

    @Test
    fun emptyPolicyKeepsEverything() {
        val result = RetentionPolicy().apply(week)

        assertEquals(week.toSet(), result.keep.toSet())
        assertEquals(emptyList<SnapshotEntry>(), result.remove)
    }

    @Test
    fun keepLastKeepsNewest() {
        val result = RetentionPolicy(last = 2).apply(week)

        assertEquals(setOf("2026-12-03T20:00Z", "2026-12-03T10:00Z"), times(result.keep))
        assertEquals(3, result.remove.size)
    }

    @Test
    fun keepDailyKeepsNewestOfEachDay() {
        val result = RetentionPolicy(daily = 2).apply(week)

        assertEquals(setOf("2026-12-03T20:00Z", "2026-12-02T10:00Z"), times(result.keep))
    }

    @Test
    fun bucketWithCountsLeftAlsoKeepsOldest() {
        val result = RetentionPolicy(daily = 5).apply(week)

        assertEquals(
            setOf(
                "2026-12-03T20:00Z",
                "2026-12-02T10:00Z",
                "2026-12-01T18:00Z",
                "2026-12-01T10:00Z",
            ),
            times(result.keep),
        )
    }

    @Test
    fun unlimitedMonthlyKeepsOnePerMonth() {
        val snapshots =
            listOf(
                entry("2026-10-05T10:00Z"),
                entry("2026-10-20T10:00Z"),
                entry("2026-11-05T10:00Z"),
                entry("2026-12-05T10:00Z"),
                entry("2026-12-06T10:00Z"),
            )

        val result = RetentionPolicy(monthly = RetentionPolicy.UNLIMITED).apply(snapshots)

        assertEquals(
            setOf(
                "2026-12-06T10:00Z",
                "2026-11-05T10:00Z",
                "2026-10-20T10:00Z",
                "2026-10-05T10:00Z",
            ),
            times(result.keep),
        )
    }

    @Test
    fun rulesCombine() {
        val old = entry("2025-06-01T10:00Z")

        val result = RetentionPolicy(last = 1, weekly = 1, yearly = 2).apply(week + old)

        assertEquals(setOf("2026-12-03T20:00Z", "2025-06-01T10:00Z"), times(result.keep))
    }

    @Test
    fun exhaustedBucketsDropTheOldest() {
        val result = RetentionPolicy(yearly = 1).apply(week + entry("2025-06-01T10:00Z"))

        assertEquals(setOf("2026-12-03T20:00Z"), times(result.keep))
    }

    @Test
    fun groupsByHostAndPaths() {
        val tablet = entry("2026-12-01T09:00Z", host = "tablet")
        val otherPaths = entry("2026-11-30T09:00Z", paths = listOf("/b", "/a"))
        val samePathsReordered = entry("2026-11-29T09:00Z", paths = listOf("/a", "/b"))

        val result =
            RetentionPolicy(last = 1).apply(week + tablet + otherPaths + samePathsReordered)

        assertEquals(
            setOf("2026-12-03T20:00Z", "2026-12-01T09:00Z", "2026-11-30T09:00Z"),
            times(result.keep),
        )
    }
}
