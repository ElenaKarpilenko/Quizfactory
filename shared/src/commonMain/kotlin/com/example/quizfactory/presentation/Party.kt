package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.drawText

@Composable
internal fun WheelScreen(back: () -> Unit, select: (QuizCategory) -> Unit) {
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var winner by remember { mutableStateOf<QuizCategory?>(null) }
    val sector = 360f / categories.size
    val shades = listOf(Lavender, Color(0xFF81E3D7), Color(0xFFFFB895), Neon)
    Panel("Колесо удачи", "Случайная тема из ${categories.size} категорий", back) {
        Text("▼", color = Lilac, fontSize = 30.sp)
        Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2
                rotate(rotation.value) {
                    categories.forEachIndexed { index, category ->
                        val angle = sector * index
                        drawArc(shades[index % shades.size], angle - 90f - sector / 2, sector - .6f, true)
                        rotate(angle) {
                            val label = measurer.measure(category.emoji, style = androidx.compose.ui.text.TextStyle(fontSize = (radius * .135f).toSp()))
                            drawText(label, topLeft = Offset(center.x - label.size.width / 2, center.y - radius * .85f))
                        }
                    }
                }
            }
            Box(Modifier.fillMaxSize(.39f).background(Ink, CircleShape), Alignment.Center) {
                Robot(Modifier.fillMaxSize(.86f))
            }
        }
        Spacer(Modifier.height(18.dp))
        winner?.let { category ->
            Text("${category.emoji}  ${category.name}", color = Foreground, fontWeight = FontWeight.Bold,
                fontSize = 24.sp, modifier = Modifier.padding(bottom = 14.dp))
            MainButton("Играть") { select(category) }
        }
        Button(enabled = !spinning, modifier = Modifier.padding(top = 8.dp), onClick = {
            spinning = true
            winner = null
            val index = categories.indices.random()
            scope.launch {
                val finish = (360f - index * sector) % 360f
                rotation.animateTo(1080f + finish, tween(2400, easing = FastOutSlowInEasing))
                rotation.snapTo(finish)
                winner = categories[index]
                spinning = false
            }
        }) { Text(if (spinning) "Выбираем тему…" else if (winner == null) "Крутить колесо" else "Крутить ещё раз") }
    }
}

