package com.example.core.util

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.DatabasePrepopulate
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.FlowlyRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SampleDataCleanupTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: FlowlyRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FlowlyRepositoryImpl(
            categoryDao = db.categoryDao(),
            accountDao = db.accountDao(),
            transactionDao = db.transactionDao(),
            recurringDao = db.recurringTransactionDao(),
            userSettingsDao = db.userSettingsDao(),
            budgetDao = db.budgetDao(),
            goalDao = db.goalDao(),
            creditCardDao = db.creditCardDao(),
            loanDao = db.loanDao(),
            netWorthDao = db.netWorthDao(),
            savedFilterDao = db.savedFilterDao(),
            recentSearchDao = db.recentSearchDao(),
            database = db
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `fresh install seeds zero sample transactions and only starter account and book`() = runBlocking {
        repo.checkAndSeedInitialData()

        assertTrue(db.transactionDao().getAllTransactions().first().isEmpty())
        assertTrue(db.budgetDao().getAllBudgets().first().isEmpty())
        assertTrue(db.goalDao().getAllGoals().first().isEmpty())
        assertTrue(db.recurringTransactionDao().getAllRecurring().first().isEmpty())

        val accounts = db.accountDao().getAllAccounts().first()
        assertEquals(1, accounts.size)
        assertEquals("Cash", accounts.first().name)
        assertEquals(0.0, accounts.first().balance, 0.0)

        val books = db.expenseBookDao().getAllBooks().first()
        assertEquals(1, books.size)
        assertEquals("Personal & Daily", books.first().name)
        assertFalse(SampleDataCleaner.hasSampleData(db))
    }

    @Test
    fun `cleanup removes only positively identified sample rows and preserves real user data`() = runBlocking {
        db.userSettingsDao().insertOrUpdate(DatabasePrepopulate.getDefaultUserSettings())
        db.categoryDao().insertCategories(DatabasePrepopulate.getDefaultCategories())
        db.accountDao().insertAccounts(DatabasePrepopulate.getDefaultAccounts())
        db.expenseBookDao().insertBooks(DatabasePrepopulate.getDefaultExpenseBooks())

        // Insert sample transactions
        for (sampleTx in DatabasePrepopulate.getInitialSampleTransactions()) {
            db.transactionDao().insertTransaction(sampleTx)
        }
        // Insert a real user transaction that happens to have the same note as a sample tx, but different id
        val userSameNoteId = db.transactionDao().insertTransaction(
            TransactionEntity(
                id = 999L,
                amount = 350.0,
                type = "EXPENSE",
                categoryId = 1L,
                accountId = 2L,
                destinationAccountId = null,
                dateTime = System.currentTimeMillis(),
                note = "Swiggy lunch order",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        // Insert a real user account
        db.accountDao().insertAccount(
            AccountEntity(id = 99L, name = "Salary Account", type = "BANK", balance = 12345.0, currency = "₹", iconName = "AccountBalance", colorHex = "#3B82F6", isDefault = false)
        )

        val removed = SampleDataCleaner.removeSampleData(db)
        assertTrue(removed >= 6)

        val remainingTxs = db.transactionDao().getAllTransactions().first()
        assertEquals(1, remainingTxs.size)
        assertEquals(userSameNoteId, remainingTxs.first().id)
        assertNotNull(db.accountDao().getAccountById(99L))
        assertNotNull(db.accountDao().getAccountById(2L)) // Kept because user tx 999 references accountId 2

        // Idempotent on repeat run
        val secondRunRemoved = SampleDataCleaner.removeSampleData(db)
        assertEquals(0, secondRunRemoved)
        assertEquals(1, db.transactionDao().getAllTransactions().first().size)
    }
}
