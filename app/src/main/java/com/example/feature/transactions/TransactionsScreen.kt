package com.example.feature.transactions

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumConfirmSheet
import com.example.core.ui.PremiumField
import com.example.core.ui.PremiumPillButton
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumSheet
import com.example.core.ui.SelectChip
import com.example.core.ui.SheetHeader
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.SavedTransactionFilter
import com.example.domain.model.TransactionDetail
import com.example.domain.model.TransactionType
import com.example.feature.books.parseColorSafe
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferCyan
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.heroBalanceStyle
import com.example.ui.theme.pressable

// =============================================================================
// TRANSACTIONS / HISTORY (premium redesign, approved preview)
//   * a compact title with the income and expense totals under it
//   * one search field with the filter button inside it (count badge when filters are on)
//   * quick chips: All, Expenses, Income, then one chip per account
//   * saved presets (only when you have some)
//   * each day is a small muted label over one rounded card of rows
//   * a row: category icon in a tinted tile, name, "Category . Account", amount
//   * detail, filters, preset name and delete use the app's bottom sheets
// Filtering, sorting, grouping, presets and deletion are unchanged (TransactionsViewModel).
// Two clean-ups: the "Custom" date option (it had no date picker) is hidden unless already
// active, and "This week" is labelled "Last 7 days", which is what it has always filtered.
// =============================================================================

