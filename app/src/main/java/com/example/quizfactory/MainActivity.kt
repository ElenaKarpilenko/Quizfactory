package com.example.quizfactory



import android.os.Bundle
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.io.IOException

private val Ink = Color(0xFF11111F)
private val Neon = Color(0xFFD4FC70)
private val Lavender = Color(0xFFC0A7FF)
private val Purple = Color(0xFF7144DF)
private val night = darkColorScheme(
    primary = Lavender, onPrimary = Ink, background = Ink, surface = Color(0xFF202036),
    onSurface = Color.White, onSurfaceVariant = Color(0xFFABAAC6), outline = Color(0xFFABAAC6),
    secondaryContainer = Lavender, onSecondaryContainer = Ink, secondary = Color(0xFF80E4DB),
    tertiary = Neon, error = Color(0xFFFF869B), outlineVariant = Color(0xFF34344E)
)
private val day = lightColorScheme(
    primary = Color(0xFF6332BE), onPrimary = Color.White, background = Color(0xFFF2F2FC),
    surface = Color.White, onSurface = Ink, onSurfaceVariant = Color(0xFF575771),
    secondaryContainer = Lavender, onSecondaryContainer = Ink, secondary = Color(0xFF006B63),
    tertiary = Color(0xFF456307), error = Color(0xFFAE183A), outlineVariant = Color(0xFFDFDFF0)
)
private val CardColor @Composable get() = MaterialTheme.colorScheme.surface
private val Foreground @Composable get() = MaterialTheme.colorScheme.onSurface
private val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val Lilac @Composable get() = MaterialTheme.colorScheme.primary
private val Cyan @Composable get() = MaterialTheme.colorScheme.secondary
private val Lime @Composable get() = MaterialTheme.colorScheme.tertiary
private val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
private val Red @Composable get() = MaterialTheme.colorScheme.error
private val isLight @Composable get() = MaterialTheme.colorScheme.background == day.background
private val Green @Composable get() = if (isLight) Color(0xFF006145) else Color(0xFF6AE6AB)
private val Peach @Composable get() = if (isLight) Color(0xFF9C4210) else Color(0xFFFFAC82)

private const val defaultFact = "Повторение помогает лучше запоминать новые знания!"

data class QuizQuestion(
    val question: String,
    val answers: List<String>,
    val correct: Int,
    val explanation: String,
    val fact: String = defaultFact,
    val picture: String? = null
)

data class QuizCategory(
    val name: String,
    val emoji: String,
    val description: String
)

data class QuizMode(
    val name: String,
    val emoji: String,
    val description: String,
    val timeLimit: Int
)

private val categories = listOf(
    QuizCategory("Космос", "🚀", "Планеты и Вселенная"),
    QuizCategory("Наука", "🔬", "Открытия и эксперименты"),
    QuizCategory("История", "🏛️", "События прошлого"),
    QuizCategory("Природа", "🌿", "Животные и растения"),
    QuizCategory("Технологии", "💻", "Мир технологий"),
    QuizCategory("Человек", "🧠", "Тело и мозг")
) + extraTopics.map { it.category }

private val modes = listOf(
    QuizMode("Быстрая игра", "⚡", "20 секунд на вопрос", 20),
    QuizMode("Обучение", "📚", "Без ограничения времени", 0),
    QuizMode("Испытание", "🔥", "10 секунд на вопрос", 10)
)

private val questionBank = mapOf(
    "Космос" to listOf(
        QuizQuestion("Какая планета ближе всего к Солнцу?",
            listOf("Венера", "Меркурий", "Марс", "Земля"), 1,
            "Меркурий — ближайшая к Солнцу планета."),
        QuizQuestion("Какая планета самая большая?",
            listOf("Земля", "Сатурн", "Юпитер", "Нептун"), 2,
            "Юпитер — крупнейшая планета Солнечной системы."),
        QuizQuestion("Как называется наша галактика?",
            listOf("Андромеда", "Млечный Путь", "Орион", "Сомбреро"), 1,
            "Наша Солнечная система находится в Млечном Пути."),
        QuizQuestion("Сколько планет в Солнечной системе?",
            listOf("7", "8", "9", "10"), 1,
            "В Солнечной системе восемь планет."),
        QuizQuestion("Какая звезда находится ближе всего к Земле?",
            listOf("Сириус", "Полярная", "Солнце", "Вега"), 2,
            "Солнце — ближайшая к Земле звезда.")
    ),
    "Наука" to listOf(
        QuizQuestion("Какой газ необходим человеку для дыхания?",
            listOf("Азот", "Кислород", "Водород", "Гелий"), 1,
            "Кислород необходим клеткам для получения энергии."),
        QuizQuestion("Сколько будет 12 × 12?",
            listOf("124", "144", "132", "154"), 1,
            "12 умножить на 12 равно 144."),
        QuizQuestion("Что изучает биология?",
            listOf("Живую природу", "Космос", "Горные породы", "Числа"), 0,
            "Биология изучает живые организмы."),
        QuizQuestion("При какой температуре кипит вода при нормальном давлении?",
            listOf("50°C", "90°C", "100°C", "120°C"), 2,
            "При нормальном атмосферном давлении вода кипит при 100°C."),
        QuizQuestion("Как называется центр атома?",
            listOf("Электрон", "Ядро", "Молекула", "Орбита"), 1,
            "В центре атома находится ядро.")
    ),
    "История" to listOf(
        QuizQuestion("В каком году закончилась Вторая мировая война?",
listOf("1941", "1943", "1945", "1948"), 2,
"Вторая мировая война завершилась в 1945 году."),
QuizQuestion("Кто основал Санкт-Петербург?",
listOf("Иван Грозный", "Пётр I", "Екатерина II", "Александр I"), 1,
"Город был основан Петром I в 1703 году."),
QuizQuestion("Где появились первые Олимпийские игры?",
listOf("Рим", "Египет", "Древняя Греция", "Китай"), 2,
"Первые Олимпийские игры проводились в Древней Греции."),
QuizQuestion("Кто был первым человеком в космосе?",
listOf("Нил Армстронг", "Юрий Гагарин", "Алексей Леонов", "Герман Титов"), 1,
"Юрий Гагарин совершил первый полёт в космос в 1961 году."),
QuizQuestion("В каком году началась Первая мировая война?",
listOf("1905", "1914", "1918", "1939"), 1,
"Первая мировая война началась в 1914 году.")
),
"Природа" to listOf(
QuizQuestion("Какое животное самое большое на Земле?",
listOf("Слон", "Жираф", "Синий кит", "Акула"), 2,
"Синий кит — самое крупное животное."),
QuizQuestion("Какое дерево сбрасывает иголки на зиму?",
listOf("Ель", "Сосна", "Лиственница", "Пихта"), 2,
"Лиственница — хвойное дерево, сбрасывающее хвою."),
QuizQuestion("Сколько ног у паука?",
listOf("6", "8", "10", "12"), 1,
"У пауков восемь ног."),
QuizQuestion("Как называется детёныш лягушки?",
listOf("Гусеница", "Головастик", "Личинка", "Малёк"), 1,
"Лягушка развивается из головастика."),
QuizQuestion("Какое животное является млекопитающим?",
listOf("Крокодил", "Дельфин", "Черепаха", "Пингвин"), 1,
"Дельфин — морское млекопитающее.")
),
"Технологии" to listOf(
QuizQuestion("Что означает CPU?",
listOf("Оперативная память", "Процессор", "Видеокарта", "Монитор"), 1,
"CPU — центральный процессор компьютера."),
QuizQuestion("Кто создал язык программирования Kotlin?",
listOf("Google", "JetBrains", "Microsoft", "Apple"), 1,
"Kotlin разработала компания JetBrains."),
QuizQuestion("Что такое Wi-Fi?",
listOf("Беспроводная сеть", "Процессор", "Операционная система", "Браузер"), 0,
"Wi-Fi позволяет подключаться к сети без проводов."),
QuizQuestion("Что такое Android?",
listOf("Игра", "Операционная система", "Сайт", "Процессор"), 1,
"Android — операционная система для мобильных устройств."),
QuizQuestion("Что означает AI?",
listOf("Автоматический интернет", "Искусственный интеллект", "Игровой интерфейс", "Архив"), 1,
"AI — сокращение от Artificial Intelligence.")
),
"Человек" to listOf(
QuizQuestion("Сколько костей у взрослого человека обычно?",
listOf("106", "206", "306", "406"), 1,
"У взрослого человека обычно 206 костей."),
QuizQuestion("Какой орган перекачивает кровь?",
listOf("Лёгкие", "Печень", "Сердце", "Желудок"), 2,
"Сердце перекачивает кровь по организму."),
QuizQuestion("Сколько камер у человеческого сердца?",
listOf("2", "3", "4", "5"), 2,
"Сердце человека имеет четыре камеры."),
QuizQuestion("Какой орган отвечает за мышление?",
listOf("Печень", "Мозг", "Почки", "Желудок"), 1,
"Мозг управляет работой организма."),
QuizQuestion("Какой витамин вырабатывается в коже под действием солнца?",
listOf("Витамин A", "Витамин B12", "Витамин C", "Витамин D"), 3,
"Под действием ультрафиолета кожа вырабатывает витамин D.")
)
) + extraTopics.associate { it.category.name to it.questions }

