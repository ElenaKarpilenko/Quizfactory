package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun currentDay(): LocalDate {
    var today by remember { mutableStateOf(todayLocal()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            today = todayLocal()
        }
    }
    return today
}

internal const val winThreshold = 70

internal data class Accuracy(val correct: Int, val total: Int) {
    val rate get() = if (total == 0) 0.0 else correct.toDouble() / total
    val label get() = if (total == 0) "—" else "${(rate * 100).roundToInt()}%"
}

internal fun List<Game>.accuracy() = Accuracy(sumOf { it.score }, sumOf { it.total })

@Composable
internal fun StatLine(label: String, value: String, tint: Color = Cyan) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp), color = Foreground, fontSize = 15.sp)
        Text(value, color = tint, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun StatGroup(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).background(CardColor, RoundedCornerShape(22.dp))
        .padding(16.dp)) {
        Text(label, color = Foreground, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
internal fun PlayerStatistics(name: String, history: List<Game>, back: () -> Unit) {
    val today = currentDay()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val byDay = history.groupingBy { it.day }.eachCount()
    val counts = days.map { byDay[it.toString()] ?: 0 }
    val peak = counts.maxOrNull()!!.coerceAtLeast(1)
    val wins = history.count { it.score * 100 >= winThreshold * it.total }
    val best = history.maxWithOrNull(compareBy<Game>(
        { it.score.toDouble() / it.total }, { it.total }
    ))
    // Older games stored the title only. Match those against the built-in catalog.
    val top = history.groupBy { (it.category ?: it.title) }
        .filterKeys { it in questionBank }.mapValues { it.value.accuracy() }
        .entries.sortedWith(compareByDescending<Map.Entry<String, Accuracy>> { it.value.rate }
            .thenByDescending { it.value.total }).take(3)

    Panel("Моя статистика", name, back) {
        StatGroup("Игр за 7 дней · ${counts.sum()}") {
            Text("${days.first().shortDate()} – ${today.shortDate()}", color = Muted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { index, date ->
                    val tint = if (date == today) Cyan else Lilac
                    val count = counts[index]
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(count.toString(), color = if (count > 0) tint else Muted, fontSize = 13.sp)
                        Spacer(Modifier.padding(vertical = 6.dp).width(18.dp)
                            .height(if (count == 0) 3.dp else (6f + 62f * count / peak).dp)
                            .background(if (count == 0) Line else tint, CircleShape))
                        Text(listOf("пн","вт","ср","чт","пт","сб","вс")[date.dayOfWeek.ordinal],
                            color = if (date == today) Cyan else Muted, fontSize = 13.sp)
                    }
                }
            }
        }
        if (history.isEmpty()) {
            Tile("Заверши первую викторину, чтобы увидеть рекорды и процент побед.")
            return@Panel
        }
        StatGroup("За всё время") {
            StatLine("Победы", "${Accuracy(wins, history.size).label}  ·  $wins из ${history.size}")
            Text("Победа — от $winThreshold% верных ответов за игру.", color = Muted, fontSize = 13.sp)
            StatLine("Точность ответов", history.accuracy().label)
            StatLine("Игр без ошибок", history.count { it.score == it.total }.toString())
        }
        StatGroup("Лучшие категории") {
            if (top.isEmpty()) Text("Сыграй в одну из встроенных категорий.", color = Muted)
            top.forEach { (title, result) ->
                StatLine(title, "${result.correct} из ${result.total}  ·  ${result.label}", Lilac)
                Box(Modifier.fillMaxWidth().height(6.dp).background(Line, CircleShape)) {
                    Spacer(Modifier.fillMaxWidth(result.rate.toFloat()).fillMaxHeight().background(Lilac, CircleShape))
                }
            }
        }
        StatGroup("Личные рекорды") {
            best?.let { StatLine(it.title, "${it.score} из ${it.total}", Lime) }
            StatLine("Игр за один день", byDay.values.maxOrNull().toString(), Lime)
            StatLine("Дней игры подряд", history.series(today).best.toString(), Lime)
        }
    }
}

@Composable
internal fun ProfileStats(name: String, avatar: String, history: List<Game>, saved: Int, edit: () -> Unit, stats: () -> Unit) {
    val points = history.points()
    val progress = points % pointsPerLevel
    val accuracy = history.accuracy()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF7446D9), Color(0xFF4424A0)))).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).background(Lavender, CircleShape), Alignment.Center) {
                Text(avatar, fontSize = 38.sp)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(rank(points), color = Color.White, fontWeight = FontWeight.Medium)
                Text("Уровень ${points / pointsPerLevel + 1}  ·  $points баллов", color = Neon, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).background(Color.White.copy(.22f), CircleShape)) {
            Spacer(Modifier.fillMaxWidth(progress.toFloat() / pointsPerLevel).fillMaxHeight().background(Neon, CircleShape))
        }
        Text("Прогресс уровня  ·  $progress из $pointsPerLevel баллов",
            Modifier.padding(top = 8.dp), color = Color.White, fontSize = 13.sp)
        TextButton(onClick = edit, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Изменить имя и аватар", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Игр" to history.size.toString(), "Точность" to accuracy.label, "Сохранено" to saved.toString()).forEach { (title, value) ->
            Column(Modifier.weight(1f).background(CardColor, RoundedCornerShape(18.dp)).padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(title, color = Muted, fontSize = 13.sp)
            }
        }
    }
    Shortcut(Symbol.Chart, "Подробная статистика", Cyan, stats)
    val rewards = history.badges()
    Text("Награды  ·  ${rewards.count { it.earned }} из ${rewards.size}",
        Modifier.fillMaxWidth().padding(vertical = 14.dp), fontWeight = FontWeight.Bold, color = Foreground, fontSize = 19.sp)
    AwardList(rewards)
}

@Composable
internal fun AwardList(rewards: List<Reward>) {
    rewards.forEach { reward ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val tint = if (!reward.earned) Muted else if (reward.cup) Peach else Lime
            Box(Modifier.size(42.dp).background(tint.copy(.12f), CircleShape), Alignment.Center) {
                Mark(if (reward.cup) Symbol.Trophy else Symbol.Medal, tint)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(reward.title.substringBefore(" •"), color = Foreground, fontWeight = FontWeight.Bold)
                Text(reward.title.substringAfter("• "), color = Muted, fontSize = 13.sp, lineHeight = 17.sp)
            }
            Text(if (reward.earned) "✓ +${reward.bonus}" else "+${reward.bonus}", color = tint)
        }
    }
}

@Composable
internal fun Setting(label: String, hint: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(20.dp))
        .background(CardColor).toggleable(checked, role = Role.Switch, onValueChange = change)
        .padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 14.dp)) {
            Text(label, color = Foreground, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(hint, color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
