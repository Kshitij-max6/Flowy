package com.example.feature.recurring

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AppleSegmentedControl
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumConfirmSheet
import com.example.core.ui.PremiumField
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumMenuItem
import com.example.core.ui.PremiumOverflowMenu
import com.example.core.ui.PremiumPillButton
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumSheet
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.SelectChip
import com.example.core.ui.SheetHeader
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.Frequency
import com.example.domain.model.RecurringDetail
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable
import java.util.Calendar
import java.util.concurrent.TimeUnit

// =============================================================================
// SUBSCRIPTIONS & BILLS: premium redesign
//   * monthly commitment hero (with the yearly estimate)
//   * "Due soon" (next 7 days), "Later" and "Paused" groups
//   * add / edit as a bottom sheet; pause/resume lives in the ⋯ menu
// =============================================================================

private val Frequencies = Frequency.values().toList()

private fun frequencyLabel(f: Frequency) = f.name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
fun RecurringScreen(
    viewModel: RecurringViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val now = System.currentTimeMillis()

    fun daysUntil(timestamp: Long): Int =
        Math.ceil((timestamp - now).toDouble() / TimeUnit.DAYS.toMillis(1)).toInt()

    val active = uiState.recurringList.filter { it.recurring.active }
    val dueSoon = active.filter { daysUntil(it.recurring.nextExecutionDate) <= 7 }.sortedBy { it.recurring.nextExecutionDate }
    val later = active.filter { daysUntil(it.recurring.nextExecutionDate) > 7 }.sortedBy { it.recurring.nextExecutionDate }
    val paused = uiState.recurringList.filter { !it.recurring.active }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("recurring_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            PremiumTopBar(
                onBack = onNavigateBack,
                action = {
                    PremiumPillButton(
                        text = "Add",
                        onClick = { viewModel.openAddDialog() },
                        modifier = Modifier.testTag("add_recurring_fab")
                    )
                }
            )
        }
        item { PremiumTitle(title = "Subscriptions & Bills", subtitle = "Know what's coming before it hits") }

        item {
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .premiumEntrance(0)
                    .testTag("monthly_recurring_summary_card"),
                corner = 26.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Estimated subscription cost",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip(text = "${active.size} Active", color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${CurrencyFormatter.format(uiState.monthlyTotalCommitment, uiState.defaultCurrency)}/mo",
                        style = MaterialTheme.typography.displaySmall.asAmount(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Monthly normalized commitment",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Estimated / Year",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = CurrencyFormatter.format(uiState.monthlyTotalCommitment * 12.0, uiState.defaultCurrency),
                            style = MaterialTheme.typography.titleLarge.asAmount(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (uiState.recurringList.isEmpty()) {
            item {
                EmptyState(
                    title = "No Subscriptions",
                    subtitle = "Track Netflix, Spotify, Gym, Rent, or utilities so you never miss a renewal.",
                    icon = Icons.Default.Repeat
                )
            }
        } else {
            val groups = listOf("Due soon" to dueSoon, "Later" to later, "Paused" to paused).filter { it.second.isNotEmpty() }
            groups.forEachIndexed { groupIndex, (header, rows) ->
                item(key = "group_$header") {
                    PremiumGroup(header = header, modifier = Modifier.premiumEntrance(groupIndex + 1)) {
                        rows.forEachIndexed { index, detail ->
                            RecurringRow(
                                detail = detail,
                                currency = uiState.defaultCurrency,
                                daysUntil = daysUntil(detail.recurring.nextExecutionDate),
                                showDivider = index < rows.lastIndex,
                                onEdit = { viewModel.openEditDialog(detail) },
                                onToggle = { viewModel.toggleActive(detail) },
                                onDelete = { viewModel.promptDelete(detail) }
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Add / edit sheet ---------------------------------------------------------------
    if (uiState.showAddEditDialog) {
        PremiumSheet(onDismiss = { viewModel.dismissDialog() }) {
            SheetHeader(
                title = if (uiState.editingRecurring != null) "Edit subscription" else "Add subscription",
                subtitle = "Netflix, rent, insurance, anything that repeats."
            )
            PremiumField(
                label = "Name",
                value = uiState.nameInput,
                onValueChange = { viewModel.onNameChanged(it) },
                placeholder = "e.g. Netflix, Gym, Rent",
                modifier = Modifier.testTag("recurring_name_input")
            )
            Spacer(Modifier.height(12.dp))
            PremiumField(
                label = "Amount (${uiState.defaultCurrency})",
                value = uiState.amountInput,
                onValueChange = { viewModel.onAmountChanged(it) },
                placeholder = "0.00",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.defaultCurrency,
                large = true,
                isError = uiState.errorMessage != null,
                modifier = Modifier.testTag("recurring_amount_input")
            )
            Text(
                text = "Frequency",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
            )
            AppleSegmentedControl(
                options = Frequencies.map { frequencyLabel(it) },
                selectedIndex = Frequencies.indexOf(uiState.selectedFrequency).coerceAtLeast(0),
                onSelect = { viewModel.onFrequencyChanged(Frequencies[it]) }
            )
            if (uiState.accounts.isNotEmpty()) {
                Text(
                    text = "Account",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.accounts.forEach { acc ->
                        SelectChip(
                            text = acc.name,
                            selected = uiState.selectedAccountId == acc.id,
                            onClick = { viewModel.onAccountChanged(acc.id) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .pressable(pressedScale = 0.99f, onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = uiState.selectedNextDate }
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val newCal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                }
                                viewModel.onNextDateChanged(newCal.timeInMillis)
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
                    text = "Next Due: ${DateUtils.formatDate(uiState.selectedNextDate)}",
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
                text = "Save",
                onClick = { viewModel.saveRecurring() },
                modifier = Modifier.testTag("save_recurring_button")
            )
            PremiumButton(text = "Cancel", onClick = { viewModel.dismissDialog() }, style = PremiumButtonStyle.Plain)
        }
    }

    // ---- Delete confirmation --------------------------------------------------------------
    uiState.recurringToDelete?.let { detail ->
        PremiumConfirmSheet(
            title = "Delete Subscription",
            message = "Are you sure you want to delete ${detail.recurring.name}?",
            confirmText = "Delete",
            icon = Icons.Default.Delete,
            onConfirm = { viewModel.confirmDelete() },
            onDismiss = { viewModel.dismissDelete() }
        )
    }
}

@Composable
private fun RecurringRow(
    detail: RecurringDetail,
    currency: String,
    daysUntil: Int,
    showDivider: Boolean,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val rec = detail.recurring
    val paused = !rec.active
    PremiumRow(
        title = rec.name,
        subtitle = "${frequencyLabel(rec.frequency)} • Due ${DateUtils.formatRelativeDate(rec.nextExecutionDate)}",
        icon = CategoryIconHelper.getIconByName(detail.category?.iconName ?: "Repeat"),
        showDivider = showDivider,
        modifier = Modifier
            .graphicsLayer { alpha = if (paused) 0.55f else 1f }
            .testTag("recurring_item_${rec.id}"),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.format(rec.amount, currency),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).asAmount(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (paused) {
                        StatusChip(text = "Paused", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                    } else if (daysUntil <= 7) {
                        StatusChip(
                            text = if (daysUntil <= 0) "Due now" else "in $daysUntil day${if (daysUntil == 1) "" else "s"}",
                            color = WarningAmber,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                }
                PremiumOverflowMenu(contentDescription = "Options for ${rec.name}") { dismiss ->
                    PremiumMenuItem("Edit", Icons.Default.Edit, onClick = { dismiss(); onEdit() })
                    PremiumMenuItem(
                        text = if (paused) "Resume" else "Pause",
                        icon = if (paused) Icons.Default.PlayCircle else Icons.Default.PauseCircle,
                        onClick = { dismiss(); onToggle() }
                    )
                    PremiumMenuItem("Delete", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDelete() })
                }
            }
        }
    )
}
