package com.openword.app.core.course

import org.junit.Assert.assertEquals
import org.junit.Test

class LessonPacksTest {
    @Test
    fun `a pack holds ten levels and starts right after the one before`() {
        assertEquals(listOf(1, 1, 11, 11, 491), listOf(1, 10, 11, 20, 500).map(::packStart))
    }
}
