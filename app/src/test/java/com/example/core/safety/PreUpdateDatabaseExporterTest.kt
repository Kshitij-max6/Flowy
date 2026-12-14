package com.example.core.safety

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreUpdateDatabaseExporterTest {

    private lateinit var context: Context
    private lateinit var preUpdateDir: File
    private lateinit var liveDbFile: File
    private lateinit var exportOutDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preUpdateDir = File(context.filesDir, "pre_update_backup").apply {
            deleteRecursively()
            mkdirs()
        }
        liveDbFile = context.getDatabasePath(DatabaseSafety.DB_NAME).apply {
            parentFile?.mkdirs()
            delete()
        }
        File("${liveDbFile.path}-wal").delete()
        File("${liveDbFile.path}-shm").delete()
        exportOutDir = File(context.cacheDir, "test_exports").apply {
            deleteRecursively()
            mkdirs()
        }
        context.getSharedPreferences("flowly_safety", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        preUpdateDir.deleteRecursively()
        liveDbFile.delete()
        File("${liveDbFile.path}-wal").delete()
        File("${liveDbFile.path}-shm").delete()
        exportOutDir.deleteRecursively()
        context.getSharedPreferences("flowly_safety", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun export_doesNotModifySourceBackupFilesLiveDbOrMetadata() {
        val novMillis = epochMillis(2026, Calendar.NOVEMBER, 15, 10, 0)
        val decMillis = epochMillis(2026, Calendar.DECEMBER, 10, 14, 30)

        // Create pre_update_backup with WAL mode and both Nov + Dec transactions
        val preUpdateDb = File(preUpdateDir, DatabaseSafety.DB_NAME)
        createSampleFlowlyDb(
            file = preUpdateDb,
            enableWal = true,
            transactions = listOf(
                Triple(novMillis, 1200.0, "SECRET_NOV_RENT_NOTE"),
                Triple(decMillis, 4500.0, "SECRET_DEC_SALARY_NOTE")
            ),
            keepWalOpenWhileCopying = true
        )

        // Create a distinct live DB (simulating restored November-only live DB)
        createSampleFlowlyDb(
            file = liveDbFile,
            enableWal = false,
            transactions = listOf(Triple(novMillis, 999.0, "LIVE_NOV_ONLY")),
            keepWalOpenWhileCopying = false
        )

        // Populate flowly_safety metadata
        val prefs = context.getSharedPreferences("flowly_safety", Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("last_seen_version_code", 10302)
            .putLong("pre_update_backup_time", 1796900000000L)
            .putString("pre_update_backup_version_name", "1.3.2")
            .commit()

        val sourceHashesBefore = snapshotHashes(preUpdateDir)
        val liveHashesBefore = snapshotHashes(liveDbFile.parentFile!!, prefix = DatabaseSafety.DB_NAME)

        val outDb = File(exportOutDir, "exported.db")
        val outReport = File(exportOutDir, "report.txt")

        val result = PreUpdateDatabaseExporter.exportPreUpdateDatabase(
            context = context,
            dbTargetUri = Uri.fromFile(outDb),
            reportTargetUri = Uri.fromFile(outReport)
        )

        assertTrue("Expected Success, got $result", result is PreUpdateDatabaseExporter.ExportResult.Success)
        val success = result as PreUpdateDatabaseExporter.ExportResult.Success
        assertTrue(outDb.exists() && outDb.length() > 0L)
        assertTrue(outReport.exists() && outReport.length() > 0L)

        // 1. Source pre_update_backup files are byte-for-byte unchanged
        val sourceHashesAfter = snapshotHashes(preUpdateDir)
        assertEquals(sourceHashesBefore.keys, sourceHashesAfter.keys)
        for (name in sourceHashesBefore.keys) {
            assertArrayEquals("Source file $name was modified!", sourceHashesBefore[name], sourceHashesAfter[name])
        }

        // 2. Live DB files are byte-for-byte unchanged
        val liveHashesAfter = snapshotHashes(liveDbFile.parentFile!!, prefix = DatabaseSafety.DB_NAME)
        assertEquals(liveHashesBefore.keys, liveHashesAfter.keys)
        for (name in liveHashesBefore.keys) {
            assertArrayEquals("Live file $name was modified!", liveHashesBefore[name], liveHashesAfter[name])
        }

        // 3. Backup metadata is unchanged
        assertEquals(10302, prefs.getInt("last_seen_version_code", -1))
        assertEquals(1796900000000L, prefs.getLong("pre_update_backup_time", -1L))
        assertEquals("1.3.2", prefs.getString("pre_update_backup_version_name", null))

        // 4. Diagnostic report contains schema, date range, monthly counts, and NO sensitive details
        val reportText = outReport.readText()
        assertTrue(reportText.contains("pre_update_backup_version_name: 1.3.2"))
        assertTrue(reportText.contains("Total transactions: 2"))
        assertTrue(reportText.contains("2026-11: 1"))
        assertTrue(reportText.contains("2026-12: 1"))
        assertTrue(reportText.contains("transactions"))
        assertTrue(reportText.contains("dateTime"))
        assertFalse(reportText.contains("SECRET_NOV_RENT_NOTE"))
        assertFalse(reportText.contains("SECRET_DEC_SALARY_NOTE"))
        assertFalse(reportText.contains("4500"))

        // 5. Exported .db is standalone, passes quick_check, and has both transactions
        val exportedSqlite = SQLiteDatabase.openDatabase(outDb.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            exportedSqlite.rawQuery("PRAGMA quick_check", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("ok", c.getString(0))
            }
            exportedSqlite.rawQuery("SELECT COUNT(*) FROM transactions", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(2, c.getInt(0))
            }
        } finally {
            exportedSqlite.close()
        }
        assertEquals(2, success.report.totalTransactions)
    }

    @Test
    fun export_handlesMissingWalAndShmSafely() {
        val decMillis = epochMillis(2026, Calendar.DECEMBER, 5, 9, 15)
        val preUpdateDb = File(preUpdateDir, DatabaseSafety.DB_NAME)
        createSampleFlowlyDb(
            file = preUpdateDb,
            enableWal = false,
            transactions = listOf(Triple(decMillis, 250.0, "DEC_NOTE")),
            keepWalOpenWhileCopying = false
        )
        assertFalse(File("${preUpdateDb.path}-wal").exists())
        assertFalse(File("${preUpdateDb.path}-shm").exists())

        val outDb = File(exportOutDir, "standalone.db")
        val result = PreUpdateDatabaseExporter.exportPreUpdateDatabase(
            context = context,
            dbTargetUri = Uri.fromFile(outDb)
        )

        assertTrue(result is PreUpdateDatabaseExporter.ExportResult.Success)
        val report = (result as PreUpdateDatabaseExporter.ExportResult.Success).report
        assertFalse(report.walPresent)
        assertFalse(report.shmPresent)
        assertTrue(report.quickCheckPassed)
        assertEquals(1, report.totalTransactions)
        assertEquals(listOf("2026-12" to 1), report.countsByMonth)
    }

    @Test
    fun export_handlesWalWithMissingShmSafely() {
        val decMillis = epochMillis(2026, Calendar.DECEMBER, 8, 18, 0)
        val preUpdateDb = File(preUpdateDir, DatabaseSafety.DB_NAME)
        createSampleFlowlyDb(
            file = preUpdateDb,
            enableWal = true,
            transactions = listOf(Triple(decMillis, 750.0, "DEC_WAL_NOTE")),
            keepWalOpenWhileCopying = true
        )
        // Remove only -shm from pre_update_backup to verify safe staged recovery
        File("${preUpdateDb.path}-shm").delete()
        assertTrue(File("${preUpdateDb.path}-wal").exists())
        assertFalse(File("${preUpdateDb.path}-shm").exists())

        val outDb = File(exportOutDir, "wal_recovered.db")
        val result = PreUpdateDatabaseExporter.exportPreUpdateDatabase(
            context = context,
            dbTargetUri = Uri.fromFile(outDb)
        )

        assertTrue("Expected Success when -shm is absent, got $result", result is PreUpdateDatabaseExporter.ExportResult.Success)
        val report = (result as PreUpdateDatabaseExporter.ExportResult.Success).report
        assertTrue(report.walPresent)
        assertFalse(report.shmPresent)
        assertTrue(report.walCheckpointed)
        assertEquals(1, report.totalTransactions)
        // Original -shm was not created in source pre_update_backup
        assertFalse(File("${preUpdateDb.path}-shm").exists())
    }

    @Test
    fun export_includesCommittedWalTransactionsInStandaloneDb() {
        val novMillis = epochMillis(2026, Calendar.NOVEMBER, 20, 11, 0)
        val decMillis1 = epochMillis(2026, Calendar.DECEMBER, 2, 13, 0)
        val decMillis2 = epochMillis(2026, Calendar.DECEMBER, 12, 19, 45)

        val preUpdateDb = File(preUpdateDir, DatabaseSafety.DB_NAME)
        val db = SQLiteDatabase.openOrCreateDatabase(preUpdateDb, null)
        db.enableWriteAheadLogging()
        db.rawQuery("PRAGMA wal_autocheckpoint = 0", null).use { it.moveToFirst() }
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                amount REAL NOT NULL,
                type TEXT NOT NULL,
                categoryId INTEGER NOT NULL,
                accountId INTEGER NOT NULL,
                destinationAccountId INTEGER,
                bookId INTEGER NOT NULL DEFAULT 1,
                dateTime INTEGER NOT NULL,
                note TEXT NOT NULL,
                attachmentUri TEXT,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "INSERT INTO transactions (amount, type, categoryId, accountId, bookId, dateTime, note, createdAt, updatedAt) " +
                "VALUES (100.0, 'EXPENSE', 1, 1, 1, ?, 'NOV_BASE', ?, ?)",
            arrayOf<Any>(novMillis, novMillis, novMillis)
        )
        // Checkpoint November row into main DB, then disable autocheckpoint so December rows stay ONLY in WAL
        db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        db.execSQL(
            "INSERT INTO transactions (amount, type, categoryId, accountId, bookId, dateTime, note, createdAt, updatedAt) " +
                "VALUES (250.0, 'EXPENSE', 1, 1, 1, ?, 'DEC_WAL_1', ?, ?)",
            arrayOf<Any>(decMillis1, decMillis1, decMillis1)
        )
        db.execSQL(
            "INSERT INTO transactions (amount, type, categoryId, accountId, bookId, dateTime, note, createdAt, updatedAt) " +
                "VALUES (350.0, 'EXPENSE', 1, 1, 1, ?, 'DEC_WAL_2', ?, ?)",
            arrayOf<Any>(decMillis2, decMillis2, decMillis2)
        )

        val walSrc = File("${preUpdateDb.path}-wal")
        val shmSrc = File("${preUpdateDb.path}-shm")
        assertTrue("Expected non-empty WAL", walSrc.exists() && walSrc.length() > 0L)
        val rawMainBytes = preUpdateDb.readBytes()
        val rawWalBytes = walSrc.readBytes()
        val rawShmBytes = if (shmSrc.exists()) shmSrc.readBytes() else ByteArray(0)
        db.close()

        // Restore the pre-checkpointed main+wal+shm state into pre_update_backup
        preUpdateDb.writeBytes(rawMainBytes)
        walSrc.writeBytes(rawWalBytes)
        if (rawShmBytes.isNotEmpty()) shmSrc.writeBytes(rawShmBytes)

        // Confirm raw main DB alone (copied without WAL) only has the 1 November row
        val mainOnlyCopy = File(exportOutDir, "main_only_check.db")
        mainOnlyCopy.writeBytes(rawMainBytes)
        val mainOnlyDb = SQLiteDatabase.openDatabase(mainOnlyCopy.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            mainOnlyDb.rawQuery("SELECT COUNT(*) FROM transactions", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
            }
        } finally {
            mainOnlyDb.close()
        }

        val outDb = File(exportOutDir, "standalone_with_wal.db")
        val result = PreUpdateDatabaseExporter.exportPreUpdateDatabase(
            context = context,
            dbTargetUri = Uri.fromFile(outDb)
        )
        assertTrue("Expected Success, got $result", result is PreUpdateDatabaseExporter.ExportResult.Success)
        val report = (result as PreUpdateDatabaseExporter.ExportResult.Success).report
        assertTrue(report.walCheckpointed)
        assertEquals(3, report.totalTransactions)
        assertEquals(listOf("2026-11" to 1, "2026-12" to 2), report.countsByMonth)

        // Verify the exported standalone DB (with NO -wal file) has all 3 committed rows
        assertFalse(File("${outDb.path}-wal").exists())
        val exportedDb = SQLiteDatabase.openDatabase(outDb.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            exportedDb.rawQuery("PRAGMA quick_check", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("ok", c.getString(0))
            }
            exportedDb.rawQuery("SELECT COUNT(*) FROM transactions", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(3, c.getInt(0))
            }
        } finally {
            exportedDb.close()
        }
    }

    @Test
    fun export_failsSafelyWhenDatabaseIsCorruptOrInconsistent() {
        val preUpdateDb = File(preUpdateDir, DatabaseSafety.DB_NAME)
        preUpdateDb.writeBytes(ByteArray(256) { 0x42.toByte() })

        val outDb = File(exportOutDir, "should_not_exist.db")
        val result = PreUpdateDatabaseExporter.exportPreUpdateDatabase(
            context = context,
            dbTargetUri = Uri.fromFile(outDb)
        )

        assertTrue(result is PreUpdateDatabaseExporter.ExportResult.Failure)
        assertFalse(outDb.exists())
    }

    @Test
    fun export_failsSafelyWhenBackupMissing() {
        val outDb = File(exportOutDir, "missing.db")
        val result = PreUpdateDatabaseExporter.exportPreUpdateDatabase(
            context = context,
            dbTargetUri = Uri.fromFile(outDb)
        )
        assertTrue(result is PreUpdateDatabaseExporter.ExportResult.Failure)
        assertFalse(outDb.exists())
    }

    private fun createSampleFlowlyDb(
        file: File,
        enableWal: Boolean,
        transactions: List<Triple<Long, Double, String>>,
        keepWalOpenWhileCopying: Boolean
    ) {
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        if (enableWal) {
            db.enableWriteAheadLogging()
        }
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                amount REAL NOT NULL,
                type TEXT NOT NULL,
                categoryId INTEGER NOT NULL,
                accountId INTEGER NOT NULL,
                destinationAccountId INTEGER,
                bookId INTEGER NOT NULL DEFAULT 1,
                dateTime INTEGER NOT NULL,
                note TEXT NOT NULL,
                attachmentUri TEXT,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        for ((dt, amount, note) in transactions) {
            db.execSQL(
                "INSERT INTO transactions (amount, type, categoryId, accountId, bookId, dateTime, note, createdAt, updatedAt) " +
                    "VALUES (?, 'EXPENSE', 1, 1, 1, ?, ?, ?, ?)",
                arrayOf<Any>(amount, dt, note, dt, dt)
            )
        }
        if (keepWalOpenWhileCopying && enableWal) {
            // Snapshot -wal and -shm while WAL has uncommitted/uncheckpointed frames,
            // simulating an app copy before full checkpoint.
            val walSrc = File("${file.path}-wal")
            val shmSrc = File("${file.path}-shm")
            val walBytes = if (walSrc.exists()) walSrc.readBytes() else ByteArray(0)
            val shmBytes = if (shmSrc.exists()) shmSrc.readBytes() else ByteArray(0)
            val mainBytes = file.readBytes()
            db.close()
            file.writeBytes(mainBytes)
            if (walBytes.isNotEmpty()) walSrc.writeBytes(walBytes)
            if (shmBytes.isNotEmpty()) shmSrc.writeBytes(shmBytes)
        } else {
            db.close()
        }
    }

    private fun snapshotHashes(dir: File, prefix: String = ""): Map<String, ByteArray> {
        val md = MessageDigest.getInstance("SHA-256")
        return dir.listFiles()
            ?.filter { it.isFile && (prefix.isEmpty() || it.name.startsWith(prefix)) }
            ?.sortedBy { it.name }
            ?.associate { f -> f.name to md.digest(f.readBytes()) }
            ?: emptyMap()
    }

    private fun epochMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.set(year, month, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
