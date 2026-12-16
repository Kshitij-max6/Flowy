package com.example.feature.creditcards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccountChoiceChips
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumConfirmSheet
import com.example.core.ui.PremiumField
import com.example.core.ui.PremiumMenuItem
import com.example.core.ui.PremiumOverflowMenu
import com.example.core.ui.PremiumPillButton
import com.example.core.ui.PremiumProgressBar
import com.example.core.ui.PremiumSectionLabel
import com.example.core.ui.PremiumSheet
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.SheetHeader
import com.example.core.ui.StatusChip
import com.example.core.ui.ordinalSuffix
import com.example.core.ui.premiumEntrance
import com.example.core.ui.utilisationColor
import com.example.core.ui.utilisationLabel
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.CreditCard
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.InterFamily
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.heroBalanceStyle
import com.example.ui.theme.pressable
import java.util.Locale

// =============================================================================
// CREDIT CARDS (premium redesign)
//   * an overview hero (debt, utilisation), then each card as a real card visual with its
//     balance, limit, utilisation bar and a single Pay action
//   * add / edit / pay in bottom sheets, delete in a confirm sheet
// Balances, limits and the payment flow are unchanged: this file only presents them.
// =============================================================================

private fun parseCardColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (e: Exception) {
    Color(0xFF1E293B)
}

@Composable
fun CreditCardsScreen(
    viewModel: CreditCardsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("credit_cards_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                PremiumTopBar(
                    onBack = onNavigateBack,
                    backTag = "credit_cards_back_button",
                    action = {
                        PremiumPillButton(
                            text = "Add",
                            icon = Icons.Default.Add,
                            onClick = { viewModel.openAddCardDialog() },
                            modifier = Modifier.testTag("add_credit_card_button")
                        )
                    }
                )
            }
            item { PremiumTitle(title = "Credit cards", subtitle = "Limits, due dates and how much you are using") }

            if (uiState.cards.isNotEmpty()) {
                item {
                    val totalLimit = uiState.cards.sumOf { it.creditLimit }
                    val totalBalance = uiState.cards.sumOf { it.outstandingBalance }
                    CreditOverviewCard(
                        totalLimit = totalLimit,
                        totalOutstanding = totalBalance,
                        totalAvailable = (totalLimit - totalBalance).coerceAtLeast(0.0),
                        utilization = if (totalLimit > 0) (totalBalance / totalLimit) * 100 else 0.0,
                        currency = uiState.currency,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .premiumEntrance(0)
                    )
                }
                item { PremiumSectionLabel("Your cards  ·  ${uiState.cards.size}") }
                items(uiState.cards, key = { it.id }) { card ->
                    CreditCardItem(
                        card = card,
                        onPayClick = { viewModel.openPaymentDialog(card) },
                        onEditClick = { viewModel.openEditCardDialog(card) },
                        onDeleteClick = { viewModel.requestDeleteCard(card) },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            } else {
                item {
                    Column(Modifier.fillMaxWidth()) {
                        EmptyState(
                            title = "No credit cards yet",
                            subtitle = "Add a card to track its limit, due date and utilisation.",
                            icon = Icons.Default.CreditCard,
                            modifier = Modifier.padding(top = 32.dp)
                        )
                        PremiumButton(
                            text = "Add credit card",
                            onClick = { viewModel.openAddCardDialog() },
                            leadingIcon = Icons.Default.Add,
                            modifier = Modifier.padding(horizontal = 40.dp)
                        )
                    }
                }
            }
        }
    }

    if (uiState.showAddEditDialog) {
        AddEditCreditCardDialog(
            uiState = uiState,
            onDismiss = { viewModel.dismissAddEditDialog() },
            onSave = { viewModel.saveCard() },
            onNameChange = { viewModel.onNameChanged(it) },
            onBankChange = { viewModel.onBankChanged(it) },
            onLast4Change = { viewModel.onLast4Changed(it) },
            onLimitChange = { viewModel.onLimitChanged(it) },
            onBalanceChange = { viewModel.onBalanceChanged(it) },
            onCycleChange = { viewModel.onBillingCycleChanged(it) },
            onDueChange = { viewModel.onDueDayChanged(it) },
            onAccountSelect = { viewModel.onLinkedAccountChanged(it) },
            onColorSelect = { viewModel.onCardColorChanged(it) }
        )
    }

    if (uiState.showPaymentDialog) {
        RecordCreditCardPaymentDialog(
            uiState = uiState,
            onDismiss = { viewModel.dismissPaymentDialog() },
            onConfirm = { viewModel.recordPayment() },
            onAmountChange = { viewModel.onPaymentAmountChanged(it) },
            onAccountSelect = { viewModel.onPaymentSourceAccountChanged(it) },
            onNoteChange = { viewModel.onPaymentNoteChanged(it) }
        )
    }

    uiState.cardToDelete?.let { card ->
        PremiumConfirmSheet(
            title = "Delete ${card.name}?",
            message = "The card is removed from Flowly. Transactions already recorded against it stay.",
            confirmText = "Delete card",
            icon = Icons.Default.Delete,
            onConfirm = { viewModel.confirmDeleteCard() },
            onDismiss = { viewModel.dismissDeleteDialog() }
        )
    }
}

