package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class Symbol(val path: String) {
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
internal fun Mark(symbol: Symbol, color: Color, sizeDp: Int = 24, filled: Boolean = false) {
    val path = remember(symbol) { androidx.compose.ui.graphics.vector.PathParser().parsePathString(symbol.path).toPath() }
    Canvas(Modifier.size(sizeDp.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = if (filled) Fill else Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun Robot(modifier: Modifier) {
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
internal fun Shortcut(symbol: Symbol, label: String, tint: Color, action: () -> Unit) {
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
