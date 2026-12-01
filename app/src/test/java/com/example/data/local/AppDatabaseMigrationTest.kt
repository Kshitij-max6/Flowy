package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

    private lateinit var context: Context
    private val dbName = "migration_test_flowly.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migrating from v1 through v9 preserves existing user data and validates schema`() = runBlocking {
        // 1. Create a real SQLite database at schema v1
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `categories` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `iconName` TEXT NOT NULL,
                                `type` TEXT NOT NULL,
                                `colorHex` TEXT NOT NULL,
                                `isCustom` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `accounts` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `type` TEXT NOT NULL,
                                `balance` REAL NOT NULL,
                                `currency` TEXT NOT NULL,
                                `iconName` TEXT NOT NULL,
                                `colorHex` TEXT NOT NULL,
                                `isDefault` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `transactions` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `amount` REAL NOT NULL,
                                `type` TEXT NOT NULL,
                                `categoryId` INTEGER NOT NULL,
                                `accountId` INTEGER NOT NULL,
                                `destinationAccountId` INTEGER,
                                `dateTime` INTEGER NOT NULL,
                                `note` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_dateTime` ON `transactions` (`dateTime`)")
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `recurring_transactions` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `amount` REAL NOT NULL,
                                `type` TEXT NOT NULL,
                                `categoryId` INTEGER NOT NULL,
                                `accountId` INTEGER NOT NULL,
                                `frequency` TEXT NOT NULL,
                                `nextExecutionDate` INTEGER NOT NULL,
                                `active` INTEGER NOT NULL,
                                `note` TEXT NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("""
                            CREATE TABLE IF NOT EXISTS `user_settings` (
                                `id` INTEGER NOT NULL,
                                `userName` TEXT NOT NULL,
                                `defaultCurrency` TEXT NOT NULL,
                                `dailyBudget` REAL NOT NULL,
                                `monthlyBudget` REAL NOT NULL,
                                `themeMode` TEXT NOT NULL,
                                `hasCompletedOnboarding` INTEGER NOT NULL,
                                `enableHaptics` INTEGER NOT NULL,
                                PRIMARY KEY(`id`)
                            )
                        """.trimIndent())

                        // Insert v1 user data
                        db.execSQL("INSERT INTO `categories` VALUES (1, 'Food & Dining', 'Restaurant', 'EXPENSE', '#F59E0B', 0)")
                        db.execSQL("INSERT INTO `accounts` VALUES (1, 'Primary Bank', 'BANK', 5000.0, '₹', 'AccountBalance', '#3B82F6', 1)")
                        db.execSQL("INSERT INTO `transactions` VALUES (42, 320.0, 'EXPENSE', 1, 1, NULL, 1700000000000, 'Real User Dinner', 1700000000000, 1700000000000)")
                        db.execSQL("INSERT INTO `user_settings` VALUES (1, 'Kshitij', '₹', 1000.0, 30000.0, 'DARK', 1, 1)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        // 2. Open with Room at DB_VERSION = 9 using all real migrations (validates final schema!)
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8,
                AppDatabase.MIGRATION_8_9
            )
            .allowMainThreadQueries()
            .build()

        try {
            val tx = migratedDb.transactionDao().getTransactionById(42L)
            assertNotNull(tx)
            assertEquals("Real User Dinner", tx!!.note)
            assertEquals(320.0, tx.amount, 0.001)
            assertEquals(1L, tx.bookId)

            val account = migratedDb.accountDao().getAccountById(1L)
            assertNotNull(account)
            assertEquals("Primary Bank", account!!.name)
            assertEquals(5000.0, account.balance, 0.001)

            val settings = migratedDb.userSettingsDao().getUserSettingsDirect()
            assertNotNull(settings)
            assertEquals("DARK", settings!!.themeMode)
            assertEquals("OBSIDIAN_GOLD", settings.prestigeTheme)

            val books = migratedDb.expenseBookDao().getAllBooks().first()
            assertEquals(1, books.size)
            assertEquals("Personal & Daily", books.first().name)
        } finally {
            migratedDb.close()
        }
    }
}
