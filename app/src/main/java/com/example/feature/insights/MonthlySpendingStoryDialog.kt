package com.example.feature.insights

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ui.AccentTile
import com.example.core.ui.PremiumButton
import com.example.core.util.CategoryIconHelper
import com.example.core.util.CurrencyFormatter
import com.example.feature.books.parseColorSafe
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.OnTint
import com.example.ui.theme.financialAmountStyle
import com.example.ui.theme.pressable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =============================================================================
// MONTHLY STORY (premium redesign): a full-screen, always-dark reading experience.
//   * solid surfaces only (no translucent glass), one accent, large calm type
//   * progress runs on a single animator and is drawn, so it never recomposes the slide
//   * tap right / left to move, hold to pause (and resume from the same point), close at top
// The numbers come from MonthlyStoryGenerator, unchanged.
// =============================================================================

private const val TOTAL_SLIDES = 5
private const val SLIDE_DURATION_MS = 6000

@Composable
fun MonthlySpendingStoryDialog(
    storyData: MonthlyStoryData,
    currency: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    var currentSlide by remember { mutableIntStateOf(0) }
    var isPaused by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val lastSlide = remember { intArrayOf(-1) }
    val accent = MaterialTheme.colorScheme.primary

    LaunchedEffect(currentSlide, isPaused) {
        if (lastSlide[0] != currentSlide) {
            progress.snapTo(0f)
            lastSlide[0] = currentSlide
        }
        if (!isPaused) {
            val remaining = ((1f - progress.value) * SLIDE_DURATION_MS).toInt().coerceAtLeast(1)
            progress.animateTo(1f, tween(remaining, easing = LinearEasing))
            if (currentSlide < TOTAL_SLIDES - 1) currentSlide++ else onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isPaused = true
                            tryAwaitRelease()
                            isPaused = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width / 3f) {
                                if (currentSlide > 0) currentSlide--
                            } else if (currentSlide < TOTAL_SLIDES - 1) {
                                currentSlide++
                            } else {
                                onDismiss()
                            }
                        }
                    )
                }
                .testTag("monthly_story_dialog")
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
                // Progress: one thin segment per slide.
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in 0 until TOTAL_SLIDES) {
                        StorySegment(
                            fraction = {
                                when {
                                    i < currentSlide -> 1f
                                    i == currentSlide -> progress.value
                                    else -> 0f
                                }
                            },
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${storyData.monthName} story",
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .pressable(pressedScale = 0.92f, onClick = onDismiss)
                            .testTag("close_story_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(DarkSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkTextPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                AnimatedContent(
                    targetState = currentSlide,
                    transitionSpec = {
                        val spec = tween<Float>(if (reduceMotion) 120 else 260)
                        fadeIn(spec) togetherWith fadeOut(tween(if (reduceMotion) 120 else 160))
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    label = "story_slide"
                ) { slide ->
                    when (slide) {
                        0 -> SlideOverview(storyData, currency)
                        1 -> SlideSpendingVelocity(storyData)
                        2 -> SlideTopCategory(storyData, currency)
                        3 -> SlidePeakAndSplurges(storyData, currency)
                        else -> SlidePersonaBadge(storyData, onShare = {
                            val shareText = buildString {
                                appendLine("My ${storyData.monthName} spending story on Flowly")
                                appendLine("Total spent: ${CurrencyFormatter.format(storyData.totalExpense, currency)}")
                                if (storyData.totalIncome > 0) appendLine("Savings rate: ${storyData.savingsRate}%")
                                if (storyData.topCategoryName != null) {
                                    appendLine("Top category: ${storyData.topCategoryName} (${storyData.topCategoryPercentage}%)")
                                }
                                appendLine("Persona: ${personaTitle(storyData.personaBadge)}")
                            }
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share monthly story"))
                        })
                    }
                }

                Text(
                    text = "Tap to move  ·  Hold to pause",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
                )
            }
        }
    }
}

/** Thin progress segment, drawn directly from the animator so the slide never recomposes. */
@Composable
private fun StorySegment(fraction: () -> Float, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(3.dp)
            .clip(CircleShape)
            .background(DarkSurface)
            .drawBehind {
                drawRect(color = accent, size = Size(size.width * fraction().coerceIn(0f, 1f), size.height))
            }
    )
}

/** The persona text starts with an emoji; the premium look shows the words only. */
private fun personaTitle(raw: String): String = raw.dropWhile { !it.isLetterOrDigit() }.trim().ifEmpty { raw }

// -----------------------------------------------------------------------------
// Slide building blocks
// -----------------------------------------------------------------------------

@Composable
private fun SlideFrame(
    kicker: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = kicker,
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(18.dp))
        content()
    }
}

/** Solid dark card: no translucency. */
@Composable
private fun StoryCard(modifier: Modifier = Modifier, corner: Dp = 22.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(corner)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DarkSurface)
            .border(0.5.dp, DarkBorder, shape)
            .padding(20.dp),
        content = content
    )
}

@Composable
private fun CardLabel(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
}

