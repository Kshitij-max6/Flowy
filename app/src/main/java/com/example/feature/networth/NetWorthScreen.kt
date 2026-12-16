package com.example.feature.networth

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AppleSegmentedControl
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumAreaChart
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumPillButton
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.NetWorthPoint
import com.example.domain.model.NetWorthSummary
import com.example.domain.model.NetWorthTimeRange
import com.example.domain.model.label
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.heroBalanceStyle
import java.util.Locale

// =============================================================================
// NET WORTH (premium redesign)
//   * one hero card: the figure, the change since the previous snapshot, assets and liabilities
//   * a smooth area chart you can touch or drag to read any point, with a segmented range control
//   * assets and liabilities as inset groups; ratio bar between them
// Every number comes from the existing summary and history; nothing is estimated here.
// =============================================================================

@Composable
fun NetWorthScreen(
    viewModel: NetWorthViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAccounts: () -> Unit = {},
    onNavigateToCreditCards: () -> Unit = {},
    onNavigateToLoans: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.showSnapshotSavedToast) {
        if (uiState.showSnapshotSavedToast) {
            snackbarHostState.showSnackbar("Net worth snapshot recorded")
            viewModel.dismissToast()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("net_worth_screen")
    ) {
        val summary = uiState.summary
        if (summary == null) {
            Column(Modifier.fillMaxSize()) {
                PremiumTopBar(onBack = onNavigateBack, backTag = "net_worth_back_button")
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item {
                    PremiumTopBar(
                        onBack = onNavigateBack,
                        backTag = "net_worth_back_button",
                        action = {
                            PremiumPillButton(
                                text = if (uiState.isRefreshing) "Saving" else "Snapshot",
                                icon = Icons.Default.CameraAlt,
                                filled = false,
                                onClick = { if (!uiState.isRefreshing) viewModel.takeSnapshot() },
                                modifier = Modifier.testTag("net_worth_snapshot_button")
                            )
                        }
                    )
                }
                item { PremiumTitle(title = "Net worth", subtitle = "What you own, minus what you owe") }

                item {
                    NetWorthHero(
                        summary = summary,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .premiumEntrance(0)
                    )
                }

                item {
                    NetWorthChartCard(
                        historyPoints = uiState.historyPoints,
                        selectedRange = uiState.selectedTimeRange,
                        onRangeSelected = viewModel::onTimeRangeSelected,
                        currency = summary.currency,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .premiumEntrance(1)
                    )
                }

                item {
                    AssetLiabilityRatioCard(
                        summary = summary,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .premiumEntrance(2)
                    )
                }

                // ---- Assets -----------------------------------------------------------------
                item {
                    PremiumGroup(
                        header = "Assets  ·  ${CurrencyFormatter.format(summary.totalAssets, summary.currency)}",
                        modifier = Modifier.premiumEntrance(3)
                    ) {
                        if (summary.assetAccounts.isEmpty()) {
                            PremiumRow(
                                title = "No asset accounts yet",
                                subtitle = "Add a bank, cash or savings account",
                                icon = Icons.Default.AccountBalance,
                                showDivider = false,
                                onClick = onNavigateToAccounts
                            )
                        } else {
                            summary.assetAccounts.forEach { account ->
                                val share = if (summary.totalAssets > 0) account.balance / summary.totalAssets * 100 else 0.0
                                PremiumRow(
                                    title = account.name,
                                    subtitle = "${accountTypeLabel(account.type.name)}  ·  " +
                                        String.format(Locale.getDefault(), "%.1f%%", share),
                                    icon = CategoryIconHelper.getIconByName(account.iconName),
                                    showDivider = true,
                                    trailing = {
                                        Text(
                                            text = CurrencyFormatter.format(account.balance, summary.currency),
                                            style = financialAmountStyle(fontSize = 16.sp),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                )
                            }
                            PremiumRow(
                                title = "Manage accounts",
                                showDivider = false,
                                titleColor = MaterialTheme.colorScheme.primary,
                                onClick = onNavigateToAccounts
                            )
                        }
                    }
                }

                // ---- Liabilities --------------------------------------------------------------
                item {
                    PremiumGroup(
                        header = "Liabilities  ·  ${CurrencyFormatter.format(summary.totalLiabilities, summary.currency)}",
                        modifier = Modifier.premiumEntrance(4)
                    ) {
                        if (summary.creditCards.isEmpty() && summary.loans.isEmpty()) {
                            PremiumRow(
                                title = "No liabilities logged",
                                subtitle = "Credit cards and loans you add appear here",
                                icon = Icons.Default.AccountBalance,
                                showDivider = false
                            )
                        } else {
                            summary.creditCards.forEach { card ->
                                LiabilityRow(
                                    title = card.name,
                                    subtitle = "Credit card  ·  due on the ${card.paymentDueDay}${ordinalSuffix(card.paymentDueDay)}",
                                    amount = CurrencyFormatter.format(card.outstandingBalance, summary.currency),
                                    creditCard = true,
                                    onClick = onNavigateToCreditCards
                                )
                            }
                            summary.loans.forEach { loan ->
                                LiabilityRow(
                                    title = loan.name,
                                    subtitle = "${accountTypeLabel(loan.loanType.name)}  ·  ${loan.interestRate}% APR",
                                    amount = CurrencyFormatter.format(loan.remainingBalance, summary.currency),
                                    creditCard = false,
                                    onClick = onNavigateToLoans
                                )
                            }
                        }
                    }
                }

                item {
                    PremiumGroup(modifier = Modifier.premiumEntrance(5)) {
                        PremiumRow(
                            title = "Credit cards",
                            icon = Icons.Default.CreditCard,
                            onClick = onNavigateToCreditCards
                        )
                        PremiumRow(
                            title = "Loans & EMI",
                            icon = Icons.Default.AccountBalance,
                            showDivider = false,
                            onClick = onNavigateToLoans
                        )
                    }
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

private fun accountTypeLabel(raw: String): String =
    raw.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

private fun ordinalSuffix(day: Int): String = when {
    day % 100 in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}

@Composable
private fun LiabilityRow(
    title: String,
    subtitle: String,
    amount: String,
    creditCard: Boolean,
    onClick: () -> Unit
) {
    PremiumRow(
        title = title,
        subtitle = subtitle,
        icon = if (creditCard) Icons.Default.CreditCard else Icons.Default.AccountBalance,
        accent = ExpenseRed,
        onClick = onClick,
        showChevron = false,
        trailing = {
            Text(
                text = amount,
                style = financialAmountStyle(fontSize = 16.sp),
                color = ExpenseRed
            )
        }
    )
}

// -----------------------------------------------------------------------------
// Hero
// -----------------------------------------------------------------------------

@Composable
fun NetWorthHero(summary: NetWorthSummary, modifier: Modifier = Modifier) {
    PremiumCard(
        modifier = modifier.fillMaxWidth().testTag("net_worth_hero_card"),
        corner = 26.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total net worth",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                val positive = summary.isPositiveChange
                StatusChip(
                    text = String.format(
                        Locale.getDefault(), "%s%.1f%%",
                        if (summary.changePercentage >= 0) "+" else "", summary.changePercentage
                    ),
                    color = if (positive) IncomeGreen else ExpenseRed,
                    icon = if (positive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = CurrencyFormatter.format(summary.netWorth, summary.currency),
                style = heroBalanceStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
                color = if (summary.netWorth >= 0) MaterialTheme.colorScheme.onSurface else ExpenseRed
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroFigure("Assets", summary.totalAssets, summary.currency, IncomeGreen, Modifier.weight(1f))
                HeroFigure("Liabilities", summary.totalLiabilities, summary.currency, ExpenseRed, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroFigure(label: String, amount: Double, currency: String, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.background)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), shape)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(color))
            Spacer(Modifier.width(7.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = CurrencyFormatter.format(amount, currency),
            style = financialAmountStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

// -----------------------------------------------------------------------------
// Chart
// -----------------------------------------------------------------------------

@Composable
fun NetWorthChartCard(
    historyPoints: List<NetWorthPoint>,
    selectedRange: NetWorthTimeRange,
    onRangeSelected: (NetWorthTimeRange) -> Unit,
    currency: String,
    modifier: Modifier = Modifier
) {
    val ranges = NetWorthTimeRange.values().toList()
    var selectedIndex by remember(historyPoints) { mutableStateOf<Int?>(null) }
    val focused = selectedIndex?.let { historyPoints.getOrNull(it) } ?: historyPoints.lastOrNull()

    PremiumCard(modifier = modifier.fillMaxWidth().testTag("net_worth_chart_card"), corner = 26.dp) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Trajectory", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (historyPoints.size >= 2) "Touch the chart to read any point" else "Recorded as your balances change",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            AppleSegmentedControl(
                options = ranges.map { it.label },
                selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                onSelect = { onRangeSelected(ranges[it]) }
            )
            Spacer(Modifier.height(18.dp))

            if (historyPoints.size >= 2 && focused != null) {
                Text(
                    text = focused.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CurrencyFormatter.format(focused.netWorth, currency),
                    style = financialAmountStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                    color = if (focused.netWorth >= 0) MaterialTheme.colorScheme.onSurface else ExpenseRed
                )
                Spacer(Modifier.height(8.dp))
                PremiumAreaChart(
                    values = historyPoints.map { it.netWorth },
                    selectedIndex = selectedIndex,
                    onSelect = { selectedIndex = it },
                    lineColor = MaterialTheme.colorScheme.primary,
                    referenceValue = if (historyPoints.any { it.netWorth < 0 }) 0.0 else null
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val labels = listOf(
                        historyPoints.first().label,
                        historyPoints[historyPoints.size / 2].label,
                        historyPoints.last().label
                    )
                    labels.forEach {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                EmptyState(
                    title = "No history yet",
                    subtitle = "Take a snapshot now, and again later, to see your net worth move.",
                    icon = Icons.Default.ShowChart
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Ratio
// -----------------------------------------------------------------------------

@Composable
fun AssetLiabilityRatioCard(summary: NetWorthSummary, modifier: Modifier = Modifier) {
    val total = summary.totalAssets + summary.totalLiabilities
    val assetShare = if (total > 0) (summary.totalAssets / total).toFloat().coerceIn(0f, 1f) else 0f
    val barShape = RoundedCornerShape(50)

    PremiumCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Assets vs debt",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (total > 0) {
                    Text(
                        text = String.format(Locale.getDefault(), "%.0f%% assets", assetShare * 100),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(barShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (total > 0) {
                    if (assetShare > 0f) {
                        Box(Modifier.weight(assetShare).fillMaxSize().background(IncomeGreen))
                    }
                    if (assetShare < 1f) {
                        Box(Modifier.weight(1f - assetShare).fillMaxSize().background(ExpenseRed))
                    }
                }
            }
        }
    }
}