// -----------------------------------------------------------------------------
// Overview
// -----------------------------------------------------------------------------

@Composable
fun CreditOverviewCard(
    totalLimit: Double,
    totalOutstanding: Double,
    totalAvailable: Double,
    utilization: Double,
    currency: String,
    modifier: Modifier = Modifier
) {
    val util = utilisationColor(utilization)
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("credit_overview_card"), corner = 26.dp) {
        Column(Modifier.fillMaxWidth().padding(22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Total credit debt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    text = "${utilisationLabel(utilization)}  ·  " + String.format(Locale.getDefault(), "%.0f%%", utilization),
                    color = util
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = CurrencyFormatter.format(totalOutstanding, currency),
                style = heroBalanceStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))
            PremiumProgressBar(progress = (utilization / 100.0).toFloat(), color = util, height = 8.dp)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OverviewFigure("Available", totalAvailable, currency, IncomeGreen, Modifier.weight(1f))
                OverviewFigure("Combined limit", totalLimit, currency, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun OverviewFigure(label: String, amount: Double, currency: String, dot: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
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
// Card
// -----------------------------------------------------------------------------

/** The card itself: solid gradient from the card's own colour, no transparency. */
@Composable
private fun CardVisual(card: CreditCard, modifier: Modifier = Modifier) {
    val base = parseCardColor(card.cardColorHex)
    val shape = RoundedCornerShape(20.dp)
    val soft = Color(0xFFD1D1D6)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .clip(shape)
            .background(Brush.linearGradient(listOf(base, lerp(base, Color.Black, 0.5f))))
            .padding(20.dp)
    ) {
        Row(Modifier.fillMaxWidth().align(Alignment.TopStart), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = card.bankName.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = soft,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1
                )
            }
            // Chip
            Box(
                Modifier
                    .size(width = 36.dp, height = 26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFD9B66C))
                    .border(0.5.dp, Color(0xFFF1DDA8), RoundedCornerShape(6.dp))
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = card.cardNumberMasked,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontFamily = InterFamily,
                    letterSpacing = 2.sp
                ),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Due ${card.paymentDueDay}${ordinalSuffix(card.paymentDueDay)}",
                style = MaterialTheme.typography.labelMedium,
                color = soft
            )
        }
    }
}

