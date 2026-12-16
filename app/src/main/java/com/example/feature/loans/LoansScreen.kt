package com.example.feature.loans

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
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
import com.example.core.ui.SelectChip
import com.example.core.ui.SheetHeader
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.Loan
import com.example.domain.model.LoanStatus
import com.example.domain.model.LoanType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.heroBalanceStyle
import java.util.Locale

// =============================================================================
// LOANS (premium redesign)
//   * an overview hero (remaining debt, EMI), then one card per loan with a progress bar and a
//     single Record EMI action; tapping a card opens the loan detail
//   * add / edit / record EMI in bottom sheets, delete in a confirm sheet
// Balances and the repayment flow are unchanged. One fix: the paid-off progress bar and its
// percentage treated a 0..1 value as a percent, so they always looked empty; they now read it
// correctly.
// =============================================================================

internal fun loanTypeLabel(type: LoanType): String =
    type.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

/** Share of the loan already repaid, 0..100. (Loan.progressPercentage is a 0..1 fraction.) */
internal fun Loan.paidPercent(): Float = (progressPercentage * 100f).coerceIn(0f, 100f)

@Composable
fun LoansScreen(
    viewModel: LoansViewModel,
    onNavigateBack: () -> Unit,
    onLoanSelected: (Long) -> Unit = {},
    onLoanClick: (Long) -> Unit = onLoanSelected,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val active = uiState.loans.filter { it.status == LoanStatus.ACTIVE }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("loans_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                PremiumTopBar(
                    onBack = onNavigateBack,
                    backTag = "loans_back_button",
                    action = {
                        PremiumPillButton(
                            text = "Add",
                            icon = Icons.Default.Add,
                            onClick = { viewModel.openAddLoanDialog() },
                            modifier = Modifier.testTag("add_loan_button")
                        )
                    }
                )
            }
            item { PremiumTitle(title = "Loans & EMI", subtitle = "What you owe, and how fast it is shrinking") }

            if (uiState.loans.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth()) {
                        EmptyState(
                            title = "No loans tracked",
                            subtitle = "Add a loan to follow its EMI, principal and interest.",
                            icon = Icons.Default.AccountBalance,
                            modifier = Modifier.padding(top = 32.dp)
                        )
                        PremiumButton(
                            text = "Add loan",
                            onClick = { viewModel.openAddLoanDialog() },
                            leadingIcon = Icons.Default.Add,
                            modifier = Modifier.padding(horizontal = 40.dp)
                        )
                    }
                }
            } else {
                item {
                    LoansOverviewCard(
                        totalRemaining = active.sumOf { it.remainingBalance },
                        totalMonthlyEmi = active.sumOf { it.monthlyPayment },
                        totalOriginal = uiState.loans.sumOf { it.originalAmount },
                        activeLoansCount = active.size,
                        currency = uiState.currency,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .premiumEntrance(0)
                    )
                }
                item { PremiumSectionLabel("All loans  ·  ${uiState.loans.size}") }
                items(uiState.loans, key = { it.id }) { loan ->
                    LoanCardItem(
                        loan = loan,
                        onPayClick = { viewModel.openPaymentDialog(loan) },
                        onEditClick = { viewModel.openEditLoanDialog(loan) },
                        onDeleteClick = { viewModel.requestDeleteLoan(loan) },
                        onCardClick = {
                            viewModel.selectLoan(loan.id)
                            onLoanSelected(loan.id)
                        },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    if (uiState.showAddEditDialog) {
        AddEditLoanDialog(
            uiState = uiState,
            onDismiss = { viewModel.dismissAddEditDialog() },
            onSave = { viewModel.saveLoan() },
            onNameChange = { viewModel.onNameChanged(it) },
            onLenderChange = { viewModel.onLenderChanged(it) },
            onTypeChange = { viewModel.onTypeChanged(it) },
            onOriginalChange = { viewModel.onOriginalAmountChanged(it) },
            onRemainingChange = { viewModel.onRemainingBalanceChanged(it) },
            onRateChange = { viewModel.onInterestRateChanged(it) },
            onEmiChange = { viewModel.onMonthlyPaymentChanged(it) },
            onAccountSelect = { viewModel.onAccountSelected(it) }
        )
    }

    if (uiState.showPaymentDialog) {
        RecordLoanPaymentDialog(
            uiState = uiState,
            onDismiss = { viewModel.dismissPaymentDialog() },
            onConfirm = { viewModel.recordPayment() },
            onTotalAmountChange = { viewModel.onPaymentAmountChanged(it) },
            onPrincipalChange = { viewModel.onPrincipalAmountChanged(it) },
            onInterestChange = { viewModel.onInterestAmountChanged(it) },
            onAccountSelect = { viewModel.onPaymentSourceAccountChanged(it) },
            onNoteChange = { viewModel.onPaymentNoteChanged(it) }
        )
    }

    uiState.loanToDelete?.let { loan ->
        PremiumConfirmSheet(
            title = "Delete ${loan.name}?",
            message = "The loan and its repayment records are removed from Flowly.",
            confirmText = "Delete loan",
            icon = Icons.Default.Delete,
            onConfirm = { viewModel.confirmDeleteLoan() },
            onDismiss = { viewModel.dismissDeleteDialog() }
        )
    }
}

// -----------------------------------------------------------------------------
// Overview
// -----------------------------------------------------------------------------

@Composable
fun LoansOverviewCard(
    totalRemaining: Double,
    totalMonthlyEmi: Double,
    totalOriginal: Double,
    activeLoansCount: Int,
    currency: String,
    modifier: Modifier = Modifier
) {
    PremiumCard(modifier = modifier.fillMaxWidth().testTag("loans_overview_card"), corner = 26.dp) {
        Column(Modifier.fillMaxWidth().padding(22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Total remaining debt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    text = if (activeLoansCount == 1) "1 active loan" else "$activeLoansCount active loans",
                    color = ExpenseRed
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = CurrencyFormatter.format(totalRemaining, currency),
                style = heroBalanceStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LoanFigure("Monthly EMI", totalMonthlyEmi, currency, ExpenseRed, Modifier.weight(1f))
                LoanFigure("Borrowed in total", totalOriginal, currency, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun LoanFigure(label: String, amount: Double, currency: String, dot: Color, modifier: Modifier = Modifier) {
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
// Loan card
// -----------------------------------------------------------------------------

@Composable
fun LoanCardItem(
    loan: Loan,
    onPayClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paidOff = loan.status == LoanStatus.PAID_OFF || loan.remainingBalance <= 0
    PremiumCard(
        modifier = modifier.fillMaxWidth().testTag("loan_card_item_${loan.id}"),
        corner = 24.dp,
        onClick = onCardClick
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentTile(
                    icon = if (paidOff) Icons.Default.CheckCircle else Icons.Default.AccountBalance,
                    accent = if (paidOff) IncomeGreen else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = loan.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${loan.lender}  ·  ${loanTypeLabel(loan.loanType)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                PremiumOverflowMenu(contentDescription = "Options for ${loan.name}") { dismiss ->
                    PremiumMenuItem("Edit loan", Icons.Default.Edit, onClick = { dismiss(); onEditClick() })
                    PremiumMenuItem("Delete loan", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDeleteClick() })
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Remaining", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (paidOff) "Paid off" else CurrencyFormatter.format(loan.remainingBalance, loan.currency),
                        style = financialAmountStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        color = if (paidOff) IncomeGreen else MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Monthly EMI", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = CurrencyFormatter.format(loan.monthlyPayment, loan.currency),
                        style = financialAmountStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                        color = ExpenseRed
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            PremiumProgressBar(progress = loan.progressPercentage, color = IncomeGreen)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text = "${loan.interestRate}% interest",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.getDefault(), "%.0f%% repaid", loan.paidPercent()),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = IncomeGreen
                )
            }
            if (!paidOff) {
                Spacer(Modifier.height(14.dp))
                PremiumButton(
                    text = "Record EMI",
                    onClick = onPayClick,
                    style = PremiumButtonStyle.Tinted,
                    leadingIcon = Icons.Default.Payment,
                    modifier = Modifier.testTag("pay_emi_button_${loan.id}")
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Sheets
// -----------------------------------------------------------------------------

@Composable
fun AddEditLoanDialog(
    uiState: LoansUiState,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onLenderChange: (String) -> Unit,
    onTypeChange: (LoanType) -> Unit,
    onOriginalChange: (String) -> Unit,
    onRemainingChange: (String) -> Unit,
    onRateChange: (String) -> Unit,
    onEmiChange: (String) -> Unit,
    onAccountSelect: (Long?) -> Unit
) {
    val isEditing = uiState.editingLoan != null
    val error = uiState.errorMessage
    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = if (isEditing) "Edit loan" else "New loan",
            subtitle = "Give it a title, then the amounts."
        )
        PremiumField(
            label = "Loan title",
            value = uiState.nameInput,
            onValueChange = onNameChange,
            placeholder = "e.g. Home loan",
            isError = error != null && uiState.nameInput.isBlank(),
            modifier = Modifier.testTag("loan_name_input")
        )
        Spacer(Modifier.height(12.dp))
        PremiumField(
            label = "Lender",
            value = uiState.lenderInput,
            onValueChange = onLenderChange,
            placeholder = "e.g. SBI",
            modifier = Modifier.testTag("loan_lender_input")
        )
        Text(
            text = "Loan type",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LoanType.values().forEach { type ->
                SelectChip(
                    text = loanTypeLabel(type),
                    selected = uiState.typeInput == type,
                    onClick = { onTypeChange(type) }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PremiumField(
                label = "Original amount",
                value = uiState.originalAmountInput,
                onValueChange = onOriginalChange,
                placeholder = "0",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.currency,
                isError = error != null && (uiState.originalAmountInput.toDoubleOrNull() ?: 0.0) <= 0.0,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("loan_original_input")
            )
            PremiumField(
                label = "Remaining",
                value = uiState.remainingBalanceInput,
                onValueChange = onRemainingChange,
                placeholder = "0",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.currency,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("loan_remaining_input")
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PremiumField(
                label = "Interest rate (%)",
                value = uiState.interestRateInput,
                onValueChange = onRateChange,
                placeholder = "9.5",
                keyboardType = KeyboardType.Decimal,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("loan_rate_input")
            )
            PremiumField(
                label = "Monthly EMI",
                value = uiState.monthlyPaymentInput,
                onValueChange = onEmiChange,
                placeholder = "0",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.currency,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("loan_emi_input")
            )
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
        PremiumButton(text = "Save", onClick = onSave, modifier = Modifier.testTag("save_loan_button"))
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}

@Composable
fun RecordLoanPaymentDialog(
    uiState: LoansUiState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onTotalAmountChange: (String) -> Unit,
    onPrincipalChange: (String) -> Unit,
    onInterestChange: (String) -> Unit,
    onAccountSelect: (Long) -> Unit,
    onNoteChange: (String) -> Unit
) {
    val loan = uiState.payingLoan ?: return
    val error = uiState.errorMessage
    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = "Record EMI",
            subtitle = "${loan.name}  ·  ${CurrencyFormatter.format(loan.remainingBalance, loan.currency)} remaining"
        )
        PremiumField(
            label = "Total EMI",
            value = uiState.paymentAmountInput,
            onValueChange = onTotalAmountChange,
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            prefix = loan.currency,
            large = true,
            isError = error != null && (uiState.paymentAmountInput.toDoubleOrNull() ?: 0.0) <= 0.0,
            modifier = Modifier.testTag("loan_payment_amount_input")
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PremiumField(
                label = "Principal part",
                value = uiState.principalAmountInput,
                onValueChange = onPrincipalChange,
                keyboardType = KeyboardType.Decimal,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("loan_principal_input")
            )
            PremiumField(
                label = "Interest part",
                value = uiState.interestAmountInput,
                onValueChange = onInterestChange,
                keyboardType = KeyboardType.Decimal,
                containerModifier = Modifier.weight(1f),
                modifier = Modifier.testTag("loan_interest_input")
            )
        }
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
        PremiumField(label = "Note or receipt number", value = uiState.paymentNoteInput, onValueChange = onNoteChange)
        if (error != null) {
            Text(
                text = error,
                color = ExpenseRed,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        PremiumButton(text = "Confirm payment", onClick = onConfirm, modifier = Modifier.testTag("confirm_loan_payment_button"))
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}
