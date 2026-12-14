package com.example.feature.books

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AppleSegmentedControl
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
import com.example.core.ui.SheetHeader
import com.example.core.ui.StatusChip
import com.example.core.ui.premiumEntrance
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.ExpenseBook
import com.example.domain.model.ExpenseBookSummary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable

// =============================================================================
// EXPENSE BOOKS: premium redesign (full-width list layout)
//   * summary card, Active / Archived control, one card per book in its own colour
//   * the ⋯ menu keeps Quick Add Expense, Set as Default, Edit, Archive and Delete
//   * the book form is a sheet with an icon grid, colour swatches and the default switch
// getBookIcon / parseColorSafe stay public: other screens use them.
// =============================================================================

private val BOOK_COLORS = listOf(
    "#E5C378", // Gold
    "#38BDF8", // Sky Blue
    "#00E599", // Mint Emerald
    "#A78BFA", // Purple
    "#F43F5E", // Rose Coral
    "#FB923C", // Sunset Orange
    "#34D399", // Teal
    "#818CF8", // Indigo
    "#FBBF24", // Amber
    "#94A3B8"  // Slate
)

private val BOOK_ICONS = listOf(
    "Wallet" to Icons.Default.Wallet,
    "Flight" to Icons.Default.Flight,
    "Home" to Icons.Default.Home,
    "Work" to Icons.Default.BusinessCenter,
    "Shopping" to Icons.Default.ShoppingCart,
    "Car" to Icons.Default.DirectionsCar,
    "Health" to Icons.Default.Favorite,
    "School" to Icons.Default.School,
    "Star" to Icons.Default.Star,
    "Gift" to Icons.Default.CardGiftcard
)

fun getBookIcon(name: String): ImageVector {
    return BOOK_ICONS.find { it.first.equals(name, ignoreCase = true) }?.second ?: Icons.Default.MenuBook
}

fun parseColorSafe(hex: String, fallback: Color = RoyalGold): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        fallback
    }
}

