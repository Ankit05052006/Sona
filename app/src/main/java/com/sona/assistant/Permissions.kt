package com.sona.assistant

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

/** One list of the permissions Sona asks for, used by Settings and the self-test screen. */
object Permissions {

    val all: List<Pair<String, String>> = listOf(
        Manifest.permission.RECORD_AUDIO to "Microphone",
        Manifest.permission.CAMERA to "Camera",
        Manifest.permission.ACCESS_FINE_LOCATION to "Location",
        Manifest.permission.CALL_PHONE to "Make calls",
        Manifest.permission.ANSWER_PHONE_CALLS to "End and answer calls",
        Manifest.permission.READ_PHONE_STATE to "Phone state",
        Manifest.permission.READ_CONTACTS to "Contacts",
        Manifest.permission.READ_CALENDAR to "Calendar",
        Manifest.permission.POST_NOTIFICATIONS to "Notifications",
    )

    /** One plain sentence for each permission: why Sona asks for it. */
    private val reasons: Map<String, String> = mapOf(
        Manifest.permission.RECORD_AUDIO to "Hears your voice and Hey Sona. No recordings are saved.",
        Manifest.permission.CAMERA to "Only used if a camera command needs it. Opening the camera app needs no permission.",
        Manifest.permission.ACCESS_FINE_LOCATION to "Answers where am i from the phone's last known place.",
        Manifest.permission.CALL_PHONE to "Dials a contact at once. Without it Sona opens the dialer.",
        Manifest.permission.ANSWER_PHONE_CALLS to "Ends a call when you say hang up and answers when you ask.",
        Manifest.permission.READ_PHONE_STATE to "Lets Sona know when a call is ringing or active.",
        Manifest.permission.READ_CONTACTS to "Finds the right contact for calls, WhatsApp and text messages.",
        Manifest.permission.READ_CALENDAR to "Reads your calendar for today, tomorrow or this week.",
        Manifest.permission.POST_NOTIFICATIONS to "Shows reminders and alerts from Sona."
    )

    fun purpose(permission: String): String =
        reasons[permission] ?: "Used only for the command that needs it."

    fun notificationListenerEnabled(c: Context): Boolean = try {
        val flat = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: return false
        flat.split(":").any { it.substringBefore('/') == c.packageName }
    } catch (_: Exception) {
        false
    }

