package com.looker.droidify.utility.notifications

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.looker.droidify.MainActivity
import com.looker.droidify.R
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.utility.common.Constants

/**
 * A new OpenStore version was found on GitHub. Opening the notification leads to the self-update
 * page with the versions and the release notes.
 */
fun selfUpdateAvailableNotification(
    context: Context,
    release: SelfUpdateRelease,
): Notification = NotificationCompat
    .Builder(context, Constants.NOTIFICATION_CHANNEL_SELF_UPDATE)
    .setSmallIcon(R.drawable.ic_new_releases)
    .setContentTitle(context.getString(R.string.self_update_notification_title))
    .setContentText(
        context.getString(
            R.string.self_update_notification_text,
            release.tagName.removePrefix("v"),
        ),
    )
    .setAutoCancel(true)
    .setContentIntent(
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_SELF_UPDATE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ),
    )
    .build()
