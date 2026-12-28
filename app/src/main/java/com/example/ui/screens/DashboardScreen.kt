package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.DailySnapshotRecord
import com.example.data.HourlyLog
import com.example.data.LiveClanDetail
import com.example.data.LiveClanEntry
import com.example.data.PlayerMovementEvent
import com.example.data.RivalRepEvent
import com.example.data.TimeRangeSlot
import com.example.data.TimeWindow
import com.example.data.UiState
import com.example.data.ZenshinFormatters
import com.example.ui.components.DailySnapshotArchiveCard
import com.example.ui.components.DeltaPill
import com.example.ui.components.EventTagBadge
import com.example.ui.components.HourSlotsStrip
import com.example.ui.components.HourlyReputationChart
import com.example.ui.components.LiveMovementTickerCard
import com.example.ui.components.MemberMovementErrorCard
import com.example.ui.components.MemberMovementHeaderAndControls
import com.example.ui.components.MemberMovementLoadingCard
import com.example.ui.components.MemberMovementRowCard
import com.example.ui.components.RealtimeStatusStrip
import com.example.ui.components.RivalMovementFeedCard
import com.example.ui.components.eventTagColor
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralNegative
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadePositive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NumericHeroStyle
import com.example.ui.theme.NumericStatStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateOverlay
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.ChartMode
import com.example.viewmodel.DailySummary
import com.example.viewmodel.HourCountdown
import com.example.viewmodel.MemberMovementSummary
import com.example.viewmodel.MemberSortMode
import kotlin.math.abs
import kotlin.math.max

