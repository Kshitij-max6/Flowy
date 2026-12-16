package com.example.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.safety.DatabaseSafety
import com.example.core.safety.PreUpdateDatabaseExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.core.ui.AccentTile
import com.example.core.ui.AppleSegmentedControl
import com.example.core.ui.NeutralChip
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumSheet
import com.example.core.ui.PremiumSwitch
import com.example.core.ui.PremiumTitle
import com.example.core.ui.StatusChip
import com.example.core.ui.hairlineBottom
import com.example.core.ui.premiumEntrance
import com.example.core.util.AppLockManager
import com.example.core.util.CurrencyFormatter
import com.example.core.util.ExchangeRateManager
import com.example.data.local.AppDatabase
import com.example.feature.update.activityUpdateViewModel
import com.example.ui.theme.pressable

// =============================================================================
// SETTINGS: premium redesign.
//   * profile card with an accent band, then one grouped card per section
//   * every row keeps its action; add/edit flows are bottom sheets (SettingsSheets.kt)
//   * all previous test tags are preserved (settings_screen, user_profile_card,
//     settings_menu_*, hide_amounts_switch, app_lock_switch, lock_now_button, ...)
// =============================================================================

private val TimeoutMinutes = listOf(0, 1, 5, 15)
private val TimeoutLabels = listOf("Instantly", "1 min", "5 min", "15 min")

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToAccounts: () -> Unit,
    onNavigateToRecurring: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToGoals: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToNetWorth: () -> Unit,
    onNavigateToCashFlow: () -> Unit,
    onNavigateToCreditCards: () -> Unit,
    onNavigateToLoans: () -> Unit,
    onNavigateToExport: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToCustomizeHome: () -> Unit = {},
    onNavigateToBooks: () -> Unit = {},
    onNavigateToAppearance: () -> Unit = {},
    onNavigateToSplit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val updateViewModel = activityUpdateViewModel()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    var confirmRestoreBackup by remember { mutableStateOf(false) }
    var showPreUpdateExportSheet by remember { mutableStateOf(false) }
    var preUpdateExportBusy by remember { mutableStateOf(false) }
    var preUpdateReportText by remember { mutableStateOf<String?>(null) }
    var preUpdateExportStatus by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val hasPreUpdateBackup = remember(confirmRestoreBackup) { DatabaseSafety.hasPreUpdateBackup(context) }

    val exportPreUpdateDbLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            preUpdateExportBusy = true
            preUpdateExportStatus = null
            coroutineScope.launch {
                val result = withContext(Dispatchers.IO) {
                    PreUpdateDatabaseExporter.exportPreUpdateDatabase(context, uri)
                }
                preUpdateExportBusy = false
                when (result) {
                    is PreUpdateDatabaseExporter.ExportResult.Success -> {
                        preUpdateReportText = result.report.formatReportText()
                        preUpdateExportStatus = "Read-only database copy exported (${result.exportedBytes} bytes). Original backup was not modified."
                    }
                    is PreUpdateDatabaseExporter.ExportResult.Failure -> {
                        preUpdateExportStatus = "Export aborted: ${result.reason}"
                    }
                }
            }
        }
    }

    val exportPreUpdateReportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val reportText = preUpdateReportText
        if (uri != null && reportText != null) {
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(reportText.toByteArray(Charsets.UTF_8))
                        } != null
                    } catch (_: Exception) {
                        false
                    }
                }
                preUpdateExportStatus = if (ok) {
                    "Diagnostic report saved."
                } else {
                    "Could not save diagnostic report."
                }
            }
        }
    }

    val settings = uiState.userSettings
    val currency = uiState.selectedCurrency
    val currencyInfo = ExchangeRateManager.findCurrency(currency)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item { PremiumTitle(title = "Settings") }

        item {
            ProfileCard(
                name = settings.userName,
                currencyCode = currencyInfo.code,
                onClick = { viewModel.openProfileDialog(true) },
                modifier = Modifier.premiumEntrance(0)
            )
        }

        // ---- Personalise ---------------------------------------------------------
        item {
            PremiumGroup(header = "Personalise", modifier = Modifier.premiumEntrance(1)) {
                PremiumRow(
                    title = "Appearance",
                    subtitle = "Light, dark and accent colour",
                    icon = Icons.Default.Palette,
                    onClick = onNavigateToAppearance,
                    modifier = Modifier.testTag("settings_menu_appearance")
                )
                PremiumRow(
                    title = "Default currency",
                    subtitle = "${currencyInfo.symbol} ${currencyInfo.code} · ${currencyInfo.name}",
                    icon = Icons.Default.CurrencyExchange,
                    onClick = { viewModel.openCurrencyDialog(true) },
                    modifier = Modifier.testTag("settings_menu_default_currency")
                )
                PremiumRow(
                    title = "Daily & monthly budgets",
                    subtitle = "${CurrencyFormatter.format(settings.dailyBudget, currency)} daily · ${CurrencyFormatter.format(settings.monthlyBudget, currency)} monthly",
                    icon = Icons.Default.Tune,
                    onClick = { viewModel.openBudgetDialog(true) },
                    modifier = Modifier.testTag("settings_menu_daily_&_monthly_budgets")
                )
                PremiumRow(
                    title = "Home screen layout",
                    subtitle = "Reorder and toggle dashboard sections",
                    icon = Icons.Default.Tune,
                    showDivider = false,
                    onClick = onNavigateToCustomizeHome,
                    modifier = Modifier.testTag("settings_menu_home_screen_layout")
                )
            }
        }

        // ---- Plan -----------------------------------------------------------------
        item {
            PremiumGroup(header = "Plan", modifier = Modifier.premiumEntrance(2)) {
                PremiumRow(
                    title = "Accounts & balances", subtitle = "Bank, UPI, cash and savings",
                    icon = Icons.Default.AccountBalance, onClick = onNavigateToAccounts,
                    modifier = Modifier.testTag("settings_menu_accounts_&_balances")
                )
                PremiumRow(
                    title = "Budgets & limits", subtitle = "Daily, weekly, monthly and custom",
                    icon = Icons.Default.PieChart, onClick = onNavigateToBudgets,
                    modifier = Modifier.testTag("settings_menu_budgets_&_limits")
                )
                PremiumRow(
                    title = "Financial goals", subtitle = "Savings targets and progress",
                    icon = Icons.Default.Savings, onClick = onNavigateToGoals,
                    modifier = Modifier.testTag("settings_menu_financial_goals")
                )
                PremiumRow(
                    title = "Subscriptions & bills", subtitle = "Renewals and monthly dues",
                    icon = Icons.Default.Repeat, onClick = onNavigateToRecurring,
                    modifier = Modifier.testTag("settings_menu_subscriptions_&_bills")
                )
                PremiumRow(
                    title = "Financial calendar", subtitle = "Daily spending and upcoming dues",
                    icon = Icons.Default.CalendarMonth, onClick = onNavigateToCalendar,
                    modifier = Modifier.testTag("settings_menu_financial_calendar")
                )
                PremiumRow(
                    title = "Expense books", subtitle = "Personal, Business, Travel and more",
                    icon = Icons.Default.MenuBook, onClick = onNavigateToBooks,
                    modifier = Modifier.testTag("settings_menu_expense_books")
                )
                PremiumRow(
                    title = "Split with friends", subtitle = "Who owes whom, and settling up",
                    icon = Icons.Default.Groups, showDivider = false, onClick = onNavigateToSplit,
                    modifier = Modifier.testTag("settings_menu_split_with_friends")
                )
            }
        }

        // ---- Analyse --------------------------------------------------------------
        item {
            PremiumGroup(header = "Analyse", modifier = Modifier.premiumEntrance(3)) {
                PremiumRow(
                    title = "Smart insights", subtitle = "Spending patterns, computed offline",
                    icon = Icons.Default.Insights, onClick = onNavigateToInsights,
                    modifier = Modifier.testTag("settings_menu_smart_insights")
                )
                PremiumRow(
                    title = "Net worth", subtitle = "Assets vs liabilities over time",
                    icon = Icons.Default.TrendingUp, onClick = onNavigateToNetWorth,
                    modifier = Modifier.testTag("settings_menu_net_worth_tracking")
                )
                PremiumRow(
                    title = "Cash flow forecast", subtitle = "Projected balance and safe daily spend",
                    icon = Icons.Default.WaterDrop, onClick = onNavigateToCashFlow,
                    modifier = Modifier.testTag("settings_menu_cash_flow_forecast")
                )
                PremiumRow(
                    title = "Global search", subtitle = "Transactions, accounts, bills and goals",
                    icon = Icons.Default.Search, showDivider = false, onClick = onNavigateToSearch,
                    modifier = Modifier.testTag("settings_menu_global_search")
                )
            }
        }

        // ---- Debt -----------------------------------------------------------------
        item {
            PremiumGroup(header = "Debt", modifier = Modifier.premiumEntrance(4)) {
                PremiumRow(
                    title = "Credit cards", subtitle = "Limits, utilisation and due dates",
                    icon = Icons.Default.CreditCard, onClick = onNavigateToCreditCards,
                    modifier = Modifier.testTag("settings_menu_credit_card_management")
                )
                PremiumRow(
                    title = "Loans & liabilities", subtitle = "Balances, interest and EMIs",
                    icon = Icons.Default.Payments, showDivider = false, onClick = onNavigateToLoans,
                    modifier = Modifier.testTag("settings_menu_loans_&_liabilities")
                )
            }
        }

        // ---- Data -----------------------------------------------------------------
        item {
            PremiumGroup(header = "Data", modifier = Modifier.premiumEntrance(5)) {
                PremiumRow(
                    title = "Backup & restore", subtitle = "Save or restore a full snapshot",
                    icon = Icons.Default.FileUpload, onClick = onNavigateToBackup,
                    modifier = Modifier.testTag("settings_menu_backup_&_restore")
                )
                PremiumRow(
                    title = "Data export & reports", subtitle = "CSV spreadsheets or PDF reports",
                    icon = Icons.Default.FileDownload, showDivider = hasPreUpdateBackup,
                    onClick = onNavigateToExport,
                    modifier = Modifier.testTag("settings_menu_data_export_&_financial_reports")
                )
                if (hasPreUpdateBackup) {
                    PremiumRow(
                        title = "Export Pre-Update Database (Read Only)",
                        subtitle = "Inspect and export pre-update copy without restoring",
                        icon = Icons.Default.FileDownload,
                        onClick = {
                            showPreUpdateExportSheet = true
                            preUpdateExportBusy = true
                            preUpdateExportStatus = null
                            coroutineScope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    PreUpdateDatabaseExporter.inspectPreUpdateBackup(context)
                                }
                                preUpdateExportBusy = false
                                when (result) {
                                    is PreUpdateDatabaseExporter.ExportResult.Success -> {
                                        preUpdateReportText = result.report.formatReportText()
                                    }
                                    is PreUpdateDatabaseExporter.ExportResult.Failure -> {
                                        preUpdateReportText = null
                                        preUpdateExportStatus = "Inspection failed: ${result.reason}"
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("settings_menu_export_pre-update_database")
                    )
                    PremiumRow(
                        title = "Restore pre-update backup",
                        subtitle = "Go back to the data saved before the last update",
                        icon = Icons.Default.Restore, showDivider = false,
                        onClick = { confirmRestoreBackup = true },
                        modifier = Modifier.testTag("settings_menu_restore_pre-update_backup")
                    )
                }
            }
        }

        // ---- Privacy & security ---------------------------------------------------
        item {
            PremiumGroup(
                header = "Privacy & security",
                footer = "Everything is stored only on this device. No tracking, no cloud, no account.",
                modifier = Modifier.premiumEntrance(6)
            ) {
                PremiumRow(
                    title = "Hide sensitive amounts",
                    subtitle = "Mask financial numbers on all screens",
                    icon = if (settings.hideAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    showChevron = false,
                    trailing = {
                        PremiumSwitch(
                            checked = settings.hideAmounts,
                            onCheckedChange = { viewModel.toggleHideAmounts(it) },
                            modifier = Modifier.testTag("hide_amounts_switch")
                        )
                    }
                )
                PremiumRow(
                    title = "Keep hidden after restart",
                    subtitle = "Amounts stay hidden after closing the app",
                    icon = Icons.Default.Security,
                    showChevron = false,
                    trailing = {
                        PremiumSwitch(
                            checked = settings.hideAmountsPersist,
                            onCheckedChange = { viewModel.toggleHideAmountsPersist(it) },
                            modifier = Modifier.testTag("persist_hide_amounts_switch")
                        )
                    }
                )
                PremiumRow(
                    title = "App lock",
                    subtitle = "Biometrics or PIN to open Flowly",
                    icon = Icons.Default.Lock,
                    showChevron = false,
                    showDivider = settings.appLockEnabled,
                    trailing = {
                        PremiumSwitch(
                            checked = settings.appLockEnabled,
                            onCheckedChange = { viewModel.toggleAppLock(it) },
                            modifier = Modifier.testTag("app_lock_switch")
                        )
                    }
                )
                if (settings.appLockEnabled) {
                    PremiumRow(
                        title = "Auto-lock timeout",
                        subtitle = "How long before Flowly locks",
                        icon = Icons.Default.Schedule,
                        showChevron = false,
                        showDivider = false
                    )
                    val separator = MaterialTheme.colorScheme.outlineVariant
                    val inset = with(LocalDensity.current) { 62.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .hairlineBottom(separator, inset)
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                    ) {
                        AppleSegmentedControl(
                            options = TimeoutLabels,
                            selectedIndex = TimeoutMinutes.indexOf(settings.appLockTimeoutMinutes).coerceAtLeast(0),
                            onSelect = { viewModel.setAppLockTimeout(TimeoutMinutes[it]) },
                            testTags = TimeoutLabels.map { "auto_lock_${it.lowercase().replace(" ", "_")}" }
                        )
                    }
                    PremiumRow(
                        title = "Lock Flowly now",
                        subtitle = "Lock immediately",
                        icon = Icons.Default.Lock,
                        accent = com.example.ui.theme.ExpenseRed,
                        showDivider = false,
                        onClick = { AppLockManager.lockNow() },
                        modifier = Modifier.testTag("lock_now_button")
                    )
                }
            }
        }

        // ---- About ----------------------------------------------------------------
        item {
            PremiumGroup(header = "About", modifier = Modifier.premiumEntrance(7)) {
                PremiumRow(
                    title = "App updates",
                    subtitle = "Version ${BuildConfig.VERSION_NAME} · tap to check",
                    icon = Icons.Default.SystemUpdate,
                    showDivider = false,
                    onClick = { updateViewModel.checkNow() },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (updateState.available != null) {
                                StatusChip(text = "Update available", color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    modifier = Modifier.testTag("settings_menu_app_updates")
                )
            }
        }

        // ---- Footer mark ----------------------------------------------------------
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AccentTile(
                    icon = Icons.Default.Savings,
                    size = 40.dp,
                    corner = 13.dp,
                    iconSize = 21.dp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Flowly ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Feel the flow of your money",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // ---- Sheets (replace the old centred dialogs; same ViewModel actions) --------
    if (uiState.showProfileDialog) {
        NameSheet(
            name = uiState.userNameInput,
            onNameChange = { viewModel.onUserNameChanged(it) },
            onSave = { viewModel.saveProfile() },
            onDismiss = { viewModel.openProfileDialog(false) }
        )
    }
    if (uiState.showCurrencyDialog) {
        CurrencySheet(
            selectedSymbol = currency,
            onSelect = { viewModel.selectCurrency(it) },
            onDismiss = { viewModel.openCurrencyDialog(false) }
        )
    }
    if (uiState.showBudgetDialog) {
        BudgetSheet(
            currency = currency,
            daily = uiState.dailyBudgetInput,
            monthly = uiState.monthlyBudgetInput,
            onDailyChange = { viewModel.onDailyBudgetChanged(it) },
            onMonthlyChange = { viewModel.onMonthlyBudgetChanged(it) },
            onSave = { viewModel.saveBudgets() },
            onDismiss = { viewModel.openBudgetDialog(false) }
        )
    }
    if (confirmRestoreBackup) {
        PremiumSheet(onDismiss = { confirmRestoreBackup = false }) {
            Text(
                text = "Restore pre-update backup?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Your current data will be replaced by the copy saved before the last update. " +
                    "The current data is kept aside, not deleted. Flowly will restart.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 22.dp)
            )
            PremiumButton(
                text = "Restore",
                style = PremiumButtonStyle.Danger,
                onClick = {
                    confirmRestoreBackup = false
                    AppDatabase.closeAndDiscard()
                    if (DatabaseSafety.restorePreUpdateBackup(context)) {
                        DatabaseSafety.restartApp(context)
                    }
                }
            )
            PremiumButton(text = "Cancel", style = PremiumButtonStyle.Plain, onClick = { confirmRestoreBackup = false })
        }
    }
    if (showPreUpdateExportSheet) {
        PremiumSheet(onDismiss = { if (!preUpdateExportBusy) showPreUpdateExportSheet = false }) {
            Text(
                text = "Export Pre-Update Database (Read Only)",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Reads files/pre_update_backup/flowly_database in a temporary staging copy. " +
                    "Never restores or modifies your live database or backup files.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)
            )
            if (preUpdateExportBusy) {
                Text(
                    text = "Verifying staged SQLite snapshot...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
            preUpdateReportText?.let { reportText ->
                Text(
                    text = reportText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                )
            }
            preUpdateExportStatus?.let { statusMsg ->
                Text(
                    text = statusMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                )
            }
            PremiumButton(
                text = "Export .db Copy",
                style = PremiumButtonStyle.Primary,
                enabled = !preUpdateExportBusy && preUpdateReportText != null,
                onClick = { exportPreUpdateDbLauncher.launch("flowly-pre-update-readonly.db") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            PremiumButton(
                text = "Save Diagnostic Report (.txt)",
                style = PremiumButtonStyle.Plain,
                enabled = !preUpdateExportBusy && preUpdateReportText != null,
                onClick = { exportPreUpdateReportLauncher.launch("flowly-pre-update-report.txt") }
            )
            PremiumButton(
                text = "Close",
                style = PremiumButtonStyle.Plain,
                enabled = !preUpdateExportBusy,
                onClick = { showPreUpdateExportSheet = false }
            )
        }
    }
}

/** Profile card: accent band, avatar overlapping it, name, and calm status chips. */
@Composable
private fun ProfileCard(
    name: String,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val band = scheme.primary.copy(alpha = 0.13f).compositeOver(scheme.surface)
    PremiumCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .testTag("user_profile_card"),
        corner = 24.dp,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().height(64.dp).background(band))
            Column(modifier = Modifier.fillMaxWidth().padding(top = 28.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(scheme.surface)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.20f).compositeOver(scheme.surface)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name.trim().take(1).uppercase().ifEmpty { "?" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = scheme.primary
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(scheme.surfaceVariant)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit profile", tint = scheme.onSurface, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
                    }
                }
                Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeutralChip("Offline")
                        NeutralChip("Private")
                        NeutralChip(currencyCode)
                    }
                }
            }
        }
    }
}
