package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppTimeZone
import com.example.data.LivePveEntry
import com.example.data.LivePveSnapshot
import com.example.data.LivePvpEntry
import com.example.data.LivePvpSnapshot
import com.example.data.PveScoreEvent
import com.example.data.PvpActivityEvent
import com.example.data.UiState
import com.example.data.ZenshinFormatters
import com.example.ui.components.SeasonCountdownBanner
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralNegative
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EventQuestColor
import com.example.ui.theme.EventRushColor
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadePositive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

enum class LeaderboardSubTab(val label: String) {
    PVE("PvE"),
    PVP("PvP")
}

@Composable
fun LeaderboardScreen(
    pveState: UiState<LivePveSnapshot>,
    pvpState: UiState<LivePvpSnapshot>,
    pveEvents: List<PveScoreEvent>,
    pvpEvents: List<PvpActivityEvent>,
    activePvpLastSeenMs: Map<String, Long>,
    recentPveDeltas: Map<String, Long>,
    activeTimeZone: AppTimeZone,
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    onClearPveEvents: () -> Unit,
    onClearPvpEvents: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(LeaderboardSubTab.PVE) }
    var searchQuery by remember { mutableStateOf("") }

    val pveSnap = (pveState as? UiState.Success)?.data
    val pvpSnap = (pvpState as? UiState.Success)?.data

    val filteredPve = remember(pveSnap, searchQuery) {
        val list = pveSnap?.players.orEmpty()
        val q = searchQuery.trim()
        if (q.isEmpty()) list else list.filter {
            it.name.contains(q, ignoreCase = true) || it.rank.toString() == q
        }
    }

    val filteredPvp = remember(pvpSnap, searchQuery) {
        val list = pvpSnap?.players.orEmpty()
        val q = searchQuery.trim()
        if (q.isEmpty()) list else list.filter {
            it.name.contains(q, ignoreCase = true) || it.rank.toString() == q
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Header + Refresh
        item(key = "lb_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Leaderboard Live",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Pantau PvE, PvP, histori penambahan & pemain aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("refresh_leaderboard_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = CrimsonPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Perbarui leaderboard",
                            tint = TextPrimary
                        )
                    }
                }
            }
        }

        // PvE / PvP Segmented Switcher
        item(key = "lb_subtabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LeaderboardSubTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val accent = if (tab == LeaderboardSubTab.PVE) EventQuestColor else EventRushColor
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accent else SlateSurface,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) accent else HairlineBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                activeTab = tab
                                searchQuery = ""
                            }
                            .testTag("lb_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (tab == LeaderboardSubTab.PVE) Icons.Rounded.Leaderboard else Icons.Rounded.SportsMma,
                                contentDescription = null,
                                tint = if (selected) Color.White else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Live ${tab.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else TextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Season Countdown Banner (for active subtab)
        item(key = "lb_countdown") {
            when (activeTab) {
                LeaderboardSubTab.PVE -> SeasonCountdownBanner(
                    seasonLabel = pveSnap?.seasonLabel ?: "Season PvE",
                    seasonEndIso = pveSnap?.seasonEndIso.orEmpty(),
                    accentColor = EventQuestColor,
                    onlineCount = pveSnap?.onlineCount,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LeaderboardSubTab.PVP -> SeasonCountdownBanner(
                    seasonLabel = pvpSnap?.seasonLabel ?: "Season PvP",
                    seasonEndIso = pvpSnap?.seasonEndIso.orEmpty(),
                    accentColor = EventRushColor,
                    onlineCount = pvpSnap?.onlineCount,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Search field
        item(key = "lb_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nama ninja atau ranking...") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SlateSurface,
                    unfocusedContainerColor = SlateSurface,
                    focusedBorderColor = if (activeTab == LeaderboardSubTab.PVE) EventQuestColor else EventRushColor,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedPlaceholderColor = TextTertiary,
                    unfocusedPlaceholderColor = TextTertiary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("leaderboard_search_input")
            )
        }

        when (activeTab) {
            LeaderboardSubTab.PVE -> {
                // PvE Player Score Addition History
                item(key = "pve_history_card") {
                    PveScoreHistoryCard(
                        events = pveEvents,
                        activeTimeZone = activeTimeZone,
                        onClear = onClearPveEvents,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                when (pveState) {
                    UiState.Loading -> item(key = "pve_loading") {
                        LeaderboardLoadingCard("Memuat leaderboard PvE live...")
                    }
                    is UiState.Error -> item(key = "pve_error") {
                        LeaderboardErrorCard(pveState.message, onRefresh)
                    }
                    is UiState.Success -> {
                        items(
                            items = filteredPve,
                            key = { "pve_${it.rank}_${it.name}" }
                        ) { entry ->
                            PvePlayerRow(
                                entry = entry,
                                recentDelta = recentPveDeltas[entry.name.trim().lowercase()],
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }

            LeaderboardSubTab.PVP -> {
                // PvP Online / Active Players Detection Card
                item(key = "pvp_online_card") {
                    PvpOnlineActivityCard(
                        onlineServerCount = pvpSnap?.onlineCount ?: 0,
                        activeMap = activePvpLastSeenMs,
                        events = pvpEvents,
                        activeTimeZone = activeTimeZone,
                        onClear = onClearPvpEvents,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                when (pvpState) {
                    UiState.Loading -> item(key = "pvp_loading") {
                        LeaderboardLoadingCard("Memuat leaderboard PvP live...")
                    }
                    is UiState.Error -> item(key = "pvp_error") {
                        LeaderboardErrorCard(pvpState.message, onRefresh)
                    }
                    is UiState.Success -> {
                        items(
                            items = filteredPvp,
                            key = { "pvp_${it.rank}_${it.name}" }
                        ) { entry ->
                            val lastSeen = activePvpLastSeenMs[entry.name.trim().lowercase()]
                            PvpPlayerRow(
                                entry = entry,
                                isActiveOnline = lastSeen != null,
                                lastSeenMs = lastSeen,
                                activeTimeZone = activeTimeZone,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PveScoreHistoryCard(
    events: List<PveScoreEvent>,
    activeTimeZone: AppTimeZone,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, EventQuestColor.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(EventQuestColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = EventQuestColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Histori Penambahan Score PvE",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${events.size} catatan tersimpan · Auto cek 15 detik",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                if (events.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus histori PvE",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (events.isEmpty()) {
                Text(
                    text = "Belum ada penambahan score PvE terdeteksi. Saat ada player PvE naik score dari ninjazenshin.online, riwayatnya otomatis tercatat di memori HP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            } else {
                events.take(8).forEach { ev ->
                    val deltaColor = if (ev.delta >= 0L) JadePositive else CoralNegative
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, SubtleDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${ev.rank} ${ev.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${ZenshinFormatters.formatClock(ev.timestampMs, activeTimeZone, includeSeconds = true)} · Total ${ZenshinFormatters.formatNumber(ev.newScore)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ZenshinFormatters.formatSignedDelta(ev.delta),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = deltaColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PvpOnlineActivityCard(
    onlineServerCount: Int,
    activeMap: Map<String, Long>,
    events: List<PvpActivityEvent>,
    activeTimeZone: AppTimeZone,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(JadePositive.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = JadePositive,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Deteksi Pemain PvP Online",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "$onlineServerCount online di server · ${activeMap.size} terdeteksi aktif main",
                            style = MaterialTheme.typography.labelSmall,
                            color = JadePositive
                        )
                    }
                }
                if (events.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus aktivitas PvP",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (events.isEmpty()) {
                Text(
                    text = "Memantau perubahan Score / Win / Lose setiap 15 detik untuk mendeteksi siapa saja pemain PvP yang sedang bertanding online (server publik hanya menampilkan total angka online).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            } else {
                events.take(8).forEach { ev ->
                    val isRecent = activeMap.containsKey(ev.name.trim().lowercase())
                    val recordSummary = buildString {
                        if (ev.winsDelta > 0) append("+${ev.winsDelta}W ")
                        if (ev.lossesDelta > 0) append("+${ev.lossesDelta}L")
                        if (isEmpty()) append("Match baru")
                    }.trim()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isRecent) JadePositive.copy(alpha = 0.45f) else SubtleDivider
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isRecent) JadePositive else TextTertiary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "#${ev.rank} ${ev.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ZenshinFormatters.formatClock(ev.timestampMs, activeTimeZone, includeSeconds = true)} · $recordSummary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ZenshinFormatters.formatSignedDelta(ev.scoreDelta),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (ev.scoreDelta >= 0L) JadePositive else CoralNegative
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PvePlayerRow(
    entry: LivePveEntry,
    recentDelta: Long?,
    modifier: Modifier = Modifier
) {
    val rankColor = when (entry.rank) {
        1 -> AmberGold
        2 -> TextPrimary
        3 -> Color(0xFFCD7F32)
        else -> TextSecondary
    }
    val hasMove = recentDelta != null && recentDelta != 0L
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateSurface,
        border = BorderStroke(
            1.dp,
            if (hasMove) JadePositive.copy(alpha = 0.55f) else HairlineBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SlateElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${entry.rank}",
                    style = MaterialTheme.typography.labelSmall,
                    color = rankColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasMove) {
                    Text(
                        text = "LIVE ${ZenshinFormatters.formatSignedDelta(recentDelta!!)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (recentDelta > 0L) JadePositive else CoralNegative,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = ZenshinFormatters.formatNumber(entry.score),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = EventQuestColor
            )
        }
    }
}

@Composable
private fun PvpPlayerRow(
    entry: LivePvpEntry,
    isActiveOnline: Boolean,
    lastSeenMs: Long?,
    activeTimeZone: AppTimeZone,
    modifier: Modifier = Modifier
) {
    val rankColor = when (entry.rank) {
        1 -> AmberGold
        2 -> TextPrimary
        3 -> Color(0xFFCD7F32)
        else -> TextSecondary
    }
    val totalGames = entry.wins + entry.losses
    val winRate = if (totalGames > 0) (entry.wins * 100) / totalGames else 0

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateSurface,
        border = BorderStroke(
            1.dp,
            if (isActiveOnline) JadePositive.copy(alpha = 0.6f) else HairlineBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SlateElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${entry.rank}",
                    style = MaterialTheme.typography.labelSmall,
                    color = rankColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActiveOnline) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = JadePositive.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(JadePositive)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "ONLINE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JadePositive,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Text(
                    text = buildString {
                        append("${entry.wins}W / ${entry.losses}L · WR $winRate%")
                        if (lastSeenMs != null) {
                            append(" · Aktif ${ZenshinFormatters.formatClock(lastSeenMs, activeTimeZone)}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = ZenshinFormatters.formatNumber(entry.score),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = EventRushColor
            )
        }
    }
}

@Composable
private fun LeaderboardLoadingCard(message: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                color = CrimsonPrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun LeaderboardErrorCard(message: String, onRetry: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, CoralNegative.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = CoralNegative)
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Coba Lagi", color = Color.White)
            }
        }
    }
}
