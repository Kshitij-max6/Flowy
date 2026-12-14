package com.example.feature.goals

import android.app.DatePickerDialog
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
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
import com.example.core.ui.PremiumSwitch
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.SelectChip
import com.example.core.ui.SheetHeader
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.GoalContribution
import com.example.domain.model.GoalDetail
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable
import java.util.Calendar

// =============================================================================
// FINANCIAL GOALS: premium redesign
//   * total-saved hero, a progress ring per goal, a "Reached" badge when complete
//   * Add Funds / New goal / History are bottom sheets; the ViewModel is unchanged
// =============================================================================

private val GoalIcons: List<Pair<String, ImageVector>> = listOf(
    "LaptopMac" to Icons.Default.LaptopMac,
    "Shield" to Icons.Default.Shield,
    "Flight" to Icons.Default.Flight,
    "Home" to Icons.Default.Home,
    "DirectionsCar" to Icons.Default.DirectionsCar,
    "School" to Icons.Default.School,
    "CardGiftcard" to Icons.Default.CardGiftcard,
    "Savings" to Icons.Default.Savings
)

private fun goalIcon(name: String): ImageVector = GoalIcons.firstOrNull { it.first == name }?.second ?: Icons.Default.Savings

@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel,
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
            .testTag("goals_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            PremiumTopBar(
                onBack = onNavigateBack,
                action = {
                    PremiumPillButton(
                        text = "New",
                        onClick = { viewModel.openAddGoalDialog() },
                        modifier = Modifier.testTag("add_goal_fab")
                    )
                }
            )
        }
        item { PremiumTitle(title = "Financial Goals", subtitle = "Small steps, big things") }

        item {
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .premiumEntrance(0)
                    .testTag("goals_overview_card"),
                corner = 26.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                    Text(
                        text = "Total savings allocated",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = CurrencyFormatter.format(uiState.totalSaved, uiState.defaultCurrency),
                        style = MaterialTheme.typography.displaySmall.asAmount(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    StatusChip(
                        text = "${uiState.goals.count { it.isCompleted }} / ${uiState.goals.size} Reached",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item { Spacer(Modifier.height(18.dp)) }

        if (uiState.goals.isEmpty()) {
            item {
                EmptyState(
                    title = "No Goals Yet",
                    subtitle = "Create savings targets for emergency funds, devices, travel, or education.",
                    icon = Icons.Default.Savings
                )
            }
        } else {
            items(items = uiState.goals, key = { it.goal.id }) { detail ->
                GoalCard(
                    detail = detail,
                    currency = uiState.defaultCurrency,
                    onAddMoney = { viewModel.openAddContributionDialog(detail) },
                    onViewDetail = { viewModel.openGoalDetail(detail) },
                    onEdit = { viewModel.openEditGoalDialog(detail) },
                    onDelete = { viewModel.promptDelete(detail) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
    }

    // ---- New / edit goal ------------------------------------------------------------------
    if (uiState.showAddEditDialog) {
        PremiumSheet(onDismiss = { viewModel.dismissAddEditDialog() }) {
            SheetHeader(
                title = if (uiState.editingGoal != null) "Edit Goal" else "New Goal",
                subtitle = "Give your savings a name, a target and a date."
            )
            PremiumField(
                label = "Goal Title",
                value = uiState.nameInput,
                onValueChange = { viewModel.onNameChanged(it) },
                placeholder = "e.g. Emergency fund",
                modifier = Modifier.testTag("goal_name_input")
            )
            Spacer(Modifier.height(12.dp))
            PremiumField(
                label = "Target Amount (${uiState.defaultCurrency})",
                value = uiState.targetAmountInput,
                onValueChange = { viewModel.onTargetAmountChanged(it) },
                placeholder = "e.g. 100000",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.defaultCurrency,
                large = true,
                modifier = Modifier.testTag("goal_target_amount_input")
            )
            if (uiState.editingGoal == null) {
                Spacer(Modifier.height(12.dp))
                PremiumField(
                    label = "Initial Saved Amount (${uiState.defaultCurrency})",
                    value = uiState.initialAmountInput,
                    onValueChange = { viewModel.onInitialAmountChanged(it) },
                    placeholder = "0.00 (Optional)",
                    keyboardType = KeyboardType.Decimal
                )
            }
            Text(
                text = "Choose Icon",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GoalIcons.forEach { (name, icon) ->
                    val selected = uiState.selectedIconName == name
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(shape)
                            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.background)
                            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, shape)
                            .pressable(pressedScale = 0.94f, onClick = { viewModel.onIconSelected(name) }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = name,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .pressable(pressedScale = 0.99f, onClick = {
                        val cal = Calendar.getInstance().apply { uiState.selectedTargetDate?.let { timeInMillis = it } }
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val newTarget = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                }.timeInMillis
                                viewModel.onTargetDateChanged(newTarget)
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    })
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = uiState.selectedTargetDate?.let { "Target: ${DateUtils.formatDate(it)}" } ?: "Select Target Date (Optional)",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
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
                text = "Save Goal",
                onClick = { viewModel.saveGoal() },
                modifier = Modifier.testTag("save_goal_button")
            )
            PremiumButton(text = "Cancel", onClick = { viewModel.dismissAddEditDialog() }, style = PremiumButtonStyle.Plain)
        }
    }

    // ---- Add funds --------------------------------------------------------------------------
    val contributionGoal = uiState.contributionGoal
    if (uiState.showContributionDialog && contributionGoal != null) {
        PremiumSheet(onDismiss = { viewModel.dismissContributionDialog() }) {
            SheetHeader(
                title = "Add Funds",
                subtitle = "${contributionGoal.goal.name} · ${CurrencyFormatter.format(contributionGoal.goal.currentAmount, uiState.defaultCurrency)} of ${CurrencyFormatter.format(contributionGoal.goal.targetAmount, uiState.defaultCurrency)}"
            )
            PremiumField(
                label = "Contribution Amount (${uiState.defaultCurrency})",
                value = uiState.contributionAmountInput,
                onValueChange = { viewModel.onContributionAmountChanged(it) },
                placeholder = "e.g. 5000",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.defaultCurrency,
                large = true,
                isError = uiState.errorMessage != null,
                modifier = Modifier.testTag("contribution_amount_input")
            )
            Spacer(Modifier.height(12.dp))
            PremiumField(
                label = "Note / Source",
                value = uiState.contributionNoteInput,
                onValueChange = { viewModel.onContributionNoteChanged(it) },
                placeholder = "e.g. Salary savings, Bonus, Cash"
            )
            if (uiState.accounts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Deduct from Account Balance",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Take this amount out of an account",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PremiumSwitch(
                        checked = uiState.withdrawFromAccount,
                        onCheckedChange = { viewModel.onWithdrawToggle(it) }
                    )
                }
                if (uiState.withdrawFromAccount) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.accounts.forEach { acc ->
                            SelectChip(
                                text = acc.name,
                                selected = uiState.selectedContributionAccountId == acc.id,
                                onClick = { viewModel.onContributionAccountChanged(acc.id) }
                            )
                        }
                    }
                }
            }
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
                text = "Add Funds",
                onClick = { viewModel.saveContribution() },
                modifier = Modifier.testTag("save_contribution_button")
            )
            PremiumButton(text = "Cancel", onClick = { viewModel.dismissContributionDialog() }, style = PremiumButtonStyle.Plain)
        }
    }

    // ---- History & logs --------------------------------------------------------------------
    val detailGoal = uiState.detailGoal
    if (uiState.showDetailDialog && detailGoal != null) {
        PremiumSheet(onDismiss = { viewModel.dismissGoalDetail() }) {
            SheetHeader(title = "Savings contributions history", subtitle = detailGoal.goal.name)
            if (detailGoal.contributions.isEmpty()) {
                Text(
                    text = "No recorded contributions yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                )
            } else {
                detailGoal.contributions.forEach { contribution ->
                    ContributionRow(
                        contribution = contribution,
                        currency = detailGoal.goal.currency,
                        onDelete = { viewModel.deleteContribution(contribution) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            PremiumButton(text = "Close", onClick = { viewModel.dismissGoalDetail() }, style = PremiumButtonStyle.Tinted)
        }
    }

    // ---- Delete confirmation ---------------------------------------------------------------
    uiState.goalToDelete?.let { detail ->
        PremiumConfirmSheet(
            title = "Delete Goal",
            message = "Are you sure you want to delete ${detail.goal.name}?",
            confirmText = "Delete",
            icon = Icons.Default.Delete,
            onConfirm = { viewModel.confirmDelete() },
            onDismiss = { viewModel.dismissDelete() }
        )
    }
}

@Composable
private fun ContributionRow(contribution: GoalContribution, currency: String, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contribution.note.ifBlank { "Contribution" },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = DateUtils.formatDate(contribution.date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "+${CurrencyFormatter.format(contribution.amount, currency)}",
            style = MaterialTheme.typography.titleMedium.asAmount(),
            color = IncomeGreen
        )
        Box(
            modifier = Modifier.size(36.dp).pressable(pressedScale = 0.9f, onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "Delete contribution",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** One goal: ring with its icon, name, amounts and date, then "Add funds" or a Reached badge. */
@Composable
private fun GoalCard(
    detail: GoalDetail,
    currency: String,
    onAddMoney: () -> Unit,
    onViewDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val goal = detail.goal
    val done = detail.isCompleted
    val tint = if (done) IncomeGreen else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val progress by animateFloatAsState(
        targetValue = (detail.percentage / 100.0).coerceIn(0.0, 1.0).toFloat(),
        label = "goalProgress"
    )
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("goal_item_${goal.id}"), corner = 22.dp) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 7.dp.toPx()
                    val diameter = size.minDimension - stroke
                    val topLeft = Offset(stroke / 2f, stroke / 2f)
                    val arc = Size(diameter, diameter)
                    drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
                    drawArc(tint, -90f, 360f * progress, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Icon(
                    imageVector = goalIcon(goal.iconName),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "${CurrencyFormatter.format(goal.currentAmount, currency)} of ${CurrencyFormatter.format(goal.targetAmount, currency)}" +
                        " · ${detail.percentage.toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = if (goal.targetDate != null) "Target: ${DateUtils.formatDate(goal.targetDate)}" else "Ongoing savings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(10.dp))
                if (done) {
                    StatusChip(text = "Reached", color = IncomeGreen, icon = Icons.Default.CheckCircle)
                } else {
                    Text(
                        text = "Add funds",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .pressable(pressedScale = 0.96f, onClick = onAddMoney)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
            PremiumOverflowMenu(contentDescription = "Options for ${goal.name}") { dismiss ->
                PremiumMenuItem("History & Logs", Icons.Default.History, onClick = { dismiss(); onViewDetail() })
                PremiumMenuItem("Edit", Icons.Default.Edit, onClick = { dismiss(); onEdit() })
                PremiumMenuItem("Delete", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDelete() })
            }
        }
    }
}
