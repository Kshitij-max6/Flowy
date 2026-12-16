package com.example.feature.search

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.EmptyState
import com.example.core.ui.PremiumGroup
import com.example.core.ui.PremiumRow
import com.example.core.ui.RoundBackButton
import com.example.core.ui.StatusChip
import com.example.core.ui.TransactionItemRow
import com.example.core.ui.premiumEntrance
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.Account
import com.example.domain.model.Category
import com.example.domain.model.CreditCard
import com.example.domain.model.GoalDetail
import com.example.domain.model.Loan
import com.example.domain.model.RecurringDetail
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.pressable

// =============================================================================
// GLOBAL SEARCH (premium redesign)
//   * round back button + a calm search field (focused on arrival, outline turns accent)
//   * empty query: recent searches in one group; results: one inset group per record type
//   * transactions keep the shared transaction row so they look the same everywhere
// The query, debounce, recents and routing are unchanged; this file only presents them.
// =============================================================================

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToTransactionDetail: (Long) -> Unit,
    onNavigateToAccounts: () -> Unit,
    onNavigateToRecurring: () -> Unit,
    onNavigateToGoals: () -> Unit,
    onNavigateToCreditCards: () -> Unit,
    onNavigateToLoans: () -> Unit,
    modifier: Modifier = Modifier
) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val currency = settings.defaultCurrency

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .testTag("search_screen")
    ) {
        // ---- Top: back + field ---------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundBackButton(onClick = onNavigateBack, modifier = Modifier.testTag("search_back_button"))
            Spacer(Modifier.width(6.dp))
            SearchField(
                query = searchQuery,
                onQueryChange = viewModel::onQueryChange,
                onClear = viewModel::clearQuery,
                onSearch = {
                    viewModel.recordSearch(searchQuery)
                    focusManager.clearFocus()
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (searchQuery.isBlank()) {
            // ---- Empty query: recents -------------------------------------------------------------
            if (recentSearches.isEmpty()) {
                EmptyState(
                    title = "Search everything",
                    subtitle = "Transactions, accounts, categories, bills, goals, cards and loans. It all stays on your phone.",
                    icon = Icons.Default.Search,
                    modifier = Modifier.padding(top = 48.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    item {
                        PremiumGroup(
                            header = "Recent searches",
                            footer = "Search looks through every record on this phone.",
                            topSpace = 12.dp
                        ) {
                            recentSearches.forEach { recent ->
                                PremiumRow(
                                    title = recent.query,
                                    icon = Icons.Default.History,
                                    showChevron = false,
                                    modifier = Modifier.testTag("recent_search_item_${recent.query}"),
                                    onClick = {
                                        viewModel.selectRecentSearch(recent.query)
                                        focusManager.clearFocus()
                                    },
                                    trailing = {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .pressable(pressedScale = 0.9f, onClick = { viewModel.deleteRecentSearch(recent.query) }),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Remove ${recent.query}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                )
                            }
                            PremiumRow(
                                title = "Clear all",
                                showDivider = false,
                                titleColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("clear_recent_searches_button"),
                                onClick = viewModel::clearAllRecentSearches,
                                showChevron = false
                            )
                        }
                    }
                }
            }
        } else if (searchResults.isEmpty) {
            // ---- No results -------------------------------------------------------------------------
            EmptyState(
                title = "No results",
                subtitle = "Nothing matches \"$searchQuery\". Try a shorter word, a merchant or an account name.",
                icon = Icons.Default.SearchOff,
                modifier = Modifier.padding(top = 48.dp)
            )
        } else {
            // ---- Results ----------------------------------------------------------------------------
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item {
                    Text(
                        text = if (searchResults.totalResultCount == 1) "1 result" else "${searchResults.totalResultCount} results",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 38.dp, top = 8.dp)
                    )
                }

                // Transactions
                if (searchResults.transactions.isNotEmpty()) {
                    item { ResultHeader("Transactions", searchResults.transactions.size) }
                    items(searchResults.transactions, key = { "tx_${it.transaction.id}" }) { detail ->
                        TransactionItemRow(
                            item = detail,
                            currencySymbol = currency,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                            onClick = { onNavigateToTransactionDetail(detail.transaction.id) }
                        )
                    }
                }

                // Accounts
                if (searchResults.accounts.isNotEmpty()) {
                    item {
                        PremiumGroup(header = "Accounts  ·  ${searchResults.accounts.size}") {
                            val list = searchResults.accounts
                            list.forEachIndexed { i, account ->
                                AccountSearchResultItem(account, currency, showDivider = i < list.lastIndex, onClick = onNavigateToAccounts)
                            }
                        }
                    }
                }

                // Categories
                if (searchResults.categories.isNotEmpty()) {
                    item {
                        PremiumGroup(header = "Categories  ·  ${searchResults.categories.size}") {
                            val list = searchResults.categories
                            list.forEachIndexed { i, category ->
                                CategorySearchResultItem(category, showDivider = i < list.lastIndex)
                            }
                        }
                    }
                }

                // Subscriptions and recurring
                if (searchResults.subscriptions.isNotEmpty()) {
                    item {
                        PremiumGroup(header = "Subscriptions & recurring  ·  ${searchResults.subscriptions.size}") {
                            val list = searchResults.subscriptions
                            list.forEachIndexed { i, rec ->
                                RecurringSearchResultItem(rec, currency, showDivider = i < list.lastIndex, onClick = onNavigateToRecurring)
                            }
                        }
                    }
                }

                // Goals
                if (searchResults.goals.isNotEmpty()) {
                    item {
                        PremiumGroup(header = "Financial goals  ·  ${searchResults.goals.size}") {
                            val list = searchResults.goals
                            list.forEachIndexed { i, goal ->
                                GoalSearchResultItem(goal, currency, showDivider = i < list.lastIndex, onClick = onNavigateToGoals)
                            }
                        }
                    }
                }

                // Credit cards
                if (searchResults.creditCards.isNotEmpty()) {
                    item {
                        PremiumGroup(header = "Credit cards  ·  ${searchResults.creditCards.size}") {
                            val list = searchResults.creditCards
                            list.forEachIndexed { i, card ->
                                CreditCardSearchResultItem(card, currency, showDivider = i < list.lastIndex, onClick = onNavigateToCreditCards)
                            }
                        }
                    }
                }

                // Loans
                if (searchResults.loans.isNotEmpty()) {
                    item {
                        PremiumGroup(header = "Loans & borrowing  ·  ${searchResults.loans.size}") {
                            val list = searchResults.loans
                            list.forEachIndexed { i, loan ->
                                LoanSearchResultItem(loan, currency, showDivider = i < list.lastIndex, onClick = onNavigateToLoans)
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Field
// -----------------------------------------------------------------------------

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(18.dp)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), shape)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .testTag("search_input_field"),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search transactions, accounts, bills",
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                    inner()
                }
            }
        )
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pressable(pressedScale = 0.9f, onClick = onClear)
                    .testTag("search_clear_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape).background(scheme.onSurfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = scheme.surface, modifier = Modifier.size(13.dp))
                }
            }
        } else {
            Spacer(Modifier.width(10.dp))
        }
    }
}

