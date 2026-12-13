// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.provider.Settings
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.android.AdbMdns
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Android's own wireless debugging (Android 11+), used directly by Still, so
 * people do not have to install and start Shizuku. Still pairs with it once,
 * like a computer would, then runs its few shell commands through it.
 *
 * Android turns wireless debugging off at every restart. Only if the user
 * turns on "Turn back on after a restart" does Still grant itself
 * WRITE_SECURE_SETTINGS to switch it back on by itself; turning the option off,
 * or stopping the helper, takes the permission away again.
 */
object Wireless {
    private const val ADB_WIFI = "adb_wifi_enabled"

    fun supported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun developerOptionsOn(ctx: Context): Boolean =
        Settings.Global.getInt(ctx.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

    fun isOn(ctx: Context): Boolean = Settings.Global.getInt(ctx.contentResolver, ADB_WIFI, 0) == 1

    fun canSwitchOn(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    fun onWifi(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        return cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
    }

    /** Switches wireless debugging on if it is off and Still is allowed to. */
    fun switchOn(ctx: Context): Boolean {
        if (isOn(ctx)) return true
        val can = canSwitchOn(ctx)
        val dev = developerOptionsOn(ctx)
        val wifi = onWifi(ctx)
        if (!can || !dev || !wifi) {
            android.util.Log.w("Still", "switchOn: permission=$can developer=$dev wifi=$wifi")
            return false
        }
        return runCatching { Settings.Global.putInt(ctx.contentResolver, ADB_WIFI, 1) }
            .onFailure { android.util.Log.w("Still", "switchOn", it) }
            .getOrDefault(false)
    }

    /** Port of one of adbd's services, found the way `adb` finds it (mDNS). */
    fun discover(ctx: Context, type: String, timeoutMs: Long): Int? {
        val port = AtomicInteger(-1)
        val found = CountDownLatch(1)
        val mdns = AdbMdns(ctx, type) { host, p ->
            if (host != null && p > 0) {
                port.set(p)
                found.countDown()
            }
        }
        mdns.start()
        try {
            found.await(timeoutMs, TimeUnit.MILLISECONDS)
        } finally {
            mdns.stop()
        }
        return port.get().takeIf { it > 0 }
    }

    /**
     * TCP ports listening on this phone in the range Android picks for wireless
     * debugging. Connecting to 127.0.0.1 is allowed to any app with INTERNET;
     * a closed port is refused at once, so the whole sweep takes about a second.
     */
    fun openLocalPorts(range: IntRange = 30_000..65_535, threads: Int = 32): List<Int> {
        val open = java.util.concurrent.ConcurrentLinkedQueue<Int>()
        val pool = java.util.concurrent.Executors.newFixedThreadPool(threads)
        val ports = range.toList()
        val chunk = (ports.size + threads - 1) / threads
        ports.chunked(chunk).forEach { slice ->
            pool.execute {
                for (p in slice) {
                    runCatching {
                        java.net.Socket().use { it.connect(java.net.InetSocketAddress("127.0.0.1", p), 150) }
                        open.add(p)
                    }
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(15, TimeUnit.SECONDS)
        return open.sorted()
    }

    /** Restarts the helper, if it is gone, when Wi-Fi comes back (wireless debugging needs Wi-Fi). */
    fun watchWifi(ctx: Context) {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return
        val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        runCatching {
            cm.registerNetworkCallback(req, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (AdbShell.chosen) thread(name = "still-adb-wifi") { AdbShell.ensureHelper() }
                }
            })
        }
    }
}

/** Still's own ADB identity: an RSA key and certificate kept in app-private storage. */
private class StillAdb(private val key: PrivateKey, private val cert: Certificate) : AbsAdbConnectionManager() {
    init {
        api = Build.VERSION.SDK_INT
        setTimeout(6, TimeUnit.SECONDS)
    }

    override fun getPrivateKey(): PrivateKey = key
    override fun getCertificate(): Certificate = cert
    override fun getDeviceName(): String = "Still"

    companion object {
        fun create(ctx: Context): StillAdb {
            val keyFile = File(ctx.filesDir, "adb.key")
            val certFile = File(ctx.filesDir, "adb.crt")
            if (keyFile.exists() && certFile.exists()) {
                runCatching {
                    val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                    val cert = certFile.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
                    return StillAdb(key, cert)
                }
            }
            val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            val name = X500Name("CN=Still")
            val now = System.currentTimeMillis()
            val holder = JcaX509v3CertificateBuilder(
                name, BigInteger.valueOf(now), Date(now - 86_400_000L), Date(now + 30L * 365 * 86_400_000L), name, pair.public,
            ).build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private))
            val cert = JcaX509CertificateConverter().getCertificate(holder)
            keyFile.writeBytes(pair.private.encoded)
            certFile.writeBytes(cert.encoded)
            return StillAdb(pair.private, cert)
        }
    }
}

/**
 * Runs Still's shell commands through wireless debugging. Still connects only
 * long enough to start its [Helper], then disconnects (so Android's
 * "Wireless debugging connected" notification goes away) and sends the
 * commands to the helper. If the helper cannot start, Still stays connected
 * and runs them directly.
 */
object AdbShell : Shell("adb") {
    private lateinit var app: Context
    private val adb by lazy { StillAdb.create(app) }
    private val prefs get() = app.getSharedPreferences("still", Context.MODE_PRIVATE)
    private const val MARK = "__still_rc="

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }

