package com.example.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumPillButton
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.premiumEntrance
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.CalendarDaySummary
import com.example.domain.model.SpendingIntensity
import com.example.domain.model.TransactionDetail
import com.example.domain.model.TransactionType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// =============================================================================
// FINANCIAL CALENDAR: premium redesign
//   * each day is shaded by how much was spent; dots mark income and renewals
//   * month totals under the grid; the selected day gets its own breakdown card
//   * month navigation, "Today" and day selection are the same ViewModel actions
// =============================================================================

private val DaysOfWeek = listOf("S", "M", "T", "W", "T", "F", "S")

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currency = uiState.defaultCurrency
    val selected = uiState.dayDataMap[uiState.selectedDayOfMonth]
    val today = Calendar.getInstance()
    val isCurrentMonth = today.get(Calendar.YEAR) == uiState.selectedYear && today.get(Calendar.MONTH) == uiState.selectedMonth

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            PremiumTopBar(
                onBack = onNavigateBack,
                action = {
                    PremiumPillButton(
                        text = "Today",
                        icon = Icons.Default.CalendarToday,
                        filled = false,
                        onClick = { viewModel.onTodayClicked() },
                        modifier = Modifier.testTag("calendar_today_button")
                    )
                }
            )
        }
        item { PremiumTitle(title = "Financial Calendar", subtitle = "See every day's money at a glance") }

        // ---- Month card -------------------------------------------------------------------
        item {
            PremiumCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).premiumEntrance(0),
                corner = 26.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonthArrow(left = true, onClick = { viewModel.onPreviousMonth() })
                        Text(
                            text = uiState.monthTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        MonthArrow(left = false, onClick = { viewModel.onNextMonth() })
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        DaysOfWeek.forEach { d ->
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    val totalCells = uiState.firstDayOfWeekOffset + uiState.daysInMonth
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (row in 0 until rows) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                for (col in 0 until 7) {
                                    val dayNumber = row * 7 + col - uiState.firstDayOfWeekOffset + 1
                                    if (dayNumber in 1..uiState.daysInMonth) {
                                        DayCell(
                                            day = dayNumber,
                                            summary = uiState.dayDataMap[dayNumber],
                                            isSelected = dayNumber == uiState.selectedDayOfMonth,
                                            isToday = isCurrentMonth && dayNumber == today.get(Calendar.DAY_OF_MONTH),
                                            onClick = { viewModel.onDaySelected(dayNumber) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(SpendingIntensity.NONE, SpendingIntensity.LOW, SpendingIntensity.MEDIUM, SpendingIntensity.HIGH).forEach {
                            val fill = intensityFill(it, MaterialTheme.colorScheme.primary)
                            Box(
                                modifier = Modifier
                                    .padding(start = 5.dp)
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (fill == Color.Transparent) MaterialTheme.colorScheme.surfaceVariant else fill)
                            )
                        }
                        Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
                    }

                    // Month totals.
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile("Income", CurrencyFormatter.format(uiState.totalMonthIncome, currency), IncomeGreen, Modifier.weight(1f))
                        StatTile("Expenses", CurrencyFormatter.format(uiState.totalMonthExpense, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        StatTile(
                            "Net Cashflow",
                            CurrencyFormatter.format(uiState.netMonthCashFlow, currency),
                            if (uiState.netMonthCashFlow >= 0) IncomeGreen else ExpenseRed,
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // ---- Selected day -------------------------------------------------------------------
        item {
            val dayTitle = remember(uiState.selectedYear, uiState.selectedMonth, uiState.selectedDayOfMonth) {
                val cal = Calendar.getInstance().apply { set(uiState.selectedYear, uiState.selectedMonth, uiState.selectedDayOfMonth) }
                SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(cal.time)
            }
            Text(
                text = dayTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 24.dp, end = 20.dp, top = 24.dp)
            )
        }

        if (selected != null && (selected.transactions.isNotEmpty() || selected.upcomingRecurring.isNotEmpty())) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DayStat("Income", CurrencyFormatter.format(selected.totalIncome, currency), IncomeGreen, Modifier.weight(1f))
                    DayStat("Expenses", CurrencyFormatter.format(selected.totalExpense, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    DayStat(
                        "Net Cashflow",
                        CurrencyFormatter.format(selected.netCashFlow, currency),
                        if (selected.netCashFlow >= 0) IncomeGreen else ExpenseRed,
                        Modifier.weight(1f)
                    )
                }
            }
            if (selected.upcomingRecurring.isNotEmpty()) {
                item {
                    PremiumGroup(header = "Scheduled Renewal", topSpace = 6.dp) {
                        selected.upcomingRecurring.forEachIndexed { index, rec ->
                            PremiumRow(
                                title = "${rec.recurring.name} (Due Subscription)",
                                icon = Icons.Default.Repeat,
                                accent = WarningAmber,
                                showDivider = index < selected.upcomingRecurring.lastIndex,
                                trailing = {
                                    Text(
                                        text = CurrencyFormatter.format(rec.recurring.amount, currency),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).asAmount(),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            )
                        }
                    }
                }
            }
            if (selected.transactions.isNotEmpty()) {
                item {
                    PremiumGroup(header = "Transactions", topSpace = 18.dp) {
                        selected.transactions.forEachIndexed { index, detail ->
                            TransactionRow(
                                detail = detail,
                                currency = currency,
                                showDivider = index < selected.transactions.lastIndex
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "No spending or income recorded on this day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 28.dp)
                )
            }
        }
    }
}

/** Accent fill that deepens with spending intensity. */
private fun intensityFill(intensity: SpendingIntensity, accent: Color): Color = when (intensity) {
    SpendingIntensity.NONE -> Color.Transparent
    SpendingIntensity.LOW -> accent.copy(alpha = 0.12f)
    SpendingIntensity.MEDIUM -> accent.copy(alpha = 0.26f)
    SpendingIntensity.HIGH -> accent.copy(alpha = 0.44f)
}

@Composable
private fun MonthArrow(left: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pressable(pressedScale = 0.92f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (left) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
            contentDescription = if (left) "Previous month" else "Next month",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DayCell(
    day: Int,
    summary: CalendarDaySummary?,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val fill = intensityFill(summary?.intensity ?: SpendingIntensity.NONE, scheme.primary)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(if (fill == Color.Transparent) scheme.surfaceVariant.copy(alpha = 0.4f) else fill)
            .border(2.dp, if (isSelected) scheme.primary else Color.Transparent, shape)
            .pressable(pressedScale = 0.94f, onClick = onClick)
            .testTag("calendar_day_$day"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal),
            color = if (isToday) scheme.primary else scheme.onSurface
        )
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (summary?.hasIncome == true) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(IncomeGreen))
            }
            if (summary?.hasRecurring == true) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(scheme.onSurfaceVariant))
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).asAmount(), color = valueColor, maxLines = 1)
    }
}

@Composable
private fun DayStat(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    PremiumCard(modifier = modifier, corner = 18.dp) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).asAmount(), color = valueColor, maxLines = 1)
        }
    }
}

@Composable
private fun TransactionRow(detail: TransactionDetail, currency: String, showDivider: Boolean) {
    val tx = detail.transaction
    val isExpense = tx.type == TransactionType.EXPENSE
    PremiumRow(
        title = tx.note.ifBlank { detail.category?.name ?: "Transaction" },
        subtitle = "${detail.sourceAccount?.name ?: "Account"} • ${DateUtils.formatTime(tx.dateTime)}",
        icon = CategoryIconHelper.getIconByName(detail.category?.iconName),
        showDivider = showDivider,
        trailing = {
            Text(
                text = "${if (isExpense) "-" else "+"}${CurrencyFormatter.format(tx.amount, currency)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).asAmount(),
                color = if (isExpense) MaterialTheme.colorScheme.onSurface else IncomeGreen
            )
        }
    )
}
