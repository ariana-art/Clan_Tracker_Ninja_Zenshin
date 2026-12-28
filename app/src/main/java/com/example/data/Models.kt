package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppTimeZone(
    val id: String,
    val label: String,
    val shortCode: String,
    val offsetLabel: String
) {
    INDONESIA("Asia/Jakarta", "Indonesia (WIB)", "WIB", "UTC+7"),
    SINGAPORE("Asia/Singapore", "Singapura (SGT)", "SGT", "UTC+8");

    fun toTimeZone(): TimeZone = TimeZone.getTimeZone(id)

    companion object {
        fun fromId(raw: String?): AppTimeZone =
            entries.firstOrNull { it.id == raw } ?: INDONESIA
    }
}

enum class TimeWindow(
    val shortLabel: String,
    val fullLabel: String,
    val durationMs: Long
) {
    LIVE("Live", "Live / Terbaru", 0L),
    M5("5 Menit", "5 Menit", 5L * 60L * 1000L),
    M10("10 Menit", "10 Menit", 10L * 60L * 1000L),
    H1("1 Jam", "1 Jam", 1L * 60L * 60L * 1000L),
    H2("2 Jam", "2 Jam", 2L * 60L * 60L * 1000L),
    H3("3 Jam", "3 Jam", 3L * 60L * 60L * 1000L),
    H6("6 Jam", "6 Jam", 6L * 60L * 60L * 1000L),
    H12("12 Jam", "12 Jam", 12L * 60L * 60L * 1000L),
    H24("24 Jam", "24 Jam", 24L * 60L * 60L * 1000L);

    companion object {
        val gridIntervals: List<TimeWindow> = listOf(M5, M10, H1, H2, H3, H6, H12, H24)
    }
}

data class TimeRangeSlot(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val label: String,
    val hasData: Boolean = false,
    val snapshotCount: Int = 0,
    val isCurrent: Boolean = false
)

enum class EventTag(val label: String) {
    NORMAL("Normal"),
    WAR("Clan War"),
    BOSS("Raid Boss"),
    QUEST("Quest"),
    RUSH("Push Rush");

