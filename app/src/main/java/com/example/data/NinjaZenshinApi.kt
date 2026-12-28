package com.example.data

import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.TimeZone

data class LiveClanEntry(
    val rank: Int,
    val clanId: String,
    val name: String,
    val master: String,
    val membersText: String,
    val memberCount: Int,
    val maxMembers: Int,
    val todayRep: Long,
    val activeMembersToday: Long,
    val reputation: Long
)

data class LiveRankingSnapshot(
    val seasonName: String,
    val seasonEndIso: String,
    val clans: List<LiveClanEntry>,
    val fetchedAtMillis: Long
)

data class LiveMemberEntry(
    val name: String,
    val level: Int,
    val rep: Long,
    val todayRep: Long,
    val todayWins: Int
)

data class LiveClanDetail(
    val clanId: String,
    val name: String,
    val reputation: Long,
    val todayRep: Long,
    val members: List<LiveMemberEntry>,
    val fetchedAtMillis: Long
)

data class LivePveEntry(
    val rank: Int,
    val name: String,
    val score: Long
)

data class LivePveSnapshot(
    val seasonLabel: String,
    val seasonEndIso: String,
    val onlineCount: Int,
    val players: List<LivePveEntry>,
    val fetchedAtMillis: Long
)

data class LivePvpEntry(
    val rank: Int,
    val name: String,
    val score: Long,
    val wins: Int,
    val losses: Int
)

data class LivePvpSnapshot(
    val seasonLabel: String,
    val seasonEndIso: String,
    val onlineCount: Int,
    val players: List<LivePvpEntry>,
    val fetchedAtMillis: Long
)

class NinjaZenshinApi {

