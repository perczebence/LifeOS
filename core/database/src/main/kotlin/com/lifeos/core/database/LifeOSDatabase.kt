package com.lifeos.core.database

import com.lifeos.core.common.NoOpNotificationScheduler
import com.lifeos.core.common.NotificationScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

object LifeOSDatabase {
    private const val KEY_TARGET_WEIGHT_KG = "target_weight_kg"

    private lateinit var driver: SqlDriver
    var notificationScheduler: NotificationScheduler = NoOpNotificationScheduler

    private val _homeTasks = MutableStateFlow<List<HomeTask>>(emptyList())
    val homeTasks: StateFlow<List<HomeTask>> = _homeTasks.asStateFlow()

    private val _weightEntries = MutableStateFlow<List<WeightEntry>>(emptyList())
    val weightEntries: StateFlow<List<WeightEntry>> = _weightEntries.asStateFlow()

    private val _routineItems = MutableStateFlow<List<RoutineItem>>(emptyList())
    val routineItems: StateFlow<List<RoutineItem>> = _routineItems.asStateFlow()

    private val _todayCompletedRoutineIds = MutableStateFlow<Set<Long>>(emptySet())
    val todayCompletedRoutineIds: StateFlow<Set<Long>> = _todayCompletedRoutineIds.asStateFlow()

    private val _routineStreak = MutableStateFlow(RoutineStreak())
    val routineStreak: StateFlow<RoutineStreak> = _routineStreak.asStateFlow()

    private val _activeFast = MutableStateFlow<FastingSession?>(null)
    val activeFast: StateFlow<FastingSession?> = _activeFast.asStateFlow()

    private val _fastingHistory = MutableStateFlow<List<FastingSession>>(emptyList())
    val fastingHistory: StateFlow<List<FastingSession>> = _fastingHistory.asStateFlow()

    private val _targetWeightKg = MutableStateFlow(80.0)
    val targetWeightKg: StateFlow<Double> = _targetWeightKg.asStateFlow()

    private var initialized = false

