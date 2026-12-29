package com.example.quizfactory

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun renderCard(context: Context, player: String, title: String, score: Int, total: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val ink = 0xff11111f.toInt()
    val lime = 0xffd4fc70.toInt()
    val white = android.graphics.Color.WHITE
    canvas.drawColor(ink)
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    fun label(value: String, y: Float, size: Float, tint: Int = white) {
        paint.color = tint
        paint.textSize = size
        val text = TextUtils.ellipsize(value.replace('\n', ' '), paint, 920f, TextUtils.TruncateAt.END)
        canvas.drawText(text.toString(), 540f, y, paint)
    }
    paint.shader = LinearGradient(0f, 0f, 1080f, 960f, 0xff8757fa.toInt(), 0xff512bc2.toInt(), Shader.TileMode.CLAMP)
    canvas.drawRoundRect(40f, 40f, 1040f, 930f, 72f, 72f, paint)
    paint.shader = null
    label("QUIZ FACTORY", 133f, 40f, lime)
    context.getDrawable(R.drawable.ic_launcher_foreground)?.apply {
        setBounds(250, 56, 830, 636)
        draw(canvas)
    }
    label(title, 605f, 64f)
    label("$score / $total", 790f, 176f, lime)
    label("Верных ответов · ${score * 100 / total}%", 870f, 40f)
    label(player, 1020f, 46f)
    return bitmap
}

@Composable
internal fun ResultCard(player: String, title: String, score: Int, total: Int, close: () -> Unit) {
    val context = LocalContext.current
    val bitmap = remember(player, title, score, total) { renderCard(context, player, title, score, total) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Карточка результата") },
        text = {
            androidx.compose.foundation.layout.Column {
                Image(bitmap.asImageBitmap(), "Результат игрока $player — $score из $total", Modifier.fillMaxWidth())
                if (failed) Text("Не удалось отправить карточку. Попробуйте ещё раз.")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Закрыть") } },
        confirmButton = {
            Button(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) {
                            val folder = File(context.cacheDir, "shared").apply { mkdirs() }
                            val file = File.createTempFile("Quizfactory-", ".png", folder)
                            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                            FileProvider.getUriForFile(context, context.packageName + ".files", file)
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Поделиться результатом"))
                        close()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        busy = false
                    }
                }
            }) { Text("Поделиться") }
        }
    )
}
