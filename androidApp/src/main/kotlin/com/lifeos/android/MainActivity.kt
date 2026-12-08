package com.lifeos.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.lifeos.android.notifications.AndroidNotificationScheduler
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.ui.LifeOSTheme
import com.lifeos.feature.dashboard.DashboardScreen
import com.lifeos.feature.fasting.FastingScreen
import com.lifeos.feature.hometasks.HomeTasksScreen
import com.lifeos.feature.routine.RoutineScreen
import com.lifeos.feature.weightdiet.WeightDietScreen

private enum class AndroidTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Főoldal", Icons.Default.Dashboard),
    HOME("Lakás", Icons.Default.Home),
    WEIGHT("Fogyás", Icons.Default.MonitorWeight),
    FASTING("Böjt", Icons.Default.Timer),
    ROUTINE("Rutin", Icons.Default.CheckCircle)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        LifeOSDatabase.init(sqlDriver = AndroidSqlDriver(applicationContext), scheduler = AndroidNotificationScheduler(applicationContext))

        setContent {
            AndroidAppRoot()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }
}

@Composable
private fun AndroidAppRoot() {
    var selectedTab by remember { mutableStateOf(AndroidTab.DASHBOARD) }

    LifeOSTheme {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    AndroidTab.entries.forEach { tab ->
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
                    AndroidTab.DASHBOARD -> DashboardScreen()
                    AndroidTab.HOME -> HomeTasksScreen()
                    AndroidTab.WEIGHT -> WeightDietScreen()
                    AndroidTab.FASTING -> FastingScreen()
                    AndroidTab.ROUTINE -> RoutineScreen()
                }
            }
        }
    }
}