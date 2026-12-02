package kz.arslan.planner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime

/** Срабатывает, когда наступило время напоминания */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getIntExtra("id", -1)
        if (id == ReminderScheduler.TEST_ID) {
            Notifications.showTest(ctx)
            return
        }
        val task = TaskStore.load(ctx).find { it.id == id } ?: return
        val alreadyDone = doneKey(task.id, LocalDate.now()) in TaskStore.loadDone(ctx)
        if (!alreadyDone) Notifications.show(ctx, task)
        // ставим следующее напоминание (для повторяющихся задач)
        ReminderScheduler.schedule(ctx, task, LocalDateTime.now().plusSeconds(30))
    }
}

/** После перезагрузки телефона Android стирает будильники — ставим их заново */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        ReminderScheduler.rescheduleAll(ctx)
    }
}
