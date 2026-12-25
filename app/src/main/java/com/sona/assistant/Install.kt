package com.sona.assistant

import android.content.Context
import java.util.UUID

/**
 * The licence id of this install.
 *
 * It is a random id made once and kept in app storage. It does not come from the
 * Android device id, so a new signing key or a factory reset of the system does not
 * change it. Only a real uninstall or "clear data" makes a new one.
 */
object Install {
    private const val FILE = "sona_install"
    private const val KEY = "licence_id"

    @Synchronized
    fun id(c: Context): String {
        val prefs = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY, null)
        if (!saved.isNullOrBlank()) return saved
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY, created).apply()
        return created
    }
}
