package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.ClanMember
import com.example.data.DailySnapshotRecord
import com.example.data.EventTag
import com.example.data.HourlyLog
import com.example.data.LiveClanDetail
import com.example.data.LiveClanEntry
import com.example.data.LiveRankingSnapshot
import com.example.data.LocalMemberSnapshot
import com.example.data.LocalSnapshotStore
import com.example.data.MemberRole
import com.example.data.MemberSnapshot
import com.example.data.NinjaZenshinApi
import com.example.data.PlayerMovementEvent
import com.example.data.RivalRepEvent
import com.example.data.TimeRangeSlot
import com.example.data.TimeWindow
import com.example.data.UiState
import com.example.data.ZenshinFormatters
import com.example.data.ZenshinRepository
import com.example.notifications.RivalNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

data class DailySummary(
    val selectedDateKey: String,
    val logsForDay: List<HourlyLog>,
    val latestLogOverall: HourlyLog?,
    val latestDelta: Long,
    val totalDailyGain: Long,
    val averageHourlyGain: Long,
    val peakLog: HourlyLog?,
    val lowestLog: HourlyLog?,
    val currentHourLogged: Boolean,
    val hoursLoggedCount: Int,
    val averageActiveMembers: Long,
    val hourlySlotsMap: Map<Int, HourlyLog>
)

data class HourCountdown(
    val minutesRemaining: Int,
    val secondsRemaining: Int,
    val currentHour: Int,
    val nextHour: Int
)

enum class ChartMode { TOTAL, DELTA }

enum class MemberSortMode(val label: String) {
    MOVEMENT("Gerak"),
    TOTAL_REP("Total Rep")
}

data class MemberMovementItem(
    val member: com.example.data.LiveMemberEntry,
    val delta: Long,
    val hasBaseline: Boolean,
    val rank: Int
)

data class MemberMovementSummary(
    val window: TimeWindow,
    val clanName: String,
    val clanId: String,
    val currentCapturedAtMs: Long,
    val baselineCapturedAtMs: Long?,
    val isExactWindowMatch: Boolean,
    val totalWindowGain: Long,
    val activeMoversCount: Int,
    val topMover: MemberMovementItem?,
    val items: List<MemberMovementItem>,
    val selectedSlotLabel: String? = null,
    val slotSnapshotCount: Int = 0
)