private val categoryFacts = mapOf(
    "Космос" to "Свет от Солнца достигает Земли примерно за 8 минут.",
    "Наука" to "Научные открытия часто начинаются с простого вопроса.",
     "История" to "История помогает понять, как менялся мир.",
"Природа" to "На Земле существует огромное разнообразие живых организмов.",
"Технологии" to "Современные технологии меняют способы общения и обучения.",
"Человек" to "Мозг человека содержит миллиарды нервных клеток."
) + extraTopics.associate { it.category.name to it.fact }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val prefs = remember { getSharedPreferences("quiz", 0) }
            var light by remember { mutableStateOf(prefs.getBoolean("light", false)) }
            MaterialTheme(colorScheme = if (light) day else night) {
                var showIntro by remember { mutableStateOf(savedInstanceState == null) }
                LaunchedEffect(light, showIntro) {
                    val bars = if (light && !showIntro) SystemBarStyle.light(0, 0) else SystemBarStyle.dark(0)
                    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                }
                if (showIntro) {
                    LaunchedEffect(Unit) {
                        delay(2000)
                        showIntro = false
                    }
                    BoxWithConstraints(Modifier.fillMaxSize().background(Ink).clickable { showIntro = false },
                        contentAlignment = Alignment.Center) {
                        val iconSize = minOf(288.dp, maxHeight * .55f, maxWidth)
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.size(iconSize)
                        )
                        Column(Modifier.offset(y = iconSize * .30f + 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Elena Karpilenko", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Text("Super Girl", color = Neon, fontSize = 16.sp, letterSpacing = 2.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    QuizCraftApp { enabled ->
                        light = enabled
                        prefs.edit().putBoolean("light", enabled).apply()
                    }
                }
            }
        }
    }
}

internal data class Quiz(val title: String, val questions: List<QuizQuestion>) {
    fun encode(favorite: Boolean = false): String {
        val items = JSONArray()
        for (q in questions) {
            items.put(JSONObject().put("question", q.question).put("answers", JSONArray(q.answers))
                .put("correct", q.correct).put("explanation", q.explanation).put("fact", q.fact).put("picture", q.picture))
        }
        val data = JSONObject().put("title", title).put("questions", items)
        if (favorite) data.put("favorite", true)
        return data.toString()
    }
}

private fun decodeQuiz(raw: String): Quiz = decodeQuiz(JSONObject(raw))

private fun decodeQuiz(data: JSONObject): Quiz {
    val title = data.getString("title").trim()
    val items = data.getJSONArray("questions")
    require(title.length in 1..80 && items.length() in 1..50)
    return Quiz(title, List(items.length()) { index ->
        decodeQuestion(items.getJSONObject(index))
    })
}

internal fun decodeQuestion(item: JSONObject): QuizQuestion {
    val options = item.getJSONArray("answers")
    require(options.length() == 4)
    val answers = List(4) { options.getString(it).trim() }
    val correct = item.getInt("correct")
    val prompt = item.getString("question").trim()
    require(prompt.length in 1..500 && correct in answers.indices)
    require(answers.distinct().size == 4 && answers.all { it.length in 1..200 })
    return QuizQuestion(prompt, answers, correct, item.optString("explanation").take(500),
        item.optString("fact").take(500), readPicture(item))
}

private fun QuizQuestion.forLevel(count: Int): QuizQuestion {
    val options = answers.indices.filter { it != correct }.shuffled().take(count - 1)
    val order = (options + correct).shuffled()
    return copy(answers = order.map { answers[it] }, correct = order.indexOf(correct))
}

private val levels = listOf("Лёгкий", "Средний", "Сложный")

private data class Reward(val title: String, val earned: Boolean, val bonus: Int, val cup: Boolean = false)

private fun List<JSONObject>.series(today: LocalDate = LocalDate.now()) =
    streak(map { LocalDate.parse(it.getString("day")) }, today)

private fun List<JSONObject>.badges(best: Int = series().best): List<Reward> {
    val perfect = count { it.getInt("score") >= 5 && it.getInt("score") == it.getInt("total") }
    val modesPlayed = map { it.getString("mode") }.toSet()
    return listOf(
        Reward("Дебют • Завершить первую игру", isNotEmpty(), 10),
        Reward("Знаток • Без ошибок ответить на все вопросы в игре из 5 и более вопросов", perfect >= 1, 50),
        Reward("Марафонец • Завершить 10 игр", size >= 10, 100),
        Reward("Универсал • Сыграть во всех трёх режимах", modes.all { it.name in modesPlayed }, 30),
        Reward("На волне • Играть 3 дня подряд", best >= 3, 35),
        Reward("Сотня • Дать 100 верных ответов", sumOf { it.getInt("score") } >= 100, 100, cup = true),
        Reward("Без промаха • Провести 5 безошибочных игр по 5 и более вопросов", perfect >= 5, 125, cup = true),
        Reward("Неделя побед • Играть 7 дней подряд", best >= 7, 150, cup = true)
    )
}

private fun List<JSONObject>.tasks() = listOf(
    Reward("Сыграть одну игру", isNotEmpty(), 5),
    Reward("Дать 5 верных ответов", sumOf { it.getInt("score") } >= 5, 15),
    Reward("Завершить испытание", any { it.getString("mode") == "Испытание" }, 20)
)

private fun List<JSONObject>.points(): Int {
    val series = series()
    val bonuses = badges(series.best) + groupBy { it.getString("day") }.values.flatMap { it.tasks() }
    return series.bonus + sumOf { it.getInt("score") * 10 } + bonuses.filter { it.earned }.sumOf { it.bonus }
}

@Composable
internal fun Panel(title: String, subtitle: String, back: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    AppBackground {
        BackLink(back)
        SectionTitle(title, subtitle)
        Spacer(Modifier.height(16.dp))
        body()
    }
}

@Composable
internal fun Tile(label: String, action: (() -> Unit)? = null) {
    val touch = if (action == null) Modifier else Modifier.clickable(onClick = action)
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(18.dp))
        .background(CardColor).then(touch).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Foreground, fontWeight = FontWeight.Medium, lineHeight = 23.sp)
        if (action != null) Mark(Symbol.Next, Muted, 17)
    }
}

