package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.EventTag
import com.example.data.HourlyLog
import com.example.data.ZenshinFormatters
import com.example.ui.components.eventTagColor
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadePositive
import com.example.ui.theme.NumericStatStyle
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlin.math.abs
import kotlin.math.max

@Composable
fun HistoryScreen(
    allLogs: List<HourlyLog>,
    config: ClanConfig,
    activeTimeZone: AppTimeZone = AppTimeZone.INDONESIA,
    filterTag: EventTag?,
    todayOnly: Boolean,
    onFilterTagChange: (EventTag?) -> Unit,
    onTodayOnlyChange: (Boolean) -> Unit,
    onEditLog: (HourlyLog) -> Unit,
    onDeleteLog: (HourlyLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = ZenshinFormatters.todayDateKey(activeTimeZone)

    val filtered = remember(allLogs, filterTag, todayOnly, today) {
        allLogs
            .filter { log ->
                (!todayOnly || log.dateKey == today) &&
                    (filterTag == null || log.parsedEventTag == filterTag)
            }
            .sortedByDescending { it.sortKey }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { it.dateKey }
    }

    val maxAbsDelta = remember(filtered) {
        max(1L, filtered.maxOfOrNull { abs(it.delta) } ?: 1L)
    }

    val totalGainFiltered = remember(filtered) { filtered.sumOf { it.delta } }
    val hitTargetCount = remember(filtered, config.hourlyTarget) {
        if (config.hourlyTarget <= 0L) 0 else filtered.count { it.delta >= config.hourlyTarget }
    }
    val bestHour = remember(filtered) { filtered.maxByOrNull { it.delta } }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item(key = "history_header") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Riwayat Jam ke Jam",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Analisis lonjakan reputasi dan perbandingan terhadap target.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Summary Row
        item(key = "history_summary") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HistorySummaryMetric(
                        label = "TOTAL GAIN",
                        value = ZenshinFormatters.formatSignedDelta(totalGainFiltered),
                        color = if (totalGainFiltered >= 0L) JadePositive else CrimsonPrimary
                    )
                    HistorySummaryMetric(
                        label = "CAPAI TARGET",
                        value = "$hitTargetCount/${filtered.size}",
                        color = AmberGold
                    )
                    HistorySummaryMetric(
                        label = "JAM TERBAIK",
                        value = bestHour?.formattedHour ?: "—",
                        color = TextPrimary
                    )
                }
            }
        }

        // Filter Chips
        item(key = "history_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilterChip(
                    label = "Hari Ini",
                    selected = todayOnly,
                    accent = AmberGold,
                    onClick = { onTodayOnlyChange(!todayOnly) },
                    testTag = "filter_today_only"
                )
                HistoryFilterChip(
                    label = "Semua Tag",
                    selected = filterTag == null,
                    accent = CrimsonPrimary,
                    onClick = { onFilterTagChange(null) },
                    testTag = "filter_tag_all"
                )
                EventTag.entries.forEach { tag ->
                    HistoryFilterChip(
                        label = tag.label,
                        selected = filterTag == tag,
                        accent = eventTagColor(tag),
                        onClick = {
                            onFilterTagChange(if (filterTag == tag) null else tag)
                        },
                        testTag = "filter_tag_${tag.name.lowercase()}"
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "history_empty") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Belum ada riwayat cocok",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Coba ubah filter kategori atau tambahkan catatan jam baru.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            grouped.forEach { (dateKey, dayLogs) ->
                item(key = "header_$dateKey") {
                    val dayDelta = dayLogs.sumOf { it.delta }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ZenshinFormatters.formatDisplayDate(dateKey, activeTimeZone)} · $dateKey",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${ZenshinFormatters.formatSignedDelta(dayDelta)} rep",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dayDelta >= 0L) JadePositive else CrimsonPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                items(
                    items = dayLogs,
                    key = { "hist_${it.id.ifBlank { it.sortKey }}" }
                ) { log ->
                    HourlyLogCard(
                        log = log,
                        timeZone = activeTimeZone,
                        showDateBadge = false,
                        relativeStrength = abs(log.delta).toFloat() / maxAbsDelta.toFloat(),
                        onEdit = { onEditLog(log) },
                        onDelete = { onDeleteLog(log) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HistorySummaryMetric(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = NumericStatStyle,
            color = color
        )
    }
}

@Composable
private fun HistoryFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else SlateElevated,
        border = BorderStroke(1.dp, if (selected) accent else HairlineBorder),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
