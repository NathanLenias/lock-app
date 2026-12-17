package com.nathanb.lock.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FitLinesTextTest {

    @Test
    fun `text that fits keeps its full size`() {
        assertEquals(1f, largestFittingScale { true }, 0f)
    }

    @Test
    fun `text that is too wide gets the largest scale that fits`() {
        val scale = largestFittingScale { it * 400f <= 350f }
        assertTrue(scale * 400f <= 350f)
        assertTrue((scale + 0.04f) * 400f > 350f)
    }

    @Test
    fun `text that never fits stops at the smallest scale`() {
        assertEquals(0.4f, largestFittingScale { false }, 0f)
    }
}
