package com.example.feature.split

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.example.core.ui.hairlineBottom
import com.example.core.ui.premiumEntrance
import com.example.domain.model.FriendBalance
import com.example.domain.model.SplitExpense
import com.example.domain.model.SplitFriend
import com.example.domain.model.SplitMath
import com.example.domain.model.SplitMode
import com.example.domain.model.SplitSettlement
import com.example.domain.model.SplitShare
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// =============================================================================
// SPLIT WITH FRIENDS: premium redesign
//   * who-owes-whom summary, a Balances / Expenses control, friend rows with Settle
//   * every dialog is now a bottom sheet; the split maths and ViewModel are unchanged
//     (equal, by amount and by percent, with the same validation hints)
// =============================================================================

private fun money(currency: String, v: Double) = currency + String.format(Locale.getDefault(), "%,.2f", v)
private fun shortDate(time: Long) = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(time))

@Composable
fun SplitScreen(
    viewModel: SplitViewModel,
    currency: String,
    onNavigateBack: () -> Unit
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(0) }
    var showAddFriend by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableStateOf<FriendBalance?>(null) }
    var deleteFriendTarget by remember { mutableStateOf<SplitFriend?>(null) }
    val friendName = { id: Long? -> if (id == null) "You" else overview.friends.firstOrNull { it.id == id }?.name ?: "Friend" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("split_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            PremiumTopBar(
                onBack = onNavigateBack,
                action = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PremiumPillButton(
                            text = "Friend",
                            icon = Icons.Default.PersonAdd,
                            filled = false,
                            onClick = { showAddFriend = true },
                            modifier = Modifier.testTag("split_add_friend")
                        )
                        if (overview.friends.isNotEmpty()) {
                            PremiumPillButton(
                                text = "Expense",
                                onClick = { showAddExpense = true },
                                modifier = Modifier.testTag("split_add_expense")
                            )
                        }
                    }
                }
            )
        }
        item { PremiumTitle(title = "Split with Friends", subtitle = "Share costs, stay friends") }

        item {
            PremiumCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).premiumEntrance(0),
                corner = 26.dp
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 20.dp)) {
                        Text("You are owed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            money(currency, overview.totalOwedToMe),
                            style = MaterialTheme.typography.titleLarge.asAmount(),
                            color = IncomeGreen,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(44.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                            .align(Alignment.CenterVertically)
                    )
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 20.dp)) {
                        Text("You owe", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            money(currency, overview.totalIOwe),
                            style = MaterialTheme.typography.titleLarge.asAmount(),
                            color = if (overview.totalIOwe > 0.005) WarningAmber else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        item {
            Box(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp)) {
                AppleSegmentedControl(
                    options = listOf("Balances", "Expenses"),
                    selectedIndex = tab,
                    onSelect = { tab = it },
                    testTags = listOf("split_tab_balances", "split_tab_expenses")
                )
            }
        }

        if (overview.friends.isEmpty()) {
            item {
                EmptyState(
                    title = "No Friends Yet",
                    subtitle = "Add a friend to start sharing expenses.",
                    icon = Icons.Default.Groups
                )
            }
        } else if (tab == 0) {
            item {
                PremiumGroup(topSpace = 14.dp) {
                    overview.balances.forEachIndexed { index, b ->
                        FriendRow(
                            balance = b,
                            currency = currency,
                            showDivider = index < overview.balances.lastIndex,
                            onSettle = { settleTarget = b },
                            onRemove = { deleteFriendTarget = b.friend }
                        )
                    }
                }
            }
        } else if (overview.expenses.isEmpty() && overview.settlements.isEmpty()) {
            item {
                EmptyState(
                    title = "No Shared Expenses",
                    subtitle = "No shared expenses yet. Tap + to add one.",
                    icon = Icons.Default.Receipt
                )
            }
        } else {
            if (overview.expenses.isNotEmpty()) {
                item {
                    PremiumGroup(header = "Shared expenses", topSpace = 14.dp) {
                        overview.expenses.forEachIndexed { index, e ->
                            ExpenseRow(
                                expense = e,
                                currency = currency,
                                paidBy = friendName(e.paidByFriendId),
                                showDivider = index < overview.expenses.lastIndex,
                                onDelete = { viewModel.deleteExpense(e.id) }
                            )
                        }
                    }
                }
            }
            if (overview.settlements.isNotEmpty()) {
                item {
                    PremiumGroup(header = "Settlements", topSpace = 18.dp) {
                        overview.settlements.forEachIndexed { index, s ->
                            SettlementRow(
                                settlement = s,
                                who = friendName(s.friendId),
                                currency = currency,
                                showDivider = index < overview.settlements.lastIndex,
                                onDelete = { viewModel.deleteSettlement(s.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Sheets -----------------------------------------------------------------------------
    if (showAddFriend) {
        var name by remember { mutableStateOf("") }
        PremiumSheet(onDismiss = { showAddFriend = false }) {
            SheetHeader(title = "Add friend", subtitle = "Add a friend to start sharing expenses.")
            PremiumField(
                label = "Name",
                value = name,
                onValueChange = { name = it },
                placeholder = "e.g. Priya",
                modifier = Modifier.testTag("split_friend_name")
            )
            Spacer(Modifier.height(18.dp))
            PremiumButton(
                text = "Add friend",
                enabled = name.isNotBlank(),
                onClick = {
                    viewModel.addFriend(name)
                    showAddFriend = false
                }
            )
            PremiumButton(text = "Cancel", onClick = { showAddFriend = false }, style = PremiumButtonStyle.Plain)
        }
    }

    if (showAddExpense) {
        AddExpenseSheet(
            friends = overview.friends,
            currency = currency,
            onDismiss = { showAddExpense = false },
            onSave = { desc, total, paidBy, mode, shares ->
                viewModel.addExpense(desc, total, paidBy, mode, shares)
                showAddExpense = false
            }
        )
    }

    settleTarget?.let { b ->
        if (abs(b.amount) < 0.005) {
            PremiumConfirmSheet(
                title = "All settled",
                message = "You and ${b.friend.name} are even.",
                confirmText = "OK",
                danger = false,
                icon = Icons.Default.CheckCircle,
                onConfirm = { settleTarget = null },
                onDismiss = { settleTarget = null }
            )
        } else {
            var amountText by remember(b) { mutableStateOf(String.format(Locale.US, "%.2f", abs(b.amount))) }
            val amount = amountText.toDoubleOrNull() ?: 0.0
            PremiumSheet(onDismiss = { settleTarget = null }) {
                SheetHeader(
                    title = "Settle up with ${b.friend.name}",
                    subtitle = if (b.amount > 0) "${b.friend.name} pays you back." else "You pay ${b.friend.name}."
                )
                PremiumField(
                    label = "Amount ($currency)",
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    keyboardType = KeyboardType.Decimal,
                    prefix = currency,
                    large = true
                )
                Spacer(Modifier.height(18.dp))
                PremiumButton(
                    text = "Settle",
                    enabled = amount > 0,
                    onClick = {
                        viewModel.settleUp(b.friend.id, amount, b.amount)
                        settleTarget = null
                    }
                )
                PremiumButton(text = "Cancel", onClick = { settleTarget = null }, style = PremiumButtonStyle.Plain)
            }
        }
    }

    deleteFriendTarget?.let { f ->
        PremiumConfirmSheet(
            title = "Remove ${f.name}?",
            message = "This also removes the shared expenses ${f.name} paid for and their settlements.",
            confirmText = "Remove",
            icon = Icons.Default.Delete,
            onConfirm = {
                viewModel.deleteFriend(f.id)
                deleteFriendTarget = null
            },
            onDismiss = { deleteFriendTarget = null }
        )
    }
}

@Composable
private fun FriendRow(
    balance: FriendBalance,
    currency: String,
    showDivider: Boolean,
    onSettle: () -> Unit,
    onRemove: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val separator = scheme.outlineVariant
    val inset = with(androidx.compose.ui.platform.LocalDensity.current) { 70.dp.toPx() }
    val amount = balance.amount
    val line = when {
        amount > 0.005 -> "owes you ${money(currency, amount)}"
        amount < -0.005 -> "you owe ${money(currency, -amount)}"
        else -> "settled up"
    }
    val lineColor = when {
        amount > 0.005 -> IncomeGreen
        amount < -0.005 -> WarningAmber
        else -> scheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (showDivider) it.hairlineBottom(separator, inset) else it }
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            .testTag("split_balance_${balance.friend.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(scheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = balance.friend.name.trim().take(1).uppercase().ifEmpty { "?" },
                style = MaterialTheme.typography.titleMedium,
                color = scheme.primary
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = balance.friend.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1
            )
            Text(text = line, style = MaterialTheme.typography.bodySmall, color = lineColor)
        }
        if (abs(amount) >= 0.005) {
            Text(
                text = "Settle up",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(scheme.primary.copy(alpha = 0.14f))
                    .pressable(pressedScale = 0.96f, onClick = onSettle)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        } else {
            Icon(Icons.Default.CheckCircle, contentDescription = "Settled", tint = IncomeGreen, modifier = Modifier.size(22.dp))
        }
        PremiumOverflowMenu(contentDescription = "Options for ${balance.friend.name}") { dismiss ->
            PremiumMenuItem("Remove friend", Icons.Default.Delete, danger = true, onClick = { dismiss(); onRemove() })
        }
    }
}

@Composable
private fun ExpenseRow(
    expense: SplitExpense,
    currency: String,
    paidBy: String,
    showDivider: Boolean,
    onDelete: () -> Unit
) {
    PremiumRow(
        title = expense.description.ifBlank { "Shared expense" },
        subtitle = "$paidBy paid · ${expense.shares.size} people · ${shortDate(expense.dateTime)}",
        icon = Icons.Default.Receipt,
        showDivider = showDivider,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = money(currency, expense.totalAmount),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).asAmount(),
                    color = MaterialTheme.colorScheme.onSurface
                )
                PremiumOverflowMenu(contentDescription = "Options for ${expense.description.ifBlank { "shared expense" }}") { dismiss ->
                    PremiumMenuItem("Delete expense", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDelete() })
                }
            }
        }
    )
}

@Composable
private fun SettlementRow(
    settlement: SplitSettlement,
    who: String,
    currency: String,
    showDivider: Boolean,
    onDelete: () -> Unit
) {
    PremiumRow(
        title = if (settlement.friendPaidMe) "$who paid you" else "You paid $who",
        subtitle = "Settlement · ${shortDate(settlement.dateTime)}",
        icon = Icons.Default.SwapHoriz,
        accent = IncomeGreen,
        showDivider = showDivider,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = money(currency, settlement.amount),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).asAmount(),
                    color = MaterialTheme.colorScheme.onSurface
                )
                PremiumOverflowMenu(contentDescription = "Options for settlement") { dismiss ->
                    PremiumMenuItem("Delete settlement", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDelete() })
                }
            }
        }
    )
}