@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel,
    onEditTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedDetailItem by remember { mutableStateOf<TransactionDetail?>(null) }

    val currency = uiState.defaultCurrency
    val groups = uiState.filteredGroupedTransactions
    val filtersActive = uiState.activeFilterCount > 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .testTag("transactions_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // ---- Title and totals ---------------------------------------------------------------
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Transactions",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        if (uiState.totalIncome > 0 || uiState.totalExpense > 0) {
                            Row(
                                modifier = Modifier.padding(top = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (uiState.totalIncome > 0) {
                                    Text(
                                        text = "+" + CurrencyFormatter.format(uiState.totalIncome, currency),
                                        style = financialAmountStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                        color = IncomeGreen
                                    )
                                }
                                if (uiState.totalExpense > 0) {
                                    Text(
                                        text = "\u2212" + CurrencyFormatter.format(uiState.totalExpense, currency),
                                        style = financialAmountStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    if (filtersActive) {
                        PremiumPillButton(
                            text = "Clear",
                            icon = Icons.Default.Close,
                            filled = false,
                            onClick = { viewModel.clearAllFilters() },
                            modifier = Modifier.testTag("clear_all_filters_button")
                        )
                    }
                }
            }

            // ---- Search with the filter button inside -----------------------------------------
            item {
                HistorySearchField(
                    query = uiState.searchQuery,
                    onQueryChange = { viewModel.onSearchQueryChanged(it) },
                    activeFilterCount = uiState.activeFilterCount,
                    onFilterClick = { viewModel.openFilterSheet() },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // ---- Saved presets ----------------------------------------------------------------
            if (uiState.savedFilters.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Presets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        uiState.savedFilters.forEach { preset ->
                            PresetChip(
                                preset = preset,
                                selected = uiState.activeSavedFilterId == preset.id,
                                onToggle = {
                                    if (uiState.activeSavedFilterId == preset.id) viewModel.clearAllFilters()
                                    else viewModel.applySavedFilter(preset)
                                },
                                onDelete = { viewModel.deleteSavedFilter(preset) }
                            )
                        }
                    }
                }
            }

            // ---- Quick chips: All, Expenses, Income, then accounts ----------------------------
            item {
                val allSelected = uiState.selectedType == null &&
                    uiState.selectedDateFilter == DateFilterType.ALL &&
                    uiState.selectedAccountId == null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectChip("All", allSelected, { viewModel.clearAllFilters() })
                    SelectChip(
                        "Expenses",
                        uiState.selectedType == TransactionType.EXPENSE,
                        {
                            viewModel.onTypeFilterSelected(
                                if (uiState.selectedType == TransactionType.EXPENSE) null else TransactionType.EXPENSE
                            )
                        }
                    )
                    SelectChip(
                        "Income",
                        uiState.selectedType == TransactionType.INCOME,
                        {
                            viewModel.onTypeFilterSelected(
                                if (uiState.selectedType == TransactionType.INCOME) null else TransactionType.INCOME
                            )
                        }
                    )
                    uiState.accounts.forEach { acc ->
                        val selected = uiState.selectedAccountId == acc.id
                        SelectChip(
                            text = acc.name,
                            selected = selected,
                            onClick = { viewModel.onAccountFilterSelected(if (selected) null else acc.id) }
                        )
                    }
                }
            }

            // ---- Days ---------------------------------------------------------------------------
            if (groups.isEmpty()) {
                item {
                    if (uiState.isLoading) {
                        Box(Modifier.fillMaxWidth().padding(top = 64.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
                        }
                    } else {
                        Column(Modifier.fillMaxWidth()) {
                            EmptyState(
                                title = if (filtersActive) "No matches" else "No transactions yet",
                                subtitle = if (filtersActive) "Try clearing filters or the search." else "Transactions you add will appear here, grouped by day.",
                                icon = Icons.Outlined.ReceiptLong,
                                modifier = Modifier.padding(top = 40.dp)
                            )
                            if (filtersActive) {
                                PremiumButton(
                                    text = "Clear filters",
                                    onClick = { viewModel.clearAllFilters() },
                                    style = PremiumButtonStyle.Tinted,
                                    modifier = Modifier.padding(horizontal = 60.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                groups.forEach { (dateGroup, itemsForDate) ->
                    item(key = "day_$dateGroup") {
                        DayCard(
                            day = dateGroup,
                            items = itemsForDate,
                            currency = currency,
                            onClick = { selectedDetailItem = it }
                        )
                    }
                }
            }
        }
    }

    // ---- Filter sheet ---------------------------------------------------------------------------
    if (uiState.showFilterSheet) {
        PremiumSheet(onDismiss = { viewModel.dismissFilterSheet() }) {
            AdvancedFilterBottomSheetContent(
                uiState = uiState,
                onTypeSelect = { viewModel.onTypeFilterSelected(it) },
                onDateFilterSelect = { viewModel.onDateFilterSelected(it) },
                onCategorySelect = { viewModel.onCategoryFilterSelected(it) },
                onAccountSelect = { viewModel.onAccountFilterSelected(it) },
                onMinAmountChange = { min -> viewModel.onAmountRangeSelected(min, uiState.maxAmount) },
                onMaxAmountChange = { max -> viewModel.onAmountRangeSelected(uiState.minAmount, max) },
                onSortOrderSelect = { viewModel.onSortOrderChanged(it) },
                onReset = { viewModel.clearAllFilters() },
                onSavePresetClick = {
                    viewModel.dismissFilterSheet()
                    viewModel.openSaveFilterDialog()
                },
                onApply = { viewModel.dismissFilterSheet() }
            )
        }
    }

    // ---- Save preset ----------------------------------------------------------------------------
    if (uiState.showSaveFilterDialog) {
        PremiumSheet(onDismiss = { viewModel.dismissSaveFilterDialog() }) {
            SheetHeader(
                title = "Save preset",
                subtitle = "Name this filter for one-tap access from this screen."
            )
            PremiumField(
                label = "Preset name",
                value = uiState.saveFilterNameInput,
                onValueChange = { viewModel.onSaveFilterNameChanged(it) },
                placeholder = "e.g. Groceries over 1,000",
                modifier = Modifier.testTag("preset_name_input")
            )
            Spacer(Modifier.height(18.dp))
            PremiumButton(
                text = "Save preset",
                onClick = { viewModel.saveCurrentFilterPreset() },
                leadingIcon = Icons.Default.Bookmark,
                modifier = Modifier.testTag("confirm_save_preset_button")
            )
            PremiumButton(
                text = "Cancel",
                onClick = { viewModel.dismissSaveFilterDialog() },
                style = PremiumButtonStyle.Plain
            )
        }
    }

    // ---- Transaction detail -----------------------------------------------------------------------
    selectedDetailItem?.let { detail ->
        TransactionDetailSheet(
            detail = detail,
            currency = currency,
            onDismiss = { selectedDetailItem = null },
            onEdit = {
                val txId = detail.transaction.id
                selectedDetailItem = null
                onEditTransaction(txId)
            },
            onDelete = {
                selectedDetailItem = null
                viewModel.promptDeleteTransaction(detail)
            }
        )
    }

    // ---- Delete confirm ---------------------------------------------------------------------------
    uiState.transactionToDelete?.let { toDelete ->
        PremiumConfirmSheet(
            title = "Delete transaction?",
            message = "This ${toDelete.transaction.type.name.lowercase()} of " +
                "${CurrencyFormatter.format(toDelete.transaction.amount, currency)} will be removed. " +
                "Your account balance is restored.",
            confirmText = "Delete transaction",
            icon = Icons.Default.Delete,
            onConfirm = { viewModel.confirmDeleteTransaction() },
            onDismiss = { viewModel.dismissDeleteDialog() }
        )
    }
}

// -----------------------------------------------------------------------------
// Pieces
// -----------------------------------------------------------------------------

/** One day: a small muted label over a single rounded card holding that day's rows. */
@Composable
private fun DayCard(
    day: String,
    items: List<TransactionDetail>,
    currency: String,
    onClick: (TransactionDetail) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = day,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 6.dp)
        )
        TransactionRowsCard(
            items = items,
            currency = currency,
            onClick = onClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

/** A rounded card of transaction rows with inset dividers (used by History and Home). */
@Composable
internal fun TransactionRowsCard(
    items: List<TransactionDetail>,
    currency: String,
    onClick: (TransactionDetail) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), shape)
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 59.dp),
                    thickness = 0.5.dp,
                    color = scheme.outlineVariant
                )
            }
            HistoryRow(item = item, currency = currency, onClick = { onClick(item) })
        }
    }
}

