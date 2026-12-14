package com.openword.app.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun `equal semantic versions with and without v prefix do not trigger update`() {
        assertFalse(VersionComparator.isRemoteNewer("v2.0.0", "2.0.0"))
        assertFalse(VersionComparator.isRemoteNewer("V2.0.0", "v2.0.0"))
        assertFalse(VersionComparator.isRemoteNewer("2.0.0", "2.0.0"))
        assertFalse(VersionComparator.isRemoteNewer(" v2.0.0 ", "2.0.0"))
    }

    @Test
    fun `newer minor or patch version triggers update`() {
        assertTrue(VersionComparator.isRemoteNewer("v2.1.0", "2.0.0"))
        assertTrue(VersionComparator.isRemoteNewer("2.0.1", "2.0.0"))
        assertTrue(VersionComparator.isRemoteNewer("v3.0.0", "2.9.9"))
    }

    @Test
    fun `multi-digit minor versions compare numerically not lexicographically`() {
        assertTrue(VersionComparator.isRemoteNewer("v2.10.0", "v2.2.0"))
        assertFalse(VersionComparator.isRemoteNewer("v2.2.0", "v2.10.0"))
    }

    @Test
    fun `older remote version does not trigger update`() {
        assertFalse(VersionComparator.isRemoteNewer("v1.9.9", "2.0.0"))
        assertFalse(VersionComparator.isRemoteNewer("v2.0.0", "2.1.0"))
    }

    @Test
    fun `malformed tags safely return false and null parse`() {
        assertNull(VersionComparator.parse(""))
        assertNull(VersionComparator.parse("release-candidate"))
        assertFalse(VersionComparator.isRemoteNewer("release-candidate", "2.0.0"))
        assertFalse(VersionComparator.isRemoteNewer(null, "2.0.0"))
    }

    @Test
    fun `formatReleaseHeading strips duplicate version strings`() {
        assertEquals("OpenWord v2.1.0", VersionComparator.formatReleaseHeading("OpenWord v2.1.0", "2.1.0"))
        assertEquals("OpenWord v2.1.0", VersionComparator.formatReleaseHeading("OpenWord v2.1.0 (v2.1.0)", "v2.1.0"))
        assertEquals("OpenWord Update v2.1.0", VersionComparator.formatReleaseHeading("OpenWord Update", "2.1.0"))
    }
}
