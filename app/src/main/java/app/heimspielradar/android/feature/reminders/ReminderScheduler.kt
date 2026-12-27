package app.heimspielradar.android.feature.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.MatchReminder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun schedule(reminder: MatchReminder, nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        if (reminder.triggerAtEpochMs <= nowEpochMs) return false

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        NotificationHelper.ensureChannel(context)

        val pendingIntent = buildPendingIntent(
            matchId = reminder.matchId,
            reminder = reminder,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return false

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            reminder.triggerAtEpochMs,
            pendingIntent,
        )
        return true
    }

    fun cancel(matchId: Int) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildPendingIntent(
            matchId = matchId,
            reminder = null,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun rescheduleAll(
        reminders: List<MatchReminder>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        reminders
            .filter { it.triggerAtEpochMs > nowEpochMs }
            .forEach { reminder -> schedule(reminder, nowEpochMs) }
    }

    private fun buildPendingIntent(
        matchId: Int,
        reminder: MatchReminder?,
        flags: Int,
    ): PendingIntent? {
        val intent = if (reminder != null) {
            ReminderReceiver.createIntent(context, reminder)
        } else {
            ReminderReceiver.createCancelIntent(context, matchId)
        }
        return PendingIntent.getBroadcast(context, matchId, intent, flags)
    }

    companion object {
        const val OFFSET_1_HOUR: Int = 60
        const val OFFSET_2_HOURS: Int = 120
        const val OFFSET_1_DAY: Int = 1440

        val OFFSET_OPTIONS: List<Int> = listOf(
            OFFSET_1_HOUR,
            OFFSET_2_HOURS,
            OFFSET_1_DAY,
        )

        private val BERLIN_ZONE: ZoneId = ZoneId.of("Europe/Berlin")
        private val GERMAN_DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("EE, dd.MM.", Locale.GERMAN)

        fun computeTriggerAtEpochMs(
            kickoffDate: String?,
            kickoffTime: String?,
            offsetMinutes: Int,
        ): Long? {
            if (kickoffDate.isNullOrBlank() || kickoffTime.isNullOrBlank()) return null
            return runCatching {
                val date = LocalDate.parse(kickoffDate.trim())
                val time = LocalTime.parse(kickoffTime.trim())
                ZonedDateTime.of(date, time, BERLIN_ZONE)
                    .minusMinutes(offsetMinutes.toLong())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }

        fun buildReminder(match: Match, offsetMinutes: Int): MatchReminder? {
            val triggerAtEpochMs = computeTriggerAtEpochMs(
                kickoffDate = match.kickoffDate,
                kickoffTime = match.kickoffTime,
                offsetMinutes = offsetMinutes,
            ) ?: return null

            val formattedDate = match.kickoffDate?.let { raw ->
                runCatching { LocalDate.parse(raw.trim()).format(GERMAN_DATE_FORMATTER) }
                    .getOrDefault(raw)
            }.orEmpty()
            val formattedTime = match.kickoffTime?.takeIf { it.isNotBlank() }?.let { "$it Uhr" }.orEmpty()
            val kickoffLabel = listOf(formattedDate, formattedTime)
                .filter { it.isNotBlank() }
                .joinToString(" · ")

            return MatchReminder(
                matchId = match.id,
                offsetMinutes = offsetMinutes,
                triggerAtEpochMs = triggerAtEpochMs,
                title = "${match.homeTeam.name} vs ${match.guestTeam.name}",
                venueName = match.venue?.name,
                kickoffLabel = kickoffLabel,
            )
        }

        fun offsetLabel(offsetMinutes: Int): String = when (offsetMinutes) {
            OFFSET_1_HOUR -> "1 Std."
            OFFSET_2_HOURS -> "2 Std."
            OFFSET_1_DAY -> "1 Tag"
            else -> "$offsetMinutes Min."
        }
    }
}
