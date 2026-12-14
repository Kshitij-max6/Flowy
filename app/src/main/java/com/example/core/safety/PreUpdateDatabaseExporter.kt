package com.example.core.safety

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Safe, strictly read-only diagnostic exporter for `files/pre_update_backup/flowly_database`.
 *
 * - Never opens or modifies the live Room database (`databases/flowly_database`).
 * - Never modifies `files/pre_update_backup/`, `files/replaced_db/`, or `flowly_safety` preferences.
 * - Copies source files to an isolated temporary directory in `cacheDir`, verifies file stability
 *   and SQLite integrity (`PRAGMA quick_check`), folds any staged WAL into the staged snapshot,
 *   and writes the verified snapshot to a user-chosen Storage Access Framework `Uri`.
 */
object PreUpdateDatabaseExporter {

    private const val BACKUP_DIR_NAME = "pre_update_backup"
    private const val PREFS_NAME = "flowly_safety"
    private const val KEY_LAST_VERSION_CODE = "last_seen_version_code"
    private const val KEY_BACKUP_TIME = "pre_update_backup_time"
    private const val KEY_BACKUP_FROM_VERSION = "pre_update_backup_version_name"
    private val SUFFIXES = listOf("", "-wal", "-shm")
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    data class PreUpdateDiagnosticReport(
        val backupTimeMillis: Long?,
        val backupFromVersion: String?,
        val lastSeenVersionCode: Int?,
        val mainDbBytes: Long,
        val walBytes: Long,
        val shmBytes: Long,
        val walPresent: Boolean,
        val shmPresent: Boolean,
        val walCheckpointed: Boolean,
        val quickCheckPassed: Boolean,
        val tables: List<String>,
        val transactionTableSchema: List<String>,
        val totalTransactions: Int,
        val earliestTransactionMillis: Long?,
        val latestTransactionMillis: Long?,
        val countsByMonth: List<Pair<String, Int>>
    ) {
        fun formatReportText(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val sb = StringBuilder()
            sb.appendLine("Flowly Pre-Update Database Diagnostic Report (Read-Only)")
            sb.appendLine("========================================================")
            sb.appendLine("Backup metadata:")
            sb.appendLine("  pre_update_backup_time: ${backupTimeMillis?.let { "${fmt.format(Date(it))} ($it)" } ?: "Unavailable"}")
            sb.appendLine("  pre_update_backup_version_name: ${backupFromVersion ?: "Unavailable"}")
            sb.appendLine("  last_seen_version_code: ${lastSeenVersionCode ?: "Unavailable"}")
            sb.appendLine()
            sb.appendLine("Source files (unmodified):")
            sb.appendLine("  flowly_database: $mainDbBytes bytes")
            sb.appendLine("  flowly_database-wal: ${if (walPresent) "$walBytes bytes" else "Not present"}")
            sb.appendLine("  flowly_database-shm: ${if (shmPresent) "$shmBytes bytes" else "Not present"}")
            sb.appendLine("  WAL folded into staged export: $walCheckpointed")
            sb.appendLine("  PRAGMA quick_check: ${if (quickCheckPassed) "ok" else "FAILED"}")
            sb.appendLine()
            sb.appendLine("Tables (${tables.size}):")
            for (table in tables) {
                sb.appendLine("  - $table")
            }
            sb.appendLine()
            sb.appendLine("Transactions table schema (${transactionTableSchema.size} columns):")
            for (col in transactionTableSchema) {
                sb.appendLine("  - $col")
            }
            sb.appendLine()
            sb.appendLine("Transaction date summary (no amounts/notes/accounts included):")
            sb.appendLine("  Total transactions: $totalTransactions")
            sb.appendLine("  Earliest date: ${earliestTransactionMillis?.let { fmt.format(Date(it)) } ?: "None"}")
            sb.appendLine("  Latest date:   ${latestTransactionMillis?.let { fmt.format(Date(it)) } ?: "None"}")
            sb.appendLine("  Transactions by month:")
            if (countsByMonth.isEmpty()) {
                sb.appendLine("    (none)")
            } else {
                for ((month, count) in countsByMonth) {
                    sb.appendLine("    $month: $count")
                }
            }
            return sb.toString()
        }
    }

    sealed class ExportResult {
        data class Success(
            val report: PreUpdateDiagnosticReport,
            val exportedBytes: Long
        ) : ExportResult()

        data class Failure(val reason: String) : ExportResult()
    }

    private data class FileStamp(val exists: Boolean, val length: Long, val lastModified: Long)

    fun inspectPreUpdateBackup(context: Context): ExportResult {
        return withVerifiedStagedSnapshot(context) { stagedDb, report ->
            ExportResult.Success(report = report, exportedBytes = stagedDb.length())
        }
    }

