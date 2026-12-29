package com.example.quizfactory.domain

import kotlinx.datetime.*

data class Game(
    val title: String, val mode: String, val level: String, val day: String,
    val time: String, val score: Int, val total: Int, val category: String? = null
)

internal fun todayLocal() = Clock.System.todayIn(TimeZone.currentSystemDefault())
internal fun LocalDate.shortDate() = toString().substring(8) + "." + toString().substring(5,7)
internal fun LocalDate.minusDays(days: Long) = minus(days.toInt(), DateTimeUnit.DAY)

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
    for (date in days.distinct().sorted()) {
        run = if (previous == date.minusDays(1)) run + 1 else 1
        previous = date
        best = maxOf(best, run)
        bonus += dailyBonus(run)
        if (date == today || date == today.minusDays(1)) current = run
    }
    return Streak(current, best, bonus, today in days)
}
internal data class Reward(val title: String, val earned: Boolean, val bonus: Int, val cup: Boolean = false)

internal fun List<Game>.series(today: LocalDate = todayLocal()) =
    streak(map { LocalDate.parse(it.day) }, today)

internal fun List<Game>.badges(best: Int = series().best): List<Reward> {
    val perfect = count { it.score >= 5 && it.score == it.total }
    val modesPlayed = map { it.mode }.toSet()
    return listOf(
        Reward("Дебют • Завершить первую игру", isNotEmpty(), 10),
        Reward("Знаток • Без ошибок ответить на все вопросы в игре из 5 и более вопросов", perfect >= 1, 50),
        Reward("Марафонец • Завершить 10 игр", size >= 10, 100),
        Reward("Универсал • Сыграть во всех трёх режимах", modes.all { it.name in modesPlayed }, 30),
        Reward("На волне • Играть 3 дня подряд", best >= 3, 35),
        Reward("Сотня • Дать 100 верных ответов", sumOf { it.score } >= 100, 100, cup = true),
        Reward("Без промаха • Провести 5 безошибочных игр по 5 и более вопросов", perfect >= 5, 125, cup = true),
        Reward("Неделя побед • Играть 7 дней подряд", best >= 7, 150, cup = true)
    )
}

internal fun List<Game>.tasks() = listOf(
    Reward("Сыграть одну игру", isNotEmpty(), 5),
    Reward("Дать 5 верных ответов", sumOf { it.score } >= 5, 15),
    Reward("Завершить испытание", any { it.mode == "Испытание" }, 20)
)

internal fun List<Game>.points(): Int {
    val series = series()
    val bonuses = badges(series.best) + groupBy { it.day }.values.flatMap { it.tasks() }
    return series.bonus + sumOf { it.score * 10 } + bonuses.filter { it.earned }.sumOf { it.bonus }
}
