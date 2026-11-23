package sk.stuba.mobv.zadanie.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

const val STREAK_DAYS = 7
const val STREAK_MIN_PERCENT = 80

data class Streak(val days: Int, val doneToday: Boolean) {
    /** Postup v aktuálnej 7-dňovej výzve (0..7). */
    val progress get() = if (days == 0) 0 else (days - 1) % STREAK_DAYS + 1
}

/**
 * Séria po sebe idúcich dní s aspoň jednou hrou ≥ 80 %.
 * Séria platí, ak posledný splnený deň je dnes alebo včera; vynechaný deň ju vynuluje.
 */
fun calculateStreak(qualifiedDays: Set<LocalDate>, today: LocalDate): Streak {
    var day = if (today in qualifiedDays) today else today.minusDays(1)
    var count = 0
    while (day in qualifiedDays) {
        count++
        day = day.minusDays(1)
    }
    return Streak(count, today in qualifiedDays)
}

enum class Reminder { DAILY_CHALLENGE, INACTIVITY }

/**
 * Rozhodnutie WorkManagera: po 3 dňoch nečinnosti pripomenúť nové otázky,
 * inak od 17:00 pripomenúť nesplnenú dennú výzvu. Najviac jedna pripomienka denne.
 */
fun decideReminder(
    now: LocalDateTime,
    lastActivity: LocalDate?,
    streak: Streak,
    lastReminderDay: LocalDate?
): Reminder? {
    val today = now.toLocalDate()
    return when {
        lastReminderDay == today -> null
        lastActivity != null && ChronoUnit.DAYS.between(lastActivity, today) >= 3 -> Reminder.INACTIVITY
        !streak.doneToday && now.hour >= 17 -> Reminder.DAILY_CHALLENGE
        else -> null
    }
}
