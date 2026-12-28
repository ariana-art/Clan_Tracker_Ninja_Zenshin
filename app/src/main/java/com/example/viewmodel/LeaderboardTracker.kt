package com.example.viewmodel

import com.example.data.LivePveEntry
import com.example.data.LivePveSnapshot
import com.example.data.LivePvpEntry
import com.example.data.LivePvpSnapshot
import com.example.data.LocalSnapshotStore
import com.example.data.NinjaZenshinApi
import com.example.data.PveScoreEvent
import com.example.data.PvpActivityEvent
import com.example.data.UiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class LeaderboardTracker(
    private val scope: CoroutineScope,
    private val liveApi: NinjaZenshinApi,
    private val localStore: LocalSnapshotStore?,
    private val events: MutableSharedFlow<String>
) {
    private val _pveState = MutableStateFlow<UiState<LivePveSnapshot>>(UiState.Loading)
    val pveState: StateFlow<UiState<LivePveSnapshot>> = _pveState.asStateFlow()

    private val _pvpState = MutableStateFlow<UiState<LivePvpSnapshot>>(UiState.Loading)
    val pvpState: StateFlow<UiState<LivePvpSnapshot>> = _pvpState.asStateFlow()

    private val _pveEvents = MutableStateFlow<List<PveScoreEvent>>(emptyList())
    val pveEvents: StateFlow<List<PveScoreEvent>> = _pveEvents.asStateFlow()

    private val _pvpEvents = MutableStateFlow<List<PvpActivityEvent>>(emptyList())
    val pvpEvents: StateFlow<List<PvpActivityEvent>> = _pvpEvents.asStateFlow()

    private val _recentPveDeltas = MutableStateFlow<Map<String, Long>>(emptyMap())
    val recentPveDeltas: StateFlow<Map<String, Long>> = _recentPveDeltas.asStateFlow()

    private val _activePvpLastSeenMs = MutableStateFlow<Map<String, Long>>(emptyMap())
    val activePvpLastSeenMs: StateFlow<Map<String, Long>> = _activePvpLastSeenMs.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val isFetchingPve = AtomicBoolean(false)
    private val isFetchingPvp = AtomicBoolean(false)
    private var previousPveByName = mapOf<String, LivePveEntry>()
    private var previousPvpByName = mapOf<String, LivePvpEntry>()
    private val recentPveDeltaTimes = mutableMapOf<String, Pair<Long, Long>>()
    private val activePvpTimes = mutableMapOf<String, Long>()
    private var lastPollMs = 0L

    fun hydrateFromLocal() {
        val store = localStore ?: return
        scope.launch {
            val savedPve = store.loadPveEvents()
            val savedPvp = store.loadPvpEvents()
            _pveEvents.value = savedPve
            _pvpEvents.value = savedPvp

            val now = System.currentTimeMillis()
            savedPvp.forEach { ev ->
                if (now - ev.timestampMs <= ACTIVE_ONLINE_WINDOW_MS) {
                    val key = ev.name.trim().lowercase()
                    val prev = activePvpTimes[key] ?: 0L
                    if (ev.timestampMs > prev) activePvpTimes[key] = ev.timestampMs
                }
            }
            pruneExpired(now)
        }
    }

    fun pollIfDue(nowMs: Long = System.currentTimeMillis()) {
        if (nowMs - lastPollMs >= LEADERBOARD_POLL_MS) {
            lastPollMs = nowMs
            refreshAll(showToast = false)
        }
    }

    fun pruneExpired(nowMs: Long) {
        var pveChanged = false
        val pveIter = recentPveDeltaTimes.entries.iterator()
        while (pveIter.hasNext()) {
            if (nowMs - pveIter.next().value.second > RECENT_DELTA_TTL_MS) {
                pveIter.remove()
                pveChanged = true
            }
        }
        if (pveChanged) {
            _recentPveDeltas.value = recentPveDeltaTimes.mapValues { it.value.first }
        }

        var pvpChanged = false
        val pvpIter = activePvpTimes.entries.iterator()
        while (pvpIter.hasNext()) {
            if (nowMs - pvpIter.next().value > ACTIVE_ONLINE_WINDOW_MS) {
                pvpIter.remove()
                pvpChanged = true
            }
        }
        if (pvpChanged || _activePvpLastSeenMs.value.size != activePvpTimes.size) {
            _activePvpLastSeenMs.value = activePvpTimes.toMap()
        }
    }

    fun refreshAll(showToast: Boolean = true) {
        lastPollMs = System.currentTimeMillis()
        refreshPve(showToast = false)
        refreshPvp(showToast = showToast)
    }

    fun clearPveEvents() {
        val store = localStore
        scope.launch {
            _pveEvents.value = store?.clearPveEvents() ?: emptyList()
            events.tryEmit("Histori penambahan PvE dibersihkan.")
        }
    }

    fun clearPvpEvents() {
        val store = localStore
        scope.launch {
            _pvpEvents.value = store?.clearPvpEvents() ?: emptyList()
            activePvpTimes.clear()
            _activePvpLastSeenMs.value = emptyMap()
            events.tryEmit("Histori aktivitas PvP dibersihkan.")
        }
    }

    private fun refreshPve(showToast: Boolean) {
        if (!isFetchingPve.compareAndSet(false, true)) return
        scope.launch {
            try {
                _isSyncing.value = true
                if (_pveState.value !is UiState.Success) {
                    _pveState.value = UiState.Loading
                }
                liveApi.fetchPveLeaderboard()
                    .onSuccess { snap ->
                        _pveState.value = UiState.Success(snap)
                        handlePveUpdate(snap)
                        if (showToast) {
                            events.tryEmit("Leaderboard PvE diperbarui (${snap.players.size} pemain).")
                        }
                    }
                    .onFailure { err ->
                        if (_pveState.value !is UiState.Success) {
                            _pveState.value = UiState.Error(
                                err.message ?: "Gagal memuat leaderboard PvE."
                            )
                        }
                        if (showToast) {
                            events.tryEmit(err.message ?: "Gagal memuat leaderboard PvE.")
                        }
                    }
            } finally {
                _isSyncing.value = isFetchingPvp.get()
                isFetchingPve.set(false)
            }
        }
    }

    private fun refreshPvp(showToast: Boolean) {
        if (!isFetchingPvp.compareAndSet(false, true)) return
        scope.launch {
            try {
                _isSyncing.value = true
                if (_pvpState.value !is UiState.Success) {
                    _pvpState.value = UiState.Loading
                }
                liveApi.fetchPvpLeaderboard()
                    .onSuccess { snap ->
                        _pvpState.value = UiState.Success(snap)
                        handlePvpUpdate(snap)
                        if (showToast) {
                            events.tryEmit("Leaderboard PvE & PvP live diperbarui.")
                        }
                    }
                    .onFailure { err ->
                        if (_pvpState.value !is UiState.Success) {
                            _pvpState.value = UiState.Error(
                                err.message ?: "Gagal memuat leaderboard PvP."
                            )
                        }
                        if (showToast) {
                            events.tryEmit(err.message ?: "Gagal memuat leaderboard PvP.")
                        }
                    }
            } finally {
                _isSyncing.value = isFetchingPve.get()
                isFetchingPvp.set(false)
            }
        }
    }

    private suspend fun handlePveUpdate(snap: LivePveSnapshot) {
        val prevMap = previousPveByName
        val detected = mutableListOf<PveScoreEvent>()

        if (prevMap.isNotEmpty()) {
            snap.players.forEach { p ->
                val key = p.name.trim().lowercase()
                val old = prevMap[key] ?: return@forEach
                val delta = p.score - old.score
                if (delta != 0L) {
                    detected.add(
                        PveScoreEvent(
                            id = "pve_${key}_${snap.fetchedAtMillis}",
                            timestampMs = snap.fetchedAtMillis,
                            name = p.name,
                            rank = p.rank,
                            previousScore = old.score,
                            newScore = p.score,
                            delta = delta
                        )
                    )
                    recentPveDeltaTimes[key] = delta to snap.fetchedAtMillis
                }
            }
        }
        previousPveByName = snap.players.associateBy { it.name.trim().lowercase() }

        if (detected.isNotEmpty()) {
            _recentPveDeltas.value = recentPveDeltaTimes.mapValues { it.value.first }
            val store = localStore
            _pveEvents.value = if (store != null) {
                store.appendPveEvents(detected)
            } else {
                (detected + _pveEvents.value).distinctBy { it.id }.take(100)
            }
        }
    }

    private suspend fun handlePvpUpdate(snap: LivePvpSnapshot) {
        val prevMap = previousPvpByName
        val detected = mutableListOf<PvpActivityEvent>()

        if (prevMap.isNotEmpty()) {
            snap.players.forEach { p ->
                val key = p.name.trim().lowercase()
                val old = prevMap[key] ?: return@forEach
                val scoreDelta = p.score - old.score
                val winsDelta = p.wins - old.wins
                val lossesDelta = p.losses - old.losses
                if (scoreDelta != 0L || winsDelta != 0 || lossesDelta != 0) {
                    detected.add(
                        PvpActivityEvent(
                            id = "pvp_${key}_${snap.fetchedAtMillis}",
                            timestampMs = snap.fetchedAtMillis,
                            name = p.name,
                            rank = p.rank,
                            previousScore = old.score,
                            newScore = p.score,
                            scoreDelta = scoreDelta,
                            winsDelta = winsDelta,
                            lossesDelta = lossesDelta
                        )
                    )
                    activePvpTimes[key] = snap.fetchedAtMillis
                }
            }
        }
        previousPvpByName = snap.players.associateBy { it.name.trim().lowercase() }

        if (detected.isNotEmpty()) {
            _activePvpLastSeenMs.value = activePvpTimes.toMap()
            val store = localStore
            _pvpEvents.value = if (store != null) {
                store.appendPvpEvents(detected)
            } else {
                (detected + _pvpEvents.value).distinctBy { it.id }.take(100)
            }
        }
    }

    companion object {
        const val LEADERBOARD_POLL_MS = 15_000L
        const val RECENT_DELTA_TTL_MS = 120_000L
        const val ACTIVE_ONLINE_WINDOW_MS = 15L * 60L * 1000L
    }
}
