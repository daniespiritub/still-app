// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService

/**
 * Notification access is what Android requires before an app may read other
 * apps' media sessions. Still does not read notifications: it only follows
 * Spotify's session and hands each change to the [Engine]. Android keeps this
 * service bound for as long as the access is granted, and rebinds it after a
 * crash or a reboot, so no extra foreground service is needed.
 */
class AdWatcherService : NotificationListenerService() {
    private val main = Handler(Looper.getMainLooper())
    private var sessions: MediaSessionManager? = null
    @Volatile private var controller: MediaController? = null
    private val engine get() = (application as StillApp).engine

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        attach(list.orEmpty())
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() {
            detach()
            engine.onSession(false, 0)
        }
    }

    override fun onListenerConnected() {
        // Lets the engine press play on Spotify's session directly (no shell round trip).
        engine.playNow = { controller?.let { runCatching { it.transportControls.play(); true }.getOrDefault(false) } ?: false }
        val msm = getSystemService(MediaSessionManager::class.java)
        sessions = msm
        val me = ComponentName(this, AdWatcherService::class.java)
        runCatching {
            msm.addOnActiveSessionsChangedListener(sessionsListener, me, main)
            attach(msm.getActiveSessions(me))
        }.onFailure { engine.log.add("Impossibile leggere le sessioni multimediali: ${it.message}", true) }
        engine.onWatching(true)
    }

    override fun onListenerDisconnected() {
        runCatching { sessions?.removeOnActiveSessionsChangedListener(sessionsListener) }
        detach()
        engine.onWatching(false)
        // Ask Android to bind again (e.g. after the system killed the process).
        requestRebind(ComponentName(this, AdWatcherService::class.java))
    }

    private fun attach(list: List<MediaController>) {
        val spotify = list.firstOrNull { it.packageName == Spotify.PKG }
        if (spotify?.sessionToken == controller?.sessionToken) {
            if (spotify != null) publish()
            return
        }
        detach()
        if (spotify == null) {
            engine.onSession(false, 0)
            return
        }
        controller = spotify
        spotify.registerCallback(callback, main)
        engine.onSession(true, spotify.sessionToken.hashCode())
        publish()
    }

    private fun detach() {
        controller?.unregisterCallback(callback)
        controller = null
    }

    private fun publish() {
        val c = controller ?: return
        val m = c.metadata
        val st = c.playbackState
        val track = AdClassifier.Track(
            mediaId = m?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),
            title = m?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: m?.description?.title?.toString(),
            artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            adFlag = m?.getLong(AdClassifier.KEY_ADVERTISEMENT) ?: 0L,
            durationMs = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
        )
        val state = st?.state ?: PlaybackState.STATE_NONE
        val keys = m?.keySet()?.sorted()?.joinToString(",").orEmpty()
        val art = (m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART))?.let { b ->
            val side = 320
            if (b.width <= side && b.height <= side) b
            else android.graphics.Bitmap.createScaledBitmap(b, side, side * b.height / b.width.coerceAtLeast(1), true)
        }
        engine.onSnapshot(Snapshot(track, state == PlaybackState.STATE_PLAYING, state, c.sessionToken.hashCode()), keys, art)
    }
}
