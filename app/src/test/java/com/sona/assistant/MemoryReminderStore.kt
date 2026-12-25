package com.sona.assistant

import android.content.Context

/** In-memory ReminderStore for JVM tests. [failWrites] simulates a phone where encryption fails. */
class MemoryReminderStore(var failWrites: Boolean = false) : ReminderStore {
    var data: String? = null
    var writes = 0

    override fun read(c: Context): String? = data

    override fun write(c: Context, value: String): Boolean {
        if (failWrites) return false
        data = value
        writes++
        return true
    }

    override fun clear(c: Context) {
        data = null
    }
}