@Composable
fun ExpenseBooksScreen(
    viewModel: ExpenseBooksViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToBookDetail: (Long) -> Unit,
    onNavigateToAddTransactionWithBook: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currency = uiState.userSettings?.defaultCurrency ?: "₹"
    var selectedTab by remember { mutableStateOf(0) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var bookToEdit by remember { mutableStateOf<ExpenseBook?>(null) }
    var bookToDelete by remember { mutableStateOf<ExpenseBook?>(null) }

    val activeSummaries = uiState.summaries.filter { !it.book.isArchived }
    val archivedSummaries = uiState.summaries.filter { it.book.isArchived }
    val shown = if (selectedTab == 0) activeSummaries else archivedSummaries
    val totalSpent = activeSummaries.sumOf { it.totalExpense }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("expense_books_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            PremiumTopBar(
                onBack = onNavigateBack,
                backTag = "expense_books_back_button",
                action = {
                    PremiumPillButton(
                        text = "New Book",
                        onClick = {
                            bookToEdit = null
                            showAddEditDialog = true
                        },
                        modifier = Modifier.testTag("add_expense_book_fab")
                    )
                }
            )
        }
        item { PremiumTitle(title = "Expense Books", subtitle = "Separate ledgers for trips, projects & business") }

        item {
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .premiumEntrance(0)
                    .testTag("books_summary_banner"),
                corner = 26.dp
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 20.dp)) {
                        Text("Total active ledgers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = activeSummaries.size.toString(),
                            style = MaterialTheme.typography.headlineMedium.asAmount(),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(48.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                            .align(Alignment.CenterVertically)
                    )
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 20.dp)) {
                        Text("Active spending", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CurrencyFormatter.format(totalSpent, currency),
                            style = MaterialTheme.typography.headlineMedium.asAmount(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        item {
            Box(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)) {
                AppleSegmentedControl(
                    options = listOf("Active (${activeSummaries.size})", "Archived (${archivedSummaries.size})"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    testTags = listOf("books_tab_active", "books_tab_archived")
                )
            }
        }

        if (shown.isEmpty()) {
            item {
                EmptyState(
                    title = if (selectedTab == 0) "No Active Books" else "No Archived Books",
                    subtitle = if (selectedTab == 0) {
                        "Create a separate ledger for a trip, a project or your business."
                    } else {
                        "Books you archive appear here."
                    },
                    icon = Icons.Default.MenuBook
                )
            }
        } else {
            items(shown, key = { it.book.id }) { summary ->
                BookCard(
                    summary = summary,
                    currency = currency,
                    totalAll = totalSpent,
                    onClick = { onNavigateToBookDetail(summary.book.id) },
                    onQuickAdd = { onNavigateToAddTransactionWithBook(summary.book.id) },
                    onSetDefault = { viewModel.setDefaultBook(summary.book.id) },
                    onEdit = {
                        bookToEdit = summary.book
                        showAddEditDialog = true
                    },
                    onToggleArchive = { viewModel.toggleArchive(summary.book) },
                    onDelete = { bookToDelete = summary.book },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
    }

    if (showAddEditDialog) {
        BookFormSheet(
            book = bookToEdit,
            currency = currency,
            onDismiss = {
                showAddEditDialog = false
                bookToEdit = null
            },
            onSave = { name, desc, iconName, colorHex, budget, isDef ->
                val editing = bookToEdit
                if (editing == null) {
                    viewModel.addBook(name, desc, iconName, colorHex, budget, isDef)
                } else {
                    viewModel.updateBook(
                        editing.copy(
                            name = name,
                            description = desc,
                            iconName = iconName,
                            colorHex = colorHex,
                            budget = budget,
                            isDefault = isDef,
                            updatedAt = System.currentTimeMillis()
                        ),
                        setAsDefault = isDef
                    )
                }
                showAddEditDialog = false
                bookToEdit = null
            }
        )
    }

    bookToDelete?.let { book ->
        PremiumConfirmSheet(
            title = "Delete Expense Book",
            message = "Are you sure you want to delete '${book.name}'? Existing transactions will remain in the database but will be detached from this book.",
            confirmText = "Delete",
            icon = Icons.Default.Delete,
            onConfirm = {
                viewModel.deleteBook(book)
                bookToDelete = null
            },
            onDismiss = { bookToDelete = null }
        )
    }
}

@Composable
private fun BookCard(
    summary: ExpenseBookSummary,
    currency: String,
    totalAll: Double,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val book = summary.book
    val color = parseColorSafe(book.colorHex)
    val hasBudget = book.budget > 0.0
    val barFraction = if (hasBudget) summary.budgetProgress.coerceIn(0f, 1f)
    else if (totalAll > 0.0) (summary.totalExpense / totalAll).toFloat().coerceIn(0f, 1f) else 0f
    val barColor = if (hasBudget && summary.budgetProgress >= 1f) ExpenseRed else if (hasBudget && summary.budgetProgress >= 0.85f) WarningAmber else color

    PremiumCard(
        modifier = modifier.fillMaxWidth().testTag("expense_book_card_${book.id}"),
        corner = 22.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(color.copy(alpha = 0.16f))
                        .border(0.5.dp, color.copy(alpha = 0.32f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(getBookIcon(book.iconName), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = book.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (book.isDefault) {
                            Spacer(Modifier.width(7.dp))
                            StatusChip(text = "DEFAULT", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (book.description.isNotBlank()) {
                        Text(
                            text = book.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.format(summary.totalExpense, currency),
                        style = MaterialTheme.typography.titleMedium.asAmount(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text("Total Spent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PremiumOverflowMenu(
                    contentDescription = "Options for ${book.name}",
                    modifier = Modifier.testTag("book_menu_button_${book.id}")
                ) { dismiss ->
                    PremiumMenuItem("Quick Add Expense", Icons.Default.Bolt, onClick = { dismiss(); onQuickAdd() })
                    if (!book.isDefault) {
                        PremiumMenuItem("Set as Default", Icons.Default.Star, onClick = { dismiss(); onSetDefault() })
                    }
                    PremiumMenuItem("Edit Book", Icons.Default.Edit, onClick = { dismiss(); onEdit() })
                    PremiumMenuItem(
                        text = if (book.isArchived) "Unarchive" else "Archive",
                        icon = if (book.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                        onClick = { dismiss(); onToggleArchive() }
                    )
                    PremiumMenuItem("Delete Book", Icons.Default.Delete, danger = true, onClick = { dismiss(); onDelete() })
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(barFraction)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
            Text(
                text = buildString {
                    if (hasBudget) append("Budget: ${CurrencyFormatter.format(book.budget, currency)} • ${(summary.budgetProgress * 100).toInt()}% used • ")
                    append("${summary.transactionCount} transactions")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** New / edit book as a bottom sheet: name, description, budget, icon grid, colour swatches, default switch. */
@Composable
private fun BookFormSheet(
    book: ExpenseBook?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Double, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(book?.name ?: "") }
    var description by remember { mutableStateOf(book?.description ?: "") }
    var budgetText by remember { mutableStateOf(if ((book?.budget ?: 0.0) > 0.0) book!!.budget.toString().removeSuffix(".0") else "") }
    var iconName by remember { mutableStateOf(book?.iconName ?: BOOK_ICONS.first().first) }
    var colorHex by remember { mutableStateOf(book?.colorHex ?: BOOK_COLORS.first()) }
    var isDefault by remember { mutableStateOf(book?.isDefault ?: false) }
    var showError by remember { mutableStateOf(false) }
    val accent = parseColorSafe(colorHex)

    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = if (book == null) "New Book" else "Edit Book",
            subtitle = "A separate ledger for a trip, project or business."
        )
        PremiumField(
            label = "Book Name *",
            value = name,
            onValueChange = {
                name = it
                showError = false
            },
            placeholder = "e.g. Goa Trip",
            isError = showError && name.isBlank(),
            modifier = Modifier.testTag("book_name_input")
        )
        if (showError && name.isBlank()) {
            Text(
                text = "Name is required",
                color = ExpenseRed,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        PremiumField(
            label = "Description (Optional)",
            value = description,
            onValueChange = { description = it },
            placeholder = "What is this book for?",
            modifier = Modifier.testTag("book_description_input")
        )
        Spacer(Modifier.height(12.dp))
        PremiumField(
            label = "Budget (Optional, $currency)",
            value = budgetText,
            onValueChange = { budgetText = it.filter { c -> c.isDigit() || c == '.' } },
            placeholder = "0",
            keyboardType = KeyboardType.Decimal,
            prefix = currency,
            modifier = Modifier.testTag("book_budget_input")
        )

        Text(
            text = "SELECT ICON",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BOOK_ICONS.chunked(5).forEach { rowIcons ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    rowIcons.forEach { (iconKey, icon) ->
                        val selected = iconKey == iconName
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(shape)
                                .background(if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.background)
                                .border(1.5.dp, if (selected) accent else Color.Transparent, shape)
                                .pressable(pressedScale = 0.94f, onClick = { iconName = iconKey }),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = iconKey, tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }

        Text(
            text = "THEME COLOR",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BOOK_COLORS.chunked(5).forEach { rowColors ->
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    rowColors.forEach { hex ->
                        val c = parseColorSafe(hex)
                        val selected = hex == colorHex
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selected) 3.dp else 0.5.dp,
                                    color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .pressable(pressedScale = 0.92f, onClick = { colorHex = hex }),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp, start = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Set as Default Book",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Auto-selected for new transactions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PremiumSwitch(checked = isDefault, onCheckedChange = { isDefault = it })
        }
        Spacer(Modifier.height(16.dp))
        PremiumButton(
            text = "Save book",
            onClick = {
                if (name.isBlank()) {
                    showError = true
                } else {
                    onSave(name.trim(), description.trim(), iconName, colorHex, budgetText.toDoubleOrNull() ?: 0.0, isDefault)
                }
            },
            modifier = Modifier.testTag("save_book_button")
        )
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}
