package com.lifeos.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.database.RoutineTimeStatus
import com.lifeos.core.ui.LifeOSCard
import com.lifeos.core.ui.ScreenTitle
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

@Composable
fun DashboardScreen() {
    val homeTasks by LifeOSDatabase.homeTasks.collectAsState()
    val weightEntries by LifeOSDatabase.weightEntries.collectAsState()
    val routineItems by LifeOSDatabase.routineItems.collectAsState()
    val completedRoutineIds by LifeOSDatabase.todayCompletedRoutineIds.collectAsState()
    val streak by LifeOSDatabase.routineStreak.collectAsState()
    val activeFast by LifeOSDatabase.activeFast.collectAsState()

    val today = remember { LocalDate.now().toEpochDay() }
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            delay(15_000L)
        }
    }

    LaunchedEffect(activeFast) {
        while (activeFast != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val overdueTasks = homeTasks.filter { it.isOverdue(today) }
    val latestWeight = weightEntries.firstOrNull()
    val weighedToday = latestWeight?.epochDay == today
    val movingAvg7 = if (weightEntries.isEmpty()) null else weightEntries.take(7).map { it.weightKg }.average()

    val mandatoryRoutines = routineItems.filter { it.isMandatory }
    val targetRoutines = if (mandatoryRoutines.isNotEmpty()) mandatoryRoutines else routineItems
    val completedTargetRoutines = targetRoutines.count { completedRoutineIds.contains(it.id) }

    val urgentRoutines = routineItems.filter { item ->
        !completedRoutineIds.contains(item.id) &&
            (item.timeStatus(nowTime) == RoutineTimeStatus.DUE_NOW ||
                item.timeStatus(nowTime) == RoutineTimeStatus.OVERDUE)
    }

    val totalPoints = targetRoutines.size + 2
    val earnedPoints = completedTargetRoutines +
        (if (weighedToday) 1 else 0) +
        (if (homeTasks.isNotEmpty() && overdueTasks.isEmpty()) 1 else 0)
    val dailyScore = if (totalPoints == 0) 0f else (earnedPoints.toFloat() / totalPoints.toFloat()).coerceIn(0f, 1f)
    val scorePercent = (dailyScore * 100).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            ScreenTitle(
                title = "Áttekintés",
                subtitle = "Napi fókusz és összesített státusz"
            )
        }

        // 1. Napi Zárás + Streak
        item {
            LifeOSCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Napi Zárás",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val fireColor = when {
                                streak.completedToday -> MaterialTheme.colorScheme.primary
                                streak.current > 0 -> Color(0xFFFBBF24)
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            }
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = fireColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${streak.current} napos lánc (rekord: ${streak.best})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = fireColor
                            )
                        }
                    }

                    Text(
                        text = "$scorePercent%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            scorePercent >= 80 -> MaterialTheme.colorScheme.primary
                            scorePercent >= 40 -> Color(0xFFFBBF24)
                            else -> MaterialTheme.colorScheme.error
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { dailyScore },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Rutin: $completedTargetRoutines/${targetRoutines.size} • Súlymérés: ${if (weighedToday) "OK" else "Hiányzik"} • Lakás: ${if (overdueTasks.isEmpty()) "Rendben" else "${overdueTasks.size} sürgős"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                )
            }
        }

        // 2. Aktív böjt időzítő (élő)
        activeFast?.let { fast ->
            item {
                val elapsedMillis = (nowMillis - fast.startEpochMillis).coerceAtLeast(0L)
                val targetMillis = fast.targetHours * 3_600_000L
                val progress = (elapsedMillis.toFloat() / targetMillis.toFloat()).coerceIn(0f, 1f)
                val isGoalReached = elapsedMillis >= targetMillis
                val remainingMillis = (targetMillis - elapsedMillis).coerceAtLeast(0L)
                val overtimeMillis = (elapsedMillis - targetMillis).coerceAtLeast(0L)
                val accentColor = if (isGoalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

                LifeOSCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Timer,
                                contentDescription = "Aktív böjt",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Aktív böjt (${fast.protocolName})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                        }
                        Text(
                            text = formatDuration(elapsedMillis),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isGoalReached) {
                                "Cél elérve (+${formatDurationShort(overtimeMillis)})"
                            } else {
                                "Hátra: ${formatDurationShort(remainingMillis)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isGoalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                        Button(
                            onClick = { LifeOSDatabase.endActiveFast() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isGoalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isGoalReached) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lezárás")
                        }
                    }
                }
            }
        }

        // 3. Aktuális és csúszásban lévő időzített rutinok
        if (urgentRoutines.isNotEmpty()) {
            item {
                val hasOverdue = urgentRoutines.any { it.timeStatus(nowTime) == RoutineTimeStatus.OVERDUE }
                LifeOSCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (hasOverdue) MaterialTheme.colorScheme.error else Color(0xFFFBBF24),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Most aktuális rutinok (${urgentRoutines.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasOverdue) MaterialTheme.colorScheme.error else Color(0xFFFBBF24)
                        )
                    }
                    Spacer(Modifier.height(8.dp))

                    urgentRoutines.forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        val isOverdue = item.timeStatus(nowTime) == RoutineTimeStatus.OVERDUE
                        val timeStr = item.formattedTime() ?: ""

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (isOverdue) "$timeStr • Csúszásban" else "$timeStr • Aktuális",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverdue) MaterialTheme.colorScheme.error else Color(0xFFFBBF24)
                                )
                            }
                            Button(
                                onClick = { LifeOSDatabase.toggleRoutineToday(item.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Kész")
                            }
                        }
                    }
                }
            }
        }

        // 4. Sürgős lakásfeladatok
        item {
            LifeOSCard {
                Text(
                    text = "Sürgős lakásfeladatok (${overdueTasks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (overdueTasks.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))

                if (homeTasks.isEmpty()) {
                    Text(
                        text = "Nincs még felvett feladat. Nyisd meg a Lakás fület a kezdéshez.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                } else if (overdueTasks.isEmpty()) {
                    Text(
                        text = "Minden rendben a lakásban, nincs lejárt feladat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                } else {
                    overdueTasks.take(4).forEachIndexed { idx, task ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        val daysLeft = task.daysRemaining(today)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (daysLeft < 0) "${-daysLeft} napja lejárt" else "Ma esedékes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (daysLeft < 0) MaterialTheme.colorScheme.error else Color(0xFFFBBF24)
                                )
                            }
                            Button(
                                onClick = { LifeOSDatabase.markHomeTaskDone(task.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Kész")
                            }
                        }
                    }
                }
            }
        }

        // 5. Fogyás trend
        item {
            LifeOSCard {
                Text(
                    text = "Fogyás trend",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                if (latestWeight == null) {
                    Text(
                        text = "Még nincs rögzített súlyadat. A Fogyás fülön add meg a mai mérést.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Utolsó mérés", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", latestWeight.weightKg)} kg" + (latestWeight.bodyFatPercent?.let { " • ${String.format(Locale.US, "%.1f", it)}%" } ?: ""),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("7 napos átlag", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                            Text(
                                text = movingAvg7?.let { "${String.format(Locale.US, "%.1f", it)} kg" } ?: "–",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (!weighedToday) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "A mai súlymérés még hiányzik.",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
            }
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalSec = millis / 1000
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return String.format("%02d:%02d:%02d", hours, minutes, seconds)
}

private fun formatDurationShort(millis: Long): String {
    val totalMin = millis / 60_000
    val hours = totalMin / 60
    val minutes = totalMin % 60
    return "${hours}ó ${minutes}p"
}