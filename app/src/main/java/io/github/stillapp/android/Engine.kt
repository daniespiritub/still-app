// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import android.media.session.PlaybackState
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The decision-maker. It receives Spotify's player snapshots from
 * [AdWatcherService] and, during an ad, either restarts Spotify (which drops
 * the ad break Spotify holds in memory) or mutes Spotify until the ad ends.
 * All slow work runs on one background thread, one action at a time.
 */
class Engine(private val ctx: Context) {
    data class Ui(
        val enabled: Boolean = false,
        val watching: Boolean = false,
        val spotifySession: Boolean = false,
        val playing: Boolean = false,
        val title: String? = null,
        val artist: String? = null,
        /** Spotify's cover for what is playing, scaled down; null when Spotify gives none. */
        val art: android.graphics.Bitmap? = null,
        val ad: Boolean = false,
        val busy: Boolean = false,
        val muted: Boolean = false,
        val last: String? = null,
    )

    val settings = Settings(ctx)
    val log = DiagLog(ctx)
    private val worker = Executors.newSingleThreadScheduledExecutor { Thread(it, "still-engine") }
    private val audio = ctx.getSystemService(AudioManager::class.java)

    private val _ui = MutableStateFlow(Ui(enabled = settings.enabled))
    val ui: StateFlow<Ui> = _ui

    @Volatile private var latest: Snapshot? = null
    @Volatile private var sessionAlive = false
    @Volatile private var sessionId = 0
    @Volatile private var busy = false
    @Volatile private var inAdBreak = false
    @Volatile private var failuresInARow = 0
    @Volatile private var checkedBackground = false
    /** Presses play on Spotify's own media session, in-process (set by the watcher). */
    @Volatile var playNow: (() -> Boolean)? = null
    /** Woken by every new snapshot, so a skip reacts at once instead of polling. */
    private val wake = Object()

    // ---- input from the watcher -------------------------------------------------

    fun onWatching(connected: Boolean) {
        update { it.copy(watching = connected) }
        if (connected) worker.execute { restoreAfterCrash() }
    }

    fun onSession(alive: Boolean, id: Int) {
        if (busy) synchronized(wake) { wake.notifyAll() }
        sessionAlive = alive
        if (alive) sessionId = id
        // Spotify gone while Still held the music stream muted: never leave the phone silent.
        if (!alive && !busy && settings.mutedBy == "stream") worker.execute { unmute("Spotify si è chiuso") }
        update { it.copy(spotifySession = alive, playing = alive && it.playing) }
    }

    fun onSnapshot(s: Snapshot, metadataKeys: String, art: android.graphics.Bitmap? = _ui.value.art) {
        val wasAd = latest?.isAd == true
        latest = s
        if (busy) synchronized(wake) { wake.notifyAll() }
        update { it.copy(playing = s.playing, title = s.track.title, artist = s.track.artist, art = art, ad = s.isAd) }
        if (s.isAd && !wasAd) {
            log.add("Pubblicità: \"${s.track.title}\" (${AdClassifier.reason(s.track)}) · id=${s.track.mediaId} · ${s.track.durationMs / 1000}s · chiavi: $metadataKeys")
        }
        if (!settings.enabled || busy) return
        val adPlaying = s.isAd && (s.playing || s.state == PlaybackState.STATE_BUFFERING)
        when {
            adPlaying && !inAdBreak -> {
                inAdBreak = true
                worker.execute { handleAd(s) }
            }
            !s.isAd && s.playing && inAdBreak -> {
                inAdBreak = false
                worker.execute { unmute("annuncio finito") }
            }
        }
    }

    // ---- user actions -------------------------------------------------------------

    fun setEnabled(on: Boolean) {
        settings.enabled = on
        update { it.copy(enabled = on) }
        log.add(if (on) "Still attivato" else "Still disattivato")
        if (!on) worker.execute { unmute("disattivato") }
        else latest?.let { if (it.isAd) { inAdBreak = false; onSnapshot(it, "-") } }
    }

