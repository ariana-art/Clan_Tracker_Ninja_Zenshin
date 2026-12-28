package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class LocalMemberSnapshot(
    val clanId: String,
    val clanName: String,
    val capturedAtMs: Long,
    val totalRep: Long,
    val todayRep: Long,
    val members: List<LiveMemberEntry>
) {
    fun toMemberSnapshot(): MemberSnapshot = MemberSnapshot(
        id = "local_${clanId}_${capturedAtMs}",
        clanId = clanId,
        clanName = clanName,
        capturedAtMs = capturedAtMs,
        totalRep = totalRep,
        todayRep = todayRep,
        members = members.map { m ->
            mapOf<String, Any>(
                "name" to m.name,
                "level" to m.level.toLong(),
                "rep" to m.rep,
                "todayRep" to m.todayRep,
                "todayWins" to m.todayWins.toLong()
            )
        }
    )
}

data class DailySnapshotRecord(
    val dateKey: String,
    val clanId: String,
    val clanName: String,
    val firstCapturedAtMs: Long,
    val lastCapturedAtMs: Long,
    val openTotalRep: Long,
    val closeTotalRep: Long,
    val dailyGain: Long,
    val todayRepServer: Long,
    val topMoverName: String,
    val topMoverGain: Long,
    val members: List<LiveMemberEntry>
)

data class PlayerMovementEvent(
    val id: String,
    val timestampMs: Long,
    val clanId: String,
    val memberName: String,
    val previousRep: Long,
    val newRep: Long,
    val delta: Long,
    val level: Int,
    val todayWins: Int
)

data class RivalRepEvent(
    val id: String,
    val timestampMs: Long,
    val clanId: String,
    val clanName: String,
    val rank: Int,
    val previousRep: Long,
    val newRep: Long,
    val delta: Long
)

data class PveScoreEvent(
    val id: String,
    val timestampMs: Long,
    val name: String,
    val rank: Int,
    val previousScore: Long,
    val newScore: Long,
    val delta: Long
)

data class PvpActivityEvent(
    val id: String,
    val timestampMs: Long,
    val name: String,
    val rank: Int,
    val previousScore: Long,
    val newScore: Long,
    val scoreDelta: Long,
    val winsDelta: Int,
    val lossesDelta: Int
)

class LocalSnapshotStore(context: Context) {

    private val storageDir = File(context.applicationContext.filesDir, DIR_NAME).apply {
        if (!exists()) mkdirs()
    }
    private val memberSnapshotsFile = File(storageDir, FILE_MEMBER_SNAPSHOTS)
    private val dailySnapshotsFile = File(storageDir, FILE_DAILY_SNAPSHOTS)
    private val movementEventsFile = File(storageDir, FILE_MOVEMENT_EVENTS)
    private val rivalEventsFile = File(storageDir, FILE_RIVAL_EVENTS)
    private val pveEventsFile = File(storageDir, FILE_PVE_EVENTS)
    private val pvpEventsFile = File(storageDir, FILE_PVP_EVENTS)
    private val mutex = Mutex()

