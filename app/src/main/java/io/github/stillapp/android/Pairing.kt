// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.thread

/**
 * The one-time pairing with wireless debugging. Android shows the 6-digit code
 * in a dialog inside Settings, which closes if the user switches app, so Still
 * asks for the code in a notification: the user types it without leaving Settings.
 */
object Pairing {
    enum class Step { IDLE, WAITING, FOUND, PAIRING, DONE, FAILED }

    private const val CHANNEL = "pairing"
    private const val NOTIFICATION = 41
    private const val KEY_CODE = "code"
    private const val GIVE_UP_MS = 10 * 60_000L

    private val _step = MutableStateFlow(Step.IDLE)
    val step: StateFlow<Step> = _step

    @Volatile private var port = -1
    private var mdns: AdbMdns? = null
    private var connectMdns: AdbMdns? = null
    private val main = Handler(Looper.getMainLooper())
    private val giveUp = Runnable { stop() }
    private lateinit var app: Context

    /** Starts looking for the pairing service and shows the code notification. */
    fun start(ctx: Context) {
        app = ctx.applicationContext
        stopDiscovery()
        port = -1
        _step.value = Step.WAITING
        mdns = AdbMdns(app, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { host, p ->
            if (host != null && p > 0) {
                port = p
                if (_step.value == Step.WAITING || _step.value == Step.FAILED) {
                    _step.value = Step.FOUND
                    notify()
                }
            }
        }.also { it.start() }
        // The connection port is announced only when wireless debugging is switched
        // on, which the user is about to do: catch it now.
        connectMdns = AdbMdns(app, AdbMdns.SERVICE_TYPE_TLS_CONNECT) { host, p ->
            if (host != null && p > 0) AdbShell.notePort(p)
        }.also { it.start() }
        notify()
        main.removeCallbacks(giveUp)
        main.postDelayed(giveUp, GIVE_UP_MS)
    }

    fun stop() {
        stopDiscovery()
        main.removeCallbacks(giveUp)
        if (_step.value != Step.DONE) _step.value = Step.IDLE
        if (::app.isInitialized) manager().cancel(NOTIFICATION)
    }

    private fun stopDiscovery() {
        runCatching { mdns?.stop() }
        runCatching { connectMdns?.stop() }
        mdns = null
        connectMdns = null
    }

    internal fun onCode(ctx: Context, raw: String?) {
        if (!::app.isInitialized) app = ctx.applicationContext
        val engine = (app as StillApp).engine
        val code = raw.orEmpty().filter(Char::isDigit)
        _step.value = Step.PAIRING
        notify()
        // The pairing service may be announced a moment after the user taps "Pair".
        var p = port
        var waited = 0
        while (p <= 0 && waited < 6_000) { Thread.sleep(200); waited += 200; p = port }
        val result = runCatching {
            require(code.length == 6) { app.getString(R.string.pair_error_code) }
            require(p > 0) { app.getString(R.string.pair_error_not_found) }
            AdbShell.pair(p, code)
            check(AdbShell.connect(10_000)) { app.getString(R.string.pair_error_connect) + " (${AdbShell.lastError})" }
            // Start the helper (Still shows its own notice for it) and disconnect.
            if (!AdbShell.ensureHelper()) android.util.Log.w("Still", "helper: ${AdbShell.lastError}")
        }
        if (result.isSuccess) {
            stopDiscovery()
            main.removeCallbacks(giveUp)
            engine.settings.shell = AdbShell.id
            engine.log.add("Debug wireless associato: il salto è attivo")
            _step.value = Step.DONE
        } else {
            engine.log.add("Associazione non riuscita: ${result.exceptionOrNull()?.message}", true)
            _step.value = Step.FAILED
        }
        notify(result.exceptionOrNull()?.message)
    }

    private fun manager(): NotificationManager = app.getSystemService(NotificationManager::class.java)

    private fun notify(error: String? = null) {
        val nm = manager()
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, app.getString(R.string.pair_channel), NotificationManager.IMPORTANCE_HIGH),
        )
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        when (_step.value) {
            Step.WAITING -> b.setContentTitle(app.getString(R.string.pair_n_waiting_title))
                .setContentText(app.getString(R.string.pair_n_waiting_text)).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(codeAction())
            Step.FOUND -> b.setContentTitle(app.getString(R.string.pair_n_found_title))
                .setContentText(app.getString(R.string.pair_n_found_text)).setOngoing(true)
                .addAction(codeAction())
            Step.PAIRING -> b.setContentTitle(app.getString(R.string.pair_n_pairing)).setOngoing(true)
                .setOnlyAlertOnce(true).setProgress(0, 0, true)
            Step.DONE -> b.setContentTitle(app.getString(R.string.pair_n_done_title))
                .setContentText(app.getString(R.string.pair_n_done_text)).setAutoCancel(true).setTimeoutAfter(15_000)
            Step.FAILED -> b.setContentTitle(app.getString(R.string.pair_n_failed_title))
                .setStyle(NotificationCompat.BigTextStyle().bigText(
                    listOfNotNull(error, app.getString(R.string.pair_n_failed_text)).joinToString("\n"),
                ))
                .setOngoing(true).addAction(codeAction())
            Step.IDLE -> return nm.cancel(NOTIFICATION)
        }
        runCatching { nm.notify(NOTIFICATION, b.build()) }
    }

    private fun codeAction(): NotificationCompat.Action {
        val input = RemoteInput.Builder(KEY_CODE).setLabel(app.getString(R.string.pair_n_hint)).build()
        val pi = PendingIntent.getBroadcast(
            app, 1, Intent(app, PairingReceiver::class.java),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Action.Builder(R.drawable.ic_notification, app.getString(R.string.pair_n_action), pi)
            .addRemoteInput(input)
            .setAllowGeneratedReplies(false)
            .build()
    }

    internal fun codeFrom(intent: Intent): String? =
        RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_CODE)?.toString()
}

/** Receives the code typed in the notification. */
class PairingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = Pairing.codeFrom(intent)
        // Pairing and the first connection can take longer than a receiver may
        // block; Still's process stays alive anyway (Android keeps the media
        // watcher bound), so the work just continues on its own thread.
        thread(name = "still-pair") { Pairing.onCode(context, code) }
    }
}
