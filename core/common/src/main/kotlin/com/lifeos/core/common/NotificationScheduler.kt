package com.lifeos.core.common

interface NotificationScheduler {
    fun scheduleDailyRoutine(id: Long, title: String, hour: Int, minute: Int)
    fun cancelRoutine(id: Long)
}

object NoOpNotificationScheduler : NotificationScheduler {
    override fun scheduleDailyRoutine(id: Long, title: String, hour: Int, minute: Int) {
        // Windows fejlesztői környezetben nincs rendszerértesítés.
        // Androidon ide kerül az AlarmManager (setExactAndAllowWhileIdle) implementáció.
    }

    override fun cancelRoutine(id: Long) {
        // No-op
    }
}