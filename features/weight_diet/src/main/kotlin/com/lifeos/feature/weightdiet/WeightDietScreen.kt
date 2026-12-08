package com.lifeos.feature.weightdiet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.database.WeightEntry
import com.lifeos.core.ui.LifeOSCard
import com.lifeos.core.ui.ScreenTitle
import com.lifeos.feature.fasting.FastingContent
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm")
private val shortDateFormatter = DateTimeFormatter.ofPattern("MM.dd")

private enum class BodySubTab { WEIGHT, FASTING }
private enum class ChartMetric { WEIGHT, BODY_FAT }

@Composable
fun WeightDietScreen() {
    val entries by LifeOSDatabase.weightEntries.collectAsState()
    val targetWeightKg by LifeOSDatabase.targetWeightKg.collectAsState()
    val activeFast by LifeOSDatabase.activeFast.collectAsState()

    var selectedSubTab by remember { mutableStateOf(BodySubTab.WEIGHT) }
    var chartMetric by remember { mutableStateOf(ChartMetric.WEIGHT) }

    val initialNow = remember { LocalTime.now() }
    var weightInput by remember { mutableStateOf("") }
    var bodyFatInput by remember { mutableStateOf("") }
    var hourInput by remember { mutableStateOf(String.format(Locale.US, "%02d", initialNow.hour)) }
    var minuteInput by remember { mutableStateOf(String.format(Locale.US, "%02d", initialNow.minute)) }
    var noteInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var showTargetDialog by remember { mutableStateOf(false) }
    var entryToDelete by remember { mutableStateOf<WeightEntry?>(null) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeFast) {
        while (activeFast != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val latest = entries.firstOrNull()
    val latestBodyFat = entries.firstOrNull { it.bodyFatPercent != null }?.bodyFatPercent
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val weighedToday = entries.any { it.epochDay == todayEpochDay }
    val movingAvg7 = remember(entries) {
        if (entries.isEmpty()) null else entries.take(7).map { it.weightKg }.average()
    }
    val remainingToTarget = latest?.let { it.weightKg - targetWeightKg }
    val chartEntries = remember(entries) { entries.take(30).reversed() }

    val parsedWeight = weightInput.replace(',', '.').toDoubleOrNull()
    val parsedBodyFat = bodyFatInput.replace(',', '.').toDoubleOrNull()
    val parsedHour = hourInput.toIntOrNull()
    val parsedMinute = minuteInput.toIntOrNull()

    val weightValid = parsedWeight != null && parsedWeight in 30.0..300.0
    val bodyFatValid = parsedBodyFat != null && parsedBodyFat in 3.0..70.0
    val timeValid = parsedHour != null && parsedHour in 0..23 && parsedMinute != null && parsedMinute in 0..59
    val canSaveWeight = weightValid && bodyFatValid && timeValid

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            ScreenTitle(
                title = "Fogyás & Böjt",
                subtitle = if (weighedToday) {
                    "Súly, testzsír % és böjt egy helyen"
                } else {
                    "Súly, testzsír % és böjt • Mai mérés még hiányzik"
                }
            )

            // Szegmentált választó (Súly & Testzsír | Böjt időzítő)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubTabPill(
                        label = "Súly & Testzsír",
                        icon = Icons.Default.MonitorWeight,
                        selected = selectedSubTab == BodySubTab.WEIGHT,
                        badge = null,
                        onClick = { selectedSubTab = BodySubTab.WEIGHT },
                        modifier = Modifier.weight(1f)
                    )
                    SubTabPill(
                        label = "Böjt időzítő",
                        icon = Icons.Default.Timer,
                        selected = selectedSubTab == BodySubTab.FASTING,
                        badge = if (activeFast != null) "AKTÍV" else null,
                        onClick = { selectedSubTab = BodySubTab.FASTING },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (selectedSubTab == BodySubTab.FASTING) {
                FastingContent(modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    // Ha fut böjt, élő gyors-sáv a súly nézeten is
                    activeFast?.let { fast ->
                        item {
                            val elapsedMillis = (nowMillis - fast.startEpochMillis).coerceAtLeast(0L)
                            val targetMillis = fast.targetHours * 3_600_000L
                            val reached = elapsedMillis >= targetMillis
                            val accent = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedSubTab = BodySubTab.FASTING },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Timer, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Aktív böjt (${fast.protocolName})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent
                                        )
                                    }
                                    Text(
                                        text = formatDurationCompact(elapsedMillis),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 1. Összesítő kártya (Súly + Testzsír % + 7n átlag + Cél)
                    item {
                        LifeOSCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MetricColumn(
                                    label = "Súly",
                                    value = latest?.let { formatKg(it.weightKg) } ?: "–"
                                )
                                MetricColumn(
                                    label = "Testzsír",
                                    value = latestBodyFat?.let { formatPercent(it) } ?: "–"
                                )
                                MetricColumn(
                                    label = "7n átlag",
                                    value = movingAvg7?.let { formatKg(it) } ?: "–"
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Cél: ${formatKg(targetWeightKg)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                        IconButton(
                                            onClick = { showTargetDialog = true },
                                            modifier = Modifier.size(22.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Cél módosítása",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = when {
                                            remainingToTarget == null -> "–"
                                            remainingToTarget <= 0.0 -> "Elérve!"
                                            else -> "-${formatKg(remainingToTarget)}"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (remainingToTarget != null && remainingToTarget <= 0.0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 2. Súly / Testzsír grafikon
                    item {
                        BodyChartCard(
                            entries = chartEntries,
                            targetWeightKg = targetWeightKg,
                            metric = chartMetric,
                            onMetricChange = { chartMetric = it }
                        )
                    }

                    // 3. Kötelező Súly + Testzsír % + Óra:Perc rögzítés
                    item {
                        LifeOSCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Új mérés rögzítése",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(
                                    onClick = {
                                        val now = LocalTime.now()
                                        hourInput = String.format(Locale.US, "%02d", now.hour)
                                        minuteInput = String.format(Locale.US, "%02d", now.minute)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Most", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = weightInput,
                                    onValueChange = { input ->
                                        weightInput = input.filter { it.isDigit() || it == '.' || it == ',' }
                                    },
                                    label = { Text("Súly (kg) *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = bodyFatInput,
                                    onValueChange = { input ->
                                        bodyFatInput = input.filter { it.isDigit() || it == '.' || it == ',' }
                                    },
                                    label = { Text("Testzsír (%) *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = hourInput,
                                    onValueChange = { input ->
                                        hourInput = input.filter { it.isDigit() }.take(2)
                                    },
                                    label = { Text("Óra") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(0.7f)
                                )
                                OutlinedTextField(
                                    value = minuteInput,
                                    onValueChange = { input ->
                                        minuteInput = input.filter { it.isDigit() }.take(2)
                                    },
                                    label = { Text("Perc") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(0.7f)
                                )
                                OutlinedTextField(
                                    value = noteInput,
                                    onValueChange = { noteInput = it },
                                    label = { Text("Megjegyzés") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.6f)
                                )
                            }

                            if (!canSaveWeight) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "A mentéshez a súly (kg) és a testzsír (%) megadása is kötelező.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            Button(
                                onClick = {
                                    if (canSaveWeight && parsedWeight != null && parsedBodyFat != null && parsedHour != null && parsedMinute != null) {
                                        val completedRoutines = LifeOSDatabase.recordWeightEntry(
                                            weightKg = parsedWeight,
                                            bodyFatPercent = parsedBodyFat,
                                            hour = parsedHour,
                                            minute = parsedMinute,
                                            note = noteInput
                                        )
                                        statusMessage = if (completedRoutines.isNotEmpty()) {
                                            "Mentve! Rutin automatikusan kipipálva: ${completedRoutines.joinToString(", ")}"
                                        } else {
                                            "Mérés sikeresen elmentve (${formatKg(parsedWeight)} • ${formatPercent(parsedBodyFat)})."
                                        }
                                        val now = LocalTime.now()
                                        weightInput = ""
                                        bodyFatInput = ""
                                        noteInput = ""
                                        hourInput = String.format(Locale.US, "%02d", now.hour)
                                        minuteInput = String.format(Locale.US, "%02d", now.minute)
                                    }
                                },
                                enabled = canSaveWeight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Mérés mentése")
                            }

                            statusMessage?.let { msg ->
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // 4. Előzmények
                    item {
                        Text(
                            text = "Előzmények (${entries.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                    }

                    if (entries.isEmpty()) {
                        item {
                            LifeOSCard {
                                Text(
                                    text = "Még nincs rögzített mérés. Add meg fent a súlyt, a testzsír %-ot és az időpontot.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                        }
                    } else {
                        itemsIndexed(entries, key = { _, item -> item.id }) { index, entry ->
                            val previousEntry = entries.getOrNull(index + 1)
                            val weightDiff = previousEntry?.let { entry.weightKg - it.weightKg }
                            val currFat = entry.bodyFatPercent
                            val prevFat = previousEntry?.bodyFatPercent
                            val fatDiff = if (currFat != null && prevFat != null) currFat - prevFat else null

                            WeightHistoryCard(
                                entry = entry,
                                weightDiff = weightDiff,
                                bodyFatDiff = fatDiff,
                                onDeleteRequest = { entryToDelete = entry }
                            )
                        }
                    }
                }
            }
        }

        if (showTargetDialog) {
            var targetInput by remember { mutableStateOf(String.format(Locale.US, "%.1f", targetWeightKg)) }
            val parsedTarget = targetInput.replace(',', '.').toDoubleOrNull()
            val targetValid = parsedTarget != null && parsedTarget in 40.0..200.0

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showTargetDialog = false }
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
                            text = "Célsúly beállítása",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = targetInput,
                            onValueChange = { input ->
                                targetInput = input.filter { it.isDigit() || it == '.' || it == ',' }
                            },
                            label = { Text("Cél (kg)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showTargetDialog = false }) {
                                Text("Mégse")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (targetValid && parsedTarget != null) {
                                        LifeOSDatabase.setTargetWeightKg(parsedTarget)
                                        showTargetDialog = false
                                    }
                                },
                                enabled = targetValid
                            ) {
                                Text("Mentés")
                            }
                        }
                    }
                }
            }
        }

        entryToDelete?.let { entry ->
            val dateText = entry.recordedDateTime().format(dateTimeFormatter)
            val fatSuffix = entry.bodyFatPercent?.let { " • ${formatPercent(it)}" } ?: ""
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { entryToDelete = null }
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
                            text = "Mérés törlése",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Biztosan törlöd ezt a mérést: $dateText (${formatKg(entry.weightKg)}$fatSuffix)?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { entryToDelete = null }) {
                                Text("Mégse")
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    LifeOSDatabase.deleteWeightEntry(entry.id)
                                    entryToDelete = null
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
private fun SubTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg
            )
            if (badge != null) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun BodyChartCard(
    entries: List<WeightEntry>,
    targetWeightKg: Double,
    metric: ChartMetric,
    onMetricChange: (ChartMetric) -> Unit
) {
    val dailyColor = MaterialTheme.colorScheme.secondary
    val avgColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val targetColor = Color(0xFFFBBF24).copy(alpha = 0.7f)

    val points = remember(entries, metric) {
        if (metric == ChartMetric.WEIGHT) {
            entries.map { it.epochDay to it.weightKg }
        } else {
            entries.mapNotNull { e -> e.bodyFatPercent?.let { e.epochDay to it } }
        }
    }

    LifeOSCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = metric == ChartMetric.WEIGHT,
                    onClick = { onMetricChange(ChartMetric.WEIGHT) },
                    label = { Text("Súly (kg)") }
                )
                FilterChip(
                    selected = metric == ChartMetric.BODY_FAT,
                    onClick = { onMetricChange(ChartMetric.BODY_FAT) },
                    label = { Text("Testzsír (%)") }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendItem(color = dailyColor, label = "Mért")
                LegendItem(color = avgColor, label = "7n átlag")
            }
        }

        Spacer(Modifier.height(10.dp))

        if (points.size < 2) {
            Text(
                text = if (metric == ChartMetric.WEIGHT) {
                    "Legalább 2 súlymérés szükséges a grafikonhoz."
                } else {
                    "Legalább 2 testzsír % mérés szükséges a grafikonhoz."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        } else {
            val movingAvgs = remember(points) {
                points.indices.map { i ->
                    val start = (i - 6).coerceAtLeast(0)
                    points.subList(start, i + 1).map { it.second }.average()
                }
            }

            val rawMin = points.minOf { it.second }
            val rawMax = points.maxOf { it.second }
            val padding = ((rawMax - rawMin) * 0.15).coerceAtLeast(0.5)
            val minY = rawMin - padding
            val maxY = rawMax + padding
            val rangeY = (maxY - minY).coerceAtLeast(0.1)

            val firstDate = LocalDate.ofEpochDay(points.first().first).format(shortDateFormatter)
            val lastDate = LocalDate.ofEpochDay(points.last().first).format(shortDateFormatter)
            val unitFormatter: (Double) -> String = if (metric == ChartMetric.WEIGHT) ::formatKg else ::formatPercent

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Max: ${unitFormatter(rawMax)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Text(
                    text = "Min: ${unitFormatter(rawMin)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            Spacer(Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
            ) {
                val w = size.width
                val h = size.height
                val stepX = w / (points.size - 1).coerceAtLeast(1)

                fun yFor(v: Double): Float {
                    val norm = ((v - minY) / rangeY).toFloat().coerceIn(0f, 1f)
                    return h - (norm * h)
                }

                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }

                if (metric == ChartMetric.WEIGHT && targetWeightKg in minY..maxY) {
                    val targetY = yFor(targetWeightKg)
                    drawLine(
                        color = targetColor,
                        start = Offset(0f, targetY),
                        end = Offset(w, targetY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                val dailyPath = Path()
                points.forEachIndexed { idx, (_, value) ->
                    val x = idx * stepX
                    val y = yFor(value)
                    if (idx == 0) dailyPath.moveTo(x, y) else dailyPath.lineTo(x, y)
                }
                drawPath(
                    path = dailyPath,
                    color = dailyColor.copy(alpha = 0.55f),
                    style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val avgPath = Path()
                movingAvgs.forEachIndexed { idx, avg ->
                    val x = idx * stepX
                    val y = yFor(avg)
                    if (idx == 0) avgPath.moveTo(x, y) else avgPath.lineTo(x, y)
                }
                drawPath(
                    path = avgPath,
                    color = avgColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                points.forEachIndexed { idx, (_, value) ->
                    val x = idx * stepX
                    val y = yFor(value)
                    drawCircle(
                        color = dailyColor,
                        radius = 4.5f,
                        center = Offset(x, y)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = firstDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
                Text(
                    text = lastDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color = color, shape = CircleShape)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WeightHistoryCard(
    entry: WeightEntry,
    weightDiff: Double?,
    bodyFatDiff: Double?,
    onDeleteRequest: () -> Unit
) {
    val dateTimeStr = entry.recordedDateTime().format(dateTimeFormatter)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = dateTimeStr,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (weightDiff != null) {
                            val sign = if (weightDiff > 0) "+" else ""
                            val diffColor = when {
                                weightDiff < 0 -> MaterialTheme.colorScheme.primary
                                weightDiff > 0 -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            }
                            Text(
                                text = "$sign${String.format(Locale.US, "%.1f", weightDiff)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = diffColor
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = formatKg(entry.weightKg),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    entry.bodyFatPercent?.let { bf ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (bodyFatDiff != null) {
                                val sign = if (bodyFatDiff > 0) "+" else ""
                                val diffColor = when {
                                    bodyFatDiff < 0 -> MaterialTheme.colorScheme.primary
                                    bodyFatDiff > 0 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                }
                                Text(
                                    text = "$sign${String.format(Locale.US, "%.1f", bodyFatDiff)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diffColor
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = "Testzsír: ${formatPercent(bf)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                IconButton(onClick = onDeleteRequest) {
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

private fun formatKg(value: Double): String = "${String.format(Locale.US, "%.1f", value)} kg"
private fun formatPercent(value: Double): String = "${String.format(Locale.US, "%.1f", value)}%"

private fun formatDurationCompact(millis: Long): String {
    val totalSec = millis / 1000
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return String.format("%02d:%02d:%02d", hours, minutes, seconds)
}