    /** Restarts Spotify on demand, to check that skipping works on this phone. */
    fun testRestart() {
        if (busy) return
        worker.execute {
            val sh = shell() ?: return@execute log.add("Per saltare serve il debug wireless, Shizuku o il root", true)
            val who = sh.run(Op.WHOAMI).out.ifBlank { "?" }
            log.add("Prova: riavvio di Spotify… (permessi: ${sh.id}, utente $who)")
            restart(sh, test = true, adMs = 0)
        }
    }

    fun shell(): Shell? = Shell.byId(settings.shell)?.takeIf { it.ready() }

    /**
     * The user stopped Still's helper (from the app or its notification): give
     * the sound back first, then stop using wireless debugging for skipping
     * until the user reconnects. Ads are muted meanwhile.
     */
    fun stopHelper(done: () -> Unit = {}) {
        worker.execute {
            try {
                if (settings.mutedBy == "spotify") unmute("assistente fermato")
                if (settings.shell == AdbShell.id) settings.shell = null
                AdbShell.stop()
                log.add("Assistente fermato: il salto è in pausa finché non lo ricolleghi")
            } finally {
                done()
            }
        }
    }

    // ---- ad handling ----------------------------------------------------------------

    private fun handleAd(s: Snapshot) {
        val sh = shell()
        val car = ctx.getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        when {
            sh == null -> muteForBreak("salto non disponibile: manca il permesso (debug wireless, Shizuku o root)")
            car -> muteForBreak("in auto il riavvio potrebbe interrompere Android Auto")
            failuresInARow >= 3 -> muteForBreak("gli ultimi salti non sono riusciti")
            else -> restart(sh, test = false, adMs = s.track.durationMs)
        }
    }

    private enum class Outcome { MUSIC, AD, NOTHING }

    private fun restart(sh: Shell, test: Boolean, adMs: Long) {
        busy = true
        update { it.copy(busy = true) }
        val t0 = SystemClock.elapsedRealtime()
        try {
            ensureBackgroundAllowed(sh)
            // Recorded first, so a crash mid-restart is undone at the next start.
            settings.mutedBy = "spotify"
            val oldSession = sessionId
            // Closing Spotify is what stops the ad, so it comes first.
            val stop = sh.run(Op.RESTART)
            if (stop.code != 0) log.add("Chiusura di Spotify non riuscita (${stop.code}): ${stop.out}", true)
            sessionAlive = false
            Spotify.pressPlay(ctx)
            // Spotify needs about half a second to boot: silence it meanwhile, in case
            // it comes back with the ad. The sound returns as soon as a song is loaded.
            sh.run(Op.MUTE).also { if (it.code != 0) log.add("Muto di Spotify non riuscito (${it.code}): ${it.out}", true) }
            val outcome = waitForPlayback(sh, oldSession)
            if (settings.mutedBy == "spotify") {
                sh.run(Op.UNMUTE)
                settings.mutedBy = null
            }
            val secs = (SystemClock.elapsedRealtime() - t0) / 1000.0
            val took = String.format(Locale.ITALY, "%.1f s", secs)
            when (outcome) {
                Outcome.MUSIC -> {
                    failuresInARow = 0
                    inAdBreak = false
                    if (!test) settings.count("skipped", ((adMs / 1000) - secs.toLong()).coerceAtLeast(0))
                    val title = latest?.track?.title.orEmpty()
                    log.add((if (test) "Prova riuscita" else "Pubblicità saltata") + ": musica ripresa in $took · \"$title\"")
                    update { it.copy(last = took) }
                }
                Outcome.AD -> {
                    log.add("Dopo il riavvio Spotify ha ripreso la pubblicità ($took): la silenzio", true)
                    muteForBreak("la pubblicità è tornata")
                }
                Outcome.NOTHING -> {
                    failuresInARow++
                    inAdBreak = false
                    if (!test) settings.count("failed")
                    log.add("Spotify non è ripartito entro ${took} (tentativo fallito n. $failuresInARow)", true)
                }
            }
        } finally {
            busy = false
            update { it.copy(busy = false) }
        }
    }

