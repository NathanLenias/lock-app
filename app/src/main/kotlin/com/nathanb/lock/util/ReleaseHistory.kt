package com.nathanb.lock.util

import androidx.annotation.ArrayRes
import com.nathanb.lock.R
import java.time.LocalDate

/** What a published version brought, for the update history in the settings. */
data class Release(
    val version: String,
    val date: LocalDate,
    @ArrayRes val news: Int? = null,
    @ArrayRes val fixes: Int? = null,
)

/**
 * Newest first. Every release needs an entry: a test fails when the current version has none.
 * Left out: 1.1.1 to 1.1.3 (part of 1.1.4), 1.2.1 (same content as 1.2) and 1.2.7
 * (never published, part of 1.3.0).
 */
val RELEASE_HISTORY: List<Release> = listOf(
    Release("1.6.0", LocalDate.of(2026, 12, 17), R.array.release_1_6_0_new, R.array.release_1_6_0_fixes),
    Release("1.5.0", LocalDate.of(2026, 12, 13), R.array.release_1_5_0_new, R.array.release_1_5_0_fixes),
    Release("1.4.3", LocalDate.of(2026, 11, 17), R.array.release_1_4_3_new, R.array.release_1_4_3_fixes),
    Release("1.4.2", LocalDate.of(2026, 10, 23), fixes = R.array.release_1_4_2_fixes),
    Release("1.4.1", LocalDate.of(2026, 10, 7), R.array.release_1_4_1_new, R.array.release_1_4_1_fixes),
    Release("1.4.0", LocalDate.of(2026, 10, 7), R.array.release_1_4_0_new),
    Release("1.3.4", LocalDate.of(2026, 9, 16), R.array.release_1_3_4_new, R.array.release_1_3_4_fixes),
    Release("1.3.3", LocalDate.of(2026, 9, 16), R.array.release_1_3_3_new),
    Release("1.3.2", LocalDate.of(2026, 9, 8), fixes = R.array.release_1_3_2_fixes),
    Release("1.3.1", LocalDate.of(2026, 9, 8), fixes = R.array.release_1_3_1_fixes),
    Release("1.3.0", LocalDate.of(2026, 9, 2), R.array.release_1_3_0_new, R.array.release_1_3_0_fixes),
    Release("1.2.6", LocalDate.of(2026, 8, 23), fixes = R.array.release_1_2_6_fixes),
    Release("1.2.5", LocalDate.of(2026, 8, 19), fixes = R.array.release_1_2_5_fixes),
    Release("1.2.4", LocalDate.of(2026, 8, 19), R.array.release_1_2_4_new, R.array.release_1_2_4_fixes),
    Release("1.2.3", LocalDate.of(2026, 7, 20), fixes = R.array.release_1_2_3_fixes),
    Release("1.2.2", LocalDate.of(2026, 7, 19), fixes = R.array.release_1_2_2_fixes),
    Release("1.2", LocalDate.of(2026, 7, 13), R.array.release_1_2_new, R.array.release_1_2_fixes),
    Release("1.1.4", LocalDate.of(2026, 7, 2), R.array.release_1_1_4_new, R.array.release_1_1_4_fixes),
    Release("1.1.0", LocalDate.of(2026, 6, 30), R.array.release_1_1_0_new),
    Release("1.0.0", LocalDate.of(2026, 4, 18), R.array.release_1_0_0_new),
)
