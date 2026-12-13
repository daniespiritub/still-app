// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

/**
 * Still's own notice that its helper (a process with wireless-debugging
 * rights) is running, with a button to stop it. It stays while the helper
 * runs; the same state and button are also in the app.
 */
object HelperNotice {
    private const val CHANNEL = "helper"
    private const val ID = 2

    fun show(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.helper_channel), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getBroadcast(
            ctx, 0, Intent(ctx, StopHelper::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.helper_title))
            .setContentText(ctx.getString(R.string.helper_text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(ctx.getString(R.string.helper_text)))
            .setContentIntent(open)
            .addAction(0, ctx.getString(R.string.helper_stop), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        runCatching { nm.notify(ID, n) }
    }

    fun hide(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(ID)
    }

    /** Matches the notice to whether a helper answers right now. */
    fun sync(ctx: Context, running: Boolean) = if (running) show(ctx) else hide(ctx)

    /** The notice's "Stop" button. */
    class StopHelper : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pending = goAsync()
            (context.applicationContext as StillApp).engine.stopHelper { pending.finish() }
        }
    }
}
