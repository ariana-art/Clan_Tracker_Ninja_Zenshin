package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppTimeZone
import com.example.data.ClanConfig
import com.example.data.ClanMember
import com.example.data.EventTag
import com.example.data.HourlyLog
import com.example.data.MemberRole
import com.example.data.ZenshinFormatters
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

@Composable
private fun zenshinFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CrimsonPrimary,
    unfocusedBorderColor = HairlineBorder,
    focusedLabelColor = AmberGold,
    unfocusedLabelColor = TextSecondary,
    cursorColor = CrimsonPrimary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedContainerColor = SlateElevated,
    unfocusedContainerColor = SlateElevated
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HourlyLogSheet(
    dateKey: String,
    initialHour: Int,
    allLogs: List<HourlyLog>,
    activeTimeZone: AppTimeZone = AppTimeZone.INDONESIA,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        dateKey: String,
        hourSlot: Int,
        reputation: Long,
        activeMembers: Long,
        eventTag: EventTag,
        note: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedHour by remember(initialHour) { mutableIntStateOf(initialHour.coerceIn(0, 23)) }

    val existingForSlot = remember(allLogs, dateKey, selectedHour) {
        allLogs.firstOrNull { it.dateKey == dateKey && it.hourSlot.toInt() == selectedHour }
    }
    val previousLog = remember(allLogs, dateKey, selectedHour) {
        val sortKey = ZenshinFormatters.makeLogDocId(dateKey, selectedHour)
        allLogs.filter { it.sortKey < sortKey }.maxByOrNull { it.sortKey }
    }

    var repText by remember(dateKey, selectedHour, existingForSlot?.id) {
        mutableStateOf(
            when {
                existingForSlot != null -> existingForSlot.reputation.toString()
                previousLog != null -> previousLog.reputation.toString()
                else -> ""
            }
        )
    }
    var membersText by remember(dateKey, selectedHour, existingForSlot?.id) {
        mutableStateOf(
            existingForSlot?.activeMembers?.takeIf { it > 0L }?.toString()
                ?: previousLog?.activeMembers?.takeIf { it > 0L }?.toString()
                ?: ""
        )
    }
    var selectedTag by remember(dateKey, selectedHour, existingForSlot?.id) {
        mutableStateOf(existingForSlot?.parsedEventTag ?: EventTag.NORMAL)
    }
    var noteText by remember(dateKey, selectedHour, existingForSlot?.id) {
        mutableStateOf(existingForSlot?.note.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedRep = repText.filter { it.isDigit() }.toLongOrNull()
    val previewDelta = if (parsedRep != null && previousLog != null) {
        parsedRep - previousLog.reputation
    } else null

    val hourListState = rememberLazyListState()
    LaunchedEffect(Unit) {
        hourListState.scrollToItem((selectedHour - 2).coerceAtLeast(0))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (existingForSlot != null) "Edit Catatan Jam" else "Catat Reputasi Per Jam",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${ZenshinFormatters.formatDisplayDate(dateKey, activeTimeZone)} · $dateKey (${activeTimeZone.shortCode})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup",
                        tint = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Pilih Slot Jam (00:00 – 23:00)",
                style = MaterialTheme.typography.titleSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                state = hourListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items((0..23).toList(), key = { it }) { hour ->
                    val isSelected = hour == selectedHour
                    val hasEntry = allLogs.any { it.dateKey == dateKey && it.hourSlot.toInt() == hour }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSelected -> CrimsonPrimary
                            hasEntry -> SlateElevated
                            else -> SlateSurface
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isSelected -> CrimsonPrimary
                                hasEntry -> JadePositive.copy(alpha = 0.5f)
                                else -> HairlineBorder
                            }
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedHour = hour
                                validationError = null
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${hour.toString().padStart(2, '0')}:00",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White else TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (hasEntry && !isSelected) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = JadePositive,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Live delta preview card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (previousLog != null) {
                                "Snapshot sebelumnya (${previousLog.formattedHour})"
                            } else {
                                "Snapshot perdana (baseline)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = if (previousLog != null) {
                                "${ZenshinFormatters.formatNumber(previousLog.reputation)} Rep"
                            } else {
                                "Belum ada jam pembanding"
                            },
                            style = NumericStatStyle,
                            color = TextPrimary
                        )
                    }
                    if (previewDelta != null) {
                        DeltaPill(delta = previewDelta, suffix = " /jam")
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = repText,
                onValueChange = { input ->
                    repText = input.filter { it.isDigit() }.take(9)
                    validationError = null
                },
                label = { Text("Total Reputasi Clan Saat Ini") },
                placeholder = { Text("Contoh: 125400") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = zenshinFieldColors(),
                textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("log_reputation_input")
            )

            if (previousLog != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(250L, 500L, 1000L, 2500L, 5000L).forEach { bonus ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JadePositive.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val base = parsedRep ?: previousLog.reputation
                                    val next = (base + bonus).coerceAtMost(999_999_999L)
                                    repText = next.toString()
                                    validationError = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = JadePositive,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = ZenshinFormatters.formatCompact(bonus),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JadePositive
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = membersText,
                onValueChange = { input ->
                    membersText = input.filter { it.isDigit() }.take(3)
                    validationError = null
                },
                label = { Text("Anggota Aktif (opsional, 0–500)") },
                placeholder = { Text("Contoh: 24") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = zenshinFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("log_members_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Kategori Aktivitas",
                style = MaterialTheme.typography.titleSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EventTag.entries.forEach { tag ->
                    val isSel = selectedTag == tag
                    val accent = eventTagColor(tag)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) accent.copy(alpha = 0.2f) else SlateElevated,
                        border = BorderStroke(1.dp, if (isSel) accent else HairlineBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTag = tag }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tag.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSel) accent else TextSecondary,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it.take(240) },
                label = { Text("Catatan Singkat (opsional)") },
                placeholder = { Text("Misal: Menang Clan War ronde 2") },
                maxLines = 2,
                colors = zenshinFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("log_note_input")
            )

            if (validationError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralNegative
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    val rep = parsedRep
                    val members = membersText.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    when {
                        rep == null -> validationError = "Masukkan total reputasi clan terlebih dahulu."
                        rep !in 0L..999_999_999L -> validationError = "Total reputasi harus 0 – 999.999.999."
                        members !in 0L..500L -> validationError = "Jumlah anggota aktif harus 0 – 500."
                        else -> onSave(dateKey, selectedHour, rep, members, selectedTag, noteText)
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_hourly_log_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (existingForSlot != null) "Perbarui Jam ${selectedHour.toString().padStart(2, '0')}:00" else "Simpan Jam ${selectedHour.toString().padStart(2, '0')}:00",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClanConfigSheet(
    currentConfig: ClanConfig,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        clanName: String,
        clanTag: String,
        seasonName: String,
        hourlyTarget: Long,
        dailyTarget: Long,
        rankLabel: String,
        timeZoneId: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var clanName by remember { mutableStateOf(currentConfig.clanName) }
    var clanTag by remember { mutableStateOf(currentConfig.clanTag) }
    var seasonName by remember { mutableStateOf(currentConfig.seasonName) }
    var hourlyTargetText by remember { mutableStateOf(currentConfig.hourlyTarget.toString()) }
    var dailyTargetText by remember { mutableStateOf(currentConfig.dailyTarget.toString()) }
    var rankLabel by remember { mutableStateOf(currentConfig.rankLabel) }
    var selectedTimeZone by remember { mutableStateOf(currentConfig.parsedTimeZone) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Pengaturan & Target Clan",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Sesuaikan identitas Clan Ninja Zenshin dan target kenaikan reputasi.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = clanName,
                    onValueChange = { clanName = it.take(50); errorMsg = null },
                    label = { Text("Nama Clan") },
                    singleLine = true,
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1.7f)
                )
                OutlinedTextField(
                    value = clanTag,
                    onValueChange = { clanTag = it.take(12); errorMsg = null },
                    label = { Text("Tag") },
                    singleLine = true,
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = seasonName,
                    onValueChange = { seasonName = it.take(40); errorMsg = null },
                    label = { Text("Season") },
                    singleLine = true,
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rankLabel,
                    onValueChange = { rankLabel = it.take(40); errorMsg = null },
                    label = { Text("Rank (opsional)") },
                    placeholder = { Text("Top 10") },
                    singleLine = true,
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = hourlyTargetText,
                    onValueChange = { hourlyTargetText = it.filter(Char::isDigit).take(8); errorMsg = null },
                    label = { Text("Target / Jam") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dailyTargetText,
                    onValueChange = { dailyTargetText = it.filter(Char::isDigit).take(9); errorMsg = null },
                    label = { Text("Target Harian") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Zona Waktu", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTimeZone.entries.forEach { tz ->
                    val isSel = selectedTimeZone == tz
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) AmberGold.copy(alpha = 0.2f) else SlateElevated,
                        border = BorderStroke(1.dp, if (isSel) AmberGold else HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTimeZone = tz }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${tz.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSel) AmberGold else TextSecondary,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CoralNegative)
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = {
                    val hTarget = hourlyTargetText.toLongOrNull() ?: -1L
                    val dTarget = dailyTargetText.toLongOrNull() ?: -1L
                    when {
                        clanName.trim().isEmpty() -> errorMsg = "Nama clan wajib diisi."
                        clanTag.trim().isEmpty() -> errorMsg = "Tag clan wajib diisi."
                        seasonName.trim().isEmpty() -> errorMsg = "Nama season wajib diisi."
                        hTarget !in 0L..10_000_000L -> errorMsg = "Target per jam tidak valid."
                        dTarget !in 0L..100_000_000L -> errorMsg = "Target harian tidak valid."
                        else -> onSave(clanName, clanTag, seasonName, hTarget, dTarget, rankLabel, selectedTimeZone.id)
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_clan_config_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text("Simpan Pengaturan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberSheet(
    existingMember: ClanMember?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        memberId: String?,
        nickname: String,
        role: MemberRole,
        lastReputation: Long,
        hourlyGain: Long,
        active: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nickname by remember { mutableStateOf(existingMember?.nickname.orEmpty()) }
    var role by remember { mutableStateOf(existingMember?.parsedRole ?: MemberRole.MEMBER) }
    var repText by remember { mutableStateOf(existingMember?.lastReputation?.toString().orEmpty()) }
    var gainText by remember { mutableStateOf(existingMember?.hourlyGain?.toString() ?: "0") }
    var active by remember { mutableStateOf(existingMember?.active ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (existingMember == null) "Tambah Anggota Clan" else "Edit Anggota Clan",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = nickname,
                onValueChange = { nickname = it.take(40); errorMsg = null },
                label = { Text("Nickname Ninja") },
                placeholder = { Text("Misal: KuroKaze") },
                singleLine = true,
                colors = zenshinFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_nickname_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text("Jabatan Clan", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MemberRole.entries.forEach { r ->
                    val isSel = role == r
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) AmberGold.copy(alpha = 0.2f) else SlateElevated,
                        border = BorderStroke(1.dp, if (isSel) AmberGold else HairlineBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { role = r }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = r.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSel) AmberGold else TextSecondary,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = repText,
                    onValueChange = { repText = it.filter(Char::isDigit).take(9); errorMsg = null },
                    label = { Text("Total Rep") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = gainText,
                    onValueChange = { raw ->
                        val cleaned = buildString {
                            raw.forEachIndexed { idx, c ->
                                if (c.isDigit() || (c == '-' && idx == 0)) append(c)
                            }
                        }
                        gainText = cleaned.take(9)
                        errorMsg = null
                    },
                    label = { Text("Gain / Jam") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = zenshinFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Status Aktif", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = if (active) "Ikut push reputasi jam ini" else "Sedang tidak aktif / istirahat",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = active,
                    onCheckedChange = { active = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = JadePositive
                    )
                )
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CoralNegative)
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = {
                    val rep = repText.toLongOrNull() ?: 0L
                    val gain = gainText.toLongOrNull() ?: 0L
                    when {
                        nickname.trim().isEmpty() -> errorMsg = "Nickname anggota wajib diisi."
                        rep !in 0L..999_999_999L -> errorMsg = "Total rep tidak valid."
                        gain !in -999_999_999L..999_999_999L -> errorMsg = "Gain per jam tidak valid."
                        else -> onSave(existingMember?.id, nickname, role, rep, gain, active)
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_member_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text(
                        text = if (existingMember == null) "Tambahkan Anggota" else "Simpan Perubahan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
