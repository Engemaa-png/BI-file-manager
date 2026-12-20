package com.engemaa.fileflow.app.automation

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.engemaa.fileflow.app.MainActivity
import com.engemaa.fileflow.app.R

/**
 * The notification a rule can send.
 *
 * One channel, made the first time it is needed. Nothing is queued and nothing
 * retries: if notifications are not allowed, the rule's own result sheet says the
 * notification could not be shown, which is more honest than a silent drop.
 */
object AutomationNotifications {

    const val CHANNEL_ID = "automation"

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun show(
        context: Context,
        title: String,
        text: String,
        runId: String? = null,
    ): Boolean {
        if (!allowed(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager.getNotificationChannel(CHANNEL_ID) == null
        ) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.section_automations),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = context.getString(R.string.automation_channel_description) },
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            // Tapping it opens the app; the run it is about is named in the extra so the
            // screen can open that run rather than the top of the list.
            .setContentIntent(opening(context, runId))
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (error: Exception) {
            false
        }
    }

    /** Where a tap goes: the app, carrying the run it was about. */
    private fun opening(context: Context, runId: String?): android.app.PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_RUN_ID, runId)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return android.app.PendingIntent.getActivity(
            context,
            runId?.hashCode() ?: 0,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** The extra a notification carries: the run whose page should open. */
    const val EXTRA_RUN_ID = "automation-run-id"

    private const val NOTIFICATION_ID = 4101
}
