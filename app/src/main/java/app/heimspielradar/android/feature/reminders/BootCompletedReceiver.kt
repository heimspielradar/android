package app.heimspielradar.android.feature.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.heimspielradar.android.core.data.MatchesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootReceiverEntryPoint {
        fun matchesRepository(): MatchesRepository
        fun reminderScheduler(): ReminderScheduler
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            BootReceiverEntryPoint::class.java,
        )
        val repository = entryPoint.matchesRepository()
        val scheduler = entryPoint.reminderScheduler()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val reminders = repository.getAllReminders()
                val futureReminders = reminders.filter { it.triggerAtEpochMs > now }
                scheduler.rescheduleAll(futureReminders, now)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
