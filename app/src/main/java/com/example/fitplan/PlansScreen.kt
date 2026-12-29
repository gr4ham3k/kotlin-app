package com.example.fitplan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
internal fun PlansScreen(plan: Plan, hasPlan: Boolean, saved: Boolean, history: List<WorkoutHistoryEntry>, hasActiveSession: Boolean, selectedWeekStart: Long, onWeekChange: (Int) -> Unit, onSettings: () -> Unit, onOpenPlan: () -> Unit, onStart: () -> Unit, onCreate: () -> Unit, onOpenHistory: (WorkoutHistoryEntry) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var selectedDayStart by remember { mutableStateOf<Long?>(null) }
    val visibleHistory = remember(history, selectedDayStart) {
        selectedDayStart?.let { day -> historyForDay(history, day) } ?: history
    }
    val groupedHistory = remember(visibleHistory) { groupHistoryByDay(visibleHistory) }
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
                } else {
                    EmptyCard("Wygeneruj swój pierwszy plan, a pojawi się tutaj razem z tygodniowym podsumowaniem.")
                    Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(top = 11.dp), shape = RoundedCornerShape(13.dp)) { Icon(Icons.Default.Add, null); Text("  Utwórz nowy plan") }
                }
                Text("AKTYWNOŚĆ Z WYBRANEGO TYGODNIA", Modifier.padding(top = 22.dp, bottom = 4.dp), color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                WeekSelector(selectedWeekStart) { offset ->
                    selectedDayStart = null
                    onWeekChange(offset)
                }
                WeekStrip(history, selectedWeekStart, selectedDayStart) { day ->
                    selectedDayStart = day
                }
                if (selectedDayStart == null) {
                    SectionHeading("Historia treningów", "${visibleHistory.size}", modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
                } else {
                    SectionHeading(
                        historyDayLabel(selectedDayStart!!),
                        "Cała historia",
                        onAction = { selectedDayStart = null },
                        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
                    )
                }
            }
            if (visibleHistory.isEmpty()) item {
                EmptyCard(if (selectedDayStart == null) "Po ukończeniu treningu zapiszesz go w historii." else "Nie ma ukończonych treningów w tym dniu.")
            }
            groupedHistory.forEach { (dayStart, entries) ->
                item(key = "history-day-$dayStart") {
                    Text(
                        historyDayLabel(dayStart),
                        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(entries, key = { "history-${it.completedAt}" }) { entry ->
                    HistoryCard(
                        entry,
                        Modifier.padding(bottom = 8.dp),
                        onClick = { onOpenHistory(entry) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun WeekSelector(weekStart: Long, onWeekChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isCurrentWeek = weekStart >= currentWeekBounds().first
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = { onWeekChange(-1) }) {
            Icon(Icons.Default.ChevronLeft, "Poprzedni tydzień", tint = colors.primary)
        }
        Text(weekRangeLabel(weekStart), color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = { onWeekChange(1) }, enabled = !isCurrentWeek) {
            Icon(Icons.Default.ChevronRight, "Następny tydzień", tint = if (isCurrentWeek) colors.outline else colors.primary)
        }
    }
}

@Composable
internal fun WeekStrip(history: List<WorkoutHistoryEntry>, weekStart: Long, selectedDayStart: Long?, onSelectDay: (Long?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val start = Calendar.getInstance().apply { timeInMillis = weekStart }
    val todayStart = historyDayStart(System.currentTimeMillis())
    val dayLabels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        dayLabels.forEachIndexed { index, label ->
            val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            val dayStart = historyDayStart(day.timeInMillis)
            val workoutCount = history.count { entry -> historyDayStart(entry.completedAt) == dayStart }
            val isSelected = selectedDayStart == dayStart
            val isHighlighted = isHighlightedHistoryDay(dayStart, selectedDayStart, todayStart)
            val dayColor = if (isHighlighted) colors.primaryContainer else colors.surface
            val textColor = if (isHighlighted) colors.onPrimaryContainer else colors.onSurface
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(dayColor)
                    .clickable { onSelectDay(if (isSelected) null else dayStart) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(label, color = if (isHighlighted) colors.onPrimaryContainer else colors.onSurfaceVariant, fontSize = 10.sp)
                Text("${day.get(Calendar.DAY_OF_MONTH)}", Modifier.padding(top = 4.dp), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (workoutCount > 0) {
                    Text("$workoutCount", Modifier.padding(top = 3.dp), color = if (isHighlighted) colors.onPrimaryContainer else colors.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Circle, null, Modifier.padding(top = 5.dp).size(7.dp), tint = colors.outline)
                }
            }
        }
    }
}

@Composable
internal fun HistoryCard(entry: WorkoutHistoryEntry, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val cardModifier = modifier.fillMaxWidth()
    Card(
        if (onClick == null) cardModifier else cardModifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant) { Column(Modifier.width(44.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(SimpleDateFormat("dd", Locale.forLanguageTag("pl")).format(Date(entry.completedAt)), color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold); Text(SimpleDateFormat("MMM", Locale.forLanguageTag("pl")).format(Date(entry.completedAt)).uppercase(), color = colors.primary, fontSize = 8.sp, fontWeight = FontWeight.Bold) } }
            Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(entry.planTitle, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text("${formatMinutes(entry.durationMinutes)}  ·  ${SimpleDateFormat("d MMM · HH:mm", Locale.forLanguageTag("pl")).format(Date(entry.completedAt))}", color = colors.onSurfaceVariant, fontSize = 11.sp) }
            Icon(if (onClick == null) Icons.Default.CheckCircle else Icons.Default.ChevronRight, null, tint = colors.primary, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
internal fun WorkoutHistoryDetailScreen(
    entry: WorkoutHistoryEntry,
    hasActiveSession: Boolean,
    onBack: () -> Unit,
    onRepeat: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var confirmReplaceSession by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        AppHeader(onBack = onBack)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
        ) {
            item {
                Text("SZCZEGÓŁY TRENINGU", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text(entry.planTitle, Modifier.padding(top = 5.dp), color = colors.onBackground, fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
                Text(
                    SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm", Locale.forLanguageTag("pl-PL")).format(Date(entry.completedAt)).replaceFirstChar { it.uppercase(Locale.forLanguageTag("pl-PL")) },
                    Modifier.padding(top = 5.dp),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
                Card(Modifier.fillMaxWidth().padding(top = 17.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("CZAS TRENINGU", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(formatMinutes(entry.durationMinutes), Modifier.padding(top = 5.dp), color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (entry.plan == null) {
                    EmptyCard("Ten trening pochodzi ze starszego wpisu historii. Jego plan nie był tam zapisywany, więc nie da się odtworzyć tych samych ćwiczeń.", Modifier.padding(top = 16.dp))
                } else {
                    Text("ĆWICZENIA", Modifier.padding(top = 22.dp, bottom = 4.dp), color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text(exerciseCountLabel(entry.plan.exercises.size), color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            entry.plan?.let { plan ->
                itemsIndexed(plan.exercises) { index, exercise -> ExercisePlanCard(index, exercise) }
                item {
                    if (plan.prompt.isNotBlank()) {
                        Text("OPIS TRENINGU", Modifier.padding(top = 17.dp, bottom = 6.dp), color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(plan.prompt, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        }
        if (entry.plan != null) {
            Button(
                onClick = { if (hasActiveSession) confirmReplaceSession = true else onRepeat() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(52.dp),
                shape = RoundedCornerShape(15.dp),
            ) {
                Icon(Icons.Default.Replay, null)
                Text("  Powtórz ten trening", fontWeight = FontWeight.Bold)
            }
        }
    }
    if (confirmReplaceSession) {
        AlertDialog(
            onDismissRequest = { confirmReplaceSession = false },
            title = { Text("Zastąpić bieżący trening?") },
            text = { Text("Masz niezakończoną sesję. Jej zapisany postęp zostanie zastąpiony treningiem z historii.") },
            confirmButton = {
                TextButton(onClick = { confirmReplaceSession = false; onRepeat() }) { Text("Powtórz trening") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplaceSession = false }) { Text("Anuluj") }
            },
        )
    }
}

