package com.example.viewmodel

import com.example.data.AppTimeZone
import com.example.data.LiveClanDetail
import com.example.data.MemberSnapshot
import com.example.data.TimeRangeSlot
import com.example.data.TimeWindow
import com.example.data.ZenshinFormatters
import java.util.Calendar
import kotlin.math.abs

object MemberMovementCalculator {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun buildTimeRangeSlots(
        dateKey: String,
        window: TimeWindow,
        tz: AppTimeZone,
        snapshotsForClan: List<MemberSnapshot>,
        nowMs: Long = System.currentTimeMillis()
    ): List<TimeRangeSlot> {
        if (window == TimeWindow.LIVE) return emptyList()

        val dayStartMs = ZenshinFormatters.startOfDayMillis(dateKey, tz)
        val dayEndMs = dayStartMs + DAY_MS
        val isToday = dateKey == ZenshinFormatters.dateKeyFromEpoch(nowMs, tz)

        val rawRanges: List<Pair<Long, Long>> = when (window) {
            TimeWindow.LIVE -> emptyList()
            TimeWindow.M5, TimeWindow.M10 -> {
                val stepMs = window.durationMs
                val anchorEndMs = if (isToday) {
                    val cal = Calendar.getInstance(tz.toTimeZone()).apply { timeInMillis = nowMs }
                    val stepMinutes = (stepMs / 60_000L).toInt().coerceAtLeast(1)
                    val minute = cal.get(Calendar.MINUTE)
                    val floored = (minute / stepMinutes) * stepMinutes
                    cal.set(Calendar.MINUTE, floored)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    (cal.timeInMillis + stepMs).coerceAtMost(dayEndMs)
                } else {
                    val latestInDay = snapshotsForClan
                        .filter { it.capturedAtMs in dayStartMs until dayEndMs }
                        .maxOfOrNull { it.capturedAtMs }
                    if (latestInDay != null) {
                        val offset = ((latestInDay - dayStartMs) / stepMs) + 1L
                        (dayStartMs + offset * stepMs).coerceAtMost(dayEndMs)
                    } else {
                        dayEndMs
                    }
                }
                val startRange = (anchorEndMs - 12L * stepMs).coerceAtLeast(dayStartMs)
                buildList {
                    var cursor = startRange
                    while (cursor + stepMs <= anchorEndMs) {
                        add(cursor to (cursor + stepMs))
                        cursor += stepMs
                    }
                }
            }
            TimeWindow.H1, TimeWindow.H2, TimeWindow.H3, TimeWindow.H6, TimeWindow.H12, TimeWindow.H24 -> {
                val stepMs = window.durationMs
                buildList {
                    var cursor = dayStartMs
                    while (cursor < dayEndMs) {
                        val end = (cursor + stepMs).coerceAtMost(dayEndMs)
                        add(cursor to end)
                        cursor = end
                    }
                }
            }
        }

        return rawRanges.map { (startMs, endMs) ->
            val countInSlot = snapshotsForClan.count { it.capturedAtMs in startMs..endMs }
            val startLabel = ZenshinFormatters.formatHourDot(startMs, tz)
            val endLabel = if (endMs == dayEndMs && window == TimeWindow.H24) {
                "24.00"
            } else {
                ZenshinFormatters.formatHourDot(endMs, tz)
            }
            val isCurrent = nowMs >= startMs && nowMs < endMs
            TimeRangeSlot(
                id = "${window.name}_${dateKey}_${startMs}",
                startMs = startMs,
                endMs = endMs,
                label = "$startLabel – $endLabel",
                hasData = countInSlot > 0,
                snapshotCount = countInSlot,
                isCurrent = isCurrent
            )
        }
    }