@Composable
private fun BackLink(back: () -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick = back, contentPadding = PaddingValues(0.dp)) {
            Mark(Symbol.Back, Lilac, 20)
            Text("  Назад", color = Lilac)
        }
    }
}

@Composable
fun QuizCraftApp(setLight: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("quiz", 0) }
    var sound by remember { mutableStateOf(prefs.getBoolean("sound", false)) }
    var vibration by remember { mutableStateOf(prefs.getBoolean("vibration", false)) }
    val view = LocalView.current
    val tone = remember(sound) {
        if (sound) runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 55) }.getOrNull() else null
    }
    DisposableEffect(tone) { onDispose { tone?.release() } }
    fun feedback(correct: Boolean) {
        tone?.startTone(if (correct) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK, 180)
        if (vibration) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    var player by remember { mutableStateOf(prefs.getString("active", null) ?: "Игрок") }
    // Existing profiles keep their original storage keys when renamed.
    var players by remember {
        mutableStateOf(prefs.getStringSet("players", setOf(player))!!.associateWith { id ->
            prefs.getString("display:$id", id) ?: id
        })
    }
    val displayName = players.getValue(player)
    var avatar by remember(player) { mutableStateOf(prefs.getString("avatar:$player", null) ?: avatars.first()) }
    var multiplayer by rememberSaveable { mutableStateOf("") }
    var screen by remember { mutableStateOf("home") }
    var welcome by remember { mutableStateOf(!prefs.contains("registrationSeen") && !prefs.contains("players")) }
    if (welcome) {
        ProfileEditor("", avatar, emptyList(), close = {
            prefs.edit().putBoolean("registrationSeen", true).apply()
            welcome = false
        }, firstRun = true) { name, face ->
            prefs.edit().putBoolean("registrationSeen", true).putStringSet("players", setOf(player))
                .putString("display:$player", name).putString("avatar:$player", face).apply()
            players = mapOf(player to name)
            avatar = face
            welcome = false
        }
        return
    }
    if (multiplayer.isNotEmpty()) {
        PartyScreen(displayName, multiplayer == "duel", ::feedback) {
            multiplayer = ""
            screen = "special"
        }
        return
    }
    var origin by remember { mutableStateOf("categories") }
    var quiz by remember { mutableStateOf(Quiz("Космос", questionBank.getValue("Космос"))) }
    var level by remember { mutableIntStateOf(2) }
    var mode by remember { mutableStateOf(modes.first()) }
    var round by remember { mutableStateOf(quiz.questions) }
    var practice by remember { mutableStateOf(false) }
    val mistakes = remember { mutableStateListOf<QuizQuestion>() }
    var index by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var answer by remember { mutableIntStateOf(-1) }
    var seconds by remember { mutableIntStateOf(0) }
    var announcements by remember { mutableStateOf(emptyList<String>()) }
    var gained by remember { mutableIntStateOf(0) }
    var library by remember(player) {
        mutableStateOf(prefs.getStringSet("library:$player", emptySet())!!.associate { raw ->
            val data = JSONObject(raw)
            decodeQuiz(data) to data.optBoolean("favorite", false)
        })
    }
    fun games(name: String): List<JSONObject> {
        val array = JSONArray(prefs.getString("games:$name", "[]"))
        return List(array.length()) { array.getJSONObject(it) }
    }
    var history by remember(player) { mutableStateOf(games(player)) }
    val home = { screen = "home" }
    fun startRound(selectedMode: QuizMode, review: Boolean = false) {
        mode = selectedMode
        practice = review
        round = if (review) {
            mistakes.map { it.forLevel(it.answers.size) }
        } else {
            quiz.questions.map { it.forLevel(level + 2) }
        }
        mistakes.clear()
        index = 0
        score = 0
        answer = -1
        seconds = mode.timeLimit
        screen = "game"
    }
    fun startSurvival() {
        origin = "special"
        quiz = Quiz("Три жизни", questionBank.values.map { it.random() }.shuffled())
        level = 2
        startRound(survival)
    }
    fun openQuiz(value: Quiz, from: String) {
        quiz = value
        origin = from
        screen = "levels"
    }
    fun updateLibrary(updated: Map<Quiz, Boolean>) {
        val records = updated.mapTo(mutableSetOf()) { (item, starred) -> item.encode(starred) }
        prefs.edit().putStringSet("library:$player", records).apply()
        library = updated
    }
    fun saveQuiz(value: Quiz) {
        if (value !in library) updateLibrary(library + (value to false))
    }
    fun message(value: String) = Toast.makeText(context, value, Toast.LENGTH_LONG).show()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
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
                decodeQuiz(raw)
            }.onSuccess {
                saveQuiz(it)
                openQuiz(it, "library")
            }.onFailure { message("Проверьте формат файла Quizfactory") }
        }
    }
    val back = {
        screen = when (screen) {
            "about" -> "settings"
            "pictures" -> "special"
            "stats" -> "profile"
            "levels" -> origin
            "modes" -> "levels"
            "game" -> if (origin == "special") "special" else "modes"
            "wheel" -> "special"
            else -> "home"
        }
    }
    BackHandler(screen != "home", onBack = back)
    val actions: @Composable () -> Unit = {
        Tile(if (quiz in library) "✓ В моих викторинах" else "＋ Сохранить викторину") { saveQuiz(quiz) }
        Tile("↗ Поделиться викториной") {
            runCatching {
                val folder = File(context.cacheDir, "shared").apply { mkdirs() }
                val file = File(folder, "quiz-${quiz.hashCode()}.json")
                file.writeText(quiz.encode())
                val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Поделиться викториной"))
            }.onFailure { message("Не удалось отправить файл") }
        }
    }
    key(screen) {
        when (screen) {
            "online" -> OnlineScreen(player, displayName, history, home) { restored ->
                prefs.edit().putString("games:$player", JSONArray(restored).toString()).apply()
                history = restored
            }
            "home" -> HomeScreen(displayName, avatar, history) { screen = it }
            "special" -> Panel("Особые режимы", "Играйте без интернета", home) {
                Tile("🖼️  Викторины с картинками\nФлаги стран и геометрические фигуры") { screen = "pictures" }
                Tile("🎉  Вечеринка\n2–6 игроков на одном телефоне") { multiplayer = "party" }
                Tile("⚡  Дуэль\nДва игрока · 10 секунд на ответ") { multiplayer = "duel" }
                Tile("🎡  Колесо удачи\nКрути колесо и выбирай тему") { screen = "wheel" }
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
                Tile("Версия ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}")
            }
            "wheel" -> WheelScreen(back) {
                openQuiz(Quiz(it.name, questionBank.getValue(it.name)), "wheel")
            }
            "settings" -> Panel("Настройки", "Для всех игроков на этом устройстве", home) {
                Setting("Светлая тема", "Цвета экранов и карточек", isLight, setLight)
                Setting("Звук", "Сигнал после ответа или по окончании времени", sound) {
                    sound = it
                    prefs.edit().putBoolean("sound", it).apply()
                }
                Setting("Вибрация", "Короткий отклик при ответе и по окончании времени", vibration) {
                    vibration = it
                    if (it) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    prefs.edit().putBoolean("vibration", it).apply()
                }
                Tile("Об авторе") { screen = "about" }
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
                MainButton("Импортировать файл") { picker.launch(arrayOf("*/*")) }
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
                                quiz = saved
                                screen = "editor"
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
            "editor" -> QuizEditor(quiz, library.keys.toList(), close = { screen = "library" }) { edited ->
                updateLibrary(library.mapKeys { (item, _) -> if (item == quiz) edited else item })
                screen = "library"
                message("Изменения сохранены")
            }
            "levels" -> Panel(quiz.title, "Выберите сложность", back) {
                levels.forEachIndexed { i, name ->
                    Tile("$name   ·   ${i + 2} варианта ответа") {
                        level = i
                        screen = "modes"
                    }
                }
                Spacer(Modifier.height(16.dp))
                actions()
            }
            "modes" -> ModeScreen(onBack = back, onSelect = { startRound(it) })
            "game" -> key(index) {
                val current = index
                LaunchedEffect(answer) {
                    if (mode.timeLimit > 0 && answer == -1) {
                        while (seconds > 0 && answer == -1 && index == current) {
                            delay(1000)
                            if (index == current && answer == -1) seconds--
                        }
                        if (index == current && answer == -1) {
                            answer = -2
                            feedback(false)
                        }
                    }
                }
                QuizGameScreen(quiz.title, mode, round[index], index + 1, round.size,
                    score, seconds, answer, answer != -1, practice, onAnswer = {
                        if (answer == -1 && current == index) {
                            answer = it
                            val correct = it == round[index].correct
                            if (correct) score++
                            feedback(correct)
                        }
                    }, onNext = {
                        if (screen == "game" && answer != -1 && current == index) {
                            if (answer != round[index].correct) mistakes.add(round[index])
                            if (index < round.lastIndex && (mode != survival || mistakes.size < 3)) {
                                index++
                                answer = -1
                                seconds = mode.timeLimit
                            } else if (practice) {
                                screen = "result"
                            } else {
                                val now = LocalDateTime.now()
                                val game = JSONObject().put("title", quiz.title).put("mode", mode.name)
                                    .put("level", levels[level]).put("day", now.toLocalDate().toString())
                                    .put("time", now.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")))
                                    .put("category", if (quiz.questions == questionBank[quiz.title]) quiz.title else "")
                                    .put("score", score).put("total", index + 1)
                                val updated = history + game
                                val previousPoints = history.points()
                                val newPoints = updated.points()
                                gained = newPoints - previousPoints
                                val unlocked = updated.badges().filter { it.earned } - history.badges().toSet()
                                val dailyBonus = updated.series().bonus - history.series().bonus
                                announcements = buildList {
                                    if (rank(newPoints) != rank(previousPoints)) add("Новое звание · ${rank(newPoints)}")
                                    if (dailyBonus > 0) add("🔥 Серия дней · +$dailyBonus")
                                    unlocked.forEach {
                                        val icon = if (it.cup) "🏆" else "🏅"
                                        add("$icon ${it.title.substringBefore(" •")} · +${it.bonus}")
                                    }
                                }
                                history = updated
                                prefs.edit().putString("games:$player", JSONArray(history).toString()).apply()
                                screen = "result"
                            }
                        }
                    })
            }
            "result" -> ResultScreen(
                score, index + 1, {
                    if (origin == "special") startSurvival() else screen = "levels"
                }, home, gained, announcements, practice,
                onReview = {
                    if (mistakes.isNotEmpty()) startRound(modes.first { it.timeLimit == 0 }, review = true)
                },
                actions = {
                    var preview by remember { mutableStateOf(false) }
                    Tile("↗ Поделиться результатом") { preview = true }
                    if (preview) ResultCard(displayName, quiz.title, score, index + 1) { preview = false }
                    actions()
                }
            )
            "stats" -> PlayerStatistics(displayName, history, back)
            "registration" -> ProfileEditor("", avatars.first(), players.values.toList(),
                close = { screen = "profile" }) { name, face ->
                val id = java.util.UUID.randomUUID().toString()
                val updated = players + (id to name)
                prefs.edit().putStringSet("players", updated.keys.toSet()).putString("active", id)
                    .putString("display:$id", name).putString("avatar:$id", face).apply()
                players = updated
                player = id
                avatar = face
                screen = "profile"
            }
            "profile" -> AppBackground {
                BackLink(home)
                Text("Личный кабинет", Modifier.fillMaxWidth().padding(bottom = 16.dp), color = Foreground,
                    fontWeight = FontWeight.Bold, fontSize = 26.sp)
                var editing by remember { mutableStateOf(false) }
                ProfileStats(displayName, avatar, history, library.size, { editing = true }, { screen = "stats" })
                Text("Игроки на устройстве", Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    fontWeight = FontWeight.Bold, color = Foreground, fontSize = 19.sp)
                players.forEach { (id, name) ->
                    val face = prefs.getString("avatar:$id", avatars.first())
                    Tile("$face  $name" + if (player == id) "    ✓" else "") {
                        prefs.edit().putString("active", id).apply()
                        player = id
                        home()
                    }
                }
                OutlinedButton(onClick = { screen = "registration" }) { Text("＋ Регистрация игрока") }
                if (editing) {
                    ProfileEditor(
                        displayName,
                        avatar,
                        players.filterKeys { it != player }.values.toList(),
                        close = { editing = false }
                    ) { name, face ->
                        val id = player
                        val updated = players + (id to name)
                        prefs.edit().putStringSet("players", updated.keys.toSet()).putString("active", id)
                            .putString("display:$id", name).putString("avatar:$id", face).apply()
                        players = updated
                        player = id
                        avatar = face
                        editing = false
                    }
                }
            }
            "history" -> Panel("История игр", displayName, home) {
                if (history.isEmpty()) Tile("Завершите первую игру, чтобы увидеть результат")
                history.asReversed().forEach {
                    Tile("${it.getString("title")}   •   ${it.getInt("score")}/${it.getInt("total")}\n" +
                        "${it.getString("mode")} · ${it.getString("level")}\n${it.getString("time")}")
                }
            }
            "ranking" -> Panel("Рейтинг игроков", "На этом устройстве · 10 баллов за верный ответ плюс награды", home) {
                players.map { (id, name) -> name to games(id).points() }.sortedByDescending { it.second }.forEachIndexed { i, entry ->
                    Tile("${i + 1}.   ${entry.first}   •   ${entry.second} баллов")
                }
            }
            "daily", "badges" -> {
                val daily = screen == "daily"
                val today = currentDay()
                val series = history.series(today)
                val rewards = if (daily) history.filter { it.getString("day") == today.toString() }.tasks()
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
                    MainButton("Играть") { screen = "categories" }
                }
            }
        }
    }
}

