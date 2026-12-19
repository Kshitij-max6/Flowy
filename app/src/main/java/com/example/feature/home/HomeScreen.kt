package com.example.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AppleIconButton
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumMenuItem
import com.example.core.ui.PremiumOverflowMenu
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.RecurringDetail
import com.example.feature.transactions.TransactionRowsCard
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.heroBalanceStyle
import com.example.ui.theme.pressable
import com.example.ui.theme.revealOnAppear
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

// =============================================================================
// HOME (premium redesign, approved preview): quiet and minimal
//   * greeting and name, with Search, Privacy and a menu (Customize Home, Settings)
//   * a thin spending ring that turns green, amber, then red as today's spend nears the budget
//   * Recent and Upcoming as rounded groups; the daily insight as one quiet card
//   * the Accounts section has been removed from Home (accounts live on their own screen)
// Section order and visibility still follow Customize Home. Data and navigation are unchanged.
// =============================================================================

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToTransactions: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToRecurring: () -> Unit,
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onNavigateToAccounts: () -> Unit = {},
    onNavigateToCustomizeHome: () -> Unit = {},
    onTransactionClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    remember(context) { HomeRingPrefs.load(context) }
    val ringSize = HomeRingPrefs.sizeDp.dp

    // The entrance plays once per session; scrolling back never replays it.
    var introDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(900)
        introDone = true
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 112.dp)
    ) {
        // 1. Greeting + toolbar
        item(key = "header_greeting") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 22.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
                    .revealOnAppear(0, enabled = !introDone),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.greeting,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = uiState.userName,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("user_name_greeting")
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppleIconButton(
                        icon = Icons.Default.Search,
                        contentDescription = "Global Search",
                        onClick = onNavigateToSearch,
                        filled = false,
                        modifier = Modifier.testTag("home_search_button")
                    )
                    AppleIconButton(
                        icon = if (uiState.hideAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle Privacy",
                        onClick = { viewModel.togglePrivacyMode() },
                        active = uiState.hideAmounts,
                        filled = false,
                        modifier = Modifier.testTag("home_privacy_toggle_button")
                    )
                    PremiumOverflowMenu(
                        contentDescription = "More",
                        modifier = Modifier.testTag("home_more_button")
                    ) { dismiss ->
                        PremiumMenuItem(
                            text = "Customize Home",
                            icon = Icons.Default.Tune,
                            onClick = { dismiss(); onNavigateToCustomizeHome() },
                            modifier = Modifier.testTag("home_customize_button")
                        )
                        PremiumMenuItem(
                            text = "Settings",
                            icon = Icons.Outlined.Settings,
                            onClick = { dismiss(); onNavigateToSettings() },
                            modifier = Modifier.testTag("home_settings_button")
                        )
                    }
                }
            }
        }

        // Dynamic section dispatcher (order and visibility are user-controlled)
        uiState.sectionsOrder.forEach { sectionId ->
            if (!uiState.hiddenSections.contains(sectionId)) {
                when (sectionId) {
                    "spending" -> {
                        item(key = "section_spending") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 4.dp)
                                    .revealOnAppear(1, enabled = !introDone),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HomeSpendingRing(
                                    spent = uiState.todaySpending,
                                    budget = uiState.dailyBudget,
                                    currency = uiState.defaultCurrency,
                                    ringSize = ringSize,
                                    onClick = onNavigateToBudgets
                                )
                                Spacer(Modifier.height(10.dp))
                                val fraction = if (uiState.dailyBudget > 0) uiState.todaySpending / uiState.dailyBudget else 0.0
                                Text(
                                    text = if (uiState.dailyBudget > 0) {
                                        String.format(Locale.getDefault(), "%.0f%%", fraction * 100) +
                                            " of ${CurrencyFormatter.format(uiState.dailyBudget, uiState.defaultCurrency)} daily budget"
                                    } else {
                                        "Set a daily budget"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .pressable(pressedScale = 0.97f, role = Role.Button, onClick = onNavigateToBudgets)
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                        .testTag("daily_budget_context")
                                )
                            }
                        }
                    }

                    "recent" -> {
                        item(key = "section_recent_header") {
                            HomeSectionLabel(
                                title = "Recent",
                                actionTitle = if (uiState.recentTransactions.isNotEmpty()) "See all" else null,
                                onAction = onNavigateToTransactions
                            )
                        }
                        if (uiState.recentTransactions.isEmpty()) {
                            item(key = "empty_recent_tx") {
                                EmptyState(
                                    title = "No transactions yet",
                                    subtitle = "Tap + to record your first one.",
                                    icon = Icons.Outlined.ReceiptLong
                                )
                            }
                        } else {
                            item(key = "section_recent_card") {
                                TransactionRowsCard(
                                    items = uiState.recentTransactions,
                                    currency = uiState.defaultCurrency,
                                    onClick = { onTransactionClick(it.transaction.id) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }

                    "upcoming" -> {
                        if (uiState.upcomingRecurring.isNotEmpty()) {
                            item(key = "header_upcoming_section") {
                                HomeSectionLabel(
                                    title = "Upcoming",
                                    actionTitle = "View all",
                                    onAction = onNavigateToRecurring
                                )
                            }
                            item(key = "section_upcoming_card") {
                                UpcomingCard(
                                    items = uiState.upcomingRecurring,
                                    currency = uiState.defaultCurrency,
                                    onClick = onNavigateToRecurring,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }

                    "account_cards" -> {
                        if (uiState.accounts.isNotEmpty()) {
                            item(key = "header_accounts_section") {
                                HomeSectionLabel(
                                    title = "Accounts",
                                    actionTitle = "Manage",
                                    onAction = onNavigateToAccounts
                                )
                            }
                            item(key = "section_accounts_row") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    uiState.accounts.forEach { account ->
                                        AccountMiniCard(
                                            name = account.name,
                                            balance = CurrencyFormatter.format(account.balance, uiState.defaultCurrency),
                                            onClick = onNavigateToAccounts,
                                            modifier = Modifier.testTag("home_account_${account.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "insight" -> {
                        uiState.dailyInsight?.let { insight ->
                            item(key = "section_insight") {
                                Column {
                                    HomeSectionLabel(title = "Insight")
                                    InsightCard(
                                        title = insight.title,
                                        description = insight.description,
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp)
                                            .testTag("home_daily_insight_card")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Spending ring
// -----------------------------------------------------------------------------

/**
 * Thin ring for today's spend against the daily budget.
 * Green below 50% of the budget, amber from 50% to 85%, red above 85% (and when over budget).
 * The arc ends in a small white dot. Motion is skipped when reduced motion is on.
 */
@Composable
private fun HomeSpendingRing(
    spent: Double,
    budget: Double,
    currency: String,
    ringSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalReduceMotion.current
    // Stroke and the centre figure follow the chosen size (at the default 224dp: 14dp stroke).
    val strokeDp = (ringSize.value * 0.0625f).coerceIn(8f, 18f)
    val amountSp = (ringSize.value * 0.15f).coerceIn(22f, 42f)
    val fraction = if (budget > 0) (spent / budget).coerceAtLeast(0.0) else 0.0
    val target = fraction.coerceAtMost(1.0).toFloat()
    val ringColor by animateColorAsState(
        targetValue = when {
            budget <= 0 -> scheme.primary
            fraction >= 0.85 -> ExpenseRed
            fraction >= 0.5 -> WarningAmber
            else -> IncomeGreen
        },
        animationSpec = tween(if (reduce) 0 else 500),
        label = "ringColor"
    )
    val sweep = remember { Animatable(if (reduce) target else 0f) }
    LaunchedEffect(target, reduce) {
        if (reduce) sweep.snapTo(target) else sweep.animateTo(target, tween(900))
    }
    val track = scheme.surfaceVariant

    Box(
        modifier = modifier
            .size(ringSize)
            .clip(CircleShape)
            .pressable(pressedScale = 0.98f, role = Role.Button, onClick = onClick)
            .testTag("home_spending_ring"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeDp.dp.toPx()
            val inset = stroke / 2f + 3.dp.toPx()
            val diameter = size.minDimension - inset * 2
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            if (sweep.value > 0.004f) {
                val sweepAngle = 360f * sweep.value
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                // Small white dot at the end of the arc
                val radius = diameter / 2f
                val angle = Math.toRadians((-90f + sweepAngle).toDouble())
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = Color.White,
                    radius = (strokeDp * 0.3f).coerceAtLeast(2.6f).dp.toPx(),
                    center = Offset(
                        center.x + (radius * cos(angle)).toFloat(),
                        center.y + (radius * sin(angle)).toFloat()
                    )
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Spent today",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = CurrencyFormatter.format(spent, currency),
                style = heroBalanceStyle(fontSize = amountSp.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp),
                color = scheme.onSurface,
                maxLines = 1
            )
            Text(
                text = when {
                    budget <= 0 -> "No budget set"
                    spent > budget -> "Over by ${CurrencyFormatter.format(spent - budget, currency)}"
                    else -> "${CurrencyFormatter.format(budget - spent, currency)} left"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (budget <= 0) scheme.onSurfaceVariant else ringColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Sections
// -----------------------------------------------------------------------------

/** Muted section label with an optional accent action on the right. */
@Composable
private fun HomeSectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    actionTitle: String? = null,
    onAction: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .padding(start = 24.dp, end = 12.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (actionTitle != null) {
            Text(
                text = actionTitle,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .pressable(pressedScale = 1f, pressedAlpha = 0.5f, role = Role.Button, onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("section_action_${title.lowercase().replace(" ", "_")}")
            )
        }
    }
    Spacer(Modifier.height(6.dp))
}

/** Upcoming bills in one rounded group: date stack, name, relative date, amount. */
@Composable
private fun UpcomingCard(
    items: List<RecurringDetail>,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surface)
            .androidBorder(shape)
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 59.dp),
                    thickness = 0.5.dp,
                    color = scheme.outlineVariant
                )
            }
            val rec = item.recurring
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(pressedScale = 0.99f, pressedAlpha = 0.75f, role = Role.Button, onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .testTag("upcoming_payment_card_${rec.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.width(31.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = SimpleDateFormat("d", Locale.getDefault()).format(Date(rec.nextExecutionDate)),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface
                    )
                    Text(
                        text = SimpleDateFormat("MMM", Locale.getDefault()).format(Date(rec.nextExecutionDate)).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 0.4.sp),
                        color = scheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = rec.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.category?.name ?: item.account?.name ?: "Recurring"} \u00B7 ${DateUtils.formatRelativeDate(rec.nextExecutionDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = CurrencyFormatter.format(rec.amount, currency),
                    style = financialAmountStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

/** Small account card: name with a dot, and the balance. */
@Composable
private fun AccountMiniCard(
    name: String,
    balance: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .width(136.dp)
            .clip(shape)
            .background(scheme.surface)
            .androidBorder(shape)
            .pressable(pressedScale = 0.98f, role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(scheme.primary))
            Spacer(Modifier.width(6.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = balance,
            style = financialAmountStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            color = scheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun InsightCard(title: String, description: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surface)
            .androidBorder(shape)
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(31.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lightbulb,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = scheme.onSurfaceVariant
            )
        }
    }
}

/** Hairline border used by the grouped cards on this screen. */
private fun Modifier.androidBorder(shape: androidx.compose.ui.graphics.Shape): Modifier = composed {
    this.border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), shape)
}
