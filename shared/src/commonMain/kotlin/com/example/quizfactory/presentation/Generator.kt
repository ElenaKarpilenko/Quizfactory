package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AiForm(create: (Quiz) -> Unit) {
    var topic by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(5) }
    var busy by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val store = LocalAi.current
    val debug = store.canUseProxy
    val emulator = !store.defaultDirect
    var direct by remember { mutableStateOf(!debug || !emulator || store.saved) }
    var saved by remember { mutableStateOf(store.saved) }
    var input by remember { mutableStateOf("") }
    if (debug && store.directAvailable && !busy) {
        Tile(if (direct) "Интернет · переключить на Mac" else "Через Mac · переключить на интернет") {
            direct = !direct
            warning = ""
        }
    }
    if (direct) {
        Text("Тема отправится напрямую в Сбер. Один ключ для всех профилей телефона.", color = Muted)
        if (saved) {
            TextButton(enabled = !busy, onClick = {
                store.delete()
                saved = false
                input = ""
                warning = ""
            }) { Text("Удалить сохранённый ключ") }
        } else {
            OutlinedTextField(input, { input = it.take(1024) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Ключ авторизации GigaChat") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
            Text("После проверки ключ сохранится на телефоне в зашифрованном виде.", color = Cyan)
        }
    }
    OutlinedTextField(topic, { topic = it.take(80) }, enabled = !busy,
        modifier = Modifier.fillMaxWidth(), label = { Text("Тема и возраст") },
        placeholder = { Text("Динозавры для детей 8 лет") })
    Text("Количество вопросов", color = Cyan, modifier = Modifier.padding(top = 16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(5, 10, 15, 20).forEach { size ->
            FilterChip(count == size, { count = size }, label = { Text("$size") }, enabled = !busy)
        }
    }
    if (!direct) Text("Тема отправится в GigaChat через ваш Mac.", color = Muted)
    Spacer(Modifier.height(16.dp))
    if (busy) {
        CircularProgressIndicator()
        Text("GigaChat готовит вопросы…", color = Foreground)
    } else {
        Button(enabled = topic.isNotBlank() && (!direct || saved || input.isNotBlank()), onClick = {
            busy = true
            warning = ""
            scope.launch {
                try {
                    val quiz = if (direct) withContext(Dispatchers.IO) {
                        store.generate(input, topic.trim(), count, true)
                    } else store.generate("", topic.trim(), count, false)
                    create(quiz)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: io.ktor.utils.io.errors.IOException) {
                    warning = if (direct) "Проверьте интернет и доступ к Сберу. Если включён VPN, попробуйте без него."
                    else "Проверьте, что на Mac открыт «Запустить GigaChat.command» и эмулятор подключён."
                } catch (e: KeyFailure) {
                    warning = "Не удалось открыть ключ. Удалите его и введите снова."
                } catch (e: IllegalStateException) {
                    warning = e.message.orEmpty()
                } catch (e: Exception) {
                    warning = "Ошибка в вопросах. Попробуйте создать викторину ещё раз."
                } finally {
                    saved = store.saved
                    if (saved) input = ""
                    busy = false
                }
            }
        }) { Text("Создать с GigaChat") }
    }
    if (warning.isNotEmpty()) Tile(warning)
}

@Composable
internal fun Generator(back: () -> Unit, create: (Quiz) -> Unit) {
    val platform = LocalPlatform.current
    var ai by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(questionBank.keys.toSet()) }
    var count by remember { mutableIntStateOf(5) }
    var title by remember { mutableStateOf("") }
    var manual by remember { mutableStateOf(false) }
    var questions by remember { mutableStateOf(emptyList<QuizQuestion>()) }
    var fields by remember { mutableStateOf(List(6) { "" }) }
    Panel("Генератор викторин", if (ai) "GigaChat" else "Смешайте категории или добавьте свои вопросы", back) {
        if (!ai) {
            Shortcut(Symbol.Magic, "Создать с GigaChat", Lilac) { ai = true }
        }
        if (ai) {
            AiForm(create)
            return@Panel
        }
        Tile(if (manual) "Перейти к подбору из категорий" else "✎ Написать свои вопросы") { manual = !manual }
        OutlinedTextField(title, { title = it.take(80) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("Название викторины") }, singleLine = true)
        val pool = selected.flatMap { questionBank.getValue(it) }
        if (manual) {
            val labels = listOf("Вопрос", "Правильный ответ", "Другой ответ 1", "Другой ответ 2", "Другой ответ 3", "Пояснение (необязательно)")
            labels.forEachIndexed { i, label ->
                OutlinedTextField(fields[i], { value ->
                    fields = fields.toMutableList().apply { set(i, value.take(if (i in 1..4) 200 else 500)) }
                }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), label = { Text(label) })
            }
            val answers = fields.subList(1, 5).map { it.trim() }
            val valid = fields[0].isNotBlank() && answers.all { it.isNotBlank() } && answers.distinct().size == 4
            Button(enabled = valid && questions.size < 50, onClick = {
                questions = questions + QuizQuestion(fields[0].trim(), answers, 0, fields[5])
                fields = List(6) { "" }
            }) { Text("Добавить вопрос · ${questions.size}/50") }
            if (questions.isNotEmpty()) Tile("Удалить последний вопрос") { questions = questions.dropLast(1) }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Темы · ${selected.size} из ${categories.size}", Modifier.weight(1f), color = Foreground)
                TextButton(onClick = {
                    selected = if (selected.isEmpty()) questionBank.keys else emptySet()
                }) { Text(if (selected.isEmpty()) "Выбрать все" else "Снять выбор") }
            }
            categories.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth()) {
                    pair.forEach { category ->
                        val name = category.name
                        val active = name in selected
                        FilterChip(selected = active, onClick = {
                            selected = if (active) selected - name else selected + name
                        }, label = { Text(name) }, modifier = Modifier.weight(1f).padding(2.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Количество вопросов · ${count.coerceAtMost(pool.size)}", color = Cyan)
            Row {
                listOf(5, 10, 15, 20).forEach { number ->
                    FilterChip(count.coerceAtMost(pool.size) == number, { count = number },
                        label = { Text("$number") }, enabled = number <= pool.size)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        MainButton("Создать викторину") {
            val items = if (manual) questions else pool.shuffled().take(count)
            if (items.isEmpty() || (manual && fields.any { it.isNotBlank() })) {
                platform.message(if (manual) "Сначала добавьте вопрос" else "Выберите категорию")
            } else {
                create(Quiz(title.trim().ifEmpty { if (manual) "Моя викторина" else "Микс категорий" }, items))
            }
        }
    }
}