@Composable
fun CreditCardItem(
    card: CreditCard,
    onPayClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val util = card.utilizationPercentage
    val utilColor = utilisationColor(util)
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("credit_card_item_${card.id}"), corner = 28.dp) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            CardVisual(card)
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("Outstanding", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CurrencyFormatter.format(card.outstandingBalance, card.currency),
                            style = financialAmountStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                            color = if (card.outstandingBalance > 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Available", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CurrencyFormatter.format(card.availableCredit, card.currency),
                            style = financialAmountStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                            color = IncomeGreen
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                PremiumProgressBar(progress = (util / 100.0).toFloat(), color = utilColor)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = "Limit ${CurrencyFormatter.format(card.creditLimit, card.currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%.0f%% used", util),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = utilColor
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PremiumButton(
                        text = "Pay card bill",
                        onClick = onPayClick,
                        style = PremiumButtonStyle.Tinted,
                        leadingIcon = Icons.Default.Payment,
                        modifier = Modifier.weight(1f).testTag("pay_card_button_${card.id}")
                    )
                    Spacer(Modifier.width(6.dp))
                    PremiumOverflowMenu(contentDescription = "Options for ${card.name}") { dismiss ->
                        PremiumMenuItem("Edit details", Icons.Default.Edit, onClick = { dismiss(); onEditClick() })
                        PremiumMenuItem("Delete card", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDeleteClick() })
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Sheets
// -----------------------------------------------------------------------------

private val cardColorChoices = listOf("#1E293B", "#065F46", "#1E3A8A", "#4C1D95", "#831843", "#7C2D12", "#0F172A")

@Composable
fun AddEditCreditCardDialog(
    uiState: CreditCardsUiState,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onBankChange: (String) -> Unit,
    onLast4Change: (String) -> Unit,
    onLimitChange: (String) -> Unit,
    onBalanceChange: (String) -> Unit,
    onCycleChange: (String) -> Unit,
    onDueChange: (String) -> Unit,
    onAccountSelect: (Long?) -> Unit,
    onColorSelect: (String) -> Unit
) {
    val isEditing = uiState.editingCard != null
    val error = uiState.errorMessage
    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = if (isEditing) "Edit card" else "New card",
            subtitle = "Only the last four digits are kept."
        )
        PremiumField(
            label = "Card name",
            value = uiState.nameInput,
            onValueChange = onNameChange,
            placeholder = "e.g. Regalia Gold",
            isError = error != null && uiState.nameInput.isBlank(),
            modifier = Modifier.testTag("card_name_input")
        )
        Spacer(Modifier.height(12.dp))
        PremiumField(
            label = "Bank or issuer",
            value = uiState.bankInput,
            onValueChange = onBankChange,
            placeholder = "e.g. HDFC",
            modifier = Modifier.testTag("card_bank_input")
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PremiumField(
                label = "Last 4 digits",
                value = uiState.last4Input,
                onValueChange = onLast4Change,
                placeholder = "1234",
                keyboardType = KeyboardType.Number,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("card_last4_input")
            )
            PremiumField(
                label = "Limit",
                value = uiState.limitInput,
                onValueChange = onLimitChange,
                placeholder = "0",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.currency,
                isError = error != null && (uiState.limitInput.toDoubleOrNull() ?: 0.0) <= 0.0,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("card_limit_input")
            )
        }
        Spacer(Modifier.height(12.dp))
        PremiumField(
            label = "Outstanding balance",
            value = uiState.balanceInput,
            onValueChange = onBalanceChange,
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            prefix = uiState.currency,
            modifier = Modifier.testTag("card_balance_input")
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PremiumField(
                label = "Cycle day (1-31)",
                value = uiState.billingCycleInput,
                onValueChange = onCycleChange,
                keyboardType = KeyboardType.Number,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("card_cycle_input")
            )
            PremiumField(
                label = "Due day (1-31)",
                value = uiState.dueDayInput,
                onValueChange = onDueChange,
                keyboardType = KeyboardType.Number,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("card_due_input")
            )
        }
        Text(
            text = "Card colour",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            cardColorChoices.forEach { hex ->
                val selected = uiState.cardColorHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 2.5.dp else 0.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = CircleShape
                        )
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(parseCardColor(hex))
                        .pressable(pressedScale = 0.92f, onClick = { onColorSelect(hex) })
                        .testTag("card_color_$hex")
                )
            }
        }
        if (error != null) {
            Text(
                text = error,
                color = ExpenseRed,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        PremiumButton(text = "Save", onClick = onSave, modifier = Modifier.testTag("save_credit_card_button"))
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}

@Composable
fun RecordCreditCardPaymentDialog(
    uiState: CreditCardsUiState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onAmountChange: (String) -> Unit,
    onAccountSelect: (Long) -> Unit,
    onNoteChange: (String) -> Unit
) {
    val card = uiState.payingCard ?: return
    val error = uiState.errorMessage
    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = "Pay ${card.name}",
            subtitle = "Outstanding ${CurrencyFormatter.format(card.outstandingBalance, card.currency)}"
        )
        PremiumField(
            label = "Amount",
            value = uiState.paymentAmountInput,
            onValueChange = onAmountChange,
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            prefix = card.currency,
            large = true,
            isError = error != null && (uiState.paymentAmountInput.toDoubleOrNull() ?: 0.0) <= 0.0,
            modifier = Modifier.testTag("payment_amount_input")
        )
        Text(
            text = "Pay from",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
        )
        AccountChoiceChips(
            accounts = uiState.accounts,
            selectedId = uiState.paymentSourceAccountId,
            currency = uiState.currency,
            onSelect = onAccountSelect
        )
        Spacer(Modifier.height(12.dp))
        PremiumField(
            label = "Note",
            value = uiState.paymentNoteInput,
            onValueChange = onNoteChange
        )
        if (error != null) {
            Text(
                text = error,
                color = ExpenseRed,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        PremiumButton(text = "Confirm payment", onClick = onConfirm, modifier = Modifier.testTag("confirm_payment_button"))
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}