    fun exportPreUpdateDatabase(
        context: Context,
        dbTargetUri: Uri,
        reportTargetUri: Uri? = null
    ): ExportResult {
        return withVerifiedStagedSnapshot(context) { stagedDb, report ->
            val outStream = context.contentResolver.openOutputStream(dbTargetUri)
                ?: return@withVerifiedStagedSnapshot ExportResult.Failure(
                    "Could not open destination file for writing."
                )
            var bytesWritten = 0L
            outStream.use { out ->
                FileInputStream(stagedDb).use { input ->
                    bytesWritten = input.copyTo(out)
                }
            }
            if (bytesWritten <= 0L) {
                return@withVerifiedStagedSnapshot ExportResult.Failure(
                    "Exported database file was empty."
                )
            }
            if (reportTargetUri != null) {
                val reportStream = context.contentResolver.openOutputStream(reportTargetUri)
                    ?: return@withVerifiedStagedSnapshot ExportResult.Failure(
                        "Database exported ($bytesWritten bytes), but could not open diagnostic report destination."
                    )
                reportStream.use { out ->
                    out.write(report.formatReportText().toByteArray(Charsets.UTF_8))
                }
            }
            ExportResult.Success(report = report, exportedBytes = bytesWritten)
        }
    }

    private fun withVerifiedStagedSnapshot(
        context: Context,
        onReady: (stagedDb: File, report: PreUpdateDiagnosticReport) -> ExportResult
    ): ExportResult {
        val backupDir = File(context.filesDir, BACKUP_DIR_NAME)
        val sourceMain = File(backupDir, DatabaseSafety.DB_NAME)
        if (!sourceMain.exists() || sourceMain.length() < 100L) {
            return ExportResult.Failure(
                "Pre-update database backup was not found or is empty."
            )
        }

        val stagingDir = File(context.cacheDir, "pre_update_export_${UUID.randomUUID()}")
        return try {
            if (!stagingDir.mkdirs()) {
                return ExportResult.Failure("Could not create temporary staging directory.")
            }

            // Record source stamps before copying so we can detect concurrent modification.
            val beforeStamps = SUFFIXES.associateWith { suffix ->
                val f = File(backupDir, DatabaseSafety.DB_NAME + suffix)
                FileStamp(f.exists(), if (f.exists()) f.length() else 0L, if (f.exists()) f.lastModified() else 0L)
            }

            for (suffix in SUFFIXES) {
                val src = File(backupDir, DatabaseSafety.DB_NAME + suffix)
                if (src.exists()) {
                    val dst = File(stagingDir, DatabaseSafety.DB_NAME + suffix)
                    FileInputStream(src).use { input ->
                        dst.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }

            val afterStamps = SUFFIXES.associateWith { suffix ->
                val f = File(backupDir, DatabaseSafety.DB_NAME + suffix)
                FileStamp(f.exists(), if (f.exists()) f.length() else 0L, if (f.exists()) f.lastModified() else 0L)
            }
            if (beforeStamps != afterStamps) {
                return ExportResult.Failure(
                    "Pre-update backup files changed during copy; aborted to protect snapshot consistency."
                )
            }

            val stagedMain = File(stagingDir, DatabaseSafety.DB_NAME)
            val stagedWal = File(stagingDir, "${DatabaseSafety.DB_NAME}-wal")
            val stagedShm = File(stagingDir, "${DatabaseSafety.DB_NAME}-shm")

            if (!hasValidSqliteHeader(stagedMain)) {
                return ExportResult.Failure(
                    "Pre-update backup is not a valid SQLite database file."
                )
            }

            val walPresent = beforeStamps[""]?.exists == true && beforeStamps["-wal"]?.exists == true
            val shmPresent = beforeStamps["-shm"]?.exists == true
            val walBytes = beforeStamps["-wal"]?.length ?: 0L
            val shmBytes = beforeStamps["-shm"]?.length ?: 0L
            val hasNonEmptyWal = walPresent && walBytes > 0L

            var walCheckpointed = false
            val db: SQLiteDatabase = try {
                if (hasNonEmptyWal) {
                    // Open only the staged copy read-write with WAL enabled so Android replays the staged WAL
                    // instead of resetting journal_mode on open, then checkpoint and finalize it.
                    SQLiteDatabase.openDatabase(
                        stagedMain.path,
                        null,
                        SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING
                    )
                } else {
                    SQLiteDatabase.openDatabase(
                        stagedMain.path,
                        null,
                        SQLiteDatabase.OPEN_READONLY
                    )
                }
            } catch (e: Exception) {
                return ExportResult.Failure(
                    "Could not open staged pre-update database safely: ${e.localizedMessage ?: "SQLite error"}"
                )
            }

            val report = try {
                if (hasNonEmptyWal) {
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
                        if (cursor.moveToFirst()) {
                            val busy = cursor.getInt(0)
                            val logFrames = cursor.getInt(1)
                            val checkpointedFrames = cursor.getInt(2)
                            if (busy != 0 || logFrames < 0 || checkpointedFrames < 0 || checkpointedFrames != logFrames) {
                                return ExportResult.Failure(
                                    "Could not fold staged WAL cleanly (busy=$busy, log=$logFrames, checkpointed=$checkpointedFrames); export aborted."
                                )
                            }
                            walCheckpointed = true
                        } else {
                            return ExportResult.Failure(
                                "Could not verify staged WAL checkpoint; export aborted."
                            )
                        }
                    }
                    // Switch staged copy out of WAL mode so the exported standalone .db needs no -wal/-shm.
                    db.rawQuery("PRAGMA journal_mode=DELETE", null).use { cursor ->
                        if (!cursor.moveToFirst() || !cursor.getString(0).equals("delete", ignoreCase = true)) {
                            return ExportResult.Failure(
                                "Could not finalize standalone journal mode on staged copy; export aborted."
                            )
                        }
                    }
                }

                val quickCheckPassed = db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                    var allOk = false
                    var rowCount = 0
                    while (cursor.moveToNext()) {
                        rowCount++
                        val result = cursor.getString(0)
                        allOk = rowCount == 1 && result.equals("ok", ignoreCase = true)
                    }
                    allOk
                }
                if (!quickCheckPassed) {
                    return ExportResult.Failure(
                        "SQLite integrity check (PRAGMA quick_check) failed; export aborted."
                    )
                }

                val tables = mutableListOf<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' ORDER BY name",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        tables.add(cursor.getString(0))
                    }
                }

                val schemaCols = mutableListOf<String>()
                var totalTransactions = 0
                var earliestMillis: Long? = null
                var latestMillis: Long? = null
                val countsByMonth = mutableListOf<Pair<String, Int>>()

                if (tables.any { it.equals("transactions", ignoreCase = true) }) {
                    db.rawQuery("PRAGMA table_info(transactions)", null).use { cursor ->
                        val nameIdx = cursor.getColumnIndex("name")
                        val typeIdx = cursor.getColumnIndex("type")
                        while (cursor.moveToNext()) {
                            val colName = if (nameIdx >= 0) cursor.getString(nameIdx) else "?"
                            val colType = if (typeIdx >= 0) cursor.getString(typeIdx) else "?"
                            schemaCols.add("$colName ($colType)")
                        }
                    }

                    db.rawQuery(
                        "SELECT COUNT(*), MIN(dateTime), MAX(dateTime) FROM transactions",
                        null
                    ).use { cursor ->
                        if (cursor.moveToFirst()) {
                            totalTransactions = cursor.getInt(0)
                            if (!cursor.isNull(1)) earliestMillis = cursor.getLong(1)
                            if (!cursor.isNull(2)) latestMillis = cursor.getLong(2)
                        }
                    }

                    db.rawQuery(
                        "SELECT strftime('%Y-%m', dateTime / 1000, 'unixepoch', 'localtime') AS ym, COUNT(*) " +
                            "FROM transactions GROUP BY ym ORDER BY ym",
                        null
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            val month = if (cursor.isNull(0)) "unknown" else cursor.getString(0)
                            val count = cursor.getInt(1)
                            countsByMonth.add(month to count)
                        }
                    }
                }

                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val backupTime = prefs.getLong(KEY_BACKUP_TIME, 0L).takeIf { it > 0L }
                val backupFromVersion = prefs.getString(KEY_BACKUP_FROM_VERSION, null)
                val lastSeenVersionCode = if (prefs.contains(KEY_LAST_VERSION_CODE)) {
                    prefs.getInt(KEY_LAST_VERSION_CODE, -1)
                } else {
                    null
                }

