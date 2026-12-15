package com.rica.medtracker

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import java.util.Calendar

object Reminders {
    private fun pending(context: Context, medId: Int, idx: Int, flags: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra("med", medId).putExtra("idx", idx)
        return PendingIntent.getBroadcast(context, medId * 10 + idx, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun showApp(context: Context) = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )

    private fun setAt(context: Context, millis: Long, p: PendingIntent) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        try {
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(millis, showApp(context)), p)
        } catch (e: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, p)
        }
    }

    fun cancel(context: Context, medId: Int) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        for (i in 0 until 10) {
            pending(context, medId, i, PendingIntent.FLAG_NO_CREATE)?.let { alarms.cancel(it); it.cancel() }
        }
    }

    fun scheduleAll(context: Context) {
        val store = Store(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        store.medicines().forEach { med ->
            cancel(context, med.id)
            if (!store.isActive(med)) return@forEach
            med.times.take(10).forEachIndexed { i, t ->
                val next = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, t / 60)
                    set(Calendar.MINUTE, t % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                }
                setAt(context, next.timeInMillis, pending(context, med.id, i, PendingIntent.FLAG_UPDATE_CURRENT)!!)
            }
        }
    }

    fun later(context: Context, medId: Int, idx: Int, delayMs: Long, test: Boolean) {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra("med", medId).putExtra("idx", idx)
            .putExtra("later", true).putExtra("test", test)
        val code = (if (test) 20000 else 10000) + medId * 10 + idx
        val p = PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        setAt(context, System.currentTimeMillis() + delayMs, p)
    }

    fun dismiss(context: Context, medId: Int, idx: Int) {
        context.getSystemService(NotificationManager::class.java).cancel(medId * 10 + idx)
    }

    fun notify(context: Context, med: Medicine, idx: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("meds_alarm", "Medicine alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600, 400, 600)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        val id = med.id * 10 + idx
        val screen = PendingIntent.getActivity(
            context, id,
            Intent(context, ReminderActivity::class.java)
                .putExtra("med", med.id).putExtra("idx", idx)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val low = if (med.stock <= 2) " Only ${med.stock} in stock." else ""
        manager.notify(id, Notification.Builder(context, "meds_alarm")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Time for ${med.name}")
            .setContentText(med.how + low)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(screen)
            .setFullScreenIntent(screen, true)
            .setAutoCancel(true)
            .build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        val med = store.get(intent.getIntExtra("med", -1))
        val idx = intent.getIntExtra("idx", 0)
        val test = intent.getBooleanExtra("test", false)
        if (med != null && (test || (store.isActive(med) && store.takenToday(med.id) < idx + 1))) {
            Reminders.notify(context, med, idx)
        }
        if (!intent.getBooleanExtra("later", false)) Reminders.scheduleAll(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Reminders.scheduleAll(context)
    }
}
