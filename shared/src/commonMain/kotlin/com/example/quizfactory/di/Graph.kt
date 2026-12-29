package com.example.quizfactory.di

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.example.quizfactory.data.*
import com.example.quizfactory.domain.*
import com.example.quizfactory.presentation.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import org.koin.dsl.koinApplication
import org.koin.dsl.module

fun createRoot(context: ComponentContext, platform: Platform, storage: Storage,
               engine: HttpClientEngine, aiFactory: (HttpClient) -> AiRepository): RootComponent {
    val graph = koinApplication {
        modules(module {
            single { client(engine) }
            single<PlayerRepository> { LocalRepository(storage) }
            single<OnlineRepository> { KtorOnline(get(), platform.endpoint) }
            single<AiRepository> { aiFactory(get()) }
            factory { QuizReducer() }
            single { RootComponent(context, get(), platform, get(), get(), get()) }
        })
    }
    val root = graph.koin.get<RootComponent>()
    context.lifecycle.doOnDestroy {
        graph.koin.get<HttpClient>().close()
        engine.close()
        graph.close()
    }
    return root
}
