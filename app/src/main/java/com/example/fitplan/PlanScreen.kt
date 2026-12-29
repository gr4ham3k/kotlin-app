package com.example.fitplan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PlanScreen(plan: Plan, saved: Boolean, hasActiveSession: Boolean, onBack: () -> Unit, onSettings: () -> Unit, onSave: () -> Unit, onEditPrompt: () -> Unit, onStart: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        AppHeader(onBack = onBack, onSettings = onSettings)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
            item {
                Surface(shape = RoundedCornerShape(20.dp), color = colors.secondaryContainer) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.TaskAlt, null, modifier = Modifier.size(16.dp), tint = colors.primary)
                        Text("  Plan gotowy", color = colors.onSecondaryContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(plan.title, color = colors.onBackground, fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
                        Text("Dopasowany do Twojego celu", Modifier.padding(top = 4.dp), color = colors.onSurfaceVariant, fontSize = 13.sp)
                        plan.metricUnits?.let { metric ->
                            Text("Jednostki planu: ${workoutUnitExamples(metric)}", Modifier.padding(top = 3.dp), color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    IconButton(onClick = onSave) { Icon(if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (saved) "Usuń z zapisanych" else "Zapisz plan", tint = colors.primary) }
                }
                Card(Modifier.fillMaxWidth().padding(top = 17.dp, bottom = 20.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("TWÓJ CEL", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                        Text(plan.prompt, Modifier.padding(top = 7.dp), color = colors.onSurface, fontSize = 13.sp, lineHeight = 18.sp)
                        Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            PlanFact("CEL", plan.goal); PlanFact("POZIOM", plan.level); PlanFact("CZAS", "${plan.minutes} min")
                        }
                    }
                }
                SectionHeading("Plan ćwiczeń", exerciseCountLabel(plan.exercises.size))
            }
            itemsIndexed(plan.exercises) { index, exercise -> ExercisePlanCard(index, exercise) }
        }
        OutlinedButton(
            onClick = onEditPrompt,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 5.dp, end = 20.dp).height(46.dp),
            shape = RoundedCornerShape(15.dp),
        ) {
            Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp))
            Text("  Zmień opis i wygeneruj ponownie")
        }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(54.dp), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Default.PlayArrow, null); Text(if (hasActiveSession) "  Wznów trening" else "  Rozpocznij trening", fontWeight = FontWeight.Bold) }
    }
}

