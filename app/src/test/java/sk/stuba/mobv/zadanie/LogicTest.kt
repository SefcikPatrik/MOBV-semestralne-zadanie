package sk.stuba.mobv.zadanie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.stuba.mobv.zadanie.domain.GameMode
import sk.stuba.mobv.zadanie.domain.Question
import sk.stuba.mobv.zadanie.domain.QuizSession
import sk.stuba.mobv.zadanie.domain.Reminder
import sk.stuba.mobv.zadanie.domain.Streak
import sk.stuba.mobv.zadanie.domain.calculateStreak
import sk.stuba.mobv.zadanie.domain.decideReminder
import java.time.LocalDate

class LogicTest {

    private fun questions(n: Int) = (1..n).map { Question("Q$it", "A", listOf("A", "B", "C", "D")) }
    private val today = LocalDate.of(2026, 10, 29)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()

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

    @Test
    fun streakCountsConsecutiveDaysAndResetsAfterGap() {
        assertEquals(Streak(3, true), calculateStreak(days(0, 1, 2), today))
        assertEquals(Streak(2, false), calculateStreak(days(1, 2), today)) // dnes ešte môže hrať
        assertEquals(0, calculateStreak(days(2, 3, 4), today).days)        // včera vynechal
        assertEquals(7, calculateStreak(days(0, 1, 2, 3, 4, 5, 6), today).progress)
        assertEquals(1, calculateStreak(days(0, 1, 2, 3, 4, 5, 6, 7), today).progress)
    }

    @Test
    fun reminderRules() {
        val evening = today.atTime(18, 0)
        assertEquals(Reminder.DAILY_CHALLENGE, decideReminder(evening, today, Streak(0, false), null))
        assertNull(decideReminder(evening, today, Streak(1, true), null))
        assertNull(decideReminder(today.atTime(10, 0), today, Streak(0, false), null))
        assertEquals(Reminder.INACTIVITY, decideReminder(today.atTime(10, 0), today.minusDays(4), Streak(0, false), null))
        assertNull(decideReminder(evening, today, Streak(0, false), today)) // raz denne
    }
}
