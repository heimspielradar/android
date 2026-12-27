package app.heimspielradar.android.feature.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.heimspielradar.android.BuildConfig
import app.heimspielradar.android.R

object NotificationHelper {
    const val CHANNEL_ID: String = "tipoff_reminders"
    private const val CHANNEL_NAME: String = "Spiel-Erinnerungen"
    private const val CHANNEL_DESCRIPTION: String =
        "Erinnerungen vor dem Tip-off deiner gespeicherten Basketballspiele"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showTipoffNotification(
        context: Context,
        matchId: Int,
        title: String,
        venueName: String?,
        kickoffLabel: String,
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val deepLinkUri = Uri.parse("${BuildConfig.WEB_BASE_URL}/matches/$matchId")
        val contentIntent = Intent(Intent.ACTION_VIEW, deepLinkUri).apply {
            `package` = context.packageName
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            matchId,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val contentText = listOfNotNull(
            kickoffLabel.takeIf { it.isNotBlank() },
            venueName?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("🏀 $title")
            .setContentText(contentText.ifBlank { "Tip-off steht bevor" })
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    contentText.ifBlank { "Tip-off steht bevor" },
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(matchId, notification)
        }
    }
}
