package com.Obenkyo.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.Obenkyo.data.model.DbIntegrityReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

sealed interface BootstrapState {
    data object Checking : BootstrapState
    data class Extracting(val progress: Float) : BootstrapState
    data class Ready(val report: DbIntegrityReport) : BootstrapState
    data class Error(val message: String) : BootstrapState
}

/**
 * Safely concatenates bundled split SQLite chunks (assets/myDB_info.db.001..006)
 * into internal app storage (context.getDatabasePath("obenkyo_v2.db")) off the Main thread.
 * Completely eliminates legacy external SD card storage crashes on Android 10–17.
 */
class DatabaseBootstrapManager(private val context: Context) {

    private val _state = MutableStateFlow<BootstrapState>(BootstrapState.Checking)
    val state: StateFlow<BootstrapState> = _state.asStateFlow()

    val dbFile: File
        get() = context.getDatabasePath(DB_FILE_NAME)

    suspend fun ensureInitialized(forceReextract: Boolean = false): DbIntegrityReport =
        withContext(Dispatchers.IO) {
            val target = dbFile
            if (!forceReextract && isValidExistingDb(target)) {
                val report = verifyIntegrityInternal(target)
                if (report.isHealthy) {
                    _state.value = BootstrapState.Ready(report)
                    return@withContext report
                }
            }

            try {
                _state.value = BootstrapState.Extracting(0f)
                assembleSplitAssets(
                    partNames = PART_FILES,
                    openPart = { name -> context.assets.open(name) },
                    targetFile = target,
                    onProgress = { progress ->
                        _state.value = BootstrapState.Extracting(progress)
                    }
                )
                val report = verifyIntegrityInternal(target)
                if (!report.isHealthy) {
                    val msg = "Database integrity verification failed (${report.quickCheckResult})."
                    _state.value = BootstrapState.Error(msg)
                } else {
                    _state.value = BootstrapState.Ready(report)
                }
                report
            } catch (t: Throwable) {
                val msg = t.message ?: "Failed to extract reference database."
                _state.value = BootstrapState.Error(msg)
                DbIntegrityReport(
                    isHealthy = false,
                    dbPath = target.absolutePath,
                    dbSizeBytes = target.length(),
                    quickCheckResult = msg,
                    infoCount = 0,
                    edictCount = 0,
                    kanjivgCount = 0,
                    tatoebaCount = 0
                )
            }
        }

    suspend fun verifyIntegrity(): DbIntegrityReport = withContext(Dispatchers.IO) {
        verifyIntegrityInternal(dbFile)
    }

    private fun isValidExistingDb(file: File): Boolean {
        if (!file.exists() || file.length() < EXPECTED_MIN_BYTES) return false
        return verifyIntegrityInternal(file).isHealthy
    }

    private fun verifyIntegrityInternal(file: File): DbIntegrityReport {
        if (!file.exists()) {
            return DbIntegrityReport(false, file.absolutePath, 0L, "missing", 0, 0, 0, 0)
        }
        return try {
            SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            ).use { db ->
                val quickCheck = db.rawQuery("PRAGMA quick_check", null).use { c ->
                    if (c.moveToFirst()) c.getString(0) else "error"
                }
                val infoCount = queryCount(db, "INFO")
                val edictCount = queryCount(db, "EDICT")
                val kanjivgCount = queryCount(db, "KANJIVG")
                val tatoebaCount = queryCount(db, "TATOEBA")
                val healthy = quickCheck.equals("ok", ignoreCase = true) &&
                    infoCount >= 2494 &&
                    edictCount >= 16725 &&
                    kanjivgCount >= 10676 &&
                    tatoebaCount >= 112
                DbIntegrityReport(
                    isHealthy = healthy,
                    dbPath = file.absolutePath,
                    dbSizeBytes = file.length(),
                    quickCheckResult = quickCheck,
                    infoCount = infoCount,
                    edictCount = edictCount,
                    kanjivgCount = kanjivgCount,
                    tatoebaCount = tatoebaCount
                )
            }
        } catch (t: Throwable) {
            DbIntegrityReport(false, file.absolutePath, file.length(), t.message ?: "error", 0, 0, 0, 0)
        }
    }

    private fun queryCount(db: SQLiteDatabase, table: String): Int {
        return db.rawQuery("SELECT COUNT(*) FROM $table", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    companion object {
        const val DB_FILE_NAME = "obenkyo_v2.db"
        const val EXPECTED_MIN_BYTES = 5_500_000L
        val PART_FILES = (1..6).map { "myDB_info.db.%03d".format(it) }
        private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

        fun assembleSplitAssets(
            partNames: List<String>,
            openPart: (String) -> InputStream,
            targetFile: File,
            onProgress: (Float) -> Unit = {}
        ): File {
            val parent = targetFile.parentFile ?: error("Database path missing parent directory")
            if (!parent.exists()) parent.mkdirs()

            val tmpFile = File(parent, "${targetFile.name}.tmp")
            if (tmpFile.exists()) tmpFile.delete()

            val buffer = ByteArray(64 * 1024)
            var totalBytes = 0L
            FileOutputStream(tmpFile).use { out ->
                partNames.forEachIndexed { index, partName ->
                    openPart(partName).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                    onProgress((index + 1).toFloat() / partNames.size)
                }
                out.fd.sync()
            }

            if (totalBytes < 16L) {
                tmpFile.delete()
                error("Assembled database too small: $totalBytes bytes")
            }

            val header = ByteArray(16)
            tmpFile.inputStream().use { it.read(header) }
            if (!header.contentEquals(SQLITE_MAGIC)) {
                tmpFile.delete()
                error("Assembled file does not have a valid SQLite header")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            return targetFile
        }
    }
}
