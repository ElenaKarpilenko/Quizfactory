package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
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

internal val Ink = Color(0xFF11111F)
internal val Neon = Color(0xFFD4FC70)
internal val Lavender = Color(0xFFC0A7FF)
internal val Purple = Color(0xFF7144DF)
internal val night = darkColorScheme(
    primary = Lavender, onPrimary = Ink, background = Ink, surface = Color(0xFF202036),
    onSurface = Color.White, onSurfaceVariant = Color(0xFFABAAC6), outline = Color(0xFFABAAC6),
    secondaryContainer = Lavender, onSecondaryContainer = Ink, secondary = Color(0xFF80E4DB),
    tertiary = Neon, error = Color(0xFFFF869B), outlineVariant = Color(0xFF34344E)
)
internal val day = lightColorScheme(
    primary = Color(0xFF6332BE), onPrimary = Color.White, background = Color(0xFFF2F2FC),
    surface = Color.White, onSurface = Ink, onSurfaceVariant = Color(0xFF575771),
    secondaryContainer = Lavender, onSecondaryContainer = Ink, secondary = Color(0xFF006B63),
    tertiary = Color(0xFF456307), error = Color(0xFFAE183A), outlineVariant = Color(0xFFDFDFF0)
)
internal val CardColor @Composable get() = MaterialTheme.colorScheme.surface
internal val Foreground @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val Lilac @Composable get() = MaterialTheme.colorScheme.primary
internal val Cyan @Composable get() = MaterialTheme.colorScheme.secondary
internal val Lime @Composable get() = MaterialTheme.colorScheme.tertiary
internal val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
internal val Red @Composable get() = MaterialTheme.colorScheme.error
internal val isLight @Composable get() = MaterialTheme.colorScheme.background == day.background
internal val Green @Composable get() = if (isLight) Color(0xFF006145) else Color(0xFF6AE6AB)
internal val Peach @Composable get() = if (isLight) Color(0xFF9C4210) else Color(0xFFFFAC82)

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
internal fun BackLink(back: () -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick = back, contentPadding = PaddingValues(0.dp)) {
            Mark(Symbol.Back, Lilac, 20)
            Text("  Назад", color = Lilac)
        }
    }
}
