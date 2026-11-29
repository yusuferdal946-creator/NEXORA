package dev.zeka.core.llm

import org.junit.Assert.assertTrue
import org.junit.Test

class CritiqueTest {

    @Test
    fun blankScoresLow() {
        val a = Critique.assess("")
        assertTrue(a.score < 60)
        assertTrue(a.issues.isNotEmpty())
    }

    @Test
    fun decentTextScoresHigh() {
        val a = Critique.assess("Bu iyi bir yanıt. Ayrıntılı ve tamamlanmış.")
        assertTrue(a.score >= 60)
    }
}
