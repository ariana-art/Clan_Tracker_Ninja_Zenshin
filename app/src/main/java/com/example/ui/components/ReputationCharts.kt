package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EventTag
import com.example.data.HourlyLog
import com.example.data.ZenshinFormatters
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralNegative
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EventBossColor
import com.example.ui.theme.EventNormalColor
import com.example.ui.theme.EventQuestColor
import com.example.ui.theme.EventRushColor
import com.example.ui.theme.EventWarColor
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadeContainer
import com.example.ui.theme.JadePositive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NumericBadgeStyle
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateOverlay
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.ChartMode
import kotlin.math.abs
import kotlin.math.max

fun eventTagColor(tag: EventTag): Color = when (tag) {
    EventTag.WAR -> EventWarColor
    EventTag.BOSS -> EventBossColor
    EventTag.RUSH -> EventRushColor
    EventTag.QUEST -> EventQuestColor
    EventTag.NORMAL -> EventNormalColor
}

@Composable
fun EventTagBadge(
    tag: EventTag,
    modifier: Modifier = Modifier
) {
    val color = eventTagColor(tag)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Text(
            text = tag.label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun DeltaPill(
    delta: Long,
    suffix: String = "",
    modifier: Modifier = Modifier
) {
    val bgColor: Color
    val fgColor: Color
    val icon = when {
        delta > 0L -> {
            bgColor = JadeContainer
            fgColor = JadePositive
            Icons.AutoMirrored.Rounded.TrendingUp
        }
        delta < 0L -> {
            bgColor = CoralContainer
            fgColor = CoralNegative
            Icons.AutoMirrored.Rounded.TrendingDown
        }
        else -> {
            bgColor = SlateOverlay
            fgColor = TextSecondary
            Icons.AutoMirrored.Rounded.TrendingFlat
        }
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "${ZenshinFormatters.formatSignedDelta(delta)}$suffix",
                style = NumericBadgeStyle,
                color = fgColor
            )
        }
    }
}

