package com.example.quizfactory

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.arkivanov.decompose.defaultComponentContext
import com.example.quizfactory.di.createRoot
import com.example.quizfactory.presentation.QuizApp
import io.ktor.client.engine.okhttp.OkHttp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val platform = AndroidPlatform(this)
        val root = createRoot(defaultComponentContext(), platform,
            AndroidStorage(getSharedPreferences("quiz", 0)), OkHttp.create()) { http ->
            com.example.quizfactory.data.GigaChatRepository(
                http, GigaKey(this), platform::newId,
                canUseProxy = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0,
                defaultDirect = android.os.Build.HARDWARE !in setOf("ranchu", "goldfish")
            )
        }
        setContent { QuizApp(root, intro = savedInstanceState == null) }
    }
}
