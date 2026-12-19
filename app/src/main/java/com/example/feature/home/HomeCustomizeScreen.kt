package com.example.feature.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ui.AccentTile
import com.example.core.ui.PremiumCard
import com.example.core.ui.PremiumSwitch
import com.example.core.ui.PremiumTitle
import com.example.core.ui.RoundBackButton
import com.example.core.ui.hairlineBottom
import com.example.core.ui.premiumEntrance
import com.example.ui.theme.pressable
import kotlin.math.roundToInt

// =============================================================================
// CUSTOMIZE HOME: premium redesign
//   * a live miniature of the Home screen that follows your order and switches
//   * drag a row by its handle to reorder; rows shift out of the way, and the new
//     order is saved once when you let go (HomeCustomizeViewModel.moveSection)
//   * a switch per section shows or hides it
//   * screen-reader users get "Move up" / "Move down" actions on every row
// =============================================================================

private fun iconFor(name: String): ImageVector = when (name) {
    "DonutLarge" -> Icons.Default.DonutLarge
    "AccountBalance" -> Icons.Default.AccountBalance
    "ReceiptLong" -> Icons.Default.ReceiptLong
    "EventRepeat" -> Icons.Default.EventRepeat
    "Lightbulb" -> Icons.Default.Lightbulb
    "AccountBalanceWallet" -> Icons.Default.AccountBalanceWallet
    else -> Icons.Default.DonutLarge
}

/** Relative height of each section in the miniature, so it looks like the real Home. */
private fun miniHeight(id: String) = when (id) {
    "spending" -> 46.dp
    "recent" -> 38.dp
    "insight" -> 24.dp
    else -> 30.dp
}

@Composable
fun HomeCustomizeScreen(
    viewModel: HomeCustomizeViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("home_customize_screen")
    ) {
        // Top bar: back on the left, Reset on the right.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundBackButton(
                onClick = onNavigateBack,
                modifier = Modifier.testTag("customize_back_button")
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.surface)
                    .pressable(pressedScale = 0.96f, onClick = { viewModel.resetToDefault() })
                    .padding(horizontal = 14.dp, vertical = 9.dp)
                    .testTag("reset_customization_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Reset", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }

        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 32.dp)
            ) {
                PremiumTitle(title = "Customize Home", subtitle = "Personalize Your Routine")

                HomePreviewCard(
                    sections = uiState.sections,
                    modifier = Modifier.padding(horizontal = 20.dp).premiumEntrance(0)
                )

                Text(
                    text = "Spending ring",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 38.dp, top = 24.dp, bottom = 9.dp)
                )
                RingSizeCard(modifier = Modifier.padding(horizontal = 20.dp).premiumEntrance(1))

                Text(
                    text = "Home sections",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 38.dp, top = 24.dp, bottom = 9.dp)
                )
                SectionList(
                    sections = uiState.sections,
                    onToggle = { viewModel.toggleVisibility(it) },
                    onMove = { from, to -> viewModel.moveSection(from, to) },
                    modifier = Modifier.padding(horizontal = 20.dp).premiumEntrance(1)
                )
            }
        }
    }
}

