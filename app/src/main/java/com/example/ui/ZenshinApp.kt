package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.ClanMember
import com.example.data.DailySnapshotRecord
import com.example.data.HourlyLog
import com.example.data.LiveClanEntry
import com.example.data.LocalSnapshotStore
import com.example.data.UiState
import com.example.data.ZenshinFormatters
import com.example.data.ZenshinRepository
import com.example.ui.components.ClanConfigSheet
import com.example.ui.components.DailySnapshotDetailSheet
import com.example.ui.components.HourlyLogSheet
import com.example.ui.components.MemberSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClanRosterScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LiveClanMembersSheet
import com.example.ui.screens.LiveRankingScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralNegative
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ZenshinViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("Pantau", Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_dashboard"),
    RANKING("Ranking", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_ranking"),
    LEADERBOARD("Leader", Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard, "nav_leaderboard"),
    HISTORY("Riwayat", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    CLAN("Clan", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_clan")
}

@Composable
fun ZenshinAppRoot() {
    val context = LocalContext.current
    val isFirebaseReady = remember(context) {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(context) != null
            }
        } catch (_: Exception) {
            false
        }
    }

    if (!isFirebaseReady) {
        LiveStandaloneZenshinApp()
        return
    }

    var currentUser by remember {
        mutableStateOf(
            try {
                Firebase.auth.currentUser
            } catch (_: Exception) {
                null
            }
        )
    }

    DisposableEffect(Unit) {
        val auth = try {
            Firebase.auth
        } catch (_: Exception) {
            return@DisposableEffect onDispose {}
        }
        val listener = FirebaseAuth.AuthStateListener { updatedAuth ->
            currentUser = updatedAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {
            currentUser = try {
                Firebase.auth.currentUser
            } catch (_: Exception) {
                null
            }
        })
    } else {
        key(user.uid) {
            AuthenticatedZenshinApp(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedZenshinApp(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    val viewModel: ZenshinViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ZenshinViewModel(
                    repository = ZenshinRepository(db),
                    currentUserId = currentUserId,
                    localStore = LocalSnapshotStore(app.applicationContext),
                    appContext = app.applicationContext
                )
            }
        }
    )

    val configState by viewModel.configState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val summary by viewModel.dailySummary.collectAsStateWithLifecycle()
    val countdown by viewModel.countdown.collectAsStateWithLifecycle()
    val chartMode by viewModel.chartMode.collectAsStateWithLifecycle()
    val activeTimeZone by viewModel.activeTimeZone.collectAsStateWithLifecycle()
    val selectedTimeWindow by viewModel.selectedTimeWindow.collectAsStateWithLifecycle()
    val memberSortMode by viewModel.memberSortMode.collectAsStateWithLifecycle()
    val memberMovement by viewModel.memberMovementSummary.collectAsStateWithLifecycle()
    val liveTrackedMembers by viewModel.liveTrackedMembers.collectAsStateWithLifecycle()
    val isSyncingMembers by viewModel.isSyncingMembers.collectAsStateWithLifecycle()
    val filterTag by viewModel.historyFilterTag.collectAsStateWithLifecycle()
    val todayOnly by viewModel.historyTodayOnly.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isSyncingLive by viewModel.isSyncingLive.collectAsStateWithLifecycle()
    val liveRankingState by viewModel.liveRankingState.collectAsStateWithLifecycle()
    val liveTrackedClan by viewModel.liveTrackedClan.collectAsStateWithLifecycle()
    val liveMembersDetail by viewModel.liveMembersDetail.collectAsStateWithLifecycle()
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

    val config = (configState as? UiState.Success)?.data ?: ClanConfig()
    val allLogs = (logsState as? UiState.Success)?.data.orEmpty()
    val members = (membersState as? UiState.Success)?.data.orEmpty()
    val streamError = (logsState as? UiState.Error)?.message
        ?: (configState as? UiState.Error)?.message

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var logSheetTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var inspectingLiveClan by remember { mutableStateOf<LiveClanEntry?>(null) }
    var inspectingDailySnapshot by remember { mutableStateOf<DailySnapshotRecord?>(null) }
    var showConfigSheet by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<ClanMember?>(null) }
    var showMemberSheet by remember { mutableStateOf(false) }
    var logToDelete by remember { mutableStateOf<HourlyLog?>(null) }
    var memberToDelete by remember { mutableStateOf<ClanMember?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (selectedTab != AppTab.DASHBOARD) {
        BackHandler { selectedTab = AppTab.DASHBOARD }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == AppTab.DASHBOARD || selectedTab == AppTab.HISTORY) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            logSheetTarget = summary.selectedDateKey to countdown.currentHour
                        },
                        containerColor = CrimsonPrimary,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(18.dp),
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Catat Jam", style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.testTag("fab_log_hour")
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        contentColor = TextPrimary,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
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
                        AppTab.entries.forEach { tab ->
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
                        label = "tab_crossfade",
                        modifier = Modifier.widthIn(max = 780.dp)
                    ) { tab ->
                        when (tab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                config = config,
                                summary = summary,
                                countdown = countdown,
                                chartMode = chartMode,
                                activeTimeZone = activeTimeZone,
                                selectedTimeWindow = selectedTimeWindow,
                                memberSortMode = memberSortMode,
                                memberMovement = memberMovement,
                                liveMembersState = liveTrackedMembers,
                                isSyncingMembers = isSyncingMembers,
                                errorMessage = streamError,
                                liveTrackedClan = liveTrackedClan,
                                isSyncingLive = isSyncingLive,
                                onChartModeChange = viewModel::setChartMode,
                                onTimeWindowChange = viewModel::setTimeWindow,
                                onMemberSortModeChange = viewModel::setMemberSortMode,
                                onTimeZoneToggle = {
                                    val next = if (activeTimeZone == AppTimeZone.INDONESIA) {
                                        AppTimeZone.SINGAPORE
                                    } else {
                                        AppTimeZone.INDONESIA
                                    }
                                    viewModel.setTimeZone(next)
                                },
                                onRefreshMembers = {
                                    viewModel.syncLiveMembersNow(silent = false, forceSnapshotSave = false)
                                },
                                onPreviousDay = viewModel::selectPreviousDay,
                                onNextDay = viewModel::selectNextDay,
                                onTodayClick = viewModel::selectToday,
                                onOpenLogSheet = { dateKey, hour ->
                                    logSheetTarget = dateKey to hour
                                },
                                onSyncLiveNow = { viewModel.syncAndRecordCurrentHour(silent = false) },
                                onEditConfig = { showConfigSheet = true },
                                onDeleteLog = { logToDelete = it },
                                autoSyncEnabled = autoSyncEnabled,
                                lastSyncMs = lastSyncMs,
                                localSnapshotsCount = localSnapshots.count {
                                    it.clanId == (liveTrackedClan?.clanId ?: config.trackedClanId)
                                },
                                dailySnapshots = dailySnapshots,
                                movementEvents = movementEvents,
                                recentMemberDeltas = recentMemberDeltas,
                                onToggleAutoSync = viewModel::toggleAutoSync,
                                onSelectDailySnapshot = { inspectingDailySnapshot = it },
                                onDeleteDailySnapshot = viewModel::deleteDailySnapshot,
                                snapshotDateKey = snapshotDateKey,
                                timeSlots = availableTimeSlots,
                                selectedTimeSlot = selectedTimeSlot,
                                onTimeSlotSelected = viewModel::selectTimeSlot,
                                onShiftSnapshotDate = viewModel::shiftSnapshotDate,
                                onResetSnapshotDateToday = viewModel::resetSnapshotDateToday,
                                rivalEvents = rivalEvents,
                                rivalAlertEnabled = rivalAlertEnabled,
                                rivalAlertTopN = rivalAlertTopN,
                                onClearRivalEvents = viewModel::clearRivalEvents
                            )
                            AppTab.RANKING -> LiveRankingScreen(
                                rankingState = liveRankingState,
                                trackedClanId = liveTrackedClan?.clanId ?: config.trackedClanId,
                                activeTimeZone = activeTimeZone,
                                isSyncing = isSyncingLive,
                                onRefresh = { viewModel.refreshLiveRankings(showToast = true) },
                                onClanClick = { clan ->
                                    inspectingLiveClan = clan
                                    viewModel.loadClanMembersDetail(clan.clanId)
                                }
                            )
                            AppTab.LEADERBOARD -> LeaderboardScreen(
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
                            AppTab.HISTORY -> HistoryScreen(
                                allLogs = allLogs,
                                config = config,
                                activeTimeZone = activeTimeZone,
                                filterTag = filterTag,
                                todayOnly = todayOnly,
                                onFilterTagChange = viewModel::setHistoryFilterTag,
                                onTodayOnlyChange = viewModel::setHistoryTodayOnly,
                                onEditLog = { log ->
                                    logSheetTarget = log.dateKey to log.hourSlot.toInt()
                                },
                                onDeleteLog = { logToDelete = it }
                            )
                            AppTab.CLAN -> ClanRosterScreen(
                                config = config,
                                members = members,
                                countdown = countdown,
                                activeTimeZone = activeTimeZone,
                                currentHourLogged = summary.currentHourLogged,
                                isSyncingLive = isSyncingLive,
                                userEmail = userEmail,
                                onTimeZoneChange = viewModel::setTimeZone,
                                onEditConfig = { showConfigSheet = true },
                                onAddMember = {
                                    editingMember = null
                                    showMemberSheet = true
                                },
                                onSyncLiveMembers = { viewModel.syncLiveMembersToRoster() },
                                onEditMember = { member ->
                                    editingMember = member
                                    showMemberSheet = true
                                },
                                onDeleteMember = { memberToDelete = it },
                                onQuickAddMemberRep = { member, bonus ->
                                    viewModel.addMemberQuickRep(member, bonus)
                                },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                },
                                rivalAlertEnabled = rivalAlertEnabled,
                                rivalAlertTopN = rivalAlertTopN,
                                onToggleRivalAlert = viewModel::setRivalAlertEnabled,
                                onRivalTopNChange = viewModel::setRivalAlertTopN
                            )
                        }
                    }
                }
            }
        }
    }

    // Live Clan Members Inspection Sheet
    val inspected = inspectingLiveClan
    if (inspected != null) {
        LiveClanMembersSheet(
            clan = inspected,
            detailState = liveMembersDetail,
            isCurrentlyTracked = inspected.clanId == (liveTrackedClan?.clanId ?: config.trackedClanId),
            onDismiss = {
                inspectingLiveClan = null
                viewModel.clearClanMembersDetail()
            },
            onTrackClan = {
                viewModel.trackLiveClan(inspected, alsoRecordNow = true)
                inspectingLiveClan = null
                viewModel.clearClanMembersDetail()
                selectedTab = AppTab.DASHBOARD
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

    // Hourly Log Sheet
    val target = logSheetTarget
    if (target != null) {
        HourlyLogSheet(
            dateKey = target.first,
            initialHour = target.second,
            allLogs = allLogs,
            activeTimeZone = activeTimeZone,
            isSaving = isSaving,
            onDismiss = { logSheetTarget = null },
            onSave = { dateKey, hourSlot, rep, activeMembers, eventTag, note ->
                viewModel.saveHourlyLog(
                    dateKey = dateKey,
                    hourSlot = hourSlot,
                    reputation = rep,
                    activeMembers = activeMembers,
                    eventTag = eventTag,
                    note = note
                ) { ok ->
                    if (ok) logSheetTarget = null
                }
            }
        )
    }

    // Clan Config Sheet
    if (showConfigSheet) {
        ClanConfigSheet(
            currentConfig = config,
            isSaving = isSaving,
            onDismiss = { showConfigSheet = false },
            onSave = { clanName, clanTag, seasonName, hourlyTarget, dailyTarget, rankLabel, timeZoneId ->
                viewModel.saveClanConfig(
                    clanName = clanName,
                    clanTag = clanTag,
                    seasonName = seasonName,
                    hourlyTarget = hourlyTarget,
                    dailyTarget = dailyTarget,
                    rankLabel = rankLabel,
                    timeZoneId = timeZoneId
                ) { ok ->
                    if (ok) showConfigSheet = false
                }
            }
        )
    }

    // Member Sheet
    if (showMemberSheet) {
        MemberSheet(
            existingMember = editingMember,
            isSaving = isSaving,
            onDismiss = { showMemberSheet = false },
            onSave = { id, nickname, role, rep, gain, active ->
                viewModel.saveMember(
                    memberId = id,
                    nickname = nickname,
                    role = role,
                    lastReputation = rep,
                    hourlyGain = gain,
                    active = active
                ) { ok ->
                    if (ok) showMemberSheet = false
                }
            }
        )
    }

    // Confirm Delete Log Dialog
    val deletingLog = logToDelete
    if (deletingLog != null) {
        AlertDialog(
            onDismissRequest = { logToDelete = null },
            containerColor = SlateElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Hapus catatan jam ${deletingLog.formattedHour}?") },
            text = {
                Text(
                    "Catatan ${ZenshinFormatters.formatNumber(deletingLog.reputation)} rep pada ${ZenshinFormatters.formatDisplayDate(deletingLog.dateKey, activeTimeZone)} akan dihapus dan selisih jam berikutnya dihitung ulang."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteHourlyLog(deletingLog)
                        logToDelete = null
                    }
                ) {
                    Text("Hapus", color = CoralNegative)
                }
            },
            dismissButton = {
                TextButton(onClick = { logToDelete = null }) {
                    Text("Batal", color = AmberGold)
                }
            }
        )
    }

    // Confirm Delete Member Dialog
    val deletingMember = memberToDelete
    if (deletingMember != null) {
        AlertDialog(
            onDismissRequest = { memberToDelete = null },
            containerColor = SlateElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Hapus anggota ${deletingMember.nickname}?") },
            text = {
                Text("Data kontribusi anggota ini akan dihapus dari daftar Clan Ninja Zenshin.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMember(deletingMember)
                        memberToDelete = null
                    }
                ) {
                    Text("Hapus", color = CoralNegative)
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToDelete = null }) {
                    Text("Batal", color = AmberGold)
                }
            }
        )
    }
}
