package kz.arslan.planner

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

object Notifications {
    private const val CHANNEL = "reminders"

    fun createChannel(ctx: Context) {
        val channel = NotificationChannel(
            CHANNEL, "Напоминания о задачах", NotificationManager.IMPORTANCE_HIGH
        )
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun show(ctx: Context, task: Task) =
        post(ctx, task.id, task.title, "Пора! Время: ${task.time}")

    fun showTest(ctx: Context) =
        post(ctx, ReminderScheduler.TEST_ID, "ТЕСТ ПРОЙДЕН", "Напоминания работают правильно")

    private fun post(ctx: Context, id: Int, title: String, text: String) {
        createChannel(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF5B8DEF.toInt()) // акцентный синий «Авроры»
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}