    /**
     * Kicks Spotify until it plays (or gives up), returning what it played. The
     * restarted Spotify loads the next song and then often just waits: as soon as
     * it shows a song (not an ad), Still presses play on its session and gives
     * the sound back, instead of waiting for the next timed kick.
     */
    private fun waitForPlayback(sh: Shell, oldSession: Int): Outcome {
        val start = SystemClock.elapsedRealtime()
        var nextKick = start + 1_200
        var openedApp = false
        var loaded = false
        while (SystemClock.elapsedRealtime() - start < 12_000) {
            val s = latest
            // Only the restarted Spotify counts: the old session may still report the ad.
            if (s != null && s.session != oldSession) {
                if (s.playing) return if (s.isAd) Outcome.AD else Outcome.MUSIC
                val waiting = s.state == PlaybackState.STATE_PAUSED || s.state == PlaybackState.STATE_BUFFERING
                if (!loaded && waiting && !s.isAd && !s.track.title.isNullOrBlank()) {
                    loaded = true
                    if (playNow?.invoke() != true) sh.run(Op.PLAY)
                    if (settings.mutedBy == "spotify") {
                        sh.run(Op.UNMUTE)
                        settings.mutedBy = null
                    }
                    nextKick = SystemClock.elapsedRealtime() + 200
                }
            }
            val now = SystemClock.elapsedRealtime()
            if (now >= nextKick) {
                if (!sessionAlive) Spotify.pressPlay(ctx)
                else if (playNow?.invoke() != true) sh.run(Op.PLAY)
                if (!openedApp && now - start > 6_000) {
                    openedApp = Spotify.openApp(ctx)
                    log.add("Spotify non partiva da solo: aperto in primo piano")
                }
                nextKick = now + if (loaded) 200 else 1_200
            }
            synchronized(wake) { wake.wait(30) }
        }
        return Outcome.NOTHING
    }

    private fun ensureBackgroundAllowed(sh: Shell) {
        if (checkedBackground) return
        checkedBackground = true
        val state = sh.run(Op.BACKGROUND_STATE).out
        if (state.contains("ignore") || state.contains("deny")) {
            sh.run(Op.BACKGROUND_ALLOW)
            log.add("Spotify era limitato in background: consentito")
        }
    }

    // ---- muting ---------------------------------------------------------------------

    private fun muteForBreak(why: String) {
        if (settings.mutedBy != null) return
        val sh = shell()
        val r = sh?.run(Op.MUTE)
        if (r != null && r.code == 0) {
            settings.mutedBy = "spotify"
        } else {
            if (r != null) log.add("Muto di Spotify non riuscito (${r.code}): ${r.out}", true)
            settings.volumeBeforeMute = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            settings.mutedBy = "stream"
        }
        settings.count("muted")
        // Safety net: give the sound back even if Spotify never reports the end of the ad.
        val limit = (latest?.track?.durationMs ?: 0L).coerceIn(15_000L, 120_000L) + 10_000L
        worker.schedule({ if (settings.mutedBy != null && latest?.isAd != true || !sessionAlive) unmute("tempo massimo") }, limit, TimeUnit.MILLISECONDS)
        log.add("Pubblicità silenziata (${if (settings.mutedBy == "spotify") "solo Spotify" else "volume musica"}): $why")
        update { it.copy(muted = true) }
    }

    private fun unmute(why: String) {
        when (settings.mutedBy) {
            "spotify" -> (shell() ?: Shell.byId(settings.shell))?.run(Op.UNMUTE)
            "stream" -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
                val v = settings.volumeBeforeMute
                if (v > 0 && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                }
            }
            else -> return
        }
        settings.mutedBy = null
        log.add("Volume ripristinato ($why)")
        update { it.copy(muted = false) }
    }

    /** If Still died while an ad was muted, give the sound back. */
    private fun restoreAfterCrash() {
        if (settings.mutedBy != null && latest?.isAd != true) unmute("ripristino dopo un riavvio di Still")
    }

    private fun update(f: (Ui) -> Ui) {
        synchronized(_ui) { _ui.value = f(_ui.value) }
    }
}
