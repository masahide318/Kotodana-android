package dev.kotodana.android.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipExclusionTest {
    @Test
    fun excludedClipStaysExcludedInLaterFields() {
        val exclusion = ClipExclusion()
        exclusion.exclude("secret")
        assertTrue(exclusion.shouldSkip("secret"))
        assertTrue(exclusion.shouldSkip("secret"))
    }

    @Test
    fun exclusionEndsWhenClipboardChanges() {
        val exclusion = ClipExclusion()
        exclusion.exclude("secret")
        assertFalse(exclusion.shouldSkip("other"))
        assertFalse(exclusion.shouldSkip("secret"))
    }
}