    suspend fun fetchClanRankings(): Result<LiveRankingSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val html = httpGet(RANKING_URL)
            parseClanRankingHtml(html)
        }
    }

    suspend fun fetchClanMembers(clanId: String): Result<LiveClanDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clanId.trim()
            require(cleanId.matches(Regex("^\\d+$"))) { "ID clan tidak valid." }
            val jsonText = httpGet("$MEMBERS_BASE_URL/$cleanId")
            parseClanMembersJson(cleanId, jsonText)
        }
    }

    suspend fun fetchPveLeaderboard(): Result<LivePveSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val html = httpGet(PVE_LEADERBOARD_URL)
            parsePveLeaderboardHtml(html)
        }
    }

    suspend fun fetchPvpLeaderboard(): Result<LivePvpSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val html = httpGet(PVP_LEADERBOARD_URL)
            parsePvpLeaderboardHtml(html)
        }
    }

    private fun httpGet(urlString: String): String {
        val url = URL(urlString)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ZenshinRepTracker/1.0 (Android)")
            setRequestProperty("Accept", "text/html,application/json;q=0.9,*/*;q=0.8")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Server ninjazenshin.online merespons HTTP $code.")
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    private fun parseClanRankingHtml(html: String): LiveRankingSnapshot {
        val seasonName = Regex("""<div\s+class="clr-season">\s*(.*?)\s*</div>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)?.let(::decodeHtml)?.trim().orEmpty()
            .ifBlank { "Season Aktif" }

        val seasonEndIso = Regex("""data-end="([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.trim().orEmpty()

        val tbodyMatch = Regex("""<table\s+class="clr-table">.*?<tbody>(.*?)</tbody>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("Tabel ranking clan tidak ditemukan di halaman ninjazenshin.online.")

        val rowRegex = Regex(
            """<tr[^>]*>\s*""" +
                """<td[^>]*>\s*(\d+)\s*</td>\s*""" +
                """<td[^>]*>.*?data-clan="(\d+)"[^>]*data-name="([^"]*)".*?</td>\s*""" +
                """<td[^>]*>(.*?)</td>\s*""" +
                """<td[^>]*>\s*([^<]*)\s*</td>\s*""" +
                """<td[^>]*>(.*?)</td>\s*""" +
                """<td[^>]*>\s*([^<]*)\s*</td>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )

        val clans = rowRegex.findAll(tbodyMatch).map { m ->
            val rank = m.groupValues[1].toIntOrNull() ?: 0
            val clanId = m.groupValues[2].trim()
            val name = decodeHtml(m.groupValues[3]).trim()
            val master = decodeHtml(stripTags(m.groupValues[4])).trim()
            val membersText = decodeHtml(m.groupValues[5]).trim()
            val todayCellHtml = m.groupValues[6]
            val repText = m.groupValues[7]

            val parts = membersText.split("/")
            val memberCount = parts.getOrNull(0)?.filter(Char::isDigit)?.toIntOrNull() ?: 0
            val maxMembers = parts.getOrNull(1)?.filter(Char::isDigit)?.toIntOrNull() ?: 0

            val todayMain = Regex("""^([^<]*)""").find(todayCellHtml.trim())?.groupValues?.get(1).orEmpty()
            val todayRep = parseLongDigits(todayMain)
            val activeMembersToday = Regex("""(\d+)\s+member""", RegexOption.IGNORE_CASE)
                .find(todayCellHtml)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val reputation = parseLongDigits(repText)

            LiveClanEntry(
                rank = rank,
                clanId = clanId,
                name = name,
                master = master,
                membersText = membersText,
                memberCount = memberCount,
                maxMembers = maxMembers,
                todayRep = todayRep,
                activeMembersToday = activeMembersToday,
                reputation = reputation
            )
        }.toList()

        if (clans.isEmpty()) {
            throw IllegalStateException("Tidak ada data clan yang berhasil dibaca dari ninjazenshin.online.")
        }

        return LiveRankingSnapshot(
            seasonName = seasonName,
            seasonEndIso = seasonEndIso,
            clans = clans,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    private fun parseClanMembersJson(clanId: String, jsonText: String): LiveClanDetail {
        val obj = JSONObject(jsonText)
        val arr = obj.optJSONArray("members")
        val members = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    add(
                        LiveMemberEntry(
                            name = m.optString("name", "-"),
                            level = m.optInt("level", 0),
                            rep = m.optLong("rep", 0L),
                            todayRep = m.optLong("today_rep", 0L),
                            todayWins = m.optInt("today_wins", 0)
                        )
                    )
                }
            }
        }
        return LiveClanDetail(
            clanId = clanId,
            name = obj.optString("name", ""),
            reputation = obj.optLong("reputation", 0L),
            todayRep = obj.optLong("today_rep", 0L),
            members = members,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    private fun parsePveLeaderboardHtml(html: String): LivePveSnapshot {
        val seasonLabel = Regex("""<div\s+class="lb-season">\s*(.*?)\s*</div>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)?.let { decodeHtml(stripTags(it)) }?.trim().orEmpty()
            .ifBlank { "Season PvE Aktif" }

        val seasonEndIso = Regex("""id="lbcd"[^>]*data-end="([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.trim().orEmpty()
            .ifBlank { Regex("""data-end="([^"]+)"""").find(html)?.groupValues?.get(1)?.trim().orEmpty() }

        val onlineCount = Regex("""class="lb-online"[^>]*>.*?(\d+)\s+online""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0

        val tbody = Regex("""<table\s+class="lb-table">.*?<tbody>(.*?)</tbody>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("Tabel leaderboard PvE tidak ditemukan.")

        val rowRegex = Regex(
            """<tr[^>]*>\s*<td[^>]*>\s*(\d+)\s*</td>\s*<td[^>]*>(.*?)</td>\s*<td[^>]*>\s*([^<]*)\s*</td>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )

        val players = rowRegex.findAll(tbody).map { m ->
            LivePveEntry(
                rank = m.groupValues[1].toIntOrNull() ?: 0,
                name = decodeHtml(stripTags(m.groupValues[2])).trim(),
                score = parseLongDigits(m.groupValues[3])
            )
        }.toList()

        if (players.isEmpty()) {
            throw IllegalStateException("Data leaderboard PvE kosong.")
        }

        return LivePveSnapshot(
            seasonLabel = seasonLabel,
            seasonEndIso = seasonEndIso,
            onlineCount = onlineCount,
            players = players,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    private fun parsePvpLeaderboardHtml(html: String): LivePvpSnapshot {
        val seasonLabel = Regex("""(Season\s+\d+(?:\s*(?:&middot;|·|-)\s*Round\s+\d+/\d+)?)""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.let(::decodeHtml)?.trim().orEmpty()
            .ifBlank { "Season PvP Aktif" }

        val seasonEndIso = Regex("""id="pvpcd"[^>]*data-end="([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.trim().orEmpty()
            .ifBlank { Regex("""data-end="([^"]+)"""").find(html)?.groupValues?.get(1)?.trim().orEmpty() }

        val onlineCount = Regex("""class="pvp-online"[^>]*>.*?(\d+)\s+online""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0

        val tbody = Regex("""<table\s+class="pvp-table">.*?<tbody>(.*?)</tbody>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("Tabel leaderboard PvP tidak ditemukan.")

        val rowRegex = Regex(
            """<tr[^>]*>\s*<td[^>]*>\s*(\d+)\s*</td>\s*<td[^>]*>(.*?)</td>\s*<td[^>]*>\s*([^<]*)\s*</td>\s*<td[^>]*>(.*?)</td>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )

        val players = rowRegex.findAll(tbody).map { m ->
            val wlHtml = m.groupValues[4]
            val wins = Regex("""<b>\s*(\d[\d,.]*)\s*</b>""", RegexOption.IGNORE_CASE)
                .find(wlHtml)?.groupValues?.get(1)?.let(::parseLongDigits)?.toInt() ?: 0
            val losses = Regex("""<s>\s*(\d[\d,.]*)\s*</s>""", RegexOption.IGNORE_CASE)
                .find(wlHtml)?.groupValues?.get(1)?.let(::parseLongDigits)?.toInt() ?: 0
            LivePvpEntry(
                rank = m.groupValues[1].toIntOrNull() ?: 0,
                name = decodeHtml(stripTags(m.groupValues[2])).trim(),
                score = parseLongDigits(m.groupValues[3]),
                wins = wins,
                losses = losses
            )
        }.toList()

        if (players.isEmpty()) {
            throw IllegalStateException("Data leaderboard PvP kosong.")
        }

        return LivePvpSnapshot(
            seasonLabel = seasonLabel,
            seasonEndIso = seasonEndIso,
            onlineCount = onlineCount,
            players = players,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    private fun parseLongDigits(raw: String): Long =
        raw.filter(Char::isDigit).toLongOrNull() ?: 0L

    private fun stripTags(html: String): String =
        html.replace(Regex("<[^>]*>"), " ")

    private fun decodeHtml(raw: String): String =
        HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

    companion object {
        const val RANKING_URL = "https://ninjazenshin.online/clan-ranking"
        const val MEMBERS_BASE_URL = "https://ninjazenshin.online/clan-ranking/members"
        const val PVE_LEADERBOARD_URL = "https://ninjazenshin.online/leaderboard"
        const val PVP_LEADERBOARD_URL = "https://ninjazenshin.online/pvp-leaderboard"
        private const val TIMEOUT_MS = 12_000

        /**
         * API 24-safe ISO-8601 timestamp parser (supports e.g. 2027-01-04T00:00:08+08:00 or Z).
         */
        fun parseSeasonEndMillis(iso: String): Long? {
            val trimmed = iso.trim()
            if (trimmed.isEmpty()) return null
            val match = Regex("""^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:Z|([+-])(\d{2}):?(\d{2}))$""")
                .matchEntire(trimmed) ?: return null
            val (year, month, day, hour, minute, second) = match.destructured
            val sign = match.groupValues[7]
            val tz = if (sign.isEmpty()) {
                TimeZone.getTimeZone("GMT")
            } else {
                TimeZone.getTimeZone("GMT$sign${match.groupValues[8]}:${match.groupValues[9]}")
            }
            return Calendar.getInstance(tz).apply {
                set(year.toInt(), month.toInt() - 1, day.toInt(), hour.toInt(), minute.toInt(), second.toInt())
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
    }
}
