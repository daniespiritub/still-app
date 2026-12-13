// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationManagerCompat
import io.github.stillapp.android.ui.StillScreen
import io.github.stillapp.android.ui.StillTheme
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    /** What is still missing before Still can work, refreshed on every resume. */
    data class Setup(
        val spotify: Boolean,
        val access: Boolean,
        val battery: Boolean,
        val shell: String?,          // "adb" / "shizuku" / "root" when ready
        val shizukuRunning: Boolean,
        val wirelessSupported: Boolean = Wireless.supported(),
        val developerOptions: Boolean = true,
        val wifi: Boolean = true,
        val paired: Boolean = false,
        /** Still's helper (wireless-debugging rights) answers right now. */
        val helper: Boolean = false,
        val autoRestart: Boolean = false,
        /** Android blocks the notification-access switch until the user allows restricted settings. */
        val restricted: Boolean = false,
    )

    private val setup = mutableStateOf(Setup(true, true, true, null, false))

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) beginPairing() else engine.log.add("Senza notifiche Still non può chiederti il codice di associazione", true)
    }
    private val engine get() = (application as StillApp).engine

    private val shizukuResult = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) {
            engine.settings.shell = Shell.ShizukuShell.id
            engine.log.add("Shizuku autorizzato: il salto è disponibile")
        } else {
            engine.log.add("Shizuku: permesso negato", true)
        }
        refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Still is always dark: light status and navigation bar icons.
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuResult) }
        setContent {
            StillTheme {
                StillScreen(
                    engine = engine,
                    setup = setup.value,
                    onGrantAccess = ::openListenerSettings,
                    onBattery = ::askBattery,
                    onUseShizuku = ::useShizuku,
                    onUseRoot = ::useRoot,
                    onOpenSpotifyStore = ::openSpotifyStore,
                    onOpenDeviceInfo = ::openDeviceInfo,
                    onStartPairing = ::startPairing,
                    onReconnect = ::reconnect,
                    onStopHelper = ::stopHelper,
                    onAutoRestart = ::setAutoRestart,
                    onOpenAppInfo = ::openAppInfo,
                    onRefresh = ::refresh,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        Updater.resume(this)
        Updater.autoCheck(this)
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(shizukuResult) }
        super.onDestroy()
    }

    private fun refresh() {
        val chosen = engine.settings.shell
        thread(name = "still-setup") {
            val ready = Shell.byId(chosen)?.takeIf { it.ready() }?.id
            val s = Setup(
                spotify = Spotify.installed(this),
                access = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName),
                battery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
                shell = ready,
                shizukuRunning = Shell.ShizukuShell.running(),
                developerOptions = Wireless.developerOptionsOn(this),
                wifi = Wireless.onWifi(this),
                paired = AdbShell.paired,
                helper = AdbShell.paired && AdbShell.helperVersion() != null,
                autoRestart = AdbShell.autoRestart,
                restricted = restrictedSettings(),
            )
            HelperNotice.sync(this, s.helper)
            runOnUiThread { setup.value = s }
        }
    }

    /**
     * Android 13+ blocks some permissions, notification access among them, for
     * apps installed from a browser or a file, until the user allows
     * "restricted settings" in App info. Android keeps that state in an app op.
     */
    private fun restrictedSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val ops = getSystemService(android.app.AppOpsManager::class.java) ?: return false
        val mode = runCatching {
            ops.unsafeCheckOpNoThrow("android:access_restricted_settings", android.os.Process.myUid(), packageName)
        }.getOrNull() ?: return false
        return mode == android.app.AppOpsManager.MODE_ERRORED || mode == android.app.AppOpsManager.MODE_IGNORED
    }

    private fun openAppInfo() {
        val i = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        runCatching { startActivity(i) }
    }

    private fun stopHelper() {
        engine.stopHelper { runOnUiThread { refresh() } }
    }

    private fun setAutoRestart(on: Boolean) {
        thread(name = "still-auto-restart") {
            val now = AdbShell.setAutoRestart(on)
            engine.log.add(
                if (now) "Il debug wireless si riattiverà dopo un riavvio" else "Il debug wireless non si riattiverà da solo",
                on && !now,
            )
            refresh()
        }
    }

    private fun openListenerSettings() {
        val cn = ComponentName(this, AdWatcherService::class.java).flattenToString()
        val detail = Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS")
            .putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", cn)
        val list = Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { startActivity(detail) }.recoverCatching { startActivity(list) }
    }

    @SuppressLint("BatteryLife")
    private fun askBattery() {
        val i = Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        runCatching { startActivity(i) }
            .recoverCatching { startActivity(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }

    private fun useShizuku() {
        if (!Shell.ShizukuShell.running()) {
            engine.log.add("Shizuku non è in esecuzione: aprilo e avvialo, poi riprova", true)
            val open = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
            runCatching { startActivity(open) }
            return
        }
        if (Shell.ShizukuShell.permitted()) {
            engine.settings.shell = Shell.ShizukuShell.id
            refresh()
        } else {
            Shizuku.requestPermission(REQUEST_SHIZUKU)
        }
    }

    private fun useRoot() {
        thread(name = "still-root") {
            val ok = Shell.Root.probe()
            if (ok) engine.settings.shell = Shell.Root.id
            engine.log.add(if (ok) "Root autorizzato: il salto è disponibile" else "Root non disponibile o negato", !ok)
            refresh()
        }
    }

    /** Developer options are unlocked by tapping "Build number" 7 times there. */
    private fun openDeviceInfo() {
        runCatching { startActivity(Intent(AndroidSettings.ACTION_DEVICE_INFO_SETTINGS)) }
            .recoverCatching { startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) }
    }

    private fun startPairing() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            beginPairing()
        }
    }

    /** Shows the code notification and opens Developer options on "Wireless debugging". */
    private fun beginPairing() {
        Pairing.start(this)
        val key = "toggle_adb_wireless"
        val i = Intent(AndroidSettings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .putExtra(":settings:fragment_args_key", key)
            .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", key) })
        runCatching { startActivity(i) }
            .recoverCatching { startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) }
    }

    private fun reconnect() {
        thread(name = "still-reconnect") {
            val ok = AdbShell.ensureHelper(8_000)
            if (ok) engine.settings.shell = AdbShell.id
            engine.log.add(if (ok) "Debug wireless ricollegato" else "Debug wireless non raggiungibile (${AdbShell.lastError})", !ok)
            refresh()
        }
    }

    private fun openSpotifyStore() {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${Spotify.PKG}"))
        runCatching { startActivity(i) }
    }

    private companion object { const val REQUEST_SHIZUKU = 7 }
}
