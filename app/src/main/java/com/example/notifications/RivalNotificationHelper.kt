package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.RivalRepEvent
import com.example.data.ZenshinFormatters

object RivalNotificationHelper {

    const val CHANNEL_ID = "rival_rep_alerts"
    private const val CHANNEL_NAME = "Peringatan Tim Lawan"
    private const val CHANNEL_DESC = "Notifikasi otomatis saat clan lawan bertambah reputasinya."
    private const val NOTIFICATION_ID_SUMMARY = 4001

    private const val PREFS_NAME = "zenshin_rival_alert_prefs"
    private const val KEY_ENABLED = "rival_alert_enabled"
    private const val KEY_TOP_N = "rival_alert_top_n"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun getTopNFilter(context: Context): Int =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_TOP_N, 100)

    fun setTopNFilter(context: Context, topN: Int) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TOP_N, topN)
            .apply()
    }

    fun notifyRivalGains(context: Context, events: List<RivalRepEvent>) {
        if (events.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sorted = events.sortedByDescending { it.delta }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (sorted.size == 1) {
            val ev = sorted.first()
            val deltaStr = ZenshinFormatters.formatSignedDelta(ev.delta)
            val totalStr = ZenshinFormatters.formatNumber(ev.newRep)
            builder
                .setContentTitle("Tim Lawan Naik Reputasi!")
                .setContentText("#${ev.rank} ${ev.clanName} ($deltaStr Rep) · Total $totalStr")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "Clan lawan #${ev.rank} ${ev.clanName} bertambah $deltaStr Rep.\nTotal reputasi sekarang: $totalStr"
                    )
                )
        } else {
            val top = sorted.first()
            builder
                .setContentTitle("${sorted.size} Tim Lawan Naik Reputasi!")
                .setContentText(
                    "#${top.rank} ${top.clanName} (${ZenshinFormatters.formatSignedDelta(top.delta)}) & ${sorted.size - 1} lainnya"
                )
            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle("${sorted.size} Tim Lawan Bertambah Reputasi")
            sorted.take(5).forEach { ev ->
                inbox.addLine(
                    "#${ev.rank} ${ev.clanName}: ${ZenshinFormatters.formatSignedDelta(ev.delta)} Rep (Total ${ZenshinFormatters.formatNumber(ev.newRep)})"
                )
            }
            if (sorted.size > 5) {
                inbox.setSummaryText("+${sorted.size - 5} clan lawan lainnya")
            }
            builder.setStyle(inbox)
        }

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_SUMMARY, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently; ignore safely
        }
    }
}
