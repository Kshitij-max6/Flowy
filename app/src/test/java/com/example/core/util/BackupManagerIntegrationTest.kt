package com.example.core.util

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CreditCardEntity
import com.example.data.local.entity.ExpenseBookEntity
import com.example.data.local.entity.GoalContributionEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanPaymentEntity
import com.example.data.local.entity.NetWorthSnapshotEntity
import com.example.data.local.entity.RecurringTransactionEntity
import com.example.data.local.entity.SavedFilterEntity
import com.example.data.local.entity.SplitExpenseEntity
import com.example.data.local.entity.SplitFriendEntity
import com.example.data.local.entity.SplitSettlementEntity
import com.example.data.local.entity.SplitShareEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupManagerIntegrationTest {

    private lateinit var sourceDb: AppDatabase
    private lateinit var targetDb: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        sourceDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        targetDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        sourceDb.close()
        targetDb.close()
    }

    @Test
    fun `export and restore preserves all entities expense books bookId and settings`() = runBlocking {
        val now = 1700000000000L
        sourceDb.userSettingsDao().insertOrUpdate(
            UserSettingsEntity(
                id = 1,
                userName = "Aarav",
                defaultCurrency = "$",
                dailyBudget = 50.0,
                monthlyBudget = 1500.0,
                themeMode = "DARK",
                hasCompletedOnboarding = true,
                enableHaptics = false,
                hideAmounts = true,
                hideAmountsPersist = true,
                appLockEnabled = true,
                appLockTimeoutMinutes = 10,
                homeSectionsOrder = "spending,recent",
                hiddenHomeSections = "insight",
                prestigeTheme = "EMERALD_NOIR",
                heroFont = "SWISS_SANS"
            )
        )
        sourceDb.categoryDao().insertCategories(
            listOf(CategoryEntity(id = 1, name = "Food", iconName = "Restaurant", type = "EXPENSE", colorHex = "#F59E0B", isCustom = false))
        )
        sourceDb.accountDao().insertAccounts(
            listOf(AccountEntity(id = 1, name = "Checking", type = "BANK", balance = 4200.0, currency = "$", iconName = "AccountBalance", colorHex = "#3B82F6", isDefault = true))
        )
        sourceDb.expenseBookDao().insertBooks(
            listOf(
                ExpenseBookEntity(id = 1, name = "Personal", description = "Main", iconName = "Wallet", colorHex = "#E5C378", budget = 1000.0, isArchived = false, isDefault = true, createdAt = now, updatedAt = now),
                ExpenseBookEntity(id = 2, name = "Japan Trip", description = "Vacation", iconName = "Flight", colorHex = "#06B6D4", budget = 3000.0, isArchived = false, isDefault = false, createdAt = now, updatedAt = now)
            )
        )
        sourceDb.transactionDao().insertTransaction(
            TransactionEntity(id = 10, amount = 125.0, type = "EXPENSE", categoryId = 1, accountId = 1, destinationAccountId = null, bookId = 2, dateTime = now, note = "JR Pass", createdAt = now, updatedAt = now)
        )
        sourceDb.recurringTransactionDao().insertRecurringList(
            listOf(RecurringTransactionEntity(id = 1, name = "Cloud", amount = 10.0, type = "EXPENSE", categoryId = 1, accountId = 1, frequency = "MONTHLY", nextExecutionDate = now, active = true, note = "Storage"))
        )
        sourceDb.budgetDao().insertBudgets(
            listOf(BudgetEntity(id = 1, name = "Dining", amount = 400.0, period = "MONTHLY", categoryId = 1, startDate = now, endDate = now + 86400000L, active = true))
        )
        sourceDb.goalDao().insertGoals(
            listOf(GoalEntity(id = 1, name = "Emergency", targetAmount = 10000.0, currentAmount = 2500.0, currency = "$", targetDate = null, createdDate = now, linkedAccountId = 1, iconName = "Savings", status = "ACTIVE"))
        )
        sourceDb.goalDao().insertContributions(
            listOf(GoalContributionEntity(id = 1, goalId = 1, amount = 500.0, date = now, note = "Bonus"))
        )
        sourceDb.creditCardDao().insertCards(
            listOf(CreditCardEntity(id = 1, name = "Sapphire", bankName = "Chase", cardNumberMasked = "1234", creditLimit = 5000.0, outstandingBalance = 200.0, billingCycleDay = 5, paymentDueDay = 25, linkedAccountId = 1, currency = "$", cardColorHex = "#1E3A8A", status = "ACTIVE"))
        )
        sourceDb.loanDao().insertLoans(
            listOf(LoanEntity(id = 1, name = "Car", lender = "Bank", loanType = "AUTO", originalAmount = 10000.0, remainingBalance = 8000.0, interestRate = 5.0, monthlyPayment = 300.0, nextPaymentDate = now, startDate = now, endDate = null, currency = "$", status = "ACTIVE", linkedAccountId = 1))
        )
        sourceDb.loanDao().insertPayments(
            listOf(LoanPaymentEntity(id = 1, loanId = 1, amount = 300.0, principalAmount = 260.0, interestAmount = 40.0, paymentDate = now, accountId = 1, note = "EMI"))
        )
        sourceDb.netWorthDao().insertSnapshots(
            listOf(NetWorthSnapshotEntity(id = 1, date = now, totalAssets = 6700.0, totalLiabilities = 8200.0, netWorth = -1500.0))
        )
        sourceDb.savedFilterDao().insertSavedFilter(
            SavedFilterEntity(id = 1, name = "Trips", datePreset = "ALL", customStartDate = null, customEndDate = null, transactionType = "EXPENSE", minAmount = 50.0, maxAmount = null, categoryIds = "1", accountIds = "1", sourceFilter = "ALL", hasNote = true, searchQuery = "JR")
        )
        sourceDb.splitDao().insertFriends(listOf(SplitFriendEntity(id = 1, name = "Maya", createdAt = now)))
        sourceDb.splitDao().insertExpenses(listOf(SplitExpenseEntity(id = 1, description = "Dinner", totalAmount = 60.0, paidByFriendId = null, splitType = "EQUAL", dateTime = now, createdAt = now)))
        sourceDb.splitDao().insertShares(listOf(SplitShareEntity(id = 1, expenseId = 1, friendId = 1, shareAmount = 30.0)))
        sourceDb.splitDao().insertSettlements(listOf(SplitSettlementEntity(id = 1, friendId = 1, amount = 30.0, friendPaidMe = true, dateTime = now, note = "Paid")))

        val json = BackupManager.createBackupJson(sourceDb)
        val validation = BackupManager.validateBackupJson(json)
        assertTrue(validation.isValid)

        val result = BackupManager.restoreDatabaseFromJson(targetDb, json)
        assertTrue(result.isSuccess)

        val restoredBooks = targetDb.expenseBookDao().getAllBooks().first()
        assertEquals(2, restoredBooks.size)
        assertEquals("Japan Trip", restoredBooks.first { it.id == 2L }.name)

        val restoredTx = targetDb.transactionDao().getTransactionById(10L)!!
        assertEquals(2L, restoredTx.bookId)
        assertEquals("JR Pass", restoredTx.note)

        val restoredSettings = targetDb.userSettingsDao().getUserSettingsDirect()!!
        assertEquals("EMERALD_NOIR", restoredSettings.prestigeTheme)
        assertEquals("SWISS_SANS", restoredSettings.heroFont)
        assertTrue(restoredSettings.appLockEnabled)
        assertEquals(10, restoredSettings.appLockTimeoutMinutes)
        assertEquals(4200.0, targetDb.accountDao().getAccountById(1L)!!.balance, 0.001)
        assertEquals(1, targetDb.splitDao().getFriends().first().size)
    }

    @Test
    fun `malformed or incompatible backup fails without wiping existing data`() = runBlocking {
        targetDb.accountDao().insertAccounts(
            listOf(AccountEntity(id = 1, name = "My Real Account", type = "CASH", balance = 999.0, currency = "₹", iconName = "Payments", colorHex = "#10B981", isDefault = true))
        )

        val malformed = BackupManager.restoreDatabaseFromJson(targetDb, "{not-valid-json")
        assertTrue(malformed.isFailure)
        assertEquals(1, targetDb.accountDao().getAllAccounts().first().size)
        assertEquals("My Real Account", targetDb.accountDao().getAllAccounts().first().first().name)

        val futureVersion = JSONObject().put("version", 99).put("data", JSONObject()).toString()
        assertFalse(BackupManager.validateBackupJson(futureVersion).isValid)
        val incompatible = BackupManager.restoreDatabaseFromJson(targetDb, futureVersion)
        assertTrue(incompatible.isFailure)
        assertEquals(1, targetDb.accountDao().getAllAccounts().first().size)
    }

    @Test
    fun `legacy backup without expenseBooks restores starter default book safely`() = runBlocking {
        val now = 1700000000000L
        sourceDb.categoryDao().insertCategories(
            listOf(CategoryEntity(id = 1, name = "Food", iconName = "Restaurant", type = "EXPENSE", colorHex = "#F59E0B", isCustom = false))
        )
        sourceDb.accountDao().insertAccounts(
            listOf(AccountEntity(id = 1, name = "Cash", type = "CASH", balance = 100.0, currency = "₹", iconName = "Payments", colorHex = "#10B981", isDefault = true))
        )
        sourceDb.transactionDao().insertTransaction(
            TransactionEntity(id = 5, amount = 50.0, type = "EXPENSE", categoryId = 1, accountId = 1, destinationAccountId = null, bookId = 1, dateTime = now, note = "Coffee", createdAt = now, updatedAt = now)
        )

        val root = JSONObject(BackupManager.createBackupJson(sourceDb))
        root.getJSONObject("data").remove("expenseBooks")
        val legacyJson = root.toString()

        val result = BackupManager.restoreDatabaseFromJson(targetDb, legacyJson)
        assertTrue(result.isSuccess)
        val books = targetDb.expenseBookDao().getAllBooks().first()
        assertEquals(1, books.size)
        assertEquals(1L, targetDb.transactionDao().getTransactionById(5L)!!.bookId)
    }
}
