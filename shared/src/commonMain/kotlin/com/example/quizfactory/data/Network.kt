package com.example.quizfactory.data

import com.example.quizfactory.data.dto.*
import com.example.quizfactory.domain.*
import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

internal fun client(engine: HttpClientEngine) = HttpClient(engine) {
    followRedirects = false
    install(HttpTimeout) {
        connectTimeoutMillis = 15000
        requestTimeoutMillis = 125000
    }
}

internal class KtorOnline(private val http: HttpClient, private val endpoint: String) : OnlineRepository {
    override suspend fun play(action: String, key: String, name: String, code: String,
                              index: Int?, choice: Int, games: List<Game>): Outcome {
        val request = PlayRequest(action, key, name, code, index, choice,
            if (action == "backup") games.map { it.dto() } else null)
        val response = http.post("$endpoint/play") {
            timeout { requestTimeoutMillis = 10000 }
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(request))
        }
        val dto = json.decodeFromString<PlayResponse>(response.bodyAsText())
        dto.error?.let { return Outcome.Notice(it) }
        check(response.status.isSuccess())
        return when (action) {
            "backup" -> Outcome.Notice(requireNotNull(dto.message))
            "rank" -> Outcome.Ranking(requireNotNull(dto.ranking))
            "restore" -> Outcome.Restored(requireNotNull(dto.history).map { it.domain() })
            else -> {
                require(dto.index in 0..5 && (dto.question == null || dto.options.size == 4))
                Outcome.Joined(Room(requireNotNull(dto.code), dto.host, dto.started, dto.index,
                    dto.players, dto.question, dto.options))
            }
        }
    }
}

suspend fun proxyQuiz(http: HttpClient, topic: String, count: Int): Quiz {
    val response = http.post("http://127.0.0.1:18765/quiz") {
        header("X-Quizfactory", "1")
        contentType(ContentType.Application.Json)
        setBody(buildJsonObject { put("topic", topic); put("count", count) }.toString())
    }
    return when (response.status.value) {
        200 -> LocalCodec.decodeQuiz(response.bodyAsText())
        401, 403 -> error("Сбер отклонил запрос. Проверьте доступ к модели.")
        429 -> error("Слишком много запросов. Повторите позже.")
        422 -> error("Недостаточно вопросов. Попробуйте выбрать 5 вопросов.")
        else -> error("Сервер не получил ответ от GigaChat. Повторите позже.")
    }
}
