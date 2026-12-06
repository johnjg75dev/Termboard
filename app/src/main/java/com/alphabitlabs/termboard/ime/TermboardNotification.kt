package com.alphabitlabs.termboard.ime

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.alphabitlabs.termboard.MainActivity
import com.alphabitlabs.termboard.R

/**
 * The optional ongoing notification, now a keyboard **toggle**.
 *
 * Tapping the notification (or its Show/Hide action) talks to the running
 * [TermboardIME] service: it hides the keyboard when it is up, and shows it when
 * it is down. When no editor at all is connected — the remote-support case, where
 * the app under control has no text field to tap — the IME opens the built-in type
 * pad instead, so there is still somewhere to type and copy from.
 *
 * The title/icon reflect the current state, and the notification is silent and
 * ongoing so it never nags.
 */
object TermboardNotification {

    private const val CHANNEL_ID = "termboard_keyboard"
    private const val NOTIFICATION_ID = 42

    fun show(context: Context, keyboardVisible: Boolean = false) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
                setShowBadge(false)
            },
        )

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        // Toggle: handled by the IME service itself (no activity launch, so the
        // field the user was in keeps focus and the keyboard just appears).
        val toggle = PendingIntent.getService(
            context,
            0,
            Intent(context, TermboardIME::class.java)
                .setAction(TermboardIME.ACTION_TOGGLE_KEYBOARD),
            flags,
        )

        // Escape hatch for hosts without any focusable text field.
        val typePad = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_TYPEPAD, true),
            flags,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(
                if (keyboardVisible) R.drawable.ic_keyboard_arrow_down_24dp
                else R.drawable.ic_keyboard_arrow_up_24dp,
            )
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(
                context.getString(
                    if (keyboardVisible) R.string.notification_keyboard_visible
                    else R.string.notification_keyboard_hidden,
                ),
            )
            .setContentIntent(toggle)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(
                0,
                context.getString(
                    if (keyboardVisible) R.string.notification_action_hide
                    else R.string.notification_action_show,
                ),
                toggle,
            )
            .addAction(0, context.getString(R.string.notification_action_typepad), typePad)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted — silently skip.
        }
    }

    fun hide(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        manager.cancel(NOTIFICATION_ID)
    }
}