    fun init(sqlDriver: SqlDriver, scheduler: NotificationScheduler = NoOpNotificationScheduler) {
        driver = sqlDriver
        notificationScheduler = scheduler
        if (initialized) return

        driver.execute(
            """
            CREATE TABLE IF NOT EXISTS home_tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                interval_days INTEGER NOT NULL,
                last_done_epoch_day INTEGER NOT NULL,
                category TEXT NOT NULL DEFAULT 'Általános'
            )
            """.trimIndent()
        )
        driver.execute(
            """
            CREATE TABLE IF NOT EXISTS weight_entries (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                epoch_day INTEGER NOT NULL,
                weight_kg REAL NOT NULL,
                body_fat_percent REAL,
                note TEXT NOT NULL DEFAULT '',
                recorded_epoch_millis INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        driver.execute(
            """
            CREATE TABLE IF NOT EXISTS routine_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                is_mandatory INTEGER NOT NULL DEFAULT 1,
                sort_order INTEGER NOT NULL DEFAULT 0,
                due_hour INTEGER,
                due_minute INTEGER
            )
            """.trimIndent()
        )
        driver.execute(
            """
            CREATE TABLE IF NOT EXISTS routine_logs (
                routine_item_id INTEGER NOT NULL,
                epoch_day INTEGER NOT NULL,
                PRIMARY KEY (routine_item_id, epoch_day),
                FOREIGN KEY (routine_item_id) REFERENCES routine_items(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        driver.execute(
            """
            CREATE TABLE IF NOT EXISTS fasting_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                start_epoch_millis INTEGER NOT NULL,
                end_epoch_millis INTEGER,
                target_hours INTEGER NOT NULL DEFAULT 16,
                protocol_name TEXT NOT NULL DEFAULT '16:8'
            )
            """.trimIndent()
        )
        driver.execute(
            """
            CREATE TABLE IF NOT EXISTS app_settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )

        val routineCols = driver.query("PRAGMA table_info(routine_items)") { it.getString("name") }.toSet()
        if (!routineCols.contains("due_hour")) {
            driver.execute("ALTER TABLE routine_items ADD COLUMN due_hour INTEGER")
        }
        if (!routineCols.contains("due_minute")) {
            driver.execute("ALTER TABLE routine_items ADD COLUMN due_minute INTEGER")
        }

        migrateWeightEntriesIfNeeded()

        initialized = true
        refreshAll()
    }

    private fun migrateWeightEntriesIfNeeded() {
        val tableSql = driver.query(
            "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'weight_entries'"
        ) { it.getString("sql") }.firstOrNull().orEmpty()

        val weightCols = driver.query("PRAGMA table_info(weight_entries)") { it.getString("name") }.toSet()
        val hasUniqueConstraint = tableSql.contains("UNIQUE", ignoreCase = true)
        val missingBodyFat = !weightCols.contains("body_fat_percent")
        val missingMillis = !weightCols.contains("recorded_epoch_millis")

        if (hasUniqueConstraint || missingBodyFat || missingMillis) {
            driver.execute("DROP TABLE IF EXISTS weight_entries_new")
            driver.execute(
                """
                CREATE TABLE weight_entries_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    epoch_day INTEGER NOT NULL,
                    weight_kg REAL NOT NULL,
                    body_fat_percent REAL,
                    note TEXT NOT NULL DEFAULT '',
                    recorded_epoch_millis INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
            val bodyFatSelect = if (weightCols.contains("body_fat_percent")) "body_fat_percent" else "NULL"
            val millisSelect = if (weightCols.contains("recorded_epoch_millis")) "recorded_epoch_millis" else "0"
            val noteSelect = if (weightCols.contains("note")) "COALESCE(note, '')" else "''"

            driver.execute(
                """
                INSERT INTO weight_entries_new (id, epoch_day, weight_kg, body_fat_percent, note, recorded_epoch_millis)
                SELECT id, epoch_day, weight_kg, $bodyFatSelect, $noteSelect, $millisSelect FROM weight_entries
                """.trimIndent()
            )
            driver.execute("DROP TABLE weight_entries")
            driver.execute("ALTER TABLE weight_entries_new RENAME TO weight_entries")
        }

        val zone = ZoneId.systemDefault()
        val legacyRows = driver.query(
            "SELECT id, epoch_day FROM weight_entries WHERE recorded_epoch_millis <= 0"
        ) { rs ->
            rs.getLong("id") to rs.getLong("epoch_day")
        }
        for ((id, epochDay) in legacyRows) {
            val millis = LocalDate.ofEpochDay(epochDay).atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
            driver.execute(
                "UPDATE weight_entries SET recorded_epoch_millis = ? WHERE id = ?",
                listOf(millis, id)
            )
        }
    }

    fun refreshAll() {
        if (!::driver.isInitialized) return
        refreshSettings()
        refreshHomeTasks()
        refreshWeightEntries()
        refreshRoutine()
        refreshFasting()
    }

    fun refreshSettings() {
        val savedTarget = getSetting(KEY_TARGET_WEIGHT_KG)?.toDoubleOrNull()
        _targetWeightKg.value = savedTarget ?: 80.0
    }

    fun getSetting(key: String): String? {
        return driver.query("SELECT value FROM app_settings WHERE key = ?", listOf(key)) {
            it.getString("value")
        }.firstOrNull()
    }

    fun setSetting(key: String, value: String) {
        driver.execute(
            """
            INSERT INTO app_settings (key, value) VALUES (?, ?)
            ON CONFLICT(key) DO UPDATE SET value = excluded.value
            """.trimIndent(),
            listOf(key, value)
        )
        refreshSettings()
    }

    fun setTargetWeightKg(weightKg: Double) {
        setSetting(KEY_TARGET_WEIGHT_KG, weightKg.toString())
    }

    fun refreshHomeTasks() {
        val today = LocalDate.now().toEpochDay()
        val list = driver.query(
            "SELECT id, title, interval_days, last_done_epoch_day, category FROM home_tasks"
        ) { rs ->
            HomeTask(
                id = rs.getLong("id"),
                title = rs.getString("title"),
                intervalDays = rs.getInt("interval_days"),
                lastDoneEpochDay = rs.getLong("last_done_epoch_day"),
                category = rs.getString("category")
            )
        }.sortedBy { it.daysRemaining(today) }
        _homeTasks.value = list
    }

    fun addHomeTask(title: String, intervalDays: Int, category: String = "Általános") {
        val today = LocalDate.now().toEpochDay()
        val safeInterval = intervalDays.coerceAtLeast(1)
        driver.insert(
            "INSERT INTO home_tasks (title, interval_days, last_done_epoch_day, category) VALUES (?, ?, ?, ?)",
            listOf(title.trim(), safeInterval, today - safeInterval, category.trim())
        )
        refreshHomeTasks()
    }

    fun updateHomeTask(taskId: Long, title: String, intervalDays: Int, category: String = "Általános") {
        driver.execute(
            "UPDATE home_tasks SET title = ?, interval_days = ?, category = ? WHERE id = ?",
            listOf(title.trim(), intervalDays.coerceAtLeast(1), category.trim(), taskId)
        )
        refreshHomeTasks()
    }

    fun markHomeTaskDone(taskId: Long) {
        val today = LocalDate.now().toEpochDay()
        driver.execute(
            "UPDATE home_tasks SET last_done_epoch_day = ? WHERE id = ?",
            listOf(today, taskId)
        )
        refreshHomeTasks()
    }

    fun deleteHomeTask(taskId: Long) {
        driver.execute("DELETE FROM home_tasks WHERE id = ?", listOf(taskId))
        refreshHomeTasks()
    }

    fun refreshWeightEntries() {
        _weightEntries.value = driver.query(
            "SELECT id, epoch_day, weight_kg, body_fat_percent, note, recorded_epoch_millis FROM weight_entries ORDER BY recorded_epoch_millis DESC, id DESC"
        ) { rs ->
            val epochDay = rs.getLong("epoch_day")
            val millis = rs.getLongOrNull("recorded_epoch_millis")
                ?: LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            WeightEntry(
                id = rs.getLong("id"),
                epochDay = epochDay,
                weightKg = rs.getDouble("weight_kg"),
                bodyFatPercent = rs.getDoubleOrNull("body_fat_percent"),
                note = rs.getString("note"),
                recordedEpochMillis = millis
            )
        }
    }

    fun recordWeightEntry(
        weightKg: Double,
        bodyFatPercent: Double,
        hour: Int,
        minute: Int,
        note: String = "",
        date: LocalDate = LocalDate.now()
    ): List<String> {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val dateTime = LocalDateTime.of(date, LocalTime.of(safeHour, safeMinute))
        val millis = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        driver.insert(
            "INSERT INTO weight_entries (epoch_day, weight_kg, body_fat_percent, note, recorded_epoch_millis) VALUES (?, ?, ?, ?, ?)",
            listOf(date.toEpochDay(), weightKg, bodyFatPercent, note.trim(), millis)
        )
        refreshWeightEntries()
        return autoCompleteWeightRoutines(date.toEpochDay(), safeHour, safeMinute)
    }

    private fun normalizeHu(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun autoCompleteWeightRoutines(
        epochDay: Long,
        hour: Int,
        minute: Int
    ): List<String> {
        val totalMinutes = hour * 60 + minute
        val isMorningWindow = totalMinutes in (5 * 60)..(10 * 60)          // 05:00 - 10:00
        val isEveningWindow = totalMinutes in (17 * 60)..(23 * 60 + 59)    // 17:00 - 24:00

        if (!isMorningWindow && !isEveningWindow) return emptyList()

        val routines = driver.query(
            "SELECT id, title, is_mandatory, sort_order, due_hour, due_minute FROM routine_items"
        ) { rs ->
            RoutineItem(
                id = rs.getLong("id"),
                title = rs.getString("title"),
                isMandatory = rs.getInt("is_mandatory") == 1,
                sortOrder = rs.getInt("sort_order"),
                dueHour = rs.getIntOrNull("due_hour"),
                dueMinute = rs.getIntOrNull("due_minute")
            )
        }

        val matchedTitles = mutableListOf<String>()
        for (item in routines) {
            val norm = normalizeHu(item.title)
            val isWeightRoutine = norm.contains("suly") || norm.contains("merleg") || norm.contains("testzsir")
            if (!isWeightRoutine) continue

            val hasMorningWord = norm.contains("reggel") || norm.contains("delelott")
            val hasEveningWord = norm.contains("est") || norm.contains("ejjel")

            val shouldComplete = when {
                isMorningWindow -> hasMorningWord || (!hasEveningWord && (item.dueHour == null || item.dueHour in 5..10))
                isEveningWindow -> hasEveningWord || (!hasMorningWord && item.dueHour != null && item.dueHour in 17..23)
                else -> false
            }

            if (shouldComplete) {
                driver.execute(
                    "INSERT OR IGNORE INTO routine_logs (routine_item_id, epoch_day) VALUES (?, ?)",
                    listOf(item.id, epochDay)
                )
                matchedTitles.add(item.title)
            }
        }

        if (matchedTitles.isNotEmpty()) {
            refreshRoutine()
        }
        return matchedTitles
    }

    fun deleteWeightEntry(entryId: Long) {
        driver.execute("DELETE FROM weight_entries WHERE id = ?", listOf(entryId))
        refreshWeightEntries()
    }

    fun refreshRoutine() {
        val today = LocalDate.now().toEpochDay()
        val items = driver.query(
            "SELECT id, title, is_mandatory, sort_order, due_hour, due_minute FROM routine_items ORDER BY (due_hour IS NULL) ASC, due_hour ASC, due_minute ASC, sort_order ASC, id ASC"
        ) { rs ->
            RoutineItem(
                id = rs.getLong("id"),
                title = rs.getString("title"),
                isMandatory = rs.getInt("is_mandatory") == 1,
                sortOrder = rs.getInt("sort_order"),
                dueHour = rs.getIntOrNull("due_hour"),
                dueMinute = rs.getIntOrNull("due_minute")
            )
        }

        val logsByDay = mutableMapOf<Long, MutableSet<Long>>()
        driver.query("SELECT epoch_day, routine_item_id FROM routine_logs") { rs ->
            val day = rs.getLong("epoch_day")
            val itemId = rs.getLong("routine_item_id")
            logsByDay.getOrPut(day) { mutableSetOf() }.add(itemId)
        }

        _routineItems.value = items
        _todayCompletedRoutineIds.value = logsByDay[today] ?: emptySet()
        _routineStreak.value = calculateStreak(items, logsByDay, today)
    }

    private fun calculateStreak(
        items: List<RoutineItem>,
        logsByDay: Map<Long, Set<Long>>,
        today: Long
    ): RoutineStreak {
        val mandatoryIds = items.filter { it.isMandatory }.map { it.id }.toSet()
        val targetIds = if (mandatoryIds.isNotEmpty()) mandatoryIds else items.map { it.id }.toSet()
        if (targetIds.isEmpty()) return RoutineStreak()

        val perfectDays = logsByDay
            .filter { (_, completedIds) -> completedIds.containsAll(targetIds) }
            .keys

        val completedToday = perfectDays.contains(today)

        var current = 0
        var checkDay = if (completedToday) today else today - 1
        while (perfectDays.contains(checkDay)) {
            current++
            checkDay--
        }

        var best = 0
        var run = 0
        var prevDay: Long? = null
        for (day in perfectDays.sorted()) {
            run = if (prevDay != null && day == prevDay + 1) run + 1 else 1
            if (run > best) best = run
            prevDay = day
        }

        return RoutineStreak(current = current, best = best, completedToday = completedToday)
    }

    fun addRoutineItem(
        title: String,
        isMandatory: Boolean = true,
        dueHour: Int? = null,
        dueMinute: Int? = null
    ) {
        val cleanTitle = title.trim()
        val h = dueHour?.coerceIn(0, 23)
        val m = dueMinute?.coerceIn(0, 59)
        val insertedId = driver.insert(
            "INSERT INTO routine_items (title, is_mandatory, due_hour, due_minute) VALUES (?, ?, ?, ?)",
            listOf(cleanTitle, if (isMandatory) 1 else 0, h, m)
        )
        if (insertedId > 0 && h != null && m != null) {
            notificationScheduler.scheduleDailyRoutine(insertedId, cleanTitle, h, m)
        }
        refreshRoutine()
    }

    fun updateRoutineItem(
        itemId: Long,
        title: String,
        isMandatory: Boolean,
        dueHour: Int? = null,
        dueMinute: Int? = null
    ) {
        val cleanTitle = title.trim()
        val h = dueHour?.coerceIn(0, 23)
        val m = dueMinute?.coerceIn(0, 59)
        driver.execute(
            "UPDATE routine_items SET title = ?, is_mandatory = ?, due_hour = ?, due_minute = ? WHERE id = ?",
            listOf(cleanTitle, if (isMandatory) 1 else 0, h, m, itemId)
        )
        notificationScheduler.cancelRoutine(itemId)
        if (h != null && m != null) {
            notificationScheduler.scheduleDailyRoutine(itemId, cleanTitle, h, m)
        }
        refreshRoutine()
    }

    fun toggleRoutineToday(itemId: Long) {
        val today = LocalDate.now().toEpochDay()
        val isDone = _todayCompletedRoutineIds.value.contains(itemId)
        if (isDone) {
            driver.execute(
                "DELETE FROM routine_logs WHERE routine_item_id = ? AND epoch_day = ?",
                listOf(itemId, today)
            )
        } else {
            driver.execute(
                "INSERT OR IGNORE INTO routine_logs (routine_item_id, epoch_day) VALUES (?, ?)",
                listOf(itemId, today)
            )
        }
        refreshRoutine()
    }

    fun deleteRoutineItem(itemId: Long) {
        notificationScheduler.cancelRoutine(itemId)
        driver.execute("DELETE FROM routine_items WHERE id = ?", listOf(itemId))
        refreshRoutine()
    }

    fun refreshFasting() {
        val all = driver.query(
            "SELECT id, start_epoch_millis, end_epoch_millis, target_hours, protocol_name FROM fasting_sessions ORDER BY start_epoch_millis DESC"
        ) { rs ->
            FastingSession(
                id = rs.getLong("id"),
                startEpochMillis = rs.getLong("start_epoch_millis"),
                endEpochMillis = rs.getLongOrNull("end_epoch_millis"),
                targetHours = rs.getInt("target_hours"),
                protocolName = rs.getString("protocol_name")
            )
        }
        _activeFast.value = all.firstOrNull { it.isActive }
        _fastingHistory.value = all.filter { !it.isActive }
    }

    fun startFast(targetHours: Int, protocolName: String) {
        val now = System.currentTimeMillis()
        driver.execute(
            "UPDATE fasting_sessions SET end_epoch_millis = ? WHERE end_epoch_millis IS NULL",
            listOf(now)
        )
        driver.insert(
            "INSERT INTO fasting_sessions (start_epoch_millis, end_epoch_millis, target_hours, protocol_name) VALUES (?, NULL, ?, ?)",
            listOf(now, targetHours, protocolName)
        )
        refreshFasting()
    }

    fun endActiveFast() {
        val now = System.currentTimeMillis()
        driver.execute(
            "UPDATE fasting_sessions SET end_epoch_millis = ? WHERE end_epoch_millis IS NULL",
            listOf(now)
        )
        refreshFasting()
    }

    fun deleteFastSession(sessionId: Long) {
        driver.execute("DELETE FROM fasting_sessions WHERE id = ?", listOf(sessionId))
        refreshFasting()
    }
}