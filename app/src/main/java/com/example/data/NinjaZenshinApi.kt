package com.example.data

import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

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

    private fun parseLongDigits(raw: String): Long =
        raw.filter(Char::isDigit).toLongOrNull() ?: 0L

    private fun stripTags(html: String): String =
        html.replace(Regex("<[^>]*>"), " ")

    private fun decodeHtml(raw: String): String =
        HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

    companion object {
        const val RANKING_URL = "https://ninjazenshin.online/clan-ranking"
        const val MEMBERS_BASE_URL = "https://ninjazenshin.online/clan-ranking/members"
        private const val TIMEOUT_MS = 12_000
    }
}
