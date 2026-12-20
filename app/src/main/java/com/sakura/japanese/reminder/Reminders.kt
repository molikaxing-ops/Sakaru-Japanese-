package com.sakura.japanese.reminder

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sakura.japanese.MainActivity
import com.sakura.japanese.R
import com.sakura.japanese.data.ProgressStore
import com.sakura.japanese.data.ReminderTime
import com.sakura.japanese.data.Rules
import java.time.LocalDate

/** The learner's choice. Kept in its own small file so the alarm receivers can read it without the app running. */
data class ReminderSettings(val enabled: Boolean = false, val hour: Int = 19, val minute: Int = 0)

/**
 * Daily study reminder. It uses Android's alarm service and a local notification, so it needs no
 * internet access. The alarm is inexact on purpose: no special alarm permission is needed, and
 * the phone may deliver it a little late to save battery.
 */
object Reminders {
    private const val CHANNEL = "study_reminder"
    private const val REQUEST = 4021
    private const val NOTIFICATION = 4022

    val messages = listOf(
        "A few minutes of Japanese keep your streak alive 🌸",
        "Your review items are waiting. Just five minutes!",
        "今日も日本語をがんばりましょう！ Let's practise today.",
        "Small steps every day: open Sakura Japanese for a quick lesson.",
        "Time for your daily Japanese. どうぞ！",
    )

    fun load(context: Context): ReminderSettings {
        val p = context.getSharedPreferences("sakura_reminder", Context.MODE_PRIVATE)
        return ReminderSettings(p.getBoolean("enabled", false), p.getInt("hour", 19), p.getInt("minute", 0))
    }

    fun save(context: Context, settings: ReminderSettings) {
        context.getSharedPreferences("sakura_reminder", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", settings.enabled).putInt("hour", settings.hour).putInt("minute", settings.minute).apply()
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, REQUEST, Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Sets the alarm for the next occurrence, or cancels it when reminders are off. */
    fun apply(context: Context, settings: ReminderSettings) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.cancel(pending(context))
        if (!settings.enabled) return
        val at = ReminderTime.nextTrigger(System.currentTimeMillis(), settings.hour, settings.minute)
        runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context)) }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Study reminder", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A daily reminder to study Japanese"
            },
        )
    }

    fun notificationsAllowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Shows the reminder, unless the learner already studied today. */
    @SuppressLint("MissingPermission") // checked with areNotificationsEnabled() above the notify call
    fun show(context: Context, force: Boolean = false) {
        val store = ProgressStore(context)
        val today = LocalDate.now().toEpochDay()
        val p = store.progress
        if (!force && p.lastActiveDay == today) return
        if (!notificationsAllowed(context)) return
        ensureChannel(context)
        val due = Rules.dueItems(p, today).size
        val text = if (due > 0) "$due item${if (due == 1) "" else "s"} due for review. ${messages[(today % messages.size).toInt()]}"
        else messages[(today % messages.size).toInt()]
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_sakura)
            .setContentTitle("Sakura Japanese")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION, notification) }
    }
}

/** Fires at the chosen time: shows the reminder and sets the alarm for the next day. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val settings = Reminders.load(context)
        if (!settings.enabled) return
        Reminders.show(context)
        Reminders.apply(context, settings)
    }
}

/** Alarms are lost when the phone restarts, so they are set again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) Reminders.apply(context, Reminders.load(context))
    }
}
