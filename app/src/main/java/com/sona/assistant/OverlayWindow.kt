package com.sona.assistant

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * On Android 15 and 16, Android allows a background screen open with "Display over other apps"
 * only while the app has a visible overlay window. Show a tiny see-through window for a moment.
 */
object OverlayWindow {
    private const val TAG = "SonaOverlay"
    private const val KEEP_MS = 3000L
    private val main = Handler(Looper.getMainLooper())
    private var view: View? = null

    /** Shows a small overlay window for a few seconds. Returns true only when the window is shown. */
    fun showBrief(c: Context): Boolean {
        if (!Permissions.canOpenFromBackground(c)) return false
        remove(c)
        return try {
            val wm = c.getSystemService(WindowManager::class.java) ?: return false
            val v = View(c)
            val params = WindowManager.LayoutParams(
                1,
                1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                alpha = 0.01f
            }
            wm.addView(v, params)
            view = v
            main.postDelayed({ remove(c) }, KEEP_MS)
            true
        } catch (e: Exception) {
            Log.w(TAG, "overlay failed", e)
            false
        }
    }

    /** Removes the small overlay window. */
    fun remove(c: Context) {
        val v = view ?: return
        view = null
        try {
            c.getSystemService(WindowManager::class.java)?.removeViewImmediate(v)
        } catch (_: Exception) {
        }
    }
}
