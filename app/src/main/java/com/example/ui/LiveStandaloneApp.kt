package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppTimeZone
import com.example.data.DailySnapshotRecord
import com.example.data.LiveClanEntry
import com.example.data.UiState
import com.example.data.ZenshinFormatters
import com.example.ui.components.DailySnapshotArchiveCard
import com.example.ui.components.DailySnapshotDetailSheet
import com.example.ui.components.LiveMovementTickerCard
import com.example.ui.components.MemberMovementErrorCard
import com.example.ui.components.MemberMovementHeaderAndControls
import com.example.ui.components.MemberMovementLoadingCard
import com.example.ui.components.MemberMovementRowCard
import com.example.ui.components.RealtimeStatusStrip
import com.example.ui.components.RivalAlertSettingsCard
import com.example.ui.components.RivalMovementFeedCard
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LiveClanMembersSheet
import com.example.ui.screens.LiveRankingScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadePositive
import com.example.ui.theme.NumericHeroStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LiveStandaloneViewModel
import kotlin.math.abs
import kotlin.math.max

private enum class StandaloneTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("Pantau", Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_standalone_dashboard"),
    RANKING("Ranking", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_standalone_ranking"),
    LEADERBOARD("Leader", Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard, "nav_standalone_leaderboard"),
    SETTINGS("Setelan", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_standalone_settings")
}

@Composable
fun LiveStandaloneZenshinApp() {
    val context = LocalContext.current
    val viewModel: LiveStandaloneViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                LiveStandaloneViewModel(app.applicationContext)
            }
        }
    )

    val config by viewModel.configState.collectAsStateWithLifecycle()
    val activeTimeZone by viewModel.activeTimeZone.collectAsStateWithLifecycle()
    val selectedWindow by viewModel.selectedTimeWindow.collectAsStateWithLifecycle()
    val sortMode by viewModel.memberSortMode.collectAsStateWithLifecycle()
    val movement by viewModel.memberMovementSummary.collectAsStateWithLifecycle()
    val liveMembersState by viewModel.liveTrackedMembers.collectAsStateWithLifecycle()
    val liveRankingState by viewModel.liveRankingState.collectAsStateWithLifecycle()
    val liveTrackedClan by viewModel.liveTrackedClan.collectAsStateWithLifecycle()
    val liveMembersDetail by viewModel.liveMembersDetail.collectAsStateWithLifecycle()
    val isSyncingLive by viewModel.isSyncingLive.collectAsStateWithLifecycle()
    val isSyncingMembers by viewModel.isSyncingMembers.collectAsStateWithLifecycle()
    val autoSyncEnabled by viewModel.autoSyncEnabled.collectAsStateWithLifecycle()
    val lastSyncMs by viewModel.lastSyncMs.collectAsStateWithLifecycle()
    val localSnapshots by viewModel.localSnapshots.collectAsStateWithLifecycle()
    val dailySnapshots by viewModel.filteredDailySnapshots.collectAsStateWithLifecycle()
    val movementEvents by viewModel.filteredMovementEvents.collectAsStateWithLifecycle()
    val recentMemberDeltas by viewModel.recentMemberDeltas.collectAsStateWithLifecycle()
    val snapshotDateKey by viewModel.snapshotDateKey.collectAsStateWithLifecycle()
    val availableTimeSlots by viewModel.availableTimeSlots.collectAsStateWithLifecycle()
    val selectedTimeSlot by viewModel.selectedTimeSlot.collectAsStateWithLifecycle()
    val rivalEvents by viewModel.rivalEvents.collectAsStateWithLifecycle()
    val rivalAlertEnabled by viewModel.rivalAlertEnabled.collectAsStateWithLifecycle()
    val rivalAlertTopN by viewModel.rivalAlertTopN.collectAsStateWithLifecycle()
    val pveLeaderboardState by viewModel.leaderboards.pveState.collectAsStateWithLifecycle()
    val pvpLeaderboardState by viewModel.leaderboards.pvpState.collectAsStateWithLifecycle()
    val pveEvents by viewModel.leaderboards.pveEvents.collectAsStateWithLifecycle()
    val pvpEvents by viewModel.leaderboards.pvpEvents.collectAsStateWithLifecycle()
    val activePvpLastSeenMs by viewModel.leaderboards.activePvpLastSeenMs.collectAsStateWithLifecycle()
    val recentPveDeltas by viewModel.leaderboards.recentPveDeltas.collectAsStateWithLifecycle()
    val isSyncingLeaderboards by viewModel.leaderboards.isSyncing.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(StandaloneTab.DASHBOARD) }
    var inspectingClan by remember { mutableStateOf<LiveClanEntry?>(null) }
    var inspectingDailySnapshot by remember { mutableStateOf<DailySnapshotRecord?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (selectedTab != StandaloneTab.DASHBOARD) {
        BackHandler { selectedTab = StandaloneTab.DASHBOARD }
    }

    val maxAbsDelta = remember(movement.items) {
        max(1L, movement.items.filter { it.hasBaseline }.maxOfOrNull { abs(it.delta) } ?: 1L)
    }

    val inspectionMode = LocalInspectionMode.current
    val bannerPreview = if (inspectionMode) painterResource(R.drawable.img_zenshin_banner_1798453430168) else null
    val crestPreview = if (inspectionMode) painterResource(R.drawable.img_zenshin_crest_1798453427305) else null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        contentColor = TextPrimary,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        StandaloneTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CrimsonPrimary,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = CrimsonPrimary.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        contentColor = TextPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        StandaloneTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CrimsonPrimary,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = CrimsonPrimary.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = selectedTab,
                        label = "standalone_crossfade",
                        modifier = Modifier.widthIn(max = 780.dp)
                    ) { tab ->
                        when (tab) {
                            StandaloneTab.DASHBOARD -> {
                                val heroClanName = liveTrackedClan?.name ?: config.clanName
                                val heroRep = liveTrackedClan?.reputation
                                    ?: (liveMembersState as? UiState.Success)?.data?.reputation
                                    ?: 0L
                                val heroTodayRep = liveTrackedClan?.todayRep
                                    ?: (liveMembersState as? UiState.Success)?.data?.todayRep
                                    ?: 0L

                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 100.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    item(key = "standalone_hero") {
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
                                                        Brush.verticalGradient(
                                                            colorStops = arrayOf(
                                                                0.0f to ObsidianBg.copy(alpha = 0.5f),
                                                                0.55f to ObsidianBg.copy(alpha = 0.82f),
                                                                1.0f to ObsidianBg.copy(alpha = 0.96f)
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
                                                    .padding(16.dp)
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
                                                                modifier = Modifier.fillMaxSize().clip(CircleShape)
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
                                                                    append(" · ${config.seasonName}")
                                                                    if (config.rankLabel.isNotBlank()) {
                                                                        append(" · ${config.rankLabel}")
                                                                    }
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = AmberGold
                                                            )
                                                        }
                                                    }

                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = SlateElevated.copy(alpha = 0.9f),
                                                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .height(40.dp)
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { viewModel.toggleTimeZone() }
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
                                                        Text(
                                                            text = "REPUTASI LIVE",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = TextSecondary
                                                        )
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
                                                            .clickable(enabled = !isSyncingMembers && !isSyncingLive) {
                                                                viewModel.syncLiveMembersNow(silent = false)
                                                                viewModel.refreshLiveRankings(showToast = false)
                                                            }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            if (isSyncingMembers || isSyncingLive) {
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

                                                if (heroTodayRep > 0L) {
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = "Hari ini +${ZenshinFormatters.formatNumber(heroTodayRep)} Rep · Mode Live Langsung",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = JadePositive
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    item(key = "standalone_realtime_strip") {
                                        RealtimeStatusStrip(
                                            autoSyncEnabled = autoSyncEnabled,
                                            lastSyncMs = lastSyncMs,
                                            activeTimeZone = activeTimeZone,
                                            savedDaysCount = dailySnapshots.size,
                                            savedSnapshotsCount = localSnapshots.count { it.clanId == config.trackedClanId },
                                            onToggleAutoSync = viewModel::toggleAutoSync,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }

                                    item(key = "standalone_controls") {
                                        MemberMovementHeaderAndControls(
                                            movement = movement,
                                            activeTimeZone = activeTimeZone,
                                            selectedWindow = selectedWindow,
                                            sortMode = sortMode,
                                            isSyncingMembers = isSyncingMembers,
                                            onTimeWindowChange = viewModel::setTimeWindow,
                                            onSortModeChange = viewModel::setMemberSortMode,
                                            onRefreshMembers = { viewModel.syncLiveMembersNow(silent = false) },
                                            snapshotDateKey = snapshotDateKey,
                                            timeSlots = availableTimeSlots,
                                            selectedTimeSlot = selectedTimeSlot,
                                            onTimeSlotSelected = viewModel::selectTimeSlot,
                                            onShiftSnapshotDate = viewModel::shiftSnapshotDate,
                                            onResetSnapshotDateToday = viewModel::resetSnapshotDateToday
                                        )
                                    }

                                    item(key = "standalone_live_ticker") {
                                        LiveMovementTickerCard(
                                            events = movementEvents,
                                            activeTimeZone = activeTimeZone,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }

                                    item(key = "standalone_rival_feed") {
                                        RivalMovementFeedCard(
                                            events = rivalEvents,
                                            activeTimeZone = activeTimeZone,
                                            alertsEnabled = rivalAlertEnabled,
                                            topNFilter = rivalAlertTopN,
                                            onClearEvents = viewModel::clearRivalEvents,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }

                                    when (liveMembersState) {
                                        UiState.Loading -> item(key = "st_loading") {
                                            MemberMovementLoadingCard(modifier = Modifier.padding(horizontal = 16.dp))
                                        }
                                        is UiState.Error -> item(key = "st_error") {
                                            MemberMovementErrorCard(
                                                message = (liveMembersState as UiState.Error).message,
                                                onRetry = { viewModel.syncLiveMembersNow(silent = false) },
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                        is UiState.Success -> {
                                            items(
                                                items = movement.items,
                                                key = { "st_member_${it.member.name}_${it.rank}" }
                                            ) { item ->
                                                MemberMovementRowCard(
                                                    item = item,
                                                    window = selectedWindow,
                                                    maxAbsDelta = maxAbsDelta,
                                                    recentDelta = recentMemberDeltas[item.member.name.lowercase()],
                                                    modifier = Modifier.padding(horizontal = 16.dp)
                                                )
                                            }
                                        }
                                    }

                                    item(key = "standalone_daily_archive") {
                                        DailySnapshotArchiveCard(
                                            dailySnapshots = dailySnapshots,
                                            activeTimeZone = activeTimeZone,
                                            onSelectSnapshot = { inspectingDailySnapshot = it },
                                            onDeleteSnapshot = viewModel::deleteDailySnapshot,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                            StandaloneTab.RANKING -> LiveRankingScreen(
                                rankingState = liveRankingState,
                                trackedClanId = config.trackedClanId,
                                activeTimeZone = activeTimeZone,
                                isSyncing = isSyncingLive,
                                onRefresh = { viewModel.refreshLiveRankings(showToast = true) },
                                onClanClick = { clan ->
                                    inspectingClan = clan
                                    viewModel.loadClanMembersDetail(clan.clanId)
                                }
                            )
                            StandaloneTab.LEADERBOARD -> LeaderboardScreen(
                                pveState = pveLeaderboardState,
                                pvpState = pvpLeaderboardState,
                                pveEvents = pveEvents,
                                pvpEvents = pvpEvents,
                                activePvpLastSeenMs = activePvpLastSeenMs,
                                recentPveDeltas = recentPveDeltas,
                                activeTimeZone = activeTimeZone,
                                isSyncing = isSyncingLeaderboards,
                                onRefresh = { viewModel.leaderboards.refreshAll(showToast = true) },
                                onClearPveEvents = viewModel.leaderboards::clearPveEvents,
                                onClearPvpEvents = viewModel.leaderboards::clearPvpEvents
                            )
                            StandaloneTab.SETTINGS -> LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item(key = "st_settings_header") {
                                    Column {
                                        Text(
                                            text = "Setelan",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Zona waktu dan informasi sinkronisasi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                item(key = "st_tz_card") {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = SlateSurface,
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                text = "Zona Waktu Pemantauan",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                AppTimeZone.entries.forEach { tz ->
                                                    val selected = tz == activeTimeZone
                                                    Surface(
                                                        shape = RoundedCornerShape(14.dp),
                                                        color = if (selected) AmberGold.copy(alpha = 0.18f) else SlateElevated,
                                                        border = BorderStroke(
                                                            if (selected) 1.5.dp else 1.dp,
                                                            if (selected) AmberGold else HairlineBorder
                                                        ),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(58.dp)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .clickable { viewModel.setTimeZone(tz) }
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                            verticalArrangement = Arrangement.Center,
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = tz.label,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = if (selected) AmberGold else TextPrimary,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = tz.offsetLabel,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (selected) TextPrimary else TextSecondary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                item(key = "st_rival_settings") {
                                    RivalAlertSettingsCard(
                                        enabled = rivalAlertEnabled,
                                        topNFilter = rivalAlertTopN,
                                        onToggleEnabled = viewModel::setRivalAlertEnabled,
                                        onTopNChange = viewModel::setRivalAlertTopN
                                    )
                                }
                                item(key = "st_daily_archive") {
                                    DailySnapshotArchiveCard(
                                        dailySnapshots = dailySnapshots,
                                        activeTimeZone = activeTimeZone,
                                        onSelectSnapshot = { inspectingDailySnapshot = it },
                                        onDeleteSnapshot = viewModel::deleteDailySnapshot
                                    )
                                }
                                item(key = "st_cloud_note") {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = SlateSurface,
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Info,
                                                contentDescription = null,
                                                tint = AmberGold,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Mode Live Langsung aktif. Data member & ranking diambil otomatis tiap 3 detik langsung dari ninjazenshin.online, dan semua snapshot harian serta riwayat pergerakan tersimpan permanen di memori internal HP.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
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

    val inspected = inspectingClan
    if (inspected != null) {
        LiveClanMembersSheet(
            clan = inspected,
            detailState = liveMembersDetail,
            isCurrentlyTracked = inspected.clanId == config.trackedClanId,
            onDismiss = {
                inspectingClan = null
                viewModel.clearClanMembersDetail()
            },
            onTrackClan = {
                viewModel.trackLiveClan(inspected)
                inspectingClan = null
                viewModel.clearClanMembersDetail()
                selectedTab = StandaloneTab.DASHBOARD
            }
        )
    }

    val dailyRecord = inspectingDailySnapshot
    if (dailyRecord != null) {
        DailySnapshotDetailSheet(
            record = dailyRecord,
            activeTimeZone = activeTimeZone,
            onDismiss = { inspectingDailySnapshot = null }
        )
    }
}
