package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*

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
