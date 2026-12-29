package com.example.quizfactory

import com.example.quizfactory.presentation.*
import com.example.quizfactory.data.*
import com.example.quizfactory.domain.*
import kotlin.test.*

class QuizTests {
    private val reducer = QuizReducer()
    private val q = QuizQuestion("?", listOf("а", "б", "в", "г"), 1, "!")
    private val start = QuizState(round = listOf(q, q), seconds = 1)

    @Test fun repeatedAndStaleAnswersDoNotScore() {
        val answered = reducer.reduce(start, QuizIntent.Answer(0, 1))
        assertEquals(1, answered.score)
        assertSame(answered, reducer.reduce(answered, QuizIntent.Answer(0, 1)))
        val second = reducer.reduce(answered, QuizIntent.Next(0))
        assertEquals(1, second.index)
        assertSame(second, reducer.reduce(second, QuizIntent.Answer(0, 1)))
        assertSame(second, reducer.reduce(second, QuizIntent.Next(0)))
        assertEquals(0, start.score)
    }

    @Test fun timeoutLocksQuestionAndAddsMistake() {
        val expired = reducer.reduce(start, QuizIntent.Tick(0))
        assertEquals(-2, expired.answer)
        assertSame(expired, reducer.reduce(expired, QuizIntent.Answer(0, 1)))
        assertEquals(listOf(q), reducer.reduce(expired, QuizIntent.Next(0)).mistakes)
    }

    @Test fun thirdMistakeFinishesSurvivalOnce() {
        var state = start.copy(mode = survival, round = List(5) { q })
        repeat(3) {
            state = reducer.reduce(state, QuizIntent.Answer(it, 0))
            state = reducer.reduce(state, QuizIntent.Next(it))
        }
        assertTrue(state.finished)
        assertEquals(3, state.mistakes.size)
        assertSame(state, reducer.reduce(state, QuizIntent.Next(2)))
    }

    @Test fun previousHistoryAndLibraryStillOpen() {
        val storage = object : Storage {
            override fun read(key: String) = if (key == "games:Игрок")
                """[{"title":"Тест","mode":"Игра","level":"Средний","day":"2026-12-29","time":"14:00","score":1,"total":2}]""" else null
            override fun strings(key: String) = if (key == "library:Игрок")
                setOf("""{"title":"Тест","favorite":true,"questions":[{"question":"?","answers":["а","б","в","г"],"correct":1}]}""") else emptySet()
            override fun flag(key: String) = false
            override fun write(values: Map<String, String>, sets: Map<String, Set<String>>, flags: Map<String, Boolean>) = Unit
        }
        val repo = LocalRepository(storage)
        val id = repo.account().active.id
        assertEquals(1, repo.games(id).single().score)
        assertTrue(repo.quizzes(id).values.single())
    }

    @Test fun pictureQuizRoundTripAndValidation() {
        val quiz = pictureQuizzes.first()
        assertEquals(quiz, LocalCodec.decodeQuiz(LocalCodec.encode(quiz)))
        assertFails { LocalCodec.decodeQuiz(LocalCodec.encode(Quiz("?", listOf(q.copy(correct = 4))))) }
    }

    @Test fun roomUpdateAndFailure() {
        val room = Room("123456", true, false, 0, listOf("A"), null, emptyList())
        val joined = reduceOnline(OnlineState(), OnlineIntent.Response(Outcome.Joined(room)))
        val failed = reduceOnline(reduceOnline(joined, OnlineIntent.Request), OnlineIntent.Response(Outcome.Notice("Ошибка")))
        assertEquals(room, failed.room)
        assertFalse(failed.busy)
        assertEquals("123456", failed.code)
    }

    @Test fun duelUsesDeadlineAndAwardsOnlyOnce() {
        val start = reduceParty(PartyState(), PartyIntent.Start(listOf(q), 2), true)
        val ready = reduceParty(start, PartyIntent.Reveal(1000L), true)
        val scored = reduceParty(ready, PartyIntent.Answer(0, 1, 3500L), true)
        assertEquals(listOf(8, 0), scored.scores)
        assertSame(scored, reduceParty(scored, PartyIntent.Answer(0, 1, 4000L), true))
        val late = reduceParty(ready, PartyIntent.Answer(0, 1, 11000L), true)
        assertEquals(listOf(0, 0), late.scores)
        assertEquals(-2, late.answer)
    }
}
