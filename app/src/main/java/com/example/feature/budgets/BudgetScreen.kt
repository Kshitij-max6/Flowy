package com.example.feature.budgets

import android.app.DatePickerDialog
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AppleSegmentedControl
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumConfirmSheet
import com.example.core.ui.PremiumField
import com.example.core.ui.PremiumMenuItem
import com.example.core.ui.PremiumOverflowMenu
import com.example.core.ui.PremiumPillButton
import com.example.core.ui.PremiumSheet
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.SelectChip
import com.example.core.ui.SheetHeader
import com.example.core.ui.StatusChip
import com.example.core.ui.AccentTile
import com.example.core.ui.premiumEntrance
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.BudgetDetail
import com.example.domain.model.BudgetPeriod
import com.example.domain.model.BudgetStatus
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable
import java.util.Calendar

// =============================================================================
// BUDGETS & LIMITS: premium redesign
//   * overall ring + remaining, then one card per budget with a status-coloured bar
//   * status colours keep their meaning: green on track, amber getting close,
//     orange almost used, red exceeded
//   * new / edit budget is a bottom sheet (period segmented, category chips, big limit)
// =============================================================================

private val AlmostOrange = Color(0xFFF97316)

private fun statusColor(percent: Double): Color = when {
    percent >= 100 -> ExpenseRed
    percent >= 85 -> AlmostOrange
    percent >= 70 -> WarningAmber
    else -> IncomeGreen
}

private fun statusColor(status: BudgetStatus): Color = when (status) {
    BudgetStatus.EXCEEDED -> ExpenseRed
    BudgetStatus.ALMOST_EXHAUSTED -> AlmostOrange
    BudgetStatus.MODERATE -> WarningAmber
    BudgetStatus.SAFE -> IncomeGreen
}

private fun statusLabel(status: BudgetStatus): String = when (status) {
    BudgetStatus.EXCEEDED -> "Exceeded"
    BudgetStatus.ALMOST_EXHAUSTED -> "Almost Exhausted"
    BudgetStatus.MODERATE -> "Moderate"
    BudgetStatus.SAFE -> "Safe"
}

private val Periods = listOf(
    BudgetPeriod.DAILY to "Daily",
    BudgetPeriod.WEEKLY to "Weekly",
    BudgetPeriod.MONTHLY to "Monthly",
    BudgetPeriod.CUSTOM to "Custom"
)

