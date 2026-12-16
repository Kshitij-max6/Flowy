package com.example.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.util.CurrencyFormatter
import com.example.domain.model.Account
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.WarningAmber

/** Thin rounded progress bar on the calm track colour. [progress] is clamped to 0..1. */
@Composable
fun PremiumProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (p > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(p)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/** Credit utilisation colour: under 30% is healthy, under 60% is watch, above is high. */
fun utilisationColor(percent: Double): Color = when {
    percent < 30.0 -> IncomeGreen
    percent < 60.0 -> WarningAmber
    else -> ExpenseRed
}

fun utilisationLabel(percent: Double): String = when {
    percent < 30.0 -> "Healthy"
    percent < 60.0 -> "Moderate"
    else -> "High"
}

/** A single-row, scrollable choice of accounts ("Name (balance)"). */
@Composable
fun AccountChoiceChips(
    accounts: List<Account>,
    selectedId: Long?,
    currency: String,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        accounts.forEach { acc ->
            SelectChip(
                text = "${acc.name}  ·  ${CurrencyFormatter.format(acc.balance, currency)}",
                selected = selectedId == acc.id,
                onClick = { onSelect(acc.id) }
            )
        }
    }
}

/** 1 -> "1st", 2 -> "2nd", 11 -> "11th". */
fun ordinalSuffix(day: Int): String = when {
    day % 100 in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}

/** "Floating" section label above a list of cards (the same inset as a [PremiumGroup] header). */
@Composable
fun PremiumSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 38.dp, top = 20.dp, bottom = 6.dp)
    )
}