/** A single transaction: tinted icon tile, name, "Category . Account", amount. */
@Composable
internal fun HistoryRow(item: TransactionDetail, currency: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tx = item.transaction
    val isTransfer = tx.type == TransactionType.TRANSFER
    val accent = if (isTransfer) TransferCyan
    else parseColorSafe(item.category?.colorHex ?: "", scheme.primary)
    val icon = if (isTransfer) Icons.Default.SwapHoriz
    else CategoryIconHelper.getIconByName(item.category?.iconName ?: "Category")
    val title = tx.note.ifBlank { item.category?.name ?: "Transaction" }
    val subtitle = if (isTransfer) {
        "${item.sourceAccount?.name ?: "Account"} \u2192 ${item.destinationAccount?.name ?: "Account"}"
    } else {
        "${item.category?.name ?: "General"} \u00B7 ${item.sourceAccount?.name ?: "Account"}"
    }
    val amountColor = when (tx.type) {
        TransactionType.INCOME -> IncomeGreen
        TransactionType.EXPENSE -> scheme.onSurface
        TransactionType.TRANSFER -> scheme.onSurfaceVariant
    }
    val sign = when (tx.type) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "\u2212"
        TransactionType.TRANSFER -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.99f, pressedAlpha = 0.75f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("transaction_row_${tx.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(31.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = item.category?.name, tint = accent, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = sign + CurrencyFormatter.format(tx.amount, currency),
            style = financialAmountStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            color = amountColor,
            maxLines = 1
        )
    }
}

/** Search field with the filter button on its right edge. */
@Composable
private fun HistorySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    activeFilterCount: Int,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), shape)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.weight(1f).testTag("transactions_search_input"),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search note, category, account...",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                    inner()
                }
            }
        )
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .pressable(pressedScale = 0.9f, onClick = { onQueryChange("") })
                    .testTag("transactions_search_clear"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(18.dp).clip(CircleShape).background(scheme.onSurfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = scheme.surface, modifier = Modifier.size(12.dp))
                }
            }
        }
        val active = activeFilterCount > 0
        Box(
            modifier = Modifier
                .size(40.dp)
                .pressable(pressedScale = 0.9f, onClick = onFilterClick)
                .testTag("open_filters_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.FilterAlt,
                contentDescription = if (active) "Filters, $activeFilterCount active" else "Filters",
                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            if (active) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 3.dp)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeFilterCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = scheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    preset: SavedTransactionFilter,
    selected: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    val fg = if (selected) scheme.onPrimary else scheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) scheme.primary else scheme.surfaceVariant)
            .pressable(pressedScale = 0.97f, onClick = onToggle)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = preset.name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = fg,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .pressable(pressedScale = 0.9f, onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = "Delete preset ${preset.name}", tint = fg, modifier = Modifier.size(14.dp))
        }
    }
}

