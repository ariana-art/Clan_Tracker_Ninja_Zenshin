package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.LiveClanDetail
import com.example.data.LiveClanEntry
import com.example.data.LiveRankingSnapshot
import com.example.data.NinjaZenshinApi
import com.example.data.TimeWindow
import com.example.data.UiState
import com.example.data.ZenshinFormatters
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
import kotlin.math.abs

class LiveStandaloneViewModel(
    appContext: Context,
    private val liveApi: NinjaZenshinApi = NinjaZenshinApi()
) : ViewModel() {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _activeTimeZone = MutableStateFlow(
        AppTimeZone.fromId(prefs.getString(KEY_TIME_ZONE, AppTimeZone.INDONESIA.id))
    )
    val activeTimeZone: StateFlow<AppTimeZone> = _activeTimeZone.asStateFlow()

    private val _trackedClanId = MutableStateFlow(
        prefs.getString(KEY_CLAN_ID, ClanConfig.DEFAULT_CLAN_ID) ?: ClanConfig.DEFAULT_CLAN_ID
    )
    private val _trackedClanName = MutableStateFlow(
        prefs.getString(KEY_CLAN_NAME, ClanConfig.DEFAULT_CLAN_NAME) ?: ClanConfig.DEFAULT_CLAN_NAME
    )

    private val _selectedTimeWindow = MutableStateFlow(TimeWindow.LIVE)
    val selectedTimeWindow: StateFlow<TimeWindow> = _selectedTimeWindow.asStateFlow()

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

    private val _historySnapshots = MutableStateFlow<List<LiveClanDetail>>(emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _countdown = MutableStateFlow(computeCountdown(_activeTimeZone.value))
    val countdown: StateFlow<HourCountdown> = _countdown.asStateFlow()

    private var lastPollMs = 0L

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

    val memberMovementSummary: StateFlow<MemberMovementSummary> = combine(
        _liveTrackedMembers,
        _historySnapshots,
        _selectedTimeWindow,
        _memberSortMode,
        configState
    ) { membersUi, snaps, window, sortMode, cfg ->
        val detail = (membersUi as? UiState.Success)?.data
        val clanId = detail?.clanId?.ifBlank { cfg.trackedClanId } ?: cfg.trackedClanId
        val clanName = detail?.name?.ifBlank { cfg.clanName } ?: cfg.clanName
        val currentEntries = detail?.members.orEmpty()
        val currentMs = detail?.fetchedAtMillis ?: 0L

        if (window == TimeWindow.LIVE) {
            val raw = currentEntries.map { MemberMovementItem(it, it.todayRep, true, 0) }
            val sorted = sortItems(raw, sortMode)
            MemberMovementSummary(
                window = window,
                clanName = clanName,
                clanId = clanId,
                currentCapturedAtMs = currentMs,
                baselineCapturedAtMs = null,
                isExactWindowMatch = true,
                totalWindowGain = detail?.todayRep ?: currentEntries.sumOf { it.todayRep },
                activeMoversCount = sorted.count { it.delta != 0L },
                topMover = sorted.firstOrNull { it.delta > 0L },
                items = sorted
            )
        } else {
            val targetMs = (if (currentMs > 0L) currentMs else System.currentTimeMillis()) - window.durationMs
            val eligibleOlder = snaps
                .filter { it.clanId == clanId && it.fetchedAtMillis < currentMs - 10_000L }
                .sortedBy { it.fetchedAtMillis }
            val exactCandidates = eligibleOlder.filter { it.fetchedAtMillis <= targetMs }
            val baseline = when {
                exactCandidates.isNotEmpty() -> exactCandidates.minByOrNull { abs(targetMs - it.fetchedAtMillis) }
                eligibleOlder.isNotEmpty() -> eligibleOlder.first()
                else -> null
            }
            val isExact = exactCandidates.isNotEmpty()
            val prevByName = baseline?.members?.associateBy { it.name.trim().lowercase() }.orEmpty()

            val raw = currentEntries.map { m ->
                val prev = prevByName[m.name.trim().lowercase()]
                if (prev != null && baseline != null) {
                    MemberMovementItem(m, m.rep - prev.rep, true, 0)
                } else {
                    MemberMovementItem(m, 0L, false, 0)
                }
            }
            val sorted = sortItems(raw, sortMode)
            val totalGain = when {
                baseline == null -> 0L
                detail != null && detail.reputation > 0L && baseline.reputation > 0L ->
                    detail.reputation - baseline.reputation
                else -> sorted.filter { it.hasBaseline }.sumOf { it.delta }
            }
            MemberMovementSummary(
                window = window,
                clanName = clanName,
                clanId = clanId,
                currentCapturedAtMs = currentMs,
                baselineCapturedAtMs = baseline?.fetchedAtMillis,
                isExactWindowMatch = isExact,
                totalWindowGain = totalGain,
                activeMoversCount = sorted.count { it.hasBaseline && it.delta != 0L },
                topMover = sorted.firstOrNull { it.hasBaseline && it.delta > 0L },
                items = sorted
            )
        }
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
        refreshLiveRankings(showToast = false)
        syncLiveMembersNow(silent = true)
        lastPollMs = System.currentTimeMillis()
        viewModelScope.launch {
            while (true) {
                _countdown.value = computeCountdown(_activeTimeZone.value)
                val now = System.currentTimeMillis()
                if (now - lastPollMs >= POLL_INTERVAL_MS) {
                    lastPollMs = now
                    syncLiveMembersNow(silent = true)
                    refreshLiveRankings(showToast = false)
                }
                delay(1000L)
            }
        }
    }

    fun setTimeWindow(window: TimeWindow) {
        _selectedTimeWindow.value = window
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

    fun refreshLiveRankings(showToast: Boolean = true) {
        viewModelScope.launch {
            _isSyncingLive.value = true
            if (_liveRankingState.value !is UiState.Success) {
                _liveRankingState.value = UiState.Loading
            }
            liveApi.fetchClanRankings()
                .onSuccess { snap ->
                    _liveRankingState.value = UiState.Success(snap)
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
            _isSyncingLive.value = false
        }
    }

    fun syncLiveMembersNow(silent: Boolean = false, explicitClanId: String? = null) {
        viewModelScope.launch {
            _isSyncingMembers.value = true
            val targetId = explicitClanId ?: _trackedClanId.value
            if (_liveTrackedMembers.value !is UiState.Success) {
                _liveTrackedMembers.value = UiState.Loading
            }
            liveApi.fetchClanMembers(targetId)
                .onSuccess { detail ->
                    _liveTrackedMembers.value = UiState.Success(detail)
                    lastPollMs = System.currentTimeMillis()
                    val current = _historySnapshots.value
                    val latest = current.lastOrNull { it.clanId == detail.clanId }
                    if (latest == null || detail.fetchedAtMillis - latest.fetchedAtMillis >= SNAPSHOT_INTERVAL_MS) {
                        _historySnapshots.value = (current + detail).takeLast(MAX_SNAPSHOTS)
                    }
                    if (!silent) {
                        val clock = ZenshinFormatters.formatClock(detail.fetchedAtMillis, _activeTimeZone.value)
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
            _isSyncingMembers.value = false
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
        prefs.edit()
            .putString(KEY_CLAN_ID, entry.clanId)
            .putString(KEY_CLAN_NAME, entry.name)
            .apply()
        syncLiveMembersNow(silent = true, explicitClanId = entry.clanId)
        _events.tryEmit("Sekarang memantau ${entry.name} (#${entry.rank}).")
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
        const val POLL_INTERVAL_MS = 5L * 60L * 1000L
        const val SNAPSHOT_INTERVAL_MS = 4L * 60L * 1000L
        const val MAX_SNAPSHOTS = 288
    }
}