    suspend fun loadMemberSnapshots(): List<LocalMemberSnapshot> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readMemberSnapshotsUnlocked()
        }
    }

    suspend fun loadDailySnapshots(): List<DailySnapshotRecord> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readDailySnapshotsUnlocked()
        }
    }

    suspend fun loadMovementEvents(): List<PlayerMovementEvent> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readMovementEventsUnlocked()
        }
    }

    suspend fun loadRivalEvents(): List<RivalRepEvent> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readRivalEventsUnlocked()
        }
    }

    suspend fun loadPveEvents(): List<PveScoreEvent> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readPveEventsUnlocked()
        }
    }

    suspend fun loadPvpEvents(): List<PvpActivityEvent> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readPvpEventsUnlocked()
        }
    }

    suspend fun saveMemberSnapshot(detail: LiveClanDetail): List<LocalMemberSnapshot> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val existing = readMemberSnapshotsUnlocked().toMutableList()
                val newEntry = LocalMemberSnapshot(
                    clanId = detail.clanId,
                    clanName = detail.name,
                    capturedAtMs = detail.fetchedAtMillis,
                    totalRep = detail.reputation,
                    todayRep = detail.todayRep,
                    members = detail.members
                )
                existing.add(newEntry)
                val pruned = pruneMemberSnapshots(existing, detail.fetchedAtMillis)
                writeJsonAtomically(memberSnapshotsFile, encodeMemberSnapshots(pruned))
                pruned
            }
        }

    suspend fun upsertDailySnapshot(
        detail: LiveClanDetail,
        timeZone: AppTimeZone
    ): List<DailySnapshotRecord> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val dateKey = ZenshinFormatters.dateKeyFromEpoch(detail.fetchedAtMillis, timeZone)
            val existing = readDailySnapshotsUnlocked().toMutableList()
            val idx = existing.indexOfFirst { it.clanId == detail.clanId && it.dateKey == dateKey }

            val topMember = detail.members.maxByOrNull { it.todayRep }
            val topName = topMember?.takeIf { it.todayRep > 0L }?.name.orEmpty()
            val topGain = topMember?.todayRep ?: 0L

            val updated = if (idx >= 0) {
                val prev = existing[idx]
                val openRep = if (prev.openTotalRep > 0L) prev.openTotalRep else detail.reputation
                val gain = (detail.reputation - openRep).coerceAtLeast(detail.todayRep)
                prev.copy(
                    clanName = detail.name.ifBlank { prev.clanName },
                    lastCapturedAtMs = detail.fetchedAtMillis,
                    openTotalRep = openRep,
                    closeTotalRep = detail.reputation,
                    dailyGain = gain,
                    todayRepServer = detail.todayRep,
                    topMoverName = topName.ifBlank { prev.topMoverName },
                    topMoverGain = if (topGain > 0L) topGain else prev.topMoverGain,
                    members = detail.members
                )
            } else {
                DailySnapshotRecord(
                    dateKey = dateKey,
                    clanId = detail.clanId,
                    clanName = detail.name.ifBlank { ClanConfig.DEFAULT_CLAN_NAME },
                    firstCapturedAtMs = detail.fetchedAtMillis,
                    lastCapturedAtMs = detail.fetchedAtMillis,
                    openTotalRep = detail.reputation,
                    closeTotalRep = detail.reputation,
                    dailyGain = detail.todayRep,
                    todayRepServer = detail.todayRep,
                    topMoverName = topName,
                    topMoverGain = topGain,
                    members = detail.members
                )
            }

            if (idx >= 0) existing[idx] = updated else existing.add(updated)
            val sorted = existing
                .sortedWith(compareByDescending<DailySnapshotRecord> { it.dateKey }.thenByDescending { it.lastCapturedAtMs })
                .take(MAX_DAILY_RECORDS)
            writeJsonAtomically(dailySnapshotsFile, encodeDailySnapshots(sorted))
            sorted
        }
    }

    suspend fun appendMovementEvents(newEvents: List<PlayerMovementEvent>): List<PlayerMovementEvent> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val existing = readMovementEventsUnlocked()
                val merged = (newEvents + existing)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestampMs }
                    .take(MAX_MOVEMENT_EVENTS)
                writeJsonAtomically(movementEventsFile, encodeMovementEvents(merged))
                merged
            }
        }

    suspend fun deleteDailySnapshot(clanId: String, dateKey: String): List<DailySnapshotRecord> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val remaining = readDailySnapshotsUnlocked()
                    .filterNot { it.clanId == clanId && it.dateKey == dateKey }
                writeJsonAtomically(dailySnapshotsFile, encodeDailySnapshots(remaining))
                remaining
            }
        }

    suspend fun appendRivalEvents(newEvents: List<RivalRepEvent>): List<RivalRepEvent> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val existing = readRivalEventsUnlocked()
                val merged = (newEvents + existing)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestampMs }
                    .take(MAX_RIVAL_EVENTS)
                writeJsonAtomically(rivalEventsFile, encodeRivalEvents(merged))
                merged
            }
        }

    suspend fun clearRivalEvents(): List<RivalRepEvent> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (rivalEventsFile.exists()) rivalEventsFile.delete()
            emptyList()
        }
    }

    suspend fun appendPveEvents(newEvents: List<PveScoreEvent>): List<PveScoreEvent> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val existing = readPveEventsUnlocked()
                val merged = (newEvents + existing)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestampMs }
                    .take(MAX_LEADERBOARD_EVENTS)
                writeJsonAtomically(pveEventsFile, encodePveEvents(merged))
                merged
            }
        }

    suspend fun clearPveEvents(): List<PveScoreEvent> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (pveEventsFile.exists()) pveEventsFile.delete()
            emptyList()
        }
    }

    suspend fun appendPvpEvents(newEvents: List<PvpActivityEvent>): List<PvpActivityEvent> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val existing = readPvpEventsUnlocked()
                val merged = (newEvents + existing)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestampMs }
                    .take(MAX_LEADERBOARD_EVENTS)
                writeJsonAtomically(pvpEventsFile, encodePvpEvents(merged))
                merged
            }
        }

    suspend fun clearPvpEvents(): List<PvpActivityEvent> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (pvpEventsFile.exists()) pvpEventsFile.delete()
            emptyList()
        }
    }

    private fun pruneMemberSnapshots(
        all: List<LocalMemberSnapshot>,
        nowMs: Long
    ): List<LocalMemberSnapshot> {
        val sorted = all.sortedBy { it.capturedAtMs }
        if (sorted.size <= MAX_TOTAL_MEMBER_SNAPSHOTS) return sorted

        val oneHourAgo = nowMs - 60L * 60L * 1000L
        val oneDayAgo = nowMs - 24L * 60L * 60L * 1000L
        val sevenDaysAgo = nowMs - 7L * 24L * 60L * 60L * 1000L

        val kept = mutableListOf<LocalMemberSnapshot>()
        val seenBuckets = mutableSetOf<String>()

        // Always keep latest 120 snapshots regardless of age, plus bucketed history up to 7 days
        val recentCutoffIdx = (sorted.size - 120).coerceAtLeast(0)
        sorted.forEachIndexed { idx, snap ->
            when {
                idx >= recentCutoffIdx || snap.capturedAtMs >= oneHourAgo -> kept.add(snap)
                snap.capturedAtMs >= oneDayAgo -> {
                    val bucket = "${snap.clanId}_5m_${snap.capturedAtMs / (5L * 60L * 1000L)}"
                    if (seenBuckets.add(bucket)) kept.add(snap)
                }
                snap.capturedAtMs >= sevenDaysAgo -> {
                    val bucket = "${snap.clanId}_1h_${snap.capturedAtMs / (60L * 60L * 1000L)}"
                    if (seenBuckets.add(bucket)) kept.add(snap)
                }
            }
        }
        return kept.takeLast(MAX_TOTAL_MEMBER_SNAPSHOTS)
    }

    private fun readMemberSnapshotsUnlocked(): List<LocalMemberSnapshot> {
        if (!memberSnapshotsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(memberSnapshotsFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        LocalMemberSnapshot(
                            clanId = obj.optString("clanId"),
                            clanName = obj.optString("clanName"),
                            capturedAtMs = obj.optLong("capturedAtMs"),
                            totalRep = obj.optLong("totalRep"),
                            todayRep = obj.optLong("todayRep"),
                            members = decodeMembers(obj.optJSONArray("members"))
                        )
                    )
                }
            }.sortedBy { it.capturedAtMs }
        }.getOrDefault(emptyList())
    }

    private fun readDailySnapshotsUnlocked(): List<DailySnapshotRecord> {
        if (!dailySnapshotsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(dailySnapshotsFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        DailySnapshotRecord(
                            dateKey = obj.optString("dateKey"),
                            clanId = obj.optString("clanId"),
                            clanName = obj.optString("clanName"),
                            firstCapturedAtMs = obj.optLong("firstCapturedAtMs"),
                            lastCapturedAtMs = obj.optLong("lastCapturedAtMs"),
                            openTotalRep = obj.optLong("openTotalRep"),
                            closeTotalRep = obj.optLong("closeTotalRep"),
                            dailyGain = obj.optLong("dailyGain"),
                            todayRepServer = obj.optLong("todayRepServer"),
                            topMoverName = obj.optString("topMoverName"),
                            topMoverGain = obj.optLong("topMoverGain"),
                            members = decodeMembers(obj.optJSONArray("members"))
                        )
                    )
                }
            }.sortedWith(compareByDescending<DailySnapshotRecord> { it.dateKey }.thenByDescending { it.lastCapturedAtMs })
        }.getOrDefault(emptyList())
    }

    private fun readMovementEventsUnlocked(): List<PlayerMovementEvent> {
        if (!movementEventsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(movementEventsFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        PlayerMovementEvent(
                            id = obj.optString("id"),
                            timestampMs = obj.optLong("timestampMs"),
                            clanId = obj.optString("clanId"),
                            memberName = obj.optString("memberName"),
                            previousRep = obj.optLong("previousRep"),
                            newRep = obj.optLong("newRep"),
                            delta = obj.optLong("delta"),
                            level = obj.optInt("level"),
                            todayWins = obj.optInt("todayWins")
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        }.getOrDefault(emptyList())
    }

    private fun encodeMemberSnapshots(list: List<LocalMemberSnapshot>): String {
        val arr = JSONArray()
        list.forEach { snap ->
            arr.put(
                JSONObject()
                    .put("clanId", snap.clanId)
                    .put("clanName", snap.clanName)
                    .put("capturedAtMs", snap.capturedAtMs)
                    .put("totalRep", snap.totalRep)
                    .put("todayRep", snap.todayRep)
                    .put("members", encodeMembers(snap.members))
            )
        }
        return arr.toString()
    }

    private fun encodeDailySnapshots(list: List<DailySnapshotRecord>): String {
        val arr = JSONArray()
        list.forEach { rec ->
            arr.put(
                JSONObject()
                    .put("dateKey", rec.dateKey)
                    .put("clanId", rec.clanId)
                    .put("clanName", rec.clanName)
                    .put("firstCapturedAtMs", rec.firstCapturedAtMs)
                    .put("lastCapturedAtMs", rec.lastCapturedAtMs)
                    .put("openTotalRep", rec.openTotalRep)
                    .put("closeTotalRep", rec.closeTotalRep)
                    .put("dailyGain", rec.dailyGain)
                    .put("todayRepServer", rec.todayRepServer)
                    .put("topMoverName", rec.topMoverName)
                    .put("topMoverGain", rec.topMoverGain)
                    .put("members", encodeMembers(rec.members))
            )
        }
        return arr.toString()
    }

    private fun readRivalEventsUnlocked(): List<RivalRepEvent> {
        if (!rivalEventsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(rivalEventsFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        RivalRepEvent(
                            id = obj.optString("id"),
                            timestampMs = obj.optLong("timestampMs"),
                            clanId = obj.optString("clanId"),
                            clanName = obj.optString("clanName"),
                            rank = obj.optInt("rank"),
                            previousRep = obj.optLong("previousRep"),
                            newRep = obj.optLong("newRep"),
                            delta = obj.optLong("delta")
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        }.getOrDefault(emptyList())
    }

    private fun encodeMovementEvents(list: List<PlayerMovementEvent>): String {
        val arr = JSONArray()
        list.forEach { ev ->
            arr.put(
                JSONObject()
                    .put("id", ev.id)
                    .put("timestampMs", ev.timestampMs)
                    .put("clanId", ev.clanId)
                    .put("memberName", ev.memberName)
                    .put("previousRep", ev.previousRep)
                    .put("newRep", ev.newRep)
                    .put("delta", ev.delta)
                    .put("level", ev.level)
                    .put("todayWins", ev.todayWins)
            )
        }
        return arr.toString()
    }

    private fun readPveEventsUnlocked(): List<PveScoreEvent> {
        if (!pveEventsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(pveEventsFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        PveScoreEvent(
                            id = obj.optString("id"),
                            timestampMs = obj.optLong("timestampMs"),
                            name = obj.optString("name"),
                            rank = obj.optInt("rank"),
                            previousScore = obj.optLong("previousScore"),
                            newScore = obj.optLong("newScore"),
                            delta = obj.optLong("delta")
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        }.getOrDefault(emptyList())
    }

    private fun readPvpEventsUnlocked(): List<PvpActivityEvent> {
        if (!pvpEventsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(pvpEventsFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        PvpActivityEvent(
                            id = obj.optString("id"),
                            timestampMs = obj.optLong("timestampMs"),
                            name = obj.optString("name"),
                            rank = obj.optInt("rank"),
                            previousScore = obj.optLong("previousScore"),
                            newScore = obj.optLong("newScore"),
                            scoreDelta = obj.optLong("scoreDelta"),
                            winsDelta = obj.optInt("winsDelta"),
                            lossesDelta = obj.optInt("lossesDelta")
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        }.getOrDefault(emptyList())
    }

    private fun encodeRivalEvents(list: List<RivalRepEvent>): String {
        val arr = JSONArray()
        list.forEach { ev ->
            arr.put(
                JSONObject()
                    .put("id", ev.id)
                    .put("timestampMs", ev.timestampMs)
                    .put("clanId", ev.clanId)
                    .put("clanName", ev.clanName)
                    .put("rank", ev.rank)
                    .put("previousRep", ev.previousRep)
                    .put("newRep", ev.newRep)
                    .put("delta", ev.delta)
            )
        }
        return arr.toString()
    }

    private fun encodePveEvents(list: List<PveScoreEvent>): String {
        val arr = JSONArray()
        list.forEach { ev ->
            arr.put(
                JSONObject()
                    .put("id", ev.id)
                    .put("timestampMs", ev.timestampMs)
                    .put("name", ev.name)
                    .put("rank", ev.rank)
                    .put("previousScore", ev.previousScore)
                    .put("newScore", ev.newScore)
                    .put("delta", ev.delta)
            )
        }
        return arr.toString()
    }

    private fun encodePvpEvents(list: List<PvpActivityEvent>): String {
        val arr = JSONArray()
        list.forEach { ev ->
            arr.put(
                JSONObject()
                    .put("id", ev.id)
                    .put("timestampMs", ev.timestampMs)
                    .put("name", ev.name)
                    .put("rank", ev.rank)
                    .put("previousScore", ev.previousScore)
                    .put("newScore", ev.newScore)
                    .put("scoreDelta", ev.scoreDelta)
                    .put("winsDelta", ev.winsDelta)
                    .put("lossesDelta", ev.lossesDelta)
            )
        }
        return arr.toString()
    }

    private fun encodeMembers(members: List<LiveMemberEntry>): JSONArray {
        val arr = JSONArray()
        members.forEach { m ->
            arr.put(
                JSONObject()
                    .put("name", m.name)
                    .put("level", m.level)
                    .put("rep", m.rep)
                    .put("todayRep", m.todayRep)
                    .put("todayWins", m.todayWins)
            )
        }
        return arr
    }

    private fun decodeMembers(arr: JSONArray?): List<LiveMemberEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    LiveMemberEntry(
                        name = obj.optString("name", "-"),
                        level = obj.optInt("level", 0),
                        rep = obj.optLong("rep", 0L),
                        todayRep = obj.optLong("todayRep", 0L),
                        todayWins = obj.optInt("todayWins", 0)
                    )
                )
            }
        }
    }

    private fun writeJsonAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        private const val DIR_NAME = "zenshin_local"
        private const val FILE_MEMBER_SNAPSHOTS = "member_snapshots.json"
        private const val FILE_DAILY_SNAPSHOTS = "daily_snapshots.json"
        private const val FILE_MOVEMENT_EVENTS = "movement_events.json"
        private const val FILE_RIVAL_EVENTS = "rival_events.json"
        private const val FILE_PVE_EVENTS = "pve_events.json"
        private const val FILE_PVP_EVENTS = "pvp_events.json"
        private const val MAX_TOTAL_MEMBER_SNAPSHOTS = 600
        private const val MAX_DAILY_RECORDS = 90
        private const val MAX_MOVEMENT_EVENTS = 120
        private const val MAX_RIVAL_EVENTS = 80
        private const val MAX_LEADERBOARD_EVENTS = 100
    }
}
