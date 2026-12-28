package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.DailySnapshotRecord
import com.example.data.LiveClanDetail
import com.example.data.LiveClanEntry
import com.example.data.LiveRankingSnapshot
import com.example.data.LocalMemberSnapshot
import com.example.data.LocalSnapshotStore
import com.example.data.NinjaZenshinApi
import com.example.data.PlayerMovementEvent
import com.example.data.RivalRepEvent
import com.example.data.TimeRangeSlot
import com.example.data.TimeWindow
import com.example.data.UiState
import com.example.data.ZenshinFormatters
import com.example.notifications.RivalNotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

class LiveStandaloneViewModel(
    private val appContext: Context,
    private val liveApi: NinjaZenshinApi = NinjaZenshinApi(),
    private val localStore: LocalSnapshotStore = LocalSnapshotStore(appContext)
) : ViewModel() {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _activeTimeZone = MutableStateFlow(
        AppTimeZone.fromId(prefs.getString(KEY_TIME_ZONE, AppTimeZone.INDONESIA.id))
    )
    val activeTimeZone: StateFlow<AppTimeZone> = _activeTimeZone.asStateFlow()

    private val _autoSyncEnabled = MutableStateFlow(true)
    val autoSyncEnabled: StateFlow<Boolean> = _autoSyncEnabled.asStateFlow()

    private val _trackedClanId = MutableStateFlow(
        prefs.getString(KEY_CLAN_ID, ClanConfig.DEFAULT_CLAN_ID) ?: ClanConfig.DEFAULT_CLAN_ID
    )
    private val _trackedClanName = MutableStateFlow(
        prefs.getString(KEY_CLAN_NAME, ClanConfig.DEFAULT_CLAN_NAME) ?: ClanConfig.DEFAULT_CLAN_NAME
    )

    private val _selectedTimeWindow = MutableStateFlow(TimeWindow.LIVE)
    val selectedTimeWindow: StateFlow<TimeWindow> = _selectedTimeWindow.asStateFlow()

    private val _snapshotDateKey = MutableStateFlow(ZenshinFormatters.todayDateKey(_activeTimeZone.value))
    val snapshotDateKey: StateFlow<String> = _snapshotDateKey.asStateFlow()

    private val _selectedTimeSlotId = MutableStateFlow<String?>(null)
    val selectedTimeSlotId: StateFlow<String?> = _selectedTimeSlotId.asStateFlow()

    private val _memberSortMode = MutableStateFlow(MemberSortMode.MOVEMENT)
    val memberSortMode: StateFlow<MemberSortMode> = _memberSortMode.asStateFlow()

    private val _liveRankingState = MutableStateFlow<UiState<LiveRankingSnapshot>>(UiState.Loading)
    val liveRankingState: StateFlow<UiState<LiveRankingSnapshot>> = _liveRankingState.asStateFlow()

    private val _liveTrackedMembers = MutableStateFlow<UiState<LiveClanDetail>>(UiState.Loading)
    val liveTrackedMembers: StateFlow<UiState<LiveClanDetail>> = _liveTrackedMembers.asStateFlow()

    private val _liveMembersDetail = MutableStateFlow<UiState<LiveClanDetail>?>(null)
    val liveMembersDetail: StateFlow<UiState<LiveClanDetail>?> = _liveMembersDetail.asStateFlow()

    private val _isSyncingLive = MutableStateFlow(false)
    val isSyncingLive: StateFlow<Boolean> = _isSyncingLive.asStateFlow()

    private val _isSyncingMembers = MutableStateFlow(false)
    val isSyncingMembers: StateFlow<Boolean> = _isSyncingMembers.asStateFlow()

    private val _lastSyncMs = MutableStateFlow(0L)
    val lastSyncMs: StateFlow<Long> = _lastSyncMs.asStateFlow()

    private val _localSnapshots = MutableStateFlow<List<LocalMemberSnapshot>>(emptyList())
    val localSnapshots: StateFlow<List<LocalMemberSnapshot>> = _localSnapshots.asStateFlow()

    private val _dailySnapshots = MutableStateFlow<List<DailySnapshotRecord>>(emptyList())
    val dailySnapshots: StateFlow<List<DailySnapshotRecord>> = _dailySnapshots.asStateFlow()

    private val _movementEvents = MutableStateFlow<List<PlayerMovementEvent>>(emptyList())
    val movementEvents: StateFlow<List<PlayerMovementEvent>> = _movementEvents.asStateFlow()

    private val _recentMemberDeltas = MutableStateFlow<Map<String, Long>>(emptyMap())
    val recentMemberDeltas: StateFlow<Map<String, Long>> = _recentMemberDeltas.asStateFlow()

    private val _rivalEvents = MutableStateFlow<List<RivalRepEvent>>(emptyList())
    val rivalEvents: StateFlow<List<RivalRepEvent>> = _rivalEvents.asStateFlow()

    private val _rivalAlertEnabled = MutableStateFlow(RivalNotificationHelper.isEnabled(appContext))
    val rivalAlertEnabled: StateFlow<Boolean> = _rivalAlertEnabled.asStateFlow()

    private val _rivalAlertTopN = MutableStateFlow(RivalNotificationHelper.getTopNFilter(appContext))
    val rivalAlertTopN: StateFlow<Int> = _rivalAlertTopN.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val leaderboards = LeaderboardTracker(
        scope = viewModelScope,
        liveApi = liveApi,
        localStore = localStore,
        events = _events
    )

    private val _countdown = MutableStateFlow(computeCountdown(_activeTimeZone.value))
    val countdown: StateFlow<HourCountdown> = _countdown.asStateFlow()

    private val isFetchingMembers = AtomicBoolean(false)
    private val isFetchingRankings = AtomicBoolean(false)
    private var previousDetailByClan = mutableMapOf<String, LiveClanDetail>()
    private var previousRankingByClanId = mutableMapOf<String, LiveClanEntry>()
    private var recentDeltaTimestamps = mutableMapOf<String, Pair<Long, Long>>()
    private var lastSnapshotSaveMsByClan = mutableMapOf<String, Long>()
    private var lastDailySaveMsByClan = mutableMapOf<String, Long>()
    private var lastRankingPollMs = 0L

    val configState: StateFlow<ClanConfig> = combine(
        _trackedClanId,
        _trackedClanName,
        _activeTimeZone,
        _liveRankingState
    ) { clanId, clanName, tz, rankUi ->
        val snap = (rankUi as? UiState.Success)?.data
        val clan = snap?.clans?.firstOrNull { it.clanId == clanId }
        val shortTag = (clan?.name ?: clanName)
            .split(" ")
            .filter { it.isNotBlank() }
            .take(3)
            .joinToString("") { it.first().uppercase() }
            .take(6)
            .ifBlank { ClanConfig.DEFAULT_CLAN_TAG }
        ClanConfig(
            clanName = clan?.name ?: clanName,
            clanTag = shortTag,
            seasonName = snap?.seasonName ?: "Season 5",
            rankLabel = clan?.let { "Rank #${it.rank}" } ?: "",
            trackedClanId = clanId,
            timeZoneId = tz.id
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ClanConfig()
    )

    val liveTrackedClan: StateFlow<LiveClanEntry?> = combine(
        _liveRankingState,
        _trackedClanId,
        _trackedClanName
    ) { rankUi, clanId, clanName ->
        val snap = (rankUi as? UiState.Success)?.data ?: return@combine null
        snap.clans.firstOrNull { it.clanId == clanId }
            ?: snap.clans.firstOrNull { it.name.equals(clanName, ignoreCase = true) }
            ?: snap.clans.firstOrNull { it.clanId == ClanConfig.DEFAULT_CLAN_ID }
            ?: snap.clans.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val filteredDailySnapshots: StateFlow<List<DailySnapshotRecord>> = combine(
        _dailySnapshots,
        _trackedClanId
    ) { all, clanId ->
        all.filter { it.clanId == clanId }
            .sortedByDescending { it.dateKey }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val filteredMovementEvents: StateFlow<List<PlayerMovementEvent>> = combine(
        _movementEvents,
        _trackedClanId
    ) { all, clanId ->
        all.filter { it.clanId == clanId }
            .sortedByDescending { it.timestampMs }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val availableTimeSlots: StateFlow<List<TimeRangeSlot>> = combine(
        _selectedTimeWindow,
        _snapshotDateKey,
        _activeTimeZone,
        _localSnapshots,
        _trackedClanId
    ) { window, dateKey, tz, localSnaps, clanId ->
        val snaps = localSnaps.filter { it.clanId == clanId }.map { it.toMemberSnapshot() }
        MemberMovementCalculator.buildTimeRangeSlots(
            dateKey = dateKey,
            window = window,
            tz = tz,
            snapshotsForClan = snaps
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val selectedTimeSlot: StateFlow<TimeRangeSlot?> = combine(
        availableTimeSlots,
        _selectedTimeSlotId
    ) { slots, selectedId ->
        if (selectedId == null) null else slots.firstOrNull { it.id == selectedId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val memberMovementSummary: StateFlow<MemberMovementSummary> = combine(
        _liveTrackedMembers,
        _localSnapshots,
        combine(_selectedTimeWindow, selectedTimeSlot) { w, s -> w to s },
        _memberSortMode,
        configState
    ) { membersUi, snaps, windowAndSlot, sortMode, cfg ->
        val (window, slot) = windowAndSlot
        val detail = (membersUi as? UiState.Success)?.data
        val clanId = detail?.clanId?.ifBlank { cfg.trackedClanId } ?: cfg.trackedClanId
        val clanName = detail?.name?.ifBlank { cfg.clanName } ?: cfg.clanName
        val clanSnaps = snaps.filter { it.clanId == clanId }.map { it.toMemberSnapshot() }

        MemberMovementCalculator.computeSummary(
            detail = detail,
            allSnapsForClan = clanSnaps,
            window = window,
            selectedSlot = slot,
            sortMode = sortMode,
            clanId = clanId,
            clanName = clanName
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = MemberMovementSummary(
            window = TimeWindow.LIVE,
            clanName = ClanConfig.DEFAULT_CLAN_NAME,
            clanId = ClanConfig.DEFAULT_CLAN_ID,
            currentCapturedAtMs = 0L,
            baselineCapturedAtMs = null,
            isExactWindowMatch = true,
            totalWindowGain = 0L,
            activeMoversCount = 0,
            topMover = null,
            items = emptyList()
        )
    )

    init {
        // Hydrate persisted phone-memory snapshots immediately
        leaderboards.hydrateFromLocal()
        viewModelScope.launch {
            val savedSnaps = localStore.loadMemberSnapshots()
            val savedDaily = localStore.loadDailySnapshots()
            val savedEvents = localStore.loadMovementEvents()
            val savedRivalEvents = localStore.loadRivalEvents()
            _localSnapshots.value = savedSnaps
            _dailySnapshots.value = savedDaily
            _movementEvents.value = savedEvents
            _rivalEvents.value = savedRivalEvents
            RivalNotificationHelper.ensureChannel(appContext)

            // Seed latest known member state per clan from phone memory for instant offline display
            val clanId = _trackedClanId.value
            val latestSaved = savedSnaps.lastOrNull { it.clanId == clanId }
            if (latestSaved != null && _liveTrackedMembers.value !is UiState.Success) {
                val restored = LiveClanDetail(
                    clanId = latestSaved.clanId,
                    name = latestSaved.clanName,
                    reputation = latestSaved.totalRep,
                    todayRep = latestSaved.todayRep,
                    members = latestSaved.members,
                    fetchedAtMillis = latestSaved.capturedAtMs
                )
                _liveTrackedMembers.value = UiState.Success(restored)
                previousDetailByClan[clanId] = restored
                _lastSyncMs.value = latestSaved.capturedAtMs
                lastSnapshotSaveMsByClan[clanId] = latestSaved.capturedAtMs
            }
        }

        // Start immediate initial sync
        refreshLiveRankings(showToast = false)
        lastRankingPollMs = System.currentTimeMillis()
        syncLiveMembersNow(silent = true)
        leaderboards.refreshAll(showToast = false)

        // Countdown ticker (1s) + expired live badge cleanup
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                _countdown.value = computeCountdown(_activeTimeZone.value)
                pruneExpiredRecentDeltas(now)
                leaderboards.pruneExpired(now)
                delay(1000L)
            }
        }

        // Real-time 3-second polling loop (members every 3s, top-100 ranking every 10s, PVE/PVP every 15s)
        viewModelScope.launch {
            while (true) {
                delay(REALTIME_POLL_MS)
                if (_autoSyncEnabled.value) {
                    syncLiveMembersNow(silent = true, isAutoPoll = true)
                    val now = System.currentTimeMillis()
                    if (now - lastRankingPollMs >= RANKING_POLL_MS) {
                        lastRankingPollMs = now
                        refreshLiveRankings(showToast = false)
                    }
                    leaderboards.pollIfDue(now)
                }
            }
        }
    }

    fun toggleAutoSync() {
        val next = !_autoSyncEnabled.value
        _autoSyncEnabled.value = next
        _events.tryEmit(
            if (next) "Auto-sinkron real-time 3 detik diaktifkan."
            else "Auto-sinkron real-time dijeda."
        )
        if (next) {
            syncLiveMembersNow(silent = true)
        }
    }

    fun setTimeWindow(window: TimeWindow) {
        _selectedTimeWindow.value = window
        _selectedTimeSlotId.value = null
    }

    fun selectTimeSlot(slot: TimeRangeSlot?) {
        _selectedTimeSlotId.value = if (_selectedTimeSlotId.value == slot?.id) null else slot?.id
    }

    fun shiftSnapshotDate(offsetDays: Int) {
        val tz = _activeTimeZone.value
        val next = ZenshinFormatters.shiftDateKey(_snapshotDateKey.value, offsetDays, tz)
        val today = ZenshinFormatters.todayDateKey(tz)
        if (next <= today) {
            _snapshotDateKey.value = next
            _selectedTimeSlotId.value = null
        }
    }

    fun resetSnapshotDateToday() {
        _snapshotDateKey.value = ZenshinFormatters.todayDateKey(_activeTimeZone.value)
        _selectedTimeSlotId.value = null
    }

    fun setMemberSortMode(mode: MemberSortMode) {
        _memberSortMode.value = mode
    }

    fun toggleTimeZone() {
        val next = if (_activeTimeZone.value == AppTimeZone.INDONESIA) {
            AppTimeZone.SINGAPORE
        } else {
            AppTimeZone.INDONESIA
        }
        setTimeZone(next)
    }

    fun setTimeZone(tz: AppTimeZone) {
        _activeTimeZone.value = tz
        _countdown.value = computeCountdown(tz)
        prefs.edit().putString(KEY_TIME_ZONE, tz.id).apply()
        _events.tryEmit("Zona waktu diubah ke ${tz.label}.")
    }

    fun deleteDailySnapshot(record: DailySnapshotRecord) {
        viewModelScope.launch {
            val remaining = localStore.deleteDailySnapshot(record.clanId, record.dateKey)
            _dailySnapshots.value = remaining
            _events.tryEmit("Arsip ${record.dateKey} dihapus dari memori HP.")
        }
    }

    fun setRivalAlertEnabled(enabled: Boolean) {
        _rivalAlertEnabled.value = enabled
        RivalNotificationHelper.setEnabled(appContext, enabled)
        _events.tryEmit(
            if (enabled) "Notifikasi tim lawan diaktifkan."
            else "Notifikasi tim lawan dimatikan."
        )
    }

    fun setRivalAlertTopN(topN: Int) {
        _rivalAlertTopN.value = topN
        RivalNotificationHelper.setTopNFilter(appContext, topN)
        val label = if (topN >= 100) "Semua Top 100" else "Top $topN"
        _events.tryEmit("Filter notifikasi lawan: $label.")
    }

    fun clearRivalEvents() {
        viewModelScope.launch {
            _rivalEvents.value = localStore.clearRivalEvents()
            _events.tryEmit("Riwayat aktivitas tim lawan dibersihkan.")
        }
    }

    fun refreshLiveRankings(showToast: Boolean = true) {
        if (!isFetchingRankings.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _isSyncingLive.value = true
                if (_liveRankingState.value !is UiState.Success) {
                    _liveRankingState.value = UiState.Loading
                }
                liveApi.fetchClanRankings()
                    .onSuccess { snap ->
                        _liveRankingState.value = UiState.Success(snap)
                        lastRankingPollMs = System.currentTimeMillis()
                        handleRivalRankingUpdate(snap)
                        if (showToast) {
                            _events.tryEmit("Ranking live diperbarui (${snap.clans.size} clan).")
                        }
                    }
                    .onFailure { err ->
                        if (_liveRankingState.value !is UiState.Success) {
                            _liveRankingState.value = UiState.Error(
                                err.message ?: "Gagal mengambil data dari ninjazenshin.online."
                            )
                        }
                        if (showToast) {
                            _events.tryEmit(err.message ?: "Gagal sinkron data live.")
                        }
                    }
            } finally {
                _isSyncingLive.value = false
                isFetchingRankings.set(false)
            }
        }
    }

    private suspend fun handleRivalRankingUpdate(snapshot: LiveRankingSnapshot) {
        val prevMap = previousRankingByClanId
        val trackedId = _trackedClanId.value
        val detected = mutableListOf<RivalRepEvent>()

        if (prevMap.isNotEmpty()) {
            snapshot.clans.forEach { clan ->
                if (clan.clanId == trackedId) return@forEach
                val prev = prevMap[clan.clanId] ?: return@forEach
                val delta = clan.reputation - prev.reputation
                if (delta > 0L) {
                    detected.add(
                        RivalRepEvent(
                            id = "rival_${clan.clanId}_${snapshot.fetchedAtMillis}",
                            timestampMs = snapshot.fetchedAtMillis,
                            clanId = clan.clanId,
                            clanName = clan.name,
                            rank = clan.rank,
                            previousRep = prev.reputation,
                            newRep = clan.reputation,
                            delta = delta
                        )
                    )
                }
            }
        }

        previousRankingByClanId = snapshot.clans.associateBy { it.clanId }.toMutableMap()

        if (detected.isNotEmpty()) {
            val topN = _rivalAlertTopN.value
            val matching = detected.filter { it.rank <= topN }.sortedByDescending { it.delta }
            if (matching.isNotEmpty()) {
                _rivalEvents.value = localStore.appendRivalEvents(matching)
                if (_rivalAlertEnabled.value) {
                    RivalNotificationHelper.notifyRivalGains(appContext, matching)
                    val top = matching.first()
                    val msg = if (matching.size == 1) {
                        "Lawan naik: #${top.rank} ${top.clanName} (+${ZenshinFormatters.formatNumber(top.delta)} Rep)"
                    } else {
                        "${matching.size} lawan naik! Tertinggi: #${top.rank} ${top.clanName} (+${ZenshinFormatters.formatNumber(top.delta)})"
                    }
                    _events.tryEmit(msg)
                }
            }
        }
    }

    fun syncLiveMembersNow(
        silent: Boolean = false,
        explicitClanId: String? = null,
        isAutoPoll: Boolean = false
    ) {
        if (!isFetchingMembers.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                if (!isAutoPoll) _isSyncingMembers.value = true
                val targetId = explicitClanId ?: _trackedClanId.value
                if (_liveTrackedMembers.value !is UiState.Success) {
                    _liveTrackedMembers.value = UiState.Loading
                }
                liveApi.fetchClanMembers(targetId)
                    .onSuccess { detail ->
                        val prev = previousDetailByClan[detail.clanId]
                        previousDetailByClan[detail.clanId] = detail
                        _liveTrackedMembers.value = UiState.Success(detail)
                        _lastSyncMs.value = detail.fetchedAtMillis

                        // Detect real-time player movements since previous poll
                        val newMovements = if (prev != null && prev.clanId == detail.clanId) {
                            detectMovements(prev, detail)
                        } else emptyList()

                        if (newMovements.isNotEmpty()) {
                            newMovements.forEach { ev ->
                                recentDeltaTimestamps[ev.memberName.lowercase()] = ev.delta to detail.fetchedAtMillis
                            }
                            pruneExpiredRecentDeltas(detail.fetchedAtMillis)
                            _movementEvents.value = localStore.appendMovementEvents(newMovements)
                        }

                        // Persist rolling member snapshot to phone memory
                        val lastSnapMs = lastSnapshotSaveMsByClan[detail.clanId]
                        val shouldSaveRolling = lastSnapMs == null ||
                            (newMovements.isNotEmpty() && detail.fetchedAtMillis - lastSnapMs >= MIN_CHANGE_SNAPSHOT_MS) ||
                            (detail.fetchedAtMillis - lastSnapMs >= HEARTBEAT_SNAPSHOT_MS)

                        if (shouldSaveRolling) {
                            _localSnapshots.value = localStore.saveMemberSnapshot(detail)
                            lastSnapshotSaveMsByClan[detail.clanId] = detail.fetchedAtMillis
                        }

                        // Persist daily snapshot to phone memory
                        val lastDailyMs = lastDailySaveMsByClan[detail.clanId]
                        val shouldSaveDaily = lastDailyMs == null ||
                            (newMovements.isNotEmpty() && detail.fetchedAtMillis - lastDailyMs >= MIN_DAILY_CHANGE_MS) ||
                            (detail.fetchedAtMillis - lastDailyMs >= DAILY_HEARTBEAT_MS)

                        if (shouldSaveDaily) {
                            _dailySnapshots.value = localStore.upsertDailySnapshot(detail, _activeTimeZone.value)
                            lastDailySaveMsByClan[detail.clanId] = detail.fetchedAtMillis
                        }

                        if (!silent) {
                            val clock = ZenshinFormatters.formatClock(detail.fetchedAtMillis, _activeTimeZone.value, includeSeconds = true)
                            _events.tryEmit("Data ${detail.members.size} member ${detail.name} diperbarui ($clock).")
                        }
                    }
                    .onFailure { err ->
                        if (_liveTrackedMembers.value !is UiState.Success) {
                            _liveTrackedMembers.value = UiState.Error(
                                err.message ?: "Gagal memuat daftar member live."
                            )
                        }
                        if (!silent) {
                            _events.tryEmit(err.message ?: "Gagal memuat data member live.")
                        }
                    }
            } finally {
                _isSyncingMembers.value = false
                isFetchingMembers.set(false)
            }
        }
    }

    fun loadClanMembersDetail(clanId: String) {
        viewModelScope.launch {
            _liveMembersDetail.value = UiState.Loading
            liveApi.fetchClanMembers(clanId)
                .onSuccess { _liveMembersDetail.value = UiState.Success(it) }
                .onFailure { _liveMembersDetail.value = UiState.Error(it.message ?: "Gagal memuat anggota clan.") }
        }
    }

    fun clearClanMembersDetail() {
        _liveMembersDetail.value = null
    }

    fun trackLiveClan(entry: LiveClanEntry) {
        _trackedClanId.value = entry.clanId
        _trackedClanName.value = entry.name
        recentDeltaTimestamps.clear()
        _recentMemberDeltas.value = emptyMap()
        prefs.edit()
            .putString(KEY_CLAN_ID, entry.clanId)
            .putString(KEY_CLAN_NAME, entry.name)
            .apply()
        syncLiveMembersNow(silent = true, explicitClanId = entry.clanId)
        _events.tryEmit("Sekarang memantau ${entry.name} (#${entry.rank}) real-time 3 detik.")
    }

    private fun detectMovements(prev: LiveClanDetail, current: LiveClanDetail): List<PlayerMovementEvent> {
        val prevByName = prev.members.associateBy { it.name.trim().lowercase() }
        return current.members.mapNotNull { m ->
            val old = prevByName[m.name.trim().lowercase()] ?: return@mapNotNull null
            val delta = m.rep - old.rep
            if (delta == 0L) null
            else PlayerMovementEvent(
                id = "${current.clanId}_${m.name}_${current.fetchedAtMillis}",
                timestampMs = current.fetchedAtMillis,
                clanId = current.clanId,
                memberName = m.name,
                previousRep = old.rep,
                newRep = m.rep,
                delta = delta,
                level = m.level,
                todayWins = m.todayWins
            )
        }
    }

    private fun pruneExpiredRecentDeltas(nowMs: Long) {
        val before = recentDeltaTimestamps.size
        val iterator = recentDeltaTimestamps.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMs - entry.value.second > RECENT_DELTA_TTL_MS) {
                iterator.remove()
            }
        }
        if (before != recentDeltaTimestamps.size || _recentMemberDeltas.value.size != recentDeltaTimestamps.size) {
            _recentMemberDeltas.value = recentDeltaTimestamps.mapValues { it.value.first }
        }
    }

    private fun sortItems(items: List<MemberMovementItem>, mode: MemberSortMode): List<MemberMovementItem> {
        val sorted = when (mode) {
            MemberSortMode.MOVEMENT -> items.sortedWith(
                compareByDescending<MemberMovementItem> { it.hasBaseline }
                    .thenByDescending { it.delta }
                    .thenByDescending { it.member.rep }
                    .thenBy { it.member.name.lowercase() }
            )
            MemberSortMode.TOTAL_REP -> items.sortedWith(
                compareByDescending<MemberMovementItem> { it.member.rep }
                    .thenByDescending { it.delta }
                    .thenBy { it.member.name.lowercase() }
            )
        }
        return sorted.mapIndexed { idx, item -> item.copy(rank = idx + 1) }
    }

    private fun computeCountdown(tz: AppTimeZone): HourCountdown {
        val cal = Calendar.getInstance(tz.toTimeZone())
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val secondsLeft = ((59 - minute) * 60 + (60 - second)).coerceIn(0, 3600)
        return HourCountdown(
            minutesRemaining = secondsLeft / 60,
            secondsRemaining = secondsLeft % 60,
            currentHour = hour,
            nextHour = (hour + 1) % 24
        )
    }

    private companion object {
        const val PREFS_NAME = "zenshin_live_prefs"
        const val KEY_TIME_ZONE = "time_zone_id"
        const val KEY_CLAN_ID = "tracked_clan_id"
        const val KEY_CLAN_NAME = "tracked_clan_name"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val REALTIME_POLL_MS = 3_000L
        const val RANKING_POLL_MS = 10_000L
        const val MIN_CHANGE_SNAPSHOT_MS = 15_000L
        const val HEARTBEAT_SNAPSHOT_MS = 5L * 60L * 1000L
        const val MIN_DAILY_CHANGE_MS = 10_000L
        const val DAILY_HEARTBEAT_MS = 60_000L
        const val RECENT_DELTA_TTL_MS = 60_000L
    }
}
