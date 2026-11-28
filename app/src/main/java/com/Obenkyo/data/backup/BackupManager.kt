package com.Obenkyo.data.backup

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import com.Obenkyo.data.db.ReferenceDatabase
import com.Obenkyo.data.db.UserProgressDb
import com.Obenkyo.data.model.BackupPayload
import com.Obenkyo.data.model.PersonalListRecord
import com.Obenkyo.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

data class ImportSummary(
    val sessionsImported: Int,
    val weightsImported: Int,
    val listsImported: Int,
    val isLegacyTextList: Boolean = false
)

object BackupManager {

    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportProgressToUri(
        context: Context,
        uri: Uri,
        userDb: UserProgressDb
    ): BackupPayload = withContext(Dispatchers.IO) {
        val payload = userDb.exportPayload()
        val encoded = json.encodeToString(BackupPayload.serializer(), payload)
        context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
            writer.write(encoded)
        } ?: error("Unable to open destination file for backup")
        payload
    }

    suspend fun importProgressFromUri(
        context: Context,
        uri: Uri,
        userDb: UserProgressDb,
        referenceDb: ReferenceDatabase
    ): ImportSummary = withContext(Dispatchers.IO) {
        val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: error("Unable to read selected backup file")

        val trimmed = content.trim()
        if (trimmed.startsWith("{")) {
            val payload = json.decodeFromString(BackupPayload.serializer(), trimmed)
            userDb.importPayload(payload)
            return@withContext ImportSummary(
                sessionsImported = payload.sessions.size,
                weightsImported = payload.weights.size,
                listsImported = payload.lists.size,
                isLegacyTextList = false
            )
        }

        // Legacy Obenkyo plain-text Kanji list format fallback
        val listName = queryDisplayName(context, uri)
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
            ?: "Imported Kanji List"

        val candidateChars = trimmed
            .filter { ch -> Character.UnicodeBlock.of(ch) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS }
            .map { it.toString() }
            .distinct()

        val validKanji = if (candidateChars.isNotEmpty()) {
            referenceDb.getKanjiByChars(candidateChars).map { it.char }
        } else {
            emptyList()
        }

        if (validKanji.isEmpty()) {
            error("Unrecognized backup or empty Kanji list file")
        }

        val payload = BackupPayload(
            version = 2,
            exportedAtMs = System.currentTimeMillis(),
            sessions = emptyList(),
            weights = emptyList(),
            lists = listOf(
                PersonalListRecord(
                    name = listName,
                    listType = "KANJI",
                    createdAtMs = System.currentTimeMillis(),
                    itemKeys = validKanji
                )
            )
        )
        userDb.importPayload(payload)
        ImportSummary(0, 0, 1, isLegacyTextList = true)
    }

    suspend fun importCustomFontFromUri(
        context: Context,
        uri: Uri,
        settingsRepository: SettingsRepository
    ): String = withContext(Dispatchers.IO) {
        val rawName = queryDisplayName(context, uri) ?: "custom_jp_font.ttf"
        val cleanName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val ext = cleanName.substringAfterLast('.', "").lowercase()
        require(ext in setOf("ttf", "otf", "ttc")) {
            "Please select a valid .ttf, .otf, or .ttc Japanese font file"
        }

        val fontsDir = File(context.filesDir, "fonts").apply { mkdirs() }
        val targetFile = File(fontsDir, cleanName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected font file")

        val typeface = runCatching { Typeface.createFromFile(targetFile) }.getOrNull()
        if (typeface == null || targetFile.length() < 1024L) {
            targetFile.delete()
            error("Selected file is not a readable font")
        }

        settingsRepository.setCustomFont(targetFile.absolutePath, rawName)
        rawName
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
    }
}
