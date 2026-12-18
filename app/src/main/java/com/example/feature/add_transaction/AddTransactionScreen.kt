package com.example.feature.add_transaction

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.ui.AppleSegmentedControl
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumField
import com.example.core.ui.PremiumSheet
import com.example.core.ui.SheetHeader
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.domain.model.CategoryType
import com.example.domain.model.TransactionType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferCyan
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable
import java.util.Calendar
import java.util.Locale

// =============================================================================
// ADD / EDIT TRANSACTION (premium redesign, approved preview)
//   * the same flow and order as before, in compact premium styling:
//     quick fill, type, amount, description (+ voice), pay-from, main category (one scrolling row),
//     subcategory card, expense book, date and time, receipt
//   * a bar pinned to the bottom with a one-line summary and the Save button
//   * custom category creation is now a bottom sheet
// Everything the screen did still works (voice, quick fill, merchant suggestions, transfers,
// multi-entry, receipt scan, categories). Only the look and layout changed; the ViewModel is
// untouched. Pay-from chips show names only (no balances), as requested.
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTransactionScreen(
    viewModel: AddTransactionViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var showFullImageDialog by remember { mutableStateOf(false) }
    var categorySearchOpen by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onReceiptImageSelected(context, uri)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.applyVoiceInput(spoken)
            }
        }
    }

    val launchVoiceRecognizer = {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say description or expense details (e.g. 'Coffee with friends' or 'Spent 450 on groceries')")
            }
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            // Handled gracefully if speech recognition intent is not present
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is AddTransactionEvent.SaveSuccess -> onNavigateBack()
            }
        }
    }

    val isEdit = uiState.editId > 0
    val isTransfer = uiState.selectedType == TransactionType.TRANSFER
    val targetCatType = if (uiState.selectedType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val allRelevantCategories = uiState.categories.filter { it.type == targetCatType }
    val parentCategories = allRelevantCategories.filter { it.parentCategoryId == null || it.parentCategoryId == 0L }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .imePadding()
            .testTag("add_transaction_screen")
    ) {
        // ---- Header -----------------------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(scheme.surface)
                    .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), CircleShape)
                    .pressable(pressedScale = 0.92f, onClick = onNavigateBack)
                    .testTag("add_tx_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (isEdit) "Edit transaction" else "New transaction",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurface
            )
        }

        // ---- Form -------------------------------------------------------------------------------
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 2.dp)
        ) {
            // Quick fill (add mode only)
            if (!isEdit && (uiState.quickAddSuggestions.frequentPatterns.isNotEmpty() || uiState.quickAddSuggestions.lastTransaction != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.quickAddSuggestions.lastTransaction != null) {
                        QuickChip(
                            text = "Repeat last",
                            icon = Icons.Default.ContentCopy,
                            highlighted = true,
                            onClick = { viewModel.onDuplicateLastTransaction() },
                            modifier = Modifier.testTag("duplicate_last_button")
                        )
                    }
                    uiState.quickAddSuggestions.frequentPatterns.forEach { pattern ->
                        QuickChip(
                            text = "${pattern.title} ${CurrencyFormatter.format(pattern.amount, uiState.defaultCurrency)}",
                            icon = CategoryIconHelper.getIconByName(pattern.categoryIcon),
                            onClick = { viewModel.onQuickFillPattern(pattern) },
                            modifier = Modifier.testTag("frequent_pattern_${pattern.title}")
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Type
            val transactionTypes = TransactionType.values().toList()
            AppleSegmentedControl(
                options = transactionTypes.map { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                selectedIndex = transactionTypes.indexOf(uiState.selectedType).coerceAtLeast(0),
                onSelect = { viewModel.onTypeSelected(transactionTypes[it]) },
                testTags = transactionTypes.map { "type_selector_${it.name.lowercase()}" }
            )
            Spacer(Modifier.height(14.dp))

            // Amount
            SectionLabel("Amount")
            Surface16(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.defaultCurrency,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Normal),
                        color = scheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(
                        value = uiState.amountInput,
                        onValueChange = { viewModel.onAmountChanged(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = (-0.8).sp,
                            color = scheme.onSurface
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("amount_text_field"),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (uiState.amountInput.isEmpty()) {
                                    Text(
                                        text = "0",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 32.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        )
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
                // Multi-currency preview if currency is not INR
                val inputAmt = uiState.amountInput.toDoubleOrNull()
                if (inputAmt != null && inputAmt > 0 && uiState.defaultCurrency != "₹") {
                    val inrEquiv = com.example.core.util.ExchangeRateManager.convert(inputAmt, uiState.defaultCurrency, "₹")
                    Text(
                        text = "≈ ₹${java.text.DecimalFormat("#,##0.00").format(inrEquiv)} INR",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 14.dp, bottom = 9.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            // Description with voice
            SectionLabel("What was this for?") {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(scheme.primary.copy(alpha = 0.14f))
                        .pressable(pressedScale = 0.96f, onClick = { launchVoiceRecognizer() })
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .testTag("voice_description_action_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice dictation", tint = scheme.primary, modifier = Modifier.size(13.dp))
                    Text("Voice add", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium), color = scheme.primary)
                }
            }
            Surface16(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    BasicTextField(
                        value = uiState.noteInput,
                        onValueChange = { viewModel.onNoteChanged(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.weight(1f).testTag("description_text_field"),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (uiState.noteInput.isEmpty()) {
                                    Text(
                                        text = "e.g. Coffee, Dinner, Petrol, Electricity bill",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        maxLines = 1
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    if (uiState.noteInput.isNotBlank()) {
                        Box(
                            modifier = Modifier.size(32.dp).pressable(pressedScale = 0.9f, onClick = { viewModel.onNoteChanged("") }),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear description", tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.14f))
                            .pressable(pressedScale = 0.92f, onClick = { launchVoiceRecognizer() })
                            .testTag("mic_description_field_icon"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Dictate description", tint = scheme.primary, modifier = Modifier.size(15.dp))
                    }
                }
            }
            // Quick item / merchant suggestions
            val defaultQuickSuggestions = listOf("Vegetables", "Groceries", "Coffee & Snacks", "Dinner", "Petrol/Fuel", "Medicine", "Milk & Dairy", "Uber/Cab")
            val quickChips = if (uiState.merchantSuggestions.isNotEmpty()) {
                (uiState.merchantSuggestions + defaultQuickSuggestions).distinct().take(8)
            } else {
                defaultQuickSuggestions
            }
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickChips.forEach { suggestion ->
                    QuickChip(
                        text = suggestion,
                        highlighted = uiState.noteInput.equals(suggestion, ignoreCase = true),
                        onClick = { viewModel.onMerchantSuggestionSelected(suggestion) },
                        modifier = Modifier.testTag("merchant_suggestion_$suggestion")
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            // Account (names only)
            SectionLabel(
                when (uiState.selectedType) {
                    TransactionType.TRANSFER -> "From account"
                    TransactionType.INCOME -> "Deposit to"
                    TransactionType.EXPENSE -> "Pay from"
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                uiState.accounts.forEach { account ->
                    PickChip(
                        text = account.name,
                        selected = uiState.selectedAccountId == account.id,
                        onClick = { viewModel.onAccountSelected(account.id) },
                        modifier = Modifier.testTag("account_chip_${account.id}")
                    )
                }
            }

            if (isTransfer) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("To account")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.accounts.forEach { account ->
                        PickChip(
                            text = account.name,
                            selected = uiState.selectedDestinationAccountId == account.id,
                            accent = TransferCyan,
                            onClick = { viewModel.onDestinationAccountSelected(account.id) },
                            modifier = Modifier.testTag("dest_account_chip_${account.id}")
                        )
                    }
                }
            }

            // Several entries typed as one sentence, e.g. "chai 40 and auto 120 yesterday"
            if (uiState.multiEntryCount >= 2) {
                Spacer(Modifier.height(10.dp))
                PremiumButton(
                    text = "Add ${uiState.multiEntryCount} separate entries from this sentence",
                    onClick = { viewModel.openMultiPreview() },
                    style = PremiumButtonStyle.Tinted,
                    modifier = Modifier.testTag("multi_entry_button")
                )
            }

            // ---- Category (expense and income) ---------------------------------------------------
            if (!isTransfer) {
                Spacer(Modifier.height(14.dp))
                val searchOpen = categorySearchOpen || uiState.categorySearchQuery.isNotBlank()
                val selectedCategory = uiState.categories.firstOrNull { it.id == uiState.selectedCategoryId }

                SectionLabel("Main category") {
                    if (selectedCategory != null && uiState.suggestedCategoryId == selectedCategory.id) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("category_suggested_label")) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Suggested", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = scheme.primary)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    RoundIconButton(
                        icon = Icons.Default.Search,
                        description = "Search categories",
                        active = searchOpen,
                        onClick = {
                            if (searchOpen) {
                                categorySearchOpen = false
                                viewModel.onCategorySearchChanged("")
                            } else {
                                categorySearchOpen = true
                            }
                        },
                        modifier = Modifier.testTag("category_search_toggle")
                    )
                    Spacer(Modifier.width(6.dp))
                    RoundIconButton(
                        icon = Icons.Default.Add,
                        description = "Add custom category",
                        onClick = { viewModel.showAddCategoryDialog(true) },
                        modifier = Modifier.testTag("add_custom_category_button")
                    )
                }

                if (searchOpen) {
                    val focusRequester = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focusRequester.requestFocus() }
                    Surface16(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = uiState.categorySearchQuery,
                                onValueChange = { viewModel.onCategorySearchChanged(it) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, color = scheme.onSurface),
                                cursorBrush = SolidColor(scheme.primary),
                                modifier = Modifier.weight(1f).focusRequester(focusRequester).testTag("category_search_input"),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (uiState.categorySearchQuery.isEmpty()) {
                                            Text(
                                                "Search categories & subcategories",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                                color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                maxLines = 1
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                            if (uiState.categorySearchQuery.isNotBlank()) {
                                Box(
                                    modifier = Modifier.size(34.dp).pressable(pressedScale = 0.9f, onClick = { viewModel.onCategorySearchChanged("") }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (uiState.categorySearchQuery.isNotBlank()) {
                    // Search results across main categories and subcategories
                    val query = uiState.categorySearchQuery.trim().lowercase()
                    val filtered = allRelevantCategories.filter { it.name.lowercase().contains(query) }
                    if (filtered.isEmpty()) {
                        Text(
                            text = "No categories matching \"$query\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filtered.forEach { category ->
                                val parent = if (category.parentCategoryId != null) {
                                    allRelevantCategories.firstOrNull { it.id == category.parentCategoryId }
                                } else null
                                PickChip(
                                    text = if (parent != null) "${parent.name} › ${category.name}" else category.name,
                                    selected = uiState.selectedCategoryId == category.id,
                                    icon = CategoryIconHelper.getIconByName(category.iconName),
                                    onClick = { viewModel.onCategorySelected(category.id) },
                                    modifier = Modifier.testTag("category_chip_${category.id}")
                                )
                            }
                        }
                    }
                } else {
                    // Main categories: one horizontally scrolling row
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        parentCategories.forEach { parent ->
                            val isParentActive = uiState.selectedParentCategoryId == parent.id || uiState.selectedCategoryId == parent.id
                            PickChip(
                                text = parent.name,
                                selected = isParentActive,
                                icon = CategoryIconHelper.getIconByName(parent.iconName),
                                onClick = {
                                    viewModel.onParentCategoryFilterSelected(parent.id)
                                    if (uiState.selectedCategoryId == null || uiState.categories.none { it.id == uiState.selectedCategoryId && it.parentCategoryId == parent.id }) {
                                        viewModel.onCategorySelected(parent.id)
                                    }
                                },
                                modifier = Modifier.testTag("parent_cat_chip_${parent.id}")
                            )
                        }
                    }

                    // Subcategory card for the active main category
                    val activeParentId = uiState.selectedParentCategoryId ?: parentCategories.firstOrNull()?.id
                    val activeParent = parentCategories.firstOrNull { it.id == activeParentId }
                    val subcategories = if (activeParentId != null) {
                        allRelevantCategories.filter { it.parentCategoryId == activeParentId }
                    } else emptyList()
                    if (activeParent != null && subcategories.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        SectionLabel("Subcategory")
                        val pickedSub = subcategories.firstOrNull { it.id == uiState.selectedCategoryId }
                        Surface16(Modifier.fillMaxWidth(), corner = 18.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(scheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconHelper.getIconByName(activeParent.iconName),
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    text = activeParent.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface
                                )
                                if (pickedSub != null) {
                                    Text(
                                        text = "  ›  ${pickedSub.name}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "${subcategories.size + 1} options",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(scheme.surfaceVariant)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PickChip(
                                    text = "General",
                                    selected = uiState.selectedCategoryId == activeParent.id,
                                    solid = true,
                                    onClick = { viewModel.onCategorySelected(activeParent.id) },
                                    modifier = Modifier.testTag("category_chip_${activeParent.id}")
                                )
                                subcategories.forEach { sub ->
                                    PickChip(
                                        text = sub.name,
                                        selected = uiState.selectedCategoryId == sub.id,
                                        solid = true,
                                        onClick = { viewModel.onCategorySelected(sub.id) },
                                        modifier = Modifier.testTag("category_chip_${sub.id}")
                                    )
                                }
                                AddChip(
                                    onClick = {
                                        viewModel.onNewCategoryParentSelected(activeParent.id)
                                        viewModel.showAddCategoryDialog(true)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ---- Expense book ----------------------------------------------------------------------
            if (uiState.books.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("Expense book")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.books.forEach { book ->
                        val bookColor = com.example.feature.books.parseColorSafe(book.colorHex)
                        PickChip(
                            text = book.name,
                            selected = uiState.selectedBookId == book.id,
                            accent = bookColor,
                            icon = com.example.feature.books.getBookIcon(book.iconName),
                            onClick = { viewModel.onBookSelected(book.id) },
                            modifier = Modifier.testTag("expense_book_chip_${book.id}")
                        )
                    }
                }
            }

            // ---- Date and time -----------------------------------------------------------------------
            Spacer(Modifier.height(14.dp))
            SectionLabel("Date & time")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerCard(
                    icon = Icons.Default.CalendarToday,
                    value = DateUtils.formatDate(uiState.selectedTimestamp),
                    caption = "Date",
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = uiState.selectedTimestamp }
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val newCal = Calendar.getInstance().apply {
                                    timeInMillis = uiState.selectedTimestamp
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                }
                                viewModel.onTimestampChanged(newCal.timeInMillis)
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.weight(1f).testTag("date_picker_button")
                )
                PickerCard(
                    icon = Icons.Default.Schedule,
                    value = DateUtils.formatTime(uiState.selectedTimestamp),
                    caption = "Time",
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = uiState.selectedTimestamp }
                        TimePickerDialog(
                            context,
                            { _, hourOfDay, minute ->
                                val newCal = Calendar.getInstance().apply {
                                    timeInMillis = uiState.selectedTimestamp
                                    set(Calendar.HOUR_OF_DAY, hourOfDay)
                                    set(Calendar.MINUTE, minute)
                                }
                                viewModel.onTimestampChanged(newCal.timeInMillis)
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            false
                        ).show()
                    },
                    modifier = Modifier.weight(1f).testTag("time_picker_button")
                )
            }

            // ---- Receipt --------------------------------------------------------------------------------
            Spacer(Modifier.height(14.dp))
            SectionLabel("Receipt") {
                Text("Optional", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = scheme.onSurfaceVariant)
            }
            if (uiState.attachmentUri != null) {
                Surface16(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(scheme.surfaceVariant)
                                .clickable { showFullImageDialog = true }
                                .testTag("receipt_thumbnail_preview")
                        ) {
                            AsyncImage(
                                model = uiState.attachmentUri,
                                contentDescription = "Receipt attachment",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.isScanningReceipt) "Scanning receipt..." else "Receipt attached",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                color = scheme.onSurface
                            )
                            Text(
                                text = uiState.scannedReceiptMessage ?: "Tap the thumbnail to preview",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = if (uiState.isScanningReceipt) scheme.primary else scheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .pressable(pressedScale = 0.9f, onClick = { viewModel.onAttachmentChanged(null) })
                                .testTag("remove_receipt_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove attachment", tint = ExpenseRed, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            } else {
                val dashed = scheme.outline.copy(alpha = 0.55f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(BorderStroke(1.dp, dashed), RoundedCornerShape(14.dp))
                        .pressable(pressedScale = 0.99f, onClick = { photoPickerLauncher.launch("image/*") })
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                        .testTag("add_receipt_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Add receipt or bill photo",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = scheme.onSurface
                    )
                }
            }

            if (uiState.errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = uiState.errorMessage ?: "",
                    color = ExpenseRed,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.testTag("add_transaction_error_text")
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        // ---- Pinned bar: one-line summary and Save --------------------------------------------------
        val selectedCategoryForBar = uiState.categories.firstOrNull { it.id == uiState.selectedCategoryId }
        val parentForBar = selectedCategoryForBar?.parentCategoryId?.takeIf { it != 0L }
            ?.let { pid -> uiState.categories.firstOrNull { it.id == pid } }
        val categoryText = when {
            isTransfer || selectedCategoryForBar == null -> null
            parentForBar != null -> "${parentForBar.name} › ${selectedCategoryForBar.name}"
            else -> selectedCategoryForBar.name
        }
        val fromName = uiState.accounts.firstOrNull { it.id == uiState.selectedAccountId }?.name
        val toName = uiState.accounts.firstOrNull { it.id == uiState.selectedDestinationAccountId }?.name
        val accountText = if (isTransfer && fromName != null && toName != null) "$fromName → $toName" else fromName
        val amountText = uiState.amountInput.takeIf { it.isNotBlank() }?.let { "${uiState.defaultCurrency}$it" }
        val summary = listOfNotNull(amountText, categoryText, accountText, DateUtils.formatDate(uiState.selectedTimestamp))
            .joinToString("  ·  ")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.background)
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant)
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 9.dp, bottom = 6.dp)
            )
            PremiumButton(
                text = when {
                    isEdit -> "Update transaction"
                    uiState.selectedType == TransactionType.INCOME -> "Save income"
                    uiState.selectedType == TransactionType.TRANSFER -> "Save transfer"
                    else -> "Save expense"
                },
                onClick = { viewModel.saveTransaction() },
                loading = uiState.isSaving,
                enabled = !uiState.isSaving,
                leadingIcon = Icons.Default.Check,
                modifier = Modifier
                    .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                    .testTag("save_transaction_button")
            )
        }
    }

    // ---- Receipt full preview ---------------------------------------------------------------------
    if (showFullImageDialog && uiState.attachmentUri != null) {
        Dialog(onDismissRequest = { showFullImageDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(scheme.surface)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Receipt preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier.size(36.dp).pressable(pressedScale = 0.9f, onClick = { showFullImageDialog = false }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = scheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                ) {
                    AsyncImage(
                        model = uiState.attachmentUri,
                        contentDescription = "Receipt full preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(14.dp))
                PremiumButton(text = "Close", onClick = { showFullImageDialog = false })
            }
        }
    }

    uiState.multiDrafts?.let { drafts ->
        MultiEntryPreviewDialog(
            drafts = drafts,
            categories = uiState.categories,
            currency = uiState.defaultCurrency,
            isSaving = uiState.isSaving,
            onChange = { key, change -> viewModel.updateDraft(key, change) },
            onRemove = { viewModel.removeDraft(it) },
            onConfirm = { viewModel.saveMultiEntries() },
            onDismiss = { viewModel.closeMultiPreview() }
        )
    }

    // ---- New custom category (bottom sheet) ------------------------------------------------------------
    if (uiState.showCustomCategoryDialog) {
        val parentOptions = uiState.categories.filter {
            it.type == targetCatType && (it.parentCategoryId == null || it.parentCategoryId == 0L)
        }
        PremiumSheet(onDismiss = { viewModel.showAddCategoryDialog(false) }) {
            SheetHeader(
                title = "New category",
                subtitle = "Make a main category, or choose a parent to add a subcategory."
            )
            PremiumField(
                label = "Category name",
                value = uiState.newCategoryName,
                onValueChange = { viewModel.onNewCategoryNameChanged(it) },
                placeholder = "e.g. Pets",
                modifier = Modifier.testTag("custom_cat_name_input")
            )
            SheetLabel("Parent category (optional)")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PickChip(
                    text = "None (main category)",
                    selected = uiState.newCategoryParentId == null,
                    onClick = { viewModel.onNewCategoryParentSelected(null) }
                )
                parentOptions.forEach { parent ->
                    PickChip(
                        text = parent.name,
                        selected = uiState.newCategoryParentId == parent.id,
                        icon = CategoryIconHelper.getIconByName(parent.iconName),
                        onClick = { viewModel.onNewCategoryParentSelected(parent.id) }
                    )
                }
            }
            SheetLabel("Colour")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryIconHelper.curatedCategoryColors.forEach { colorHex ->
                    val selected = uiState.newCategoryColor.equals(colorHex, ignoreCase = true)
                    val parsed = try {
                        Color(android.graphics.Color.parseColor(colorHex))
                    } catch (e: Exception) {
                        scheme.primary
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(parsed)
                            .border(BorderStroke(2.dp, if (selected) scheme.onSurface else Color.Transparent), CircleShape)
                            .pressable(pressedScale = 0.92f, onClick = { viewModel.onNewCategoryColorChanged(colorHex) }),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
            SheetLabel("Icon")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryIconHelper.availableCategoryIcons.forEach { iconName ->
                    val selected = uiState.newCategoryIcon == iconName
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (selected) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceVariant)
                            .border(BorderStroke(1.dp, if (selected) scheme.primary else Color.Transparent), RoundedCornerShape(13.dp))
                            .pressable(pressedScale = 0.93f, onClick = { viewModel.onNewCategoryIconChanged(iconName) }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconHelper.getIconByName(iconName),
                            contentDescription = iconName,
                            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            PremiumButton(
                text = "Create",
                onClick = { viewModel.createCustomCategory() },
                modifier = Modifier.testTag("save_custom_category_button")
            )
            PremiumButton(
                text = "Cancel",
                onClick = { viewModel.showAddCategoryDialog(false) },
                style = PremiumButtonStyle.Plain
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Small building blocks (private to this screen)
// -----------------------------------------------------------------------------

/** Muted label above a section, with an optional trailing slot (voice pill, category icons...). */
@Composable
private fun SectionLabel(text: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 22.dp)
            .padding(start = 3.dp, end = 0.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
    )
}

/** Rounded surface with a hairline border (the card look used across the redesign). */
@Composable
private fun Surface16(
    modifier: Modifier = Modifier,
    corner: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(corner)
    Column(
        modifier = modifier
            .clip(shape)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), shape)
    ) { content() }
}

@Composable
private fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (active) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceVariant)
            .pressable(pressedScale = 0.9f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
    }
}

/** Selection chip: a tinted, outlined state when picked; [solid] fills it with the accent. */
@Composable
private fun PickChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    solid: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val filled = selected && solid
    val container = when {
        filled -> accent
        selected -> accent.copy(alpha = 0.14f)
        else -> scheme.surfaceVariant
    }
    val content = when {
        filled -> scheme.onPrimary
        selected -> scheme.onSurface
        else -> scheme.onSurface.copy(alpha = 0.85f)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(if (selected) 1.dp else 0.5.dp, if (selected) accent else Color.Transparent, shape)
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (filled) {
            Icon(Icons.Default.Check, contentDescription = null, tint = content, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (selected) accent else scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            ),
            color = content,
            maxLines = 1
        )
    }
}

/** Small outlined chip for quick fill and merchant suggestions. */
@Composable
private fun QuickChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    highlighted: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val tint = if (highlighted) scheme.primary else scheme.onSurfaceVariant
    Row(
        modifier = modifier
            .clip(shape)
            .border(0.5.dp, if (highlighted) scheme.primary.copy(alpha = 0.55f) else scheme.outline.copy(alpha = 0.45f), shape)
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = if (highlighted) scheme.primary else scheme.onSurface.copy(alpha = 0.85f),
            maxLines = 1
        )
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .border(BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.5f)), shape)
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .testTag("add_subcategory_chip"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Add, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text("Add", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp), color = scheme.primary)
    }
}

@Composable
private fun PickerCard(
    icon: ImageVector,
    value: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), shape)
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = scheme.onSurfaceVariant
            )
        }
    }
}
