// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * Still's small helper process. Still starts it once through wireless debugging
 * (so it runs with the same shell rights), then disconnects: Android removes its
 * "Wireless debugging connected" notification, and Still keeps skipping by
 * asking the helper instead. The helper lives until the phone restarts.
 *
 * It listens only on 127.0.0.1 and answers only requests signed with Still's
 * secret (HMAC over a fresh random challenge), so other apps on the phone
 * cannot use it. It runs only the fixed operations in [Op], named by the
 * request, never a command text: it is not a general shell. It starts with a
 * one-time key from its command line (which adbd writes to the system log) and
 * Still replaces it with the real secret, over the signed channel, as soon as
 * it answers. While it runs, Still shows it in the app and in a notification,
 * with a button to stop it. It is started with app_process from Still's own
 * APK and uses nothing but plain Java.
 */
object Helper {
    private val LOOPBACK: InetAddress = InetAddress.getByName("127.0.0.1")
    private const val NONCE = 16
    @Volatile private var token = ByteArray(0)
    private var self = ""

    @JvmStatic
    fun main(args: Array<String>) {
        token = System.getenv("STILL_TOKEN")?.let(::unhex) ?: exitProcess(2)
        val port = System.getenv("STILL_PORT")?.toIntOrNull() ?: exitProcess(2)
        val version = System.getenv("STILL_VERSION")?.toIntOrNull() ?: 0
        val apk = System.getenv("CLASSPATH")
        // Still's own package: the only one the permission operations may name.
        self = System.getenv("STILL_PKG")?.takeIf { it.matches(Regex("[A-Za-z0-9_.]+")) } ?: exitProcess(2)
        val server = runCatching { ServerSocket(port, 8, LOOPBACK) }.getOrElse { exitProcess(3) }
        // Leave when Still is uninstalled or updated (the new version starts its own).
        thread(isDaemon = true, name = "watch") {
            while (true) {
                Thread.sleep(30_000)
                if (apk != null && !File(apk).exists()) exitProcess(0)
            }
        }
        val random = SecureRandom()
        while (true) {
            val s = runCatching { server.accept() }.getOrNull() ?: continue
            thread(name = "serve") { runCatching { serve(s, version, random) } }
        }
    }

    private fun serve(s: Socket, version: Int, random: SecureRandom) {
        s.use { serveOn(s, version, random) }
    }

    private fun serveOn(s: Socket, version: Int, random: SecureRandom) {
        s.soTimeout = 5_000
        s.tcpNoDelay = true
        val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
        val nonce = ByteArray(NONCE).also(random::nextBytes)
        out.write(nonce)
        out.flush()
        val input = DataInputStream(BufferedInputStream(s.getInputStream()))
        val op = input.readUTF()
        val arg = input.readUTF()
        val timeoutMs = input.readLong()
        val mac = ByteArray(32).also(input::readFully)
        if (!MessageDigest.isEqual(mac, sign(token, nonce, op, arg, timeoutMs))) return
        s.soTimeout = 0
        when (op) {
            "ping" -> out.writeInt(version)
            "run" -> {
                val allowed = Op.values().firstOrNull { it.name == arg }
                val (code, text) = if (allowed == null) 126 to "not allowed" else exec(allowed.command(self), timeoutMs)
                val bytes = text.toByteArray()
                out.writeInt(code)
                out.writeInt(bytes.size)
                out.write(bytes)
            }
            // Replace the start-up key with Still's real secret.
            "rekey" -> {
                val next = unhex(arg)
                if (next != null && next.size >= 32) token = next
                out.writeInt(if (next != null && next.size >= 32) 0 else 1)
            }
            "exit" -> {
                out.writeInt(0)
                out.flush()
                exitProcess(0)
            }
        }
        out.flush()
    }

    private fun exec(cmd: String, timeoutMs: Long): Pair<Int, String> {
        val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
        runCatching { p.outputStream.close() }
        val buf = ByteArrayOutputStream()
        val reader = thread(name = "out") { runCatching { p.inputStream.copyTo(buf) } }
        val done = p.waitFor(timeoutMs.coerceIn(100, 60_000), TimeUnit.MILLISECONDS)
        if (!done) p.destroyForcibly()
        reader.join(500)
        return (if (done) p.exitValue() else -1) to buf.toString().trim()
    }

    internal fun sign(token: ByteArray, nonce: ByteArray, op: String, arg: String, timeoutMs: Long): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(token, "HmacSHA256"))
            update(nonce)
            update("$op\u0000$arg\u0000$timeoutMs".toByteArray())
            doFinal()
        }

    internal fun hex(b: ByteArray): String = b.joinToString("") { "%02x".format(it) }

    internal fun unhex(s: String): ByteArray? =
        if (s.length % 2 != 0 || s.isEmpty()) null
        else runCatching { ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() } }.getOrNull()

    /** Still's side of the conversation. */
    internal class Link(private val port: Int, private val token: ByteArray) {
        fun <T> call(op: String, arg: String = "", timeoutMs: Long = 0, read: (DataInputStream) -> T): T =
            Socket().use { s ->
                s.connect(InetSocketAddress(LOOPBACK, port), 500)
                s.soTimeout = (timeoutMs + 3_000).toInt()
                s.tcpNoDelay = true
                val input = DataInputStream(BufferedInputStream(s.getInputStream()))
                val nonce = ByteArray(NONCE).also(input::readFully)
                val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                out.writeUTF(op)
                out.writeUTF(arg)
                out.writeLong(timeoutMs)
                out.write(sign(token, nonce, op, arg, timeoutMs))
                out.flush()
                read(input)
            }

        fun ping(): Int? = runCatching { call("ping") { it.readInt() } }.getOrNull()

        fun run(op: Op, timeoutMs: Long): Shell.Result? = runCatching {
            call("run", op.name, timeoutMs) {
                val code = it.readInt()
                val bytes = ByteArray(it.readInt()).also(it::readFully)
                Shell.Result(code, String(bytes))
            }
        }.getOrNull()

        fun rekey(next: ByteArray): Boolean = runCatching { call("rekey", hex(next)) { it.readInt() } == 0 }.getOrDefault(false)

        fun exit() {
            runCatching { call("exit") { it.readInt() } }
        }
    }
}
