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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.ClanMember
import com.example.data.MemberRole
import com.example.data.ZenshinFormatters
import com.example.ui.components.DeltaPill
import com.example.ui.components.RivalAlertSettingsCard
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
import com.example.viewmodel.HourCountdown

@Composable
fun ClanRosterScreen(
    config: ClanConfig,
    members: List<ClanMember>,
    countdown: HourCountdown,
    activeTimeZone: AppTimeZone,
    currentHourLogged: Boolean,
    isSyncingLive: Boolean,
    userEmail: String?,
    onTimeZoneChange: (AppTimeZone) -> Unit,
    onEditConfig: () -> Unit,
    onAddMember: () -> Unit,
    onSyncLiveMembers: () -> Unit,
    onEditMember: (ClanMember) -> Unit,
    onDeleteMember: (ClanMember) -> Unit,
    onQuickAddMemberRep: (ClanMember, Long) -> Unit,
    onSignOut: () -> Unit,
    rivalAlertEnabled: Boolean = true,
    rivalAlertTopN: Int = 100,
    onToggleRivalAlert: (Boolean) -> Unit = {},
    onRivalTopNChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item(key = "clan_header") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Clan & Anggota",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Atur target reputasi per jam dan pantau kontribusi anggota.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Next-hour check-in countdown card
        item(key = "countdown_card") {
            val accent = if (currentHourLogged) JadePositive else AmberGold
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (currentHourLogged) {
                                    "Jam ${countdown.currentHour.toString().padStart(2, '0')}:00 sudah dicatat"
                                } else {
                                    "Jam ${countdown.currentHour.toString().padStart(2, '0')}:00 belum dicatat"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = accent
                            )
                            Text(
                                text = "Menuju cek jam ${countdown.nextHour.toString().padStart(2, '0')}:00 ${activeTimeZone.shortCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Text(
                        text = "${countdown.minutesRemaining.toString().padStart(2, '0')}:${countdown.secondsRemaining.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary
                    )
                }
            }
        }

        // Rival Clan Alert Settings Card
        item(key = "rival_alert_settings_card") {
            RivalAlertSettingsCard(
                enabled = rivalAlertEnabled,
                topNFilter = rivalAlertTopN,
                onToggleEnabled = onToggleRivalAlert,
                onTopNChange = onRivalTopNChange,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Timezone Settings Card (Indonesia WIB / Singapura SGT)
        item(key = "timezone_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmberGold.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Zona Waktu Pemantauan",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Semua jam snapshot & slot 24 jam mengikuti pilihan ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppTimeZone.entries.forEach { tz ->
                            val selected = tz == activeTimeZone
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) AmberGold.copy(alpha = 0.18f) else SlateElevated,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) AmberGold else HairlineBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onTimeZoneChange(tz) }
                                    .testTag("tz_option_${tz.shortCode.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = tz.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) AmberGold else TextPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tz.offsetLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) TextPrimary else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Editable Clan Config Card
        item(key = "clan_config_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${config.clanName} [${config.clanTag}]",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = buildString {
                                    append(config.seasonName)
                                    if (config.rankLabel.isNotBlank()) {
                                        append(" · ")
                                        append(config.rankLabel)
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberGold
                            )
                        }
                        IconButton(
                            onClick = onEditConfig,
                            modifier = Modifier.testTag("edit_clan_config_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Edit pengaturan clan",
                                tint = TextPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SlateElevated,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("TARGET / JAM", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "+${ZenshinFormatters.formatNumber(config.hourlyTarget)}",
                                    style = NumericStatStyle,
                                    color = JadePositive
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SlateElevated,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("TARGET HARIAN", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "+${ZenshinFormatters.formatNumber(config.dailyTarget)}",
                                    style = NumericStatStyle,
                                    color = AmberGold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Members Header + Add Button
        item(key = "members_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = CrimsonPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Kontributor Anggota (${members.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${members.count { it.active }} aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSyncLiveMembers,
                        enabled = !isSyncingLive,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = JadePositive),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sync_live_members_button")
                    ) {
                        if (isSyncingLive) {
                            CircularProgressIndicator(
                                color = JadePositive,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Live", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onAddMember,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_member_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (members.isEmpty()) {
            item(key = "members_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Belum ada anggota terdaftar",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tambahkan anggota Clan Ninja Zenshin untuk melacak kontribusi reputasi mereka.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                items = members,
                key = { _, m -> m.id.ifBlank { m.nickname } }
            ) { index, member ->
                MemberCard(
                    rank = index + 1,
                    member = member,
                    onEdit = { onEditMember(member) },
                    onDelete = { onDeleteMember(member) },
                    onQuickAdd = { bonus -> onQuickAddMemberRep(member, bonus) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Account & Sign-Out Card
        item(key = "account_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SlateElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Akun Google Terhubung", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                text = userEmail ?: "Operator Zenshin",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CoralNegative.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralNegative),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Keluar", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberCard(
    rank: Int,
    member: ClanMember,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onQuickAdd: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val roleColor = when (member.parsedRole) {
        MemberRole.LEADER -> CrimsonPrimary
        MemberRole.OFFICER -> AmberGold
        MemberRole.ELITE -> JadePositive
        MemberRole.MEMBER -> TextSecondary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, if (member.active) HairlineBorder else HairlineBorder.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onEdit() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (rank <= 3) AmberGold.copy(alpha = 0.16f) else SlateElevated,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "#$rank",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rank <= 3) AmberGold else TextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = member.nickname,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (member.active) TextPrimary else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = member.parsedRole.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = roleColor
                            )
                            Text(
                                text = "· ${ZenshinFormatters.formatNumber(member.lastReputation)} Rep",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
                DeltaPill(delta = member.hourlyGain)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(250L, 500L, 1000L).forEach { bonus ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JadePositive.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onQuickAdd(bonus) }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+${ZenshinFormatters.formatCompact(bonus)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JadePositive,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${member.nickname}",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus ${member.nickname}",
                            tint = CoralNegative.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
