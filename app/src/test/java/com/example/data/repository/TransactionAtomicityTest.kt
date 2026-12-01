package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionAtomicityTest {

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
    fun `add edit transfer and delete keep account balances consistent`() = runBlocking {
        repo.checkAndSeedInitialData()
        val bankId = repo.addAccount(Account(name = "Bank", type = AccountType.BANK, balance = 1000.0))
        val cashId = repo.getAllAccounts().first().first { it.isDefault }.id

        val expId = repo.addTransaction(
            Transaction(amount = 250.0, type = TransactionType.EXPENSE, categoryId = 1L, accountId = bankId, note = "Lunch")
        )
        assertEquals(750.0, repo.getAccountById(bankId)!!.balance, 0.001)

        val oldTx = repo.getTransactionById(expId)!!
        val updatedTx = oldTx.copy(amount = 400.0, type = TransactionType.TRANSFER, destinationAccountId = cashId)
        repo.updateTransaction(updatedTx, oldTx)
        assertEquals(600.0, repo.getAccountById(bankId)!!.balance, 0.001)
        assertEquals(400.0, repo.getAccountById(cashId)!!.balance, 0.001)

        repo.deleteTransaction(repo.getTransactionById(expId)!!)
        assertEquals(1000.0, repo.getAccountById(bankId)!!.balance, 0.001)
        assertEquals(0.0, repo.getAccountById(cashId)!!.balance, 0.001)
        assertTrue(repo.getAllTransactions().first().isEmpty())
    }

    @Test
    fun `failed transaction operation rolls back balance and row`() = runBlocking {
        repo.checkAndSeedInitialData()
        val cashId = repo.getAllAccounts().first().first().id
        val initialBalance = repo.getAccountById(cashId)!!.balance

        // Trigger a constraint/trigger failure after insertTransaction inside withTransaction
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_acc_update BEFORE UPDATE ON accounts BEGIN SELECT RAISE(ABORT, 'forced failure'); END;"
        )

        var failed = false
        try {
            repo.addTransaction(
                Transaction(amount = 100.0, type = TransactionType.EXPENSE, categoryId = 1L, accountId = cashId, note = "Should rollback")
            )
        } catch (_: Exception) {
            failed = true
        }

        assertTrue(failed)
        assertEquals(initialBalance, repo.getAccountById(cashId)!!.balance, 0.001)
        assertTrue(repo.getAllTransactions().first().isEmpty())
    }
}
