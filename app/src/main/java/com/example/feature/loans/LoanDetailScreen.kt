package com.example.feature.loans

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumPillButton
import com.example.core.ui.PremiumProgressBar
import com.example.core.ui.PremiumRow
import com.example.core.ui.PremiumTitle
import com.example.core.ui.PremiumTopBar
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.LoanPayment
import com.example.domain.model.LoanStatus
import com.example.domain.model.totalInterestPaid
import com.example.domain.model.totalPrincipalPaid
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.heroBalanceStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =============================================================================
// LOAN DETAIL (premium redesign): remaining balance with progress, principal vs interest repaid,
// the loan's parameters, and the repayment history. Data and actions are unchanged.
// =============================================================================

@Composable
fun LoanDetailScreen(
    loanId: Long = 0L,
    viewModel: LoansViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(loanId) {
        if (loanId > 0) viewModel.loadLoanDetail(loanId)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detail = uiState.selectedLoanDetail

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("loan_detail_screen")
    ) {
        if (detail == null) {
            PremiumTopBar(onBack = onNavigateBack, backTag = "loan_detail_back_button")
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
            }
        } else {
            val loan = detail.loan
            val paidOff = loan.status == LoanStatus.PAID_OFF || loan.remainingBalance <= 0
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item {
                    PremiumTopBar(
                        onBack = onNavigateBack,
                        backTag = "loan_detail_back_button",
                        action = {
                            PremiumPillButton(
                                text = "Edit",
                                icon = Icons.Default.Edit,
                                filled = false,
                                onClick = { viewModel.openEditLoanDialog(loan) },
                                modifier = Modifier.testTag("loan_detail_edit_button")
                            )
                        }
                    )
                }
                item { PremiumTitle(title = loan.name, subtitle = "${loan.lender}  ·  ${loanTypeLabel(loan.loanType)}") }

                // ---- Hero --------------------------------------------------------------------------
                item {
                    PremiumCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .premiumEntrance(0)
                            .testTag("loan_detail_hero_card"),
                        corner = 26.dp
                    ) {
                        Column(Modifier.fillMaxWidth().padding(22.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Remaining balance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusChip(
                                    text = if (paidOff) "Paid off" else String.format(Locale.getDefault(), "%.0f%% repaid", loan.paidPercent()),
                                    color = if (paidOff) IncomeGreen else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = CurrencyFormatter.format(loan.remainingBalance, loan.currency),
                                style = heroBalanceStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
                                color = if (paidOff) IncomeGreen else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(16.dp))
                            PremiumProgressBar(progress = loan.progressPercentage, color = IncomeGreen, height = 8.dp)
                            Spacer(Modifier.height(20.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                LoanFigure("Principal repaid", detail.totalPrincipalPaid, loan.currency, IncomeGreen, Modifier.weight(1f))
                                LoanFigure("Interest paid", detail.totalInterestPaid, loan.currency, ExpenseRed, Modifier.weight(1f))
                            }
                            if (!paidOff) {
                                Spacer(Modifier.height(20.dp))
                                PremiumButton(
                                    text = "Record EMI",
                                    onClick = { viewModel.openPaymentDialog(loan) },
                                    leadingIcon = Icons.Default.Payment,
                                    modifier = Modifier.testTag("record_emi_button")
                                )
                            }
                        }
                    }
                }

                // ---- Parameters ----------------------------------------------------------------------
                item {
                    PremiumGroup(header = "Loan details", modifier = Modifier.premiumEntrance(1)) {
                        LoanParamRow("Lender", loan.lender)
                        LoanParamRow("Type", loanTypeLabel(loan.loanType))
                        LoanParamRow("Original amount", CurrencyFormatter.format(loan.originalAmount, loan.currency))
                        LoanParamRow("Interest rate", "${loan.interestRate}% a year")
                        LoanParamRow("Monthly EMI", CurrencyFormatter.format(loan.monthlyPayment, loan.currency), showDivider = false)
                    }
                }

                // ---- History -------------------------------------------------------------------------
                item {
                    PremiumGroup(
                        header = "Repayments  ·  ${detail.payments.size}",
                        modifier = Modifier.premiumEntrance(2)
                    ) {
                        if (detail.payments.isEmpty()) {
                            EmptyState(
                                title = "No repayments yet",
                                subtitle = "Each EMI you record appears here.",
                                icon = Icons.Default.Receipt
                            )
                        } else {
                            detail.payments.forEachIndexed { index, payment ->
                                LoanPaymentItem(
                                    payment = payment,
                                    currency = loan.currency,
                                    showDivider = index < detail.payments.lastIndex
                                )
                            }
                        }
                    }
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
}

@Composable
fun LoanParamRow(label: String, value: String, showDivider: Boolean = true) {
    PremiumRow(title = label, value = value, showChevron = false, showDivider = showDivider)
}

@Composable
fun LoanPaymentItem(
    payment: LoanPayment,
    currency: String,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val date = remember(payment.paymentDate) {
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(payment.paymentDate))
    }
    PremiumRow(
        title = date,
        subtitle = "Principal ${CurrencyFormatter.format(payment.principalAmount, currency)}  ·  Interest ${CurrencyFormatter.format(payment.interestAmount, currency)}",
        icon = Icons.Default.CheckCircle,
        accent = IncomeGreen,
        showDivider = showDivider,
        modifier = modifier,
        trailing = {
            Text(
                text = CurrencyFormatter.format(payment.amount, currency),
                style = financialAmountStyle(fontSize = 16.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    )
}
