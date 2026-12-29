package com.sona.assistant

import android.Manifest
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.util.Log

/** Makes Sona selectable as the phone's default assistant. */
class SonaVoiceInteractionService : VoiceInteractionService() {
    override fun onCreate() {
        super.onCreate()
        Sona.init(applicationContext)
        // As the default assistant, start the wake word on its own when the phone starts it.
        if (Prefs.wakeEnabled(applicationContext) &&
            Permissions.granted(applicationContext, Manifest.permission.RECORD_AUDIO)
        ) {
            WakeService.start(applicationContext)
        }
    }

    /** The user long-pressed the home button while the phone is locked. */
    override fun onLaunchVoiceAssistFromKeyguard() {
        try {
            startActivity(SonaAssist.intent(this))
        } catch (e: Exception) {
            Log.w(TAG, "keyguard assist launch failed", e)
        }
    }

    companion object {
        private const val TAG = "SonaAssist"
    }
}

class SonaVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession =
        SonaVoiceInteractionSession(this)
}

/** Opens Sona when Android starts the assistant from the home button or gesture. */
class SonaVoiceInteractionSession(private val host: VoiceInteractionSessionService) :
    VoiceInteractionSession(host) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        try {
            startVoiceActivity(SonaAssist.intent(host))
        } catch (e: Exception) {
            Log.w(TAG, "session assist launch failed", e)
        }
        hide()
    }

    companion object {
        private const val TAG = "SonaAssistSession"
    }
}
