package com.example.feature.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumSheet
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.SheetHeader
import com.example.core.ui.premiumEntrance
import com.example.domain.model.BackupValidationResult
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.WarningAmber

// =============================================================================
// BACKUP & RESTORE (premium redesign)
//   * an offline-first note, then two inset groups: back up, restore
//   * restore confirmation is a bottom sheet that lists exactly what will replace your data
// The backup file itself is plain JSON (it is not encrypted), and the screen now says so.
// =============================================================================

@Composable
fun BackupRestoreScreen(
    viewModel: BackupRestoreViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val pendingValidation by viewModel.pendingValidation.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.onBackupFileSelected(context, it) } }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.onCsvFileSelected(context, it) } }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("backup_restore_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item { PremiumTopBar(onBack = onNavigateBack, backTag = "backup_back_button") }
            item { PremiumTitle(title = "Backup & restore", subtitle = "Your data stays on this phone until you share it") }

            item {
                PremiumCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .premiumEntrance(0)
                ) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        AccentTile(icon = Icons.Default.Shield, size = 44.dp, corner = 14.dp, iconSize = 24.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Offline by design", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = "Nothing is uploaded. A backup is a file you keep wherever you choose.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                PremiumGroup(
                    header = "Back up",
                    footer = "The backup is a plain JSON file and is not encrypted. Keep it somewhere private.",
                    modifier = Modifier.premiumEntrance(1)
                ) {
                    if (isProcessing) {
                        PremiumRow(
                            title = "Working on it",
                            subtitle = "Please keep Flowly open",
                            icon = Icons.Default.Upload,
                            showDivider = false,
                            modifier = Modifier.testTag("create_backup_button"),
                            trailing = {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        )
                    } else {
                        PremiumRow(
                            title = "Create and share backup",
                            subtitle = "A snapshot of every record in Flowly",
                            icon = Icons.Default.Upload,
                            showDivider = false,
                            modifier = Modifier.testTag("create_backup_button"),
                            onClick = { viewModel.createAndShareBackup(context) }
                        )
                    }
                }
            }

            item {
                PremiumGroup(
                    header = "Restore",
                    footer = "Restoring a backup replaces everything currently on this phone.",
                    modifier = Modifier.premiumEntrance(2)
                ) {
                    PremiumRow(
                        title = "Restore from backup file",
                        subtitle = "Choose a .json or .flowly file",
                        icon = Icons.Default.Restore,
                        modifier = Modifier.testTag("select_backup_file_button"),
                        onClick = if (isProcessing) null else ({ filePickerLauncher.launch("*/*") })
                    )
                    PremiumRow(
                        title = "Import transactions from CSV",
                        subtitle = "Adds to your records, nothing is replaced",
                        icon = Icons.Default.TableChart,
                        showDivider = false,
                        modifier = Modifier.testTag("select_csv_file_button"),
                        onClick = if (isProcessing) null else ({ csvPickerLauncher.launch("text/*") })
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
        )
    }

    pendingValidation?.let { validation ->
        BackupValidationDialog(
            validation = validation,
            isProcessing = isProcessing,
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::dismissValidationDialog
        )
    }
}

/** Restore confirmation as a bottom sheet. It cannot be dismissed while a restore is running. */
@Composable
fun BackupValidationDialog(
    validation: BackupValidationResult,
    isProcessing: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    PremiumSheet(onDismiss = { if (!isProcessing) onDismiss() }) {
        Box(Modifier.fillMaxWidth().padding(bottom = 14.dp), contentAlignment = Alignment.Center) {
            AccentTile(icon = Icons.Default.Warning, accent = WarningAmber, size = 64.dp, corner = 22.dp, iconSize = 32.dp)
        }
        SheetHeader(
            title = "Replace your data?",
            subtitle = "Backup made ${validation.createdAtFormatted}"
        )
        PremiumCard(modifier = Modifier.fillMaxWidth(), corner = 20.dp) {
            Column(Modifier.fillMaxWidth()) {
                CountRow("Transactions", validation.transactionCount)
                CountRow("Accounts", validation.accountCount)
                CountRow("Categories", validation.categoryCount)
                CountRow("Budgets and goals", validation.budgetCount + validation.goalCount)
                CountRow("Cards and loans", validation.creditCardCount + validation.loanCount, last = true)
            }
        }
        Text(
            text = "This replaces your current data with the records above. It cannot be undone.",
            style = MaterialTheme.typography.bodySmall,
            color = ExpenseRed,
            modifier = Modifier.padding(start = 4.dp, top = 12.dp)
        )
        Spacer(Modifier.height(18.dp))
        PremiumButton(
            text = "Replace and restore",
            onClick = onConfirm,
            style = PremiumButtonStyle.Danger,
            loading = isProcessing,
            modifier = Modifier.testTag("confirm_restore_button")
        )
        PremiumButton(
            text = "Cancel",
            onClick = onDismiss,
            style = PremiumButtonStyle.Plain,
            enabled = !isProcessing,
            modifier = Modifier.testTag("cancel_restore_button")
        )
    }
}

@Composable
private fun CountRow(label: String, count: Int, last: Boolean = false) {
    PremiumRow(
        title = label,
        value = count.toString(),
        showChevron = false,
        showDivider = !last
    )
}
