package com.example.verses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationBackStackTest {

    @Test
    fun startsAtPrimaryDefaultAndCannotPopRoot() {
        val stack = NavigationBackStack("home")
        assertEquals("home", stack.current())
        assertFalse(stack.canGoBack())
        assertNull(stack.pop())
        assertEquals(listOf("home"), stack.snapshot())
    }

    @Test
    fun pushAndPopNestedRoutesWithoutConsecutiveDuplicates() {
        val stack = NavigationBackStack("home")
        stack.push("surah/1", isPrimary = false)
        stack.push("surah/1", isPrimary = false)
        stack.push("ayah/1:5", isPrimary = false)

        assertTrue(stack.canGoBack())
        assertEquals("ayah/1:5", stack.current())
        assertEquals(listOf("home", "surah/1", "ayah/1:5"), stack.snapshot())

        assertEquals("surah/1", stack.pop())
        assertEquals("home", stack.pop())
        assertNull(stack.pop())
        assertFalse(stack.canGoBack())
    }

    @Test
    fun primaryTabNavigationReplacesAboveDefaultRoot() {
        val stack = NavigationBackStack("home")
        stack.push("quran", isPrimary = true)
        stack.push("surah/36", isPrimary = false)
        assertEquals(listOf("home", "quran", "surah/36"), stack.snapshot())

        stack.push("prayer", isPrimary = true)
        assertEquals("prayer", stack.current())
        assertEquals(listOf("home", "prayer"), stack.snapshot())
        assertEquals("home", stack.pop())

        stack.resetToPrimary("home")
        assertEquals(listOf("home"), stack.snapshot())
        assertFalse(stack.canGoBack())
    }

    @Test
    fun snapshotAndRestorePreserveHistoryAndFallbackOnEmpty() {
        val original = NavigationBackStack("home")
        original.push("quran", isPrimary = true)
        original.push("ayah/2:255", isPrimary = false)
        val saved = original.snapshot()

        val restored = NavigationBackStack("home")
        restored.restore(saved)
        assertEquals("ayah/2:255", restored.current())
        assertEquals(saved, restored.snapshot())

        restored.restore(emptyList())
        assertEquals("home", restored.current())
        assertEquals(listOf("home"), restored.snapshot())
    }
}
