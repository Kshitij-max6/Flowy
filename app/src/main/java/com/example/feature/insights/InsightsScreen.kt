package com.example.feature.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
import com.example.core.ui.AppleSegmentedControl
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.InsightType
import com.example.domain.model.PeriodSpendingMetrics
import com.example.domain.model.SpendingInsight
import com.example.domain.model.TimeFilter
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferCyan
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.financialAmountStyle
import kotlin.math.abs

// =============================================================================
// SMART INSIGHTS (premium redesign)
//   * segmented time filter, a story entry card, two period comparisons, the top spend area,
//     then every insight as one calm row. All figures are computed on the phone from the user's
//     own transactions; this file only presents them.
// =============================================================================

private val filters = listOf(
    TimeFilter.THIS_WEEK to "Week",
    TimeFilter.THIS_MONTH to "Month",
    TimeFilter.LAST_MONTH to "Last month",
    TimeFilter.ALL_TIME to "All time"
)

@Composable
fun InsightsScreen(
    viewModel: InsightsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val story = uiState.storyData

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("insights_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item { PremiumTopBar(onBack = onNavigateBack, backTag = "insights_back_button") }
        item { PremiumTitle(title = "Smart insights", subtitle = "Worked out on your phone, from your own data") }

        item {
            AppleSegmentedControl(
                options = filters.map { it.second },
                selectedIndex = filters.indexOfFirst { it.first == uiState.timeFilter }.coerceAtLeast(0),
                onSelect = { viewModel.onTimeFilterChanged(filters[it].first) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // ---- Story entry ---------------------------------------------------------------------
        if (story != null && story.totalTransactionsCount > 0) {
            item {
                PremiumCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .premiumEntrance(0)
                        .testTag("open_monthly_story_banner"),
                    corner = 24.dp,
                    onClick = { viewModel.setShowStoryDialog(true) }
                ) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        AccentTile(icon = Icons.Default.AutoAwesome, size = 46.dp, corner = 15.dp, iconSize = 24.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${story.monthName} story",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Five short slides on your month",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusChip(text = "Play", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // ---- Period comparisons -------------------------------------------------------------
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(IntrinsicSize.Max)
                    .premiumEntrance(1),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ComparisonMetricCard(
                    title = "This week",
                    subtitle = "vs last week",
                    metrics = uiState.comparison.weekMetrics,
                    currencySymbol = uiState.defaultCurrency,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                ComparisonMetricCard(
                    title = "This month",
                    subtitle = "vs last month",
                    metrics = uiState.comparison.monthMetrics,
                    currencySymbol = uiState.defaultCurrency,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // ---- Top spend area -----------------------------------------------------------------
        val topCategory = uiState.comparison.topSpendingCategoryThisMonth
        if (topCategory != null) {
            item {
                PremiumGroup(topSpace = 16.dp, modifier = Modifier.premiumEntrance(2)) {
                    PremiumRow(
                        title = topCategory,
                        subtitle = "Biggest spend area this month",
                        icon = Icons.Default.PieChart,
                        showDivider = false,
                        modifier = Modifier.testTag("top_category_card"),
                        trailing = {
                            StatusChip(
                                text = "${uiState.comparison.topCategoryPercentage}% of spend",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }
            }
        }

        // ---- Insights -----------------------------------------------------------------------
        item {
            PremiumGroup(
                header = "Insights  ·  ${uiState.insights.size}",
                modifier = Modifier.premiumEntrance(3)
            ) {
                if (uiState.insights.isEmpty()) {
                    EmptyState(
                        title = "Not enough data yet",
                        subtitle = "Record a few transactions and insights will appear here.",
                        icon = Icons.Default.Insights
                    )
                } else {
                    uiState.insights.forEachIndexed { index, insight ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 62.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.5.dp
                            )
                        }
                        SpendingInsightCard(insight = insight)
                    }
                }
            }
        }
    }

    if (uiState.showStoryDialog && story != null) {
        MonthlySpendingStoryDialog(
            storyData = story,
            currency = uiState.defaultCurrency,
            onDismiss = { viewModel.setShowStoryDialog(false) }
        )
    }
}

@Composable
fun ComparisonMetricCard(
    title: String,
    subtitle: String,
    metrics: PeriodSpendingMetrics,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    PremiumCard(modifier = modifier.testTag("metric_card_${title.lowercase().replace(" ", "_")}")) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text(
                text = CurrencyFormatter.format(metrics.currentPeriodExpense, currencySymbol),
                style = financialAmountStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(Modifier.height(8.dp))
            if (metrics.hasEnoughData && metrics.previousPeriodExpense > 0) {
                val lower = metrics.percentageChange < 0
                StatusChip(
                    text = "${abs(metrics.percentageChange.toInt())}% ${if (lower) "lower" else "higher"}",
                    color = if (lower) IncomeGreen else ExpenseRed,
                    icon = if (lower) Icons.AutoMirrored.Filled.TrendingDown else Icons.AutoMirrored.Filled.TrendingUp
                )
            } else {
                Text(
                    text = "Building a baseline",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun insightIcon(name: String, fallback: ImageVector): ImageVector = when (name) {
    "PieChart" -> Icons.Default.PieChart
    "AccountBalanceWallet" -> Icons.Default.AccountBalanceWallet
    "Savings" -> Icons.Default.Savings
    "CalendarMonth" -> Icons.Default.CalendarMonth
    "TrendingDown" -> Icons.AutoMirrored.Filled.TrendingDown
    "TrendingUp" -> Icons.AutoMirrored.Filled.TrendingUp
    else -> fallback
}

/** One insight: status-coloured tile, title, and the full explanation (not truncated). */
@Composable
fun SpendingInsightCard(insight: SpendingInsight, modifier: Modifier = Modifier) {
    val (fallbackIcon, tint) = when (insight.type) {
        InsightType.POSITIVE -> Icons.AutoMirrored.Filled.TrendingDown to IncomeGreen
        InsightType.WARNING -> Icons.Default.Warning to WarningAmber
        InsightType.INFO -> Icons.Default.Insights to MaterialTheme.colorScheme.primary
        InsightType.TREND -> Icons.AutoMirrored.Filled.TrendingUp to TransferCyan
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("insight_card_${insight.title.hashCode()}"),
        verticalAlignment = Alignment.Top
    ) {
        AccentTile(icon = insightIcon(insight.iconName, fallbackIcon), accent = tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = insight.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = insight.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