@Composable
fun BudgetScreen(
    viewModel: BudgetViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("budget_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            PremiumTopBar(
                onBack = onNavigateBack,
                action = {
                    PremiumPillButton(
                        text = "New",
                        onClick = { viewModel.openAddDialog() },
                        modifier = Modifier.testTag("add_budget_fab")
                    )
                }
            )
        }
        item { PremiumTitle(title = "Budgets & Limits", subtitle = "Stay ahead of every limit") }

        item {
            OverallCard(
                spent = uiState.totalSpent,
                limit = uiState.totalBudgeted,
                remaining = uiState.totalRemaining,
                percent = uiState.overallPercentage,
                currency = uiState.defaultCurrency,
                modifier = Modifier.padding(horizontal = 20.dp).premiumEntrance(0)
            )
        }

        item {
            Text(
                text = "Active budgets (${uiState.budgetDetails.size})",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 38.dp, top = 24.dp, bottom = 9.dp)
            )
        }

        if (uiState.budgetDetails.isEmpty()) {
            item {
                EmptyState(
                    title = "No Budgets Yet",
                    subtitle = "Set a spending limit and Flowly will watch it for you.",
                    icon = Icons.Default.PieChart
                )
            }
        } else {
            items(uiState.budgetDetails, key = { it.budget.id }) { detail ->
                BudgetCard(
                    detail = detail,
                    currency = uiState.defaultCurrency,
                    onEdit = { viewModel.openEditDialog(detail) },
                    onDelete = { viewModel.promptDelete(detail) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
    }

    // ---- New / edit budget sheet ------------------------------------------------------
    if (uiState.showAddEditDialog) {
        PremiumSheet(onDismiss = { viewModel.dismissDialog() }) {
            SheetHeader(
                title = if (uiState.editingBudget != null) "Edit Budget" else "Create New Budget",
                subtitle = "Set a limit and Flowly will watch it for you."
            )
            PremiumField(
                label = "Budget Name",
                value = uiState.nameInput,
                onValueChange = { viewModel.onNameChanged(it) },
                placeholder = "e.g. Food & Dining, Overall Monthly",
                modifier = Modifier.testTag("budget_name_input")
            )
            Text(
                text = "Budget Period",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
            )
            AppleSegmentedControl(
                options = Periods.map { it.second },
                selectedIndex = Periods.indexOfFirst { it.first == uiState.selectedPeriod }.coerceAtLeast(0),
                onSelect = { viewModel.onPeriodChanged(Periods[it].first) }
            )
            if (uiState.selectedPeriod == BudgetPeriod.CUSTOM) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .pressable(pressedScale = 0.99f, onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = uiState.endDate }
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    val newEnd = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, year)
                                        set(Calendar.MONTH, month)
                                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                        set(Calendar.HOUR_OF_DAY, 23)
                                        set(Calendar.MINUTE, 59)
                                        set(Calendar.SECOND, 59)
                                    }.timeInMillis
                                    viewModel.onCustomDatesChanged(uiState.startDate, newEnd)
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        })
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "From ${DateUtils.formatDate(uiState.startDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "End Date: ${DateUtils.formatDate(uiState.endDate)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Text(
                text = "Category Scope",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip(
                    text = "All Expenses (Overall)",
                    selected = uiState.selectedCategoryId == null,
                    onClick = { viewModel.onCategorySelected(null) }
                )
                uiState.categories.forEach { cat ->
                    SelectChip(
                        text = cat.name,
                        selected = uiState.selectedCategoryId == cat.id,
                        onClick = { viewModel.onCategorySelected(cat.id) }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            PremiumField(
                label = "Limit Amount (${uiState.defaultCurrency})",
                value = uiState.amountInput,
                onValueChange = { viewModel.onAmountChanged(it) },
                placeholder = "e.g. 5000",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.defaultCurrency,
                large = true,
                isError = uiState.errorMessage != null,
                modifier = Modifier.testTag("budget_amount_input")
            )
            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage ?: "",
                    color = ExpenseRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            PremiumButton(
                text = "Save Budget",
                onClick = { viewModel.saveBudget() },
                modifier = Modifier.testTag("save_budget_button")
            )
            PremiumButton(text = "Cancel", onClick = { viewModel.dismissDialog() }, style = PremiumButtonStyle.Plain)
        }
    }

    // ---- Delete confirmation ----------------------------------------------------------
    uiState.budgetToDelete?.let { detail ->
        PremiumConfirmSheet(
            title = "Delete Budget",
            message = "Are you sure you want to delete ${detail.budget.name}?",
            confirmText = "Delete",
            icon = Icons.Default.Delete,
            onConfirm = { viewModel.confirmDelete() },
            onDismiss = { viewModel.dismissDelete() }
        )
    }
}

/** Ring with the overall percentage, the amount spent, the limit and what is left. */
@Composable
private fun OverallCard(
    spent: Double,
    limit: Double,
    remaining: Double,
    percent: Double,
    currency: String,
    modifier: Modifier = Modifier
) {
    val color = statusColor(percent)
    val progress by animateFloatAsState(
        targetValue = (percent / 100.0).coerceIn(0.0, 1.0).toFloat(),
        label = "overallProgress"
    )
    val track = MaterialTheme.colorScheme.surfaceVariant
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("overall_budget_card"), corner = 26.dp) {
        Row(modifier = Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 10.dp.toPx()
                    val diameter = size.minDimension - stroke
                    val topLeft = Offset(stroke / 2f, stroke / 2f)
                    val arc = Size(diameter, diameter)
                    drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
                    drawArc(color, -90f, 360f * progress, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Text(
                    text = "${percent.toInt()}%",
                    style = MaterialTheme.typography.titleLarge.asAmount(),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(18.dp))
            Column {
                Text(
                    text = "Overall monthly spending",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CurrencyFormatter.format(spent, currency),
                    style = MaterialTheme.typography.headlineMedium.asAmount(),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = "Spent of ${CurrencyFormatter.format(limit, currency)} total limit",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${CurrencyFormatter.format(remaining, currency)} remaining",
                    style = MaterialTheme.typography.labelLarge,
                    color = IncomeGreen,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

/** One budget: icon tile, name and period, amounts, a status-coloured bar and a status chip. */
@Composable
private fun BudgetCard(
    detail: BudgetDetail,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val budget = detail.budget
    val color = statusColor(detail.status)
    val progress by animateFloatAsState(
        targetValue = (detail.percentageUsed / 100.0).coerceIn(0.0, 1.0).toFloat(),
        label = "budgetProgress"
    )
    val over = detail.spentAmount > budget.amount
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("budget_item_${budget.id}"), corner = 22.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AccentTile(
                    icon = CategoryIconHelper.getIconByName(detail.category?.iconName ?: "AccountBalanceWallet"),
                    size = 38.dp,
                    corner = 12.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = budget.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${budget.period.name.lowercase().replaceFirstChar { it.uppercase() }} · ${detail.daysRemaining} days left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.format(detail.spentAmount, currency),
                        style = MaterialTheme.typography.titleMedium.asAmount(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "of ${CurrencyFormatter.format(budget.amount, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                PremiumOverflowMenu(contentDescription = "Options for ${budget.name}") { dismiss ->
                    PremiumMenuItem("Edit", Icons.Default.Edit, onClick = { dismiss(); onEdit() })
                    PremiumMenuItem("Delete", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDelete() })
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(CircleShape)
                        .background(color)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip(text = statusLabel(detail.status), color = color)
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (over) "${CurrencyFormatter.format(detail.spentAmount - budget.amount, currency)} over"
                    else "${CurrencyFormatter.format(detail.remainingAmount, currency)} left",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
