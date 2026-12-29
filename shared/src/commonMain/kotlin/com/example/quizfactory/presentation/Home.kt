package com.example.quizfactory.presentation

import com.example.quizfactory.domain.*
import kotlinx.datetime.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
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

@Composable
internal fun HomeScreen(player: String, avatar: String, history: List<Game>, go: (String) -> Unit) {
    val today = currentDay()
    val tasks = history.filter { it.day == today.toString() }.tasks()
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
