package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ConfirmRemoval(title: String, description: String, confirm: String, cancel: () -> Unit, accept: () -> Unit) {
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(title) },
        text = { Text(description) },
        dismissButton = { TextButton(onClick = cancel) { Text("Отмена") } },
        confirmButton = { TextButton(onClick = accept) { Text(confirm, color = Red) } }
    )
}

@Composable
internal fun QuizEditor(original: Quiz, library: List<Quiz>, close: () -> Unit, save: (Quiz) -> Unit) {
    var title by remember { mutableStateOf(original.title) }
    val questions = remember { original.questions.toMutableStateList() }
    var index by remember { mutableIntStateOf(0) }
    var discard by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    val question = questions[index]
    val answers = question.answers.map { it.trim() }
    val invalid = when {
        question.question.isBlank() -> "Введите вопрос"
        answers.any { it.isBlank() } -> "Заполните все четыре ответа"
        answers.distinct().size != 4 -> "Ответы должны отличаться"
        else -> null
    }
    val draft = Quiz(title.trim(), questions.map { q ->
        q.copy(question = q.question.trim(), answers = q.answers.map { it.trim() })
    })
    val duplicate = draft != original && draft in library
    fun leave() {
        if (draft == original) close() else discard = true
    }
    BackHandler { leave() }
    if (discard) {
        ConfirmRemoval("Выйти без сохранения?", "Изменения будут потеряны.", "Выйти",
            { discard = false }, close)
    }
    if (remove) {
        ConfirmRemoval("Убрать вопрос №${index + 1}?", question.question, "Убрать", { remove = false }) {
            questions.removeAt(index)
            index = index.coerceAtMost(questions.lastIndex)
            remove = false
        }
    }
    key(index) {
        AppBackground {
            BackLink { leave() }
            SectionTitle("Редактор", "Отметьте правильный ответ кружком")
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(title, { if (it.length <= 80) title = it },
                Modifier.fillMaxWidth(), singleLine = true, label = { Text("Название викторины") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = index > 0 && invalid == null, onClick = { index-- }) { Text("‹ Назад") }
                Text("${index + 1} из ${questions.size}", color = Foreground, fontWeight = FontWeight.Bold)
                TextButton(enabled = index < questions.lastIndex && invalid == null, onClick = { index++ }) {
                    Text("Далее ›")
                }
            }
            question.picture?.let { QuestionPicture(it) }
            OutlinedTextField(question.question, {
                if (it.length <= 500) questions[index] = question.copy(question = it)
            }, Modifier.fillMaxWidth(), label = { Text("Вопрос") })
            question.answers.forEachIndexed { i, answer ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(question.correct == i, onClick = { questions[index] = question.copy(correct = i) },
                        modifier = Modifier.semantics { contentDescription = "Правильный ответ ${i + 1}" })
                    OutlinedTextField(answer, { value ->
                        if (value.length <= 200) {
                            val edited = question.answers.toMutableList()
                            edited[i] = value
                            questions[index] = question.copy(answers = edited)
                        }
                    }, Modifier.weight(1f), label = { Text("Ответ ${i + 1}") })
                }
            }
            if (invalid != null) Text(invalid, color = Red)
            OutlinedTextField(question.explanation, {
                if (it.length <= 500) questions[index] = question.copy(explanation = it)
            }, Modifier.fillMaxWidth(), label = { Text("Пояснение") })
            OutlinedTextField(question.fact, {
                if (it.length <= 500) questions[index] = question.copy(fact = it)
            }, Modifier.fillMaxWidth(), label = { Text("Интересный факт") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = questions.size < 50 && invalid == null, onClick = {
                    questions.add(QuizQuestion("", List(4) { "" }, 0, "", ""))
                    index = questions.lastIndex
                }) { Text("＋ Вопрос") }
                TextButton(enabled = questions.size > 1, onClick = { remove = true }) { Text("Убрать вопрос") }
            }
            if (duplicate) Text("Такая викторина уже сохранена", color = Red)
            Button(onClick = { save(draft) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                enabled = invalid == null && title.isNotBlank() && !duplicate) {
                Text("Сохранить изменения")
            }
        }
    }
}

internal val avatars = listOf("🤖", "🦊", "🐼", "🐯", "🦉", "🐸", "🐱", "🦄")

@Composable
internal fun ProfileEditor(
    initialName: String,
    initialAvatar: String,
    taken: List<String>,
    close: () -> Unit,
    firstRun: Boolean = false,
    save: (String, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var avatar by rememberSaveable { mutableStateOf(initialAvatar) }
    val duplicate = taken.any { it.equals(name.trim(), ignoreCase = true) }
    val fields: @Composable () -> Unit = {
        OutlinedTextField(name, { if (it.length <= 24) name = it }, singleLine = true,
            label = { Text("Имя игрока") }, isError = duplicate,
            supportingText = { Text(if (duplicate) "Имя уже занято" else "${name.length} / 24") })
        Text("Аватар", color = Foreground, modifier = Modifier.padding(vertical = 8.dp))
        avatars.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { face ->
                    Box(Modifier.padding(vertical = 4.dp).size(48.dp).clip(CircleShape)
                        .background(if (avatar == face) Neon else Ink)
                        .selectable(avatar == face) { avatar = face }, Alignment.Center) {
                        Text(face, fontSize = 26.sp)
                    }
                }
            }
        }
    }
    if (initialName.isEmpty()) {
        BackHandler(onBack = close)
        AppBackground {
            Spacer(Modifier.height(24.dp))
            Text(avatar, fontSize = 64.sp)
            Text("Регистрация", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Foreground)
            Text("Профиль на этом устройстве · без пароля", color = Muted,
                modifier = Modifier.padding(vertical = 14.dp))
            Column(Modifier.fillMaxWidth().background(CardColor, RoundedCornerShape(22.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) { fields() }
            Button(enabled = name.isNotBlank() && !duplicate, onClick = { save(name.trim(), avatar) },
                modifier = Modifier.padding(top = 18.dp).fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Создать профиль")
            }
            TextButton(onClick = close) {
                Text(if (firstRun) "Продолжить без регистрации" else "Отмена")
            }
        }
        return
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Изменить профиль") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { fields() } },
        confirmButton = {
            Button(enabled = name.isNotBlank() && !duplicate, onClick = { save(name.trim(), avatar) }) {
                Text("Сохранить")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } }
    )
}