@Composable
internal fun PlanFact(label: String, value: String) {
    Column(Modifier.widthIn(max = 110.dp)) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, fontWeight = FontWeight.Bold); Text(value, Modifier.padding(top = 3.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
internal fun ExercisePlanCard(index: Int, exercise: Exercise) {
    val colors = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth().padding(top = 9.dp), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant) { Text("${index + 1}", Modifier.padding(horizontal = 12.dp, vertical = 10.dp), color = colors.primary, fontWeight = FontWeight.Bold) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(exercise.name, color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(exercise.detail, Modifier.padding(top = 3.dp), color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                Text("${setCountLabel(exercise.sets)}  ·  ${exercise.reps}", Modifier.padding(top = 7.dp), color = colors.onSurface, fontSize = 11.sp)
                exercise.load?.let { Text("Obciążenie startowe: $it", Modifier.padding(top = 3.dp), color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                Text("Odpoczynek ${exercise.rest} s", Modifier.padding(top = 3.dp), color = colors.primary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
internal fun WorkoutScreen(exercise: Exercise, index: Int, total: Int, checked: Set<Int>, timer: Int, running: Boolean, onToggleSet: (Int) -> Unit, onTimer: () -> Unit, onResetTimer: () -> Unit, onCompleteAllSets: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit, onPauseTimer: () -> Unit, onExit: () -> Unit, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var showExitConfirmation by remember { mutableStateOf(false) }
    val requestExit = {
        onPauseTimer()
        showExitConfirmation = true
    }
    Column(Modifier.fillMaxSize()) {
        AppHeader(onBack = requestExit, onSettings = onSettings)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
        ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = requestExit) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, null, modifier = Modifier.size(18.dp))
                Text("  Opuść trening")
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Ćwiczenie ${index + 1} z $total", Modifier.weight(1f), color = colors.onSurfaceVariant, fontSize = 13.sp)
            Text("${((index + 1) * 100 / total)}%", color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        LinearProgressIndicator(progress = { (index + 1) / total.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), color = colors.primary, trackColor = colors.surfaceVariant)
        Card(Modifier.fillMaxWidth().padding(vertical = 13.dp), shape = RoundedCornerShape(23.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
            Column(Modifier.padding(19.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Verified, null, tint = colors.primary, modifier = Modifier.size(16.dp)); Text("  WSKAZÓWKA TECHNICZNA", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                Text("ĆWICZENIE ${"%02d".format(index + 1)}", Modifier.padding(top = 18.dp), color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text(exercise.name, Modifier.padding(top = 5.dp), color = colors.onSurface, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text(exercise.description, Modifier.padding(top = 8.dp), color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                Text("${setCountLabel(exercise.sets)}  ·  ${exercise.reps}", Modifier.padding(top = 14.dp), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                exercise.load?.let { Text("Obciążenie startowe: $it", Modifier.padding(top = 5.dp), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("TWOJE SERIE", Modifier.weight(1f), color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            TextButton(onClick = onCompleteAllSets, enabled = checked.size < exercise.sets) {
                Text(if (checked.size < exercise.sets) "Zaznacz wszystkie" else "Wszystkie gotowe")
            }
        }
        (1..exercise.sets).forEach { setNo ->
            val done = setNo in checked
            Card(onClick = { onToggleSet(setNo) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = if (done) colors.secondaryContainer else colors.surface)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = if (done) colors.primary else colors.surfaceVariant, modifier = Modifier.size(36.dp)) { Box(contentAlignment = Alignment.Center) { if (done) Icon(Icons.Default.Check, null, tint = colors.onPrimary, modifier = Modifier.size(19.dp)) else Text("$setNo", color = colors.onSurface, fontWeight = FontWeight.Bold) } }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) { Text("Seria $setNo", color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(if (done) "Wykonana" else "Do wykonania", color = colors.onSurfaceVariant, fontSize = 11.sp) }
                    Text(exercise.reps, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        }
        Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("CZAS PRZERWY", color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp); Text("%02d:%02d".format(timer / 60, timer % 60), Modifier.padding(top = 3.dp), color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                FilledTonalButton(onClick = onTimer, shape = RoundedCornerShape(12.dp)) {
                    Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, null)
                    Text(if (running) "  Pauza" else if (timer in 1 until exercise.rest) "  Wznów" else "  Start", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                IconButton(onClick = onResetTimer, modifier = Modifier.size(44.dp)) { Icon(Icons.Default.RestartAlt, "Resetuj timer") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (index > 0) {
                OutlinedButton(onClick = onPrevious, modifier = Modifier.weight(0.85f).height(51.dp), shape = RoundedCornerShape(15.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    Text(" Wstecz", fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onNext,
                enabled = checked.size == exercise.sets,
                modifier = Modifier.weight(1.15f).height(51.dp),
                shape = RoundedCornerShape(15.dp),
            ) {
                Text(if (index == total - 1) "Zakończ trening" else "Następne ćwiczenie", fontWeight = FontWeight.Bold)
                Icon(if (index == total - 1) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.padding(start = 7.dp))
            }
        }
    }
    if (showExitConfirmation) {
        AlertDialog(
            onDismissRequest = { showExitConfirmation = false },
            title = { Text("Opuścić trening?") },
            text = { Text("Zapiszemy postęp, aby można było wznowić trening później.") },
            confirmButton = {
                TextButton(onClick = { showExitConfirmation = false; onExit() }) { Text("Opuść trening") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmation = false }) { Text("Wróć do treningu") }
            },
        )
    }
}

