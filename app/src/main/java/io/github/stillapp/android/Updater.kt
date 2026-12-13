// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/**
 * In-app updates from the public releases repository.
 *
 * A release counts only when its tag is vX.Y.Z, it is newer than this build, it carries an asset
 * named Still.apk whose download URL lives in that repository, and GitHub gives that asset a
 * sha256 digest. The downloaded file must match the digest, be the same package, have a higher
 * versionCode and be signed with the same key as the installed app; only then is it handed to
 * Android's own installer.
 */
object Updater {
    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object Latest : State
        data class Available(val version: String) : State
        data class Downloading(val version: String, val percent: Int) : State
        data class Installing(val version: String) : State
        data object Failed : State
    }

    private data class Release(val version: String, val url: String, val size: Long, val sha256: String)

    private const val ASSET = "Still.apk"
    private const val AUTO_EVERY_MS = 6 * 60 * 60 * 1000L

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    @Volatile private var found: Release? = null
    @Volatile private var waitingForPermission: File? = null
    @Volatile private var busy = false

    /** Called when the app opens: looks for a new version at most every few hours. */
    fun autoCheck(ctx: Context) {
        val p = ctx.getSharedPreferences("still", Context.MODE_PRIVATE)
        val last = p.getLong("update.lastCheck", 0)
        if (System.currentTimeMillis() - last < AUTO_EVERY_MS) return
        // Never overwrite a download or an installation that is under way.
        if (_state.value is State.Downloading || _state.value is State.Installing || waitingForPermission != null) return
        check(ctx, quiet = true)
    }

    fun check(ctx: Context, quiet: Boolean = false) {
        if (busy) return
        busy = true
        if (!quiet) _state.value = State.Checking
        val app = ctx.applicationContext
        thread(name = "still-update-check") {
            try {
                val r = latest()
                app.getSharedPreferences("still", Context.MODE_PRIVATE).edit()
                    .putLong("update.lastCheck", System.currentTimeMillis()).apply()
                found = r
                _state.value = if (r != null) State.Available(r.version) else if (quiet) State.Idle else State.Latest
            } catch (e: Exception) {
                (app as? StillApp)?.engine?.log?.add("Aggiornamento: controllo non riuscito (${e.message})", true)
                _state.value = if (quiet) State.Idle else State.Failed
            } finally {
                busy = false
            }
        }
    }

    /** Downloads the release found by [check], verifies it and starts the installation. */
    fun update(ctx: Context) {
        val r = found ?: return check(ctx)
        if (busy) return
        busy = true
        val app = ctx.applicationContext
        _state.value = State.Downloading(r.version, 0)
        thread(name = "still-update-download") {
            try {
                val apk = download(app, r)
                verify(app, apk, r)
                install(ctx, apk, r)
            } catch (e: Exception) {
                (app as? StillApp)?.engine?.log?.add("Aggiornamento ${r.version} non riuscito (${e.message})", true)
                _state.value = State.Failed
            } finally {
                busy = false
            }
        }
    }

    /** Back from "Install unknown apps": carry on if the user allowed it. */
    fun resume(ctx: Context) {
        val apk = waitingForPermission ?: return
        val r = found ?: return
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            _state.value = State.Available(r.version)
            waitingForPermission = null
            return
        }
        waitingForPermission = null
        thread(name = "still-update-install") {
            try {
                install(ctx, apk, r)
            } catch (e: Exception) {
                _state.value = State.Failed
            }
        }
    }

    // ---- release lookup ------------------------------------------------------------------

    private fun latest(): Release? {
        // No release published yet: GitHub answers 404, which simply means "nothing new".
        val c = open(BuildConfig.UPDATE_API, accept = "application/vnd.github+json", missingIsNull = true) ?: return null
        val body = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        val json = JSONObject(body)
        if (json.optBoolean("draft") || json.optBoolean("prerelease")) return null
        val tag = json.optString("tag_name")
        if (!Regex("""v\d+\.\d+\.\d+""").matches(tag)) return null
        val version = tag.removePrefix("v")
        if (compare(version, BuildConfig.VERSION_NAME) <= 0) return null
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name") != ASSET) continue
            val url = a.optString("browser_download_url")
            val digest = a.optString("digest")
            if (!url.startsWith(BuildConfig.UPDATE_DOWNLOADS)) return null
            if (!digest.startsWith("sha256:")) return null
            val sha = digest.removePrefix("sha256:").lowercase()
            if (!Regex("[0-9a-f]{64}").matches(sha)) return null
            return Release(version, url, a.optLong("size", -1), sha)
        }
        return null
    }

    /** Compares dotted versions number by number: "0.10.0" is newer than "0.9.3". */
    internal fun compare(a: String, b: String): Int {
        val x = a.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    // ---- download and checks -------------------------------------------------------------

    private fun download(ctx: Context, r: Release): File {
        val dir = File(ctx.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, ASSET)
        val c = open(r.url)
        val total = c.contentLengthLong.takeIf { it > 0 } ?: r.size
        val md = MessageDigest.getInstance("SHA-256")
        var done = 0L
        var shown = -1
        c.inputStream.use { input ->
            out.outputStream().use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n)
                    md.update(buf, 0, n)
                    done += n
                    if (done > MAX_SIZE) error("file too large")
                    val pct = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                    if (pct != shown) {
                        shown = pct
                        _state.value = State.Downloading(r.version, pct)
                    }
                }
            }
        }
        val sha = md.digest().joinToString("") { "%02x".format(it) }
        if (sha != r.sha256) {
            out.delete()
            error("sha256 mismatch")
        }
        return out
    }

    private fun verify(ctx: Context, apk: File, r: Release) {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val new = pm.getPackageArchiveInfo(apk.path, flags) ?: error("not an APK")
        val mine = pm.getPackageInfo(ctx.packageName, flags)
        if (new.packageName != ctx.packageName) error("different package")
        if (code(new) <= code(mine)) error("not newer")
        if (signers(new) != signers(mine) || signers(mine).isEmpty()) error("different signature")
        if (new.versionName != r.version) error("version mismatch")
    }

    @Suppress("DEPRECATION")
    private fun code(p: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun signers(p: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val info = p.signingInfo ?: return emptySet()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else p.signatures
        return sigs.orEmpty().map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    // ---- install -------------------------------------------------------------------------

    private fun install(ctx: Context, apk: File, r: Release) {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            // Android asks once whether Still may install its own updates.
            waitingForPermission = apk
            _state.value = State.Available(r.version)
            val i = Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return
        }
        _state.value = State.Installing(r.version)
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { s ->
            s.openWrite(ASSET, 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                s.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val done = Intent(ctx, InstallResult::class.java).setPackage(ctx.packageName)
            s.commit(PendingIntent.getBroadcast(ctx, id, done, flags).intentSender)
        }
    }

    /** Android reports here: either it needs the user's OK, or the install finished or failed. */
    class InstallResult : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    @Suppress("DEPRECATION")
                    val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                PackageInstaller.STATUS_SUCCESS -> Unit // Android restarts Still on the new version.
                else -> {
                    val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    (context.applicationContext as? StillApp)?.engine?.log?.add("Aggiornamento non installato ($msg)", true)
                    val r = found
                    _state.value = if (r != null) State.Available(r.version) else State.Failed
                }
            }
        }
    }

    private fun open(url: String): HttpURLConnection = open(url, null, false)!!

    private fun open(url: String, accept: String?, missingIsNull: Boolean): HttpURLConnection? {
        val c = URL(url).openConnection() as HttpURLConnection
        if (accept != null) c.setRequestProperty("Accept", accept)
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Still/${BuildConfig.VERSION_NAME}")
        if (missingIsNull && c.responseCode == 404) return null
        if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
        return c
    }

    private const val MAX_SIZE = 100L * 1024 * 1024
}

/** After an update Android stops the old Still; this wakes the new one so skipping keeps working. */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit // StillApp.onCreate does the rest.
}