    fun openNotificationListenerSettings(c: Context) {
        startFirst(c, listOf(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), appDetailsIntent(c)))
    }

    /** True when the user turned on Sona's screen agent in Accessibility settings. */
    fun accessibilityServiceEnabled(c: Context): Boolean = try {
        val flat = Settings.Secure.getString(
            c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        flat.split(":").any {
            it.substringBefore('/') == c.packageName && it.contains("ScreenAgentService")
        }
    } catch (_: Exception) {
        false
    }

    fun canWriteSettings(c: Context): Boolean = try {
        Settings.System.canWrite(c)
    } catch (_: Exception) {
        false
    }

    fun writeSettingsIntent(c: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + c.packageName))

    fun openWriteSettings(c: Context) {
        startFirst(c, listOf(writeSettingsIntent(c), appDetailsIntent(c)))
    }

    /** Opens the Accessibility list for the direct build's optional screen agent. */
    fun openAccessibilitySettings(c: Context) {
        startFirst(c, listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), appDetailsIntent(c)))
    }

    fun granted(c: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(c, permission) == PackageManager.PERMISSION_GRANTED

    /** True when Android lets Sona screen calls. Null when the phone cannot do it. */
    fun screeningRoleHeld(c: Context): Boolean? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val manager = c.getSystemService(RoleManager::class.java) ?: return null
        if (!manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return null
        return manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    /** Opens the Android dialog that gives Sona the call screening role. */
    fun askForScreeningRole(c: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val manager = c.getSystemService(RoleManager::class.java) ?: return
        if (!manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return
        try {
            c.startActivity(manager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
        } catch (_: Exception) {
        }
    }

    /** True when Sona is the phone's default assistant. Null when the phone cannot do it. */
    fun assistantRoleHeld(c: Context): Boolean? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val manager = c.getSystemService(RoleManager::class.java) ?: return null
        if (!manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) return null
        return manager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
    }

    /** The Android dialog that makes Sona the default assistant. Null on older phones. */
    fun assistantRoleIntent(c: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val manager = c.getSystemService(RoleManager::class.java) ?: return null
        if (!manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) return null
        return try {
            manager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
        } catch (e: Exception) {
            Log.w(TAG, "assistant role dialog failed", e)
            null
        }
    }

    /** Opens the assistant dialog on Android 10+, or the voice input screen on older phones. */
    fun askForAssistantRole(c: Context) {
        val roleIntent = assistantRoleIntent(c)
        if (roleIntent != null) {
            try {
                c.startActivity(roleIntent)
                return
            } catch (e: Exception) {
                Log.w(TAG, "assistant role dialog failed", e)
            }
        }
        startFirst(
            c,
            listOf(
                Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
                appDetailsIntent(c)
            )
        )
    }

    // ---- background access for "Hey Sona" ----

    private const val TAG = "SonaPermissions"

    const val BLOCKED_OPEN_MESSAGE =
        "Android blocked Sona from opening the screen from the background. " +
            "Allow Display over other apps for Sona in Settings, then try again."
    const val BLOCKED_ACTION_MESSAGE =
        "Android blocked Sona from opening that from the background. " +
            "Tap the Sona notification to open Sona, or allow Display over other apps in Settings."

    /**
     * Android 10 and newer block background apps from opening an activity (Sona, the dialer,
     * the camera and so on) unless the user allows "Display over other apps".
     */
    fun canOpenFromBackground(c: Context): Boolean =
        try {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(c)
        } catch (e: Exception) {
            Log.w(TAG, "overlay check failed", e)
            false
        }

    /** True when Android does not put Sona to sleep in the background. */
    fun ignoresBatteryOptimisation(c: Context): Boolean =
        try {
            val pm = c.getSystemService(PowerManager::class.java) ?: return false
            pm.isIgnoringBatteryOptimizations(c.packageName)
        } catch (e: Exception) {
            Log.w(TAG, "battery check failed", e)
            false
        }

    /** True when Sona can show a full-screen alert that opens Sona over the lock screen. */
    fun canOpenOverLock(c: Context): Boolean =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) true
        else try {
            c.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
        } catch (e: Exception) {
            Log.w(TAG, "full-screen check failed", e)
            false
        }

    /** The screen where the user turns on full-screen notifications for Sona (Android 14+). */
    fun fullScreenIntent(c: Context): Intent =
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + c.packageName))

    /** Opens the full-screen notification setting for Sona with fallbacks for other phones. */
    fun openFullScreenSettings(c: Context) {
        val tries = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            listOf(fullScreenIntent(c), appDetailsIntent(c))
        } else {
            listOf(appDetailsIntent(c))
        }
        startFirst(c, tries)
    }

    /** The screen where the user turns on "Display over other apps" for Sona. */
    fun overlayIntent(c: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.packageName))

    /** The battery optimisation list where the user can set Sona to Unrestricted. */
    fun batteryIntent(c: Context): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    /** Opens "Display over other apps" with fallbacks for phones that rename the screen. */
    fun openOverlaySettings(c: Context) {
        val tries = listOf(
            overlayIntent(c),
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            appDetailsIntent(c)
        )
        startFirst(c, tries)
    }

    /** Opens battery optimisation settings with fallbacks for phones that rename the screen. */
    fun openBatterySettings(c: Context) {
        val tries = listOf(batteryIntent(c), appDetailsIntent(c))
        startFirst(c, tries)
    }

    private fun appDetailsIntent(c: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))

    private fun startFirst(c: Context, intents: List<Intent>) {
        for (intent in intents) {
            try {
                c.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: Exception) {
                Log.w(TAG, "settings screen failed", e)
            }
        }
    }
}

/** Tracks whether MainActivity is on screen. Used to know when Android blocks a background open. */
object AppForeground {
    @Volatile
    var visible: Boolean = false
        private set

    fun setVisible(v: Boolean) {
        visible = v
    }
}
