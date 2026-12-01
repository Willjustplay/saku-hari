package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Formatters
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToLong

data class TimeAmbiance(
    val greeting: String,
    val periodLabel: String,
    val icon: ImageVector,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val glowAccent: Color
)

fun timeAmbianceForHour(hour: Int): TimeAmbiance = when (hour) {
    in 4..10 -> TimeAmbiance(
        greeting = "Selamat pagi",
        periodLabel = "Pagi Cerah",
        icon = Icons.Rounded.WbSunny,
        heroStart = Color(0xFF0E7A61),
        heroMid = Color(0xFF0F6A53),
        heroEnd = Color(0xFF0B4F43),
        glowAccent = Color(0xFFFFD88A)
    )
    in 11..14 -> TimeAmbiance(
        greeting = "Selamat siang",
        periodLabel = "Siang Produktif",
        icon = Icons.Rounded.LightMode,
        heroStart = EmeraldPrimary,
        heroMid = Color(0xFF0C5B47),
        heroEnd = EmeraldDeep,
        glowAccent = Color(0xFFA6F4DC)
    )
    in 15..17 -> TimeAmbiance(
        greeting = "Selamat sore",
        periodLabel = "Sore Hangat",
        icon = Icons.Rounded.WbTwilight,
        heroStart = Color(0xFF146756),
        heroMid = Color(0xFF1C594B),
        heroEnd = Color(0xFF28483E),
        glowAccent = Color(0xFFF3B76B)
    )
    else -> TimeAmbiance(
        greeting = "Selamat malam",
        periodLabel = "Malam Tenang",
        icon = Icons.Rounded.NightsStay,
        heroStart = Color(0xFF0E4D45),
        heroMid = Color(0xFF123C43),
        heroEnd = Color(0xFF132A38),
        glowAccent = Color(0xFF7AD9C7)
    )
}

@Composable
fun rememberLiveClockCalendar(refreshIntervalMs: Long = 15_000L): Calendar {
    var calendar by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(refreshIntervalMs) {
        while (true) {
            delay(refreshIntervalMs)
            calendar = Calendar.getInstance()
        }
    }
    return calendar
}

/**
 * Smoothly animates Rupiah currency values whenever [amount] changes and supports privacy masking.
 */
@Composable
fun AnimatedRupiahText(
    amount: Long,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    showSign: Boolean = false,
    compact: Boolean = false,
    hidden: Boolean = false,
    maxLines: Int = 1
) {
    val animated = remember { Animatable(amount.toFloat()) }
    LaunchedEffect(amount) {
        animated.animateTo(
            targetValue = amount.toFloat(),
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    AnimatedContent(
        targetState = hidden,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(180)) },
        label = "rupiah_visibility",
        modifier = modifier
    ) { isHidden ->
        val display = if (isHidden) {
            if (compact) "Rp •••" else "Rp ••••••••"
        } else {
            val currentValue = animated.value.roundToLong()
            if (compact) {
                Formatters.formatCompactRupiah(currentValue)
            } else {
                Formatters.formatRupiah(currentValue, showSign = showSign)
            }
        }
        Text(
            text = display,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Smooth spring progress bar with optional subtle pulse when complete or over limit.
 */
@Composable
fun AnimatedLinearProgressBar(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 7.dp,
    pulseWhenOver: Boolean = false
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "progress_bar"
    )
    val pulseAlpha = if (pulseWhenOver && progress >= 1f) {
        val infinite = rememberInfiniteTransition(label = "pulse")
        val a by infinite.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )
        a
    } else 1f

    LinearProgressIndicator(
        progress = { animatedProgress },
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape),
        color = color.copy(alpha = pulseAlpha),
        trackColor = trackColor
    )
}

/**
 * Adds a responsive tactile spring press bounce to clickable surfaces.
 */
fun Modifier.pressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_bounce"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Full interactive Monday-first monthly calendar card with SakuHari & device calendar event dots.
 */
@Composable
fun MonthlyCalendarCard(
    visibleMonthKey: String,
    selectedDateKey: String,
    todayKey: String,
    datesWithAgenda: Set<String>,
    datesWithDeviceEvents: Set<String>,
    onSelectDate: (String) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dayHeaders = remember { listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min") }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_calendar_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Month Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_month)
                    )
                }

                AnimatedContent(
                    targetState = visibleMonthKey,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut(tween(180)))
                    },
                    label = "calendar_month_title"
                ) { monthKey ->
                    Text(
                        text = Formatters.formatMonthTitle(monthKey),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (visibleMonthKey != Formatters.monthKeyFromDateKey(todayKey)) {
                        IconButton(
                            onClick = onJumpToday,
                            modifier = Modifier.testTag("calendar_jump_today")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Today,
                                contentDescription = "Hari Ini",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_next_month)
                        )
                    }
                }
            }

            // Weekday labels
            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (idx >= 5) MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Month grid with smooth month transition
            AnimatedContent(
                targetState = visibleMonthKey,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally { if (forward) it / 4 else -it / 4 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180)))
                },
                label = "calendar_grid"
            ) { monthKey ->
                val cells = remember(monthKey) { Formatters.monthDaysGrid(monthKey) }
                val weeks = remember(cells) { cells.chunked(7) }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    weeks.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            week.forEach { dateKey ->
                                if (dateKey == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val isSelected = dateKey == selectedDateKey
                                    val isToday = dateKey == todayKey
                                    val hasAgenda = dateKey in datesWithAgenda
                                    val hasDeviceEvent = dateKey in datesWithDeviceEvents

                                    val bgColor by animateColorAsState(
                                        targetValue = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primaryContainer
                                            else -> Color.Transparent
                                        },
                                        animationSpec = tween(180),
                                        label = "day_bg"
                                    )
                                    val textColor = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(bgColor)
                                            .clickable { onSelectDate(dateKey) }
                                            .testTag("calendar_cell_$dateKey"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = Formatters.formatDayNumber(dateKey),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                color = textColor
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.height(5.dp)
                                            ) {
                                                if (hasAgenda) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                                else MaterialTheme.colorScheme.primary
                                                            )
                                                    )
                                                }
                                                if (hasDeviceEvent) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) Color(0xFFFFE5B8)
                                                                else AmberTertiary
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendDot(color = MaterialTheme.colorScheme.primary, label = "Agenda SakuHari")
                CalendarLegendDot(color = AmberTertiary, label = "Kalender Perangkat")
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
