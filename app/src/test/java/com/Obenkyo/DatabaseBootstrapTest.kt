package com.Obenkyo

import com.Obenkyo.data.db.DatabaseBootstrapManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

class DatabaseBootstrapTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun assembleSplitAssets_concatenatesPartsAndValidatesHeader() {
        val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        val payload = ByteArray(128) { (it % 251).toByte() }
        val full = header + payload
        val part1 = full.copyOfRange(0, 50)
        val part2 = full.copyOfRange(50, full.size)

        val parts = mapOf("db.001" to part1, "db.002" to part2)
        val outFile = File(tempFolder.root, "nested/obenkyo_v2.db")
        val progressValues = mutableListOf<Float>()

        val result = DatabaseBootstrapManager.assembleSplitAssets(
            partNames = listOf("db.001", "db.002"),
            openPart = { ByteArrayInputStream(parts.getValue(it)) },
            targetFile = outFile,
            onProgress = { progressValues.add(it) }
        )

        assertTrue(result.exists())
        assertEquals(full.size.toLong(), result.length())
        assertTrue(result.readBytes().contentEquals(full))
        assertEquals(listOf(0.5f, 1.0f), progressValues)
    }

    @Test(expected = IllegalStateException::class)
    fun assembleSplitAssets_rejectsCorruptSqliteHeader() {
        val bad = "NOT_A_SQLITE_FILE_12345".toByteArray(Charsets.US_ASCII)
        val outFile = File(tempFolder.root, "bad.db")
        DatabaseBootstrapManager.assembleSplitAssets(
            partNames = listOf("bad.001"),
            openPart = { ByteArrayInputStream(bad) },
            targetFile = outFile
        )
    }

    @Test
    fun bundledSplitDatabaseAssets_existAndAssembleToExactByteLength() {
        val assetsDir = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { File(it, "myDB_info.db.001").exists() }

        requireNotNull(assetsDir) { "Could not locate bundled assets/myDB_info.db.001..006" }

        val outFile = File(tempFolder.root, "assembled_real.db")
        val assembled = DatabaseBootstrapManager.assembleSplitAssets(
            partNames = DatabaseBootstrapManager.PART_FILES,
            openPart = { File(assetsDir, it).inputStream() },
            targetFile = outFile
        )

        assertEquals(5_582_848L, assembled.length())
        val magic = ByteArray(16)
        assembled.inputStream().use { it.read(magic) }
        assertEquals("SQLite format 3\u0000", String(magic, Charsets.US_ASCII))
    }
}
