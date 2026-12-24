package com.openword.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PasswordProblemTest {
    @Test
    fun `names exactly what a weak password misses`() {
        assertNull(passwordProblem("Abcdef1!"))
        assertEquals("This password isn't strong enough. It still needs a symbol like ! or #.", passwordProblem("Abcdefg1"))
        assertEquals(
            "This password isn't strong enough. It still needs 8 characters, a capital letter, a number and a symbol like ! or #.",
            passwordProblem("abc"),
        )
    }
}
