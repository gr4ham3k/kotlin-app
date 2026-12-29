package com.example.fitplan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun HomeScreen(
    prompt: String, onPrompt: (String) -> Unit, history: List<WorkoutHistoryEntry>, plan: Plan, hasPlan: Boolean,
    hasActiveSession: Boolean, generating: Boolean, error: String?, onSettings: () -> Unit, onPlans: () -> Unit, onStats: () -> Unit, onStart: () -> Unit, onGenerate: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(bottom = 22.dp)) {
        item { AppHeader(onSettings = onSettings) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(todayLabel(), color = colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Text("Cześć! Gotowy na trening?", Modifier.padding(top = 7.dp, bottom = 18.dp), color = colors.onBackground, fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
                    Column(Modifier.background(Brush.linearGradient(listOf(Color(0xFF2A2139), colors.surfaceVariant))).padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, null, tint = colors.primary, modifier = Modifier.size(17.dp))
                            Text("  PLANER AI", color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        }
                        Text("Trenuj mądrze z AI", Modifier.padding(top = 10.dp), color = colors.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Opisz, jak chcesz trenować, a AI przygotuje plan dopasowany do Ciebie.", Modifier.padding(top = 5.dp, bottom = 14.dp), color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                        OutlinedTextField(
                            value = prompt, onValueChange = { onPrompt(it.take(240)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                            placeholder = { Text("Np. 30-minutowy trening całego ciała w domu, bez sprzętu…", fontSize = 13.sp, lineHeight = 18.sp) },
                            leadingIcon = { Icon(Icons.Default.EditNote, null) },
                            supportingText = { Text("${prompt.length}/240", Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End) },
                            shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.primary, unfocusedBorderColor = colors.outline),
                        )
                        Text("PRZYKŁADOWE TRENINGI", Modifier.padding(top = 5.dp, bottom = 8.dp), color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("Trening w domu", "Siła i mięśnie", "Szybkie cardio").forEach { example ->
                                SuggestionChip(onClick = { onPrompt(examplePrompt(example)) }, label = { Text(example, fontSize = 10.sp, maxLines = 1) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp))
                            }
                        }
                        if (error != null) Text(error, Modifier.fillMaxWidth().padding(top = 10.dp), color = colors.error, fontSize = 12.sp, lineHeight = 17.sp)
                        Button(onClick = onGenerate, enabled = prompt.isNotBlank() && !generating, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(50.dp), shape = RoundedCornerShape(15.dp)) {
                            if (generating) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Text("  Przygotowuję plan…", fontWeight = FontWeight.Bold) }
                            else { Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp)); Text("  Generuj plan", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionCard(Icons.Default.CalendarMonth, "Moje plany", "Plan i historia treningów", onPlans)
                ActionCard(Icons.Default.PlayArrow, if (hasActiveSession) "Wznów trening" else "Rozpocznij trening", if (hasPlan) plan.title else "Trening całego ciała", onStart)
            }
        }
        item {
            SectionHeading("Twoja aktywność", "Szczegóły", onStats, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(Icons.Default.TaskAlt, "${history.size}", "ukończonych treningów", Modifier.weight(1f))
                MetricCard(Icons.Default.Schedule, formatHours(history.sumOf { it.durationMinutes }), "czasu treningu", Modifier.weight(1f))
            }
        }
        item {
            SectionHeading("Ostatni trening", "Historia", onPlans, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp))
            val latest = history.lastOrNull()
            if (latest != null) HistoryCard(latest, Modifier.padding(horizontal = 20.dp))
            else EmptyCard("Ukończony trening pojawi się tutaj. Możesz wygenerować własny plan powyżej.", Modifier.padding(horizontal = 20.dp))
        }
    }
}

internal fun examplePrompt(value: String) = when (value) {
    "Trening w domu" -> "30-minutowy trening całego ciała w domu, bez sprzętu"
    "Siła i mięśnie" -> "Trening siłowy na budowę mięśni z hantlami"
    else -> "20-minutowy trening cardio bez sprzętu"
}

