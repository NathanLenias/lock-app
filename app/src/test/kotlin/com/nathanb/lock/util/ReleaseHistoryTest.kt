package com.nathanb.lock.util

import com.nathanb.lock.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseHistoryTest {

    @Test
    fun `the current version is the newest entry`() {
        assertEquals(BuildConfig.VERSION_NAME, RELEASE_HISTORY.first().version)
    }

    @Test
    fun `entries are unique, newest first, and never empty`() {
        assertEquals(RELEASE_HISTORY.size, RELEASE_HISTORY.map { it.version }.toSet().size)
        assertEquals(RELEASE_HISTORY.sortedByDescending { it.date }, RELEASE_HISTORY)
        assertTrue(RELEASE_HISTORY.all { it.news != null || it.fixes != null })
    }
}
