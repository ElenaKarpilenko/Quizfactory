package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*

internal data class QuizState(
    val quiz: Quiz = Quiz("Космос", questionBank.getValue("Космос")),
    val origin: String = "categories",
    val level: Int = 2,
    val mode: QuizMode = modes.first(),
    val round: List<QuizQuestion> = emptyList(),
    val practice: Boolean = false,
    val mistakes: List<QuizQuestion> = emptyList(),
    val index: Int = 0,
    val score: Int = 0,
    val answer: Int = -1,
    val seconds: Int = 0,
    val finished: Boolean = false,
    val gained: Int = 0,
    val announcements: List<String> = emptyList()
)

internal sealed interface QuizIntent {
    data class Pick(val quiz: Quiz, val origin: String) : QuizIntent
    data class Level(val value: Int) : QuizIntent
    data class Start(val mode: QuizMode, val questions: List<QuizQuestion>, val practice: Boolean) : QuizIntent
    data class Answer(val index: Int, val choice: Int) : QuizIntent
    data class Tick(val index: Int) : QuizIntent
    data class Next(val index: Int) : QuizIntent
    data class Rewarded(val gain: Int, val messages: List<String>) : QuizIntent
}

internal class QuizReducer {
    fun reduce(state: QuizState, intent: QuizIntent): QuizState = with(state) {
        when (intent) {
            is QuizIntent.Pick -> QuizState(intent.quiz, intent.origin, level)
            is QuizIntent.Level -> copy(level = intent.value.also { require(it in levels.indices) })
            is QuizIntent.Start -> {
                require(intent.questions.isNotEmpty())
                QuizState(quiz, origin, level, intent.mode, intent.questions,
                    practice = intent.practice, seconds = intent.mode.timeLimit)
            }
            is QuizIntent.Tick -> when {
                finished || intent.index != index || answer != -1 || seconds <= 0 -> state
                seconds == 1 -> copy(seconds = 0, answer = -2)
                else -> copy(seconds = seconds - 1)
            }
            is QuizIntent.Answer -> {
                val q = round.getOrNull(index)
                if (finished || answer != -1 || intent.index != index || q == null || intent.choice !in q.answers.indices) state
                else copy(answer = intent.choice, score = score + if (intent.choice == q.correct) 1 else 0)
            }
            is QuizIntent.Next -> {
                if (finished || answer == -1 || index != intent.index) state
                else {
                    val errors = if (answer == round[index].correct) mistakes else mistakes + round[index]
                    if (index == round.lastIndex || (mode == survival && errors.size >= 3))
                        copy(mistakes = errors, finished = true)
                    else copy(index = index + 1, seconds = mode.timeLimit, answer = -1, mistakes = errors)
                }
            }
            is QuizIntent.Rewarded -> copy(gained = intent.gain, announcements = intent.messages)
        }
    }
}