class ZenshinViewModel(
    private val repository: ZenshinRepository,
    private val currentUserId: String,
    private val liveApi: NinjaZenshinApi = NinjaZenshinApi(),
    private val localStore: LocalSnapshotStore? = null,
    private val appContext: Context? = null
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(ZenshinFormatters.todayDateKey(AppTimeZone.INDONESIA))
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _chartMode = MutableStateFlow(ChartMode.DELTA)
    val chartMode: StateFlow<ChartMode> = _chartMode.asStateFlow()

    private val _selectedTimeWindow = MutableStateFlow(TimeWindow.LIVE)
    val selectedTimeWindow: StateFlow<TimeWindow> = _selectedTimeWindow.asStateFlow()

    private val _snapshotDateKey = MutableStateFlow(ZenshinFormatters.todayDateKey(AppTimeZone.INDONESIA))
    val snapshotDateKey: StateFlow<String> = _snapshotDateKey.asStateFlow()

    private val _selectedTimeSlotId = MutableStateFlow<String?>(null)
    val selectedTimeSlotId: StateFlow<String?> = _selectedTimeSlotId.asStateFlow()

    private val _memberSortMode = MutableStateFlow(MemberSortMode.MOVEMENT)
    val memberSortMode: StateFlow<MemberSortMode> = _memberSortMode.asStateFlow()

    private val _autoSyncEnabled = MutableStateFlow(true)
    val autoSyncEnabled: StateFlow<Boolean> = _autoSyncEnabled.asStateFlow()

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

    private val _rivalAlertEnabled = MutableStateFlow(
        appContext?.let { RivalNotificationHelper.isEnabled(it) } ?: true
    )
    val rivalAlertEnabled: StateFlow<Boolean> = _rivalAlertEnabled.asStateFlow()

    private val _rivalAlertTopN = MutableStateFlow(
        appContext?.let { RivalNotificationHelper.getTopNFilter(it) } ?: 100
    )
    val rivalAlertTopN: StateFlow<Int> = _rivalAlertTopN.asStateFlow()

    private val _historyFilterTag = MutableStateFlow<EventTag?>(null)
    val historyFilterTag: StateFlow<EventTag?> = _historyFilterTag.asStateFlow()

    private val _historyTodayOnly = MutableStateFlow(false)
    val historyTodayOnly: StateFlow<Boolean> = _historyTodayOnly.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isSyncingLive = MutableStateFlow(false)
    val isSyncingLive: StateFlow<Boolean> = _isSyncingLive.asStateFlow()

    private val _isSyncingMembers = MutableStateFlow(false)
    val isSyncingMembers: StateFlow<Boolean> = _isSyncingMembers.asStateFlow()

    private val _liveRankingState = MutableStateFlow<UiState<LiveRankingSnapshot>>(UiState.Loading)
    val liveRankingState: StateFlow<UiState<LiveRankingSnapshot>> = _liveRankingState.asStateFlow()

    private val _liveTrackedMembers = MutableStateFlow<UiState<LiveClanDetail>>(UiState.Loading)
    val liveTrackedMembers: StateFlow<UiState<LiveClanDetail>> = _liveTrackedMembers.asStateFlow()

    private val _liveMembersDetail = MutableStateFlow<UiState<LiveClanDetail>?>(null)
    val liveMembersDetail: StateFlow<UiState<LiveClanDetail>?> = _liveMembersDetail.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val leaderboards = LeaderboardTracker(
        scope = viewModelScope,
        liveApi = liveApi,
        localStore = localStore,
        events = _events
    )

    private val _countdown = MutableStateFlow(computeCountdown(AppTimeZone.INDONESIA))
    val countdown: StateFlow<HourCountdown> = _countdown.asStateFlow()

    private val isFetchingMembers = AtomicBoolean(false)
    private val isFetchingRankings = AtomicBoolean(false)
    private var lastAutoSyncHour: Int = ZenshinFormatters.currentHourSlot(AppTimeZone.INDONESIA)
    private var lastObservedTimeZone: AppTimeZone = AppTimeZone.INDONESIA
    private var lastObservedClanId: String = ClanConfig.DEFAULT_CLAN_ID
    private var lastRankingPollMs: Long = 0L
    private var previousRankingByClanId = mutableMapOf<String, LiveClanEntry>()
    private val lastSnapshotSavedMsByClan = mutableMapOf<String, Long>()
    private val lastLocalSnapshotSavedMsByClan = mutableMapOf<String, Long>()
    private val lastDailySaveMsByClan = mutableMapOf<String, Long>()
    private val previousDetailByClan = mutableMapOf<String, LiveClanDetail>()
    private val recentDeltaTimestamps = mutableMapOf<String, Pair<Long, Long>>()

    val configState: StateFlow<UiState<ClanConfig>> = repository.observeClanConfig(currentUserId)
        .map<ClanConfig?, UiState<ClanConfig>> { config ->
            UiState.Success(config ?: ClanConfig())
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing clan config", rootError)
            emit(UiState.Error(rootError.message ?: "Gagal memuat pengaturan clan."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeTimeZone: StateFlow<AppTimeZone> = configState
        .map { state ->
            (state as? UiState.Success)?.data?.parsedTimeZone ?: AppTimeZone.INDONESIA
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppTimeZone.INDONESIA
        )

    val logsState: StateFlow<UiState<List<HourlyLog>>> = repository.observeHourlyLogs(currentUserId)
        .map<List<HourlyLog>, UiState<List<HourlyLog>>> { rawLogs ->
            UiState.Success(recomputeDeltas(rawLogs))
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing hourly logs", rootError)
            emit(UiState.Error(rootError.message ?: "Gagal memuat catatan reputasi."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val membersState: StateFlow<UiState<List<ClanMember>>> = repository.observeMembers(currentUserId)
        .map<List<ClanMember>, UiState<List<ClanMember>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing clan members", rootError)
            emit(UiState.Error(rootError.message ?: "Gagal memuat anggota clan."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val memberSnapshotsState: StateFlow<UiState<List<MemberSnapshot>>> =
        repository.observeMemberSnapshots(currentUserId)
            .map<List<MemberSnapshot>, UiState<List<MemberSnapshot>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing member snapshots", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat riwayat snapshot member."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val liveTrackedClan: StateFlow<LiveClanEntry?> = combine(
        liveRankingState,
        configState
    ) { rankState, cfgState ->
        val snapshot = (rankState as? UiState.Success)?.data ?: return@combine null
        val cfg = (cfgState as? UiState.Success)?.data ?: ClanConfig()
        findTrackedClan(snapshot, cfg)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val filteredDailySnapshots: StateFlow<List<DailySnapshotRecord>> = combine(
        _dailySnapshots,
        configState
    ) { all, cfgUi ->
        val clanId = (cfgUi as? UiState.Success)?.data?.trackedClanId?.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
            ?: ClanConfig.DEFAULT_CLAN_ID
        all.filter { it.clanId == clanId }.sortedByDescending { it.dateKey }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val filteredMovementEvents: StateFlow<List<PlayerMovementEvent>> = combine(
        _movementEvents,
        configState
    ) { all, cfgUi ->
        val clanId = (cfgUi as? UiState.Success)?.data?.trackedClanId?.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
            ?: ClanConfig.DEFAULT_CLAN_ID
        all.filter { it.clanId == clanId }.sortedByDescending { it.timestampMs }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private val mergedSnapshotsFlow = combine(
        memberSnapshotsState,
        _localSnapshots
    ) { cloudUi, localList ->
        val cloud = (cloudUi as? UiState.Success)?.data.orEmpty()
        val local = localList.map { it.toMemberSnapshot() }
        (cloud + local)
            .sortedBy { it.capturedAtMs }
            .distinctBy { "${it.clanId}_${it.capturedAtMs / 10_000L}" }
    }

    val availableTimeSlots: StateFlow<List<TimeRangeSlot>> = combine(
        _selectedTimeWindow,
        _snapshotDateKey,
        activeTimeZone,
        mergedSnapshotsFlow,
        configState
    ) { window, dateKey, tz, mergedSnaps, cfgUi ->
        val clanId = (cfgUi as? UiState.Success)?.data?.trackedClanId?.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
            ?: ClanConfig.DEFAULT_CLAN_ID
        val clanSnaps = mergedSnaps.filter { it.clanId == clanId }
        MemberMovementCalculator.buildTimeRangeSlots(
            dateKey = dateKey,
            window = window,
            tz = tz,
            snapshotsForClan = clanSnaps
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
        liveTrackedMembers,
        mergedSnapshotsFlow,
        combine(selectedTimeWindow, selectedTimeSlot) { w, s -> w to s },
        memberSortMode,
        configState
    ) { membersUi, mergedSnaps, windowAndSlot, sortMode, cfgUi ->
        val (window, slot) = windowAndSlot
        val cfg = (cfgUi as? UiState.Success)?.data ?: ClanConfig()
        val detail = (membersUi as? UiState.Success)?.data
        val clanId = detail?.clanId?.ifBlank { cfg.trackedClanId }
            ?: cfg.trackedClanId.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
        val clanName = detail?.name?.ifBlank { cfg.clanName }
            ?: cfg.clanName.ifBlank { ClanConfig.DEFAULT_CLAN_NAME }
        val clanSnaps = mergedSnaps.filter { it.clanId == clanId }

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

    val dailySummary: StateFlow<DailySummary> = combine(
        logsState,
        selectedDateKey,
        countdown,
        activeTimeZone
    ) { state, dateKey, tick, tz ->
        val allLogs = (state as? UiState.Success)?.data.orEmpty()
        val dayLogs = allLogs.filter { it.dateKey == dateKey }.sortedBy { it.hourSlot }
        val latestOverall = allLogs.maxByOrNull { it.sortKey }
        val totalGain = if (dayLogs.size >= 2) {
            dayLogs.sumOf { log -> log.delta }
        } else {
            dayLogs.firstOrNull()?.delta ?: 0L
        }
        val gainLogs = if (allLogs.size > 1) {
            val firstOverallKey = allLogs.minByOrNull { it.sortKey }?.sortKey
            dayLogs.filter { it.sortKey != firstOverallKey }
        } else {
            emptyList()
        }
        val avgGain = if (gainLogs.isNotEmpty()) {
            gainLogs.sumOf { it.delta } / gainLogs.size
        } else {
            0L
        }
        val peak = gainLogs.maxByOrNull { it.delta } ?: dayLogs.maxByOrNull { it.delta }
        val lowest = gainLogs.minByOrNull { it.delta } ?: dayLogs.minByOrNull { it.delta }
        val today = ZenshinFormatters.todayDateKey(tz)
        val currentLogged = allLogs.any { it.dateKey == today && it.hourSlot.toInt() == tick.currentHour }
        val activeLogs = dayLogs.filter { it.activeMembers > 0L }
        val avgActive = if (activeLogs.isNotEmpty()) {
            activeLogs.sumOf { it.activeMembers } / activeLogs.size
        } else {
            0L
        }

        DailySummary(
            selectedDateKey = dateKey,
            logsForDay = dayLogs,
            latestLogOverall = latestOverall,
            latestDelta = latestOverall?.delta ?: 0L,
            totalDailyGain = totalGain,
            averageHourlyGain = avgGain,
            peakLog = peak,
            lowestLog = lowest,
            currentHourLogged = currentLogged,
            hoursLoggedCount = dayLogs.size,
            averageActiveMembers = avgActive,
            hourlySlotsMap = dayLogs.associateBy { it.hourSlot.toInt() }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DailySummary(
            selectedDateKey = ZenshinFormatters.todayDateKey(AppTimeZone.INDONESIA),
            logsForDay = emptyList(),
            latestLogOverall = null,
            latestDelta = 0L,
            totalDailyGain = 0L,
            averageHourlyGain = 0L,
            peakLog = null,
            lowestLog = null,
            currentHourLogged = false,
            hoursLoggedCount = 0,
            averageActiveMembers = 0L,
            hourlySlotsMap = emptyMap()
        )
    )

    init {
        // Hydrate phone-memory snapshots immediately
        leaderboards.hydrateFromLocal()
        if (localStore != null) {
            viewModelScope.launch {
                val savedSnaps = localStore.loadMemberSnapshots()
                val savedDaily = localStore.loadDailySnapshots()
                val savedEvents = localStore.loadMovementEvents()
                val savedRivals = localStore.loadRivalEvents()
                _localSnapshots.value = savedSnaps
                _dailySnapshots.value = savedDaily
                _movementEvents.value = savedEvents
                _rivalEvents.value = savedRivals
                appContext?.let { RivalNotificationHelper.ensureChannel(it) }
                val latestSaved = savedSnaps.lastOrNull { it.clanId == lastObservedClanId }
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
                    previousDetailByClan[lastObservedClanId] = restored
                    _lastSyncMs.value = latestSaved.capturedAtMs
                    lastLocalSnapshotSavedMsByClan[lastObservedClanId] = latestSaved.capturedAtMs
                }
            }
        }

        refreshLiveRankings(showToast = false)
        lastRankingPollMs = System.currentTimeMillis()
        syncLiveMembersNow(silent = true, forceSnapshotSave = false)
        leaderboards.refreshAll(showToast = false)

        // Sync tracked clan or timezone changes from Firestore config
        viewModelScope.launch {
            configState.collect { state ->
                val cfg = (state as? UiState.Success)?.data ?: return@collect
                val newTz = cfg.parsedTimeZone
                if (newTz != lastObservedTimeZone) {
                    val wasTodayOld = _selectedDateKey.value == ZenshinFormatters.todayDateKey(lastObservedTimeZone)
                    lastObservedTimeZone = newTz
                    val tick = computeCountdown(newTz)
                    _countdown.value = tick
                    lastAutoSyncHour = tick.currentHour
                    if (wasTodayOld) {
                        _selectedDateKey.value = ZenshinFormatters.todayDateKey(newTz)
                    }
                }
                val newClanId = cfg.trackedClanId.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
                if (newClanId != lastObservedClanId) {
                    lastObservedClanId = newClanId
                    recentDeltaTimestamps.clear()
                    _recentMemberDeltas.value = emptyMap()
                    syncLiveMembersNow(silent = true, forceSnapshotSave = false, explicitClanId = newClanId)
                }
            }
        }

        // Countdown ticker (1s) + hour rollover auto-record + expired highlight cleanup
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val tz = activeTimeZone.value
                val tick = computeCountdown(tz)
                _countdown.value = tick
                pruneExpiredRecentDeltas(now)
                leaderboards.pruneExpired(now)
                if (tick.currentHour != lastAutoSyncHour) {
                    lastAutoSyncHour = tick.currentHour
                    syncAndRecordCurrentHour(silent = true)
                }
                delay(1000L)
            }
        }

        // Real-time 3-second polling loop (member JSON every 3s, top-100 ranking every 10s, PVE/PVP every 15s)
        viewModelScope.launch {
            while (true) {
                delay(REALTIME_POLL_MS)
                if (_autoSyncEnabled.value) {
                    syncLiveMembersNow(silent = true, forceSnapshotSave = false, isAutoPoll = true)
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

    fun deleteDailySnapshot(record: DailySnapshotRecord) {
        val store = localStore ?: return
        viewModelScope.launch {
            _dailySnapshots.value = store.deleteDailySnapshot(record.clanId, record.dateKey)
            _events.tryEmit("Arsip ${record.dateKey} dihapus dari memori HP.")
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
        val tz = activeTimeZone.value
        val next = ZenshinFormatters.shiftDateKey(_snapshotDateKey.value, offsetDays, tz)
        val today = ZenshinFormatters.todayDateKey(tz)
        if (next <= today) {
            _snapshotDateKey.value = next
            _selectedTimeSlotId.value = null
        }
    }

    fun resetSnapshotDateToday() {
        _snapshotDateKey.value = ZenshinFormatters.todayDateKey(activeTimeZone.value)
        _selectedTimeSlotId.value = null
    }

    fun setMemberSortMode(mode: MemberSortMode) {
        _memberSortMode.value = mode
    }

    fun setTimeZone(tz: AppTimeZone) {
        viewModelScope.launch {
            val prevTz = activeTimeZone.value
            val cfg = (configState.value as? UiState.Success)?.data ?: ClanConfig()
            val wasToday = _selectedDateKey.value == ZenshinFormatters.todayDateKey(prevTz)
            val result = repository.saveClanConfig(
                userId = currentUserId,
                clanName = cfg.clanName,
                clanTag = cfg.clanTag,
                seasonName = cfg.seasonName,
                hourlyTarget = cfg.hourlyTarget,
                dailyTarget = cfg.dailyTarget,
                rankLabel = cfg.rankLabel,
                trackedClanId = cfg.trackedClanId.ifBlank { ClanConfig.DEFAULT_CLAN_ID },
                timeZoneId = tz.id
            )
            result.onSuccess {
                lastObservedTimeZone = tz
                val tick = computeCountdown(tz)
                _countdown.value = tick
                lastAutoSyncHour = tick.currentHour
                if (wasToday) {
                    _selectedDateKey.value = ZenshinFormatters.todayDateKey(tz)
                }
                _events.tryEmit("Zona waktu diubah ke ${tz.label}.")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal menyimpan zona waktu.")
            }
        }
    }

    fun setRivalAlertEnabled(enabled: Boolean) {
        _rivalAlertEnabled.value = enabled
        appContext?.let { RivalNotificationHelper.setEnabled(it, enabled) }
        _events.tryEmit(
            if (enabled) "Notifikasi tim lawan diaktifkan."
            else "Notifikasi tim lawan dimatikan."
        )
    }

    fun setRivalAlertTopN(topN: Int) {
        _rivalAlertTopN.value = topN
        appContext?.let { RivalNotificationHelper.setTopNFilter(it, topN) }
        val label = if (topN >= 100) "Semua Top 100" else "Top $topN"
        _events.tryEmit("Filter notifikasi lawan: $label.")
    }

    fun clearRivalEvents() {
        val store = localStore ?: return
        viewModelScope.launch {
            _rivalEvents.value = store.clearRivalEvents()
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
                val result = liveApi.fetchClanRankings()
                result.onSuccess { snapshot ->
                    _liveRankingState.value = UiState.Success(snapshot)
                    lastRankingPollMs = System.currentTimeMillis()
                    handleRivalRankingUpdate(snapshot)
                    if (showToast) {
                        _events.tryEmit("Data live diperbarui (${snapshot.clans.size} clan · ${snapshot.seasonName}).")
                    }
                }.onFailure { err ->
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
        val cfg = (configState.value as? UiState.Success)?.data ?: ClanConfig()
        val trackedId = liveTrackedClan.value?.clanId
            ?: cfg.trackedClanId.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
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
                if (localStore != null) {
                    _rivalEvents.value = localStore.appendRivalEvents(matching)
                } else {
                    _rivalEvents.value = (matching + _rivalEvents.value).distinctBy { it.id }.take(80)
                }
                if (_rivalAlertEnabled.value) {
                    appContext?.let { RivalNotificationHelper.notifyRivalGains(it, matching) }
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
        forceSnapshotSave: Boolean = false,
        explicitClanId: String? = null,
        isAutoPoll: Boolean = false
    ) {
        if (!forceSnapshotSave && !isFetchingMembers.compareAndSet(false, true)) return
        if (forceSnapshotSave) isFetchingMembers.set(true)

        viewModelScope.launch {
            try {
                if (!isAutoPoll) _isSyncingMembers.value = true
                val cfg = (configState.value as? UiState.Success)?.data ?: ClanConfig()
                val targetId = explicitClanId
                    ?: liveTrackedClan.value?.clanId
                    ?: cfg.trackedClanId.ifBlank { ClanConfig.DEFAULT_CLAN_ID }

                if (_liveTrackedMembers.value !is UiState.Success) {
                    _liveTrackedMembers.value = UiState.Loading
                }

                val result = liveApi.fetchClanMembers(targetId)
                result.onSuccess { detail ->
                    val prev = previousDetailByClan[detail.clanId]
                    previousDetailByClan[detail.clanId] = detail
                    _liveTrackedMembers.value = UiState.Success(detail)
                    _lastSyncMs.value = detail.fetchedAtMillis

                    // Detect real-time player movements
                    val newMovements = if (prev != null && prev.clanId == detail.clanId) {
                        detectMovements(prev, detail)
                    } else emptyList()

                    if (newMovements.isNotEmpty()) {
                        newMovements.forEach { ev ->
                            recentDeltaTimestamps[ev.memberName.lowercase()] = ev.delta to detail.fetchedAtMillis
                        }
                        pruneExpiredRecentDeltas(detail.fetchedAtMillis)
                        if (localStore != null) {
                            _movementEvents.value = localStore.appendMovementEvents(newMovements)
                        }
                    }

                    // Persist rolling & daily snapshots directly to phone memory
                    if (localStore != null) {
                        val lastLocalMs = lastLocalSnapshotSavedMsByClan[detail.clanId]
                        val shouldSaveLocal = forceSnapshotSave ||
                            lastLocalMs == null ||
                            (newMovements.isNotEmpty() && detail.fetchedAtMillis - lastLocalMs >= MIN_LOCAL_CHANGE_MS) ||
                            (detail.fetchedAtMillis - lastLocalMs >= LOCAL_HEARTBEAT_MS)
                        if (shouldSaveLocal) {
                            _localSnapshots.value = localStore.saveMemberSnapshot(detail)
                            lastLocalSnapshotSavedMsByClan[detail.clanId] = detail.fetchedAtMillis
                        }

                        val lastDailyMs = lastDailySaveMsByClan[detail.clanId]
                        val shouldSaveDaily = forceSnapshotSave ||
                            lastDailyMs == null ||
                            (newMovements.isNotEmpty() && detail.fetchedAtMillis - lastDailyMs >= MIN_DAILY_CHANGE_MS) ||
                            (detail.fetchedAtMillis - lastDailyMs >= DAILY_HEARTBEAT_MS)
                        if (shouldSaveDaily) {
                            _dailySnapshots.value = localStore.upsertDailySnapshot(detail, activeTimeZone.value)
                            lastDailySaveMsByClan[detail.clanId] = detail.fetchedAtMillis
                        }
                    }

                    // Keep Firestore snapshot writes throttled (>= 5 min) to protect cloud quota
                    val latestInMemory = lastSnapshotSavedMsByClan[detail.clanId]
                    val latestInStore = (memberSnapshotsState.value as? UiState.Success)?.data
                        ?.filter { it.clanId == detail.clanId }
                        ?.maxOfOrNull { it.capturedAtMs }
                    val latestSavedMs = listOfNotNull(latestInMemory, latestInStore).maxOrNull()
                    val shouldSaveCloud = forceSnapshotSave ||
                        latestSavedMs == null ||
                        (detail.fetchedAtMillis - latestSavedMs) >= CLOUD_SNAPSHOT_MIN_INTERVAL_MS

                    if (shouldSaveCloud) {
                        repository.saveMemberSnapshot(currentUserId, detail)
                            .onSuccess {
                                lastSnapshotSavedMsByClan[detail.clanId] = detail.fetchedAtMillis
                            }
                            .onFailure { err ->
                                Log.w(TAG, "Gagal menyimpan snapshot member", err)
                            }
                    }

                    if (!silent) {
                        val clock = ZenshinFormatters.formatClock(detail.fetchedAtMillis, activeTimeZone.value, includeSeconds = true)
                        _events.tryEmit("Pergerakan ${detail.members.size} member ${detail.name} diperbarui ($clock).")
                    }
                }.onFailure { err ->
                    if (_liveTrackedMembers.value !is UiState.Success) {
                        _liveTrackedMembers.value = UiState.Error(
                            err.message ?: "Gagal mengambil daftar member live."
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

    fun syncAndRecordCurrentHour(silent: Boolean = false) {
        viewModelScope.launch {
            _isSyncingLive.value = true
            val tz = activeTimeZone.value
            val result = liveApi.fetchClanRankings()
            result.onSuccess { snapshot ->
                _liveRankingState.value = UiState.Success(snapshot)
                val cfg = (configState.value as? UiState.Success)?.data ?: ClanConfig()
                val clan = findTrackedClan(snapshot, cfg)

                if (clan == null) {
                    _isSyncingLive.value = false
                    if (!silent) _events.tryEmit("Clan belum ditemukan di ranking live.")
                    return@onSuccess
                }

                val today = ZenshinFormatters.todayDateKey(tz)
                val hour = ZenshinFormatters.currentHourSlot(tz)
                val note = "Live sync · Rank #${clan.rank} · Hari ini +${ZenshinFormatters.formatNumber(clan.todayRep)}"

                saveHourlyLogInternal(
                    dateKey = today,
                    hourSlot = hour,
                    reputation = clan.reputation.coerceIn(0L, 999_999_999L),
                    activeMembers = clan.activeMembersToday.coerceIn(0L, 500L),
                    eventTag = EventTag.NORMAL,
                    note = note
                ).onSuccess {
                    if (!silent) {
                        _events.tryEmit(
                            "Sync berhasil: ${clan.name} (#${clan.rank}) · ${ZenshinFormatters.formatNumber(clan.reputation)} Rep disimpan jam ${hour.toString().padStart(2, '0')}:00 ${tz.shortCode}."
                        )
                    }
                    _selectedDateKey.value = today
                }.onFailure { err ->
                    if (!silent) _events.tryEmit(err.message ?: "Gagal menyimpan snapshot live.")
                }

                syncLiveMembersNow(silent = true, forceSnapshotSave = true, explicitClanId = clan.clanId)
                _isSyncingLive.value = false
            }.onFailure { err ->
                _isSyncingLive.value = false
                if (!silent) _events.tryEmit(err.message ?: "Gagal terhubung ke ninjazenshin.online.")
            }
        }
    }

    fun loadClanMembersDetail(clanId: String) {
        viewModelScope.launch {
            _liveMembersDetail.value = UiState.Loading
            liveApi.fetchClanMembers(clanId)
                .onSuccess { detail ->
                    _liveMembersDetail.value = UiState.Success(detail)
                }
                .onFailure { err ->
                    _liveMembersDetail.value = UiState.Error(
                        err.message ?: "Gagal memuat anggota clan."
                    )
                }
        }
    }

    fun clearClanMembersDetail() {
        _liveMembersDetail.value = null
    }

    fun trackLiveClan(entry: LiveClanEntry, alsoRecordNow: Boolean = true) {
        viewModelScope.launch {
            _isSaving.value = true
            val tz = activeTimeZone.value
            val cfg = (configState.value as? UiState.Success)?.data ?: ClanConfig()
            val season = (_liveRankingState.value as? UiState.Success)?.data?.seasonName ?: cfg.seasonName
            val shortTag = entry.name
                .split(" ")
                .filter { it.isNotBlank() }
                .take(3)
                .joinToString("") { it.first().uppercase() }
                .take(6)
                .ifBlank { cfg.clanTag }

            val saveCfg = repository.saveClanConfig(
                userId = currentUserId,
                clanName = entry.name.take(50),
                clanTag = shortTag,
                seasonName = season.take(40),
                hourlyTarget = cfg.hourlyTarget,
                dailyTarget = cfg.dailyTarget,
                rankLabel = "Rank #${entry.rank}",
                trackedClanId = entry.clanId,
                timeZoneId = tz.id
            )
            saveCfg.onSuccess {
                lastObservedClanId = entry.clanId
                recentDeltaTimestamps.clear()
                _recentMemberDeltas.value = emptyMap()
                if (alsoRecordNow) {
                    val today = ZenshinFormatters.todayDateKey(tz)
                    val hour = ZenshinFormatters.currentHourSlot(tz)
                    saveHourlyLogInternal(
                        dateKey = today,
                        hourSlot = hour,
                        reputation = entry.reputation.coerceIn(0L, 999_999_999L),
                        activeMembers = entry.activeMembersToday.coerceIn(0L, 500L),
                        eventTag = EventTag.NORMAL,
                        note = "Live sync · Rank #${entry.rank} · Hari ini +${ZenshinFormatters.formatNumber(entry.todayRep)}"
                    )
                    _selectedDateKey.value = today
                }
                syncLiveMembersNow(silent = true, forceSnapshotSave = true, explicitClanId = entry.clanId)
                _events.tryEmit("Sekarang memantau ${entry.name} (#${entry.rank}) real-time 3 detik.")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal memilih clan.")
            }
            _isSaving.value = false
        }
    }

    fun syncLiveMembersToRoster() {
        viewModelScope.launch {
            val clan = liveTrackedClan.value
            val cfg = (configState.value as? UiState.Success)?.data ?: ClanConfig()
            val targetId = clan?.clanId ?: cfg.trackedClanId.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
            _isSyncingLive.value = true
            val detailResult = liveApi.fetchClanMembers(targetId)
            detailResult.onSuccess { detail ->
                _liveTrackedMembers.value = UiState.Success(detail)
                repository.saveMemberSnapshot(currentUserId, detail)
                    .onSuccess { lastSnapshotSavedMsByClan[detail.clanId] = detail.fetchedAtMillis }

                val existing = (membersState.value as? UiState.Success)?.data.orEmpty()
                val existingByName = existing.associateBy { it.nickname.lowercase() }
                var synced = 0
                detail.members.take(30).forEachIndexed { index, m ->
                    val nick = m.name.trim().take(40)
                    if (nick.isNotEmpty()) {
                        val prev = existingByName[nick.lowercase()]
                        val role = when {
                            prev != null -> prev.parsedRole
                            index == 0 -> MemberRole.LEADER
                            index in 1..4 -> MemberRole.ELITE
                            else -> MemberRole.MEMBER
                        }
                        val res = repository.saveMember(
                            userId = currentUserId,
                            memberId = prev?.id,
                            nickname = nick,
                            role = role,
                            lastReputation = m.rep.coerceIn(0L, 999_999_999L),
                            hourlyGain = m.todayRep.coerceIn(-999_999_999L, 999_999_999L),
                            active = m.todayRep > 0L || m.todayWins > 0
                        )
                        if (res.isSuccess) synced++
                    }
                }
                _events.tryEmit("$synced anggota live dari ${detail.name} berhasil disinkronkan.")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal mengambil daftar anggota live.")
            }
            _isSyncingLive.value = false
        }
    }

    fun selectPreviousDay() {
        _selectedDateKey.value = ZenshinFormatters.shiftDateKey(_selectedDateKey.value, -1, activeTimeZone.value)
    }

    fun selectNextDay() {
        val tz = activeTimeZone.value
        val next = ZenshinFormatters.shiftDateKey(_selectedDateKey.value, 1, tz)
        if (next <= ZenshinFormatters.todayDateKey(tz)) {
            _selectedDateKey.value = next
        }
    }

    fun selectToday() {
        _selectedDateKey.value = ZenshinFormatters.todayDateKey(activeTimeZone.value)
    }

    fun setChartMode(mode: ChartMode) {
        _chartMode.value = mode
    }

    fun setHistoryFilterTag(tag: EventTag?) {
        _historyFilterTag.value = tag
    }

    fun setHistoryTodayOnly(todayOnly: Boolean) {
        _historyTodayOnly.value = todayOnly
    }

    fun saveHourlyLog(
        dateKey: String,
        hourSlot: Int,
        reputation: Long,
        activeMembers: Long,
        eventTag: EventTag,
        note: String,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = saveHourlyLogInternal(dateKey, hourSlot, reputation, activeMembers, eventTag, note)
            _isSaving.value = false
            result.onSuccess {
                _selectedDateKey.value = dateKey
                _events.tryEmit("Reputasi jam ${hourSlot.toString().padStart(2, '0')}:00 berhasil disimpan.")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal menyimpan catatan reputasi.")
                onComplete(false)
            }
        }
    }

    private suspend fun saveHourlyLogInternal(
        dateKey: String,
        hourSlot: Int,
        reputation: Long,
        activeMembers: Long,
        eventTag: EventTag,
        note: String
    ): Result<Unit> {
        val currentLogs = (logsState.value as? UiState.Success)?.data.orEmpty()
        val targetSortKey = ZenshinFormatters.makeLogDocId(dateKey, hourSlot)
        val prevLog = currentLogs
            .filter { it.sortKey < targetSortKey }
            .maxByOrNull { it.sortKey }
        val nextLog = currentLogs
            .filter { it.sortKey > targetSortKey }
            .minByOrNull { it.sortKey }

        val computedDelta = if (prevLog != null) reputation - prevLog.reputation else 0L
        val nextUpdate = nextLog?.let { it.id to (it.reputation - reputation) }

        return repository.upsertHourlyLog(
            userId = currentUserId,
            dateKey = dateKey,
            hourSlot = hourSlot,
            reputation = reputation,
            delta = computedDelta,
            activeMembers = activeMembers,
            eventTag = eventTag,
            note = note,
            nextLogUpdate = nextUpdate
        )
    }

    fun deleteHourlyLog(log: HourlyLog) {
        viewModelScope.launch {
            val currentLogs = (logsState.value as? UiState.Success)?.data.orEmpty()
            val prevLog = currentLogs
                .filter { it.sortKey < log.sortKey && it.id != log.id }
                .maxByOrNull { it.sortKey }
            val nextLog = currentLogs
                .filter { it.sortKey > log.sortKey && it.id != log.id }
                .minByOrNull { it.sortKey }
            val nextUpdate = nextLog?.let {
                val newDelta = if (prevLog != null) it.reputation - prevLog.reputation else 0L
                it.id to newDelta
            }

            repository.deleteHourlyLog(
                userId = currentUserId,
                logId = log.id,
                nextLogUpdate = nextUpdate
            ).onSuccess {
                _events.tryEmit("Catatan jam ${log.formattedHour} dihapus.")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal menghapus catatan.")
            }
        }
    }

    fun saveClanConfig(
        clanName: String,
        clanTag: String,
        seasonName: String,
        hourlyTarget: Long,
        dailyTarget: Long,
        rankLabel: String,
        timeZoneId: String? = null,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val cfg = (configState.value as? UiState.Success)?.data ?: ClanConfig()
            val currentTrackedId = cfg.trackedClanId.ifBlank { ClanConfig.DEFAULT_CLAN_ID }
            val resolvedTzId = timeZoneId?.let { AppTimeZone.fromId(it).id } ?: activeTimeZone.value.id
            val result = repository.saveClanConfig(
                userId = currentUserId,
                clanName = clanName,
                clanTag = clanTag,
                seasonName = seasonName,
                hourlyTarget = hourlyTarget,
                dailyTarget = dailyTarget,
                rankLabel = rankLabel,
                trackedClanId = currentTrackedId,
                timeZoneId = resolvedTzId
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("Pengaturan Clan berhasil diperbarui.")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal menyimpan pengaturan clan.")
                onComplete(false)
            }
        }
    }

    fun saveMember(
        memberId: String?,
        nickname: String,
        role: MemberRole,
        lastReputation: Long,
        hourlyGain: Long,
        active: Boolean,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveMember(
                userId = currentUserId,
                memberId = memberId,
                nickname = nickname,
                role = role,
                lastReputation = lastReputation,
                hourlyGain = hourlyGain,
                active = active
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(if (memberId == null) "Anggota $nickname ditambahkan." else "Data $nickname diperbarui.")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal menyimpan data anggota.")
                onComplete(false)
            }
        }
    }

    fun addMemberQuickRep(member: ClanMember, bonusRep: Long) {
        viewModelScope.launch {
            val newRep = (member.lastReputation + bonusRep).coerceIn(0L, 999_999_999L)
            val newGain = (member.hourlyGain + bonusRep).coerceIn(-999_999_999L, 999_999_999L)
            repository.saveMember(
                userId = currentUserId,
                memberId = member.id,
                nickname = member.nickname,
                role = member.parsedRole,
                lastReputation = newRep,
                hourlyGain = newGain,
                active = member.active
            ).onSuccess {
                _events.tryEmit("+${ZenshinFormatters.formatNumber(bonusRep)} rep dicatat untuk ${member.nickname}.")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Gagal menambah rep anggota.")
            }
        }
    }

    fun deleteMember(member: ClanMember) {
        viewModelScope.launch {
            repository.deleteMember(currentUserId, member.id)
                .onSuccess {
                    _events.tryEmit("Anggota ${member.nickname} dihapus.")
                }
                .onFailure { err ->
                    _events.tryEmit(err.message ?: "Gagal menghapus anggota.")
                }
        }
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

    private fun findTrackedClan(snapshot: LiveRankingSnapshot, cfg: ClanConfig): LiveClanEntry? =
        snapshot.clans.firstOrNull { cfg.trackedClanId.isNotBlank() && it.clanId == cfg.trackedClanId }
            ?: snapshot.clans.firstOrNull { it.name.equals(cfg.clanName, ignoreCase = true) }
            ?: snapshot.clans.firstOrNull { it.clanId == ClanConfig.DEFAULT_CLAN_ID }
            ?: snapshot.clans.firstOrNull { it.name.equals(ClanConfig.DEFAULT_CLAN_NAME, ignoreCase = true) }
            ?: snapshot.clans.firstOrNull()

    private fun sortMovementItems(
        items: List<MemberMovementItem>,
        sortMode: MemberSortMode
    ): List<MemberMovementItem> {
        val sorted = when (sortMode) {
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

    private fun recomputeDeltas(rawLogs: List<HourlyLog>): List<HourlyLog> {
        val sorted = rawLogs.sortedBy { it.sortKey }
        if (sorted.isEmpty()) return emptyList()
        return sorted.mapIndexed { index, log ->
            val prev = if (index > 0) sorted[index - 1] else null
            val liveDelta = if (prev != null) log.reputation - prev.reputation else 0L
            log.copy(delta = liveDelta)
        }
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
        const val TAG = "ZenshinVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val REALTIME_POLL_MS = 3_000L
        const val RANKING_POLL_MS = 10_000L
        const val MIN_LOCAL_CHANGE_MS = 15_000L
        const val LOCAL_HEARTBEAT_MS = 5L * 60L * 1000L
        const val MIN_DAILY_CHANGE_MS = 10_000L
        const val DAILY_HEARTBEAT_MS = 60_000L
        const val RECENT_DELTA_TTL_MS = 60_000L
        const val CLOUD_SNAPSHOT_MIN_INTERVAL_MS = 5L * 60L * 1000L
    }
}
