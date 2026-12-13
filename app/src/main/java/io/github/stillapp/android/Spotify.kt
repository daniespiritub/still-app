// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent

/** What Still knows about Spotify's player at a given moment. */
data class Snapshot(
    val track: AdClassifier.Track,
    val playing: Boolean,
    val state: Int,
    /** Identifies Spotify's media session: a restarted Spotify has a new one. */
    val session: Int,
    val at: Long = SystemClock.elapsedRealtime(),
) {
    val isAd: Boolean get() = AdClassifier.isAd(track)
}

object Spotify {
    const val PKG = "com.spotify.music"

    fun installed(ctx: Context): Boolean = runCatching {
        ctx.packageManager.getPackageInfo(PKG, 0); true
    }.getOrDefault(false)

    /** Spotify's media-button receiver, looked up rather than hard-coded. */
    private fun mediaButtonReceiver(ctx: Context): ComponentName? {
        val probe = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(PKG)
        val found = ctx.packageManager.queryBroadcastReceivers(probe, PackageManager.MATCH_ALL).firstOrNull()
        return found?.activityInfo?.let { ComponentName(it.packageName, it.name) }
    }

    /**
     * Presses PLAY on Spotify's media-button receiver, the way a headset button
     * wakes it. Works even after a force-stop (which cancels the PendingIntent
     * Spotify registered with the system media-key dispatcher).
     */
    fun pressPlay(ctx: Context): Boolean {
        val cn = mediaButtonReceiver(ctx) ?: return false
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val i = Intent(Intent.ACTION_MEDIA_BUTTON)
                .setComponent(cn)
                .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES or Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(now, now, action, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
            ctx.sendBroadcast(i)
        }
        return true
    }

    /** Last resort: opens Spotify's own screen (it then resumes on PLAY). */
    fun openApp(ctx: Context): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(PKG) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching { ctx.startActivity(i); true }.getOrDefault(false)
    }

    // Shell commands (need Shizuku or root).
    const val STOP = "am force-stop $PKG"
    // A fresh temporary allowance lets the restarted Spotify start its playback
    // service from the background; Android only grants it when the entry is new.
    const val ALLOWANCE = "cmd deviceidle tempwhitelist -r $PKG >/dev/null 2>&1; " +
        "cmd deviceidle tempwhitelist -d 30000 $PKG >/dev/null 2>&1"
    const val PLAY = "cmd media_session dispatch play"
    const val MUTE = "cmd appops set $PKG PLAY_AUDIO ignore"
    const val UNMUTE = "cmd appops set $PKG PLAY_AUDIO allow"
    const val BACKGROUND_STATE = "cmd appops get $PKG RUN_ANY_IN_BACKGROUND"
    const val BACKGROUND_ALLOW = "cmd appops set $PKG RUN_ANY_IN_BACKGROUND allow"
}
