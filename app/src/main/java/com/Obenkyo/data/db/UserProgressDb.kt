package com.Obenkyo.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.Obenkyo.data.model.BackupPayload
import com.Obenkyo.data.model.DailyActivityPoint
import com.Obenkyo.data.model.ItemWeightRecord
import com.Obenkyo.data.model.PersonalListRecord
import com.Obenkyo.data.model.PersonalListSummary
import com.Obenkyo.data.model.StudySession
import com.Obenkyo.domain.WeightedEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Writable user-progress SQLite database (obenkyo_user.db), strictly separate from the
 * immutable bundled reference DB (obenkyo_v2.db). Powers real metrics, statistical weights,
 * study sessions, and personal study lists.
 */
class UserProgressDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    private val changeTick = MutableStateFlow(0L)

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE study_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                module TEXT NOT NULL,
                items_reviewed INTEGER NOT NULL,
                correct_count INTEGER NOT NULL,
                duration_seconds INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_sessions_time ON study_sessions (timestamp_ms)")

        db.execSQL(
            """
            CREATE TABLE item_weights (
                item_type TEXT NOT NULL,
                item_key TEXT NOT NULL,
                weight INTEGER NOT NULL DEFAULT 25,
                correct_count INTEGER NOT NULL DEFAULT 0,
                error_count INTEGER NOT NULL DEFAULT 0,
                last_reviewed_ms INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (item_type, item_key)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_weights_type_weight ON item_weights (item_type, weight)")

        db.execSQL(
            """
            CREATE TABLE personal_lists (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL UNIQUE,
                list_type TEXT NOT NULL,
                created_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE personal_list_items (
                list_id INTEGER NOT NULL,
                item_key TEXT NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (list_id, item_key),
                FOREIGN KEY (list_id) REFERENCES personal_lists(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun observeChanges(): Flow<Long> = changeTick

    private fun notifyChanged() {
        changeTick.value = changeTick.value + 1
    }

    suspend fun recordSession(
        module: String,
        itemsReviewed: Int,
        correctCount: Int,
        durationSeconds: Int,
        timestampMs: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        if (itemsReviewed <= 0) return@withContext
        val cv = ContentValues().apply {
            put("timestamp_ms", timestampMs)
            put("module", module)
            put("items_reviewed", itemsReviewed)
            put("correct_count", correctCount.coerceIn(0, itemsReviewed))
            put("duration_seconds", durationSeconds.coerceAtLeast(1))
        }
        writableDatabase.insert("study_sessions", null, cv)
        notifyChanged()
    }

    suspend fun recordItemReview(
        itemType: String,
        itemKey: String,
        isCorrect: Boolean,
        timestampMs: Long = System.currentTimeMillis()
    ): ItemWeightRecord = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val existing = getWeightRecordSync(db, itemType, itemKey)
        val prevWeight = existing?.weight ?: WeightedEngine.DEFAULT_WEIGHT
        val newWeight = WeightedEngine.nextWeight(prevWeight, isCorrect)
        val newCorrect = (existing?.correctCount ?: 0) + if (isCorrect) 1 else 0
        val newError = (existing?.errorCount ?: 0) + if (isCorrect) 0 else 1

        val cv = ContentValues().apply {
            put("item_type", itemType)
            put("item_key", itemKey)
            put("weight", newWeight)
            put("correct_count", newCorrect)
            put("error_count", newError)
            put("last_reviewed_ms", timestampMs)
        }
        db.insertWithOnConflict("item_weights", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        notifyChanged()
        ItemWeightRecord(itemType, itemKey, newWeight, newCorrect, newError, timestampMs)
    }

    suspend fun restoreItemWeight(previous: ItemWeightRecord?, itemType: String, itemKey: String) =
        withContext(Dispatchers.IO) {
            val db = writableDatabase
            if (previous == null) {
                db.delete("item_weights", "item_type = ? AND item_key = ?", arrayOf(itemType, itemKey))
            } else {
                val cv = ContentValues().apply {
                    put("item_type", previous.itemType)
                    put("item_key", previous.itemKey)
                    put("weight", previous.weight)
                    put("correct_count", previous.correctCount)
                    put("error_count", previous.errorCount)
                    put("last_reviewed_ms", previous.lastReviewedMs)
                }
                db.insertWithOnConflict("item_weights", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            notifyChanged()
        }

    suspend fun getWeightMap(itemType: String): Map<String, ItemWeightRecord> =
        withContext(Dispatchers.IO) {
            val out = mutableMapOf<String, ItemWeightRecord>()
            readableDatabase.rawQuery(
                "SELECT item_type, item_key, weight, correct_count, error_count, last_reviewed_ms FROM item_weights WHERE item_type = ?",
                arrayOf(itemType)
            ).use { c ->
                while (c.moveToNext()) {
                    val rec = ItemWeightRecord(
                        itemType = c.getString(0),
                        itemKey = c.getString(1),
                        weight = c.getInt(2),
                        correctCount = c.getInt(3),
                        errorCount = c.getInt(4),
                        lastReviewedMs = c.getLong(5)
                    )
                    out[rec.itemKey] = rec
                }
            }
            out
        }

    suspend fun getWeightRecord(itemType: String, itemKey: String): ItemWeightRecord? =
        withContext(Dispatchers.IO) {
            getWeightRecordSync(readableDatabase, itemType, itemKey)
        }

    private fun getWeightRecordSync(db: SQLiteDatabase, itemType: String, itemKey: String): ItemWeightRecord? {
        return db.rawQuery(
            "SELECT item_type, item_key, weight, correct_count, error_count, last_reviewed_ms FROM item_weights WHERE item_type = ? AND item_key = ?",
            arrayOf(itemType, itemKey)
        ).use { c ->
            if (c.moveToFirst()) {
                ItemWeightRecord(
                    itemType = c.getString(0),
                    itemKey = c.getString(1),
                    weight = c.getInt(2),
                    correctCount = c.getInt(3),
                    errorCount = c.getInt(4),
                    lastReviewedMs = c.getLong(5)
                )
            } else null
        }
    }

    suspend fun getWeakKeys(itemType: String, minWeight: Int = 22, limit: Int = 50): List<String> =
        withContext(Dispatchers.IO) {
            val out = mutableListOf<String>()
            readableDatabase.rawQuery(
                "SELECT item_key FROM item_weights WHERE item_type = ? AND weight >= ? ORDER BY weight DESC, last_reviewed_ms ASC LIMIT ?",
                arrayOf(itemType, minWeight.toString(), limit.toString())
            ).use { c ->
                while (c.moveToNext()) out.add(c.getString(0))
            }
            out
        }

    suspend fun resetAllWeights() = withContext(Dispatchers.IO) {
        writableDatabase.delete("item_weights", null, null)
        notifyChanged()
    }

    suspend fun getAllSessions(moduleFilter: String? = null): List<StudySession> =
        withContext(Dispatchers.IO) {
            val sql = if (moduleFilter.isNullOrBlank()) {
                "SELECT id, timestamp_ms, module, items_reviewed, correct_count, duration_seconds FROM study_sessions ORDER BY timestamp_ms DESC"
            } else {
                "SELECT id, timestamp_ms, module, items_reviewed, correct_count, duration_seconds FROM study_sessions WHERE module = ? ORDER BY timestamp_ms DESC"
            }
            val args = if (moduleFilter.isNullOrBlank()) null else arrayOf(moduleFilter)
            val list = mutableListOf<StudySession>()
            readableDatabase.rawQuery(sql, args).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        StudySession(
                            id = c.getLong(0),
                            timestampMs = c.getLong(1),
                            module = c.getString(2),
                            itemsReviewed = c.getInt(3),
                            correctCount = c.getInt(4),
                            durationSeconds = c.getInt(5)
                        )
                    )
                }
            }
            list
        }

    suspend fun getDailyActivity(days: Int, moduleFilter: String? = null): List<DailyActivityPoint> =
        withContext(Dispatchers.IO) {
            val sessions = getAllSessions(moduleFilter)
            val tz = TimeZone.getDefault()
            val todayDay = WeightedEngine.epochDay(System.currentTimeMillis(), tz)
            val startDay = todayDay - (days - 1)

            val grouped = sessions.groupBy { WeightedEngine.epochDay(it.timestampMs, tz) }
            val shortFmt = if (days <= 7) {
                SimpleDateFormat("EEE", Locale.getDefault())
            } else {
                SimpleDateFormat("d", Locale.getDefault())
            }
            val fullFmt = SimpleDateFormat("MMM d", Locale.getDefault())

            (startDay..todayDay).map { day ->
                val daySessions = grouped[day].orEmpty()
                val cal = Calendar.getInstance(tz).apply {
                    timeInMillis = day * 86_400_000L
                }
                val dateObj = cal.time
                DailyActivityPoint(
                    label = shortFmt.format(dateObj),
                    fullDateLabel = fullFmt.format(dateObj),
                    itemsReviewed = daySessions.sumOf { it.itemsReviewed },
                    sessionsCount = daySessions.size,
                    correctCount = daySessions.sumOf { it.correctCount }
                )
            }
        }

    // --- Personal Lists ---

    fun observePersonalLists(): Flow<List<PersonalListSummary>> = changeTick.map {
        getPersonalListsSync()
    }

    suspend fun getPersonalLists(): List<PersonalListSummary> = withContext(Dispatchers.IO) {
        getPersonalListsSync()
    }

    private fun getPersonalListsSync(): List<PersonalListSummary> {
        val list = mutableListOf<PersonalListSummary>()
        readableDatabase.rawQuery(
            """
            SELECT p.id, p.name, p.list_type, COUNT(i.item_key), p.created_at_ms
            FROM personal_lists p
            LEFT JOIN personal_list_items i ON p.id = i.list_id
            GROUP BY p.id
            ORDER BY p.created_at_ms DESC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    PersonalListSummary(
                        id = c.getLong(0),
                        name = c.getString(1),
                        listType = c.getString(2),
                        itemCount = c.getInt(3),
                        createdAtMs = c.getLong(4)
                    )
                )
            }
        }
        return list
    }

    suspend fun createPersonalList(name: String, listType: String): Long =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isEmpty()) return@withContext -1L
            val cv = ContentValues().apply {
                put("name", clean)
                put("list_type", listType)
                put("created_at_ms", System.currentTimeMillis())
            }
            val id = writableDatabase.insertWithOnConflict(
                "personal_lists",
                null,
                cv,
                SQLiteDatabase.CONFLICT_IGNORE
            )
            if (id > 0) notifyChanged()
            id
        }

    suspend fun renamePersonalList(listId: Long, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty()) return@withContext
        val cv = ContentValues().apply { put("name", clean) }
        writableDatabase.update("personal_lists", cv, "id = ?", arrayOf(listId.toString()))
        notifyChanged()
    }

    suspend fun deletePersonalList(listId: Long) = withContext(Dispatchers.IO) {
        writableDatabase.delete("personal_lists", "id = ?", arrayOf(listId.toString()))
        notifyChanged()
    }

    suspend fun getListItemKeys(listId: Long): List<String> = withContext(Dispatchers.IO) {
        val keys = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT item_key FROM personal_list_items WHERE list_id = ? ORDER BY sort_order ASC, rowid ASC",
            arrayOf(listId.toString())
        ).use { c ->
            while (c.moveToNext()) keys.add(c.getString(0))
        }
        keys
    }

    suspend fun getListsContainingItem(listType: String, itemKey: String): Set<Long> =
        withContext(Dispatchers.IO) {
            val ids = mutableSetOf<Long>()
            readableDatabase.rawQuery(
                """
                SELECT i.list_id FROM personal_list_items i
                JOIN personal_lists p ON p.id = i.list_id
                WHERE p.list_type = ? AND i.item_key = ?
                """.trimIndent(),
                arrayOf(listType, itemKey)
            ).use { c ->
                while (c.moveToNext()) ids.add(c.getLong(0))
            }
            ids
        }

    suspend fun toggleItemInList(listId: Long, itemKey: String): Boolean =
        withContext(Dispatchers.IO) {
            val db = writableDatabase
            val exists = db.rawQuery(
                "SELECT 1 FROM personal_list_items WHERE list_id = ? AND item_key = ?",
                arrayOf(listId.toString(), itemKey)
            ).use { it.moveToFirst() }
            if (exists) {
                db.delete(
                    "personal_list_items",
                    "list_id = ? AND item_key = ?",
                    arrayOf(listId.toString(), itemKey)
                )
                notifyChanged()
                false
            } else {
                val maxOrder = db.rawQuery(
                    "SELECT COALESCE(MAX(sort_order), 0) + 1 FROM personal_list_items WHERE list_id = ?",
                    arrayOf(listId.toString())
                ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
                val cv = ContentValues().apply {
                    put("list_id", listId)
                    put("item_key", itemKey)
                    put("sort_order", maxOrder)
                }
                db.insertWithOnConflict("personal_list_items", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                notifyChanged()
                true
            }
        }

    suspend fun exportPayload(): BackupPayload = withContext(Dispatchers.IO) {
        val sessions = getAllSessions()
        val weights = mutableListOf<ItemWeightRecord>()
        readableDatabase.rawQuery(
            "SELECT item_type, item_key, weight, correct_count, error_count, last_reviewed_ms FROM item_weights",
            null
        ).use { c ->
            while (c.moveToNext()) {
                weights.add(
                    ItemWeightRecord(
                        itemType = c.getString(0),
                        itemKey = c.getString(1),
                        weight = c.getInt(2),
                        correctCount = c.getInt(3),
                        errorCount = c.getInt(4),
                        lastReviewedMs = c.getLong(5)
                    )
                )
            }
        }
        val lists = getPersonalListsSync().map { summary ->
            val keys = mutableListOf<String>()
            readableDatabase.rawQuery(
                "SELECT item_key FROM personal_list_items WHERE list_id = ? ORDER BY sort_order ASC",
                arrayOf(summary.id.toString())
            ).use { c ->
                while (c.moveToNext()) keys.add(c.getString(0))
            }
            PersonalListRecord(
                id = summary.id,
                name = summary.name,
                listType = summary.listType,
                createdAtMs = summary.createdAtMs,
                itemKeys = keys
            )
        }
        BackupPayload(
            exportedAtMs = System.currentTimeMillis(),
            sessions = sessions,
            weights = weights,
            lists = lists
        )
    }

    suspend fun importPayload(payload: BackupPayload) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("personal_list_items", null, null)
            db.delete("personal_lists", null, null)
            db.delete("item_weights", null, null)
            db.delete("study_sessions", null, null)

            for (s in payload.sessions) {
                val cv = ContentValues().apply {
                    put("timestamp_ms", s.timestampMs)
                    put("module", s.module)
                    put("items_reviewed", s.itemsReviewed)
                    put("correct_count", s.correctCount)
                    put("duration_seconds", s.durationSeconds)
                }
                db.insert("study_sessions", null, cv)
            }
            for (w in payload.weights) {
                val cv = ContentValues().apply {
                    put("item_type", w.itemType)
                    put("item_key", w.itemKey)
                    put("weight", w.weight)
                    put("correct_count", w.correctCount)
                    put("error_count", w.errorCount)
                    put("last_reviewed_ms", w.lastReviewedMs)
                }
                db.insertWithOnConflict("item_weights", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            for (l in payload.lists) {
                val lcv = ContentValues().apply {
                    put("name", l.name)
                    put("list_type", l.listType)
                    put("created_at_ms", l.createdAtMs)
                }
                val newId = db.insertWithOnConflict("personal_lists", null, lcv, SQLiteDatabase.CONFLICT_REPLACE)
                if (newId > 0) {
                    l.itemKeys.forEachIndexed { idx, key ->
                        val icv = ContentValues().apply {
                            put("list_id", newId)
                            put("item_key", key)
                            put("sort_order", idx)
                        }
                        db.insertWithOnConflict("personal_list_items", null, icv, SQLiteDatabase.CONFLICT_REPLACE)
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
    }

    companion object {
        private const val DB_NAME = "obenkyo_user.db"
        private const val DB_VERSION = 1
    }
}