@Composable
private fun ResultHeader(title: String, count: Int) {
    Text(
        text = "$title  ·  $count",
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 38.dp, top = 24.dp, bottom = 5.dp)
    )
}

private fun titleCase(raw: String): String =
    raw.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun AmountText(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(text = text, style = financialAmountStyle(fontSize = 16.sp), color = color, maxLines = 1)
}

// -----------------------------------------------------------------------------
// Result rows (public names kept)
// -----------------------------------------------------------------------------

@Composable
fun AccountSearchResultItem(
    account: Account,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    PremiumRow(
        title = account.name,
        subtitle = titleCase(account.type.name),
        icon = CategoryIconHelper.getIconByName(account.iconName),
        showDivider = showDivider,
        showChevron = false,
        onClick = onClick,
        modifier = modifier.testTag("account_search_item_${account.id}"),
        trailing = {
            AmountText(
                CurrencyFormatter.format(account.balance, currencySymbol),
                if (account.balance >= 0) MaterialTheme.colorScheme.onSurface else ExpenseRed
            )
        }
    )
}

@Composable
fun CategorySearchResultItem(
    category: Category,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val expense = category.type.name == "EXPENSE"
    PremiumRow(
        title = category.name,
        icon = CategoryIconHelper.getIconByName(category.iconName),
        showDivider = showDivider,
        modifier = modifier.testTag("category_search_item_${category.id}"),
        trailing = {
            StatusChip(
                text = titleCase(category.type.name),
                color = if (expense) ExpenseRed else IncomeGreen
            )
        }
    )
}

@Composable
fun RecurringSearchResultItem(
    item: RecurringDetail,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    PremiumRow(
        title = item.recurring.name,
        subtitle = "${titleCase(item.recurring.frequency.name)}  ·  Due ${DateUtils.formatDate(item.recurring.nextExecutionDate)}",
        icon = Icons.Default.SwapHoriz,
        showDivider = showDivider,
        showChevron = false,
        onClick = onClick,
        modifier = modifier.testTag("recurring_search_item_${item.recurring.id}"),
        trailing = { AmountText(CurrencyFormatter.format(item.recurring.amount, currencySymbol)) }
    )
}

@Composable
fun GoalSearchResultItem(
    goal: GoalDetail,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val pct = if (goal.goal.targetAmount > 0) ((goal.goal.currentAmount / goal.goal.targetAmount) * 100).toInt() else 0
    PremiumRow(
        title = goal.goal.name,
        subtitle = "$pct% of ${CurrencyFormatter.format(goal.goal.targetAmount, currencySymbol)}",
        icon = CategoryIconHelper.getIconByName(goal.goal.iconName),
        showDivider = showDivider,
        showChevron = false,
        onClick = onClick,
        modifier = modifier.testTag("goal_search_item_${goal.goal.id}"),
        trailing = { AmountText(CurrencyFormatter.format(goal.goal.currentAmount, currencySymbol)) }
    )
}

@Composable
fun CreditCardSearchResultItem(
    card: CreditCard,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    PremiumRow(
        title = card.name,
        subtitle = listOf(card.bankName, card.cardNumberMasked).filter { it.isNotBlank() }.joinToString("  ·  "),
        icon = Icons.Default.CreditCard,
        showDivider = showDivider,
        showChevron = false,
        onClick = onClick,
        modifier = modifier.testTag("card_search_item_${card.id}"),
        trailing = { AmountText(CurrencyFormatter.format(card.outstandingBalance, currencySymbol), ExpenseRed) }
    )
}

@Composable
fun LoanSearchResultItem(
    loan: Loan,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    PremiumRow(
        title = loan.name,
        subtitle = "${loan.lender}  ·  ${titleCase(loan.loanType.name)}",
        icon = Icons.Default.ReceiptLong,
        showDivider = showDivider,
        showChevron = false,
        onClick = onClick,
        modifier = modifier.testTag("loan_search_item_${loan.id}"),
        trailing = { AmountText(CurrencyFormatter.format(loan.remainingBalance, currencySymbol), ExpenseRed) }
    )
}
