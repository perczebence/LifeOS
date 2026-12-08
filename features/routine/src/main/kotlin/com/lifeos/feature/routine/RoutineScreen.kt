package com.lifeos.feature.routine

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.database.RoutineItem
import com.lifeos.core.database.RoutineTimeStatus
import com.lifeos.core.ui.LifeOSCard
import com.lifeos.core.ui.ScreenTitle
import kotlinx.coroutines.delay
import java.time.LocalTime

@Composable
fun RoutineScreen() {
    val items by LifeOSDatabase.routineItems.collectAsState()
    val completedIds by LifeOSDatabase.todayCompletedRoutineIds.collectAsState()
    val streak by LifeOSDatabase.routineStreak.collectAsState()

    var now by remember { mutableStateOf(LocalTime.now()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<RoutineItem?>(null) }
    var itemToDelete by remember { mutableStateOf<RoutineItem?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(15_000L)
        }
    }

    val doneCount = items.count { completedIds.contains(it.id) }
    val progress = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size.toFloat()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Új rutin")
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScreenTitle(
                    title = "Napi Rutin",
                    subtitle = if (items.isEmpty()) {
                        "Kötelező és időzített napi elemek"
                    } else {
                        "$doneCount / ${items.size} kész ma (${(progress * 100).toInt()}%)"
                    }
                )

                if (items.isNotEmpty()) {
                    val fireColor = when {
                        streak.completedToday -> MaterialTheme.colorScheme.primary
                        streak.current > 0 -> Color(0xFFFBBF24)
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    }

                    LifeOSCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = fireColor,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${streak.current} napos lánc",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = fireColor
                                    )
                                    Text(
                                        text = if (streak.completedToday) {
                                            "Mai kötelezők teljesítve"
                                        } else {
                                            "Pipáld ki a kötelezőket a lánc növeléséhez"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Rekord",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                Text(
                                    text = "${streak.best} nap",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }

                if (items.isEmpty()) {
                    LifeOSCard {
                        Text(
                            text = "Még nincs beállított napi rutin",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Adj hozzá saját napi szokásokat pontos időponttal vagy egész naposként, esetleg tölts be egy induló csomagot.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                LifeOSDatabase.addRoutineItem("Reggeli súlymérés", true, 7, 0)
                                LifeOSDatabase.addRoutineItem("Keto / étkezési ablak tartása", true, null, null)
                                LifeOSDatabase.addRoutineItem("10 perc gyors rendrakás", true, 18, 30)
                                LifeOSDatabase.addRoutineItem("Napi mozgás / edzés", true, 19, 0)
                                LifeOSDatabase.addRoutineItem("Esti súlymérés", true, 20, 0)
                                LifeOSDatabase.addRoutineItem("Esti előkészület másnapra", false, 21, 30)
                            }) {
                                Text("Alapcsomag")
                            }
                            OutlinedButton(onClick = { showAddDialog = true }) {
                                Text("Új elem")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            val isDone = completedIds.contains(item.id)
                            RoutineItemCard(
                                item = item,
                                isDone = isDone,
                                now = now,
                                onToggle = { LifeOSDatabase.toggleRoutineToday(item.id) },
                                onEditRequest = { itemToEdit = item },
                                onDeleteRequest = { itemToDelete = item }
                            )
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            RoutineItemOverlayDialog(
                initialItem = null,
                onDismiss = { showAddDialog = false },
                onConfirm = { title, isMandatory, hour, minute ->
                    LifeOSDatabase.addRoutineItem(title, isMandatory, hour, minute)
                    showAddDialog = false
                }
            )
        }

        itemToEdit?.let { editing ->
            RoutineItemOverlayDialog(
                initialItem = editing,
                onDismiss = { itemToEdit = null },
                onConfirm = { title, isMandatory, hour, minute ->
                    LifeOSDatabase.updateRoutineItem(editing.id, title, isMandatory, hour, minute)
                    itemToEdit = null
                }
            )
        }

        itemToDelete?.let { item ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { itemToDelete = null }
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
                            text = "Rutin törlése",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Biztosan törlöd ezt az elemet: \"${item.title}\"?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { itemToDelete = null }) {
                                Text("Mégse")
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    LifeOSDatabase.deleteRoutineItem(item.id)
                                    itemToDelete = null
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Törlés")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineItemCard(
    item: RoutineItem,
    isDone: Boolean,
    now: LocalTime,
    onToggle: () -> Unit,
    onEditRequest: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val timeStatus = if (isDone) RoutineTimeStatus.ANYTIME else item.timeStatus(now)
    val timeStr = item.formattedTime()

    val statusColor = when (timeStatus) {
        RoutineTimeStatus.OVERDUE -> MaterialTheme.colorScheme.error
        RoutineTimeStatus.DUE_NOW -> Color(0xFFFBBF24)
        RoutineTimeStatus.UPCOMING -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        RoutineTimeStatus.ANYTIME -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    }

    val statusLabel = when {
        isDone && timeStr != null -> "$timeStr • Kész"
        timeStatus == RoutineTimeStatus.OVERDUE -> "$timeStr • Csúszásban"
        timeStatus == RoutineTimeStatus.DUE_NOW -> "$timeStr • Aktuális"
        timeStatus == RoutineTimeStatus.UPCOMING -> "$timeStr • Várakozik"
        else -> null
    }

    val border = when (timeStatus) {
        RoutineTimeStatus.OVERDUE -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
        RoutineTimeStatus.DUE_NOW -> BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.7f))
        else -> null
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = border
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = isDone, onCheckedChange = { onToggle() })
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isDone) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (isDone) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (item.isMandatory) "Kötelező" else "Opcionális",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.isMandatory) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            }
                        )
                        if (statusLabel != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = if (isDone) MaterialTheme.colorScheme.primary else statusColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (timeStatus == RoutineTimeStatus.OVERDUE || timeStatus == RoutineTimeStatus.DUE_NOW) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = if (isDone) MaterialTheme.colorScheme.primary else statusColor
                                )
                            }
                        }
                    }
                }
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
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineItemOverlayDialog(
    initialItem: RoutineItem?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, isMandatory: Boolean, dueHour: Int?, dueMinute: Int?) -> Unit
) {
    val isEdit = initialItem != null
    var title by remember(initialItem) { mutableStateOf(initialItem?.title ?: "") }
    var isMandatory by remember(initialItem) { mutableStateOf(initialItem?.isMandatory ?: true) }
    var hasTime by remember(initialItem) { mutableStateOf(initialItem?.hasSchedule ?: false) }
    var hourText by remember(initialItem) {
        mutableStateOf(initialItem?.dueHour?.toString()?.padStart(2, '0') ?: "07")
    }
    var minuteText by remember(initialItem) {
        mutableStateOf(initialItem?.dueMinute?.toString()?.padStart(2, '0') ?: "00")
    }

    val quickTimes = listOf("07:00", "12:00", "18:00", "20:00", "21:30")
    val h = hourText.toIntOrNull()
    val m = minuteText.toIntOrNull()
    val timeValid = !hasTime || (h != null && h in 0..23 && m != null && m in 0..59)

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
                    text = if (isEdit) "Rutin szerkesztése" else "Új napi rutin elem",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Megnevezés") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kötelező (Streak)")
                    Switch(checked = isMandatory, onCheckedChange = { isMandatory = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pontos időpont (óra:perc)")
                    Switch(checked = hasTime, onCheckedChange = { hasTime = it })
                }

                if (hasTime) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { input -> hourText = input.filter { it.isDigit() }.take(2) },
                            label = { Text("Óra (0-23)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Text(":", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = minuteText,
                            onValueChange = { input -> minuteText = input.filter { it.isDigit() }.take(2) },
                            label = { Text("Perc (0-59)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickTimes.forEach { preset ->
                            val parts = preset.split(":")
                            val selected = hourText.padStart(2, '0') == parts[0] && minuteText.padStart(2, '0') == parts[1]
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    hourText = parts[0]
                                    minuteText = parts[1]
                                },
                                label = { Text(preset) }
                            )
                        }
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
                        onClick = {
                            onConfirm(
                                title,
                                isMandatory,
                                if (hasTime) h else null,
                                if (hasTime) m else null
                            )
                        },
                        enabled = title.isNotBlank() && timeValid
                    ) {
                        Text(if (isEdit) "Mentés" else "Hozzáadás")
                    }
                }
            }
        }
    }
}