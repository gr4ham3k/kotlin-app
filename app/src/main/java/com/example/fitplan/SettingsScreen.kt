package com.example.fitplan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsScreen(dark: Boolean, onDark: (Boolean) -> Unit, metric: Boolean, onMetric: (Boolean) -> Unit, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    Column(Modifier.fillMaxSize()) {
        AppHeader(onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 22.dp)) {
            item {
                Text("DOPASUJ APLIKACJĘ", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Ustawienia", Modifier.padding(top = 5.dp, bottom = 20.dp), color = colors.onBackground, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                SettingsGroup("Wygląd") {
                    SettingsSwitch(Icons.Default.DarkMode, "Motyw aplikacji", if (dark) "Ciemny" else "Jasny", dark, onDark)
                }
                SettingsGroup("Trening") {
                    SettingsUnitChoice(metric, onMetric)
                }
                SettingsGroup("Informacje") {
                    SettingsInfo(Icons.Default.Info, "Informacje o aplikacji", "Wersja 1.0") { dialog = SettingsDialog.ABOUT }
                    HorizontalDivider(Modifier.padding(start = 55.dp), color = colors.outlineVariant)
                    SettingsInfo(Icons.Default.Shield, "Prywatność", "Jak aplikacja wykorzystuje dane") { dialog = SettingsDialog.PRIVACY }
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(shape = RoundedCornerShape(13.dp), color = colors.primary) { Icon(Icons.Default.Bolt, null, Modifier.padding(8.dp).size(21.dp), tint = colors.onPrimary) }
                    Text("FitPlan", Modifier.padding(top = 8.dp), color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Trenuj mądrze. Czuj się lepiej.", color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
    }
    dialog?.let { kind ->
        val isAbout = kind == SettingsDialog.ABOUT
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(if (isAbout) "O aplikacji FitPlan" else "Prywatność danych") },
            text = {
                Text(
                    if (isAbout) "FitPlan  ·  wersja 1.0\nAplikacja do tworzenia i wykonywania planów treningowych z pomocą Gemini."
                    else "Opis treningu jest wysyłany do Gemini przez Firebase AI Logic, aby utworzyć plan. Opis, plan, historia i aktywna sesja są przechowywane w pamięci aplikacji na tym urządzeniu."
                )
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Zamknij") } },
        )
    }
}

@Composable
internal fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(title, Modifier.padding(top = 16.dp, bottom = 8.dp), color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.surface), content = content)
}

@Composable
internal fun SettingsSwitch(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(21.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.sp) }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
internal fun SettingsInfo(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(21.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.sp) }
        Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun SettingsUnitChoice(metric: Boolean, onMetric: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Straighten, null, tint = colors.primary, modifier = Modifier.size(21.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text("Jednostki treningowe", color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text("Nowe plany AI: ${workoutUnitExamples(metric)}", color = colors.onSurfaceVariant, fontSize = 11.sp)
        }
        Box {
            OutlinedButton(onClick = { expanded = true }, shape = RoundedCornerShape(12.dp)) {
                Text(if (metric) "Metryczne" else "Imperialne")
                Icon(Icons.Default.ExpandMore, null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("Metryczne  ·  kg, km, cm") },
                    onClick = { onMetric(true); expanded = false },
                )
                DropdownMenuItem(
                    text = { Text("Imperialne  ·  lb, mi, ft/in") },
                    onClick = { onMetric(false); expanded = false },
                )
            }
        }
    }
}

private enum class SettingsDialog { ABOUT, PRIVACY }