    companion object {
        fun fromRaw(raw: String?): EventTag =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class MemberRole(val label: String) {
    LEADER("Leader"),
    OFFICER("Officer"),
    ELITE("Elite"),
    MEMBER("Anggota");

    companion object {
        fun fromRaw(raw: String?): MemberRole =
            entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

@Keep
@IgnoreExtraProperties
data class ClanConfig(
    @DocumentId val id: String = "",
    val clanName: String = DEFAULT_CLAN_NAME,
    val clanTag: String = DEFAULT_CLAN_TAG,
    val seasonName: String = "Season 5",
    val hourlyTarget: Long = 1000L,
    val dailyTarget: Long = 24000L,
    val rankLabel: String = "",
    val trackedClanId: String = DEFAULT_CLAN_ID,
    val timeZoneId: String = AppTimeZone.INDONESIA.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedTimeZone: AppTimeZone
        get() = AppTimeZone.fromId(timeZoneId)

    companion object {
        const val DEFAULT_CLAN_ID = "6"
        const val DEFAULT_CLAN_NAME = "Darkness Of Abyss"
        const val DEFAULT_CLAN_TAG = "DOA"
    }
}

@Keep
@IgnoreExtraProperties
data class HourlyLog(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val hourSlot: Long = 0L,
    val reputation: Long = 0L,
    val delta: Long = 0L,
    val activeMembers: Long = 0L,
    val eventTag: String = EventTag.NORMAL.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedEventTag: EventTag
        get() = EventTag.fromRaw(eventTag)

    val formattedHour: String
        get() = "${hourSlot.coerceIn(0, 23).toString().padStart(2, '0')}:00"

    val sortKey: String
        get() = "${dateKey}_${hourSlot.coerceIn(0, 23).toString().padStart(2, '0')}"
}

@Keep
@IgnoreExtraProperties
data class ClanMember(
    @DocumentId val id: String = "",
    val nickname: String = "",
    val role: String = MemberRole.MEMBER.name,
    val lastReputation: Long = 0L,
    val hourlyGain: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: MemberRole
        get() = MemberRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class MemberSnapshot(
    @DocumentId val id: String = "",
    val clanId: String = "",
    val clanName: String = "",
    val capturedAtMs: Long = 0L,
    val totalRep: Long = 0L,
    val todayRep: Long = 0L,
    val members: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLiveEntries(): List<LiveMemberEntry> =
        members.mapNotNull { row ->
            val name = row["name"] as? String ?: return@mapNotNull null
            LiveMemberEntry(
                name = name,
                level = (row["level"] as? Number)?.toInt() ?: 0,
                rep = (row["rep"] as? Number)?.toLong() ?: 0L,
                todayRep = (row["todayRep"] as? Number)?.toLong() ?: 0L,
                todayWins = (row["todayWins"] as? Number)?.toInt() ?: 0
            )
        }
}

object ZenshinFormatters {
    private val idLocale = Locale.forLanguageTag("id-ID")

    fun todayDateKey(tz: AppTimeZone = AppTimeZone.INDONESIA): String =
        dateKeyFromEpoch(System.currentTimeMillis(), tz)

    fun dateKeyFromEpoch(epochMs: Long, tz: AppTimeZone = AppTimeZone.INDONESIA): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = tz.toTimeZone()
        }.format(Date(epochMs))

    fun currentHourSlot(tz: AppTimeZone = AppTimeZone.INDONESIA): Int =
        Calendar.getInstance(tz.toTimeZone()).get(Calendar.HOUR_OF_DAY)

    fun shiftDateKey(
        dateKey: String,
        dayOffset: Int,
        tz: AppTimeZone = AppTimeZone.INDONESIA
    ): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = tz.toTimeZone()
        }
        val parsed = runCatching { sdf.parse(dateKey) }.getOrNull() ?: Date()
        val cal = Calendar.getInstance(tz.toTimeZone()).apply {
            time = parsed
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return sdf.format(cal.time)
    }

    fun formatDisplayDate(
        dateKey: String,
        tz: AppTimeZone = AppTimeZone.INDONESIA
    ): String {
        val today = todayDateKey(tz)
        if (dateKey == today) return "Hari Ini"
        if (dateKey == shiftDateKey(today, -1, tz)) return "Kemarin"
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = tz.toTimeZone()
        }
        val parsed = runCatching { parser.parse(dateKey) }.getOrNull() ?: return dateKey
        return SimpleDateFormat("EEE, dd MMM yyyy", idLocale).apply {
            timeZone = tz.toTimeZone()
        }.format(parsed)
    }

    fun formatShortDate(
        dateKey: String,
        tz: AppTimeZone = AppTimeZone.INDONESIA
    ): String {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = tz.toTimeZone()
        }
        val parsed = runCatching { parser.parse(dateKey) }.getOrNull() ?: return dateKey
        return SimpleDateFormat("dd MMM", idLocale).apply {
            timeZone = tz.toTimeZone()
        }.format(parsed)
    }

    fun formatClock(epochMs: Long, tz: AppTimeZone, includeSeconds: Boolean = false): String {
        val pattern = if (includeSeconds) "HH:mm:ss" else "HH:mm"
        val time = SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = tz.toTimeZone()
        }.format(Date(epochMs))
        return "$time ${tz.shortCode}"
    }

    fun formatClockDate(epochMs: Long, tz: AppTimeZone): String {
        val time = SimpleDateFormat("dd MMM HH:mm", idLocale).apply {
            timeZone = tz.toTimeZone()
        }.format(Date(epochMs))
        return "$time ${tz.shortCode}"
    }

    fun formatHourDot(epochMs: Long, tz: AppTimeZone): String =
        SimpleDateFormat("HH.mm", Locale.US).apply {
            timeZone = tz.toTimeZone()
        }.format(Date(epochMs))

    fun startOfDayMillis(dateKey: String, tz: AppTimeZone = AppTimeZone.INDONESIA): Long {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = tz.toTimeZone()
        }
        val parsed = runCatching { parser.parse(dateKey) }.getOrNull() ?: Date()
        return Calendar.getInstance(tz.toTimeZone()).apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun makeLogDocId(dateKey: String, hourSlot: Int): String =
        "${dateKey}_${hourSlot.coerceIn(0, 23).toString().padStart(2, '0')}"

    fun formatNumber(value: Long): String =
        NumberFormat.getIntegerInstance(idLocale).format(value)

    fun formatSignedDelta(value: Long): String {
        val prefix = if (value > 0) "+" else ""
        return "$prefix${formatNumber(value)}"
    }

    fun formatCompact(value: Long): String {
        val abs = kotlin.math.abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            abs >= 1_000_000L -> String.format(Locale.US, "%s%.1fJt", sign, abs / 1_000_000.0)
            abs >= 1_000L -> String.format(Locale.US, "%s%.1fRb", sign, abs / 1_000.0)
            else -> "$sign$abs"
        }
    }
}
