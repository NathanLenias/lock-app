package com.nathanb.lock.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockRuleTest {

    /** Everything but "system.*" has an icon in the launcher. */
    private val launchable = { pkg: String -> !pkg.startsWith("system.") }

    private fun BlockRule.blocks(pkg: String) = blocks(pkg, launchable)

    @Test
    fun `block mode blocks the list and nothing else`() {
        val rule = Profile(name = "P", blockedPackages = listOf("a")).blockRule

        assertTrue(rule.blocks("a"))
        assertFalse(rule.blocks("b"))
    }

    @Test
    fun `allow mode blocks every launcher app outside the list`() {
        val rule = Profile(
            name = "P", blockedPackages = listOf("a"),
            appMode = AppListMode.ALLOW.value, allowedPackages = listOf("a", "b"),
        ).blockRule

        assertFalse("the list of the other mode is ignored", rule.blocks("a"))
        assertFalse(rule.blocks("b"))
        assertTrue(rule.blocks("installed.later"))
    }

    @Test
    fun `allow mode leaves keyboards and system dialogs alone`() {
        assertFalse(BlockRule(allowedOnly = emptySet()).blocks("system.keyboard"))
    }

    @Test
    fun `an empty allow list blocks every app, an empty block list none`() {
        val allowNone = Profile(name = "P", blockedPackages = emptyList(), appMode = AppListMode.ALLOW.value)
        assertFalse(allowNone.blocksNothing)
        assertTrue(allowNone.blockRule.blocks("a"))

        assertTrue(Profile(name = "P", blockedPackages = emptyList()).blocksNothing)
    }

    @Test
    fun `combined - an app blocked by either profile is blocked`() {
        val rule = BlockRule(blocked = setOf("a")) + BlockRule(allowedOnly = setOf("a", "b"))

        assertTrue("allowed by one, blocked by the other", rule.blocks("a"))
        assertFalse(rule.blocks("b"))
        assertTrue(rule.blocks("c"))
    }

    @Test
    fun `combined - two allow lists keep what they share`() {
        val rule = BlockRule(allowedOnly = setOf("a", "b")) + BlockRule(allowedOnly = setOf("b", "c"))

        assertEquals(setOf("b"), rule.allowedOnly)
    }

    @Test
    fun `unknown mode from a newer backup falls back to blocking the list`() {
        assertEquals(AppListMode.BLOCK, AppListMode.fromValue("something"))
    }
}
