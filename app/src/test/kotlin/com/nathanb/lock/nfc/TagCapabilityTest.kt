package com.nathanb.lock.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagCapabilityTest {

    // Sizes of the messages Lock writes: MIME (34 bytes) + AAR (34 bytes), or MIME alone.
    private val full = 68
    private val mimeOnly = 34

    @Test
    fun `NTAG213 capacity takes the full message`() {
        assertEquals(MessageChoice.FULL, pickMessage(maxSize = 137, fullSize = full, mimeOnlySize = mimeOnly))
    }

    @Test
    fun `48-byte Ultralight EV1 falls back to the MIME record alone`() {
        assertEquals(MessageChoice.MIME_ONLY, pickMessage(maxSize = 46, fullSize = full, mimeOnlySize = mimeOnly))
    }

    @Test
    fun `exact fit counts as fitting`() {
        assertEquals(MessageChoice.FULL, pickMessage(maxSize = full, fullSize = full, mimeOnlySize = mimeOnly))
        assertEquals(MessageChoice.MIME_ONLY, pickMessage(maxSize = mimeOnly, fullSize = full, mimeOnlySize = mimeOnly))
    }

    @Test
    fun `tag too small for anything`() {
        assertNull(pickMessage(maxSize = 30, fullSize = full, mimeOnlySize = mimeOnly))
    }

    @Test
    fun `MIFARE Classic SAK values are recognised`() {
        listOf(0x08, 0x09, 0x18, 0x88).forEach { assertTrue("SAK $it", isMifareClassicSak(it)) }
    }

    @Test
    fun `other SAK values are not MIFARE Classic`() {
        // 0x00 Ultralight / NTAG, 0x20 ISO-DEP (bank cards, DESFire), 0x28 SmartMX with emulation.
        listOf(0x00, 0x20, 0x28, 0x60).forEach { assertFalse("SAK $it", isMifareClassicSak(it)) }
    }

    @Test
    fun `routing stays off without a UID-only card`() {
        assertFalse(MifareClassicRouting.shouldEnable(pairedUids = emptySet(), classicUidOnly = emptySet()))
        assertFalse(MifareClassicRouting.shouldEnable(pairedUids = setOf("A1"), classicUidOnly = emptySet()))
    }

    @Test
    fun `a marked card that is not paired does not turn routing on`() {
        // Pairing cancelled after the write was refused, or tag removed since.
        assertFalse(MifareClassicRouting.shouldEnable(pairedUids = setOf("A1"), classicUidOnly = setOf("C1")))
    }

    @Test
    fun `a paired UID-only card turns routing on`() {
        assertTrue(MifareClassicRouting.shouldEnable(pairedUids = setOf("A1", "C1"), classicUidOnly = setOf("C1")))
    }
}