@Composable
private fun ConfirmRemoval(title: String, description: String, confirm: String, cancel: () -> Unit, accept: () -> Unit) {
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(title) },
        text = { Text(description) },
        dismissButton = { TextButton(onClick = cancel) { Text("Отмена") } },
        confirmButton = { TextButton(onClick = accept) { Text(confirm, color = Red) } }
    )
}

@Composable
private fun QuizEditor(original: Quiz, library: List<Quiz>, close: () -> Unit, save: (Quiz) -> Unit) {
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

private val avatars = listOf("🤖", "🦊", "🐼", "🐯", "🦉", "🐸", "🐱", "🦄")


@Composable
private fun ProfileEditor(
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

@Composable
private fun currentDay(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            today = LocalDate.now()
        }
    }
    return today
}

private const val winThreshold = 70

private data class Accuracy(val correct: Int, val total: Int) {
    val rate get() = if (total == 0) 0.0 else correct.toDouble() / total
    val label get() = if (total == 0) "—" else "${(rate * 100).roundToInt()}%"
}

private fun List<JSONObject>.accuracy() = Accuracy(sumOf { it.getInt("score") }, sumOf { it.getInt("total") })

@Composable
private fun StatLine(label: String, value: String, tint: Color = Cyan) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp), color = Foreground, fontSize = 15.sp)
        Text(value, color = tint, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatGroup(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).background(CardColor, RoundedCornerShape(22.dp))
        .padding(16.dp)) {
        Text(label, color = Foreground, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun PlayerStatistics(name: String, history: List<JSONObject>, back: () -> Unit) {
    val today = currentDay()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val byDay = history.groupingBy { it.getString("day") }.eachCount()
    val counts = days.map { byDay[it.toString()] ?: 0 }
    val peak = counts.maxOrNull()!!.coerceAtLeast(1)
    val wins = history.count { it.getInt("score") * 100 >= winThreshold * it.getInt("total") }
    val best = history.maxWithOrNull(compareBy<JSONObject>(
        { it.getInt("score").toDouble() / it.getInt("total") }, { it.getInt("total") }
    ))
    // Older games stored the title only. Match those against the built-in catalog.
    val top = history.groupBy { it.optString("category", it.getString("title")) }
        .filterKeys { it in questionBank }.mapValues { it.value.accuracy() }
        .entries.sortedWith(compareByDescending<Map.Entry<String, Accuracy>> { it.value.rate }
            .thenByDescending { it.value.total }).take(3)
    val format = DateTimeFormatter.ofPattern("dd.MM")
    Panel("Моя статистика", name, back) {
        StatGroup("Игр за 7 дней · ${counts.sum()}") {
            Text("${days.first().format(format)} – ${today.format(format)}", color = Muted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { index, date ->
                    val tint = if (date == today) Cyan else Lilac
                    val count = counts[index]
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(count.toString(), color = if (count > 0) tint else Muted, fontSize = 13.sp)
                        Spacer(Modifier.padding(vertical = 6.dp).width(18.dp)
                            .height(if (count == 0) 3.dp else (6f + 62f * count / peak).dp)
                            .background(if (count == 0) Line else tint, CircleShape))
                        Text(date.format(DateTimeFormatter.ofPattern("EE", java.util.Locale.forLanguageTag("ru"))),
                            color = if (date == today) Cyan else Muted, fontSize = 13.sp)
                    }
                }
            }
        }
        if (history.isEmpty()) {
            Tile("Заверши первую викторину, чтобы увидеть рекорды и процент побед.")
            return@Panel
        }
        StatGroup("За всё время") {
            StatLine("Победы", "${Accuracy(wins, history.size).label}  ·  $wins из ${history.size}")
            Text("Победа — от $winThreshold% верных ответов за игру.", color = Muted, fontSize = 13.sp)
            StatLine("Точность ответов", history.accuracy().label)
            StatLine("Игр без ошибок", history.count { it.getInt("score") == it.getInt("total") }.toString())
        }
        StatGroup("Лучшие категории") {
            if (top.isEmpty()) Text("Сыграй в одну из встроенных категорий.", color = Muted)
            top.forEach { (title, result) ->
                StatLine(title, "${result.correct} из ${result.total}  ·  ${result.label}", Lilac)
                Box(Modifier.fillMaxWidth().height(6.dp).background(Line, CircleShape)) {
                    Spacer(Modifier.fillMaxWidth(result.rate.toFloat()).fillMaxHeight().background(Lilac, CircleShape))
                }
            }
        }
        StatGroup("Личные рекорды") {
            best?.let { StatLine(it.getString("title"), "${it.getInt("score")} из ${it.getInt("total")}", Lime) }
            StatLine("Игр за один день", byDay.values.maxOrNull().toString(), Lime)
            StatLine("Дней игры подряд", history.series(today).best.toString(), Lime)
        }
    }
}

@Composable
private fun ProfileStats(name: String, avatar: String, history: List<JSONObject>, saved: Int, edit: () -> Unit, stats: () -> Unit) {
    val points = history.points()
    val progress = points % pointsPerLevel
    val accuracy = history.accuracy()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF7446D9), Color(0xFF4424A0)))).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).background(Lavender, CircleShape), Alignment.Center) {
                Text(avatar, fontSize = 38.sp)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(rank(points), color = Color.White, fontWeight = FontWeight.Medium)
                Text("Уровень ${points / pointsPerLevel + 1}  ·  $points баллов", color = Neon, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).background(Color.White.copy(.22f), CircleShape)) {
            Spacer(Modifier.fillMaxWidth(progress.toFloat() / pointsPerLevel).fillMaxHeight().background(Neon, CircleShape))
        }
        Text("Прогресс уровня  ·  $progress из $pointsPerLevel баллов",
            Modifier.padding(top = 8.dp), color = Color.White, fontSize = 13.sp)
        TextButton(onClick = edit, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Изменить имя и аватар", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Игр" to history.size.toString(), "Точность" to accuracy.label, "Сохранено" to saved.toString()).forEach { (title, value) ->
            Column(Modifier.weight(1f).background(CardColor, RoundedCornerShape(18.dp)).padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(title, color = Muted, fontSize = 13.sp)
            }
        }
    }
    Shortcut(Symbol.Chart, "Подробная статистика", Cyan, stats)
    val rewards = history.badges()
    Text("Награды  ·  ${rewards.count { it.earned }} из ${rewards.size}",
        Modifier.fillMaxWidth().padding(vertical = 14.dp), fontWeight = FontWeight.Bold, color = Foreground, fontSize = 19.sp)
    AwardList(rewards)
}