@Composable
private fun SlideOverview(story: MonthlyStoryData, currency: String) {
    SlideFrame(kicker = "THE BIG PICTURE") {
        Text("You spent", style = MaterialTheme.typography.bodyLarge, color = DarkTextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = CurrencyFormatter.format(story.totalExpense, currency),
            style = financialAmountStyle(fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
            color = DarkTextPrimary,
            maxLines = 1
        )
        Spacer(Modifier.height(28.dp))
        StoryCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    CardLabel("Income")
                    Text(
                        CurrencyFormatter.format(story.totalIncome, currency),
                        style = financialAmountStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = IncomeGreen
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    CardLabel("Left over")
                    Text(
                        CurrencyFormatter.format(story.netSavings, currency),
                        style = financialAmountStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = DarkTextPrimary
                    )
                }
            }
            if (story.totalIncome > 0) {
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Savings rate", style = MaterialTheme.typography.bodyMedium, color = DarkTextSecondary)
                    Text(
                        "${story.savingsRate}% of income",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (story.savingsRate >= 20) IncomeGreen else DarkTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideSpendingVelocity(story: MonthlyStoryData) {
    val more = story.expenseDiffPercent > 0
    val diff = String.format(Locale.getDefault(), "%.1f", kotlin.math.abs(story.expenseDiffPercent))
    val tint = if (more) ExpenseRed else IncomeGreen
    SlideFrame(kicker = "COMPARED TO LAST MONTH") {
        AccentTile(
            icon = if (more) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
            accent = tint,
            size = 68.dp, corner = 22.dp, iconSize = 34.dp
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = when {
                story.expenseDiffPercent == 0.0 -> "About the same"
                more -> "$diff% higher"
                else -> "$diff% lower"
            },
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = DarkTextPrimary,
            textAlign = TextAlign.Center
        )
        Text("spending than last month", style = MaterialTheme.typography.bodyLarge, color = DarkTextSecondary)
        Spacer(Modifier.height(28.dp))
        StoryCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                CardLabel("Entries recorded")
                Text(
                    text = "${story.totalTransactionsCount} transactions",
                    style = MaterialTheme.typography.titleLarge,
                    color = DarkTextPrimary
                )
            }
        }
    }
}

@Composable
private fun SlideTopCategory(story: MonthlyStoryData, currency: String) {
    val categoryColor = parseColorSafe(story.topCategoryColor)
    SlideFrame(kicker = "YOUR BIGGEST CATEGORY") {
        AccentTile(
            icon = CategoryIconHelper.getIcon(story.topCategoryIcon),
            accent = categoryColor,
            size = 80.dp, corner = 26.dp, iconSize = 40.dp
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = story.topCategoryName ?: "General",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = DarkTextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${story.topCategoryPercentage}% of everything you spent",
            style = MaterialTheme.typography.bodyLarge,
            color = DarkTextSecondary
        )
        Spacer(Modifier.height(28.dp))
        StoryCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                CardLabel("Spent in this category")
                Text(
                    text = CurrencyFormatter.format(story.topCategoryAmount, currency),
                    style = financialAmountStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    color = DarkTextPrimary
                )
            }
        }
    }
}

@Composable
private fun SlidePeakAndSplurges(story: MonthlyStoryData, currency: String) {
    SlideFrame(kicker = "HIGHLIGHTS") {
        StoryCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentTile(icon = Icons.Default.CalendarMonth, size = 44.dp, corner = 14.dp, iconSize = 22.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    CardLabel("Busiest spending day")
                    Text(story.peakSpendDayName, style = MaterialTheme.typography.titleLarge, color = DarkTextPrimary)
                }
            }
        }
        story.biggestTransaction?.let { big ->
            Spacer(Modifier.height(12.dp))
            val dateFormat = SimpleDateFormat("d MMM", Locale.getDefault())
            StoryCard {
                CardLabel("Biggest single purchase")
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = big.transaction.note.ifBlank { big.category?.name ?: "Purchase" },
                            style = MaterialTheme.typography.titleMedium,
                            color = DarkTextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = dateFormat.format(Date(big.transaction.dateTime)),
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = CurrencyFormatter.format(big.transaction.amount, currency),
                        style = financialAmountStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = ExpenseRed
                    )
                }
            }
        }
    }
}

@Composable
private fun SlidePersonaBadge(story: MonthlyStoryData, onShare: () -> Unit) {
    SlideFrame(kicker = "YOUR MONTH IN ONE LINE") {
        AccentTile(icon = Icons.Default.EmojiEvents, size = 84.dp, corner = 28.dp, iconSize = 44.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            text = personaTitle(story.personaBadge),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = DarkTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = story.personaDescription,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
            color = DarkTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Spacer(Modifier.height(32.dp))
        PremiumButton(
            text = "Share story",
            onClick = onShare,
            leadingIcon = Icons.Default.Share,
            modifier = Modifier.padding(horizontal = 24.dp).testTag("share_story_button")
        )
    }
}
