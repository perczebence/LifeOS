package com.lifeos.feature.fasting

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lifeos.core.database.FastingSession
import com.lifeos.core.database.LifeOSDatabase
import com.lifeos.core.ui.LifeOSCard
import com.lifeos.core.ui.ScreenTitle
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class FastProtocol(val name: String, val hours: Int, val desc: String)

private val protocols = listOf(
    FastProtocol("16:8", 16, "16 óra böjt"),
    FastProtocol("18:6", 18, "18 óra böjt"),
    FastProtocol("20:4", 20, "20 óra böjt"),
    FastProtocol("OMAD", 23, "23 óra böjt")
)

private val dateTimeFormatter = DateTimeFormatter.ofPattern("MM.dd HH:mm")

@Composable
fun FastingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle(
            title = "Böjt időzítő",
            subtitle = "16:8, 18:6, 20:4 és OMAD követés"
        )
        FastingContent(modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FastingContent(modifier: Modifier = Modifier) {
    val activeFast by LifeOSDatabase.activeFast.collectAsState()
    val history by LifeOSDatabase.fastingHistory.collectAsState()

    var selectedProtocol by remember { mutableStateOf(protocols.first()) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeFast) {
        while (activeFast != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            LifeOSCard {
                if (activeFast == null) {
                    Text(
                        text = "Válassz protokollt",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        protocols.forEach { p ->
                            FilterChip(
                                selected = selectedProtocol == p,
                                onClick = { selectedProtocol = p },
                                label = { Text(p.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val projectedEnd = Instant.ofEpochMilli(System.currentTimeMillis() + selectedProtocol.hours * 3_600_000L)
                        .atZone(ZoneId.systemDefault())
                        .format(dateTimeFormatter)
                    Text(
                        text = "Cél: ${selectedProtocol.desc} • Várható vég: $projectedEnd",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { LifeOSDatabase.startFast(selectedProtocol.hours, selectedProtocol.name) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Böjt indítása (${selectedProtocol.name})")
                    }
                } else {
                    val fast = activeFast!!
                    val elapsedMillis = (nowMillis - fast.startEpochMillis).coerceAtLeast(0L)
                    val targetMillis = fast.targetHours * 3_600_000L
                    val progress = (elapsedMillis.toFloat() / targetMillis.toFloat()).coerceIn(0f, 1f)
                    val isGoalReached = elapsedMillis >= targetMillis
                    val remainingMillis = (targetMillis - elapsedMillis).coerceAtLeast(0L)
                    val overtimeMillis = (elapsedMillis - targetMillis).coerceAtLeast(0L)
                    val targetEndStr = Instant.ofEpochMilli(fast.startEpochMillis + targetMillis)
                        .atZone(ZoneId.systemDefault())
                        .format(dateTimeFormatter)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${fast.protocolName} aktív (${fast.targetHours} óra)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isGoalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Cél időpont: $targetEndStr",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                        Spacer(Modifier.height(14.dp))

                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
                            CircularProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 11.dp,
                                strokeCap = StrokeCap.Round,
                                color = if (isGoalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Eltelt idő",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                                Text(
                                    text = formatDuration(elapsedMillis),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isGoalReached) {
                                        "Cél elérve (+${formatDurationShort(overtimeMillis)})"
                                    } else {
                                        "Hátra: ${formatDurationShort(remainingMillis)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isGoalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { LifeOSDatabase.endActiveFast() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isGoalReached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isGoalReached) "Böjt lezárása (Teljesítve)" else "Böjt befejezése")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Korábbi böjtök (${history.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
        }

        if (history.isEmpty()) {
            item {
                LifeOSCard {
                    Text(
                        text = "Még nincs lezárt böjt. Indíts el egyet fent a követéshez.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            items(history, key = { it.id }) { session ->
                FastingHistoryCard(
                    session = session,
                    onDelete = { LifeOSDatabase.deleteFastSession(session.id) }
                )
            }
        }
    }
}

@Composable
private fun FastingHistoryCard(
    session: FastingSession,
    onDelete: () -> Unit
) {
    val end = session.endEpochMillis ?: session.startEpochMillis
    val durationMillis = (end - session.startEpochMillis).coerceAtLeast(0L)
    val reached = durationMillis >= session.targetHours * 3_600_000L

    val startStr = Instant.ofEpochMilli(session.startEpochMillis)
        .atZone(ZoneId.systemDefault())
        .format(dateTimeFormatter)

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
                Text(
                    text = "${session.protocolName} • $startStr",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Text(
                    text = formatDurationShort(durationMillis),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(onClick = onDelete) {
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