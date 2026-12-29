package com.example.fitplan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun EmptyCard(text: String, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Text(text, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp) }
}

@Composable
internal fun BottomNavigationBar(page: Page, onPage: (Page) -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(containerColor = colors.surface, tonalElevation = 4.dp) {
        val items = listOf(Triple(Page.HOME, Icons.Default.Home, "Strona główna"), Triple(Page.PLANS, Icons.AutoMirrored.Filled.Assignment, "Moje plany"), Triple(Page.STATS, Icons.Default.BarChart, "Statystyki"))
        items.forEach { (target, icon, label) -> NavigationBarItem(
            selected = page == target, onClick = { onPage(target) },
            icon = { Icon(icon, contentDescription = label) }, label = { Text(label, fontSize = 10.sp, maxLines = 1) },
            colors = NavigationBarItemDefaults.colors(selectedIconColor = colors.primary, selectedTextColor = colors.primary, indicatorColor = colors.secondaryContainer, unselectedIconColor = colors.onSurfaceVariant, unselectedTextColor = colors.onSurfaceVariant),
        ) }
    }
}