@Composable
fun HourSlotsStrip(
    slotsMap: Map<Int, HourlyLog>,
    currentHour: Int,
    isToday: Boolean,
    onHourClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val hours = remember { (0..23).toList() }
    val listState = rememberLazyListState()

    LaunchedEffect(isToday, currentHour) {
        val targetIndex = if (isToday) (currentHour - 2).coerceAtLeast(0) else 0
        listState.scrollToItem(targetIndex)
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items(hours, key = { it }) { hour ->
            val log = slotsMap[hour]
            val isNow = isToday && hour == currentHour
            val borderColor = when {
                isNow -> AmberGold
                log != null && log.delta > 0 -> JadePositive.copy(alpha = 0.5f)
                log != null && log.delta < 0 -> CoralNegative.copy(alpha = 0.5f)
                log != null -> CrimsonPrimary.copy(alpha = 0.45f)
                else -> HairlineBorder
            }
            val bgColor = when {
                log != null -> SlateElevated
                isNow -> AmberGold.copy(alpha = 0.12f)
                else -> SlateSurface
            }
            val dotColor = when {
                log != null && log.delta > 0 -> JadePositive
                log != null && log.delta < 0 -> CoralNegative
                log != null -> AmberGold
                isNow -> AmberGold
                else -> TextTertiary.copy(alpha = 0.4f)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bgColor,
                border = BorderStroke(if (isNow) 1.5.dp else 1.dp, borderColor),
                modifier = Modifier
                    .width(56.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onHourClick(hour) }
                    .testTag("hour_slot_$hour")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = hour.toString().padStart(2, '0'),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isNow) AmberGold else if (log != null) TextPrimary else TextSecondary,
                        fontWeight = if (isNow || log != null) FontWeight.Bold else FontWeight.Medium
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = when {
                            log != null && log.delta != 0L -> ZenshinFormatters.formatCompact(log.delta)
                            log != null -> "OK"
                            isNow -> "NOW"
                            else -> "—"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.86f
                        ),
                        color = when {
                            log != null && log.delta > 0 -> JadePositive
                            log != null && log.delta < 0 -> CoralNegative
                            isNow -> AmberGold
                            else -> TextTertiary
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun HourlyReputationChart(
    logs: List<HourlyLog>,
    chartMode: ChartMode,
    hourlyTarget: Long,
    onSelectLog: (HourlyLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val sortedLogs = remember(logs) { logs.sortedBy { it.hourSlot } }
    var selectedHour by remember(sortedLogs, chartMode) {
        mutableStateOf(sortedLogs.lastOrNull()?.hourSlot?.toInt())
    }
    val selectedLog = sortedLogs.firstOrNull { it.hourSlot.toInt() == selectedHour } ?: sortedLogs.lastOrNull()

    Column(modifier = modifier.fillMaxWidth()) {
        if (sortedLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateElevated.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Belum ada data grafik hari ini",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tambahkan minimal 2 catatan jam untuk melihat kurva kenaikan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary
                    )
                }
            }
            return@Column
        }

        // Selected point readout bar
        if (selectedLog != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Jam ${selectedLog.formattedHour} · ${selectedLog.parsedEventTag.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = if (chartMode == ChartMode.TOTAL) {
                            "${ZenshinFormatters.formatNumber(selectedLog.reputation)} Rep"
                        } else {
                            "${ZenshinFormatters.formatSignedDelta(selectedLog.delta)} / jam"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (chartMode == ChartMode.DELTA && selectedLog.delta < 0) CoralNegative else TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (chartMode == ChartMode.DELTA && hourlyTarget > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AmberGold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Target: +${ZenshinFormatters.formatCompact(hourlyTarget)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    DeltaPill(delta = selectedLog.delta)
                }
            }
        }

        // Chart Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padLeft = 10.dp.toPx()
                val padRight = 10.dp.toPx()
                val padTop = 14.dp.toPx()
                val padBottom = 14.dp.toPx()
                val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                // Horizontal subtle grid lines
                for (i in 0..3) {
                    val y = padTop + plotH * (i / 3f)
                    drawLine(
                        color = SubtleDivider,
                        start = Offset(padLeft, y),
                        end = Offset(size.width - padRight, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                if (chartMode == ChartMode.TOTAL) {
                    val minVal = sortedLogs.minOf { it.reputation }
                    val maxVal = sortedLogs.maxOf { it.reputation }
                    val range = max(1L, maxVal - minVal)
                    val points = sortedLogs.mapIndexed { idx, item ->
                        val x = if (sortedLogs.size == 1) {
                            padLeft + plotW / 2f
                        } else {
                            padLeft + (idx.toFloat() / (sortedLogs.size - 1)) * plotW
                        }
                        val norm = if (maxVal == minVal) 0.5f else ((item.reputation - minVal).toFloat() / range.toFloat())
                        val y = padTop + plotH * (1f - norm * 0.88f - 0.06f)
                        Offset(x, y)
                    }

                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val curr = points[i]
                                val cx = (prev.x + curr.x) / 2f
                                cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, padTop + plotH)
                            lineTo(points.first().x, padTop + plotH)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    CrimsonPrimary.copy(alpha = 0.36f),
                                    CrimsonPrimary.copy(alpha = 0.0f)
                                ),
                                startY = padTop,
                                endY = padTop + plotH
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = CrimsonPrimary,
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    points.forEachIndexed { idx, pt ->
                        val isSel = sortedLogs[idx].hourSlot.toInt() == selectedLog?.hourSlot?.toInt()
                        if (isSel) {
                            drawCircle(
                                color = AmberGold.copy(alpha = 0.25f),
                                radius = 10.dp.toPx(),
                                center = pt
                            )
                        }
                        drawCircle(
                            color = if (isSel) AmberGold else CrimsonPrimary,
                            radius = if (isSel) 5.5.dp.toPx() else 4.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = SlateSurface,
                            radius = 2.dp.toPx(),
                            center = pt
                        )
                    }
                } else {
                    // DELTA BAR CHART with dashed target line
                    val maxAbs = max(
                        max(1L, hourlyTarget),
                        sortedLogs.maxOf { abs(it.delta) }
                    ).toFloat()
                    val hasNeg = sortedLogs.any { it.delta < 0L }
                    val baselineY = if (hasNeg) padTop + plotH * 0.65f else padTop + plotH
                    val upSpace = (baselineY - padTop).coerceAtLeast(1f)
                    val downSpace = ((padTop + plotH) - baselineY).coerceAtLeast(1f)

                    // Zero baseline
                    drawLine(
                        color = HairlineBorder,
                        start = Offset(padLeft, baselineY),
                        end = Offset(size.width - padRight, baselineY),
                        strokeWidth = 1.2.dp.toPx()
                    )

                    // Target dashed line
                    if (hourlyTarget > 0L) {
                        val targetNorm = (hourlyTarget.toFloat() / maxAbs).coerceIn(0f, 1f)
                        val targetY = baselineY - targetNorm * upSpace * 0.92f
                        drawLine(
                            color = AmberGold.copy(alpha = 0.8f),
                            start = Offset(padLeft, targetY),
                            end = Offset(size.width - padRight, targetY),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }

                    val count = sortedLogs.size
                    val slotW = plotW / count.toFloat()
                    val barW = (slotW * 0.56f).coerceIn(8.dp.toPx(), 28.dp.toPx())

                    sortedLogs.forEachIndexed { idx, item ->
                        val isSel = item.hourSlot.toInt() == selectedLog?.hourSlot?.toInt()
                        val cx = padLeft + idx * slotW + slotW / 2f
                        val x = cx - barW / 2f
                        val norm = (abs(item.delta).toFloat() / maxAbs).coerceIn(0f, 1f)
                        val barColor = when {
                            item.delta > 0L -> if (isSel) AmberGold else JadePositive
                            item.delta < 0L -> CoralNegative
                            else -> TextTertiary.copy(alpha = 0.4f)
                        }

                        if (item.delta >= 0L) {
                            val h = if (item.delta == 0L) 3.dp.toPx() else (norm * upSpace * 0.92f).coerceAtLeast(6.dp.toPx())
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(x, baselineY - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        } else {
                            val h = (norm * downSpace * 0.9f).coerceAtLeast(6.dp.toPx())
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(x, baselineY),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // Scrollable hour tap chips under chart for exact point inspection & editing
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sortedLogs.forEach { log ->
                val isSel = log.hourSlot.toInt() == selectedLog?.hourSlot?.toInt()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSel) CrimsonPrimary.copy(alpha = 0.2f) else SlateElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSel) CrimsonPrimary else SubtleDivider
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            selectedHour = log.hourSlot.toInt()
                            onSelectLog(log)
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = log.formattedHour,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSel) TextPrimary else TextSecondary,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
