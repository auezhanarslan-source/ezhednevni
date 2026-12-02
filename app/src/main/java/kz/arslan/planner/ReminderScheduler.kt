package kz.arslan.planner

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Ставит «будильники» системы Android, которые срабатывают даже при закрытом приложении */
object ReminderScheduler {
    const val TEST_ID = 999_999

    /** Тестовое уведомление через 10 секунд — проверка, что телефон не блокирует напоминания */
    fun scheduleTest(ctx: Context) {
        setAlarm(ctx, System.currentTimeMillis() + 10_000L, pendingIntent(ctx, TEST_ID))
    }

    private fun setAlarm(ctx: Context, millis: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }

    /** Ближайшее время напоминания после момента [now], или null если больше не нужно */
    fun nextTrigger(task: Task, now: LocalDateTime): LocalDateTime? {
        if (!task.remind) return null
        return when (task.repeat) {
            Repeat.NONE -> {
                val t = LocalDateTime.of(task.date, task.time)
                if (t.isAfter(now)) t else null
            }
            Repeat.DAILY -> {
                val start = if (task.date.isAfter(now.toLocalDate())) task.date else now.toLocalDate()
                var t = LocalDateTime.of(start, task.time)
                if (!t.isAfter(now)) t = t.plusDays(1)
                while (t.toLocalDate() in task.skips) t = t.plusDays(1)   // перенесённые дни пропускаем
                t
            }
            Repeat.WEEKLY -> {
                var t = LocalDateTime.of(task.date, task.time)
                if (t.isBefore(now)) {
                    val weeks = ChronoUnit.WEEKS.between(task.date, now.toLocalDate())
                    t = t.plusWeeks(weeks)
                }
                while (!t.isAfter(now) || t.toLocalDate() in task.skips) t = t.plusWeeks(1)
                t
            }
        }
    }

    private fun pendingIntent(ctx: Context, taskId: Int): PendingIntent {
        val intent = Intent(ctx, ReminderReceiver::class.java).putExtra("id", taskId)
        return PendingIntent.getBroadcast(
            ctx, taskId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(ctx: Context, task: Task, now: LocalDateTime = LocalDateTime.now()) {
        cancel(ctx, task.id)
        val next = nextTrigger(task, now) ?: return
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setAlarm(ctx, millis, pendingIntent(ctx, task.id))
    }

    fun cancel(ctx: Context, taskId: Int) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pendingIntent(ctx, taskId))
    }

    fun rescheduleAll(ctx: Context) {
        TaskStore.load(ctx).forEach { schedule(ctx, it) }
    }
}
