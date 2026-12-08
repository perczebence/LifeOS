package com.lifeos.feature.weightdiet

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.database.WeightEntry
import com.lifeos.core.ui.LifeOSCard
import com.lifeos.core.ui.ScreenTitle
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm")
private val shortDateFormatter = DateTimeFormatter.ofPattern("MM.dd")

@Composable
fun WeightDietScreen() {
    val entries by LifeOSDatabase.weightEntries.collectAsState()
    val targetWeightKg by LifeOSDatabase.targetWeightKg.collectAsState()

    val initialNow = remember { LocalTime.now() }
    var weightInput by remember { mutableStateOf("") }
    var hourInput by remember { mutableStateOf(String.format(Locale.US, "%02d", initialNow.hour)) }
    var minuteInput by remember { mutableStateOf(String.format(Locale.US, "%02d", initialNow.minute)) }
    var noteInput by remember { mutableStateOf("") }
    var showTargetDialog by remember { mutableStateOf(false) }
    var entryToDelete by remember { mutableStateOf<WeightEntry?>(null) }

    val latest = entries.firstOrNull()
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val weighedToday = entries.any { it.epochDay == todayEpochDay }
    val movingAvg7 = remember(entries) {
        if (entries.isEmpty()) null
        else entries.take(7).map { it.weightKg }.average()
    }
    val remainingToTarget = latest?.let { it.weightKg - targetWeightKg }
    val chartEntries = remember(entries) { entries.take(30).reversed() }

    val parsedWeight = weightInput.replace(',', '.').toDoubleOrNull()
    val parsedHour = hourInput.toIntOrNull()
    val parsedMinute = minuteInput.toIntOrNull()
    val canSaveWeight = parsedWeight != null &&
        parsedWeight in 30.0..300.0 &&
        parsedHour != null && parsedHour in 0..23 &&
        parsedMinute != null && parsedMinute in 0..59

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                ScreenTitle(
                    title = "Fogyás",
                    subtitle = if (weighedToday) {
                        "Óra:perc pontosságú súlynapló és 7 napos átlag"
                    } else {
                        "Óra:perc pontosságú súlynapló • Mai mérés még hiányzik"
                    }
                )
            }

            // 1. Összesítő kártya
            item {
                LifeOSCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricColumn(
                            label = "Aktuális",
                            value = latest?.let { formatKg(it.weightKg) } ?: "–"
                        )
                        MetricColumn(
                            label = "7 napos átlag",
                            value = movingAvg7?.let { formatKg(it) } ?: "–"
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Cél: ${formatKg(targetWeightKg)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                IconButton(
                                    onClick = { showTargetDialog = true },
                                    modifier = Modifier.size(24.dp)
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
                                style = MaterialTheme.typography.titleMedium,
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

            // 2. Súlygrafikon
            item {
                WeightChartCard(
                    entries = chartEntries,
                    targetWeightKg = targetWeightKg
                )
            }

            // 3. Óra:perc pontos súlyrögzítés
            item {
                LifeOSCard {
                    Text(
                        text = "Súly rögzítése (óra : perc)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = weightInput,
                            onValueChange = { input ->
                                weightInput = input.filter { it.isDigit() || it == '.' || it == ',' }
                            },
                            label = { Text("Súly (kg)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = hourInput,
                            onValueChange = { input ->
                                hourInput = input.filter { it.isDigit() }.take(2)
                            },
                            label = { Text("Óra") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                        OutlinedTextField(
                            value = minuteInput,
                            onValueChange = { input ->
                                minuteInput = input.filter { it.isDigit() }.take(2)
                            },
                            label = { Text("Perc") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            label = { Text("Megjegyzés (opcionális)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (canSaveWeight && parsedWeight != null && parsedHour != null && parsedMinute != null) {
                                    LifeOSDatabase.recordWeightEntry(
                                        weightKg = parsedWeight,
                                        hour = parsedHour,
                                        minute = parsedMinute,
                                        note = noteInput
                                    )
                                    val now = LocalTime.now()
                                    weightInput = ""
                                    noteInput = ""
                                    hourInput = String.format(Locale.US, "%02d", now.hour)
                                    minuteInput = String.format(Locale.US, "%02d", now.minute)
                                }
                            },
                            enabled = canSaveWeight,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mentés")
                        }
                    }
                }
            }

            // 4. Előzmények fejléc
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
                            text = "Még nincs rögzített mérés. Írd be a súlyt és az időpontot fent a kezdéshez.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            } else {
                itemsIndexed(entries, key = { _, item -> item.id }) { index, entry ->
                    val previousEntry = entries.getOrNull(index + 1)
                    val diff = previousEntry?.let { entry.weightKg - it.weightKg }

                    WeightHistoryCard(
                        entry = entry,
                        diffFromPrevious = diff,
                        onDeleteRequest = { entryToDelete = entry }
                    )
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
                            text = "Biztosan törlöd ezt a mérést: $dateText (${formatKg(entry.weightKg)})?",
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
private fun WeightChartCard(
    entries: List<WeightEntry>,
    targetWeightKg: Double
) {
    val dailyColor = MaterialTheme.colorScheme.secondary
    val avgColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val targetColor = Color(0xFFFBBF24).copy(alpha = 0.7f)

    LifeOSCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Súlygrafikon (utolsó ${entries.size} mérés)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LegendItem(color = dailyColor, label = "Mért")
                LegendItem(color = avgColor, label = "7n átlag")
            }
        }

        Spacer(Modifier.height(10.dp))

        if (entries.size < 2) {
            Text(
                text = "Legalább 2 rögzített mérés szükséges a grafikon kirajzolásához.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        } else {
            val movingAvgs = remember(entries) {
                entries.indices.map { i ->
                    val start = (i - 6).coerceAtLeast(0)
                    entries.subList(start, i + 1).map { it.weightKg }.average()
                }
            }

            val rawMin = entries.minOf { it.weightKg }
            val rawMax = entries.maxOf { it.weightKg }
            val padding = ((rawMax - rawMin) * 0.15).coerceAtLeast(0.5)
            val minY = rawMin - padding
            val maxY = rawMax + padding
            val rangeY = (maxY - minY).coerceAtLeast(0.1)

            val firstDate = LocalDate.ofEpochDay(entries.first().epochDay).format(shortDateFormatter)
            val lastDate = LocalDate.ofEpochDay(entries.last().epochDay).format(shortDateFormatter)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Max: ${formatKg(rawMax)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Text(
                    text = "Min: ${formatKg(rawMin)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            Spacer(Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                val w = size.width
                val h = size.height
                val stepX = w / (entries.size - 1).coerceAtLeast(1)

                fun yFor(kg: Double): Float {
                    val norm = ((kg - minY) / rangeY).toFloat().coerceIn(0f, 1f)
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

                if (targetWeightKg in minY..maxY) {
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
                entries.forEachIndexed { idx, entry ->
                    val x = idx * stepX
                    val y = yFor(entry.weightKg)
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

                entries.forEachIndexed { idx, entry ->
                    val x = idx * stepX
                    val y = yFor(entry.weightKg)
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
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WeightHistoryCard(
    entry: WeightEntry,
    diffFromPrevious: Double?,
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
                if (diffFromPrevious != null) {
                    val sign = if (diffFromPrevious > 0) "+" else ""
                    val diffColor = when {
                        diffFromPrevious < 0 -> MaterialTheme.colorScheme.primary
                        diffFromPrevious > 0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    }
                    Text(
                        text = "$sign${String.format(Locale.US, "%.1f", diffFromPrevious)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = diffColor
                    )
                    Spacer(Modifier.width(10.dp))
                }

                Text(
                    text = formatKg(entry.weightKg),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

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

private fun formatKg(value: Double): String {
    return "${String.format(Locale.US, "%.1f", value)} kg"
}