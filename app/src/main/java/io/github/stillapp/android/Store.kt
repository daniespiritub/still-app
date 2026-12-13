// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

/** Settings and real counters, kept in SharedPreferences. */
class Settings(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("still", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = p.getBoolean("enabled", true)
        set(v) = p.edit().putBoolean("enabled", v).apply()

    /** "adb", "shizuku", "root" or null: which shell the user chose for skipping. */
    var shell: String?
        get() = p.getString("shell", null)
        set(v) = p.edit().putString("shell", v).apply()

    /** Set while Still holds Spotify (or the music stream) muted, cleared on restore. */
    var mutedBy: String?
        get() = p.getString("mutedBy", null)
        set(v) = p.edit().putString("mutedBy", v).apply()

    var volumeBeforeMute: Int
        get() = p.getInt("volumeBeforeMute", -1)
        set(v) = p.edit().putInt("volumeBeforeMute", v).apply()

    data class Today(val skipped: Int, val muted: Int, val failed: Int, val savedSeconds: Long)

    fun today(): Today {
        rollDay()
        return Today(p.getInt("d.skipped", 0), p.getInt("d.muted", 0), p.getInt("d.failed", 0), p.getLong("d.saved", 0))
    }

    fun count(key: String, savedSeconds: Long = 0) {
        rollDay()
        p.edit().putInt("d.$key", p.getInt("d.$key", 0) + 1)
            .putLong("d.saved", p.getLong("d.saved", 0) + savedSeconds)
            .putInt("t.$key", p.getInt("t.$key", 0) + 1).apply()
    }

    fun total(key: String): Int = p.getInt("t.$key", 0)

    private fun rollDay() {
        val day = LocalDate.now().toString()
        if (p.getString("d.day", null) != day) {
            p.edit().putString("d.day", day).putInt("d.skipped", 0).putInt("d.muted", 0)
                .putInt("d.failed", 0).putLong("d.saved", 0).apply()
        }
    }
}

/** A short diagnostic log, shown in the app and kept in a file across restarts. */
class DiagLog(context: Context) {
    data class Entry(val time: String, val text: String, val error: Boolean)

    private val file = File(context.filesDir, "log.txt")
    private val fmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale.ROOT)
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<Entry>> = _entries

    @Synchronized
    fun add(text: String, error: Boolean = false) {
        val e = Entry(fmt.format(Date()), text, error)
        val list = (listOf(e) + _entries.value).take(MAX)
        _entries.value = list
        runCatching {
            file.writeText(list.joinToString("\n") { "${it.time}\t${if (it.error) 1 else 0}\t${it.text.replace('\n', ' ')}" })
        }
        android.util.Log.println(if (error) android.util.Log.WARN else android.util.Log.INFO, "Still", text)
    }

    @Synchronized
    fun clear() {
        _entries.value = emptyList()
        file.delete()
    }

    private fun load(): List<Entry> = runCatching {
        file.readLines().mapNotNull { line ->
            val parts = line.split('\t', limit = 3)
            if (parts.size == 3) Entry(parts[0], parts[2], parts[1] == "1") else null
        }
    }.getOrDefault(emptyList())

    private companion object { const val MAX = 300 }
}
