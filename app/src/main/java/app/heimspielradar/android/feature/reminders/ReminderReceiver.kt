package app.heimspielradar.android.feature.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.heimspielradar.android.core.domain.model.MatchReminder

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val matchId = intent.getIntExtra(EXTRA_MATCH_ID, INVALID_MATCH_ID)
        if (matchId == INVALID_MATCH_ID) return

        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Basketballspiel" }
        val venueName = intent.getStringExtra(EXTRA_VENUE_NAME)
        val kickoffLabel = intent.getStringExtra(EXTRA_KICKOFF_LABEL).orEmpty()

        NotificationHelper.showTipoffNotification(
            context = context,
            matchId = matchId,
            title = title,
            venueName = venueName,
            kickoffLabel = kickoffLabel,
        )
    }

    companion object {
        private const val INVALID_MATCH_ID: Int = -1
        const val ACTION_SHOW_TIPOFF_REMINDER: String =
            "app.heimspielradar.android.action.SHOW_TIPOFF_REMINDER"
        const val EXTRA_MATCH_ID: String = "extra_match_id"
        const val EXTRA_TITLE: String = "extra_title"
        const val EXTRA_VENUE_NAME: String = "extra_venue_name"
        const val EXTRA_KICKOFF_LABEL: String = "extra_kickoff_label"

        fun createIntent(context: Context, reminder: MatchReminder): Intent =
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SHOW_TIPOFF_REMINDER
                putExtra(EXTRA_MATCH_ID, reminder.matchId)
                putExtra(EXTRA_TITLE, reminder.title)
                putExtra(EXTRA_VENUE_NAME, reminder.venueName)
                putExtra(EXTRA_KICKOFF_LABEL, reminder.kickoffLabel)
            }

        fun createCancelIntent(context: Context, matchId: Int): Intent =
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SHOW_TIPOFF_REMINDER
                putExtra(EXTRA_MATCH_ID, matchId)
            }
    }
}
