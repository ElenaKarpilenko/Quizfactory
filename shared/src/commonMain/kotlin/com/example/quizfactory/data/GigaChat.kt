package com.example.quizfactory.data

import com.example.quizfactory.data.dto.*
import com.example.quizfactory.domain.*
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

private const val api = "https://api.giga.chat/v1"
private const val oauth = "https://ngw.devices.sberbank.ru:9443/api/v2/oauth"
private class MissingModel : Exception()

interface KeyStorePort {
    val saved: Boolean
    fun save(key: String)
    fun read(): String
    fun delete()
}

class GigaChatRepository(
    private val http: HttpClient,
    private val store: KeyStorePort,
    private val id: () -> String,
    override val canUseProxy: Boolean,
    override val defaultDirect: Boolean
) : AiRepository {
    override val directAvailable = true
    override val saved get() = store.saved
    override fun delete() = store.delete()
    override suspend fun generate(input: String, topic: String, count: Int, direct: Boolean): Quiz {
        if (direct) return directQuiz(store, input, topic, count)
        check(canUseProxy)
        return proxyQuiz(http, topic, count)
    }

    private suspend fun request(url: String, authorization: String, body: String? = null): String {
        val response = http.request(url) {
            header(HttpHeaders.Authorization, authorization)
            accept(ContentType.Application.Json)
            if (body != null) {
                method = HttpMethod.Post
                if (url == oauth) header("RqUID", id())
                contentType(if (url == oauth) ContentType.Application.FormUrlEncoded else ContentType.Application.Json)
                setBody(body)
            }
        }
        val text = response.bodyAsText()
        when (val code = response.status.value) {
            200 -> return text
            400, 401, 403 -> error(if (url == oauth) "Проверьте ключ авторизации Сбера." else "GigaChat отклонил запрос ($code).")
            404 -> if (url.endsWith("/chat/completions")) throw MissingModel() else error("Сервис Сбера недоступен.")
            429 -> error("Слишком много запросов. Подождите минуту.")
            else -> error("Ошибка GigaChat ($code). Попробуйте позже.")
        }
    }

    internal fun questions(content: String): List<QuizQuestion> {
        val raw = content.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val elements = runCatching { json.parseToJsonElement(raw) }.getOrNull()
        val items = when (elements) {
            is JsonArray -> elements.toList()
            is JsonObject -> ((elements["questions"] ?: elements["quiz"]) as? JsonArray)?.toList() ?: listOf(elements)
            else -> Regex("""\{[^{}]*}""").findAll(raw).mapNotNull {
                runCatching { json.parseToJsonElement(it.value) }.getOrNull()
            }.toList()
        }
        return items.mapNotNull { item ->
            runCatching {
                val fields = item.jsonObject
                val options = (fields["answers"] ?: fields.getValue("options")).jsonArray
                val key = (fields["correct"] ?: fields.getValue("correct_answer")).jsonPrimitive
                val index = if (key.isString) options.indexOf(key) else key.int
                val normalized = JsonObject(fields + mapOf("answers" to options, "correct" to JsonPrimitive(index)))
                json.decodeFromJsonElement<QuestionDto>(normalized).domain()
            }.getOrNull()
        }
    }

    private suspend fun directQuiz(store: KeyStorePort, input: String, topic: String, count: Int): Quiz {
        val key = input.trim().removePrefix("Basic ").ifBlank { store.read() }
        check(key.matches(Regex("[A-Za-z0-9+/]+=*"))) { "Вставьте ключ авторизации целиком." }
        val token = json.decodeFromString<TokenDto>(request(oauth, "Basic $key", "scope=GIGACHAT_API_PERS")).accessToken
        currentCoroutineContext().ensureActive()
        if (input.isNotBlank()) store.save(key)
        val auth = "Bearer $token"
        val models = json.decodeFromString<ModelsDto>(request("$api/models", auth)).data.map { it.id }
            .filter { it.startsWith("GigaChat", true) && !Regex("embed|vision|image|audio", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            .sortedBy {
                when {
                    it.contains("lite", true) -> 0
                    it == "GigaChat-2" || it == "GigaChat-3" -> 1
                    it.contains("pro", true) -> 2
                    else -> 3
                }
            }
        val instructions = """
            Составляй викторины на русском языке. Возвращай только JSON-массив.
            У каждого вопроса четыре разных ответа, один правильный. correct — индекс от 0 до 3.
            Пример элемента: {"question":"Сколько минут в часе?","answers":["30","60","45","90"],
            "correct":1,"explanation":"Час равен 60 минутам.","fact":"В сутках 24 часа."}
        """.trimIndent()
        val found = linkedMapOf<String, QuizQuestion>()
        for (model in models.take(3)) {
            for (attempt in 0..count / 5) {
                currentCoroutineContext().ensureActive()
                val prompt = "Создай ровно ${minOf(5, count - found.size)} разных вопросов. Тема: $topic. " +
                    "Верни JSON-массив. Исключи вопросы: ${json.encodeToString(found.keys.toList())}"
                val messages = listOf(MessageDto("system", instructions), MessageDto("user", prompt))
                val body = json.encodeToString(ChatRequest(model, 3000, messages))
                val response = try {
                    request("$api/chat/completions", auth, body.toString())
                } catch (_: MissingModel) {
                    break
                }
                val content = json.decodeFromString<ChatResponse>(response).choices.first().message.content
                for (question in questions(content)) {
                    found[question.question] = question
                    if (found.size == count) return Quiz(topic, found.values.toList())
                }
            }
        }
        error("Не удалось собрать все вопросы. Уточните тему и попробуйте ещё раз.")
    }

}
