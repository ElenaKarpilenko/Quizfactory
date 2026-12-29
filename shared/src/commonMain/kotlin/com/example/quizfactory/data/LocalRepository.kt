package com.example.quizfactory.data

import com.example.quizfactory.data.dto.*
import com.example.quizfactory.domain.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

object LocalCodec {
    fun encode(quiz: Quiz, starred: Boolean = false) = json.encodeToString(quiz.dto(starred))
    fun decodeQuiz(raw: String) = json.decodeFromString<QuizDto>(raw).domain()
    fun decodeQuestion(raw: String) = json.decodeFromString<QuestionDto>(raw).domain()
}

internal class LocalRepository(private val store: Storage) : PlayerRepository {
    override fun importQuiz(raw: String) = LocalCodec.decodeQuiz(raw)
    override fun exportQuiz(quiz: Quiz) = LocalCodec.encode(quiz)

    override fun account(): Account {
        val id = store.read("active") ?: "Игрок"
        val ids = store.strings("players")
        val players = (ids + id).associateWith {
            Profile(it, store.read("display:$it") ?: it, store.read("avatar:$it") ?: "🤖")
        }
        return Account(players.getValue(id), players, !store.flag("registrationSeen") && ids.isEmpty())
    }

    override fun select(id: String) = store.write(mapOf("active" to id))
    override fun skip() = setting("registrationSeen", true)
    override fun register(profile: Profile, ids: Set<String>) = with(profile) {
        store.write(mapOf("active" to id, "display:$id" to name, "avatar:$id" to avatar),
            mapOf("players" to (ids + id)), mapOf("registrationSeen" to true))
    }

    override fun games(id: String): List<Game> =
        json.decodeFromString<List<GameDto>>(store.read("games:$id") ?: "[]").map { it.domain() }

    override fun saveGames(id: String, games: List<Game>) =
        store.write(mapOf("games:$id" to json.encodeToString(games.map { it.dto() })))

    override fun quizzes(id: String) = store.strings("library:$id").associate {
        val item = json.decodeFromString<QuizDto>(it)
        item.domain() to item.favorite
    }
    override fun saveQuizzes(id: String, quizzes: Map<Quiz, Boolean>) =
        store.write(sets = mapOf("library:$id" to quizzes.map { LocalCodec.encode(it.key, it.value) }.toSet()))
    override fun setting(key: String) = store.flag(key)
    override fun setting(key: String, value: Boolean) = store.write(flags = mapOf(key to value))
}