                PreUpdateDiagnosticReport(
                    backupTimeMillis = backupTime,
                    backupFromVersion = backupFromVersion,
                    lastSeenVersionCode = lastSeenVersionCode,
                    mainDbBytes = beforeStamps[""]?.length ?: 0L,
                    walBytes = walBytes,
                    shmBytes = shmBytes,
                    walPresent = walPresent,
                    shmPresent = shmPresent,
                    walCheckpointed = walCheckpointed,
                    quickCheckPassed = quickCheckPassed,
                    tables = tables,
                    transactionTableSchema = schemaCols,
                    totalTransactions = totalTransactions,
                    earliestTransactionMillis = earliestMillis,
                    latestTransactionMillis = latestMillis,
                    countsByMonth = countsByMonth
                )
            } finally {
                db.close()
            }

            // Remove staged WAL/SHM after closing so only the clean standalone stagedMain remains.
            stagedWal.delete()
            stagedShm.delete()

            onReady(stagedMain, report)
        } catch (e: Exception) {
            ExportResult.Failure(
                "Pre-update database export failed: ${e.localizedMessage ?: "unexpected error"}"
            )
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun hasValidSqliteHeader(file: File): Boolean {
        if (!file.exists() || file.length() < SQLITE_MAGIC.size) return false
        val header = ByteArray(SQLITE_MAGIC.size)
        FileInputStream(file).use { input ->
            val read = input.read(header)
            if (read != SQLITE_MAGIC.size) return false
        }
        return header.contentEquals(SQLITE_MAGIC)
    }
}
