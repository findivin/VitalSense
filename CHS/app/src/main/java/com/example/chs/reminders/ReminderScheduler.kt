package com.example.chs.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.chs.CHSApplication
import com.example.chs.MainActivity
import com.example.chs.R
import com.example.chs.data.UserPreferencesRepository
import com.example.chs.domain.Reminder
import com.example.chs.domain.nextReminder
import com.example.chs.model.Metric
import java.time.ZonedDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val FIRE = "com.example.chs.DAILY_REMINDER"
private const val EXTRA_MINUTE = "minute"
private const val EXTRA_METRIC = "metric"
const val OPEN_REMINDER = "com.example.chs.OPEN_REMINDER"
const val REMINDER_CHANNEL = "measurements_daily"

fun Intent.reminderMetric(): Metric? =
    Metric.entries.firstOrNull { it.name == getStringExtra(EXTRA_METRIC) }

fun Context.notificationsAllowed(): Boolean {
    val manager = getSystemService(NotificationManager::class.java)
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(REMINDER_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

/** Un singur temporizator pentru următoarea oră activă a fiecărui parametru. */
class ReminderScheduler(
    private val context: Context,
    private val preferences: UserPreferencesRepository,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    // Operațiile continuă și dacă utilizatorul iese imediat din Setări.
    private fun enqueue(finished: () -> Unit = {}, block: suspend () -> Unit) {
        scope.launch {
            try {
                lock.withLock { block() }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("Reminders", "Nu s-a putut actualiza programul", e)
            } finally {
                finished()
            }
        }
    }

    fun update(old: Reminder?, new: Reminder?) = enqueue {
        val metric = (old ?: requireNotNull(new)).metric
        preferences.updateReminder(old, new)
        val list = preferences.reminders.first()
        if (list.none { it.metric == metric && it.enabled }) notifications.cancel(metric.notificationId)
        schedule(metric, list)
    }

    fun refresh(intent: Intent? = null, finished: () -> Unit = {}) = enqueue(finished) {
        val list = preferences.reminders.first()
        if (intent?.action == FIRE) {
            val metric = intent.reminderMetric() ?: return@enqueue
            val minute = intent.getIntExtra(EXTRA_MINUTE, -1)
            schedule(metric, list)
            if (list.any { it.metric == metric && it.minute == minute && it.enabled }) notifyUser(metric)
        } else {
            Metric.entries.forEach { schedule(it, list) }
        }
    }

    private val Metric.notificationId get() = when (this) {
        Metric.PULSE -> 101
        Metric.OXYGEN -> 102
    }

    private fun schedule(metric: Metric, list: List<Reminder>) {
        val next = list.nextReminder(metric, ZonedDateTime.now())
        val intent = Intent(context, ReminderReceiver::class.java).setAction(FIRE)
            .putExtra(EXTRA_METRIC, metric.name)
            .putExtra(EXTRA_MINUTE, next?.first?.minute ?: -1)
        val flags = PendingIntent.FLAG_IMMUTABLE or
            (if (next == null) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT)
        val alarm = PendingIntent.getBroadcast(context, metric.notificationId, intent, flags) ?: return
        if (next == null) {
            alarms.cancel(alarm)
            alarm.cancel()
            return
        }
        notifications.createNotificationChannel(
            NotificationChannel(REMINDER_CHANNEL, "Mementouri pentru măsurători", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val target = next.second.toInstant().toEpochMilli()
        if (alarms.canScheduleExactAlarms()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, alarm)
                return
            } catch (_: SecurityException) {
                // Accesul special poate fi retras din setările Android.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, alarm)
    }

    private fun notifyUser(metric: Metric) {
        if (!context.notificationsAllowed()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = Intent(context, MainActivity::class.java)
            .setAction(OPEN_REMINDER)
            .putExtra(EXTRA_METRIC, metric.name)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(context, metric.notificationId, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = when (metric) {
            Metric.PULSE -> "E timpul să îți măsori pulsul"
            Metric.OXYGEN -> "E timpul să îți măsori oxigenul (SpO₂)"
        }
        notifications.notify(metric.notificationId, Notification.Builder(context, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(title)
            .setContentText("Atinge pentru a alege telefonul sau VitalSense.")
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            FIRE, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            else -> return
        }
        val scheduler = (context.applicationContext as CHSApplication).container.reminders
        val pending = goAsync()
        scheduler.refresh(intent, pending::finish)
    }
}
