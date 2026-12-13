// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.app.Application
import android.content.Context
import android.os.Build
import org.lsposed.hiddenapibypass.HiddenApiBypass
import kotlin.concurrent.thread

class StillApp : Application() {
    lateinit var engine: Engine
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // Pairing with wireless debugging needs the platform TLS exporter
        // (com.android.org.conscrypt.Conscrypt#exportKeyingMaterial).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("Lcom/android/org/conscrypt/") }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AdbShell.init(this)
        engine = Engine(this)
        if (Wireless.supported()) {
            Wireless.watchWifi(this)
            // After a reboot: restart the helper (and switch wireless debugging
            // back on, if the user asked for that).
            if (AdbShell.chosen) thread(name = "still-adb-start") {
                // Right after a reboot Wi-Fi may not be up yet; the Wi-Fi watcher
                // also retries, these are a safety net.
                for (wait in longArrayOf(0, 4_000, 10_000, 20_000, 40_000)) {
                    Thread.sleep(wait)
                    if (AdbShell.ensureHelper()) break
                }
            }
        }
    }
}
