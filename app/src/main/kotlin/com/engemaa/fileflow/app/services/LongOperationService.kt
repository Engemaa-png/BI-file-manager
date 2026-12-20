package com.engemaa.fileflow.app.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.engemaa.fileflow.app.R

/**
 * Keeps a long operation alive while he is somewhere else.
 *
 * Android stops the work of an app it can no longer see unless the app is in the foreground
 * on purpose, and the way to say that is a foreground service with a notification: the
 * notification is not decoration, it is the price of the work being allowed to continue.
 *
 * It says what is running, so a notification he did not expect is one he can account for, and
 * it is low importance with no sound, because a copy he started is not news.
 */
class LongOperationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val label = intent?.getStringExtra(EXTRA_LABEL)
        val detail = intent?.getStringExtra(EXTRA_DETAIL)
        val notification = notification(this, label, detail)
        // The call that makes the service foreground has to happen before the work goes on,
        // and posting it again is how the line under the title is kept up to date.
        startForeground(NOTIFICATION_ID, notification)
        return START_NOT_STICKY
    }

    companion object {
        const val CHANNEL_ID = "long-operations"
        const val NOTIFICATION_ID = 4101
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_DETAIL = "detail"

        /** Starts, or updates, the notification for the operation that is running. */
        fun show(
            context: Context,
            @androidx.annotation.StringRes labelRes: Int?,
            arg: String?,
            detail: String?,
        ) {
            // The title is the operation in the language that is on, so it is written here,
            // where there is a Context, rather than kept as a word in the state.
            val label = when {
                labelRes == null -> null
                arg == null -> context.getString(labelRes)
                else -> context.getString(labelRes, arg)
            }
            val intent = Intent(context, LongOperationService::class.java)
                .putExtra(EXTRA_LABEL, label)
                .putExtra(EXTRA_DETAIL, detail)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        /** Takes the notification away when there is nothing left running. */
        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, LongOperationService::class.java)) }
        }

        private fun notification(context: Context, label: String?, detail: String?) =
            NotificationCompat.Builder(context, channel(context))
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(
                    LongOperationPolicy.title(label, context.getString(R.string.notif_working)),
                )
                .setContentText(
                    LongOperationPolicy.detail(
                        detail,
                        context.getString(R.string.notif_keeps_working),
                    ),
                )
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

        /** The channel, made the first time it is needed. */
        private fun channel(context: Context): String {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java)
                if (manager != null && manager.getNotificationChannel(CHANNEL_ID) == null) {
                    manager.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_ID,
                            context.getString(R.string.notif_channel),
                            NotificationManager.IMPORTANCE_LOW,
                        ).apply {
                            description = context.getString(R.string.notif_channel_description)
                            setSound(null, null)
                        },
                    )
                }
            }
            return CHANNEL_ID
        }

        /** Whether he will see the notification at all. The work goes on either way. */
        fun visible(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
