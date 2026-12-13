// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

/**
 * The only shell commands Still ever runs. Still's helper accepts these names
 * and nothing else, so it cannot be used as a general shell, not even by
 * someone who got hold of its secret.
 */
enum class Op(private val template: String) {
    WHOAMI("id -un"),
    MUTE(Spotify.MUTE),
    UNMUTE(Spotify.UNMUTE),
    RESTART("${Spotify.STOP}; ${Spotify.ALLOWANCE}"),
    PLAY(Spotify.PLAY),
    BACKGROUND_STATE(Spotify.BACKGROUND_STATE),
    BACKGROUND_ALLOW(Spotify.BACKGROUND_ALLOW),
    /** Lets Still switch wireless debugging back on after a reboot (only if the user turns that on). */
    GRANT_SETTINGS("pm grant %s android.permission.WRITE_SECURE_SETTINGS"),
    REVOKE_SETTINGS("pm revoke %s android.permission.WRITE_SECURE_SETTINGS");

    /** [self] is Still's own package name: the only package the permission commands can name. */
    fun command(self: String): String = template.replace("%s", self)
}

/**
 * Runs the few shell commands Still needs (force-stop Spotify, mute only
 * Spotify, give it a temporary background allowance). Android lets an app do
 * these only with shell (ADB) or root rights: Still gets them from the phone's
 * own wireless debugging ([AdbShell]), from Shizuku or from root.
 */
sealed class Shell(val id: String) {
    data class Result(val code: Int, val out: String)

    abstract fun ready(): Boolean
    protected abstract fun start(cmd: String): Process

    /** Runs one of Still's fixed operations; there is no way to run anything else. */
    open fun run(op: Op, timeoutMs: Long = 8_000): Result = runCommand(op.command(BuildConfig.APPLICATION_ID), timeoutMs)

    protected fun runCommand(cmd: String, timeoutMs: Long): Result = try {
        val p = start(cmd)
        val out = StringBuilder()
        val reader = Thread {
            runCatching { p.inputStream.bufferedReader().forEachLine { synchronized(out) { out.appendLine(it) } } }
        }.apply { start() }
        // Plain waitFor() on a helper thread: Shizuku's remote process does not
        // support the timed waitFor() (its exitValue() throws while running).
        var code = -1
        val waiter = Thread { code = runCatching { p.waitFor() }.getOrDefault(-3) }.apply { start() }
        waiter.join(timeoutMs)
        if (waiter.isAlive) {
            runCatching { p.destroy() }
            code = -1
        }
        reader.join(500)
        Result(code, synchronized(out) { out.toString().trim() })
    } catch (e: Exception) {
        Result(-2, e.message ?: e.javaClass.simpleName)
    }

    object Root : Shell("root") {
        @Volatile private var granted: Boolean? = null

        override fun ready(): Boolean = granted ?: probe()

        /** Asks the root manager once (it may show its own prompt). */
        fun probe(): Boolean {
            val ok = runCatching {
                val p = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
                p.waitFor(10, TimeUnit.SECONDS) && p.exitValue() == 0 &&
                    p.inputStream.bufferedReader().readText().contains("uid=0")
            }.getOrDefault(false)
            granted = ok
            return ok
        }

        override fun start(cmd: String): Process =
            ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
    }

    object ShizukuShell : Shell("shizuku") {
        fun running(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        fun permitted(): Boolean = running() && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        override fun ready(): Boolean = permitted()

        override fun start(cmd: String): Process {
            // Shizuku 13 keeps newProcess private (it prefers bound user services);
            // the method is still there and is the simplest way to run a command.
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
            )
            m.isAccessible = true
            return m.invoke(null, arrayOf("sh", "-c", "$cmd 2>&1"), null, null) as Process
        }
    }

    companion object {
        fun byId(id: String?): Shell? = when (id) {
            Root.id -> Root
            ShizukuShell.id -> ShizukuShell
            AdbShell.id -> AdbShell
            else -> null
        }
    }
}
