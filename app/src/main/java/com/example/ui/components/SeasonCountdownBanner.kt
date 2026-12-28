package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NinjaZenshinApi
import com.example.ui.theme.AmberGold
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JadePositive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun SeasonCountdownBanner(
    seasonLabel: String,
    seasonEndIso: String,
    accentColor: Color = AmberGold,
    onlineCount: Int? = null,
    modifier: Modifier = Modifier
) {
    val endMillis = remember(seasonEndIso) {
        NinjaZenshinApi.parseSeasonEndMillis(seasonEndIso)
    }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(endMillis) {
        if (endMillis == null) return@LaunchedEffect
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val remainingMs = endMillis?.let { (it - nowMillis).coerceAtLeast(0L) }
    val days = remainingMs?.let { it / 86_400_000L } ?: 0L
    val hours = remainingMs?.let { (it / 3_600_000L) % 24L } ?: 0L
    val minutes = remainingMs?.let { (it / 60_000L) % 60L } ?: 0L
    val seconds = remainingMs?.let { (it / 1_000L) % 60L } ?: 0L

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Sisa Waktu $seasonLabel",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (remainingMs == null) {
                                "Menunggu jadwal season dari server..."
                            } else if (remainingMs == 0L) {
                                "Season telah berakhir"
                            } else {
                                "Hitung mundur live otomatis"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                if (onlineCount != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = JadePositive.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, JadePositive.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(JadePositive)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "$onlineCount online",
                                style = MaterialTheme.typography.labelSmall,
                                color = JadePositive,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (remainingMs != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CountdownUnitBox(
                        value = days.toString(),
                        label = "Hari",
                        accent = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    CountdownUnitBox(
                        value = hours.toString().padStart(2, '0'),
                        label = "Jam",
                        accent = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    CountdownUnitBox(
                        value = minutes.toString().padStart(2, '0'),
                        label = "Menit",
                        accent = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    CountdownUnitBox(
                        value = seconds.toString().padStart(2, '0'),
                        label = "Detik",
                        accent = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownUnitBox(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, SubtleDivider),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}