/** Add a shared expense: who paid, how to split (equal / by amount / by percent) and between whom. */
@Composable
private fun AddExpenseSheet(
    friends: List<SplitFriend>,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (String, Double, Long?, SplitMode, List<SplitShare>) -> Unit
) {
    var description by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var paidBy by remember { mutableStateOf<Long?>(null) } // null = me
    var mode by remember { mutableStateOf(SplitMode.EQUAL) }
    // participants: key -1 = me, otherwise friend id
    val included = remember { mutableStateMapOf<Long, Boolean>().apply { put(-1L, true); friends.forEach { put(it.id, true) } } }
    val entered = remember { mutableStateMapOf<Long, String>() }
    val total = totalText.toDoubleOrNull() ?: 0.0
    val participants: List<Long?> = buildList {
        if (included[-1L] == true) add(null)
        friends.forEach { if (included[it.id] == true) add(it.id) }
    }
    fun key(id: Long?) = id ?: -1L

    val shares: List<SplitShare>? = when {
        total <= 0 || participants.isEmpty() -> null
        mode == SplitMode.EQUAL -> SplitMath.equalShares(total, participants)
        mode == SplitMode.AMOUNT -> {
            val list = participants.map { SplitShare(it, entered[key(it)]?.toDoubleOrNull() ?: 0.0) }
            if (abs(list.sumOf { it.amount } - total) < 0.01) list else null
        }
        else -> {
            val pcts = participants.map { it to (entered[key(it)]?.toDoubleOrNull() ?: 0.0) }
            if (abs(pcts.sumOf { it.second } - 100.0) < 0.01) SplitMath.percentShares(total, pcts) else null
        }
    }
    val hint: String? = when {
        total <= 0 -> null
        participants.isEmpty() -> "Pick at least one person."
        mode == SplitMode.AMOUNT -> {
            val sum = participants.sumOf { entered[key(it)]?.toDoubleOrNull() ?: 0.0 }
            if (abs(sum - total) < 0.01) null else "Amounts add up to ${money(currency, sum)}, need ${money(currency, total)}."
        }
        mode == SplitMode.PERCENT -> {
            val sum = participants.sumOf { entered[key(it)]?.toDoubleOrNull() ?: 0.0 }
            if (abs(sum - 100.0) < 0.01) null else "Percentages add up to ${String.format(Locale.US, "%.1f", sum)}%, need 100%."
        }
        else -> null
    }
    val modes = SplitMode.values().toList()
    val modeLabels = listOf("Equal", "By amount", "By %")

    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(title = "Add shared expense", subtitle = "Choose who paid and how to split it.")
        PremiumField(
            label = "What was it for?",
            value = description,
            onValueChange = { description = it },
            placeholder = "e.g. Dinner"
        )
        Spacer(Modifier.height(12.dp))
        PremiumField(
            label = "Total ($currency)",
            value = totalText,
            onValueChange = { totalText = it.filter { c -> c.isDigit() || c == '.' } },
            placeholder = "0",
            keyboardType = KeyboardType.Decimal,
            prefix = currency,
            large = true
        )

        Text(
            "Paid by",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectChip(text = "You", selected = paidBy == null, onClick = { paidBy = null })
            friends.forEach { f -> SelectChip(text = f.name, selected = paidBy == f.id, onClick = { paidBy = f.id }) }
        }

        Text(
            "Split",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
        )
        AppleSegmentedControl(
            options = modeLabels,
            selectedIndex = modes.indexOf(mode),
            onSelect = { mode = modes[it] }
        )

        Spacer(Modifier.height(10.dp))
        val everyone: List<Pair<Long?, String>> = listOf<Pair<Long?, String>>(null to "You") + friends.map { it.id to it.name }
        everyone.forEach { (id, name) ->
            val on = included[key(id)] == true
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(1.5.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                        .pressable(pressedScale = 0.9f, onClick = { included[key(id)] = !on }),
                    contentAlignment = Alignment.Center
                ) {
                    if (on) Icon(Icons.Default.Check, contentDescription = "Included", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                if (on) {
                    when (mode) {
                        SplitMode.EQUAL -> {
                            val s = shares?.firstOrNull { it.friendId == id }
                            if (s != null) {
                                Text(money(currency, s.amount), style = MaterialTheme.typography.bodyMedium.asAmount(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        else -> MiniInput(
                            value = entered[key(id)] ?: "",
                            onValueChange = { entered[key(id)] = it.filter { c -> c.isDigit() || c == '.' } },
                            suffix = if (mode == SplitMode.PERCENT) "%" else currency
                        )
                    }
                }
            }
        }
        if (hint != null) {
            Text(
                text = hint,
                color = ExpenseRed,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        PremiumButton(
            text = "Add expense",
            enabled = shares != null,
            onClick = { shares?.let { onSave(description, total, paidBy, mode, it) } }
        )
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}

/** Compact number input used beside each person in "By amount" and "By %". */
@Composable
private fun MiniInput(value: String, onValueChange: (String) -> Unit, suffix: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .width(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.background)
            .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface, textAlign = TextAlign.End),
            cursorBrush = SolidColor(scheme.primary),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Text(suffix, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}