@Composable
internal fun PartyScreen(player: String, duel: Boolean, feedback: (Boolean) -> Unit, home: () -> Unit) {
    val title = if (duel) "Дуэль" else "Вечеринка"
    val gameMode = QuizMode(title, "", "", if (duel) 10 else 0)
    var state by remember { mutableStateOf(PartyState()) }
    val (questions, scores, turn, answer, ready, deadline, seconds) = state
    fun dispatch(event: PartyIntent) { state = reduceParty(state, event, duel) }
    var names by rememberSaveable { mutableStateOf(List(6) { if (it == 0) player else "Игрок ${it + 1}" }) }
    var count by rememberSaveable { mutableIntStateOf(2) }
    var rounds by rememberSaveable { mutableIntStateOf(3) }
    var confirmExit by remember { mutableStateOf(false) }
    val players = names.take(count).map { it.trim() }
    val playing = turn < questions.size
    val current = turn % count
    val round = turn / count + 1
    fun start() {
        val items = questionBank.values.flatten().shuffled().take(count * rounds).map { it.forLevel(4) }
        dispatch(PartyIntent.Start(items, count))
    }
    BackHandler { if (playing) confirmExit = true else home() }
    if (confirmExit) {
        ConfirmRemoval("Завершить игру?", "Счёт этой партии будет потерян.", "Выйти",
            { confirmExit = false }, home)
    }
    key(turn, ready) {
        when {
            questions.isEmpty() -> Panel(title,
                if (duel) "Два игрока на одном телефоне · 10 секунд на ответ" else "От 2 до 6 друзей на одном телефоне", home) {
                if (!duel) {
                    Text("Сколько игроков?", color = Foreground, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (n in 2..6) {
                            FilterChip(count == n, { count = n }, label = { Text("$n") })
                        }
                    }
                }
                repeat(count) { i ->
                    OutlinedTextField(names[i], { value ->
                        if (value.length <= 24) names = names.toMutableList().apply { set(i, value) }
                    }, Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        label = { Text("Имя игрока ${i + 1}") }, singleLine = true)
                }
                val unique = players.map { it.lowercase() }.distinct().size == count
                val valid = unique && players.none { it.isBlank() }
                if (!valid) Text("Введите разные имена для всех игроков", color = Red)
                Text("Вопросов каждому", Modifier.padding(top = 16.dp), color = Foreground, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(1, 3, 5).forEach { n ->
                        FilterChip(rounds == n, { rounds = n }, label = { Text("$n") })
                    }
                }
                Text(if (duel) "Таймер начинается после открытия вопроса. Верный ответ приносит от 1 до 10 очков по числу оставшихся секунд."
                    else "Отвечайте по очереди на вопросы из разных тем. За верный ответ — 1 очко. Счёт только для этой партии.",
                    color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
                Button(onClick = { start() }, enabled = valid,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp)) {
                    Text(if (duel) "Начать дуэль" else "Начать вечеринку")
                }
            }
            !playing -> AppBackground {
                val ranking = players.indices.sortedByDescending { scores[it] }
                val winners = ranking.takeWhile { scores[it] == scores[ranking.first()] }
                Mark(Symbol.Trophy, Lime, 64)
                Text(if (winners.size > 1) "Ничья!" else "Победитель", color = Foreground,
                    fontWeight = FontWeight.Bold, fontSize = 26.sp)
                Text(winners.joinToString(", ") { players[it] }, color = Lilac, fontSize = 20.sp)
                Spacer(Modifier.height(18.dp))
                ranking.forEach { i ->
                    val place = 1 + ranking.count { scores[it] > scores[i] }
                    Tile("$place.  ${players[i]}    ·    ${scores[i]} из ${if (duel) rounds * 10 else rounds}")
                }
                Spacer(Modifier.height(16.dp))
                MainButton("Сыграть ещё раз") { start() }
                TextButton(onClick = { dispatch(PartyIntent.Reset) }) { Text("Изменить состав и раунды") }
                TextButton(onClick = home) { Text("На главный экран") }
            }
            !ready -> AppBackground {
                Spacer(Modifier.height(42.dp))
                Robot(Modifier.size(160.dp))
                Text("Раунд $round из $rounds", color = Cyan)
                Text("Передайте телефон", color = Foreground, fontSize = 22.sp)
                Text(players[current], color = Lilac, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(28.dp))
                MainButton("Показать вопрос") {
                    dispatch(PartyIntent.Reveal(monotonicMillis()))
                }
                TextButton(onClick = { confirmExit = true }) { Text("Выйти из игры") }
            }
            else -> {
                val question = questions[turn]
                fun submit(choice: Int) {
                    if (state.answer != -1 || state.turn != turn || !state.ready) return
                    dispatch(PartyIntent.Answer(turn, choice, monotonicMillis()))
                    feedback(state.answer == question.correct)
                }
                LaunchedEffect(turn, answer) {
                    while (duel && answer == -1) {
                        val remaining = deadline - monotonicMillis()
                        if (remaining <= 0) {
                            submit(-2)
                            break
                        }
                        dispatch(PartyIntent.Tick(monotonicMillis()))
                        delay((remaining - 1) % 1000 + 1)
                    }
                }
                QuizGameScreen(players[current], gameMode, question,
                    round, rounds, scores[current], seconds, answer, answer != -1, false,
                    onAnswer = ::submit,
                    onNext = { dispatch(PartyIntent.Next(turn)) },
                    nextLabel = if (turn == questions.lastIndex) "Показать результаты" else "Передать телефон")
            }
        }
    }
}
