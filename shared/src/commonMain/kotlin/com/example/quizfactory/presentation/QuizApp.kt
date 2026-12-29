package com.example.quizfactory.presentation

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.example.quizfactory.domain.*
import kotlinx.coroutines.delay

@Composable
fun QuizApp(root: RootComponent, intro: Boolean = true) {
    val state by root.state.collectAsState()
    var splash by remember { mutableStateOf(intro) }
    root.platform.bars(state.light && !splash)
    CompositionLocalProvider(LocalPlatform provides root.platform, LocalAi provides root.ai) {
        MaterialTheme(colorScheme = if (state.light) day else night) {
            if (splash) {
                LaunchedEffect(Unit) { delay(2000); splash = false }
                Box(Modifier.fillMaxSize().background(Ink).clickable { splash = false }, contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Robot(Modifier.size(200.dp))
                        Text("Elena Karpilenko", color = androidx.compose.ui.graphics.Color.White, fontSize = 23.sp)
                        Text("Super Girl", color = Neon, letterSpacing = 2.sp)
                    }
                }
            } else Children(root.stack) { child -> Screen(root, child.instance, state) }
        }
    }
}

@Composable
private fun Screen(root: RootComponent, child: ScreenComponent, state: AppState) {
    val platform = root.platform
    val currentUser = state.user.active
    val player = currentUser.id
    val avatar = currentUser.avatar
    val displayName = currentUser.name
    val players = state.user.players.mapValues { it.value.name }
    val screen = child.route
    val history = state.history
    val library = state.library
    val game = state.game
    val quiz = game.quiz
    val origin = game.origin
    val sound = state.sound
    val vibration = state.vibration
    val (score, index) = game.score to game.index
    val mistakes = game.mistakes
    fun feedback(correct: Boolean) = platform.feedback(correct, sound, vibration)
    fun go(route: String) = root.send(AppIntent.Navigate(route))
    fun play(intent: QuizIntent) = root.send(AppIntent.Play(intent))
    fun startRound(mode: QuizMode, review: Boolean = false) {
        val questions = if (review) mistakes.map { it.forLevel(it.answers.size) }
            else quiz.questions.map { it.forLevel(game.level + 2) }
        play(QuizIntent.Start(mode, questions, review))
    }
    fun startSurvival() {
        val selected = Quiz("Три жизни", questionBank.values.map { it.random() }.shuffled())
        play(QuizIntent.Pick(selected, "special"))
        play(QuizIntent.Level(2))
        play(QuizIntent.Start(survival, selected.questions.map { it.forLevel(4) }, false))
    }
    fun openQuiz(value: Quiz, from: String) {
        play(QuizIntent.Pick(value, from))
        go("levels")
    }
    fun updateLibrary(items: Map<Quiz, Boolean>) = root.send(AppIntent.Library(items))
    fun saveQuiz(value: Quiz) {
        if (value !in library) updateLibrary(library + (value to false))
    }
    val home = { go("home") }
    val setLight: (Boolean) -> Unit = { root.send(AppIntent.Setting("light", it)) }
    val message = platform::message
    val picker = platform.picker { raw ->
        runCatching { root.importQuiz(raw) }.onSuccess {
            saveQuiz(it)
            openQuiz(it, "library")
        }.onFailure { message("Проверьте формат файла Quizfactory") }
    }
    val back = {
        go(when (screen) {
            "about" -> "settings"
            "pictures" -> "special"
            "stats" -> "profile"
            "levels" -> origin
            "modes" -> "levels"
            "game" -> if (origin == "special") "special" else "modes"
            "wheel" -> "special"
            "party", "duel" -> "special"
            "registration" -> "profile"
            else -> "home"
        })
    }
    BackHandler(screen != "home", onBack = back)
    val actions: @Composable () -> Unit = {
        Tile(if (quiz in library) "✓ В моих викторинах" else "＋ Сохранить викторину") { saveQuiz(quiz) }
        Tile("↗ Поделиться викториной") {
            runCatching { platform.shareQuiz(root.exportQuiz(quiz)) }
                .onFailure { message("Не удалось отправить файл") }
        }
    }
    when (screen) {
        "welcome" -> ProfileEditor("", avatar, emptyList(), close = { root.send(AppIntent.Skip) }, firstRun = true) { name, face ->
            root.send(AppIntent.Register(Profile(player, name, face)))
        }
        "party", "duel" -> PartyScreen(displayName, screen == "duel", ::feedback, back)
        "online" -> OnlineScreen(child, root, state, home)
        "home" -> HomeScreen(displayName, avatar, history) { go(it) }
        "special" -> Panel("Особые режимы", "Играйте без интернета", home) {
            Tile("🖼️  Викторины с картинками\nФлаги стран и геометрические фигуры") { go("pictures") }
            Tile("🎉  Вечеринка\n2–6 игроков на одном телефоне") { go("party") }
            Tile("⚡  Дуэль\nДва игрока · 10 секунд на ответ") { go("duel") }
            Tile("🎡  Колесо удачи\nКрути колесо и выбирай тему") { go("wheel") }
            Tile("❤️  Три жизни\n20 тем · игра до третьей ошибки") { startSurvival() }
        }
        "pictures" -> Panel("Викторины с картинками", "Рассмотри картинку и выбери ответ", back) {
            pictureQuizzes.forEach { item ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .clickable { openQuiz(item, "pictures") }) {
                    QuestionPicture(requireNotNull(item.questions.first().picture))
                    Text("${item.title}  ·  5 вопросов", color = Foreground, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 10.dp))
                }
            }
        }
        "about" -> Panel("Об авторе", "Quizfactory", back) {
            Robot(Modifier.size(176.dp))
            Text("Elena Karpilenko", color = Foreground, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Super Girl", color = Lime, letterSpacing = 2.sp)
            Spacer(Modifier.height(20.dp))
            Tile("Автор приложения — Елена Карпиленко. Здесь можно создавать викторины, играть с друзьями и делиться результатами.")
            Tile("Версия ${platform.version}")
        }
        "wheel" -> WheelScreen(back) {
            openQuiz(Quiz(it.name, questionBank.getValue(it.name)), "wheel")
        }
        "settings" -> Panel("Настройки", "Для всех игроков на этом устройстве", home) {
            Setting("Светлая тема", "Цвета экранов и карточек", isLight, setLight)
            Setting("Звук", "Сигнал после ответа или по окончании времени", sound) {
                root.send(AppIntent.Setting("sound", it))
            }
            Setting("Вибрация", "Короткий отклик при ответе и по окончании времени", vibration) {
                root.send(AppIntent.Setting("vibration", it))
                if (it) platform.feedback(true, false, true)
            }
            Tile("Об авторе") { go("about") }
        }
        "categories" -> CategoryScreen(onBack = home, onSelect = {
            openQuiz(Quiz(it, questionBank.getValue(it)), "categories")
        })
        "generator" -> Generator(home) { openQuiz(it, "generator") }
        "library" -> Panel("Мои викторины", "Сохранённые и полученные от друзей", home) {
            var query by remember { mutableStateOf("") }
            var favoritesOnly by remember { mutableStateOf(false) }
            var deleting by remember { mutableStateOf<Quiz?>(null) }
            val favorites = library.values.count { it }
            val matches = remember(library, query, favoritesOnly) {
                val term = query.trim()
                library.keys.filter { item ->
                    (!favoritesOnly || library.getValue(item)) &&
                        (item.title.contains(term, ignoreCase = true) ||
                            item.questions.any { it.question.contains(term, ignoreCase = true) })
                }.sortedBy { it.title.lowercase() }
            }
            OutlinedTextField(query, { query = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Название или вопрос") },
                trailingIcon = {
                    if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Сбросить") }
                })
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(!favoritesOnly, { favoritesOnly = false }, label = { Text("Все · ${library.size}") })
                FilterChip(favoritesOnly, { favoritesOnly = true }, label = { Text("★ Избранное · $favorites") })
            }
            MainButton("Импортировать файл") { picker() }
            when {
                library.isEmpty() -> Tile("Здесь появятся сохранённые викторины")
                favoritesOnly && favorites == 0 -> Tile("Нажмите звёздочку рядом с викториной, чтобы добавить её в избранное.")
                matches.isEmpty() -> Tile("Совпадений нет. Попробуйте другое слово.")
            }
            matches.forEach { saved ->
                val favorite = library.getValue(saved)
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(CardColor, RoundedCornerShape(18.dp))) {
                    Row(Modifier.fillMaxWidth().padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .clickable { openQuiz(saved, "library") }.padding(18.dp, 12.dp)) {
                            Text(saved.title, color = Foreground, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Вопросов · ${saved.questions.size}", color = Muted, fontSize = 14.sp)
                        }
                        IconToggleButton(checked = favorite, onCheckedChange = { checked ->
                            updateLibrary(library + (saved to checked))
                        }, modifier = Modifier.semantics {
                            contentDescription = if (favorite) "Убрать из избранного · ${saved.title}"
                                else "В избранное · ${saved.title}"
                        }) {
                            Mark(Symbol.Star, if (favorite) Peach else Muted, 25, filled = favorite)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = {
                            play(QuizIntent.Pick(saved, "library"))
                            go("editor")
                        }) { Text("Изменить") }
                        TextButton(onClick = { deleting = saved }) { Text("Удалить", color = Red) }
                    }
                }
            }
            deleting?.let { saved ->
                ConfirmRemoval("Удалить викторину?", "«${saved.title}» исчезнет из вашей библиотеки. История игр сохранится.",
                    "Удалить", { deleting = null }) {
                    updateLibrary(library - saved)
                    deleting = null
                }
            }
        }
        "editor" -> QuizEditor(quiz, library.keys.toList(), close = { go("library") }) { edited ->
            updateLibrary(library.mapKeys { (item, _) -> if (item == quiz) edited else item })
            go("library")
            message("Изменения сохранены")
        }
        "levels" -> Panel(quiz.title, "Выберите сложность", back) {
            levels.forEachIndexed { i, name ->
                Tile("$name   ·   ${i + 2} варианта ответа") {
                    play(QuizIntent.Level(i))
                    go("modes")
                }
            }
            Spacer(Modifier.height(16.dp))
            actions()
        }
        "modes" -> ModeScreen(onBack = back, onSelect = { startRound(it) })
        "game" -> key(index) {
            LaunchedEffect(game.answer) {
                if (game.mode.timeLimit > 0 && game.answer == -1) {
                    repeat(game.seconds) {
                        delay(1000)
                        play(QuizIntent.Tick(index))
                    }
                }
            }
            QuizGameScreen(quiz.title, game.mode, game.round[index], index + 1, game.round.size,
                score, game.seconds, game.answer, game.answer != -1, game.practice,
                onAnswer = { play(QuizIntent.Answer(index, it)) },
                onNext = { play(QuizIntent.Next(index)) })
        }
        "result" -> ResultScreen(
            score, index + 1, {
                if (origin == "special") startSurvival() else go("levels")
            }, home, game.gained, game.announcements, game.practice,
            onReview = {
                if (mistakes.isNotEmpty()) startRound(modes.first { it.timeLimit == 0 }, review = true)
            },
            actions = {
                var preview by remember { mutableStateOf(false) }
                Tile("↗ Поделиться результатом") { preview = true }
                if (preview) platform.result(displayName, quiz.title, score, index + 1) { preview = false }
                actions()
            }
        )
        "stats" -> PlayerStatistics(displayName, history, back)
        "registration" -> ProfileEditor("", avatars.first(), players.values.toList(),
            close = { go("profile") }) { name, face ->
            root.send(AppIntent.Register(Profile(platform.newId(), name, face)))
            go("profile")
        }
        "profile" -> AppBackground {
            BackLink(home)
            Text("Личный кабинет", Modifier.fillMaxWidth().padding(bottom = 16.dp), color = Foreground,
                fontWeight = FontWeight.Bold, fontSize = 26.sp)
            var editing by remember { mutableStateOf(false) }
            ProfileStats(displayName, avatar, history, library.size, { editing = true }, { go("stats") })
            Text("Игроки на устройстве", Modifier.fillMaxWidth().padding(vertical = 12.dp),
                fontWeight = FontWeight.Bold, color = Foreground, fontSize = 19.sp)
            players.forEach { (id, name) ->
                val face = state.user.players.getValue(id).avatar
                Tile("$face  $name" + if (player == id) "    ✓" else "") {
                    root.send(AppIntent.Select(id))
                }
            }
            OutlinedButton(onClick = { go("registration") }) { Text("＋ Регистрация игрока") }
            if (editing) {
                ProfileEditor(
                    displayName,
                    avatar,
                    players.filterKeys { it != player }.values.toList(),
                    close = { editing = false }
                ) { name, face ->
                    root.send(AppIntent.Register(Profile(player, name, face)))
                    editing = false
                }
            }
        }
        "history" -> Panel("История игр", displayName, home) {
            if (history.isEmpty()) Tile("Завершите первую игру, чтобы увидеть результат")
            history.asReversed().forEach {
                Tile("${it.title}   •   ${it.score}/${it.total}\n" +
                    "${it.mode} · ${it.level}\n${it.time}")
            }
        }
        "ranking" -> Panel("Рейтинг игроков", "На этом устройстве · 10 баллов за верный ответ плюс награды", home) {
            players.map { (id, name) -> name to root.points(id) }.sortedByDescending { it.second }.forEachIndexed { i, entry ->
                Tile("${i + 1}.   ${entry.first}   •   ${entry.second} баллов")
            }
        }
        "daily", "badges" -> {
            val daily = screen == "daily"
            val today = currentDay()
            val series = history.series(today)
            val rewards = if (daily) history.filter { it.day == today.toString() }.tasks()
                else history.badges(series.best)
            Panel(if (daily) "Задания на сегодня" else "Достижения и награды",
                if (daily) "Обновляются в полночь" else "Получено ${rewards.count { it.earned }} из ${rewards.size}", home) {
                if (daily) {
                    val hint = when {
                        series.playedToday -> "Завтра за продолжение серии +${series.nextBonus} баллов"
                        series.current == 0 -> "Заверши игру, чтобы начать серию"
                        else -> "Сегодня за продолжение серии +${series.nextBonus} баллов"
                    }
                    Tile("🔥 Дней подряд — ${series.current}   ·   Рекорд — ${series.best}\n$hint")
                    Text("Со второго дня бонус растёт на 5 баллов за день до 30. Пропуск дня обнуляет серию.",
                        color = Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
                    rewards.forEach {
                        Tile("${if (it.earned) "✓" else "○"}  ${it.title}\n+${it.bonus} баллов")
                    }
                } else {
                    AwardList(rewards)
                }
                Spacer(Modifier.height(12.dp))
                MainButton("Играть") { go("categories") }
            }
        }
    }
}