    /** True when the user picked wireless debugging for skipping (and has not stopped it). */
    val chosen: Boolean get() = paired && prefs.getString("shell", null) == id

    /**
     * The user's choice to have wireless debugging switched back on after a
     * restart. Off unless the user turns it on.
     */
    var autoRestart: Boolean
        get() = prefs.getBoolean("adb.autoRestart", false)
        private set(v) = prefs.edit().putBoolean("adb.autoRestart", v).apply()

    /** True once Still has been paired with this phone's wireless debugging. */
    var paired: Boolean
        get() = prefs.getBoolean("adb.paired", false)
        private set(v) = prefs.edit().putBoolean("adb.paired", v).apply()

    private var lastPort: Int
        get() = prefs.getInt("adb.port", -1)
        set(v) = prefs.edit().putInt("adb.port", v).apply()

    private var helperPort: Int
        get() = prefs.getInt("helper.port", -1)
        set(v) = prefs.edit().putInt("helper.port", v).apply()

    /** Secret shared with the helper; it never leaves the phone. */
    private val token: ByteArray by lazy {
        prefs.getString("helper.secret", null)?.let(Helper::unhex) ?: ByteArray(32).also {
            java.security.SecureRandom().nextBytes(it)
            prefs.edit().putString("helper.secret", Helper.hex(it)).apply()
        }
    }

    private fun link(): Helper.Link? = helperPort.takeIf { it > 0 }?.let { Helper.Link(it, token) }

    /** Why the last connection attempt failed, for the activity log. */
    @Volatile var lastError: String? = null
        private set

    fun connected(): Boolean = runCatching { adb.isConnected }.getOrDefault(false)

    /** Version of the helper running now, or null if none answers. */
    fun helperVersion(): Int? = link()?.ping()

    /**
     * What a helper started from this exact install reports. Android gives every
     * install its own APK path, and a helper whose APK was replaced exits on its
     * own; so a reinstall, even of the same version, counts as a different helper.
     */
    private val build: Int
        get() = (BuildConfig.VERSION_CODE * 31 + app.applicationInfo.sourceDir.hashCode()) and Int.MAX_VALUE

    override fun ready(): Boolean =
        Wireless.supported() && paired && (helperVersion() != null || ensureHelper() || connected())

    /** Pairs with the code Android shows in "Pair device with pairing code". */
    fun pair(port: Int, code: String) {
        adb.pair("127.0.0.1", port, code)
        paired = true
    }

    /** Remembers a port announced while Still happened to be listening (e.g. during setup). */
    fun notePort(port: Int) {
        if (port > 0) lastPort = port
    }

