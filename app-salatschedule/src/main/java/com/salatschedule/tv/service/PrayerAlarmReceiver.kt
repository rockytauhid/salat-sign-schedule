// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.salatschedule.tv.MainActivity
import com.salatsign.core.tv.R as CoreR
import com.salatschedule.tv.R
import com.salatsign.tv.data.model.AdhanAudioType
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.repository.SettingsRepository
import com.salatsign.tv.engine.PrayerCalculationEngine
import com.salatsign.tv.ui.common.LocaleHelper
import com.salatsign.tv.ui.common.labelRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class PrayerAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "PrayerAlarmReceiver"
        const val PRAYER_TIME_CHANNEL_ID = "channel_prayer_time_notification"

        /**
         * Processes a fired prayer/reminder alarm while guaranteeing that the next alarm in the
         * chain is scheduled even if foreground service playback fails or times out (P1-4).
         */
        internal suspend fun processAlarm(
            action: String,
            prayerName: String,
            adhanType: String?,
            scheduledAt: Long,
            loadSettings: suspend () -> AppSettings,
            scheduler: AlarmScheduler,
            onShowPrayerNotification: (AppSettings, Prayer) -> Unit,
            onStartAdhanPlayback: (AppSettings) -> Unit,
            onStartReminderPlayback: (AppSettings) -> Unit,
            nowEpochMillis: Long = System.currentTimeMillis()
        ) {
            val settings = loadSettings()

            // Advance the alarm chain FIRST so playback exceptions or timeouts can never break it.
            runCatching {
                scheduler.scheduleNext(settings)
                Log.d(TAG, "Successfully advanced alarm chain for $action ($prayerName)")
            }.onFailure { e ->
                Log.e(TAG, "Failed to advance alarm chain after $action for $prayerName", e)
            }

            // Check if alarm fired more than 5 minutes late (device was off/asleep)
            if (PrayerCalculationEngine.isAlarmStale(scheduledAt, nowEpochMillis)) {
                Log.w(TAG, "Alarm for $prayerName fired >5 min late. Skipping playback/notification.")
                return
            }

            when (action) {
                PrayerAlarmScheduler.ACTION_PLAY_ADHAN -> {
                    val prayer = runCatching { Prayer.valueOf(prayerName) }.getOrNull()
                    var notificationPosted = false
                    if (settings.prayerTimeNotificationEnabled && prayer != null) {
                        runCatching {
                            onShowPrayerNotification(settings, prayer)
                            notificationPosted = true
                        }.onFailure { e ->
                            Log.e(TAG, "Failed to post prayer-time notification for $prayerName", e)
                        }
                    }
                    if (adhanType != AdhanAudioType.SILENT.name) {
                        runCatching {
                            onStartAdhanPlayback(settings)
                        }.onFailure { e ->
                            Log.e(TAG, "Failed to start AdhanPlaybackService for $prayerName; falling back to notification", e)
                            if (!notificationPosted && prayer != null) {
                                runCatching { onShowPrayerNotification(settings, prayer) }
                                    .onFailure { ne -> Log.e(TAG, "Fallback notification failed for $prayerName", ne) }
                            }
                        }
                    } else {
                        Log.d(TAG, "Adhan for $prayerName is SILENT. Skipping audio playback.")
                    }
                }

                PrayerAlarmScheduler.ACTION_PRE_PRAYER_REMINDER -> {
                    if (settings.prePrayerReminderEnabled) {
                        runCatching {
                            onStartReminderPlayback(settings)
                        }.onFailure { e ->
                            Log.e(TAG, "Failed to start reminder playback for $prayerName", e)
                        }
                    }
                }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val prayerName = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME) ?: ""
        val adhanType = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_ADHAN_TYPE)
        val adhanUri = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_ADHAN_URI)
        val scheduledAt = intent.getLongExtra(PrayerAlarmScheduler.EXTRA_SCHEDULED_AT_EPOCH_MILLIS, 0L)

        Log.d(TAG, "onReceive action=$action prayer=$prayerName scheduledAt=$scheduledAt")

        val repository = SettingsRepository(context)
        val scheduler = PrayerAlarmScheduler(context)

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                withTimeout(8_000) {
                    processAlarm(
                        action = action,
                        prayerName = prayerName,
                        adhanType = adhanType,
                        scheduledAt = scheduledAt,
                        loadSettings = { repository.appSettingsFlow.first() },
                        scheduler = scheduler,
                        onShowPrayerNotification = { settings, prayer ->
                            val localizedContext = LocaleHelper.wrap(context, settings.appLanguage)
                            showPrayerTimeNotification(localizedContext, prayer)
                        },
                        onStartAdhanPlayback = { settings ->
                            val serviceIntent = Intent(context, AdhanPlaybackService::class.java).apply {
                                putExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME, prayerName)
                                putExtra(PrayerAlarmScheduler.EXTRA_ADHAN_TYPE, adhanType)
                                putExtra(PrayerAlarmScheduler.EXTRA_ADHAN_URI, adhanUri)
                                putExtra(PrayerAlarmScheduler.EXTRA_LANGUAGE, settings.appLanguage.name)
                                putExtra(PrayerAlarmScheduler.EXTRA_ZONE_ID, settings.zoneId)
                            }
                            ContextCompat.startForegroundService(context, serviceIntent)
                        },
                        onStartReminderPlayback = { settings ->
                            val serviceIntent = Intent(context, AdhanPlaybackService::class.java).apply {
                                this.action = PrayerAlarmScheduler.ACTION_PLAY_REMINDER_KNOCK
                                putExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME, prayerName)
                                putExtra(PrayerAlarmScheduler.EXTRA_LANGUAGE, settings.appLanguage.name)
                                putExtra(PrayerAlarmScheduler.EXTRA_ZONE_ID, settings.zoneId)
                            }
                            ContextCompat.startForegroundService(context, serviceIntent)
                        }
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in PrayerAlarmReceiver", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showPrayerTimeNotification(context: Context, prayer: Prayer) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                PRAYER_TIME_CHANNEL_ID,
                context.getString(R.string.notif_channel_prayer_time_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_prayer_time_desc)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // SalatSchedule displays Friday as plain Zuhr (D16/D18)
        val prayerLabel = context.getString(prayer.labelRes(isFriday = false))

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, PRAYER_TIME_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notif_prayer_time_title, prayerLabel))
            .setContentText(context.getString(R.string.notif_prayer_time_text, prayerLabel))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)
            .build()

        notificationManager.notify(prayer.hashCode(), notification)
    }
}
