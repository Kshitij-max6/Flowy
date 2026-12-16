package com.example.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.FlowlyMotion
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.OnTint
import com.example.ui.theme.pressable
import kotlinx.coroutines.delay

// =============================================================================
// FLOWLY PREMIUM DESIGN SYSTEM
//
// The shared building blocks of the premium redesign. Every redesigned screen is
// assembled from these, so the whole app keeps one look:
//   * soft layered cards: hairline border, a gentle shadow in light mode only
//   * grouped rows with a calm accent tile (accent tint + fine ring), never a rainbow
//   * bottom sheets with a 34dp top radius instead of centred dialogs
//   * 16dp-radius action buttons, springy press feedback, fade-and-rise entrances
// Colour carries meaning only: the accent for interaction, IncomeGreen / WarningAmber /
// ExpenseRed for status. Everything respects LocalReduceMotion.
// =============================================================================

/** True when the active colour scheme is a dark one. */
@Composable
fun isPremiumDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** A very soft shadow in light mode; dark mode relies on the hairline border instead. */
@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 6.dp): Modifier =
    if (isPremiumDark()) this else this.shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.05f),
        spotColor = Color.Black.copy(alpha = 0.08f)
    )

/** The one card surface used everywhere in the premium screens. */
@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Column(
        modifier = modifier
            .softShadow(shape)
            .clip(shape)
            .background(containerColor)
            .border(0.5.dp, borderColor, shape)
            .let { if (onClick != null) it.pressable(pressedScale = 0.985f, pressedAlpha = 1f, onClick = onClick) else it },
        content = content
    )
}

/**
 * Inset grouped container: optional sentence-case header above, optional footer below.
 * Rows inside draw their own hairlines (see [PremiumRow]).
 */
@Composable
fun PremiumGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    topSpace: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(topSpace))
        if (header != null) {
            Text(
                text = header,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 18.dp, bottom = 9.dp)
            )
        }
        PremiumCard(corner = 22.dp, content = content)
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 9.dp)
            )
        }
    }
}

/** Calm icon tile: accent at 14% with a fine accent ring. */
@Composable
fun AccentTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 34.dp,
    corner: Dp = 11.dp,
    iconSize: Dp = 19.dp
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = 0.14f))
            .border(0.5.dp, accent.copy(alpha = 0.30f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(iconSize))
    }
}

/**
 * Settings-style row: accent tile, one-line title, one-line subtitle, then a value,
 * a custom trailing control (e.g. [PremiumSwitch]) or a chevron.
 */
@Composable
fun PremiumRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    value: String? = null,
    showChevron: Boolean = true,
    showDivider: Boolean = true,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val separator = MaterialTheme.colorScheme.outlineVariant
    val inset = with(LocalDensity.current) { (if (icon != null) 62.dp else 16.dp).toPx() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.pressable(pressedScale = 1f, pressedAlpha = 0.6f, onClick = onClick) else it }
            .let { if (showDivider) it.hairlineBottom(separator, inset) else it }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            AccentTile(icon = icon, accent = accent)
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        } else if (showChevron && onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Switch in the accent colour with a white thumb. */
@Composable
fun PremiumSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = scheme.primary,
            checkedBorderColor = scheme.primary,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = scheme.surfaceVariant,
            uncheckedBorderColor = scheme.surfaceVariant
        )
    )
}

enum class PremiumButtonStyle { Primary, Tinted, Danger, Plain }

/** Full-width 16dp-radius action button. One Primary per view. */
@Composable
fun PremiumButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PremiumButtonStyle = PremiumButtonStyle.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (style) {
        PremiumButtonStyle.Primary -> scheme.primary to OnTint
        PremiumButtonStyle.Tinted -> scheme.primary.copy(alpha = 0.12f) to scheme.primary
        PremiumButtonStyle.Danger -> ExpenseRed to OnTint
        PremiumButtonStyle.Plain -> Color.Transparent to scheme.onSurfaceVariant
    }
    val active = enabled && !loading
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) container else scheme.surfaceVariant)
            .pressable(enabled = active, pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = content
            )
            Spacer(Modifier.width(10.dp))
        } else if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = if (enabled) content else scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) content else scheme.onSurfaceVariant
        )
    }
}

/** Round back button: 38dp disc on the surface colour, fine border, 44dp touch target. */
@Composable
fun RoundBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(44.dp)
            .pressable(pressedScale = 0.92f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .softShadow(CircleShape, elevation = 3.dp)
                .clip(CircleShape)
                .background(scheme.surface)
                .border(0.5.dp, scheme.outline.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = scheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/** Big screen title with an optional one-line subtitle underneath. */
@Composable
fun PremiumTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier = modifier.padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** Small pill for status and metadata ("On track", "DEFAULT", "Due in 3 days"). */
@Composable
fun StatusChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** Neutral pill (grey) for secondary metadata such as "Offline" or "Private". */
@Composable
fun NeutralChip(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * Bottom sheet used for every add / edit / confirm flow: 34dp top radius, grab handle,
 * 20dp side margins, lifted above the keyboard and the navigation bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Black.copy(alpha = 0.38f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 14.dp)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp),
            content = content
        )
    }
}

