package com.example.quizfactory.data.dto

import com.example.quizfactory.domain.*
import kotlinx.serialization.Serializable
import kotlinx.datetime.LocalDate

@Serializable
internal data class QuestionDto(
    val question: String, val answers: List<String>, val correct: Int,
    val explanation: String = "", val fact: String = "", val picture: String? = null
) {
    fun domain(): QuizQuestion {
        val options = answers.map { it.trim() }
        require(options.size == 4 && options.distinct().size == 4 && correct in options.indices)
        require(question.trim().length in 1..500 && options.all { it.length in 1..200 })
        require(picture == null || picture in pictureIds)
        return QuizQuestion(question.trim(), options, correct, explanation.take(500), fact.take(500), picture)
    }
}

@Serializable
internal data class QuizDto(val title: String, val questions: List<QuestionDto>, val favorite: Boolean = false) {
    fun domain(): Quiz {
        require(title.trim().length in 1..80 && questions.size in 1..50)
        return Quiz(title.trim(), questions.map { it.domain() })
    }
}

@Serializable
internal data class GameDto(
    val title: String, val mode: String, val level: String, val day: String,
    val time: String, val score: Int, val total: Int, val category: String? = null
) {
    fun domain(): Game {
        LocalDate.parse(day)
        require(total in 1..1000 && score in 0..total)
        return Game(title, mode, level, day, time, score, total, category)
    }
}

internal fun Game.dto() = GameDto(title, mode, level, day, time, score, total, category)
internal fun Quiz.dto(starred: Boolean) = QuizDto(title, questions.map {
    QuestionDto(it.question, it.answers, it.correct, it.explanation, it.fact, it.picture)
}, starred)

@Serializable
internal data class PlayRequest(
    val action: String, val token: String, val name: String, val code: String,
    val index: Int?, val choice: Int, val history: List<GameDto>? = null
)

@Serializable
internal data class PlayResponse(
    val error: String? = null, val message: String? = null,
    val history: List<GameDto>? = null, val ranking: List<String>? = null,
    val code: String? = null, val host: Boolean = false, val started: Boolean = false,
    val index: Int = 0, val players: List<String> = emptyList(),
    val question: String? = null, val options: List<String> = emptyList()
)
