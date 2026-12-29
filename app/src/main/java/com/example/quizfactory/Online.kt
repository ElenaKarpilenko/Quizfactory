package com.example.quizfactory

import android.content.pm.ApplicationInfo
import android.util.AtomicFile
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.UUID

private suspend fun request(endpoint: String, data: JSONObject) = withContext(Dispatchers.IO) {
    val http = URL("$endpoint/play").openConnection() as HttpURLConnection
    try {
        http.instanceFollowRedirects = false
        http.connectTimeout = 6000
        http.readTimeout = 8000
        http.requestMethod = "POST"
        http.setRequestProperty("Content-Type", "application/json")
        http.doOutput = true
        http.outputStream.use { it.write(data.toString().toByteArray()) }
        val stream = if (http.responseCode == 200) http.inputStream else http.errorStream ?: error("HTTP")
        JSONObject(stream.bufferedReader().use { it.readText() })
    } finally {
        http.disconnect()
    }
}

private fun readGames(items: JSONArray): List<JSONObject> = List(items.length()) {
    items.getJSONObject(it).apply {
        for (key in listOf("title","mode","level","time","category")) getString(key)
        LocalDate.parse(getString("day"))
        require(getInt("total") in 1..1000 && getInt("score") in 0..getInt("total"))
    }
}

@Composable
internal fun OnlineScreen(player: String, name: String, history: List<JSONObject>,
                          home: () -> Unit, restore: (List<JSONObject>) -> Unit) {
    val context = LocalContext.current
    val debug = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    val endpoint = context.getString(R.string.quiz_server).trimEnd('/').ifEmpty {
        if (debug) "http://127.0.0.1:18766" else ""
    }
    val identity = remember(player) {
        val key = UUID.nameUUIDFromBytes("$endpoint/$player".toByteArray())
        AtomicFile(File(context.noBackupFilesDir, "online-$key"))
    }
    fun save(value: String) {
        val stream = identity.startWrite()
        try {
            stream.write(value.toByteArray())
            identity.finishWrite(stream)
        } catch (e: Exception) {
            identity.failWrite(stream)
            throw e
        }
    }
    var token by remember(player) {
        mutableStateOf(if (identity.baseFile.exists()) String(identity.readFully())
            else UUID.randomUUID().toString().also { save(it) })
    }
    var code by rememberSaveable { mutableStateOf("") }
    var recovery by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var room by remember { mutableStateOf<JSONObject?>(null) }
    var ranking by remember { mutableStateOf<JSONArray?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun send(action: String, choice: Int = -1) {
        if (busy) return
        busy = true
        message = ""
        val key = if (action == "restore") recovery.trim() else token
        val data = JSONObject().put("action", action).put("name", name).put("code", code)
            .put("token", key).put("index", room?.optInt("index")).put("choice", choice)
        if (action == "backup") data.put("history", JSONArray(history))
        scope.launch {
            try {
                val result = request(endpoint, data)
                when {
                    result.has("error") -> message = result.getString("error")
                    action == "rank" -> ranking = result.getJSONArray("ranking")
                    action == "backup" -> message = result.getString("message")
                    action == "restore" -> {
                        val games = readGames(result.getJSONArray("history"))
                        save(key)
                        token = key
                        recovery = ""
                        restore(games)
                        message = "Восстановлено игр: ${games.size}"
                    }
                    else -> {
                        code = result.getString("code")
                        room = result
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = "Нет ответа от сервера. Проверьте подключение и повторите."
            } finally { busy = false }
        }
    }
    val current = room
    val table = ranking
    val back: () -> Unit = {
        if (current == null && table == null) home()
        else if (!busy) { room = null; ranking = null; message = "" }
    }
    BackHandler(onBack = back)
    LaunchedEffect(current, busy, message) {
        if (current != null && !busy && message.isEmpty() && current.getInt("index") < 5
            && !current.has("question")) {
            delay(2200)
            send("poll")
        }
    }
    Panel("Онлайн с друзьями", "$name · Без регистрации", back) {
        @Composable fun label(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurface)
        if (busy) LinearProgressIndicator()
        if (message.isNotEmpty()) label(message)
        when {
            endpoint.isBlank() -> label("Сервер ещё не подключён")
            current != null -> {
                val index = current.getInt("index")
                val players = current.getJSONArray("players")
                label(if (index == 5) "Итоги игры" else "Код комнаты  $code")
                repeat(players.length()) { label(players.getString(it)) }
                when {
                    message.isNotEmpty() -> Tile("Обновить") { send("poll") }
                    index == 5 -> Tile("Общий рейтинг") { room = null; send("rank") }
                    !current.getBoolean("started") -> {
                        label("Передайте код друзьям. Для старта нужны 2–6 игроков.")
                        if (current.getBoolean("host") && players.length() >= 2)
                            MainButton("Начать игру") { send("start") }
                    }
                    current.has("question") -> {
                        label("Вопрос ${index + 1} из 5")
                        label(current.getString("question"))
                        val options = current.getJSONArray("options")
                        repeat(options.length()) { i -> Tile(options.getString(i)) { send("answer", i) } }
                    }
                    else -> label("Ждём ответов остальных игроков…")
                }
            }
            table != null -> {
                label("Общий рейтинг · 10 баллов за верный ответ в завершённой сетевой игре")
                if (table.length() == 0) label("Завершите первую игру с друзьями")
                repeat(table.length()) { Tile(table.getString(it)) }
            }
            else -> {
                if (endpoint.startsWith("http://")) label("Тестовый сервер на Mac · требуется USB")
                label("Друзья увидят ваше имя в комнате и общем рейтинге.")
                MainButton("Создать комнату") { send("create") }
                OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) },
                    label = { Text("Код комнаты · 6 цифр") }, singleLine = true)
                if (code.length == 6) Tile("Войти по коду") { send("join") }
                Tile("Общий рейтинг") { send("rank") }
                label("Копия прогресса · история, награды и серии. Викторины остаются на телефоне.")
                if (history.isNotEmpty()) Tile("Сохранить историю на сервере") { send("backup") }
                Tile(if (reveal) "Скрыть код" else "Показать личный код восстановления") { reveal = !reveal }
                if (reveal) {
                    label("Храните отдельно. Любой с этим кодом получит доступ к прогрессу.")
                    SelectionContainer { label(token) }
                }
                if (history.isEmpty()) {
                    OutlinedTextField(recovery, { recovery = it.trim() },
                        label = { Text("Личный код со старого телефона") })
                    if (recovery.length == 36) Tile("Восстановить историю и сетевой профиль") { send("restore") }
                } else label("Для восстановления создайте пустой профиль в личном кабинете.")
            }
        }
    }
}
