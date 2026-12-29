package com.example.fitplan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun PlansScreen(plan: Plan, hasPlan: Boolean, saved: Boolean, history: List<WorkoutHistoryEntry>, hasActiveSession: Boolean, onSettings: () -> Unit, onOpenPlan: () -> Unit, onStart: () -> Unit, onCreate: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        AppHeader(onSettings = onSettings)
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp)) {
            item {
                Text("AKTYWNOŚĆ TYGODNIOWA", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Moje plany", Modifier.padding(top = 5.dp), color = colors.onBackground, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Twój aktywny plan i ukończone treningi", Modifier.padding(top = 4.dp, bottom = 17.dp), color = colors.onSurfaceVariant, fontSize = 13.sp)
                if (hasPlan) {
                    Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
                        Column(Modifier.padding(17.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AutoAwesome, null, tint = colors.primary, modifier = Modifier.size(16.dp)); Text("  ${if (saved) "ZAPISANY PLAN" else "AKTUALNY PLAN"}", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
                            Text(plan.title, Modifier.padding(top = 9.dp), color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("${plan.goal}  ·  ${plan.minutes} min  ·  ${exerciseCountLabel(plan.exercises.size)}", Modifier.padding(top = 4.dp), color = colors.onSurfaceVariant, fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                OutlinedButton(onClick = onOpenPlan, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("Zobacz plan") }
                                Button(onClick = onStart, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.PlayArrow, null); Text(if (hasActiveSession) " Wznów" else " Start") }
                            }
                        }
                    }
                    Text("TEN TYDZIEŃ", Modifier.padding(top = 23.dp, bottom = 9.dp), color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    WeekStrip(history)
                } else {
                    EmptyCard("Wygeneruj swój pierwszy plan, a pojawi się tutaj razem z tygodniowym podsumowaniem.")
                    Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(top = 11.dp), shape = RoundedCornerShape(13.dp)) { Icon(Icons.Default.Add, null); Text("  Utwórz nowy plan") }
                }
                SectionHeading("Historia treningów", "${history.size}", modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
            }
            if (history.isEmpty()) item { EmptyCard("Po ukończeniu treningu zapiszesz go w historii.") }
            itemsIndexed(history.reversed()) { _, entry -> HistoryCard(entry, Modifier.padding(bottom = 8.dp)) }
        }
    }
}

@Composable
internal fun WeekStrip(history: List<WorkoutHistoryEntry>) {
    val colors = MaterialTheme.colorScheme
    val today = Calendar.getInstance()
    val start = (today.clone() as Calendar).apply { firstDayOfWeek = Calendar.MONDAY; set(Calendar.DAY_OF_WEEK, Calendar.MONDAY) }
    val dayLabels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        dayLabels.forEachIndexed { index, label ->
            val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            val isToday = day.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) && day.get(Calendar.YEAR) == today.get(Calendar.YEAR)
            val hasWorkout = history.any { entry -> val c = Calendar.getInstance().apply { timeInMillis = entry.completedAt }; c.get(Calendar.YEAR) == day.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR) }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(if (isToday) colors.primaryContainer else colors.surface).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, color = colors.onSurfaceVariant, fontSize = 10.sp)
                Text("${day.get(Calendar.DAY_OF_MONTH)}", Modifier.padding(top = 4.dp), color = if (isToday) colors.onPrimaryContainer else colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Icon(if (hasWorkout) Icons.Default.CheckCircle else Icons.Default.Circle, null, Modifier.padding(top = 5.dp).size(10.dp), tint = if (hasWorkout) colors.primary else colors.outline)
            }
        }
    }
}

@Composable
internal fun HistoryCard(entry: WorkoutHistoryEntry, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant) { Column(Modifier.width(44.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(SimpleDateFormat("dd", Locale.forLanguageTag("pl")).format(Date(entry.completedAt)), color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold); Text(SimpleDateFormat("MMM", Locale.forLanguageTag("pl")).format(Date(entry.completedAt)).uppercase(), color = colors.primary, fontSize = 8.sp, fontWeight = FontWeight.Bold) } }
            Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(entry.planTitle, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text("${formatMinutes(entry.durationMinutes)}  ·  ${SimpleDateFormat("d MMM · HH:mm", Locale.forLanguageTag("pl")).format(Date(entry.completedAt))}", color = colors.onSurfaceVariant, fontSize = 11.sp) }
            Icon(Icons.Default.CheckCircle, null, tint = colors.primary, modifier = Modifier.size(19.dp))
        }
    }
}

