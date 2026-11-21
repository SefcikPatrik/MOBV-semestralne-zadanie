package sk.stuba.mobv.zadanie.domain

import java.time.LocalDate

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
