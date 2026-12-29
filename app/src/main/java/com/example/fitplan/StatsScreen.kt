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

@Composable
internal fun StatsScreen(history: List<WorkoutHistoryEntry>, selectedWeekStart: Long, onWeekChange: (Int) -> Unit, onHistory: () -> Unit, onOpenHistory: (WorkoutHistoryEntry) -> Unit, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (weekStart, weekEnd) = weekBoundsFor(selectedWeekStart)
    val isCurrentWeek = selectedWeekStart >= currentWeekBounds().first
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
                    MetricCard(Icons.AutoMirrored.Filled.TrendingUp, "$weekCount", if (isCurrentWeek) "w tym tygodniu" else "w wybranym tygodniu", Modifier.weight(1f))
                    MetricCard(Icons.Default.AvTimer, if (avg > 0) "$avg min" else "—", "średnio na trening", Modifier.weight(1f))
                }
                Card(Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Aktywność tygodniowa", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("${weekCount} ${if (weekCount == 1) "trening" else "treningów"} ${if (isCurrentWeek) "w tym tygodniu" else "w wybranym tygodniu"}", Modifier.padding(top = 3.dp), color = colors.onSurfaceVariant, fontSize = 12.sp)
                        WeekSelector(selectedWeekStart, onWeekChange)
                        WeeklyChart(history, selectedWeekStart, Modifier.fillMaxWidth().height(128.dp).padding(top = 8.dp))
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
internal fun WeeklyChart(history: List<WorkoutHistoryEntry>, weekStart: Long, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val labels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    val dailyCounts = dailyWorkoutCounts(history, weekStart)
    val scale = dailyCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
    Column(modifier) {
        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            dailyCounts.forEachIndexed { index, count ->
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (count > 0) Text("$count", Modifier.height(12.dp), color = colors.onSurfaceVariant, fontSize = 9.sp)
                    else Spacer(Modifier.height(12.dp))
                    Box(Modifier.padding(top = 3.dp).width(18.dp).height(72.dp), contentAlignment = Alignment.BottomCenter) {
                        val height = if (count == 0) 4.dp else 72.dp * (count / scale.toFloat()).coerceAtLeast(0.12f)
                        Box(Modifier.width(18.dp).height(height).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(if (count > 0) colors.primary else colors.surfaceVariant))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            labels.forEach { label ->
                Text(label, Modifier.weight(1f), color = colors.onSurfaceVariant, fontSize = 9.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

