package com.example.fitplan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

@Composable
internal fun StatsScreen(history: List<WorkoutHistoryEntry>, onHistory: () -> Unit, onOpenHistory: (WorkoutHistoryEntry) -> Unit, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (weekStart, weekEnd) = currentWeekBounds()
    val weekCount = history.count { it.completedAt in weekStart until weekEnd }
    val timedWorkouts = history.filter { it.durationMinutes > 0 }
    val avg = if (timedWorkouts.isEmpty()) 0 else timedWorkouts.sumOf { it.durationMinutes } / timedWorkouts.size
    Column(Modifier.fillMaxSize()) {
        AppHeader(onSettings = onSettings)
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp)) {
            item {
                Text("TWÓJ POSTĘP", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Statystyki", Modifier.padding(top = 5.dp), color = colors.onBackground, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Twoja regularność w jednym miejscu", Modifier.padding(top = 4.dp, bottom = 17.dp), color = colors.onSurfaceVariant, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(Icons.Default.EmojiEvents, "${history.size}", "ukończonych treningów", Modifier.weight(1f))
                    MetricCard(Icons.Default.Schedule, formatHours(history.sumOf { it.durationMinutes }), "łączny czas", Modifier.weight(1f))
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(Icons.AutoMirrored.Filled.TrendingUp, "$weekCount", "w tym tygodniu", Modifier.weight(1f))
                    MetricCard(Icons.Default.AvTimer, if (avg > 0) "$avg min" else "—", "średnio na trening", Modifier.weight(1f))
                }
                Card(Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Aktywność tygodniowa", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("${weekCount} ${if (weekCount == 1) "trening" else "treningów"} w tym tygodniu", Modifier.padding(top = 3.dp), color = colors.onSurfaceVariant, fontSize = 12.sp)
                        WeeklyChart(history, Modifier.fillMaxWidth().height(128.dp).padding(top = 14.dp))
                    }
                }
                SectionHeading("Ostatnie treningi", "Zobacz wszystkie", onHistory, Modifier.padding(top = 23.dp, bottom = 10.dp))
            }
            if (history.isEmpty()) item { EmptyCard("Statystyki pojawią się po ukończeniu pierwszego treningu.") }
            itemsIndexed(history.sortedByDescending { it.completedAt }.take(5)) { _, entry ->
                HistoryCard(entry, Modifier.padding(bottom = 8.dp), onClick = { onOpenHistory(entry) })
            }
        }
    }
}

@Composable
internal fun WeeklyChart(history: List<WorkoutHistoryEntry>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val today = Calendar.getInstance()
    val start = (today.clone() as Calendar).apply { firstDayOfWeek = Calendar.MONDAY; set(Calendar.DAY_OF_WEEK, Calendar.MONDAY) }
    val labels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        labels.forEachIndexed { index, label ->
            val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            val count = history.count { e -> val c = Calendar.getInstance().apply { timeInMillis = e.completedAt }; c.get(Calendar.YEAR) == day.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR) }
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (count > 0) Text("$count", color = colors.onSurfaceVariant, fontSize = 9.sp)
                Box(Modifier.padding(top = 3.dp).width(17.dp).fillMaxHeight((count.coerceAtMost(3) / 3f).coerceAtLeast(0.06f)).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(if (count > 0) colors.primary else colors.surfaceVariant))
                Text(label, Modifier.padding(top = 5.dp), color = colors.onSurfaceVariant, fontSize = 9.sp)
            }
        }
    }
}

