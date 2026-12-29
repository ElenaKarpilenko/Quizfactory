package com.example.quizfactory.presentation

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.*
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.example.quizfactory.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.datetime.*

internal class ScreenComponent(val route: String, context: ComponentContext) : ComponentContext by context {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    init { lifecycle.doOnDestroy { scope.cancel() } }
}

internal data class AppState(
    val user: Account,
    val history: List<Game>,
    val library: Map<Quiz, Boolean>,
    val light: Boolean,
    val sound: Boolean,
    val vibration: Boolean,
    val game: QuizState = QuizState()
)

internal sealed interface AppIntent {
    data class Navigate(val route: String) : AppIntent
    data class Setting(val key: String, val enabled: Boolean) : AppIntent
    data class Register(val profile: Profile) : AppIntent
    data class Select(val id: String) : AppIntent
    data object Skip : AppIntent
    data class Library(val items: Map<Quiz, Boolean>) : AppIntent
    data class Restore(val games: List<Game>) : AppIntent
    data class Play(val intent: QuizIntent) : AppIntent
}

class RootComponent internal constructor(
    context: ComponentContext, private val repo: PlayerRepository,
    internal val platform: Platform, internal val ai: AiRepository,
    internal val online: OnlineRepository, private val reducer: QuizReducer
) : ComponentContext by context {
    private val navigation = StackNavigation<String>()
    private fun load(): AppState {
        val user = repo.account()
        val id = user.active.id
        return AppState(user, repo.games(id), repo.quizzes(id), repo.setting("light"),
            repo.setting("sound"), repo.setting("vibration"))
    }
    private val model = MutableStateFlow(load())
    internal val state = model.asStateFlow()
    internal val stack = childStack(
        source = navigation, serializer = null,
        initialConfiguration = if (model.value.user.firstRun) "welcome" else "home",
        childFactory = { route, child -> ScreenComponent(route, child) }
    )

    internal fun importQuiz(raw: String) = repo.importQuiz(raw)
    internal fun exportQuiz(quiz: Quiz) = repo.exportQuiz(quiz)
    internal fun points(id: String) = repo.games(id).points()
    private fun go(route: String) = navigation.replaceCurrent(route)
    internal fun send(intent: AppIntent) {
        val old = state.value
        val id = old.user.active.id
        when (intent) {
            is AppIntent.Navigate -> go(intent.route)
            is AppIntent.Register -> {
                repo.register(intent.profile, old.user.players.keys)
                model.value = load()
                if (old.user.firstRun) go("home")
            }
            AppIntent.Skip -> {
                repo.skip()
                model.value = load()
                go("home")
            }
            is AppIntent.Select -> {
                repo.select(intent.id)
                model.value = load()
                go("home")
            }
            is AppIntent.Setting -> {
                repo.setting(intent.key, intent.enabled)
                model.value = when (intent.key) {
                    "sound" -> old.copy(sound = intent.enabled)
                    "light" -> old.copy(light = intent.enabled)
                    else -> old.copy(vibration = intent.enabled)
                }
            }
            is AppIntent.Library -> {
                repo.saveQuizzes(id, intent.items)
                model.value = old.copy(library = intent.items)
            }
            is AppIntent.Restore -> {
                repo.saveGames(id, intent.games)
                model.value = old.copy(history = intent.games)
            }
            is AppIntent.Play -> play(old, intent.intent)
        }
    }

    private fun play(old: AppState, event: QuizIntent) {
        val next = reducer.reduce(old.game, event)
        if (event is QuizIntent.Start) {
            model.value = old.copy(game = next)
            go("game")
            return
        }
        if (next == old.game) return
        if (old.game.answer == -1 && next.answer != -1) {
            platform.feedback(next.answer == next.round[next.index].correct, old.sound, old.vibration)
        }
        if (!next.finished || old.game.finished) {
            model.value = old.copy(game = next)
            return
        }
        model.value = if (next.practice) old.copy(game = next) else finish(old, next)
        go("result")
    }

    private fun finish(old: AppState, next: QuizState): AppState {
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        val quiz = next.quiz
        val game = Game(quiz.title, next.mode.name, levels[next.level], now.date.toString(),
            now.date.shortDate() + "." + now.year + " " + now.time.toString().take(5),
            next.score, next.index + 1, if (quiz.questions == questionBank[quiz.title]) quiz.title else "")
        val history = old.history
        val updated = history + game
        val previousPoints = history.points()
        val newPoints = updated.points()
        val unlocked = updated.badges().filter { it.earned } - history.badges().toSet()
        val dailyBonus = updated.series().bonus - history.series().bonus
        val messages = buildList {
            if (rank(newPoints) != rank(previousPoints)) add("Новое звание · ${rank(newPoints)}")
            if (dailyBonus > 0) add("🔥 Серия дней · +$dailyBonus")
            unlocked.forEach {
                val icon = if (it.cup) "🏆" else "🏅"
                add("$icon ${it.title.substringBefore(" •")} · +${it.bonus}")
            }
        }
        repo.saveGames(old.user.active.id, updated)
        return old.copy(history = updated, game = reducer.reduce(next,
            QuizIntent.Rewarded(newPoints - previousPoints, messages)))
    }
}
