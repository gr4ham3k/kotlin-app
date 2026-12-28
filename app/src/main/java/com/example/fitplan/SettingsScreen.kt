package com.example.fitplan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsScreen(dark: Boolean, onDark: (Boolean) -> Unit, metric: Boolean, onMetric: (Boolean) -> Unit, notifications: Boolean, onNotifications: (Boolean) -> Unit, reminders: Boolean, onReminders: (Boolean) -> Unit, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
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
                    SettingsSwitch(Icons.Default.Straighten, "Jednostki treningowe", if (metric) "Metryczne" else "Imperialne", metric, onMetric)
                }
                SettingsGroup("Powiadomienia") {
                    SettingsSwitch(Icons.Default.Notifications, "Powiadomienia", "Wiadomości i aktualizacje", notifications, onNotifications)
                    HorizontalDivider(Modifier.padding(start = 55.dp), color = colors.outlineVariant)
                    SettingsSwitch(Icons.Default.Alarm, "Przypomnienia o treningu", "30 min przed treningiem", reminders, onReminders)
                }
                SettingsGroup("Informacje") {
                    SettingsInfo(Icons.Default.Info, "Informacje o aplikacji", "Wersja 1.0.0")
                    HorizontalDivider(Modifier.padding(start = 55.dp), color = colors.outlineVariant)
                    SettingsInfo(Icons.Default.Shield, "Prywatność", "Polityka prywatności")
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(shape = RoundedCornerShape(13.dp), color = colors.primary) { Icon(Icons.Default.Bolt, null, Modifier.padding(8.dp).size(21.dp), tint = colors.onPrimary) }
                    Text("FitPlan", Modifier.padding(top = 8.dp), color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Trenuj mądrze. Czuj się lepiej.", color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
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
internal fun SettingsInfo(icon: ImageVector, title: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(21.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.sp) }
        Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant)
    }
}

