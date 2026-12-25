package com.sona.assistant

import android.content.Context
import android.content.Intent

/** Builds the intent that opens Sona ready to listen when it is the default assistant. */
object SonaAssist {
    const val EXTRA_ASSIST = "assist"

    fun intent(c: Context): Intent =
        Intent(c, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(EXTRA_ASSIST, true)
        }
}
