// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.repo.forget

import java.time.OffsetDateTime
import java.time.temporal.IsoFields
import org.prauga.cloud.repo.snapshot.SnapshotEntry

/** Counts follow `restic forget --keep-*`: 0 disables a rule, [UNLIMITED] keeps every bucket. */
data class RetentionPolicy(
    val last: Int = 0,
    val hourly: Int = 0,
    val daily: Int = 0,
    val weekly: Int = 0,
    val monthly: Int = 0,
    val yearly: Int = 0,
) {

    val isEmpty: Boolean
        get() = listOf(last, hourly, daily, weekly, monthly, yearly).all { it == 0 }

    /**
     * Snapshots are grouped by host and sorted paths, as restic's default `--group-by host,paths`.
     */
    fun apply(snapshots: List<SnapshotEntry>): RetentionResult {
        val keep = mutableListOf<SnapshotEntry>()
        val remove = mutableListOf<SnapshotEntry>()
        snapshots
            .groupBy { GroupKey(it.snapshot.hostname, it.snapshot.paths.sorted()) }
            .values
            .forEach { group ->
                val result = applyToGroup(group)
                keep += result.keep
                remove += result.remove
            }
        return RetentionResult(keep, remove)
    }

    private fun applyToGroup(group: List<SnapshotEntry>): RetentionResult {
        if (isEmpty) return RetentionResult(group, emptyList())
        val newestFirst = group.sortedByDescending { it.snapshot.time.toInstant() }
        val buckets =
            listOf(
                    Bucket(last) { _, index -> index.toLong() },
                    Bucket(hourly) { t, _ -> dayKey(t) * HOURS + t.hour },
                    Bucket(daily) { t, _ -> dayKey(t) },
                    Bucket(weekly) { t, _ ->
                        t.get(IsoFields.WEEK_BASED_YEAR) * WEEKS +
                            t.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                    },
                    Bucket(monthly) { t, _ -> t.year * MONTHS + t.monthValue.toLong() },
                    Bucket(yearly) { t, _ -> t.year.toLong() },
                )
                .filter { it.remaining != 0 }
        val keep = mutableListOf<SnapshotEntry>()
        val remove = mutableListOf<SnapshotEntry>()
        newestFirst.forEachIndexed { index, entry ->
            var kept = false
            buckets.forEach { bucket ->
                if (bucket.remaining == 0) return@forEach
                val value = bucket.key(entry.snapshot.time, index)
                // Restic also keeps the oldest snapshot while a bucket has counts left.
                if (value != bucket.last || index == newestFirst.lastIndex) {
                    kept = true
                    bucket.last = value
                    if (bucket.remaining > 0) bucket.remaining--
                }
            }
            if (kept) keep += entry else remove += entry
        }
        return RetentionResult(keep, remove)
    }

    private fun dayKey(t: OffsetDateTime): Long =
        t.year * DAYS_OF_YEAR + t.monthValue * DAYS_OF_MONTH + t.dayOfMonth.toLong()

    private data class GroupKey(val hostname: String?, val paths: List<String>)

    private class Bucket(var remaining: Int, val key: (OffsetDateTime, Int) -> Long) {
        var last: Long = -1
    }

    companion object {
        const val UNLIMITED = -1
        private const val HOURS = 100L
        private const val WEEKS = 100L
        private const val MONTHS = 100L
        private const val DAYS_OF_MONTH = 100L
        private const val DAYS_OF_YEAR = 10_000L
    }
}

data class RetentionResult(val keep: List<SnapshotEntry>, val remove: List<SnapshotEntry>)
