package com.example.quizfactory

import java.time.LocalDate

internal const val pointsPerLevel = 250

internal fun rank(points: Int) = when (points / pointsPerLevel + 1) {
    1 -> "Новичок"
    2 -> "Исследователь"
    in 3..4 -> "Знаток"
    in 5..9 -> "Эксперт"
    in 10..19 -> "Мастер"
    else -> "Легенда"
}

internal data class Streak(val current: Int, val best: Int, val bonus: Int, val playedToday: Boolean) {
    val nextBonus get() = dailyBonus(current + 1)
}

// The first day already earns the regular daily game reward.
private fun dailyBonus(day: Int) = (day - 1).coerceIn(0, 6) * 5

internal fun streak(days: Collection<LocalDate>, today: LocalDate): Streak {
    var previous: LocalDate? = null
    var run = 0
    var best = 0
    var bonus = 0
    var current = 0
    for (date in days.toSortedSet()) {
        run = if (previous == date.minusDays(1)) run + 1 else 1
        previous = date
        best = maxOf(best, run)
        bonus += dailyBonus(run)
        if (date == today || date == today.minusDays(1)) current = run
    }
    return Streak(current, best, bonus, today in days)
}
