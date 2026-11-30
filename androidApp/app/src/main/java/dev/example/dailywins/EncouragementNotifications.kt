package dev.example.dailywins

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.util.Calendar
import java.util.TimeZone

object EncouragementNotifications {
    const val PREFERENCES_NAME = "daily_wins_settings"
    const val ENABLED_KEY = "daily_encouragement_enabled"

    private const val CHANNEL_ID = "daily_encouragement"
    private const val CHANNEL_NAME = "Daily encouragement"
    private const val ACTION_DAILY_ENCOURAGEMENT = "dev.example.dailywins.DAILY_ENCOURAGEMENT"
    private const val REQUEST_CODE = 801
    private const val NOTIFICATION_ID = 802
    private val timeZone = TimeZone.getTimeZone("Africa/Nairobi")

    private val messages = listOf(
        "Go gal—one small step is still progress.",
        "I can do all things through Christ which strengtheneth me. — Philippians 4:13 (KJV)",
        "I am becoming who I’m meant to be, one promise kept at a time.",
    )

    fun schedule(context: Context) {
        val nextReminder = Calendar.getInstance(timeZone).apply {
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }

        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextReminder.timeInMillis,
            alarmPendingIntent(context),
        )
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(alarmPendingIntent(context))
    }

    fun show(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT),
            )
        }

        val index = Calendar.getInstance(timeZone).get(Calendar.DAY_OF_YEAR) % messages.size
        val openAppIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE + 1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            legacyNotificationBuilder(context)
        }

        val notification = builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("A little encouragement, gal")
            .setContentText(messages[index])
            .setStyle(Notification.BigTextStyle().bigText(messages[index]))
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun alarmPendingIntent(context: Context) = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, EncouragementReceiver::class.java).setAction(ACTION_DAILY_ENCOURAGEMENT),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    @Suppress("DEPRECATION")
    private fun legacyNotificationBuilder(context: Context) = Notification.Builder(context)
}

class EncouragementReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val preferences = context.getSharedPreferences(EncouragementNotifications.PREFERENCES_NAME, Context.MODE_PRIVATE)
        if (preferences.getBoolean(EncouragementNotifications.ENABLED_KEY, false)) {
            EncouragementNotifications.show(context)
            EncouragementNotifications.schedule(context)
        }
    }
}

class EncouragementBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val preferences = context.getSharedPreferences(EncouragementNotifications.PREFERENCES_NAME, Context.MODE_PRIVATE)
        if (preferences.getBoolean(EncouragementNotifications.ENABLED_KEY, false)) {
            EncouragementNotifications.schedule(context)
        }
    }
}
