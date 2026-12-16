package com.example.feature.export

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumSectionLabel
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.SelectChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.ExportDateRange
import com.example.domain.model.ExportFormat
import com.example.domain.model.TransactionType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.pressable

// =============================================================================
// EXPORT (premium redesign)
//   * three format tiles side by side, a period and filters card, a live preview of exactly what
//     will be exported, then Export & Share, Save to device and CSV import
// The filters, the preview query and the export itself are unchanged.
// =============================================================================

@Composable
fun ExportScreen(
    viewModel: ExportViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val previewSummary by viewModel.previewSummary.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val statusMessage by viewModel.exportStatusMessage.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.importCsvFile(context, it) } }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
            viewModel.clearStatusMessage()
        }
    }

    val hasData = previewSummary.totalTransactions > 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("export_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item { PremiumTopBar(onBack = onNavigateBack, backTag = "export_back_button") }
            item { PremiumTitle(title = "Export", subtitle = "Reports and raw data, made on this phone") }

            // ---- Format tiles -------------------------------------------------------------------
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .premiumEntrance(0),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExportFormatCard(
                        format = ExportFormat.CSV, title = "CSV", subtitle = "Excel, Sheets",
                        icon = Icons.Default.TableChart,
                        isSelected = filterState.format == ExportFormat.CSV,
                        onClick = { viewModel.setFormat(ExportFormat.CSV) },
                        modifier = Modifier.weight(1f)
                    )
                    ExportFormatCard(
                        format = ExportFormat.PDF_REPORT, title = "PDF", subtitle = "Report",
                        icon = Icons.Default.PictureAsPdf,
                        isSelected = filterState.format == ExportFormat.PDF_REPORT,
                        onClick = { viewModel.setFormat(ExportFormat.PDF_REPORT) },
                        modifier = Modifier.weight(1f)
                    )
                    ExportFormatCard(
                        format = ExportFormat.JSON_BACKUP, title = "JSON", subtitle = "Raw data",
                        icon = Icons.Default.Description,
                        isSelected = filterState.format == ExportFormat.JSON_BACKUP,
                        onClick = { viewModel.setFormat(ExportFormat.JSON_BACKUP) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ---- Period and filters -----------------------------------------------------------
            item { PremiumSectionLabel("What to include") }
            item {
                PremiumCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .premiumEntrance(1)
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                        FilterLabel("Period")
                        ChipRow {
                            ExportDateRange.values().forEach { range ->
                                SelectChip(
                                    text = range.label,
                                    selected = filterState.dateRange == range,
                                    onClick = { viewModel.setDateRange(range) },
                                    modifier = Modifier.testTag("date_range_${range.name}")
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        FilterLabel("Account")
                        ChipRow {
                            SelectChip("All accounts", filterState.accountId == null, { viewModel.setAccountFilter(null) })
                            accounts.forEach { acc ->
                                SelectChip(acc.name, filterState.accountId == acc.id, { viewModel.setAccountFilter(acc.id) })
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        FilterLabel("Type")
                        ChipRow {
                            SelectChip("All types", filterState.transactionType == null, { viewModel.setTypeFilter(null) })
                            SelectChip("Expenses", filterState.transactionType == TransactionType.EXPENSE, { viewModel.setTypeFilter(TransactionType.EXPENSE) })
                            SelectChip("Income", filterState.transactionType == TransactionType.INCOME, { viewModel.setTypeFilter(TransactionType.INCOME) })
                        }
                    }
                }
            }

            // ---- Preview -------------------------------------------------------------------------
            item { PremiumSectionLabel("Preview") }
            item {
                PremiumCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .premiumEntrance(2)
                        .testTag("export_preview_card"),
                    corner = 26.dp
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Matching transactions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (previewSummary.periodLabel.isNotBlank()) {
                                    Text(
                                        previewSummary.periodLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${previewSummary.totalTransactions}",
                                style = financialAmountStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PreviewFigure(
                                label = "Income",
                                value = "+" + CurrencyFormatter.format(previewSummary.totalIncome, settings.defaultCurrency, forceShow = true),
                                color = IncomeGreen,
                                modifier = Modifier.weight(1f)
                            )
                            PreviewFigure(
                                label = "Expenses",
                                value = "-" + CurrencyFormatter.format(previewSummary.totalExpense, settings.defaultCurrency, forceShow = true),
                                color = ExpenseRed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Net cash flow",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            val net = previewSummary.netCashFlow
                            Text(
                                text = (if (net >= 0) "+" else "") + CurrencyFormatter.format(net, settings.defaultCurrency, forceShow = true),
                                style = financialAmountStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                color = if (net >= 0) IncomeGreen else ExpenseRed
                            )
                        }
                    }
                }
            }

            // ---- Actions ---------------------------------------------------------------------------
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                        .premiumEntrance(3)
                ) {
                    PremiumButton(
                        text = "Export and share  ·  ${filterState.format.extension.uppercase()}",
                        onClick = { viewModel.exportAndShare(context) },
                        enabled = hasData,
                        loading = isExporting,
                        leadingIcon = Icons.Default.Share,
                        modifier = Modifier.testTag("export_share_button")
                    )
                    Spacer(Modifier.height(8.dp))
                    PremiumButton(
                        text = "Save to device storage",
                        onClick = { viewModel.saveToDownloads(context) },
                        enabled = hasData && !isExporting,
                        style = PremiumButtonStyle.Tinted,
                        leadingIcon = Icons.Default.Download,
                        modifier = Modifier.testTag("save_downloads_button")
                    )
                    if (!hasData) {
                        Text(
                            text = "Nothing matches these filters yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        )
                    }
                }
            }

            item {
                PremiumGroup(
                    header = "Bring data in",
                    footer = "Exports and reports are made on your phone. Flowly does not send your records to any server.",
                    topSpace = 4.dp
                ) {
                    PremiumRow(
                        title = "Import transactions from CSV",
                        subtitle = "Adds to your records, nothing is replaced",
                        icon = Icons.Default.FileUpload,
                        showDivider = false,
                        modifier = Modifier.testTag("import_csv_button"),
                        onClick = if (isExporting) null else ({ csvPickerLauncher.launch("text/*") })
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
}

@Composable
private fun FilterLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
private fun PreviewFigure(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.background)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), shape)
            .padding(14.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = financialAmountStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1
        )
    }
}

/** Selectable format tile: hairline when idle, accent outline when chosen. */
@Composable
fun ExportFormatCard(
    format: ExportFormat,
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(scheme.surface)
            .border(
                width = if (isSelected) 1.5.dp else 0.5.dp,
                color = if (isSelected) scheme.primary else scheme.outline.copy(alpha = 0.35f),
                shape = shape
            )
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 8.dp)
            .testTag("format_card_${format.name}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AccentTile(
            icon = icon,
            accent = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
            size = 40.dp, corner = 13.dp, iconSize = 22.dp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (isSelected) scheme.primary else scheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
