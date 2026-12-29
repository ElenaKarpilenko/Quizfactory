package com.example.quizfactory.presentation

import com.example.quizfactory.domain.QuizQuestion

internal data class PartyState(
    val questions: List<QuizQuestion> = emptyList(),
    val scores: List<Int> = emptyList(),
    val turn: Int = 0,
    val answer: Int = -1,
    val ready: Boolean = false,
    val deadline: Long = 0,
    val seconds: Int = 0
)

internal sealed interface PartyIntent {
    data class Start(val questions: List<QuizQuestion>, val players: Int) : PartyIntent
    data class Reveal(val now: Long) : PartyIntent
    data class Answer(val turn: Int, val choice: Int, val now: Long) : PartyIntent
    data class Tick(val now: Long) : PartyIntent
    data class Next(val turn: Int) : PartyIntent
    data object Reset : PartyIntent
}

internal fun reduceParty(state: PartyState, event: PartyIntent, duel: Boolean): PartyState = with(state) {
    fun remaining(now: Long) = ((deadline - now).coerceIn(0L, 10000L) + 999).toInt() / 1000
    when (event) {
        PartyIntent.Reset -> PartyState()
        is PartyIntent.Start -> {
            require(event.players in 2..6 && event.questions.isNotEmpty())
            PartyState(event.questions, List(event.players) { 0 })
        }
        is PartyIntent.Reveal -> if (ready || turn !in questions.indices) state else
            copy(ready = true, seconds = if (duel) 10 else 0, deadline = event.now + 10000)
        is PartyIntent.Tick -> if (duel && ready && answer == -1) copy(seconds = remaining(event.now)) else state
        is PartyIntent.Answer -> {
            if (!ready || turn != event.turn || answer != -1) return state
            val left = if (duel) remaining(event.now) else 0
            val value = if (duel && left == 0) -2 else event.choice
            val winner = turn % scores.size
            val points = if (duel) left else 1
            copy(seconds = left, answer = value, scores = scores.mapIndexed { i, total ->
                if (i == winner && value == questions[turn].correct) total + points else total
            })
        }
        is PartyIntent.Next -> if (event.turn != turn || answer == -1) state else
            copy(turn = turn + 1, ready = false, answer = -1)
    }
}
