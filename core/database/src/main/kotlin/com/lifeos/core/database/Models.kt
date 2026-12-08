package com.lifeos.core.database

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class HomeTask(
    val id: Long = 0,
    val title: String,
    val intervalDays: Int,
    val lastDoneEpochDay: Long,
    val category: String = "Általános"
) {
    fun daysRemaining(todayEpochDay: Long = LocalDate.now().toEpochDay()): Int {
        val elapsed = (todayEpochDay - lastDoneEpochDay).toInt()
        return intervalDays - elapsed
    }

    fun isOverdue(todayEpochDay: Long = LocalDate.now().toEpochDay()): Boolean {
        return daysRemaining(todayEpochDay) <= 0
    }
}

data class WeightEntry(
    val id: Long = 0,
    val epochDay: Long,
    val weightKg: Double,
    val bodyFatPercent: Double? = null,
    val note: String = "",
    val recordedEpochMillis: Long = LocalDate.ofEpochDay(epochDay)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
) {
    fun recordedDateTime(zoneId: ZoneId = ZoneId.systemDefault()) =
        Instant.ofEpochMilli(recordedEpochMillis).atZone(zoneId).toLocalDateTime()
}

enum class RoutineTimeStatus {
    ANYTIME,
    UPCOMING,
    DUE_NOW,
    OVERDUE
}

data class RoutineItem(
    val id: Long = 0,
    val title: String,
    val isMandatory: Boolean = true,
    val sortOrder: Int = 0,
    val dueHour: Int? = null,
    val dueMinute: Int? = null
) {
    val hasSchedule: Boolean get() = dueHour != null && dueMinute != null

    fun formattedTime(): String? {
        val h = dueHour ?: return null
        val m = dueMinute ?: return null
        return String.format("%02d:%02d", h, m)
    }

    fun timeStatus(now: LocalTime = LocalTime.now()): RoutineTimeStatus {
        val h = dueHour ?: return RoutineTimeStatus.ANYTIME
        val m = dueMinute ?: return RoutineTimeStatus.ANYTIME
        val dueTime = LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59))
        return when {
            now.isBefore(dueTime) -> RoutineTimeStatus.UPCOMING
            !now.isAfter(dueTime.plusMinutes(30)) -> RoutineTimeStatus.DUE_NOW
            else -> RoutineTimeStatus.OVERDUE
        }
    }
}

data class RoutineStreak(
    val current: Int = 0,
    val best: Int = 0,
    val completedToday: Boolean = false
)

data class FastingSession(
    val id: Long = 0,
    val startEpochMillis: Long,
    val endEpochMillis: Long? = null,
    val targetHours: Int = 16,
    val protocolName: String = "16:8"
) {
    val isActive: Boolean get() = endEpochMillis == null
}