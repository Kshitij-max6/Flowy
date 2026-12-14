package com.example.feature.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.core.ui.SheetHeader
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.heroBalanceStyle
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.pressable

// =============================================================================
// ACCOUNTS & BALANCES: premium redesign
//   * net-worth hero, accounts grouped by type, calm accent tiles
//   * add / edit as a bottom sheet with the type chosen from an icon grid
//   * delete confirmation as a sheet; the ViewModel is unchanged
// =============================================================================

private fun typeLabel(type: AccountType): String =
    type.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

/** Same default icon the ViewModel assigns when the type changes. */
private fun typeIconName(type: AccountType): String = when (type) {
    AccountType.BANK -> "AccountBalance"
    AccountType.UPI -> "QrCode"
    AccountType.WALLET -> "AccountBalanceWallet"
    AccountType.CASH -> "Payments"
    AccountType.SAVINGS -> "Savings"
    AccountType.CREDIT_CARD -> "CreditCard"
    AccountType.LOAN -> "AccountBalance"
    AccountType.INVESTMENT -> "TrendingUp"
    AccountType.OTHER -> "AccountBalance"
}

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val grouped = uiState.accounts.groupBy { it.type }
    val typesInUse = AccountType.values().filter { grouped.containsKey(it) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("accounts_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            PremiumTopBar(
                onBack = onNavigateBack,
                action = {
                    PremiumPillButton(
                        text = "Add",
                        onClick = { viewModel.openAddAccountDialog() },
                        modifier = Modifier.testTag("add_account_fab")
                    )
                }
            )
        }
        item { PremiumTitle(title = "Accounts & Balances", subtitle = "Every rupee, in one place") }

        item {
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .premiumEntrance(0)
                    .testTag("net_worth_card"),
                corner = 26.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                    Text(
                        text = "Total balance / net worth",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = CurrencyFormatter.format(uiState.totalNetWorth, uiState.defaultCurrency),
                        style = heroBalanceStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    StatusChip(
                        text = "${uiState.accounts.size} active accounts connected",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (uiState.accounts.isEmpty()) {
            item {
                EmptyState(
                    title = "No Accounts",
                    subtitle = "Add your bank, wallet, or cash account to track where your money lives.",
                    icon = Icons.Default.AccountBalance
                )
            }
        } else {
            typesInUse.forEachIndexed { groupIndex, type ->
                val accounts = grouped.getValue(type)
                item(key = "group_${type.name}") {
                    PremiumGroup(
                        header = typeLabel(type),
                        modifier = Modifier.premiumEntrance(groupIndex + 1)
                    ) {
                        accounts.forEachIndexed { index, account ->
                            AccountRow(
                                account = account,
                                currency = uiState.defaultCurrency,
                                showDivider = index < accounts.lastIndex,
                                onEdit = { viewModel.openEditAccountDialog(account) },
                                onDelete = { viewModel.promptDeleteAccount(account) }
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Add / edit sheet ----------------------------------------------------------
    if (uiState.showAddEditDialog) {
        PremiumSheet(onDismiss = { viewModel.dismissAddEditDialog() }) {
            SheetHeader(
                title = if (uiState.editingAccount != null) "Edit Account" else "New Account",
                subtitle = "Choose a type and give it a name."
            )
            PremiumField(
                label = "Account Name",
                value = uiState.accountNameInput,
                onValueChange = { viewModel.onNameChanged(it) },
                placeholder = "e.g. HDFC Bank, PhonePe, Cash",
                isError = uiState.errorMessage != null,
                modifier = Modifier.testTag("account_name_input")
            )
            Spacer(Modifier.height(12.dp))
            PremiumField(
                label = "Current Balance (${uiState.defaultCurrency})",
                value = uiState.accountBalanceInput,
                onValueChange = { viewModel.onBalanceChanged(it) },
                placeholder = "0.00",
                keyboardType = KeyboardType.Decimal,
                prefix = uiState.defaultCurrency,
                large = true,
                modifier = Modifier.testTag("account_balance_input")
            )
            Text(
                text = "Account Type",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
            )
            TypeGrid(
                selected = uiState.accountTypeInput,
                onSelect = { viewModel.onTypeChanged(it) }
            )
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
                onClick = { viewModel.saveAccount() },
                modifier = Modifier.testTag("save_account_button")
            )
            PremiumButton(text = "Cancel", onClick = { viewModel.dismissAddEditDialog() }, style = PremiumButtonStyle.Plain)
        }
    }

    // ---- Delete confirmation --------------------------------------------------------
    uiState.accountToDelete?.let { account ->
        PremiumConfirmSheet(
            title = "Delete Account",
            message = "Are you sure you want to delete ${account.name}? Existing transactions associated with this account will remain.",
            confirmText = "Delete",
            icon = Icons.Default.Delete,
            onConfirm = { viewModel.confirmDeleteAccount() },
            onDismiss = { viewModel.dismissDeleteDialog() }
        )
    }
}

@Composable
private fun AccountRow(
    account: Account,
    currency: String,
    showDivider: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    PremiumRow(
        title = account.name,
        subtitle = typeLabel(account.type),
        icon = CategoryIconHelper.getIconByName(account.iconName),
        showDivider = showDivider,
        modifier = Modifier.testTag("account_item_${account.id}"),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = CurrencyFormatter.format(account.balance, currency),
                    style = financialAmountStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                    color = if (account.balance >= 0) MaterialTheme.colorScheme.onSurface else ExpenseRed
                )
                PremiumOverflowMenu(contentDescription = "Options for ${account.name}") { dismiss ->
                    PremiumMenuItem("Edit", Icons.Default.Edit, onClick = { dismiss(); onEdit() })
                    PremiumMenuItem("Delete", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDelete() })
                }
            }
        }
    )
}

/** Account types as a three-column grid of icon tiles (replaces the sideways chip row). */
@Composable
private fun TypeGrid(selected: AccountType, onSelect: (AccountType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AccountType.values().toList().chunked(3).forEach { rowTypes ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowTypes.forEach { type ->
                    TypeTile(
                        type = type,
                        icon = CategoryIconHelper.getIconByName(typeIconName(type)),
                        selected = type == selected,
                        onClick = { onSelect(type) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowTypes.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TypeTile(
    type: AccountType,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) scheme.primary.copy(alpha = 0.10f) else scheme.background)
            .border(1.5.dp, if (selected) scheme.primary else androidx.compose.ui.graphics.Color.Transparent, shape)
            .pressable(pressedScale = 0.96f, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
            .testTag("account_type_${type.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = typeLabel(type),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
