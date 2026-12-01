package com.example.feature.home

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.util.AppLockManager
import com.example.data.local.AppDatabase
import com.example.data.repository.FlowlyRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrivacyAndAppLockTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: FlowlyRepositoryImpl

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppLockManager.resetForTesting()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = createRepo(db)
    }

    @After
    fun tearDown() {
        db.close()
        AppLockManager.resetForTesting()
    }

    private fun createRepo(database: AppDatabase) = FlowlyRepositoryImpl(
        categoryDao = database.categoryDao(),
        accountDao = database.accountDao(),
        transactionDao = database.transactionDao(),
        recurringDao = database.recurringTransactionDao(),
        userSettingsDao = database.userSettingsDao(),
        budgetDao = database.budgetDao(),
        goalDao = database.goalDao(),
        creditCardDao = database.creditCardDao(),
        loanDao = database.loanDao(),
        netWorthDao = database.netWorthDao(),
        savedFilterDao = database.savedFilterDao(),
        recentSearchDao = database.recentSearchDao(),
        database = database
    )

    private fun drainMain() {
        repeat(5) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `toggling privacy mode preserves app lock enabled and nonzero timeout`() = runBlocking {
        repo.checkAndSeedInitialData()
        repo.updatePrivacyAndLockSettings(
            hideAmounts = false,
            hideAmountsPersist = true,
            appLockEnabled = true,
            appLockTimeoutMinutes = 5
        )

        val vm = HomeViewModel(repo)
        drainMain()
        vm.togglePrivacyMode()
        drainMain()

        val afterHide = repo.getUserSettings().first()
        assertTrue(afterHide.hideAmounts)
        assertTrue(afterHide.hideAmountsPersist)
        assertTrue(afterHide.appLockEnabled)
        assertEquals(5, afterHide.appLockTimeoutMinutes)

        vm.togglePrivacyMode()
        drainMain()

        val afterShow = repo.getUserSettings().first()
        assertFalse(afterShow.hideAmounts)
        assertTrue(afterShow.appLockEnabled)
        assertEquals(5, afterShow.appLockTimeoutMinutes)
    }

    @Test
    fun `toggling privacy mode with app lock disabled keeps app lock disabled`() = runBlocking {
        repo.checkAndSeedInitialData()
        repo.updatePrivacyAndLockSettings(
            hideAmounts = true,
            hideAmountsPersist = true,
            appLockEnabled = false,
            appLockTimeoutMinutes = 15
        )

        val vm = HomeViewModel(repo)
        drainMain()
        vm.togglePrivacyMode()
        drainMain()

        val settings = repo.getUserSettings().first()
        assertFalse(settings.hideAmounts)
        assertFalse(settings.appLockEnabled)
        assertEquals(15, settings.appLockTimeoutMinutes)
    }

    @Test
    fun `privacy and app lock state survive database reopen`() = runBlocking {
        val dbName = "privacy_restart_test.db"
        context.deleteDatabase(dbName)
        val fileDb1 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val r1 = createRepo(fileDb1)
            r1.checkAndSeedInitialData()
            r1.updatePrivacyAndLockSettings(
                hideAmounts = false,
                hideAmountsPersist = true,
                appLockEnabled = true,
                appLockTimeoutMinutes = 10
            )
            r1.updateHideAmounts(true)
        } finally {
            fileDb1.close()
        }

        val fileDb2 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val r2 = createRepo(fileDb2)
            val persisted = r2.getUserSettings().first()
            assertTrue(persisted.hideAmounts)
            assertTrue(persisted.appLockEnabled)
            assertEquals(10, persisted.appLockTimeoutMinutes)
        } finally {
            fileDb2.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `app lock cold start resolution gates content until resolved`() {
        assertFalse(AppLockManager.isLockResolved.value)
        assertFalse(AppLockManager.isLocked.value)

        AppLockManager.setInitialLockState(appLockEnabled = true)
        assertTrue(AppLockManager.isLockResolved.value)
        assertTrue(AppLockManager.isLocked.value)

        AppLockManager.unlock()
        assertFalse(AppLockManager.isLocked.value)

        AppLockManager.onAppBackgrounded()
        AppLockManager.onAppForegrounded(appLockEnabled = true, timeoutMinutes = 0)
        assertTrue(AppLockManager.isLocked.value)
    }
}
