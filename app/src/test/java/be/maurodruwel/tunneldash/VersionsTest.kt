package be.maurodruwel.tunneldash

import be.maurodruwel.tunneldash.data.util.Versions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {

    @Test
    fun `outdated when current is older`() {
        assertTrue(Versions.isOutdated("2022.7.1", "2026.1.1"))
        assertTrue(Versions.isOutdated("2024.1.1", "2024.2.1"))
        assertTrue(Versions.isOutdated("1.0.0", "1.0.1"))
    }

    @Test
    fun `not outdated when current is newer or equal`() {
        assertFalse(Versions.isOutdated("2026.1.1", "2026.1.1"))
        assertFalse(Versions.isOutdated("2026.2.1", "2026.1.1"))
        assertFalse(Versions.isOutdated("1.0.1", "1.0.0"))
    }

    @Test
    fun `null or blank versions never outdated`() {
        assertFalse(Versions.isOutdated(null, "2026.1.1"))
        assertFalse(Versions.isOutdated("2026.1.1", null))
        assertFalse(Versions.isOutdated("", "2026.1.1"))
        assertFalse(Versions.isOutdated("2026.1.1", ""))
    }

    @Test
    fun `v prefix is ignored`() {
        assertEquals(0, Versions.compare("v2026.1.1", "2026.1.1"))
        assertEquals(-1, Versions.compare("2026.1.1", "v2026.1.2"))
    }

    @Test
    fun `uneven segment counts compare missing parts as zero`() {
        assertEquals(1, Versions.compare("2026.1.1", "2026.1"))
        assertEquals(0, Versions.compare("1.0", "1.0.0"))
    }

    @Test
    fun `non numeric segments are ignored`() {
        // "1-beta" is dropped, leaving fewer segments -> compared as older.
        assertEquals(-1, Versions.compare("2026.1.1-beta", "2026.1.1"))
        // Missing trailing segments are treated as zero.
        assertEquals(0, Versions.compare("2026.1", "2026.1.0"))
    }
}
