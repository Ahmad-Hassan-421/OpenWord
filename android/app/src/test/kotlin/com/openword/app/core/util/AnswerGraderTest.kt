package com.openword.app.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerGraderTest {

    @Test
    fun `grades exact bidirectional answers without false accent tip`() {
        val res = AnswerGrader.gradeTextAnswer("Ich trinke Wasser.", "Ich trinke Wasser")
        assertTrue(res.isCorrect)
        assertTrue(res.exactMatch)
        assertNull(res.accentTip)
    }

    @Test
    fun `accepts missing diacritic with helpful accent tip`() {
        val res = AnswerGrader.gradeTextAnswer("fruh", "früh")
        assertTrue(res.isCorrect)
        assertFalse(res.exactMatch)
        assertNotNull(res.accentTip)
    }

    @Test
    fun `accepts alternate answer variants and rejects wrong language`() {
        val alt = AnswerGrader.gradeTextAnswer("Hi", "Hello", listOf("Hello", "Hi there", "Hi"))
        assertTrue(alt.isCorrect)

        val wrong = AnswerGrader.gradeTextAnswer("Wasser", "water", listOf("the water"))
        assertFalse(wrong.isCorrect)
    }
}
