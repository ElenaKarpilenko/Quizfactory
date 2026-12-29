package com.example.quizfactory.presentation

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.quizfactory.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal data class OnlineState(
    val room: Room? = null,
    val ranking: List<String>? = null,
    val message: String = "",
    val busy: Boolean = false,
    val code: String = ""
)

internal sealed interface OnlineIntent {
    data class Code(val value: String) : OnlineIntent
    data object Request : OnlineIntent
    data object Back : OnlineIntent
    data class Response(val value: Outcome) : OnlineIntent
}

internal fun reduceOnline(s: OnlineState, intent: OnlineIntent): OnlineState = when (intent) {
    OnlineIntent.Request -> s.copy(busy = true, message = "")
    OnlineIntent.Back -> OnlineState(code = s.code)
    is OnlineIntent.Code -> s.copy(code = intent.value.filter(Char::isDigit).take(6))
    is OnlineIntent.Response -> when (val result = intent.value) {
        is Outcome.Joined -> OnlineState(room = result.room, code = result.room.code)
        is Outcome.Ranking -> OnlineState(ranking = result.rows, code = s.code)
        is Outcome.Restored -> s.copy(busy = false, message = "Восстановлено игр: ${result.games.size}")
        is Outcome.Notice -> s.copy(busy = false, message = result.message)
    }
}

internal class OnlineComponent(private val child: ScreenComponent, private val root: RootComponent) {
    private val player = root.state.value.user.active
    private val model = MutableStateFlow(OnlineState())
    val state = model.asStateFlow()
    var token by mutableStateOf(root.platform.token(player.id))
        private set
    fun accept(event: OnlineIntent) { model.value = reduceOnline(model.value, event) }
    fun request(action: String, recovery: String, choice: Int) {
        val old = state.value
        if (old.busy) return
        accept(OnlineIntent.Request)
        child.scope.launch {
            val result = try {
                val key = if (action == "restore") recovery.trim() else token
                val response = root.online.play(action, key, player.name, old.code, old.room?.index,
                    choice, root.state.value.history)
                if (response is Outcome.Restored) {
                    root.platform.saveToken(player.id, key)
                    token = key
                    root.send(AppIntent.Restore(response.games))
                }
                response
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Outcome.Notice("Нет ответа от сервера. Проверьте подключение и повторите.")
            }
            accept(OnlineIntent.Response(result))
        }
    }
}

@Composable
internal fun OnlineScreen(child: ScreenComponent, root: RootComponent, app: AppState, home: () -> Unit) {
    val component = remember(child) { OnlineComponent(child, root) }
    val state by component.state.collectAsState()
    val (current, table, message, busy, code) = state
    val token = component.token
    val endpoint = root.platform.endpoint
    val name = app.user.active.name
    val history = app.history
    var recovery by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    fun send(action: String, choice: Int = -1) = component.request(action, recovery, choice)
    val back: () -> Unit = {
        if (current == null && table == null) home()
        else if (!busy) { component.accept(OnlineIntent.Back) }
    }
    BackHandler(onBack = back)
    LaunchedEffect(current, busy, message) {
        if (current != null && !busy && message.isEmpty() && current.index < 5
            && current.question == null) {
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
                val index = current.index
                val players = current.players
                label(if (index == 5) "Итоги игры" else "Код комнаты  $code")
                repeat(players.size) { label(players[it]) }
                when {
                    message.isNotEmpty() -> Tile("Обновить") { send("poll") }
                    index == 5 -> Tile("Общий рейтинг") { send("rank") }
                    !current.started -> {
                        label("Передайте код друзьям. Для старта нужны 2–6 игроков.")
                        if (current.host && players.size >= 2)
                            MainButton("Начать игру") { send("start") }
                    }
                    current.question != null -> {
                        label("Вопрос ${index + 1} из 5")
                        label(current.question)
                        val options = current.options
                        repeat(options.size) { i -> Tile(options[i]) { send("answer", i) } }
                    }
                    else -> label("Ждём ответов остальных игроков…")
                }
            }
            table != null -> {
                label("Общий рейтинг · 10 баллов за верный ответ в завершённой сетевой игре")
                if (table.size == 0) label("Завершите первую игру с друзьями")
                repeat(table.size) { Tile(table[it]) }
            }
            else -> {
                if (endpoint.startsWith("http://")) label("Тестовый сервер на Mac · требуется USB")
                label("Друзья увидят ваше имя в комнате и общем рейтинге.")
                MainButton("Создать комнату") { send("create") }
                OutlinedTextField(code, { component.accept(OnlineIntent.Code(it)) },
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
