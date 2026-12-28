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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.LiveClanDetail
import com.example.data.LiveClanEntry
import com.example.data.LiveRankingSnapshot
import com.example.data.UiState
import com.example.data.ZenshinFormatters
import com.example.ui.components.SeasonCountdownBanner
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralNegative
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadePositive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NumericStatStyle
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun LiveRankingScreen(
    rankingState: UiState<LiveRankingSnapshot>,
    trackedClanId: String,
    activeTimeZone: AppTimeZone = AppTimeZone.INDONESIA,
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    onClanClick: (LiveClanEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val snapshot = (rankingState as? UiState.Success)?.data
    val clans = snapshot?.clans.orEmpty()
    val filteredClans = remember(clans, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) clans
        else clans.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.master.contains(q, ignoreCase = true) ||
                it.rank.toString() == q
        }
    }

    val updatedText = remember(snapshot?.fetchedAtMillis, activeTimeZone) {
        snapshot?.fetchedAtMillis?.let { ms ->
            ZenshinFormatters.formatClock(ms, activeTimeZone, includeSeconds = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        item(key = "ranking_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Ranking Live",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = JadePositive.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = snapshot?.seasonName ?: "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = JadePositive,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append("Sumber: ninjazenshin.online")
                            if (updatedText != null) append(" · $updatedText")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("refresh_ranking_button")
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
                            contentDescription = "Muat ulang ranking live",
                            tint = TextPrimary
                        )
                    }
                }
            }
        }

        if (snapshot != null && snapshot.seasonEndIso.isNotBlank()) {
            item(key = "clan_season_countdown") {
                SeasonCountdownBanner(
                    seasonLabel = snapshot.seasonName,
                    seasonEndIso = snapshot.seasonEndIso,
                    accentColor = AmberGold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                tint = TextSecondary
                            )
                        }
                    }
                },
                placeholder = { Text("Cari clan (mis. Ninja Zenshin) atau master...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CrimsonPrimary,
                    unfocusedBorderColor = HairlineBorder,
                    focusedContainerColor = SlateSurface,
                    unfocusedContainerColor = SlateSurface,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = CrimsonPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("ranking_search_input")
            )
        }

        when (rankingState) {
            UiState.Loading -> {
                item(key = "loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = CrimsonPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Mengambil ranking dari ninjazenshin.online...",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            is UiState.Error -> {
                item(key = "error") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CoralNegative.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, CoralNegative.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = rankingState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoralNegative
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Coba Lagi")
                            }
                        }
                    }
                }
            }
            is UiState.Success -> {
                if (filteredClans.isEmpty()) {
                    item(key = "empty_search") {
                        Text(
                            text = "Tidak ada clan yang cocok dengan \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)
                        )
                    }
                } else {
                    items(
                        items = filteredClans,
                        key = { "${it.clanId}_${it.rank}" }
                    ) { clan ->
                        val isTracked = clan.clanId == trackedClanId
                        LiveClanRowCard(
                            clan = clan,
                            isTracked = isTracked,
                            onClick = { onClanClick(clan) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveClanRowCard(
    clan: LiveClanEntry,
    isTracked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rankColor = when (clan.rank) {
        1 -> AmberGold
        2 -> TextPrimary
        3 -> Color(0xFFCD7F32)
        in 4..10 -> CrimsonPrimary
        else -> TextSecondary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isTracked) CrimsonPrimary.copy(alpha = 0.12f) else SlateSurface,
        border = BorderStroke(
            if (isTracked) 1.5.dp else 1.dp,
            if (isTracked) CrimsonPrimary else HairlineBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag("live_clan_${clan.clanId}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (clan.rank <= 10) rankColor.copy(alpha = 0.16f) else SlateElevated,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (clan.rank == 1) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Rank 1",
                            tint = AmberGold,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = "#${clan.rank}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = rankColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = clan.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isTracked) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Dipantau",
                            tint = CrimsonPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${clan.master} · ${clan.membersText} anggota",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = ZenshinFormatters.formatNumber(clan.reputation),
                    style = NumericStatStyle,
                    color = AmberGold
                )
                Text(
                    text = if (clan.todayRep > 0L) {
                        "+${ZenshinFormatters.formatCompact(clan.todayRep)} · ${clan.activeMembersToday} aktif"
                    } else {
                        "Hari ini: -"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (clan.todayRep > 0L) JadePositive else TextTertiary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveClanMembersSheet(
    clan: LiveClanEntry,
    detailState: UiState<LiveClanDetail>?,
    isCurrentlyTracked: Boolean,
    onDismiss: () -> Unit,
    onTrackClan: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${clan.rank} · ${clan.name}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Master: ${clan.master} · ${clan.membersText} · Total ${ZenshinFormatters.formatNumber(clan.reputation)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onTrackClan,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrentlyTracked) JadePositive else CrimsonPrimary,
                    contentColor = if (isCurrentlyTracked) Color.Black else Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("track_clan_button")
            ) {
                Icon(
                    imageVector = if (isCurrentlyTracked) Icons.Rounded.CheckCircle else Icons.Rounded.TrackChanges,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isCurrentlyTracked) "Catat Snapshot Live Sekarang" else "Pantau Clan Ini Setiap Jam",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (detailState) {
                null, UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CrimsonPrimary)
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = detailState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralNegative,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
                is UiState.Success -> {
                    Text(
                        text = "Anggota (${detailState.data.members.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                    ) {
                        itemsIndexed(
                            items = detailState.data.members,
                            key = { idx, m -> "${idx}_${m.name}" }
                        ) { idx, m ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SlateElevated,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(SlateSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (idx < 3) AmberGold else TextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = m.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Lv ${m.level} · ${m.todayWins} menang hari ini",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = ZenshinFormatters.formatNumber(m.rep),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = AmberGold
                                        )
                                        Text(
                                            text = if (m.todayRep > 0L) "+${ZenshinFormatters.formatNumber(m.todayRep)}" else "-",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (m.todayRep > 0L) JadePositive else TextTertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
