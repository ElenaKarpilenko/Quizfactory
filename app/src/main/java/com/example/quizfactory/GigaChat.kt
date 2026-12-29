package com.example.quizfactory

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.net.URL
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

internal class GigaKey(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "gigachat.key"))
    private val alias = "quizfactory.gigachat"
    val saved get() = file.baseFile.exists()

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        generator.init(KeyGenParameterSpec.Builder(alias, purposes)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    fun save(key: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        val bytes = cipher.iv + cipher.doFinal(key.toByteArray())
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun read(): String {
        val bytes = file.readFully()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, bytes, 0, 12))
        return String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    }

    fun delete() = file.delete()
}

private const val api = "https://api.giga.chat/v1"
private const val oauth = "https://ngw.devices.sberbank.ru:9443/api/v2/oauth"
private class MissingModel : Exception()

private fun request(url: String, authorization: String, body: String? = null): JSONObject {
    val connection = URL(url).openConnection() as HttpsURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 15000
        connection.readTimeout = 100000
        connection.setRequestProperty("Authorization", authorization)
        connection.setRequestProperty("Accept", "application/json")
        if (body != null) {
            connection.doOutput = true
            connection.requestMethod = "POST"
            val type = if (url == oauth) {
                connection.setRequestProperty("RqUID", UUID.randomUUID().toString())
                "application/x-www-form-urlencoded"
            } else "application/json"
            connection.setRequestProperty("Content-Type", type)
            connection.outputStream.use { it.write(body.toByteArray()) }
        }
        when (val code = connection.responseCode) {
            200 -> return connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            400, 401, 403 -> error(if (url == oauth) "Проверьте ключ авторизации Сбера." else "GigaChat отклонил запрос ($code).")
            404 -> if (url.endsWith("/chat/completions")) throw MissingModel() else error("Сервис Сбера недоступен.")
            429 -> error("Слишком много запросов. Подождите минуту.")
            else -> error("Ошибка GigaChat ($code). Попробуйте позже.")
        }
    } finally {
        connection.disconnect()
    }
}

private fun questions(content: String): List<JSONObject> {
    val result = mutableListOf<JSONObject>()
    var start = content.indexOfAny(charArrayOf('[', '{'))
    while (start >= 0) {
        val parsed = try {
            JSONTokener(content.substring(start)).nextValue()
        } catch (_: org.json.JSONException) {
            null
        }
        val array = when (parsed) {
            is JSONArray -> parsed
            is JSONObject -> parsed.optJSONArray("questions") ?: parsed.optJSONArray("quiz")
            else -> null
        }
        val items = if (array != null) List(array.length()) { array.optJSONObject(it) }
                    else listOfNotNull(parsed as? JSONObject)
        for (item in items.filterNotNull()) {
            val options = item.optJSONArray("answers") ?: item.optJSONArray("options") ?: continue
            if (options.length() != 4) continue
            val correct = item.opt("correct") ?: item.opt("correct_answer")
            val index = when (correct) {
                is Int -> correct
                is String -> (0..3).firstOrNull { options.optString(it) == correct } ?: -1
                else -> -1
            }
            if (index !in 0..3) continue
            result.add(item.put("answers", options).put("correct", index))
        }
        if (array != null) break
        start = content.indexOf('{', start + 1)
    }
    return result
}

internal suspend fun directQuiz(store: GigaKey, input: String, topic: String, count: Int): Quiz {
    val key = input.trim().removePrefix("Basic ").ifBlank { store.read() }
    check(key.matches(Regex("[A-Za-z0-9+/]+=*"))) { "Вставьте ключ авторизации целиком." }
    val token = request(oauth, "Basic $key", "scope=GIGACHAT_API_PERS").getString("access_token")
    currentCoroutineContext().ensureActive()
    if (input.isNotBlank()) store.save(key)
    val auth = "Bearer $token"
    val data = request("$api/models", auth).getJSONArray("data")
    val models = List(data.length()) { data.getJSONObject(it).getString("id") }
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
                "Верни JSON-массив. Исключи вопросы: ${JSONArray(found.keys)}"
            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", instructions))
                .put(JSONObject().put("role", "user").put("content", prompt))
            val body = JSONObject().put("model", model).put("max_tokens", 3000).put("messages", messages)
            val response = try {
                request("$api/chat/completions", auth, body.toString())
            } catch (_: MissingModel) {
                break
            }
            val content = response.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").optString("content")
            for (item in questions(content)) {
                val question = try {
                    decodeQuestion(item)
                } catch (_: IllegalArgumentException) {
                    continue
                } catch (_: org.json.JSONException) {
                    continue
                }
                found[question.question] = question
                if (found.size == count) return Quiz(topic, found.values.toList())
            }
        }
    }
    error("Не удалось собрать все вопросы. Уточните тему и попробуйте ещё раз.")
}
