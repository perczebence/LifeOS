package com.lifeos.feature.hometasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.lifeos.core.database.HomeTask
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.ui.LifeOSCard
import com.lifeos.core.ui.ScreenTitle
import java.time.LocalDate

@Composable
fun HomeTasksScreen() {
    val tasks by LifeOSDatabase.homeTasks.collectAsState()
    val today = remember { LocalDate.now().toEpochDay() }

    var showAddDialog by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<HomeTask?>(null) }
    var taskToDelete by remember { mutableStateOf<HomeTask?>(null) }

    val overdueCount = tasks.count { it.isOverdue(today) }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Új feladat")
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                ScreenTitle(
                    title = "Lakás",
                    subtitle = if (tasks.isEmpty()) {
                        "Intervallum alapú takarítás és karbantartás"
                    } else {
                        "$overdueCount sürgős / ${tasks.size} aktív feladat"
                    }
                )

                if (tasks.isEmpty()) {
                    EmptyHomeTasksState(
                        onAddClick = { showAddDialog = true },
                        onLoadDefaults = {
                            LifeOSDatabase.addHomeTask("Porszívózás", 4, "Nappali")
                            LifeOSDatabase.addHomeTask("Fürdőszoba takarítás", 7, "Fürdő")
                            LifeOSDatabase.addHomeTask("Konyhapult és tűzhely", 3, "Konyha")
                            LifeOSDatabase.addHomeTask("Felmosás", 7, "Általános")
                            LifeOSDatabase.addHomeTask("Ágyneműcsere", 14, "Háló")
                        }
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        items(tasks, key = { it.id }) { task ->
                            HomeTaskItemCard(
                                task = task,
                                todayEpochDay = today,
                                onDone = { LifeOSDatabase.markHomeTaskDone(task.id) },
                                onEditRequest = { taskToEdit = task },
                                onDeleteRequest = { taskToDelete = task }
                            )
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            HomeTaskOverlayDialog(
                initialTask = null,
                onDismiss = { showAddDialog = false },
                onConfirm = { title, interval, category ->
                    LifeOSDatabase.addHomeTask(title, interval, category)
                    showAddDialog = false
                }
            )
        }

        taskToEdit?.let { editing ->
            HomeTaskOverlayDialog(
                initialTask = editing,
                onDismiss = { taskToEdit = null },
                onConfirm = { title, interval, category ->
                    LifeOSDatabase.updateHomeTask(editing.id, title, interval, category)
                    taskToEdit = null
                }
            )
        }

        taskToDelete?.let { task ->
            OverlayConfirmDialog(
                title = "Feladat törlése",
                message = "Biztosan törlöd ezt a feladatot: \"${task.title}\"?",
                confirmLabel = "Törlés",
                isDestructive = true,
                onDismiss = { taskToDelete = null },
                onConfirm = {
                    LifeOSDatabase.deleteHomeTask(task.id)
                    taskToDelete = null
                }
            )
        }
    }
}

@Composable
private fun EmptyHomeTasksState(
    onAddClick: () -> Unit,
    onLoadDefaults: () -> Unit
) {
    LifeOSCard {
        Text(
            text = "Még nincs felvett lakásfeladat",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Adj hozzá saját rotációs feladatokat, vagy tölts be 5 alapértelmezett takarítási ciklust egy kattintással.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onLoadDefaults) {
                Text("Alapcsomag betöltése")
            }
            OutlinedButton(onClick = onAddClick) {
                Text("Új feladat")
            }
        }
    }
}

@Composable
private fun HomeTaskItemCard(
    task: HomeTask,
    todayEpochDay: Long,
    onDone: () -> Unit,
    onEditRequest: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val daysLeft = task.daysRemaining(todayEpochDay)
    val accentColor = when {
        daysLeft < 0 -> MaterialTheme.colorScheme.error
        daysLeft == 0 -> Color(0xFFFBBF24)
        else -> MaterialTheme.colorScheme.primary
    }

    val statusText = when {
        daysLeft < 0 -> "${-daysLeft} napja lejárt"
        daysLeft == 0 -> "Ma esedékes"
        daysLeft == 1 -> "Holnap esedékes"
        else -> "$daysLeft nap múlva"
    }

    val elapsed = (todayEpochDay - task.lastDoneEpochDay).coerceAtLeast(0).toFloat()
    val progress = (elapsed / task.intervalDays.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (daysLeft <= 0) BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)) else null
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${task.category} • ${task.intervalDays} naponta",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEditRequest, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Szerkesztés",
                            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDeleteRequest, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Törlés",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = onDone,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (daysLeft <= 0) accentColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (daysLeft <= 0) Color(0xFF0F1115) else MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kész")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            Spacer(Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeTaskOverlayDialog(
    initialTask: HomeTask?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, intervalDays: Int, category: String) -> Unit
) {
    val isEdit = initialTask != null
    var title by remember(initialTask) { mutableStateOf(initialTask?.title ?: "") }
    var intervalText by remember(initialTask) { mutableStateOf((initialTask?.intervalDays ?: 7).toString()) }
    var category by remember(initialTask) { mutableStateOf(initialTask?.category ?: "Általános") }

    val quickIntervals = listOf(2, 3, 4, 7, 14, 30)
    val categories = listOf("Általános", "Konyha", "Fürdő", "Nappali", "Háló", "Karbantartás")
    val interval = intervalText.toIntOrNull() ?: 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isEdit) "Feladat szerkesztése" else "Új lakásfeladat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Feladat neve (pl. Porszívózás)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { input -> intervalText = input.filter { it.isDigit() } },
                    label = { Text("Ismétlődés (nap)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickIntervals.forEach { days ->
                        FilterChip(
                            selected = intervalText == days.toString(),
                            onClick = { intervalText = days.toString() },
                            label = { Text("${days}n") }
                        )
                    }
                }

                Text("Kategória", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Mégse")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(title, interval, category) },
                        enabled = title.isNotBlank() && interval > 0
                    ) {
                        Text(if (isEdit) "Mentés" else "Hozzáadás")
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Mégse")
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = onConfirm,
                        colors = if (isDestructive) {
                            ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        } else {
                            ButtonDefaults.textButtonColors()
                        }
                    ) {
                        Text(confirmLabel)
                    }
                }
            }
        }
    }
}