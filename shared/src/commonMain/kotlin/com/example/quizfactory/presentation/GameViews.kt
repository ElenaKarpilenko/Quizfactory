package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppBackground(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 580.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Purple
        )
    ) {
        Text(
            text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
fun SectionTitle(
    title: String,
    subtitle: String
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = Foreground)
        Text(subtitle, fontSize = 15.sp, color = Muted)
    }
}

@Composable
fun CategoryScreen(onBack: () -> Unit, onSelect: (String) -> Unit) {
    Panel("Категории", "${categories.size} тем · ${questionBank.values.sumOf { it.size }} вопросов", onBack) {
        var query by remember { mutableStateOf("") }
        OutlinedTextField(query, { query = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            placeholder = { Text("Поиск по темам") },
            trailingIcon = {
                if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Сбросить") }
            })
        val matches = categories.filter {
            it.name.contains(query.trim(), ignoreCase = true) ||
                it.description.contains(query.trim(), ignoreCase = true)
        }
        if (matches.isEmpty()) Text("Темы не найдены. Попробуй другое слово.", color = Muted)

        val colors = listOf(Lilac, Cyan, Peach, Lime, if (isLight) Color(0xFF245A9C) else Color(0xFF9BBFFF), if (isLight) Color(0xFF9C2668) else Color(0xFFFFAFD8))
        matches.chunked(2).forEachIndexed { index, pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { column, category ->
                    val tint = colors[(index * 2 + column) % colors.size]
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(CardColor)
                        .clickable { onSelect(category.name) }.padding(16.dp)) {
                        Box(Modifier.size(54.dp).background(tint.copy(.16f), CircleShape), Alignment.Center) {
                            Text(category.emoji, fontSize = 28.sp)
                        }
                        Spacer(Modifier.height(15.dp))
                        Text(category.name, color = tint, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(category.description, color = Muted, minLines = 2, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ModeScreen(onBack: () -> Unit, onSelect: (QuizMode) -> Unit) {
    Panel("Режим игры", "Выбери подходящий темп", onBack) {
        modes.forEach { mode ->
            Tile("${mode.emoji}  ${mode.name}\n${mode.description}") { onSelect(mode) }
        }
    }
}

@Composable
fun QuizGameScreen(
    category: String,
    mode: QuizMode,
    question: QuizQuestion,
    questionNumber: Int,
    totalQuestions: Int,
    score: Int,
    secondsLeft: Int,
    selectedAnswer: Int,
    answered: Boolean,
    practice: Boolean,
    onAnswer: (Int) -> Unit,
    onNext: () -> Unit,
    nextLabel: String? = null
) {
    AppBackground {
        val lives = 3 - (questionNumber - 1 - score + if (answered) 1 else 0)
        if (mode == survival) {
            Text("❤️".repeat(lives.coerceIn(0, 3)) + "♡".repeat((3 - lives).coerceIn(0, 3)),
                fontSize = 25.sp, color = Red, modifier = Modifier.padding(bottom = 10.dp))
        }
        if (practice) Text("Работа над ошибками", Modifier.fillMaxWidth().padding(bottom = 10.dp), color = Cyan)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(category, Modifier.weight(1f), color = Foreground, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Mark(Symbol.Star, Lime, 20)
            Text("  $score", color = Lime, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 10.dp)) {
            Text("Вопрос $questionNumber из $totalQuestions", Modifier.weight(1f), color = Lilac)
            if (mode.timeLimit > 0) {
                Text("$secondsLeft сек.", color = if (secondsLeft <= 5) Red else Cyan, fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.fillMaxWidth().height(7.dp).background(Line, CircleShape)) {
            Spacer(Modifier.fillMaxWidth(questionNumber.toFloat() / totalQuestions).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(Lilac, Cyan)), CircleShape))
        }
        question.picture?.let { QuestionPicture(it) }
        Text(question.question, Modifier.fillMaxWidth().padding(vertical = 28.dp), color = Foreground,
            fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        question.answers.forEachIndexed { index, answer ->
            val accent = when {
                answered && index == question.correct -> Green
                answered && index == selectedAnswer -> Red
                else -> Lilac
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(18.dp))
                .background(if (accent == Lilac) CardColor else accent.copy(.16f))
                .clickable(enabled = !answered) { onAnswer(index) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(accent.copy(.18f), CircleShape), Alignment.Center) {
                    Text("АБВГ"[index].toString(), color = accent, fontWeight = FontWeight.Bold)
                }
                Text(answer, Modifier.weight(1f).padding(start = 14.dp), color = Foreground, fontSize = 17.sp)
                if (accent != Lilac) Text(if (accent == Green) "✓" else "×", color = accent, fontSize = 23.sp)
            }
        }

        if (answered) {
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                if (selectedAnswer == question.correct)
                    "✅ Правильно!"
                else
                    "❌ Правильный ответ: ${question.answers[question.correct]}",
                color = if (selectedAnswer == question.correct) Green else Red,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                question.explanation,
                color = Foreground,
                fontSize = 15.sp
            )

            if (mode.name == "Обучение" && question.fact.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "💡 Интересный факт: ${if (question.fact == defaultFact) categoryFacts[category] ?: question.fact else question.fact}",
                    color = Cyan,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            MainButton(
                text = nextLabel ?: if (questionNumber == totalQuestions || (mode == survival && lives <= 0))
                    "Завершить игру"
                else
                    "Следующий вопрос",
                onClick = onNext
            )
        }
    }
}

@Composable
fun ResultScreen(
    score: Int,
    total: Int,
    onAgain: () -> Unit,
    onHome: () -> Unit,
    gained: Int,
    announcements: List<String>,
    practice: Boolean,
    onReview: () -> Unit,
    actions: @Composable () -> Unit
) {
    AppBackground {
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(100.dp).background(Lime.copy(.12f), CircleShape), Alignment.Center) {
            Mark(Symbol.Trophy, Lime, 54)
        }
        Spacer(Modifier.height(18.dp))
        Text(if (practice) "Итоги тренировки" else "Игра завершена", color = Foreground, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Text("$score / $total", color = Lilac, fontSize = 48.sp, fontWeight = FontWeight.Black)
        if (practice) {
            Text("Исправлено ошибок — $score из $total", color = Green)
        } else {
            Text("+$gained баллов с наградами", color = Green)
            announcements.forEach { Tile(it) }
        }
        Spacer(Modifier.height(16.dp))

        val percentage = if (total > 0) score * 100 / total else 0

        Text(
            when {
                percentage == 100 -> "Невероятно! Все ответы правильные! 🌟"
                percentage >= winThreshold -> "Отличный результат! 👏"
                percentage >= 40 -> "Хорошая попытка! 💪"
                else -> "Продолжай тренироваться! 📚"
            },
            color = Foreground,
            fontSize = 17.sp
        )

        Spacer(Modifier.height(20.dp))
        if (score < total) {
            MainButton("Работа над ошибками · ${total - score}", onReview)
            Text("Без таймера и баллов. Результат игры сохранён.", color = Muted,
                fontSize = 13.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
        MainButton(
            text = if (practice) "Пройти всю викторину" else "Играть ещё раз",
            onClick = onAgain
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (!practice) actions()
        OutlinedButton(
            onClick = onHome,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("На главный экран", color = Foreground)
        }
    }
}