@Composable
private fun AwardList(rewards: List<Reward>) {
    rewards.forEach { reward ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val tint = if (!reward.earned) Muted else if (reward.cup) Peach else Lime
            Box(Modifier.size(42.dp).background(tint.copy(.12f), CircleShape), Alignment.Center) {
                Mark(if (reward.cup) Symbol.Trophy else Symbol.Medal, tint)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(reward.title.substringBefore(" •"), color = Foreground, fontWeight = FontWeight.Bold)
                Text(reward.title.substringAfter("• "), color = Muted, fontSize = 13.sp, lineHeight = 17.sp)
            }
            Text(if (reward.earned) "✓ +${reward.bonus}" else "+${reward.bonus}", color = tint)
        }
    }
}


@Composable
private fun Setting(label: String, hint: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(20.dp))
        .background(CardColor).toggleable(checked, role = Role.Switch, onValueChange = change)
        .padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 14.dp)) {
            Text(label, color = Foreground, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(hint, color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

private enum class Symbol(val path: String) {
    Party("M8 3 A4 4 0 1 1 7.99 3 M1 21 V19 Q1 14 8 14 Q15 14 15 19 V21 M16 4 Q22 7 16 11 M18 14 Q23 15 23 21"),
    Chart("M4 20 V13 H7 V20 Z M11 20 V8 H14 V20 Z M18 20 V3 H21 V20 Z"),
    Settings("M3 7 H6 M12 7 H21 M3 17 H12 M18 17 H21 M9 4 A3 3 0 1 1 8.99 4 M15 14 A3 3 0 1 1 14.99 14"),
    Star("M12 2 L15 8.5 L22 9.5 L17 14.5 L18 22 L12 18.5 L6 22 L7 14.5 L2 9.5 L9 8.5 Z"),
    Magic("M10 3 Q10 12 2 13 Q10 13 10 22 Q11 13 19 13 Q11 12 10 3 Z M19 2 V8 M16 5 H22"),
    Books("M4 4 V20 M8 4 V20 M12 7 V20 M16 4 L21 19"),
    Clock("M3 11 A9 9 0 1 1 5 18 M3 5 V11 H9 M12 7 V13 L16 15"),
    Medal("M8 13 L6 22 L12 19 L18 22 L16 13 M12 2 A6.5 6.5 0 1 1 11.99 2"),
    Trophy("M6 3 H18 V8 Q18 15 12 15 Q6 15 6 8 Z M6 5 H2 Q2 12 7 12 M18 5 H22 Q22 12 17 12 M12 15 V21 M8 21 H16"),
    Target("M12 2 A10 10 0 1 1 11.99 2 M12 7 A5 5 0 1 1 11.99 7 M12 12 L12.1 12"),
    Next("M9 5 L16 12 L9 19"),
    Back("M20 12 H4 M11 5 L4 12 L11 19"),
    Arrow("M4 12 H20 M13 5 L20 12 L13 19")
}

@Composable
private fun Mark(symbol: Symbol, color: Color, sizeDp: Int = 24, filled: Boolean = false) {
    val path = remember(symbol) { androidx.compose.ui.graphics.vector.PathParser().parsePathString(symbol.path).toPath() }
    Canvas(Modifier.size(sizeDp.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = if (filled) Fill else Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun Robot(modifier: Modifier) {
    Canvas(modifier) {
        scale(size.width / 180f, pivot = Offset.Zero) {
            fun pill(x: Float, y: Float, w: Float, h: Float, radius: Float, top: Color, bottom: Color = top) {
                drawRoundRect(Brush.verticalGradient(listOf(top, bottom), y, y + h),
                    Offset(x, y), Size(w, h), CornerRadius(radius))
            }
            val ink = Color(0xFF221452)
            val shade = Color(0xFFA398FD)
            drawCircle(Color.White.copy(.09f), 76f, Offset(101f, 90f))
            drawCircle(Color.White.copy(.18f), 88f, Offset(101f, 90f), style = Stroke(1.2f))
            rotate(-12f, Offset(94f, 94f)) {
                pill(86f, 20f, 7f, 30f, 4f, Color.White, shade)
                drawCircle(Neon, 10f, Offset(90f, 21f))
                drawCircle(Color.White, 3f, Offset(87f, 18f))
                pill(56f, 115f, 74f, 50f, 25f, Color.White, shade)
                pill(73f, 134f, 40f, 15f, 8f, ink)
                pill(79f, 139f, 27f, 5f, 3f, Neon)
                rotate(38f, Offset(38f, 130f)) { pill(25f, 111f, 25f, 41f, 13f, Color.White, shade) }
                rotate(32f, Offset(149f, 126f)) { pill(136f, 104f, 26f, 45f, 13f, Color.White, shade) }
                pill(20f, 65f, 146f, 40f, 15f, Neon, Color(0xFF79BA53))
                pill(31f, 39f, 124f, 87f, 38f, Color.White, shade)
                pill(36f, 40f, 114f, 80f, 35f, Color.White, Color(0xFFDDD7FF))
                pill(42f, 51f, 100f, 61f, 28f, ink, Color(0xFF413280))
                for (x in listOf(68f, 106f)) {
                    pill(x, 68f, 10f, 21f, 5f, Neon)
                    pill(x - 9f, 90f, 12f, 4f, 2f, Color(0xFFFB91BE))
                }
                drawArc(Color.White, 22f, 136f, false, Offset(84f, 85f), Size(16f, 11f),
                    style = Stroke(3f, cap = StrokeCap.Round))
            }
            fun sparkle(x: Float, y: Float, r: Float) {
                val path = Path().apply {
                    moveTo(x, y - r)
                    quadraticTo(x, y, x + r, y)
                    quadraticTo(x, y, x, y + r)
                    quadraticTo(x, y, x - r, y)
                    quadraticTo(x, y, x, y - r)
                }
                drawPath(path, Neon)
            }
            sparkle(20f, 39f, 13f)
            sparkle(155f, 24f, 9f)
            sparkle(131f, 163f, 11f)
        }
    }
}

@Composable
private fun Shortcut(symbol: Symbol, label: String, tint: Color, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardColor)
        .clickable(onClick = action).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(tint.copy(.13f), RoundedCornerShape(14.dp)), Alignment.Center) {
            Mark(symbol, tint)
        }
        Text(label, Modifier.weight(1f).padding(horizontal = 13.dp), color = Foreground,
            fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Mark(Symbol.Next, Muted, 17)
    }
}

private val survival = QuizMode("Три жизни", "❤️", "До третьей ошибки", 0)

@Composable
private fun WheelScreen(back: () -> Unit, select: (QuizCategory) -> Unit) {
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var winner by remember { mutableStateOf<QuizCategory?>(null) }
    val sector = 360f / categories.size
    val shades = listOf(Lavender, Color(0xFF81E3D7), Color(0xFFFFB895), Neon)
    Panel("Колесо удачи", "Случайная тема из ${categories.size} категорий", back) {
        Text("▼", color = Lilac, fontSize = 30.sp)
        Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = radius * .135f
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                rotate(rotation.value) {
                    categories.forEachIndexed { index, category ->
                        val angle = sector * index
                        drawArc(shades[index % shades.size], angle - 90f - sector / 2, sector - .6f, true)
                        rotate(angle) {
                            drawContext.canvas.nativeCanvas.drawText(category.emoji, center.x,
                                center.y - radius * .75f, paint)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxSize(.39f).background(Ink, CircleShape), Alignment.Center) {
                Robot(Modifier.fillMaxSize(.86f))
            }
        }
        Spacer(Modifier.height(18.dp))
        winner?.let { category ->
            Text("${category.emoji}  ${category.name}", color = Foreground, fontWeight = FontWeight.Bold,
                fontSize = 24.sp, modifier = Modifier.padding(bottom = 14.dp))
            MainButton("Играть") { select(category) }
        }
        Button(enabled = !spinning, modifier = Modifier.padding(top = 8.dp), onClick = {
            spinning = true
            winner = null
            val index = categories.indices.random()
            scope.launch {
                val finish = (360f - index * sector) % 360f
                rotation.animateTo(1080f + finish, tween(2400, easing = FastOutSlowInEasing))
                rotation.snapTo(finish)
                winner = categories[index]
                spinning = false
            }
        }) { Text(if (spinning) "Выбираем тему…" else if (winner == null) "Крутить колесо" else "Крутить ещё раз") }
    }
}

@Composable
private fun PartyScreen(player: String, duel: Boolean, feedback: (Boolean) -> Unit, home: () -> Unit) {
    val title = if (duel) "Дуэль" else "Вечеринка"
    val gameMode = QuizMode(title, "", "", if (duel) 10 else 0)
    var deadline by rememberSaveable { mutableLongStateOf(0L) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var names by rememberSaveable { mutableStateOf(List(6) { if (it == 0) player else "Игрок ${it + 1}" }) }
    var count by rememberSaveable { mutableIntStateOf(2) }
    var rounds by rememberSaveable { mutableIntStateOf(3) }
    var deck by rememberSaveable { mutableStateOf("") }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    var ready by rememberSaveable { mutableStateOf(false) }
    var answer by rememberSaveable { mutableIntStateOf(-1) }
    var scores by rememberSaveable { mutableStateOf(IntArray(6)) }
    var confirmExit by remember { mutableStateOf(false) }
    val players = names.take(count).map { it.trim() }
    val questions = remember(deck) { if (deck.isEmpty()) emptyList() else decodeQuiz(deck).questions }
    val playing = turn < questions.size
    val current = turn % count
    val round = turn / count + 1
    fun start() {
        val items = questionBank.values.flatten().shuffled().take(count * rounds).map { it.forLevel(4) }
        deck = Quiz(title, items).encode()
        turn = 0
        scores = IntArray(6)
        answer = -1
        ready = false
    }
    BackHandler { if (playing) confirmExit = true else home() }
    if (confirmExit) {
        ConfirmRemoval("Завершить игру?", "Счёт этой партии будет потерян.", "Выйти",
            { confirmExit = false }, home)
    }
    key(turn, ready) {
        when {
            questions.isEmpty() -> Panel(title,
                if (duel) "Два игрока на одном телефоне · 10 секунд на ответ" else "От 2 до 6 друзей на одном телефоне", home) {
                if (!duel) {
                    Text("Сколько игроков?", color = Foreground, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (n in 2..6) {
                            FilterChip(count == n, { count = n }, label = { Text("$n") })
                        }
                    }
                }
                repeat(count) { i ->
                    OutlinedTextField(names[i], { value ->
                        if (value.length <= 24) names = names.toMutableList().apply { set(i, value) }
                    }, Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        label = { Text("Имя игрока ${i + 1}") }, singleLine = true)
                }
                val unique = players.map { it.lowercase() }.distinct().size == count
                val valid = unique && players.none { it.isBlank() }
                if (!valid) Text("Введите разные имена для всех игроков", color = Red)
                Text("Вопросов каждому", Modifier.padding(top = 16.dp), color = Foreground, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(1, 3, 5).forEach { n ->
                        FilterChip(rounds == n, { rounds = n }, label = { Text("$n") })
                    }
                }
                Text(if (duel) "Таймер начинается после открытия вопроса. Верный ответ приносит от 1 до 10 очков по числу оставшихся секунд."
                    else "Отвечайте по очереди на вопросы из разных тем. За верный ответ — 1 очко. Счёт только для этой партии.",
                    color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
                Button(onClick = { start() }, enabled = valid,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp)) {
                    Text(if (duel) "Начать дуэль" else "Начать вечеринку")
                }
            }
            !playing -> AppBackground {
                val ranking = players.indices.sortedByDescending { scores[it] }
                val winners = ranking.takeWhile { scores[it] == scores[ranking.first()] }
                Mark(Symbol.Trophy, Lime, 64)
                Text(if (winners.size > 1) "Ничья!" else "Победитель", color = Foreground,
                    fontWeight = FontWeight.Bold, fontSize = 26.sp)
                Text(winners.joinToString(", ") { players[it] }, color = Lilac, fontSize = 20.sp)
                Spacer(Modifier.height(18.dp))
                ranking.forEach { i ->
                    val place = 1 + ranking.count { scores[it] > scores[i] }
                    Tile("$place.  ${players[i]}    ·    ${scores[i]} из ${if (duel) rounds * 10 else rounds}")
                }
                Spacer(Modifier.height(16.dp))
                MainButton("Сыграть ещё раз") { start() }
                TextButton(onClick = { deck = "" }) { Text("Изменить состав и раунды") }
                TextButton(onClick = home) { Text("На главный экран") }
            }
            !ready -> AppBackground {
                Spacer(Modifier.height(42.dp))
                Robot(Modifier.size(160.dp))
                Text("Раунд $round из $rounds", color = Cyan)
                Text("Передайте телефон", color = Foreground, fontSize = 22.sp)
                Text(players[current], color = Lilac, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(28.dp))
                MainButton("Показать вопрос") {
                    seconds = gameMode.timeLimit
                    deadline = SystemClock.elapsedRealtime() + seconds * 1000L
                    ready = true
                }
                TextButton(onClick = { confirmExit = true }) { Text("Выйти из игры") }
            }
            else -> {
                val question = questions[turn]
                fun submit(choice: Int) {
                    if (answer != -1 || !ready) return
                    val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                    seconds = ((remaining + 999) / 1000).toInt()
                    answer = if (duel && remaining == 0L) -2 else choice
                    val correct = answer == question.correct
                    if (correct) scores = scores.copyOf().apply { this[current] += if (duel) seconds else 1 }
                    feedback(correct)
                }
                LaunchedEffect(turn, answer) {
                    while (duel && answer == -1) {
                        val remaining = deadline - SystemClock.elapsedRealtime()
                        if (remaining <= 0) {
                            submit(-2)
                            break
                        }
                        seconds = ((remaining + 999) / 1000).toInt()
                        delay((remaining - 1) % 1000 + 1)
                    }
                }
                QuizGameScreen(players[current], gameMode, question,
                    round, rounds, scores[current], seconds, answer, answer != -1, false,
                    onAnswer = ::submit,
                    onNext = {
                        if (answer != -1) {
                            ready = false
                            answer = -1
                            turn++
                        }
                    },
                    nextLabel = if (turn == questions.lastIndex) "Показать результаты" else "Передать телефон")
            }
        }
    }
}

@Composable
private fun HomeScreen(player: String, avatar: String, history: List<JSONObject>, go: (String) -> Unit) {
    val today = currentDay()
    val tasks = history.filter { it.getString("day") == today.toString() }.tasks()
    val done = tasks.count { it.earned }
    AppBackground {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable { go("profile") },
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(Lavender, CircleShape), Alignment.Center) {
                    Text(avatar, fontSize = 29.sp)
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(player, color = Foreground, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text("Личный кабинет", color = Muted, fontSize = 13.sp)
                }
            }
            Row(Modifier.background(CardColor, CircleShape).padding(12.dp, 9.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Mark(Symbol.Star, Lime, 19)
                Text("  ${history.points()}", color = Lime, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { go("settings") }, modifier = Modifier.semantics { contentDescription = "Настройки" }) {
                Mark(Symbol.Settings, Foreground)
            }
        }
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF8757FA), Color(0xFF512BC2))))) {
            Robot(Modifier.align(Alignment.CenterEnd).fillMaxWidth(.48f).aspectRatio(1f))
            Column(Modifier.fillMaxWidth(.58f).padding(start = 21.dp, top = 23.dp, bottom = 23.dp)) {
                Text("QUIZ FACTORY", color = Color.White.copy(.85f), fontSize = 11.sp,
                    letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Text("Время\nиграть!", color = Color.White, fontWeight = FontWeight.Black,
                    fontSize = 34.sp, lineHeight = 36.sp, letterSpacing = (-1).sp,
                    modifier = Modifier.padding(vertical = 12.dp))
                Button(onClick = { go("categories") }, colors = ButtonDefaults.buttonColors(containerColor = Neon),
                    contentPadding = PaddingValues(16.dp, 12.dp), shape = RoundedCornerShape(15.dp)) {
                    Text("Начать игру", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.width(6.dp))
                    Mark(Symbol.Arrow, Ink, 18)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Shortcut(Symbol.Trophy, "Онлайн с друзьями", Lilac) { go("online") }
        Spacer(Modifier.height(12.dp))
        Shortcut(Symbol.Party, "Вечеринка и особые режимы", Peach) { go("special") }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            @Composable fun RowScope.CardLink(symbol: Symbol, title: String, tint: Color, route: String) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(tint)
                    .clickable { go(route) }.padding(17.dp)) {
                    Mark(symbol, Ink, 29)
                    Spacer(Modifier.height(17.dp))
                    Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 20.sp)
                }
            }
            CardLink(Symbol.Magic, "Генератор\nвикторин", Lavender, "generator")
            CardLink(Symbol.Books, "Мои викторины\nи импорт", Color(0xFF81E3D7), "library")
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardColor)
            .clickable { go("daily") }.padding(17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mark(Symbol.Target, Peach, 22)
                Text("Задания на сегодня", Modifier.weight(1f).padding(start = 10.dp), color = Foreground,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("$done / ${tasks.size}", color = Peach, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tasks.forEach { task ->
                    Spacer(Modifier.weight(1f).height(6.dp).background(if (task.earned) Peach else Line, CircleShape))
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Мой прогресс", color = Foreground, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Shortcut(Symbol.Medal, "Достижения и награды", Lilac) { go("badges") }
            Shortcut(Symbol.Trophy, "Рейтинг игроков", Lime) { go("ranking") }
            Shortcut(Symbol.Clock, "История игр", Cyan) { go("history") }
        }
    }
}

private suspend fun generateQuiz(topic: String, count: Int): Quiz = withContext(Dispatchers.IO) {
    val connection = URL("http://127.0.0.1:18765/quiz").openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 5000
        connection.readTimeout = 125000
        connection.instanceFollowRedirects = false
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("X-Quizfactory", "1")
        val payload = JSONObject().put("topic", topic).put("count", count)
        connection.outputStream.use { it.write(payload.toString().toByteArray()) }
        when (connection.responseCode) {
            200 -> connection.inputStream.bufferedReader().use { decodeQuiz(it.readText()) }
            401, 403 -> error("Сбер отклонил запрос. Проверьте доступ к модели.")
            429 -> error("Слишком много запросов. Повторите позже.")
            422 -> error("Получен неполный набор вопросов. Попробуйте ещё раз или выберите 5 вопросов.")
            else -> error("Сервер не получил ответ от GigaChat. Повторите позже.")
        }
    } finally {
        connection.disconnect()
    }
}

@Composable
private fun AiForm(create: (Quiz) -> Unit) {
    var topic by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(5) }
    var busy by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val store = remember { GigaKey(context) }
    val debug = context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
    val emulator = android.os.Build.HARDWARE in setOf("ranchu", "goldfish")
    var direct by remember { mutableStateOf(!debug || !emulator || store.saved) }
    var saved by remember { mutableStateOf(store.saved) }
    var input by remember { mutableStateOf("") }
    if (debug && !busy) {
        Tile(if (direct) "Интернет · переключить на Mac" else "Через Mac · переключить на интернет") {
            direct = !direct
            warning = ""
        }
    }
    if (direct) {
        Text("Тема отправится напрямую в Сбер. Один ключ для всех профилей телефона.", color = Muted)
        if (saved) {
            TextButton(enabled = !busy, onClick = {
                store.delete()
                saved = false
                input = ""
                warning = ""
            }) { Text("Удалить сохранённый ключ") }
        } else {
            OutlinedTextField(input, { input = it.take(1024) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Ключ авторизации GigaChat") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
            Text("После проверки ключ сохранится на телефоне в зашифрованном виде.", color = Cyan)
        }
    }
    OutlinedTextField(topic, { topic = it.take(80) }, enabled = !busy,
        modifier = Modifier.fillMaxWidth(), label = { Text("Тема и возраст") },
        placeholder = { Text("Динозавры для детей 8 лет") })
    Text("Количество вопросов", color = Cyan, modifier = Modifier.padding(top = 16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(5, 10, 15, 20).forEach { size ->
            FilterChip(count == size, { count = size }, label = { Text("$size") }, enabled = !busy)
        }
    }
    if (!direct) Text("Тема отправится в GigaChat через ваш Mac.", color = Muted)
    Spacer(Modifier.height(16.dp))
    if (busy) {
        CircularProgressIndicator()
        Text("GigaChat готовит вопросы…", color = Foreground)
    } else {
        Button(enabled = topic.isNotBlank() && (!direct || saved || input.isNotBlank()), onClick = {
            busy = true
            warning = ""
            scope.launch {
                try {
                    val quiz = if (direct) withContext(Dispatchers.IO) {
                        directQuiz(store, input, topic.trim(), count)
                    } else generateQuiz(topic.trim(), count)
                    create(quiz)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: IOException) {
                    warning = if (direct) "Проверьте интернет и доступ к Сберу. Если включён VPN, попробуйте без него."
                    else "Проверьте, что на Mac открыт «Запустить GigaChat.command» и эмулятор подключён."
                } catch (e: java.security.GeneralSecurityException) {
                    warning = "Не удалось открыть ключ. Удалите его и введите снова."
                } catch (e: IllegalStateException) {
                    warning = e.message.orEmpty()
                } catch (e: Exception) {
                    warning = "Ошибка в вопросах. Попробуйте создать викторину ещё раз."
                } finally {
                    saved = store.saved
                    if (saved) input = ""
                    busy = false
                }
            }
        }) { Text("Создать с GigaChat") }
    }
    if (warning.isNotEmpty()) Tile(warning)
}

@Composable
private fun Generator(back: () -> Unit, create: (Quiz) -> Unit) {
    val contextForGenerator = LocalContext.current
    var ai by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(questionBank.keys.toSet()) }
    var count by remember { mutableIntStateOf(5) }
    var title by remember { mutableStateOf("") }
    var manual by remember { mutableStateOf(false) }
    var questions by remember { mutableStateOf(emptyList<QuizQuestion>()) }
    var fields by remember { mutableStateOf(List(6) { "" }) }
    Panel("Генератор викторин", if (ai) "GigaChat" else "Смешайте категории или добавьте свои вопросы", back) {
        if (!ai) {
            Shortcut(Symbol.Magic, "Создать с GigaChat", Lilac) { ai = true }
        }
        if (ai) {
            AiForm(create)
            return@Panel
        }
        Tile(if (manual) "Перейти к подбору из категорий" else "✎ Написать свои вопросы") { manual = !manual }
        OutlinedTextField(title, { title = it.take(80) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("Название викторины") }, singleLine = true)
        val pool = selected.flatMap { questionBank.getValue(it) }
        if (manual) {
            val labels = listOf("Вопрос", "Правильный ответ", "Другой ответ 1", "Другой ответ 2", "Другой ответ 3", "Пояснение (необязательно)")
            labels.forEachIndexed { i, label ->
                OutlinedTextField(fields[i], { value ->
                    fields = fields.toMutableList().apply { set(i, value.take(if (i in 1..4) 200 else 500)) }
                }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), label = { Text(label) })
            }
            val answers = fields.subList(1, 5).map { it.trim() }
            val valid = fields[0].isNotBlank() && answers.all { it.isNotBlank() } && answers.distinct().size == 4
            Button(enabled = valid && questions.size < 50, onClick = {
                questions = questions + QuizQuestion(fields[0].trim(), answers, 0, fields[5])
                fields = List(6) { "" }
            }) { Text("Добавить вопрос · ${questions.size}/50") }
            if (questions.isNotEmpty()) Tile("Удалить последний вопрос") { questions = questions.dropLast(1) }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Темы · ${selected.size} из ${categories.size}", Modifier.weight(1f), color = Foreground)
                TextButton(onClick = {
                    selected = if (selected.isEmpty()) questionBank.keys else emptySet()
                }) { Text(if (selected.isEmpty()) "Выбрать все" else "Снять выбор") }
            }
            categories.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth()) {
                    pair.forEach { category ->
                        val name = category.name
                        val active = name in selected
                        FilterChip(selected = active, onClick = {
                            selected = if (active) selected - name else selected + name
                        }, label = { Text(name) }, modifier = Modifier.weight(1f).padding(2.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Количество вопросов · ${count.coerceAtMost(pool.size)}", color = Cyan)
            Row {
                listOf(5, 10, 15, 20).forEach { number ->
                    FilterChip(count.coerceAtMost(pool.size) == number, { count = number },
                        label = { Text("$number") }, enabled = number <= pool.size)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        MainButton("Создать викторину") {
            val items = if (manual) questions else pool.shuffled().take(count)
            if (items.isEmpty() || (manual && fields.any { it.isNotBlank() })) {
                Toast.makeText(contextForGenerator, if (manual) "Сначала добавьте вопрос" else "Выберите категорию", Toast.LENGTH_SHORT).show()
            } else {
                create(Quiz(title.trim().ifEmpty { if (manual) "Моя викторина" else "Микс категорий" }, items))
            }
        }
    }
}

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
