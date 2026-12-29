package com.example.quizfactory.domain

interface Storage {
    fun read(key: String): String?
    fun strings(key: String): Set<String>
    fun flag(key: String): Boolean
    fun write(values: Map<String, String> = emptyMap(), sets: Map<String, Set<String>> = emptyMap(),
              flags: Map<String, Boolean> = emptyMap())
}

data class Profile(val id: String, val name: String, val avatar: String)
data class Account(val active: Profile, val players: Map<String, Profile>, val firstRun: Boolean)
interface PlayerRepository {
    fun importQuiz(raw: String): Quiz
    fun exportQuiz(quiz: Quiz): String
    fun account(): Account
    fun select(id: String)
    fun register(profile: Profile, ids: Set<String>)
    fun skip()
    fun games(id: String): List<Game>
    fun saveGames(id: String, games: List<Game>)
    fun quizzes(id: String): Map<Quiz, Boolean>
    fun saveQuizzes(id: String, quizzes: Map<Quiz, Boolean>)
    fun setting(key: String): Boolean
    fun setting(key: String, value: Boolean)
}

interface AiRepository {
    val canUseProxy: Boolean
    val directAvailable: Boolean
    val defaultDirect: Boolean
    val saved: Boolean
    fun delete()
    suspend fun generate(input: String, topic: String, count: Int, direct: Boolean): Quiz
}
class KeyFailure : Exception()

data class Room(val code: String, val host: Boolean, val started: Boolean, val index: Int,
                val players: List<String>, val question: String?, val options: List<String>)
sealed interface Outcome {
    data class Joined(val room: Room) : Outcome
    data class Ranking(val rows: List<String>) : Outcome
    data class Restored(val games: List<Game>) : Outcome
    data class Notice(val message: String) : Outcome
}
interface OnlineRepository {
    suspend fun play(action: String, key: String, name: String, code: String,
                     index: Int?, choice: Int, games: List<Game>): Outcome
}
