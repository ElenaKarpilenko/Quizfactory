package com.example.quizfactory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

private fun picture(id: String, prompt: String, options: List<String>, correct: Int, detail: String) =
    QuizQuestion(prompt, options, correct, detail, fact = "", picture = id)

internal val pictureQuizzes = listOf(
    Quiz("Флаги стран", listOf(
        picture("jp", "Какой стране принадлежит этот флаг?", listOf("Китай", "Япония", "Непал", "Индия"), 1,
            "Красный круг на белом фоне символизирует солнце."),
        picture("fr", "Флаг какой европейской страны перед тобой?", listOf("Франция", "Италия", "Нидерланды", "Бельгия"), 0,
            "От древка идут вертикальные полосы синего, белого и красного цветов."),
        picture("de", "У какой страны такой триколор?", listOf("Бельгия", "Испания", "Германия", "Польша"), 2,
            "Цвета флага Германии сверху вниз — чёрный, красный и золотой."),
        picture("ch", "Какой стране принадлежит флаг с белым крестом?", listOf("Дания", "Норвегия", "Австрия", "Швейцария"), 3,
            "У Швейцарии квадратный красный флаг с белым крестом в центре."),
        picture("it", "Какой стране принадлежит зелёно-бело-красный флаг без герба?", listOf("Венгрия", "Италия", "Мексика", "Ирландия"), 1,
            "На итальянском флаге полосы вертикальные, а на венгерском — горизонтальные.")
    )),
    Quiz("Узнай фигуру", listOf(
        picture("poly3", "Какая фигура изображена?", listOf("Треугольник", "Ромб", "Квадрат", "Круг"), 0,
            "У треугольника три вершины и три стороны."),
        picture("poly6", "Как называется этот многоугольник?", listOf("Пятиугольник", "Семиугольник", "Шестиугольник", "Восьмиугольник"), 2,
            "У этой фигуры шесть сторон."),
        picture("ring", "Как называется синяя линия?", listOf("Луч", "Окружность", "Отрезок", "Спираль"), 1,
            "Все точки окружности находятся на одинаковом расстоянии от центра."),
        picture("poly5", "Сколько вершин у этой фигуры?", listOf("Четыре", "Семь", "Шесть", "Пять"), 3,
            "Это правильный пятиугольник с пятью вершинами."),
        picture("poly4", "Сколько осей симметрии у этого квадрата?", listOf("Две", "Четыре", "Одна", "Восемь"), 1,
            "Две оси проходят по диагоналям, ещё две — через середины противоположных сторон.")
    ))
)

private val pictureIds = pictureQuizzes.flatMap { it.questions }.mapNotNull { it.picture }.toSet()

internal fun readPicture(item: org.json.JSONObject): String? {
    if (item.isNull("picture")) return null
    return item.getString("picture").also { require(it in pictureIds) }
}

@Composable
internal fun QuestionPicture(id: String) {
    Canvas(Modifier.padding(top = 16.dp).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp))) {
        drawRect(Color(0xFFE9E6FF))
        val h = minOf(size.height * .76f, size.width * .5f)
        val w = when (id) {
            "ch" -> h
            "de" -> h * 5 / 3
            else -> h * 1.5f
        }
        val left = center.x - w / 2
        val top = center.y - h / 2
        fun band(color: Color, x: Float, y: Float, width: Float, height: Float) {
            drawRect(color, Offset(left + x * w, top + y * h), Size(width * w, height * h))
        }
        val blue = Color(0xFF5543C8)
        when (id) {
            "jp" -> {
                band(Color.White, 0f, 0f, 1f, 1f)
                drawCircle(Color(0xFFBC002D), h * .3f)
            }
            "fr", "it" -> {
                band(Color.White, 0f, 0f, 1f, 1f)
                band(if (id == "fr") Color(0xFF002654) else Color(0xFF009246), 0f, 0f, 1f / 3, 1f)
                band(Color(0xFFCE2B37), 2f / 3, 0f, 1f / 3, 1f)
            }
            "de" -> {
                band(Color(0xFFDD0000), 0f, 0f, 1f, 1f)
                band(Color.Black, 0f, 0f, 1f, 1f / 3)
                band(Color(0xFFFFCE00), 0f, 2f / 3, 1f, 1f / 3)
            }
            "ch" -> {
                band(Color(0xFFFF0000), 0f, 0f, 1f, 1f)
                band(Color.White, .1875f, .40625f, .625f, .1875f)
                band(Color.White, .40625f, .1875f, .1875f, .625f)
            }
            "ring" -> drawCircle(blue, h * .45f, style = Stroke(5.dp.toPx()))
            else -> {
                val n = id.removePrefix("poly").toInt()
                val polygon = Path()
                repeat(n) { i ->
                    val angle = Math.PI * 2 * i / n - Math.PI / (if (n == 4) 4 else 2)
                    val x = center.x + h * .5f * cos(angle).toFloat()
                    val y = center.y + h * .5f * sin(angle).toFloat()
                    if (i == 0) polygon.moveTo(x, y) else polygon.lineTo(x, y)
                }
                polygon.close()
                drawPath(polygon, blue)
            }
        }
    }
}
