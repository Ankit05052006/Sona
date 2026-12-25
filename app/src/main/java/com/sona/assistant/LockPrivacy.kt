package com.sona.assistant

import android.app.KeyguardManager
import android.content.Context
import android.util.Log

/** Decides whether Sona may show private data right now. */
object LockPrivacy {
    private const val TAG = "SonaLock"

    const val LOCKED_MESSAGE = "Sona is locked. Unlock your phone to see your chat and use Sona."

    /** True when the phone is locked with a PIN, pattern, password or biometric. */
    fun isSecureLocked(c: Context): Boolean = try {
        val km = c.getSystemService(KeyguardManager::class.java)
        km == null || (km.isKeyguardLocked && km.isDeviceSecure)
    } catch (e: Exception) {
        Log.w(TAG, "lock check failed", e)
        // If the check fails, hide private data.
        true
    }

    /** Pure decision: private content stays hidden while the phone is locked with a secure lock. */
    fun canShowPrivateContent(locked: Boolean, secure: Boolean): Boolean = !(locked && secure)
}