/** Title + one-line description at the top of a [PremiumSheet]. */
@Composable
fun SheetHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/**
 * Fade-and-rise entrance, staggered by [index] (capped). Plays once when the item first
 * composes; instant when motion is reduced.
 */
fun Modifier.premiumEntrance(index: Int = 0): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) {
            delay(index.coerceAtMost(FlowlyMotion.MaxStaggerItems).toLong() * FlowlyMotion.Stagger)
            progress.animateTo(1f, FlowlyMotion.page())
        }
    }
    this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24f
    }
}


// -----------------------------------------------------------------------------
// Forms, menus and confirmations shared by the redesigned sub-screens
// -----------------------------------------------------------------------------

/** Top row of a sub-screen: round back button on the left, an optional action on the right. */
@Composable
fun PremiumTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTag: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundBackButton(onClick = onBack, modifier = if (backTag != null) Modifier.testTag(backTag) else Modifier)
        Spacer(Modifier.weight(1f))
        action?.invoke()
    }
}

/** Pill action such as "Add" or "New": accent filled by default, tinted when [filled] is false. */
@Composable
fun PremiumPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = Icons.Default.Add,
    filled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (filled) scheme.primary else scheme.surface
    val content = if (filled) OnTint else scheme.onSurface
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(container)
            .let { if (filled) it else it.border(0.5.dp, scheme.outline.copy(alpha = 0.35f), RoundedCornerShape(percent = 50)) }
            .pressable(pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = content)
    }
}

/** Selectable pill (account, category, frequency...). */
@Composable
fun SelectChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) OnTint else scheme.onSurface,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) scheme.primary else scheme.surfaceVariant)
            .pressable(pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/**
 * Form field: small label above, text below, optional currency prefix. The outline turns accent
 * while focused (or red when [isError]). [modifier] goes on the text input itself, so UI tests can
 * type into it through a test tag.
 */
@Composable
fun PremiumField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    prefix: String? = null,
    large: Boolean = false,
    isError: Boolean = false,
    singleLine: Boolean = true,
    /** Goes on the outer box (for example `Modifier.weight(1f)` to put two fields side by side). */
    containerModifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    val borderColor = when {
        isError -> ExpenseRed
        focused -> scheme.primary
        else -> scheme.outline.copy(alpha = 0.35f)
    }
    val textStyle = if (large) {
        MaterialTheme.typography.headlineMedium.copy(color = scheme.onSurface)
    } else {
        MaterialTheme.typography.titleMedium.copy(color = scheme.onSurface)
    }
    Column(
        modifier = containerModifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.background)
            .border(if (focused || isError) 1.5.dp else 0.5.dp, borderColor, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            if (prefix != null) {
                Text(prefix, style = textStyle.copy(color = scheme.onSurfaceVariant))
                Spacer(Modifier.width(6.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = textStyle,
                cursorBrush = SolidColor(scheme.primary),
                modifier = modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(placeholder, style = textStyle, color = scheme.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                        inner()
                    }
                }
            )
        }
    }
}

/** The "..." button with a rounded, softly shadowed menu. [content] receives a dismiss callback. */
@Composable
fun PremiumOverflowMenu(
    modifier: Modifier = Modifier,
    contentDescription: String = "More options",
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressable(pressedScale = 0.9f, onClick = { expanded = true }),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = contentDescription,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = scheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(0.5.dp, scheme.outline.copy(alpha = 0.35f))
        ) {
            content(this, { expanded = false })
        }
    }
}

@Composable
fun PremiumMenuItem(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (danger) ExpenseRed else scheme.onSurface
            )
        },
        onClick = onClick,
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = if (danger) ExpenseRed else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        },
        modifier = modifier
    )
}

/** Confirmation as a bottom sheet (replaces centred "Are you sure?" dialogs). */
@Composable
fun PremiumConfirmSheet(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = true,
    icon: ImageVector? = null
) {
    PremiumSheet(onDismiss = onDismiss) {
        if (icon != null) {
            Box(Modifier.fillMaxWidth().padding(bottom = 14.dp), contentAlignment = Alignment.Center) {
                AccentTile(
                    icon = icon,
                    accent = if (danger) ExpenseRed else MaterialTheme.colorScheme.primary,
                    size = 64.dp,
                    corner = 22.dp,
                    iconSize = 32.dp
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 22.dp)
        )
        PremiumButton(
            text = confirmText,
            onClick = onConfirm,
            style = if (danger) PremiumButtonStyle.Danger else PremiumButtonStyle.Primary,
            modifier = modifier
        )
        PremiumButton(text = "Cancel", onClick = onDismiss, style = PremiumButtonStyle.Plain)
    }
}
