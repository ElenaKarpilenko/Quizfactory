package com.example.quizfactory.presentation

import androidx.compose.runtime.*
import com.example.quizfactory.domain.*
import kotlin.time.TimeSource

interface Platform {
    val endpoint: String
    val version: String
    fun newId(): String
    fun token(player: String): String
    fun saveToken(player: String, token: String)
    fun message(text: String)
    fun feedback(correct: Boolean, sound: Boolean, vibration: Boolean)
    fun shareQuiz(payload: String)
    @Composable fun picker(receive: (String) -> Unit): () -> Unit
    @Composable fun result(player: String, title: String, score: Int, total: Int, close: () -> Unit)
    @Composable fun Back(enabled: Boolean, onBack: () -> Unit)
    @Composable fun bars(light: Boolean) {}
}

internal val LocalPlatform = staticCompositionLocalOf<Platform> { error("Platform missing") }
internal val LocalAi = staticCompositionLocalOf<AiRepository> { error("AI repository missing") }

@Composable
internal fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) =
    LocalPlatform.current.Back(enabled, onBack)

private val start = TimeSource.Monotonic.markNow()
internal fun monotonicMillis() = start.elapsedNow().inWholeMilliseconds