/** Slider for the size of the spending ring on Home, with a live miniature of the ring. */
@Composable
private fun RingSizeCard(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.remember(context) { HomeRingPrefs.load(context) }
    val size = HomeRingPrefs.sizeDp
    val sizeValue = size
    val previewDp = (size / HomeRingPrefs.DEFAULT_SIZE * 64f).coerceIn(40f, 80f)
    val track = scheme.surfaceVariant
    val arc = com.example.ui.theme.WarningAmber

    PremiumCard(modifier = modifier.fillMaxWidth().testTag("ring_size_card"), corner = 24.dp) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.size(previewDp.dp)) {
                        val stroke = sizeValue * 0.0625f / 224f * 64f * 0.95f
                        val strokePx = stroke.dp.toPx().coerceAtLeast(3.dp.toPx())
                        val inset = strokePx / 2f
                        val d = this.size.minDimension - strokePx
                        drawArc(
                            color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(d, d),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(strokePx)
                        )
                        drawArc(
                            color = arc, startAngle = -90f, sweepAngle = 223f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(d, d),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ring size", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                    Text(
                        text = "${size.toInt()} dp" + if (size.toInt() == HomeRingPrefs.DEFAULT_SIZE.toInt()) "  \u00B7  default" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                if (size.toInt() != HomeRingPrefs.DEFAULT_SIZE.toInt()) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .pressable(pressedScale = 0.96f, onClick = { HomeRingPrefs.reset(context) })
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("ring_size_reset")
                    )
                }
            }
            androidx.compose.material3.Slider(
                value = size,
                onValueChange = { HomeRingPrefs.preview(it) },
                onValueChangeFinished = { HomeRingPrefs.persist(context) },
                valueRange = HomeRingPrefs.MIN_SIZE..HomeRingPrefs.MAX_SIZE,
                modifier = Modifier.padding(top = 6.dp).testTag("ring_size_slider")
            )
            Row(Modifier.fillMaxWidth()) {
                Text("Smaller", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("Larger", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** A miniature Home built from the visible sections, in the chosen order. */
@Composable
private fun HomePreviewCard(sections: List<HomeSectionItem>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val visible = sections.filter { it.isVisible }
    PremiumCard(modifier = modifier.fillMaxWidth(), corner = 24.dp) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .animateContentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(scheme.background)
                    .padding(horizontal = 7.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (visible.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                        Text("Empty", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
                visible.forEach { section ->
                    key(section.id) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(miniHeight(section.id))
                                .clip(RoundedCornerShape(7.dp))
                                .background(scheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Icon(
                                imageVector = iconFor(section.iconName),
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.padding(start = 6.dp).size(13.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Live preview", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text(
                    text = "${visible.size} of ${sections.size} sections on Home. Drag the handles to reorder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

private val RowHeight = 72.dp

/**
 * The reorderable list. While a row is dragged the list order does not change; the other
 * rows slide by one row height as the dragged row passes them, and the move is committed
 * on release.
 */
@Composable
private fun SectionList(
    sections: List<HomeSectionItem>,
    onToggle: (String) -> Unit,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val rowPx = with(LocalDensity.current) { RowHeight.toPx() }
    val count by rememberUpdatedState(sections.size)
    var dragIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val target = if (dragIndex >= 0) (dragIndex + (dragOffset / rowPx).roundToInt()).coerceIn(0, sections.lastIndex) else -1
    val separator = scheme.outlineVariant
    val inset = with(LocalDensity.current) { 62.dp.toPx() }

    PremiumCard(modifier = modifier.fillMaxWidth(), corner = 22.dp) {
        sections.forEachIndexed { index, section ->
            key(section.id) {
                val currentIndex by rememberUpdatedState(index)
                val dragging = index == dragIndex
                val shift = when {
                    dragIndex < 0 || dragging -> 0f
                    dragIndex < index && index <= target -> -rowPx
                    target <= index && index < dragIndex -> rowPx
                    else -> 0f
                }
                val animatedShift by animateFloatAsState(targetValue = shift, label = "rowShift")
                val hiddenAlpha = if (section.isVisible) 1f else 0.4f

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RowHeight)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragging) dragOffset else animatedShift
                            if (dragging) {
                                scaleX = 1.02f
                                scaleY = 1.02f
                            }
                        }
                        .background(if (dragging) scheme.surfaceVariant else scheme.surface)
                        .let { if (!dragging && index < sections.lastIndex) it.hairlineBottom(separator, inset) else it }
                        .semantics {
                            contentDescription = "${section.title}. ${if (section.isVisible) "Shown" else "Hidden"} on Home."
                            customActions = listOf(
                                CustomAccessibilityAction("Move up") {
                                    if (index > 0) onMove(index, index - 1)
                                    index > 0
                                },
                                CustomAccessibilityAction("Move down") {
                                    if (index < sections.lastIndex) onMove(index, index + 1)
                                    index < sections.lastIndex
                                }
                            )
                        }
                        .padding(start = 16.dp, end = 6.dp)
                        .testTag("section_item_${section.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.graphicsLayer { alpha = hiddenAlpha }) {
                        AccentTile(icon = iconFor(section.iconName))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f).graphicsLayer { alpha = hiddenAlpha }) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = section.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    PremiumSwitch(
                        checked = section.isVisible,
                        onCheckedChange = { onToggle(section.id) },
                        modifier = Modifier.testTag("toggle_${section.id}")
                    )
                    // Drag handle: the only part of the row that starts a drag.
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = RowHeight)
                            .pointerInput(section.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragIndex = currentIndex
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount.y
                                    },
                                    onDragEnd = {
                                        val from = dragIndex
                                        val to = (from + (dragOffset / rowPx).roundToInt()).coerceIn(0, count - 1)
                                        dragIndex = -1
                                        dragOffset = 0f
                                        if (from >= 0 && to != from) onMove(from, to)
                                    },
                                    onDragCancel = {
                                        dragIndex = -1
                                        dragOffset = 0f
                                    }
                                )
                            }
                            .testTag("drag_handle_${section.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "Drag to reorder ${section.title}",
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}