    fun computeSummary(
        detail: LiveClanDetail?,
        allSnapsForClan: List<MemberSnapshot>,
        window: TimeWindow,
        selectedSlot: TimeRangeSlot?,
        sortMode: MemberSortMode,
        clanId: String,
        clanName: String,
        nowMs: Long = System.currentTimeMillis()
    ): MemberMovementSummary {
        val sortedSnaps = allSnapsForClan.sortedBy { it.capturedAtMs }

        // Mode 1: Specific slot selected (e.g. 19.00 – 20.00)
        if (window != TimeWindow.LIVE && selectedSlot != null) {
            val useLiveAsEnd = selectedSlot.isCurrent && detail != null && detail.members.isNotEmpty()
            val snapsInSlot = sortedSnaps.filter { it.capturedAtMs in selectedSlot.startMs..selectedSlot.endMs }
            val endSnap = if (!useLiveAsEnd) snapsInSlot.lastOrNull() else null

            val endEntries = when {
                useLiveAsEnd -> detail!!.members
                endSnap != null -> endSnap.toLiveEntries()
                else -> emptyList()
            }
            val endMs = when {
                useLiveAsEnd -> detail!!.fetchedAtMillis
                endSnap != null -> endSnap.capturedAtMs
                else -> selectedSlot.endMs
            }
            val endTotalRep = when {
                useLiveAsEnd -> detail!!.reputation
                endSnap != null -> endSnap.totalRep
                else -> 0L
            }

            // Prefer the closest snapshot at or just before slot start; otherwise earliest snapshot inside the slot
            val beforeStart = sortedSnaps.filter { it.capturedAtMs <= selectedSlot.startMs }
            val baselineSnap: MemberSnapshot?
            val isExact: Boolean
            when {
                beforeStart.isNotEmpty() && (selectedSlot.startMs - beforeStart.last().capturedAtMs) <= window.durationMs.coerceAtLeast(3_600_000L) * 2 -> {
                    baselineSnap = beforeStart.last()
                    isExact = (selectedSlot.startMs - baselineSnap.capturedAtMs) <= 15L * 60L * 1000L
                }
                snapsInSlot.isNotEmpty() && (useLiveAsEnd || snapsInSlot.first().capturedAtMs < endMs - 10_000L) -> {
                    baselineSnap = snapsInSlot.first()
                    isExact = false
                }
                beforeStart.isNotEmpty() -> {
                    baselineSnap = beforeStart.last()
                    isExact = false
                }
                else -> {
                    baselineSnap = null
                    isExact = false
                }
            }

            // If we have neither live nor end snapshot inside the slot, show empty slot state
            if (endEntries.isEmpty()) {
                return MemberMovementSummary(
                    window = window,
                    clanName = clanName,
                    clanId = clanId,
                    currentCapturedAtMs = 0L,
                    baselineCapturedAtMs = null,
                    isExactWindowMatch = false,
                    totalWindowGain = 0L,
                    activeMoversCount = 0,
                    topMover = null,
                    items = emptyList(),
                    selectedSlotLabel = selectedSlot.label,
                    slotSnapshotCount = selectedSlot.snapshotCount
                )
            }

            val baselineByName = baselineSnap?.toLiveEntries()
                ?.associateBy { it.name.trim().lowercase() }
                .orEmpty()

            val rawItems = endEntries.map { member ->
                val prev = baselineByName[member.name.trim().lowercase()]
                if (prev != null && baselineSnap != null) {
                    MemberMovementItem(member, member.rep - prev.rep, true, 0)
                } else {
                    MemberMovementItem(member, 0L, false, 0)
                }
            }
            val sortedItems = sortMovementItems(rawItems, sortMode)
            val totalGain = when {
                baselineSnap == null -> 0L
                endTotalRep > 0L && baselineSnap.totalRep > 0L -> endTotalRep - baselineSnap.totalRep
                else -> sortedItems.filter { it.hasBaseline }.sumOf { it.delta }
            }

            return MemberMovementSummary(
                window = window,
                clanName = clanName,
                clanId = clanId,
                currentCapturedAtMs = endMs,
                baselineCapturedAtMs = baselineSnap?.capturedAtMs,
                isExactWindowMatch = isExact && baselineSnap != null,
                totalWindowGain = totalGain,
                activeMoversCount = sortedItems.count { it.hasBaseline && it.delta != 0L },
                topMover = sortedItems.firstOrNull { it.hasBaseline && it.delta > 0L },
                items = sortedItems,
                selectedSlotLabel = selectedSlot.label,
                slotSnapshotCount = selectedSlot.snapshotCount
            )
        }

        // Mode 2: Live / Today
        val currentEntries = detail?.members.orEmpty()
        val currentCapturedAtMs = detail?.fetchedAtMillis ?: 0L
        if (window == TimeWindow.LIVE) {
            val rawItems = currentEntries.map { member ->
                MemberMovementItem(member, member.todayRep, true, 0)
            }
            val sortedItems = sortMovementItems(rawItems, sortMode)
            return MemberMovementSummary(
                window = window,
                clanName = clanName,
                clanId = clanId,
                currentCapturedAtMs = currentCapturedAtMs,
                baselineCapturedAtMs = null,
                isExactWindowMatch = true,
                totalWindowGain = detail?.todayRep ?: currentEntries.sumOf { it.todayRep },
                activeMoversCount = sortedItems.count { it.delta != 0L },
                topMover = sortedItems.firstOrNull { it.delta > 0L },
                items = sortedItems
            )
        }

        // Mode 3: Rolling window (e.g., last 1 hour)
        val targetMs = (if (currentCapturedAtMs > 0L) currentCapturedAtMs else nowMs) - window.durationMs
        val eligibleOlder = if (currentCapturedAtMs > 0L) {
            sortedSnaps.filter { it.capturedAtMs < currentCapturedAtMs - 10_000L }
        } else {
            sortedSnaps
        }
        val exactCandidates = eligibleOlder.filter { it.capturedAtMs <= targetMs }
        val baselineSnapshot: MemberSnapshot?
        val isExactMatch: Boolean
        when {
            exactCandidates.isNotEmpty() -> {
                baselineSnapshot = exactCandidates.minByOrNull { abs(targetMs - it.capturedAtMs) }
                isExactMatch = true
            }
            eligibleOlder.isNotEmpty() -> {
                baselineSnapshot = eligibleOlder.first()
                isExactMatch = false
            }
            else -> {
                baselineSnapshot = null
                isExactMatch = false
            }
        }

        val baselineByName = baselineSnapshot?.toLiveEntries()
            ?.associateBy { it.name.trim().lowercase() }
            .orEmpty()

        val rawItems = currentEntries.map { member ->
            val prev = baselineByName[member.name.trim().lowercase()]
            if (prev != null && baselineSnapshot != null) {
                MemberMovementItem(member, member.rep - prev.rep, true, 0)
            } else {
                MemberMovementItem(member, 0L, false, 0)
            }
        }
        val sortedItems = sortMovementItems(rawItems, sortMode)
        val totalGain = when {
            baselineSnapshot == null -> 0L
            detail != null && detail.reputation > 0L && baselineSnapshot.totalRep > 0L ->
                detail.reputation - baselineSnapshot.totalRep
            else -> sortedItems.filter { it.hasBaseline }.sumOf { it.delta }
        }
        return MemberMovementSummary(
            window = window,
            clanName = clanName,
            clanId = clanId,
            currentCapturedAtMs = currentCapturedAtMs,
            baselineCapturedAtMs = baselineSnapshot?.capturedAtMs,
            isExactWindowMatch = isExactMatch,
            totalWindowGain = totalGain,
            activeMoversCount = sortedItems.count { it.hasBaseline && it.delta != 0L },
            topMover = sortedItems.firstOrNull { it.hasBaseline && it.delta > 0L },
            items = sortedItems
        )
    }

    fun sortMovementItems(items: List<MemberMovementItem>, mode: MemberSortMode): List<MemberMovementItem> {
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
}