@Composable
fun DashboardScreen(
    config: ClanConfig,
    summary: DailySummary,
    countdown: HourCountdown,
    chartMode: ChartMode,
    activeTimeZone: AppTimeZone,
    selectedTimeWindow: TimeWindow,
    memberSortMode: MemberSortMode,
    memberMovement: MemberMovementSummary,
    liveMembersState: UiState<LiveClanDetail>,
    isSyncingMembers: Boolean,
    errorMessage: String?,
    liveTrackedClan: LiveClanEntry?,
    isSyncingLive: Boolean,
    onChartModeChange: (ChartMode) -> Unit,
    onTimeWindowChange: (TimeWindow) -> Unit,
    onMemberSortModeChange: (MemberSortMode) -> Unit,
    onTimeZoneToggle: () -> Unit,
    onRefreshMembers: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onTodayClick: () -> Unit,
    onOpenLogSheet: (dateKey: String, hourSlot: Int) -> Unit,
    onSyncLiveNow: () -> Unit,
    onEditConfig: () -> Unit,
    onDeleteLog: (HourlyLog) -> Unit,
    autoSyncEnabled: Boolean = true,
    lastSyncMs: Long = 0L,
    localSnapshotsCount: Int = 0,
    dailySnapshots: List<DailySnapshotRecord> = emptyList(),
    movementEvents: List<PlayerMovementEvent> = emptyList(),
    recentMemberDeltas: Map<String, Long> = emptyMap(),
    onToggleAutoSync: () -> Unit = {},
    onSelectDailySnapshot: (DailySnapshotRecord) -> Unit = {},
    onDeleteDailySnapshot: ((DailySnapshotRecord) -> Unit)? = null,
    snapshotDateKey: String = ZenshinFormatters.todayDateKey(activeTimeZone),
    timeSlots: List<TimeRangeSlot> = emptyList(),
    selectedTimeSlot: TimeRangeSlot? = null,
    onTimeSlotSelected: (TimeRangeSlot?) -> Unit = {},
    onShiftSnapshotDate: (Int) -> Unit = {},
    onResetSnapshotDateToday: () -> Unit = {},
    rivalEvents: List<RivalRepEvent> = emptyList(),
    rivalAlertEnabled: Boolean = true,
    rivalAlertTopN: Int = 100,
    onClearRivalEvents: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isToday = summary.selectedDateKey == ZenshinFormatters.todayDateKey(activeTimeZone)
    val inspectionMode = LocalInspectionMode.current
    val bannerPreview = if (inspectionMode) painterResource(R.drawable.img_zenshin_banner_1798453430168) else null
    val crestPreview = if (inspectionMode) painterResource(R.drawable.img_zenshin_crest_1798453427305) else null

    val maxAbsMemberDelta = remember(memberMovement.items) {
        max(1L, memberMovement.items.filter { it.hasBaseline }.maxOfOrNull { abs(it.delta) } ?: 1L)
    }

    val heroRep = liveTrackedClan?.reputation
        ?: (liveMembersState as? UiState.Success)?.data?.reputation
        ?: summary.latestLogOverall?.reputation
        ?: 0L
    val heroTodayRep = liveTrackedClan?.todayRep
        ?: (liveMembersState as? UiState.Success)?.data?.todayRep
        ?: 0L
    val heroClanName = liveTrackedClan?.name ?: config.clanName

    LazyColumn(
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Error banner if Firestore stream fails
        if (errorMessage != null) {
            item(key = "error_banner") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoralNegative.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CoralNegative.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp)
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralNegative,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Compact Hero Banner Card for Darkness Of Abyss
        item(key = "hero_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SlateSurface)
            ) {
                AsyncImage(
                    model = R.drawable.img_zenshin_banner_1798453430168,
                    contentDescription = "Banner $heroClanName",
                    placeholder = bannerPreview,
                    error = bannerPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9.2f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to ObsidianBg.copy(alpha = 0.94f),
                                    0.6f to ObsidianBg.copy(alpha = 0.8f),
                                    1.0f to ObsidianBg.copy(alpha = 0.4f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.6f to ObsidianBg.copy(alpha = 0.38f),
                                    1.0f to ObsidianBg.copy(alpha = 0.94f)
                                )
                            )
                        )
                )
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.9f)),
                    modifier = Modifier.matchParentSize()
                ) {}

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SlateSurface,
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                AsyncImage(
                                    model = R.drawable.img_zenshin_crest_1798453427305,
                                    contentDescription = "Crest $heroClanName",
                                    placeholder = crestPreview,
                                    error = crestPreview,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = heroClanName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(config.clanTag)
                                        append(" · ")
                                        append(config.seasonName)
                                        if (liveTrackedClan != null) {
                                            append(" · Rank #${liveTrackedClan.rank}")
                                        } else if (config.rankLabel.isNotBlank()) {
                                            append(" · ${config.rankLabel}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Quick Timezone Pill (WIB / SGT)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SlateElevated.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onTimeZoneToggle() }
                                .testTag("hero_timezone_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = "Ganti zona waktu",
                                    tint = AmberGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = activeTimeZone.shortCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "REPUTASI LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (liveTrackedClan != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = JadePositive.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "#${liveTrackedClan.rank} LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = JadePositive,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = ZenshinFormatters.formatNumber(heroRep),
                                style = NumericHeroStyle,
                                color = TextPrimary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CrimsonPrimary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isSyncingLive) { onSyncLiveNow() }
                                .testTag("sync_live_hour_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSyncingLive) {
                                    CircularProgressIndicator(
                                        color = CrimsonPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = "Sinkron data live",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Sync Live",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val statusColor = if (summary.currentHourLogged) JadePositive else AmberGold
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    onOpenLogSheet(
                                        ZenshinFormatters.todayDateKey(activeTimeZone),
                                        countdown.currentHour
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (summary.currentHourLogged) Icons.Rounded.CheckCircle else Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (summary.currentHourLogged) {
                                        "${countdown.currentHour.toString().padStart(2, '0')}:00 OK"
                                    } else {
                                        "${countdown.minutesRemaining.toString().padStart(2, '0')}:${countdown.secondsRemaining.toString().padStart(2, '0')}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = buildString {
                                if (heroTodayRep > 0L) {
                                    append("Hari ini +${ZenshinFormatters.formatNumber(heroTodayRep)}")
                                    if (liveTrackedClan != null) {
                                        append(" · ${liveTrackedClan.activeMembersToday} aktif")
                                    }
                                } else {
                                    append(
                                        if (memberMovement.currentCapturedAtMs > 0L) {
                                            "Update ${ZenshinFormatters.formatClock(memberMovement.currentCapturedAtMs, activeTimeZone)}"
                                        } else {
                                            "Menunggu data live..."
                                        }
                                    )
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Real-time 3-second auto-sync status strip
        item(key = "realtime_status_strip") {
            RealtimeStatusStrip(
                autoSyncEnabled = autoSyncEnabled,
                lastSyncMs = lastSyncMs,
                activeTimeZone = activeTimeZone,
                savedDaysCount = dailySnapshots.size,
                savedSnapshotsCount = localSnapshotsCount,
                onToggleAutoSync = onToggleAutoSync,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // PRIMARY SECTION: Darkness Of Abyss Member Movement Tracker
        item(key = "member_movement_controls") {
            MemberMovementHeaderAndControls(
                movement = memberMovement,
                activeTimeZone = activeTimeZone,
                selectedWindow = selectedTimeWindow,
                sortMode = memberSortMode,
                isSyncingMembers = isSyncingMembers,
                onTimeWindowChange = onTimeWindowChange,
                onSortModeChange = onMemberSortModeChange,
                onRefreshMembers = onRefreshMembers,
                snapshotDateKey = snapshotDateKey,
                timeSlots = timeSlots,
                selectedTimeSlot = selectedTimeSlot,
                onTimeSlotSelected = onTimeSlotSelected,
                onShiftSnapshotDate = onShiftSnapshotDate,
                onResetSnapshotDateToday = onResetSnapshotDateToday
            )
        }

        item(key = "live_movement_ticker") {
            LiveMovementTickerCard(
                events = movementEvents,
                activeTimeZone = activeTimeZone,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "rival_movement_feed") {
            RivalMovementFeedCard(
                events = rivalEvents,
                activeTimeZone = activeTimeZone,
                alertsEnabled = rivalAlertEnabled,
                topNFilter = rivalAlertTopN,
                onClearEvents = onClearRivalEvents,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        when (liveMembersState) {
            UiState.Loading -> {
                item(key = "members_live_loading") {
                    MemberMovementLoadingCard(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
            is UiState.Error -> {
                item(key = "members_live_error") {
                    MemberMovementErrorCard(
                        message = liveMembersState.message,
                        onRetry = onRefreshMembers,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (memberMovement.items.isEmpty()) {
                    item(key = "members_live_empty") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SlateSurface,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = "Daftar member belum tersedia dari ninjazenshin.online.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = memberMovement.items,
                        key = { "live_member_${it.member.name}_${it.rank}" }
                    ) { item ->
                        MemberMovementRowCard(
                            item = item,
                            window = selectedTimeWindow,
                            maxAbsDelta = maxAbsMemberDelta,
                            recentDelta = recentMemberDeltas[item.member.name.lowercase()],
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        // Daily On-Device Snapshot Archive
        item(key = "daily_snapshot_archive") {
            DailySnapshotArchiveCard(
                dailySnapshots = dailySnapshots,
                activeTimeZone = activeTimeZone,
                onSelectSnapshot = onSelectDailySnapshot,
                onDeleteSnapshot = onDeleteDailySnapshot,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Date Switcher + 24-Hour Quick Strip
        item(key = "date_and_strip") {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Monitor 24 Jam (${activeTimeZone.shortCode})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${summary.hoursLoggedCount}/24 slot jam terisi · Ketuk jam untuk catat",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onPreviousDay,
                            modifier = Modifier.testTag("prev_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Hari sebelumnya",
                                tint = TextPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onTodayClick() }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ZenshinFormatters.formatDisplayDate(summary.selectedDateKey, activeTimeZone),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isToday) AmberGold else TextPrimary
                                )
                            }
                        }
                        IconButton(
                            onClick = onNextDay,
                            enabled = !isToday,
                            modifier = Modifier.testTag("next_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Hari berikutnya",
                                tint = if (isToday) TextTertiary else TextPrimary
                            )
                        }
                    }
                }

                HourSlotsStrip(
                    slotsMap = summary.hourlySlotsMap,
                    currentHour = countdown.currentHour,
                    isToday = isToday,
                    onHourClick = { hour -> onOpenLogSheet(summary.selectedDateKey, hour) }
                )
            }
        }

        // Interactive Chart Card
        item(key = "chart_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tren Reputasi Clan",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = ZenshinFormatters.formatDisplayDate(summary.selectedDateKey, activeTimeZone),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, SubtleDivider)
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                ChartToggleChip(
                                    label = "Delta",
                                    selected = chartMode == ChartMode.DELTA,
                                    onClick = { onChartModeChange(ChartMode.DELTA) },
                                    testTag = "chart_mode_delta"
                                )
                                ChartToggleChip(
                                    label = "Total",
                                    selected = chartMode == ChartMode.TOTAL,
                                    onClick = { onChartModeChange(ChartMode.TOTAL) },
                                    testTag = "chart_mode_total"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    HourlyReputationChart(
                        logs = summary.logsForDay,
                        chartMode = chartMode,
                        hourlyTarget = config.hourlyTarget,
                        onSelectLog = { log ->
                            onOpenLogSheet(log.dateKey, log.hourSlot.toInt())
                        }
                    )
                }
            }
        }

        // 2x2 KPI Tiles + Daily Target Progress
        item(key = "kpi_grid") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        icon = Icons.Rounded.Speed,
                        accent = JadePositive,
                        label = "RATA-RATA / JAM",
                        value = ZenshinFormatters.formatSignedDelta(summary.averageHourlyGain),
                        subtext = "Berdasarkan selisih jam",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        icon = Icons.Rounded.LocalFireDepartment,
                        accent = AmberGold,
                        label = "JAM PUNCAK",
                        value = summary.peakLog?.formattedHour ?: "—",
                        subtext = summary.peakLog?.let {
                            "${ZenshinFormatters.formatSignedDelta(it.delta)} rep"
                        } ?: "Belum ada lonjakan",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        icon = Icons.Rounded.Groups,
                        accent = CrimsonPrimary,
                        label = "RATA-RATA AKTIF",
                        value = if (summary.averageActiveMembers > 0L) "${summary.averageActiveMembers}" else "—",
                        subtext = "Ninja aktif per jam",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        icon = Icons.Rounded.Flag,
                        accent = AmberGold,
                        label = "TARGET / JAM",
                        value = "+${ZenshinFormatters.formatCompact(config.hourlyTarget)}",
                        subtext = "Ketuk untuk ubah",
                        onClick = onEditConfig,
                        modifier = Modifier.weight(1f)
                    )
                }

                val dailyTarget = config.dailyTarget.coerceAtLeast(1L)
                val progress = (summary.totalDailyGain.toFloat() / dailyTarget.toFloat()).coerceIn(0f, 1f)
                val percent = (progress * 100f).toInt()
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onEditConfig() }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = AmberGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Target Harian",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = "$percent%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (percent >= 100) JadePositive else AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (percent >= 100) JadePositive else CrimsonPrimary,
                            trackColor = SlateOverlay,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${ZenshinFormatters.formatSignedDelta(summary.totalDailyGain)} rep hari ini",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Target: +${ZenshinFormatters.formatNumber(config.dailyTarget)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary
                            )
                        }
                    }
                }
            }
        }

        // Section Header for Hourly Feed
        item(key = "feed_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = CrimsonPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Catatan Jam ke Jam",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "${summary.logsForDay.size} catatan",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        if (summary.logsForDay.isEmpty()) {
            item(key = "empty_day") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SlateElevated,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.size(64.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.img_zenshin_crest_1798453427305,
                                contentDescription = "Lambang $heroClanName",
                                placeholder = crestPreview,
                                error = crestPreview,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Belum ada catatan jam ini",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Mulai catat total reputasi $heroClanName tiap jam untuk memantau kenaikan dan jam puncak otomatis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                onOpenLogSheet(summary.selectedDateKey, countdown.currentHour)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("empty_state_log_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Catat Jam ${countdown.currentHour.toString().padStart(2, '0')}:00",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = summary.logsForDay.sortedByDescending { it.hourSlot },
                key = { it.id.ifBlank { it.sortKey } }
            ) { log ->
                HourlyLogCard(
                    log = log,
                    timeZone = activeTimeZone,
                    onEdit = { onOpenLogSheet(log.dateKey, log.hourSlot.toInt()) },
                    onDelete = { onDeleteLog(log) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun ChartToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) CrimsonPrimary else Color.Transparent,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(9.dp))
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
                color = if (selected) Color.White else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun KpiTile(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    subtext: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cardModifier = modifier
        .clip(RoundedCornerShape(18.dp))
        .let { m -> if (onClick != null) m.clickable { onClick() } else m }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = cardModifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = NumericStatStyle,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtext,
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HourlyLogCard(
    log: HourlyLog,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    timeZone: AppTimeZone = AppTimeZone.INDONESIA,
    showDateBadge: Boolean = false,
    relativeStrength: Float? = null,
    modifier: Modifier = Modifier
) {
    val tagAccent = eventTagColor(log.parsedEventTag)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onEdit() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tagAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tagAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(width = 58.dp, height = 46.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = log.formattedHour,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = tagAccent
                            )
                            if (showDateBadge) {
                                Text(
                                    text = ZenshinFormatters.formatShortDate(log.dateKey, timeZone),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.78f
                                    ),
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "${ZenshinFormatters.formatNumber(log.reputation)} Rep",
                            style = NumericStatStyle,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EventTagBadge(tag = log.parsedEventTag)
                            if (log.activeMembers > 0L) {
                                Text(
                                    text = "${log.activeMembers} aktif",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                DeltaPill(delta = log.delta)
            }

            if (relativeStrength != null) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { relativeStrength.coerceIn(0.03f, 1f) },
                    color = if (log.delta < 0L) CoralNegative else JadePositive,
                    trackColor = SlateOverlay,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.note.ifBlank { "Tidak ada catatan tambahan" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (log.note.isBlank()) TextTertiary else TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit jam ${log.formattedHour}",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus jam ${log.formattedHour}",
                            tint = CoralNegative.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
