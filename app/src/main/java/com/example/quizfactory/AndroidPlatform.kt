package com.example.quizfactory

import android.content.*
import android.content.pm.ApplicationInfo
import android.media.*
import android.util.AtomicFile
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import com.example.quizfactory.domain.Storage
import com.example.quizfactory.presentation.Platform
import java.io.File
import java.util.UUID

internal class AndroidStorage(private val prefs: SharedPreferences) : Storage {
    override fun read(key: String) = prefs.getString(key, null)
    override fun flag(key: String) = prefs.getBoolean(key, false)
    override fun strings(key: String) = prefs.getStringSet(key, emptySet()).orEmpty()
    override fun write(values: Map<String, String>, sets: Map<String, Set<String>>, flags: Map<String, Boolean>) {
        val edit = prefs.edit()
        values.forEach { (key, value) -> edit.putString(key, value) }
        sets.forEach { (key, value) -> edit.putStringSet(key, value) }
        flags.forEach { (key, value) -> edit.putBoolean(key, value) }
        edit.apply()
    }
}

internal class AndroidPlatform(private val context: ComponentActivity) : Platform {
    private val debug = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    override val endpoint = context.getString(R.string.quiz_server).trimEnd('/').ifEmpty {
        if (debug) "http://127.0.0.1:18766" else ""
    }
    override val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    override fun newId() = UUID.randomUUID().toString()
    private fun identity(player: String): AtomicFile {
        val key = UUID.nameUUIDFromBytes("$endpoint/$player".toByteArray())
        return AtomicFile(File(context.noBackupFilesDir, "online-$key"))
    }
    override fun saveToken(player: String, token: String) {
        val file = identity(player)
        val output = file.startWrite()
        try {
            output.write(token.toByteArray())
            file.finishWrite(output)
        } catch (e: Exception) {
            file.failWrite(output)
            throw e
        }
    }
    override fun token(player: String): String {
        val file = identity(player)
        return if (file.baseFile.exists()) String(file.readFully()) else newId().also { saveToken(player, it) }
    }

    override fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    private var tone: ToneGenerator? = null
    override fun feedback(correct: Boolean, sound: Boolean, vibration: Boolean) {
        if (sound) {
            if (tone == null) tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 55) }.getOrNull()
            tone?.startTone(if (correct) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK, 180)
        }
        if (vibration) context.window.decorView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    @Composable override fun bars(light: Boolean) {
        DisposableEffect(Unit) { onDispose { tone?.release(); tone = null } }
        LaunchedEffect(light) {
            val bars = if (light) SystemBarStyle.light(0, 0) else SystemBarStyle.dark(0)
            context.enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        }
    }
    @Composable override fun Back(enabled: Boolean, onBack: () -> Unit) =
        androidx.activity.compose.BackHandler(enabled, onBack)

    @Composable override fun result(player: String, title: String, score: Int, total: Int, close: () -> Unit) =
        ResultCard(player, title, score, total, close)

    @Composable override fun picker(receive: (String) -> Unit): () -> Unit {
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runCatching {
                val raw = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { reader ->
                    val buffer = CharArray(262145)
                    var size = 0
                    while (size < buffer.size) {
                        val read = reader.read(buffer, size, buffer.size - size)
                        if (read <= 0) break
                        size += read
                    }
                    require(size < buffer.size)
                    String(buffer, 0, size)
                }
                receive(raw)
            }.onFailure { message("Проверьте формат файла Quizfactory") }
        }
        return { picker.launch(arrayOf("*/*")) }
    }
    override fun shareQuiz(payload: String) {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, "quiz-${payload.hashCode()}.json")
        file.writeText(payload)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Поделиться викториной"))
    }
}
