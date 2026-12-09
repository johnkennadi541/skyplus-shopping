package com.skyplus.shopping.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.skyplus.shopping.MainActivity
import com.skyplus.shopping.R

/**
 * Chat notifications that reach the lock screen.
 *
 * Two decisions worth knowing:
 *
 * - **The channel is created once, at IMPORTANCE_HIGH.** Android will not let an app raise a
 *   channel's importance afterwards, so creating it at LOW "and fixing it later" means the user has
 *   to uninstall to get a loud notification back.
 * - **Every notification carries VISIBILITY_PUBLIC**, so the lock screen shows the sender and the
 *   message. Without it a locked phone shows "1 new message" and nothing else, which is the whole
 *   reason someone wanted the notification.
 */
object ChatNotifications {

    const val CHANNEL_ID = "skyplus_chat"

    private const val NOTIFICATION_ID = 4201

    /** True when the user has allowed notifications, on every Android version. */
    fun canPost(context: Context): Boolean {
        val allowedByUser = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return allowedByUser && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Creates the channel. Safe to call on every start; Android ignores a repeat. */
    fun ensureChannel(context: Context, sound: String = "default") {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_chat),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_chat_description)
            enableVibration(true)
            enableLights(true)
            // The user's choice in Profile. "silent" still posts - it just does not make a sound,
            // which is different from not notifying at all.
            if (sound == "silent") {
                setSound(null, null)
            } else {
                setSound(
                    android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .build()
                )
            }
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Posts one notification for the newest incoming message.
     *
     * @param sender the other person's name
     * @param preview the message text, or a description of the media
     */
    fun postMessage(context: Context, sender: String, preview: String) {
        if (!canPost(context)) return

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle(sender.ifBlank { context.getString(R.string.app_name) })
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    fun clear(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }
}
