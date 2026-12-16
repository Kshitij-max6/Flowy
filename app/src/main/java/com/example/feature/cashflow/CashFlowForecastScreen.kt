package com.example.feature.cashflow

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
import com.example.core.ui.AppleSegmentedControl
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumAreaChart
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.CashFlowForecast
import com.example.domain.model.ForecastEvent
import com.example.domain.model.ForecastPeriod
import com.example.domain.model.TransactionType
import com.example.domain.model.label
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.heroBalanceStyle

// =============================================================================
// CASH FLOW (premium redesign)
//   * period control, a hero with the projected balance, a smooth area chart of the
//     running balance, a safe-to-spend line, then the dated inflows and outflows
// The forecast itself (events, running balances) is unchanged: this file only presents it.
// =============================================================================

@Composable
fun CashFlowForecastScreen(
    viewModel: CashFlowViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToRecurring: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val forecast = uiState.forecast
    val periods = ForecastPeriod.values().toList()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("cash_flow_screen")
    ) {
        PremiumTopBar(onBack = onNavigateBack, backTag = "cash_flow_back_button")

        if (forecast == null) {
            PremiumTitle(title = "Cash flow", subtitle = "Where your balance is heading")
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item { PremiumTitle(title = "Cash flow", subtitle = "Where your balance is heading") }

                item {
                    AppleSegmentedControl(
                        options = periods.map { it.label },
                        selectedIndex = periods.indexOf(uiState.selectedPeriod).coerceAtLeast(0),
                        onSelect = { viewModel.onPeriodSelected(periods[it]) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                item {
                    ForecastHeroCard(
                        forecast = forecast,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .premiumEntrance(0)
                    )
                }

                if (forecast.timelineEvents.isNotEmpty()) {
                    item {
                        ForecastTrajectoryCard(
                            forecast = forecast,
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .premiumEntrance(1)
                        )
                    }
                }

                item {
                    SafeSpendingCard(
                        forecast = forecast,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .premiumEntrance(2)
                    )
                }

                if (forecast.timelineEvents.isEmpty()) {
                    item {
                        PremiumCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            EmptyState(
                                title = "Nothing scheduled",
                                subtitle = "No recurring transactions fall in this window.",
                                icon = Icons.Default.Event
                            )
                            PremiumButton(
                                text = "Add recurring transaction",
                                onClick = onNavigateToRecurring,
                                style = PremiumButtonStyle.Tinted,
                                leadingIcon = Icons.Default.Add,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                            )
                        }
                    }
                } else {
                    item {
                        PremiumGroup(
                            header = "Inflows & outflows  ·  ${forecast.timelineEvents.size} " +
                                if (forecast.timelineEvents.size == 1) "event" else "events",
                            topSpace = 8.dp,
                            modifier = Modifier.premiumEntrance(3)
                        ) {
                            val events = forecast.timelineEvents
                            events.forEachIndexed { index, event ->
                                ForecastEventRow(
                                    event = event,
                                    currency = forecast.currency,
                                    showDivider = index < events.lastIndex
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Hero
// -----------------------------------------------------------------------------

@Composable
fun ForecastHeroCard(forecast: CashFlowForecast, modifier: Modifier = Modifier) {
    val net = forecast.netCashFlow
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("forecast_hero_card"), corner = 26.dp) {
        Column(Modifier.fillMaxWidth().padding(22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Projected balance  ·  ${forecast.periodLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    text = (if (net >= 0) "+" else "-") + CurrencyFormatter.format(kotlin.math.abs(net), forecast.currency),
                    color = if (net >= 0) IncomeGreen else ExpenseRed
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = CurrencyFormatter.format(forecast.projectedBalance, forecast.currency),
                style = heroBalanceStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
                color = if (forecast.projectedBalance >= 0) MaterialTheme.colorScheme.onSurface else ExpenseRed
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "from ${CurrencyFormatter.format(forecast.currentBalance, forecast.currency)} today",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowFigure("Expected in", forecast.expectedIncome, forecast.currency, IncomeGreen, Modifier.weight(1f))
                FlowFigure("Expected out", forecast.expectedExpenses, forecast.currency, ExpenseRed, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FlowFigure(label: String, amount: Double, currency: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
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
fun ForecastTrajectoryCard(forecast: CashFlowForecast, modifier: Modifier = Modifier) {
    val events = forecast.timelineEvents
    // The curve starts from today's balance, then follows each scheduled event in date order.
    val values = remember(forecast) { listOf(forecast.currentBalance) + events.map { it.runningBalance } }
    var selected by remember(forecast) { mutableStateOf<Int?>(null) }
    val sel = selected
    val lineColor = if (forecast.projectedBalance >= 0) MaterialTheme.colorScheme.primary else ExpenseRed

    PremiumCard(modifier = modifier.fillMaxWidth().testTag("forecast_trajectory_card"), corner = 26.dp) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Balance curve", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            val caption = when {
                sel == null -> "Touch the chart to read any point"
                sel == 0 -> "Today"
                else -> events.getOrNull(sel - 1)?.let { "${it.dateFormatted}  ·  ${it.title}" } ?: ""
            }
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            Text(
                text = CurrencyFormatter.format(sel?.let { values.getOrNull(it) } ?: forecast.projectedBalance, forecast.currency),
                style = financialAmountStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            PremiumAreaChart(
                values = values,
                selectedIndex = sel,
                onSelect = { selected = it },
                lineColor = lineColor,
                referenceValue = if (values.any { it < 0 }) 0.0 else null,
                showDots = values.size <= 12
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Safe spending
// -----------------------------------------------------------------------------

@Composable
fun SafeSpendingCard(forecast: CashFlowForecast, modifier: Modifier = Modifier) {
    val days = forecast.periodDays.coerceAtLeast(1)
    val safeDailySpend = (forecast.projectedBalance / days).coerceAtLeast(0.0)
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("safe_spending_card")) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            AccentTile(icon = Icons.Default.Shield, size = 42.dp, corner = 13.dp, iconSize = 22.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Safe to spend",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Up to ${CurrencyFormatter.format(safeDailySpend, forecast.currency)} a day keeps you out of overdraft over the ${forecast.periodLabel.lowercase()}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Events
// -----------------------------------------------------------------------------

@Composable
fun ForecastEventRow(event: ForecastEvent, currency: String, showDivider: Boolean) {
    val income = event.type == TransactionType.INCOME
    val tint = if (income) IncomeGreen else ExpenseRed
    PremiumRow(
        title = event.title,
        subtitle = "${event.dateFormatted}  ·  ${event.categoryName}  ·  ${event.accountName}",
        icon = CategoryIconHelper.getIconByName(event.categoryIcon),
        accent = tint,
        showDivider = showDivider,
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (income) "+" else "-") + CurrencyFormatter.format(event.amount, currency),
                    style = financialAmountStyle(fontSize = 16.sp),
                    color = tint
                )
                Text(
                    text = "Bal ${CurrencyFormatter.format(event.runningBalance, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
