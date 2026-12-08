package com.lifeos.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.ui.LifeOSTheme
import com.lifeos.feature.dashboard.DashboardScreen
import com.lifeos.feature.fasting.FastingScreen
import com.lifeos.feature.hometasks.HomeTasksScreen
import com.lifeos.feature.routine.RoutineScreen
import com.lifeos.feature.weightdiet.WeightDietScreen

private enum class AppTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Főoldal", Icons.Default.Dashboard),
    HOME("Lakás", Icons.Default.Home),
    WEIGHT("Fogyás", Icons.Default.MonitorWeight),
    FASTING("Böjt", Icons.Default.Timer),
    ROUTINE("Rutin", Icons.Default.CheckCircle)
}

@Composable
private fun LifeOSAppRoot() {
    var selectedTab by remember { mutableStateOf(AppTab.DASHBOARD) }

    LifeOSTheme {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                when (selectedTab) {
                    AppTab.DASHBOARD -> DashboardScreen()
                    AppTab.HOME -> HomeTasksScreen()
                    AppTab.WEIGHT -> WeightDietScreen()
                    AppTab.FASTING -> FastingScreen()
                    AppTab.ROUTINE -> RoutineScreen()
                }
            }
        }
    }
}

fun main() {
    LifeOSDatabase.init(sqlDriver = JdbcSqlDriver())
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "LifeOS (Windows Dev)",
            state = rememberWindowState(width = 412.dp, height = 850.dp)
        ) {
            LifeOSAppRoot()
        }
    }
}