    /**
     * Makes sure the helper is running: if not, connects to wireless debugging
     * (switching it back on if Android turned it off), starts it and
     * disconnects. Needs Wi-Fi only for that moment; afterwards the helper keeps
     * working until the phone restarts.
     */
    @Synchronized
    fun ensureHelper(discoverMs: Long = 2_500): Boolean {
        if (!Wireless.supported() || !paired) return false
        val running = helperVersion()
        if (running == build) return true
        if (!connect(discoverMs)) return running != null
        // A helper from an older install (Still was updated): replace it.
        if (running != null) link()?.exit()
        val port = runCatching {
            java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { it.localPort }
        }.getOrElse { return false }
        // Right after a reboot the phone is busy: try twice (same port, so a
        // late first start and the second cannot both run).
        if (!startHelper(port) && !startHelper(port)) {
            android.util.Log.w("Still", "helper not started: $lastError")
            return false
        }
        runCatching { adb.disconnect() }
        lastError = null
        HelperNotice.show(app)
        // Older versions granted this permission at pairing: give it back unless asked for.
        dropSelfSettings()
        return true
    }

    private fun startHelper(port: Int): Boolean {
        helperPort = port
        lastError = null
        val apk = app.applicationInfo.sourceDir
        // adbd writes the command line to the system log, so the helper starts
        // with a one-time key and Still swaps in the real secret right after.
        val boot = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
        // setsid + nohup: the helper outlives this connection. Closing the
        // connection kills what is still in its session, so wait until the
        // helper has its own name (set after setsid, by app_process).
        // Only one helper: any other still_helper here is stale (not answering, or older).
        val cmd = "for p in \$(pidof still_helper); do kill \$p; done; " +
            "CLASSPATH='$apk' STILL_PKG=${app.packageName} STILL_TOKEN=${Helper.hex(boot)} STILL_PORT=$port " +
            "STILL_VERSION=$build setsid nohup app_process /system/bin " +
            "--nice-name=still_helper ${Helper::class.java.name} </dev/null >/dev/null 2>&1 &\n" +
            "i=0; while [ \$i -lt 60 ] && ! pidof still_helper >/dev/null; do sleep 0.1; i=\$((i+1)); done"
        runCatching { exec(cmd, 8_000) }
            .onSuccess { if (it.code != 0) lastError = "avvio helper (${it.code}): ${it.out}" }
            .onFailure {
                lastError = "helper: ${it.javaClass.simpleName}: ${it.message}"
                return false
            }
        val first = Helper.Link(port, boot)
        repeat(100) {
            Thread.sleep(100)
            if (first.ping() == build) {
                if (first.rekey(token) && helperVersion() == build) return true
                first.exit()
                lastError = "helper: chiave non sostituita"
                return false
            }
        }
        lastError = "helper non avviato" + (lastError?.let { " ($it)" } ?: "")
        return false
    }

    /**
     * Connects to wireless debugging (switching it back on if Android turned it off).
     * The port changes every time wireless debugging starts. Android announces
     * it on the network (mDNS) when it starts, but some phones (Samsung, One UI 7)
     * do not answer later queries, so Still also looks for it on the phone itself.
     */
    @Synchronized
    fun connect(discoverMs: Long = 2_500): Boolean {
        if (!Wireless.supported() || !paired) return false
        if (connected()) return true
        return find(discoverMs)
    }

    private fun find(discoverMs: Long): Boolean {
        val last = lastPort
        if (last > 0 && tryConnect(last)) return true
        // Switched back on by Still only if the user asked for it.
        if (!Wireless.isOn(app) && !(autoRestart && Wireless.switchOn(app))) {
            lastError = "debug wireless spento"
            return false
        }
        Wireless.discover(app, AdbMdns.SERVICE_TYPE_TLS_CONNECT, discoverMs)?.let { port ->
            if (port != last && tryConnect(port)) {
                lastPort = port
                return true
            }
        }
        for (port in Wireless.openLocalPorts()) {
            if (port != last && tryConnect(port, quick = true)) {
                lastPort = port
                return true
            }
        }
        lastError = "porta del debug wireless non trovata"
        return false
    }

