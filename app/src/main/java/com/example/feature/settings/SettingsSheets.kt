package com.example.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ui.PremiumButton
import com.example.core.ui.PremiumButtonStyle
import com.example.core.ui.PremiumSheet
import com.example.core.ui.SheetHeader
import com.example.core.util.CurrencyFormatter
import com.example.core.util.ExchangeCurrency
import com.example.core.util.ExchangeRateManager
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.asAmount
import com.example.ui.theme.pressable
import kotlin.math.min

// =============================================================================
// Settings sheets: default currency, daily & monthly budgets, display name.
// They replace the old centred dialogs; the actions they call are unchanged.
// =============================================================================

// ---------------------------------------------------------------- Currency ---

@Composable
fun CurrencySheet(
    selectedSymbol: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val all = ExchangeRateManager.supportedCurrencies
    val current = all.firstOrNull { it.symbol == selectedSymbol } ?: all.first()
    var query by remember { mutableStateOf("") }
    val key = query.trim().lowercase()
    val filtered = remember(key) {
        if (key.isEmpty()) all
        else all.filter { it.code.lowercase().contains(key) || it.name.lowercase().contains(key) || it.symbol.lowercase().contains(key) }
    }
    val popular = remember { listOf("INR", "USD", "EUR", "GBP", "AED").mapNotNull { code -> all.firstOrNull { it.code == code } } }

    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(title = "Default currency", subtitle = "Multi-currency support with offline base conversions")

        // The current choice, shown large.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = current.symbol,
                style = MaterialTheme.typography.headlineMedium.asAmount(),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(current.code, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "${current.name} · current",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search currency",
            modifier = Modifier.testTag("currency_search")
        )

        if (key.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                popular.forEach { c ->
                    val selected = c.code == current.code
                    Text(
                        text = "${c.symbol} ${c.code}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .pressable(pressedScale = 0.96f, onClick = { onSelect(c.symbol) })
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Text(
            text = if (key.isEmpty()) "All currencies" else "${filtered.size} result${if (filtered.size == 1) "" else "s"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp)
        )

        if (filtered.isEmpty()) {
            Text(
                text = "No currency matches",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(filtered, key = { it.code }) { c ->
                    CurrencyRow(currency = c, selected = c.code == current.code, onClick = { onSelect(c.symbol) })
                }
            }
        }
    }
}

@Composable
private fun CurrencyRow(currency: ExchangeCurrency, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pressable(pressedScale = 1f, pressedAlpha = 0.6f, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (selected) scheme.primary else scheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = currency.symbol,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) Color.White else scheme.onSurface,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = currency.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (currency.code == "INR") "INR · Base currency" else "${currency.code} · 1 ${currency.code} ≈ ₹${"%.2f".format(currency.rateToInr)}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = "Selected", tint = scheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

// ----------------------------------------------------------------- Budgets ---

@Composable
fun BudgetSheet(
    currency: String,
    daily: String,
    monthly: String,
    onDailyChange: (String) -> Unit,
    onMonthlyChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val dailyValue = daily.toDoubleOrNull() ?: 0.0
    val monthlyValue = monthly.toDoubleOrNull() ?: 0.0
    val pace = dailyValue * 30.0
    val over = monthlyValue > 0.0 && pace > monthlyValue
    val ratio = if (monthlyValue > 0.0) (pace / monthlyValue).toFloat() else 0f
    val filled by animateFloatAsState(targetValue = min(ratio, 1f), label = "budgetPace")
    val tint = if (over) WarningAmber else MaterialTheme.colorScheme.primary

    PremiumSheet(onDismiss = onDismiss) {
        SheetHeader(title = "Daily & monthly budgets", subtitle = "Targets Flowly uses on Home and in your insights.")

        AmountField(
            label = "Daily budget target",
            prefix = currency,
            value = daily,
            onValueChange = onDailyChange,
            modifier = Modifier.testTag("daily_budget_input")
        )
        StepChips(
            steps = listOf("−500" to -500.0, "+500" to 500.0, "+1,000" to 1000.0),
            onStep = { onDailyChange(stepAmount(daily, it)) }
        )
        Spacer(Modifier.height(14.dp))
        AmountField(
            label = "Monthly budget target",
            prefix = currency,
            value = monthly,
            onValueChange = onMonthlyChange,
            modifier = Modifier.testTag("monthly_budget_input")
        )
        StepChips(
            steps = listOf("−5,000" to -5000.0, "+5,000" to 5000.0, "+10,000" to 10000.0),
            onStep = { onMonthlyChange(stepAmount(monthly, it)) }
        )

        // How the daily pace compares with the month.
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(filled)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
        Row(modifier = Modifier.padding(top = 10.dp, bottom = 18.dp), verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = if (over) Icons.Default.Warning else Icons.Default.Info,
                contentDescription = null,
                tint = if (over) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp).padding(top = 1.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    monthlyValue <= 0.0 -> "Set a monthly budget to see how your daily target fits."
                    over -> "At your daily pace you would spend ${CurrencyFormatter.format(pace, currency)} over 30 days, above your ${CurrencyFormatter.format(monthlyValue, currency)} monthly budget."
                    else -> "Your monthly budget allows about ${CurrencyFormatter.format(monthlyValue / 30.0, currency)} a day. Your daily pace uses ${(ratio * 100).toInt()}% of it."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (over) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        PremiumButton(text = "Save budgets", onClick = onSave, modifier = Modifier.testTag("save_budgets_button"))
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}

private fun stepAmount(current: String, delta: Double): String {
    val next = ((current.toDoubleOrNull() ?: 0.0) + delta).coerceAtLeast(0.0)
    return if (next % 1.0 == 0.0) next.toLong().toString() else next.toString()
}

@Composable
private fun StepChips(steps: List<Pair<String, Double>>, onStep: (Double) -> Unit) {
    Row(modifier = Modifier.padding(top = 8.dp, start = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        steps.forEach { (label, delta) ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .pressable(pressedScale = 0.95f, onClick = { onStep(delta) })
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

// -------------------------------------------------------------------- Name ---

@Composable
fun NameSheet(
    name: String,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    PremiumSheet(onDismiss = onDismiss) {
        Text(
            text = "Display name",
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Shown on your profile. It never leaves this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(92.dp)
                .clip(CircleShape)
                .background(scheme.primary.copy(alpha = 0.18f))
                .border(2.dp, scheme.primary.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.trim().take(1).uppercase().ifEmpty { "?" },
                style = MaterialTheme.typography.displaySmall,
                color = scheme.primary
            )
        }
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.background)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            BasicTextField(
                value = name,
                onValueChange = { onNameChange(it.take(24)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = scheme.onSurface, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
            )
        }
        Text(
            text = "${name.length} / 24",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp)
        )
        PremiumButton(text = "Save", onClick = onSave, enabled = name.isNotBlank(), modifier = Modifier.testTag("save_profile_button"))
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}

// ------------------------------------------------------------ Field pieces ---

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.surfaceVariant)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    }
                    inner()
                }
            }
        )
    }
}

/** Large amount input with a currency prefix; its outline turns accent while focused. */
@Composable
private fun AmountField(
    label: String,
    prefix: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.background)
            .border(if (focused) 1.5.dp else 0.5.dp, if (focused) scheme.primary else scheme.outline.copy(alpha = 0.35f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Text(prefix, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    color = scheme.onSurface,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium
                ).asAmount(),
                cursorBrush = SolidColor(scheme.primary),
                modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            )
        }
    }
}