// -----------------------------------------------------------------------------
// Detail sheet
// -----------------------------------------------------------------------------

@Composable
private fun TransactionDetailSheet(
    detail: TransactionDetail,
    currency: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tx = detail.transaction
    val isTransfer = tx.type == TransactionType.TRANSFER
    val accent = if (isTransfer) TransferCyan
    else parseColorSafe(detail.category?.colorHex ?: "", MaterialTheme.colorScheme.primary)
    val icon = if (isTransfer) Icons.Default.SwapHoriz
    else CategoryIconHelper.getIconByName(detail.category?.iconName ?: "Category")
    val amountColor = when (tx.type) {
        TransactionType.EXPENSE -> ExpenseRed
        TransactionType.INCOME -> IncomeGreen
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
    }
    val sign = when (tx.type) {
        TransactionType.EXPENSE -> "\u2212"
        TransactionType.INCOME -> "+"
        TransactionType.TRANSFER -> ""
    }
    val title = tx.note.ifBlank { detail.category?.name ?: "Transaction" }

    PremiumSheet(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccentTile(icon = icon, accent = accent, size = 48.dp, corner = 15.dp, iconSize = 24.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )
                Text(
                    text = DateUtils.formatFullDateTime(tx.dateTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = sign + CurrencyFormatter.format(tx.amount, currency),
            style = heroBalanceStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
            color = amountColor
        )
        Spacer(Modifier.height(18.dp))

        val rows = buildList {
            add("Type" to tx.type.name.lowercase().replaceFirstChar { it.uppercase() })
            detail.category?.let { add("Category" to it.name) }
            add((if (isTransfer) "From account" else "Account") to (detail.sourceAccount?.name ?: "Account"))
            detail.destinationAccount?.let { add("To account" to it.name) }
        }
        PremiumCard(modifier = Modifier.fillMaxWidth(), corner = 20.dp) {
            Column(Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, (label, value) ->
                    PremiumRow(
                        title = label,
                        value = value,
                        showChevron = false,
                        showDivider = index < rows.lastIndex
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        PremiumButton(
            text = "Edit",
            onClick = onEdit,
            leadingIcon = Icons.Default.Edit,
            modifier = Modifier.testTag("edit_transaction_action")
        )
        PremiumButton(
            text = "Delete",
            onClick = onDelete,
            style = PremiumButtonStyle.Danger,
            leadingIcon = Icons.Default.Delete,
            modifier = Modifier.testTag("delete_transaction_action")
        )
    }
}

// -----------------------------------------------------------------------------
// Filter sheet content (public name kept)
// -----------------------------------------------------------------------------

@Composable
private fun FilterSection(label: String, content: @Composable () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp)
    )
    content()
}

@Composable
private fun ScrollChips(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
fun AdvancedFilterBottomSheetContent(
    uiState: TransactionsUiState,
    onTypeSelect: (TransactionType?) -> Unit,
    onDateFilterSelect: (DateFilterType) -> Unit,
    onCategorySelect: (Long?) -> Unit,
    onAccountSelect: (Long?) -> Unit,
    onMinAmountChange: (Double?) -> Unit,
    onMaxAmountChange: (Double?) -> Unit,
    onSortOrderSelect: (SortOrder) -> Unit,
    onReset: () -> Unit,
    onSavePresetClick: () -> Unit,
    onApply: () -> Unit
) {
    var minText by remember { mutableStateOf(uiState.minAmount?.toString() ?: "") }
    var maxText by remember { mutableStateOf(uiState.maxAmount?.toString() ?: "") }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            SheetHeader(
                title = "Filters",
                subtitle = if (uiState.activeFilterCount == 0) "Narrow down your history"
                else "${uiState.activeFilterCount} active",
                modifier = Modifier.weight(1f)
            )
            if (uiState.activeFilterCount > 0) {
                PremiumPillButton(
                    text = "Reset",
                    icon = Icons.Default.RestartAlt,
                    filled = false,
                    onClick = {
                        minText = ""
                        maxText = ""
                        onReset()
                    },
                    modifier = Modifier.testTag("reset_filters_button")
                )
            }
        }

        FilterSection("Type") {
            ScrollChips {
                SelectChip("All types", uiState.selectedType == null, { onTypeSelect(null) })
                TransactionType.values().forEach { type ->
                    val selected = uiState.selectedType == type
                    SelectChip(
                        text = type.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = selected,
                        onClick = { onTypeSelect(if (selected) null else type) }
                    )
                }
            }
        }

        FilterSection("Period") {
            ScrollChips {
                DateFilterType.values()
                    .filter { it != DateFilterType.CUSTOM || uiState.selectedDateFilter == DateFilterType.CUSTOM }
                    .forEach { df ->
                        SelectChip(
                            text = when (df) {
                                DateFilterType.ALL -> "All time"
                                DateFilterType.TODAY -> "Today"
                                DateFilterType.THIS_WEEK -> "Last 7 days"
                                DateFilterType.THIS_MONTH -> "This month"
                                DateFilterType.LAST_MONTH -> "Last month"
                                DateFilterType.CUSTOM -> "Custom"
                            },
                            selected = uiState.selectedDateFilter == df,
                            onClick = { onDateFilterSelect(df) }
                        )
                    }
            }
        }

        FilterSection("Amount") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PremiumField(
                    label = "Minimum",
                    value = minText,
                    onValueChange = {
                        minText = it
                        onMinAmountChange(it.toDoubleOrNull())
                    },
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    prefix = uiState.defaultCurrency,
                    containerModifier = Modifier.weight(1f),
                    modifier = Modifier.testTag("filter_min_amount")
                )
                PremiumField(
                    label = "Maximum",
                    value = maxText,
                    onValueChange = {
                        maxText = it
                        onMaxAmountChange(it.toDoubleOrNull())
                    },
                    placeholder = "Any",
                    keyboardType = KeyboardType.Decimal,
                    prefix = uiState.defaultCurrency,
                    containerModifier = Modifier.weight(1f),
                    modifier = Modifier.testTag("filter_max_amount")
                )
            }
        }

        FilterSection("Account") {
            ScrollChips {
                SelectChip("All accounts", uiState.selectedAccountId == null, { onAccountSelect(null) })
                uiState.accounts.forEach { acc ->
                    val selected = uiState.selectedAccountId == acc.id
                    SelectChip(acc.name, selected, { onAccountSelect(if (selected) null else acc.id) })
                }
            }
        }

        FilterSection("Category") {
            ScrollChips {
                SelectChip("All categories", uiState.selectedCategoryId == null, { onCategorySelect(null) })
                uiState.categories.forEach { cat ->
                    val selected = uiState.selectedCategoryId == cat.id
                    SelectChip(cat.name, selected, { onCategorySelect(if (selected) null else cat.id) })
                }
            }
        }

        FilterSection("Sort by") {
            ScrollChips {
                SortOrder.values().forEach { so ->
                    SelectChip(
                        text = when (so) {
                            SortOrder.DATE_DESC -> "Newest first"
                            SortOrder.DATE_ASC -> "Oldest first"
                            SortOrder.AMOUNT_DESC -> "Highest amount"
                            SortOrder.AMOUNT_ASC -> "Lowest amount"
                        },
                        selected = uiState.sortOrder == so,
                        onClick = { onSortOrderSelect(so) }
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        PremiumButton(
            text = "Show results",
            onClick = onApply,
            leadingIcon = Icons.Default.Check,
            modifier = Modifier.testTag("apply_filters_button")
        )
        PremiumButton(
            text = "Save as preset",
            onClick = onSavePresetClick,
            style = PremiumButtonStyle.Tinted,
            leadingIcon = Icons.Default.Bookmark,
            modifier = Modifier.testTag("save_preset_button")
        )
    }
}
