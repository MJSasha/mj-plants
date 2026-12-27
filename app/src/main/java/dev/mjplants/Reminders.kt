package dev.mjplants

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.ZonedDateTime
import kotlin.concurrent.thread

private const val CHANNEL = "daily-care"
private const val NOTICE = 41
private const val ALARM = "dev.mjplants.DAILY_CARE"
const val TODAY = "dev.mjplants.OPEN_TODAY"

fun notificationsAvailable(context: Context): Boolean {
    val service = context.getSystemService(NotificationManager::class.java)
    return service.areNotificationsEnabled() &&
        service.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

private fun careIntent(context: Context) = Intent(context, CareReceiver::class.java).setAction(ALARM)

fun hasCareAlarm(context: Context) = PendingIntent.getBroadcast(
    context, NOTICE, careIntent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
) != null

fun scheduleCare(context: Context, garden: Garden) {
    val manager = context.getSystemService(AlarmManager::class.java)
    val intent = PendingIntent.getBroadcast(context, NOTICE, careIntent(context),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val now = ZonedDateTime.now()
    val next = garden.nextReminder(now)
    if (next == null || garden.plants.schedule().none { it.date <= now.toLocalDate() }) {
        NotificationManagerCompat.from(context).cancel(NOTICE)
    }
    if (next == null) manager.cancel(intent)
    else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), intent)
}

class CareReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as PlantsApp
        thread(name = "MJ Plants reminders") {
            try {
                app.store.update { garden ->
                    val now = ZonedDateTime.now()
                    val today = now.toLocalDate()
                    val due = garden.plants.schedule().filter { it.date <= today }
                    if (intent.action == ALARM && garden.reminders && today != garden.sentOn &&
                        now.toLocalTime() >= garden.time && due.isNotEmpty() && notifyCare(app, due)
                    ) garden.copy(sentOn = today) else garden
                }
            } catch (e: Exception) {
                android.util.Log.e("MJPlants", "Cannot update care reminder", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun notifyCare(context: Context, tasks: List<Task>): Boolean {
        val service = context.getSystemService(NotificationManager::class.java)
        service.createNotificationChannel(
            NotificationChannel(CHANNEL, "План ухода", NotificationManager.IMPORTANCE_DEFAULT)
        )
        if (!notificationsAvailable(context)) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val open = PendingIntent.getActivity(context, NOTICE, Intent(context, MainActivity::class.java)
            .setAction(TODAY).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
        val message = tasks.take(5).joinToString("\n") { "${it.plant.name} · ${it.care.label}" }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Уход на сегодня · ${tasks.size.tasksLabel()}")
            .setContentText(message.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open).setAutoCancel(true).build()
        service.notify(NOTICE, notification)
        return true
    }
}
