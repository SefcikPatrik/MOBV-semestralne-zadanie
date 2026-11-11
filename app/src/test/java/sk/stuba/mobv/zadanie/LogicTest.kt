package sk.stuba.mobv.zadanie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.stuba.mobv.zadanie.domain.GameMode
import sk.stuba.mobv.zadanie.domain.Question
import sk.stuba.mobv.zadanie.domain.QuizSession

class LogicTest {

    private fun questions(n: Int) = (1..n).map { Question("Q$it", "A", listOf("A", "B", "C", "D")) }

    @Test
    fun classicEndsAfterTenQuestions() {
        val session = QuizSession(GameMode.CLASSIC).apply { add(questions(10)) }
        repeat(10) { session.next(); session.answer("B", 1000) }
        assertTrue(session.isFinished)
        assertEquals(0, session.correctCount)
    }

    @Test
    fun marathonEndsOnFirstWrongOrTimeout() {
        val session = QuizSession(GameMode.MARATHON).apply { add(questions(50)) }
        repeat(3) { session.next(); session.answer("A", 1000) }
        assertFalse(session.isFinished)
        session.next()
        session.answer(null, QuizSession.TIME_LIMIT_MILLIS) // vypršal čas
        assertTrue(session.isFinished)
        assertEquals(3, session.correctCount)
    }

    @Test
    fun marathonRequestsNextBatchAndSkipsDuplicates() {
        val session = QuizSession(GameMode.MARATHON).apply { add(questions(50)) }
        repeat(40) { session.next(); session.answer("A", 100) }
        assertTrue(session.needsMore())
        session.add(questions(60)) // prvých 50 sú duplicity
        assertFalse(session.needsMore())
    }
}
