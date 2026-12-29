package com.example.quizfactory

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.*
import com.example.quizfactory.data.proxyQuiz
import com.example.quizfactory.di.createRoot
import com.example.quizfactory.domain.*
import com.example.quizfactory.presentation.*
import io.ktor.client.*
import io.ktor.client.engine.cio.CIO
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.*
import java.util.UUID
import javax.swing.*

private class DesktopStorage : Storage {
    private val dir = File(System.getProperty("user.home"), ".quizfactory").apply { mkdirs() }
    private val file = File(dir, "profiles.json")
    private val data = if (file.exists()) Json.decodeFromString<Map<String, String>>(file.readText()).toMutableMap()
        else mutableMapOf()

    override fun read(key: String) = data[key]
    override fun strings(key: String) = Json.decodeFromString<Set<String>>(data[key] ?: "[]")
    override fun flag(key: String) = data[key].toBoolean()
    override fun write(values: Map<String, String>, sets: Map<String, Set<String>>, flags: Map<String, Boolean>) {
        val updated = data + values + sets.mapValues { Json.encodeToString(it.value) } +
            flags.mapValues { it.value.toString() }
        val tmp = Files.createTempFile(dir.toPath(), "profile", ".tmp")
        Files.writeString(tmp, Json.encodeToString(updated))
        Files.move(tmp, file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        data.putAll(updated)
    }
}

private class DesktopPlatform(val store: Storage) : Platform {
    override val endpoint = System.getenv("QUIZ_SERVER")?.trimEnd('/') ?: "http://127.0.0.1:18766"
    override val version = "1.0"
    override fun newId() = UUID.randomUUID().toString()
    override fun token(player: String) = store.read("token:$endpoint:$player") ?: newId().also { saveToken(player, it) }
    override fun saveToken(player: String, token: String) = store.write(mapOf("token:$endpoint:$player" to token))
    override fun message(text: String) { JOptionPane.showMessageDialog(null, text) }
    override fun feedback(correct: Boolean, sound: Boolean, vibration: Boolean) {
        if (sound) Toolkit.getDefaultToolkit().beep()
    }
    override fun shareQuiz(payload: String) {
        val dlg = JFileChooser()
        dlg.selectedFile = File("Quizfactory.json")
        if (dlg.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
            val file = dlg.selectedFile
            if (!file.exists() || JOptionPane.showConfirmDialog(null, "Заменить файл?") == 0) file.writeText(payload)
        }
    }
    @Composable override fun picker(receive: (String) -> Unit): () -> Unit = {
        val dlg = JFileChooser()
        if (dlg.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            val file = dlg.selectedFile
            runCatching { require(file.length() <= 1048576); receive(file.readText()) }
                .onFailure { message("Не удалось открыть файл") }
        }
    }
    @Composable override fun result(player: String, title: String, score: Int, total: Int, close: () -> Unit) {
        val result = "$player · $title · $score / $total"
        AlertDialog(onDismissRequest = close, text = { Text(result) }, confirmButton = {
            TextButton(onClick = {
                Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(result), null)
                close()
            }) { Text("Скопировать результат") }
        })
    }
    @Composable override fun Back(enabled: Boolean, onBack: () -> Unit) = Unit
}

private class DesktopAi(val http: HttpClient) : AiRepository {
    override val saved = false
    override val directAvailable = false
    override val defaultDirect = false
    override val canUseProxy = true
    override fun delete() = Unit
    override suspend fun generate(input: String, topic: String, count: Int, direct: Boolean) =
        proxyQuiz(http, topic, count)
}

fun main() = application {
    val lifecycle = remember { LifecycleRegistry() }
    val root = remember {
        val storage = DesktopStorage()
        createRoot(DefaultComponentContext(lifecycle), DesktopPlatform(storage), storage, CIO.create(), ::DesktopAi)
    }
    DisposableEffect(Unit) {
        lifecycle.resume()
        onDispose { lifecycle.destroy() }
    }
    Window(onCloseRequest = ::exitApplication, title = "Quizfactory",
        state = rememberWindowState(width = 490.dp, height = 850.dp)) { QuizApp(root) }
}
