package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppTimeZone
import com.example.data.TimeRangeSlot
import com.example.data.TimeWindow
import com.example.data.ZenshinFormatters
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralNegative
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EventQuestColor
import com.example.ui.theme.EventRushColor
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadePositive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NumericStatStyle
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateOverlay
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.MemberMovementItem
import com.example.viewmodel.MemberMovementSummary
import com.example.viewmodel.MemberSortMode
import kotlin.math.abs

@Composable
fun MemberMovementHeaderAndControls(
    movement: MemberMovementSummary,
    activeTimeZone: AppTimeZone,
    selectedWindow: TimeWindow,
    sortMode: MemberSortMode,
    isSyncingMembers: Boolean,
    onTimeWindowChange: (TimeWindow) -> Unit,
    onSortModeChange: (MemberSortMode) -> Unit,
    onRefreshMembers: () -> Unit,
    snapshotDateKey: String = ZenshinFormatters.todayDateKey(activeTimeZone),
    timeSlots: List<TimeRangeSlot> = emptyList(),
    selectedTimeSlot: TimeRangeSlot? = null,
    onTimeSlotSelected: (TimeRangeSlot?) -> Unit = {},
    onShiftSnapshotDate: (Int) -> Unit = {},
    onResetSnapshotDateToday: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var slotPanelExpanded by rememberSaveable { mutableStateOf(true) }
    val isSnapshotToday = snapshotDateKey == ZenshinFormatters.todayDateKey(activeTimeZone)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section Title + Refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CrimsonPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = CrimsonPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Pergerakan Member",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(movement.clanName)
                            append(" · ${movement.items.size} member")
                            if (movement.currentCapturedAtMs > 0L) {
                                append(" · ")
                                append(ZenshinFormatters.formatClock(movement.currentCapturedAtMs, activeTimeZone))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onRefreshMembers,
                enabled = !isSyncingMembers,
                modifier = Modifier.testTag("refresh_members_button")
            ) {
                if (isSyncingMembers) {
                    CircularProgressIndicator(
                        color = CrimsonPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Perbarui data member live",
                        tint = TextPrimary
                    )
                }
            }
        }

        // Live Mode Pill + 2x4 Snapshot Interval Grid (matching requested layout)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val liveSelected = selectedWindow == TimeWindow.LIVE
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (liveSelected) JadePositive.copy(alpha = 0.2f) else SlateSurface,
                border = BorderStroke(
                    if (liveSelected) 1.5.dp else 1.dp,
                    if (liveSelected) JadePositive else HairlineBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onTimeWindowChange(TimeWindow.LIVE) }
                    .testTag("window_chip_live")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (liveSelected) JadePositive else JadePositive.copy(alpha = 0.55f))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Live / Terbaru (Hari Ini · Auto 3s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (liveSelected) JadePositive else TextSecondary,
                        fontWeight = if (liveSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }

            // 2 rows x 4 columns: 5m, 10m, 1j, 2j / 3j, 6j, 12j, 24j
            TimeWindow.gridIntervals.chunked(4).forEach { rowWindows ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowWindows.forEach { window ->
                        val selected = window == selectedWindow
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) EventQuestColor else SlateSurface,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) EventQuestColor else HairlineBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onTimeWindowChange(window)
                                    slotPanelExpanded = true
                                }
                                .testTag("window_chip_${window.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = window.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hour-to-Hour "Pilih waktu:" Panel (2-column slot grid like reference screenshot)
        if (selectedWindow != TimeWindow.LIVE && timeSlots.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { slotPanelExpanded = !slotPanelExpanded }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = EventRushColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = if (selectedTimeSlot != null) {
                                        "Pilih waktu: ${selectedTimeSlot.label}"
                                    } else {
                                        "Pilih waktu (${activeTimeZone.shortCode}):"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${timeSlots.count { it.hasData }}/${timeSlots.size} slot ada snapshot di HP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        IconButton(
                            onClick = { slotPanelExpanded = !slotPanelExpanded },
                            modifier = Modifier.testTag("toggle_time_slot_panel")
                        ) {
                            Icon(
                                imageVector = if (slotPanelExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (slotPanelExpanded) "Tutup daftar waktu" else "Buka daftar waktu",
                                tint = TextSecondary
                            )
                        }
                    }

                    // Date switcher + reset rolling button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onShiftSnapshotDate(-1) },
                                modifier = Modifier.testTag("snapshot_prev_day")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Tanggal sebelumnya",
                                    tint = TextPrimary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SlateElevated,
                                border = BorderStroke(1.dp, SubtleDivider),
                                modifier = Modifier
                                    .height(40.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onResetSnapshotDateToday() }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ZenshinFormatters.formatDisplayDate(snapshotDateKey, activeTimeZone),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSnapshotToday) AmberGold else TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onShiftSnapshotDate(1) },
                                enabled = !isSnapshotToday,
                                modifier = Modifier.testTag("snapshot_next_day")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Tanggal berikutnya",
                                    tint = if (isSnapshotToday) TextTertiary else TextPrimary
                                )
                            }
                        }

                        if (selectedTimeSlot != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SlateElevated,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .height(40.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onTimeSlotSelected(null) }
                                    .testTag("clear_time_slot")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Terbaru",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    if (slotPanelExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            timeSlots.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { slot ->
                                        val isSelected = selectedTimeSlot?.id == slot.id
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) EventRushColor else SlateElevated,
                                            border = BorderStroke(
                                                if (isSelected) 1.5.dp else 1.dp,
                                                when {
                                                    isSelected -> EventRushColor
                                                    slot.isCurrent -> AmberGold.copy(alpha = 0.65f)
                                                    slot.hasData -> JadePositive.copy(alpha = 0.55f)
                                                    else -> EventRushColor.copy(alpha = 0.28f)
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onTimeSlotSelected(slot) }
                                                .testTag("time_slot_${slot.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = slot.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = when {
                                                        isSelected -> Color.White
                                                        slot.hasData || slot.isCurrent -> TextPrimary
                                                        else -> TextSecondary
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (slot.hasData || slot.isCurrent) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                when {
                                                                    isSelected -> Color.White
                                                                    slot.isCurrent -> AmberGold
                                                                    else -> JadePositive
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Summary Card + Baseline Note
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                selectedWindow == TimeWindow.LIVE -> "GAIN HARI INI"
                                movement.selectedSlotLabel != null -> "GAIN ${movement.selectedSlotLabel}"
                                else -> "GAIN ${selectedWindow.fullLabel.uppercase()}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val gainColor = when {
                            selectedWindow != TimeWindow.LIVE && movement.baselineCapturedAtMs == null -> TextTertiary
                            movement.totalWindowGain > 0L -> JadePositive
                            movement.totalWindowGain < 0L -> CoralNegative
                            else -> TextPrimary
                        }
                        Text(
                            text = if (selectedWindow != TimeWindow.LIVE && movement.baselineCapturedAtMs == null) {
                                "—"
                            } else {
                                ZenshinFormatters.formatSignedDelta(movement.totalWindowGain)
                            },
                            style = NumericStatStyle,
                            color = gainColor
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(0.75f)
                    ) {
                        Text(
                            text = "BERGERAK",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (selectedWindow != TimeWindow.LIVE && movement.baselineCapturedAtMs == null) {
                                "—"
                            } else {
                                "${movement.activeMoversCount}/${movement.items.size}"
                            },
                            style = NumericStatStyle,
                            color = AmberGold
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1.1f)
                    ) {
                        Text(
                            text = "TOP PUSHER",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val top = movement.topMover
                        Text(
                            text = top?.member?.name ?: "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (top != null) {
                            Text(
                                text = ZenshinFormatters.formatSignedDelta(top.delta),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = JadePositive
                            )
                        }
                    }
                }

                // Explicit Baseline Explanation
                val baselineNote = when {
                    selectedWindow == TimeWindow.LIVE -> {
                        "Menampilkan perolehan reputasi hari ini langsung dari ninjazenshin.online."
                    }
                    movement.selectedSlotLabel != null && movement.items.isEmpty() -> {
                        "Belum ada snapshot tersimpan di memori HP pada rentang ${movement.selectedSlotLabel} (${ZenshinFormatters.formatDisplayDate(snapshotDateKey, activeTimeZone)})."
                    }
                    movement.selectedSlotLabel != null && movement.baselineCapturedAtMs == null -> {
                        "Tersedia ${movement.slotSnapshotCount} snapshot pada ${movement.selectedSlotLabel}, butuh minimal 2 titik waktu untuk hitung selisih."
                    }
                    movement.selectedSlotLabel != null && movement.baselineCapturedAtMs != null -> {
                        "Slot ${movement.selectedSlotLabel}: ${ZenshinFormatters.formatClockDate(movement.baselineCapturedAtMs, activeTimeZone)} → ${ZenshinFormatters.formatClockDate(movement.currentCapturedAtMs, activeTimeZone)}."
                    }
                    movement.baselineCapturedAtMs == null -> {
                        "Belum ada snapshot pembanding tersimpan di memori HP. Sistem sinkron otomatis tiap 3 detik dan menyimpan riwayat harian ke perangkat."
                    }
                    movement.isExactWindowMatch -> {
                        "Dibandingkan dengan snapshot ${ZenshinFormatters.formatClockDate(movement.baselineCapturedAtMs, activeTimeZone)}."
                    }
                    else -> {
                        "Riwayat belum mencapai ${selectedWindow.fullLabel}; memakai snapshot terlama (${ZenshinFormatters.formatClockDate(movement.baselineCapturedAtMs, activeTimeZone)})."
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, SubtleDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (movement.isExactWindowMatch || selectedWindow == TimeWindow.LIVE) {
                                Icons.Rounded.TrendingUp
                            } else {
                                Icons.Rounded.Info
                            },
                            contentDescription = null,
                            tint = if (selectedWindow != TimeWindow.LIVE && movement.baselineCapturedAtMs == null) AmberGold else TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = baselineNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Sort Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Urutkan Daftar Member",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, SubtleDivider)
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    MemberSortMode.entries.forEach { mode ->
                        val selected = mode == sortMode
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) CrimsonPrimary else Color.Transparent,
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onSortModeChange(mode) }
                                .testTag("member_sort_${mode.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MemberMovementRowCard(
    item: MemberMovementItem,
    window: TimeWindow,
    maxAbsDelta: Long,
    recentDelta: Long? = null,
    modifier: Modifier = Modifier
) {
    val rankColor = when (item.rank) {
        1 -> AmberGold
        2 -> TextPrimary
        3 -> Color(0xFFCD7F32)
        else -> TextSecondary
    }
    val deltaColor = when {
        !item.hasBaseline -> TextTertiary
        item.delta > 0L -> JadePositive
        item.delta < 0L -> CoralNegative
        else -> TextSecondary
    }
    val barFraction = if (item.hasBaseline && maxAbsDelta > 0L && item.delta != 0L) {
        (abs(item.delta).toFloat() / maxAbsDelta.toFloat()).coerceIn(0.04f, 1f)
    } else 0f

    val justMoved = recentDelta != null && recentDelta != 0L
    val borderColor = if (justMoved) {
        if (recentDelta > 0L) JadePositive.copy(alpha = 0.7f) else CoralNegative.copy(alpha = 0.7f)
    } else HairlineBorder

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (justMoved) JadePositive.copy(alpha = 0.06f) else SlateSurface,
        border = BorderStroke(if (justMoved) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (item.rank <= 3) rankColor.copy(alpha = 0.16f) else SlateElevated,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#${item.rank}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = rankColor
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.member.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (justMoved) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = (if (recentDelta > 0L) JadePositive else CoralNegative).copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "LIVE ${ZenshinFormatters.formatSignedDelta(recentDelta)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (recentDelta > 0L) JadePositive else CoralNegative,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append("Lv ${item.member.level}")
                            if (window == TimeWindow.LIVE) {
                                append(" · ${item.member.todayWins} menang")
                            }
                            append(" · Total ${ZenshinFormatters.formatCompact(item.member.rep)}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = deltaColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, deltaColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = when {
                                !item.hasBaseline && window != TimeWindow.LIVE -> "Baru"
                                !item.hasBaseline -> "—"
                                item.delta == 0L -> "0"
                                else -> ZenshinFormatters.formatSignedDelta(item.delta)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = deltaColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = ZenshinFormatters.formatNumber(item.member.rep),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = TextTertiary
                    )
                }
            }

            if (barFraction > 0f) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { barFraction },
                    color = if (item.delta < 0L) CoralNegative else JadePositive,
                    trackColor = SlateOverlay,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
fun MemberMovementLoadingCard(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 30.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(color = CrimsonPrimary, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Memuat data member Darkness Of Abyss...",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun MemberMovementErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CoralNegative.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, CoralNegative.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = CoralNegative
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Muat Ulang", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