    private fun tryConnect(port: Int, quick: Boolean = false): Boolean = runCatching {
        runCatching { adb.disconnect() }
        adb.setTimeout(if (quick) 2L else 6L, TimeUnit.SECONDS)
        adb.connect("127.0.0.1", port)
        // The short timeout is only for probing ports; commands get the normal one.
        adb.setTimeout(6L, TimeUnit.SECONDS)
        adb.isConnected
    }.onFailure {
        lastError = "porta $port: ${it.javaClass.simpleName}: ${it.message}"
        if (!quick) android.util.Log.w("Still", "adb connect $port", it)
    }.getOrDefault(false)

    /**
     * Turns "switch back on after a restart" on (Still grants itself
     * WRITE_SECURE_SETTINGS) or off (Still gives the permission back).
     * Returns the resulting state.
     */
    fun setAutoRestart(on: Boolean): Boolean {
        if (on) {
            if (!Wireless.canSwitchOn(app)) run(Op.GRANT_SETTINGS)
            autoRestart = Wireless.canSwitchOn(app)
        } else {
            autoRestart = false
            dropSelfSettings()
        }
        return autoRestart
    }

    /** Gives WRITE_SECURE_SETTINGS back when the user has not asked for it (also cleans up older versions). */
    fun dropSelfSettings() {
        if (!autoRestart && Wireless.canSwitchOn(app)) run(Op.REVOKE_SETTINGS)
    }

    /**
     * The user stopped the helper: it exits, Still gives back the permission to
     * switch wireless debugging on, disconnects, and removes its notification.
     * Skipping stays off until the user reconnects.
     */
    @Synchronized
    fun stop() {
        autoRestart = false
        link()?.let { helper ->
            if (Wireless.canSwitchOn(app)) helper.run(Op.REVOKE_SETTINGS, 8_000)
            helper.exit()
        }
        if (Wireless.canSwitchOn(app) && connected()) runCatching { exec(Op.REVOKE_SETTINGS.command(app.packageName), 8_000) }
        runCatching { adb.disconnect() }
        HelperNotice.hide(app)
    }

    override fun start(cmd: String): Process = throw UnsupportedOperationException("adb streams, not processes")

    override fun run(op: Op, timeoutMs: Long): Result {
        link()?.run(op, timeoutMs)?.let { return it }
        if (ensureHelper()) link()?.run(op, timeoutMs)?.let { return it }
        // No helper: run it straight over wireless debugging.
        if (!connect()) return Result(-2, lastError ?: "debug wireless non connesso")
        val cmd = op.command(app.packageName)
        return runCatching { exec(cmd, timeoutMs) }
            .recoverCatching {
                // adbd restarted (e.g. Wi-Fi changed): reconnect once and retry.
                runCatching { adb.disconnect() }
                if (!connect()) throw it
                exec(cmd, timeoutMs)
            }
            .getOrElse { Result(-2, it.message ?: it.javaClass.simpleName) }
    }

    private fun exec(cmd: String, timeoutMs: Long): Result {
        val stream = adb.openStream("shell:{ $cmd\n} 2>&1; echo $MARK\$?")
        val out = StringBuilder()
        var code: Int? = null
        // Stop at the exit-code line instead of waiting for the stream to close:
        // the library does not always report the close when output and close
        // arrive together.
        val reader = thread(name = "still-adb-read") {
            runCatching {
                val lines = stream.openInputStream().bufferedReader()
                while (true) {
                    val line = lines.readLine() ?: break
                    val at = line.indexOf(MARK)
                    if (at >= 0) {
                        if (at > 0) synchronized(out) { out.appendLine(line.substring(0, at)) }
                        code = line.substring(at + MARK.length).trim().toIntOrNull() ?: -1
                        break
                    }
                    synchronized(out) { out.appendLine(line) }
                }
            }
        }
        reader.join(timeoutMs)
        runCatching { stream.close() }
        val text = synchronized(out) { out.toString().trim() }
        return Result(code ?: -1, text)
    }
}
