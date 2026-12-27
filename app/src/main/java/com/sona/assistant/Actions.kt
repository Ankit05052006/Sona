package com.sona.assistant

import android.Manifest
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat

/** What a contact search found: one contact, a choice question, or a plain failure. */
sealed class ContactResolution {
    data class Found(val name: String, val number: String) : ContactResolution()
    data class Asked(
        val reply: String,
        val options: List<ContactOption>,
        val kind: PendingKind,
        val text: String
    ) : ContactResolution()
    data class Failed(val reply: String) : ContactResolution()
}

/** Every Android action Sona can run itself. Each function returns what Sona says. */
object Actions {
    private const val TAG = "SonaActions"

    private fun granted(c: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(c, permission) == PackageManager.PERMISSION_GRANTED

    /** True when Android may block a screen open from the background. */
    private fun blockedInBackground(c: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !AppForeground.visible &&
            !Permissions.canOpenFromBackground(c)

    /** Tells the user why nothing opened, and posts a notification they can tap. */
    private fun blockedMessage(c: Context): String {
        WakeService.notifyBlocked(c)
        return Permissions.BLOCKED_ACTION_MESSAGE
    }

    /** Opens an intent and reports back. Reports a clear message when Android blocks it. */
    fun launch(c: Context, intent: Intent, ok: String, fail: String = "I could not do that."): String {
        if (blockedInBackground(c)) return blockedMessage(c)
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(intent)
            ok
        } catch (e: Exception) {
            Log.w(TAG, "launch failed", e)
            fail.trimEnd('.') + ". Reason: " + FaultText.cause(e)
        }
    }

    // ---- camera ----

    fun openCamera(c: Context, mode: CameraMode = CameraMode.PHOTO): String {
        // Opening the system camera does NOT need Sona's CAMERA permission.
        // The camera app takes the photo. Sona only opens it.
        val intent = when (mode) {
            CameraMode.VIDEO -> Intent(MediaStore.ACTION_VIDEO_CAPTURE)
            CameraMode.SELFIE -> Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                // Ask the camera app for the front camera.
                putExtra("android.intent.extras.CAMERA_FACING", 1)
            }
            CameraMode.PHOTO -> Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        }
        val ok = when (mode) {
            CameraMode.VIDEO -> "Opening the video camera."
            CameraMode.SELFIE -> "Opening the camera for a selfie."
            CameraMode.PHOTO -> "Opening the camera."
        }
        return launch(c, intent, ok, "I could not open the camera.")
    }

    // ---- location ----

    fun location(c: Context): String {
        val fine = ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            // Open location settings so the user can turn GPS on and allow access.
            val opened = launch(c, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), "Location is off. Allow location for Sona in Settings, then ask again.", "I could not open location settings.")
            return opened
        }
        val lm = c.getSystemService(android.location.LocationManager::class.java)
            ?: return "This phone has no location service."
        val loc = try {
            lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(android.location.LocationManager.PASSIVE_PROVIDER)
        } catch (_: Exception) { null }
        if (loc == null) return "I cannot get your location right now. Turn on GPS and try again."
        return "Your location is ${loc.latitude}, ${loc.longitude}."
    }

    // ---- apps ----

    /**
     * Known package names for common apps. Used as a fallback and for package aliases.
     * The main path reads every app that has a launcher icon on this phone.
     */
    private val appList: List<Pair<String, List<String>>> = listOf(
        "WhatsApp" to listOf("com.whatsapp"),
        "YouTube" to listOf("com.google.android.youtube"),
        "YouTube Music" to listOf("com.google.android.apps.youtube.music"),
        "JioSaavn" to listOf("com.jio.media.jiobeats"),
        "Gaana" to listOf("com.gaana"),
        "SoundCloud" to listOf("com.soundcloud.android"),
        "Amazon Music" to listOf("com.amazon.mp3"),
        "Wynk" to listOf("com.wynk.music"),
        "Deezer" to listOf("deezer.android.app"),
        "VLC" to listOf("org.videolan.vlc"),
        "Gmail" to listOf("com.google.android.gm"),
        "Chrome" to listOf("com.android.chrome"),
        "Maps" to listOf("com.google.android.apps.maps"),
        "Play Store" to listOf("com.android.vending"),
        "Instagram" to listOf("com.instagram.android"),
        "Facebook" to listOf("com.facebook.katana"),
        "Spotify" to listOf("com.spotify.music"),
        "Telegram" to listOf("org.telegram.messenger"),
        "Netflix" to listOf("com.netflix.mediaclient"),
        "Photos" to listOf("com.google.android.apps.photos"),
        "Clock" to listOf("com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage"),
        "Calculator" to listOf("com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator"),
        "Calendar" to listOf("com.google.android.calendar", "com.samsung.android.calendar"),
        "Phone" to listOf("com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer"),
        "Messages" to listOf("com.google.android.apps.messaging", "com.samsung.android.messaging"),
        "Files" to listOf("com.google.android.documentsui", "com.android.documentsui"),
    )

    /** One app that can be opened, with every package that belongs to its name. */
    private data class AppTarget(val label: String, val packages: List<String>)

    /** All apps with a launcher icon on this phone, plus known aliases for installed apps. */
    private fun installedApps(c: Context): List<AppEntry> {
        val pm = c.packageManager
        val found = LinkedHashMap<String, AppEntry>()
        try {
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val list = pm.queryIntentActivities(main, 0)
            for (info in list) {
                val pkg = info.activityInfo?.packageName ?: continue
                val label = try { info.loadLabel(pm).toString().trim() } catch (_: Exception) { "" }
                if (label.isBlank()) continue
                found.putIfAbsent(pkg, AppEntry(label, pkg))
            }
        } catch (e: Exception) {
            Log.w(TAG, "installed app scan failed", e)
        }
        // Keep known names and package aliases working even when a ROM hides a launcher entry.
        for ((name, packages) in appList) {
            for (pkg in packages) {
                if (found.containsKey(pkg)) continue
                val installed = try { pm.getLaunchIntentForPackage(pkg) != null } catch (_: Exception) { false }
                if (installed) found[pkg] = AppEntry(name, pkg)
            }
        }
        // Include every installed app that has a launch screen, even if it has no launcher icon.
        try {
            for (info in pm.getInstalledApplications(0)) {
                val pkg = info.packageName ?: continue
                if (found.containsKey(pkg)) continue
                val launches = try { pm.getLaunchIntentForPackage(pkg) != null } catch (_: Exception) { false }
                if (!launches) continue
                val label = try { pm.getApplicationLabel(info).toString().trim() } catch (_: Exception) { "" }
                if (label.isBlank()) continue
                found[pkg] = AppEntry(label, pkg)
            }
        } catch (e: Exception) {
            Log.w(TAG, "full app scan failed", e)
        }
        return found.values.toList()
    }

    private fun fallbackApp(query: String): Pair<String, List<String>>? {
        val raw = query.lowercase().trim().removePrefix("the ").trim()
        val q = (AppAliases.map[raw] ?: raw).removeSuffix(" application").removeSuffix(" app").trim()
        if (q.isBlank()) return null
        val flat = q.replace(" ", "")
        appList.firstOrNull { (name, _) ->
            val n = name.lowercase()
            n == q || n.replace(" ", "") == flat
        }?.let { return it }
        return appList.firstOrNull { (name, _) ->
            val n = name.lowercase()
            q.length >= 3 && (n.startsWith(q) || n.contains(q) || q.contains(n))
        }
    }

    /** Finds any app on this phone by its shown name, alias or package name. */
    private fun resolveApp(c: Context, query: String): AppTarget? {
        val raw = query.trim()
        if (raw.isBlank()) return null
        AppMatch.pick(raw, installedApps(c))?.let { app ->
            return AppTarget(app.label, listOf(app.packageName))
        }
        val fallback = fallbackApp(raw) ?: return null
        val pm = c.packageManager
        val packages = fallback.second.filter { pkg ->
            try { pm.getLaunchIntentForPackage(pkg) != null } catch (_: Exception) { false }
        }
        if (packages.isEmpty()) return null
        return AppTarget(fallback.first, packages)
    }

    /** Canonical app name for a spoken name, or null when nothing fits. */
    internal fun appName(query: String): String? {
        val known = appList.map { AppEntry(it.first, it.second.first()) }
        AppMatch.pick(query, known)?.let { return it.label }
        return fallbackApp(query)?.first
    }

    fun openApp(c: Context, query: String): String {
        if (query.trim().isBlank()) return "Which app?"
        val app = resolveApp(c, query)
            ?: return "I did not find an app called $query on this phone."
        val pm = c.packageManager
        val intent = app.packages.firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }
            ?: return "I found ${app.label}, but it has no launch screen."
        return launch(c, intent, "Opening ${app.label}.", "I could not open ${app.label}.")
    }

    // ---- YouTube and music ----

    /** Tries each intent in order. True when the phone opened one. */
    private fun startFirst(c: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                c.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    /** Opens YouTube search results for the words, in the YouTube app if it is installed. */
    fun youtubeSearch(c: Context, query: String): String {
        if (blockedInBackground(c)) return blockedMessage(c)
        val q = query.trim().removePrefix("the ").trim()
        if (q.isBlank()) return "What should I search on YouTube?"
        val encoded = Uri.encode(q)
        val web = "https://www.youtube.com/results?search_query=$encoded"
        val tries = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse(web)).setPackage("com.google.android.youtube"),
            Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube://results?search_query=$encoded")),
            Intent(Intent.ACTION_VIEW, Uri.parse(web))
        )
        return if (startFirst(c, tries)) "Opening YouTube search for $q."
        else "I could not open YouTube. Check that YouTube is installed."
    }

    /** Plays or searches a song in one app, which can be any app on this phone. */
    fun playOn(c: Context, query: String, appQuery: String): String {
        if (blockedInBackground(c)) return blockedMessage(c)
        val q = query.trim()
        if (q.isBlank()) return "What should I play?"
        val app = resolveApp(c, appQuery)
            ?: return "I did not find an app called $appQuery on this phone."
        return playOnTarget(c, q, app)
    }

    private fun playOnTarget(c: Context, q: String, app: AppTarget): String {
        if (blockedInBackground(c)) return blockedMessage(c)
        val pm = c.packageManager
        val pkg = app.packages.firstOrNull { pm.getLaunchIntentForPackage(it) != null }
            ?: return "I did not find ${app.label} on this phone."
        Prefs.setLastPlayed(c, q, app.label)
        val label = app.label
        if (pkg == "com.google.android.youtube" || label.equals("YouTube", ignoreCase = true)) {
            return youtubeSearch(c, q)
        }
        val encoded = Uri.encode(q)
        val tries = ArrayList<Intent>()
        // Most music apps use this standard voice-play intent to play the named song.
        tries.add(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(SearchManager.QUERY, q)
            setPackage(pkg)
        })
                // Search links for music apps. Each link opens the song search in that app.
        val links = when {
            pkg == "com.spotify.music" ->
                listOf("spotify:search:$encoded", "https://open.spotify.com/search/$encoded")
            pkg == "com.google.android.apps.youtube.music" || label.contains("youtube music", true) ->
                listOf("https://music.youtube.com/search?q=$encoded")
            pkg == "com.jio.media.jiobeats" -> listOf("https://www.jiosaavn.com/search/$encoded")
            pkg == "com.gaana" -> listOf("https://gaana.com/search/$encoded")
            pkg == "com.wynk.music" -> listOf("https://wynk.in/music/search?q=$encoded")
            pkg == "com.soundcloud.android" -> listOf("https://soundcloud.com/search?q=$encoded")
            pkg == "deezer.android.app" ->
                listOf("deezer://www.deezer.com/search/$encoded", "https://www.deezer.com/search/$encoded")
            pkg == "com.amazon.mp3" -> listOf("https://music.amazon.in/search/$encoded")
            else -> emptyList()
        }
        for (link in links) {
            tries.add(Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(pkg))
        }
        tries.add(Intent(Intent.ACTION_SEARCH).apply {
            putExtra(SearchManager.QUERY, q)
            setPackage(pkg)
        })
        if (startFirst(c, tries)) return "Playing $q on $label."
        val home = pm.getLaunchIntentForPackage(pkg)
            ?: return "I did not find $label on this phone."
        return launch(c, home, "Opening $label. Search for $q and press play.", "I could not open $label.")
    }

    // ---- calls and WhatsApp ----

    private fun loadContacts(c: Context): List<ContactEntry> {
        val all = ArrayList<ContactEntry>()
        try {
            c.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val n = cur.getString(0) ?: continue
                    val p = cur.getString(1) ?: continue
                    all.add(ContactEntry(n, p.replace(" ", "")))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "contacts read failed", e)
        }
        return all
    }

    /**
     * Finds the contact for a call or WhatsApp action.
     * When more than one contact fits, it asks which one first.
     */
    fun resolveContact(
        c: Context,
        who: String,
        kind: PendingKind,
        text: String = "",
        lang: String? = null
    ): ContactResolution {
        val rawName = who.trim().removePrefix("to ").trim()
        // Saved corrections come first, so a known misheard name finds the right contact.
        val name = Corrections.applyAlias(rawName, Prefs.contactAliases(c))
        if (name.isBlank()) {
            return ContactResolution.Failed(
                when (kind) {
                    PendingKind.CALL -> "Who should I call?"
                    PendingKind.SMS -> "Who should I send the text to?"
                    else -> "Who should I message on WhatsApp?"
                }
            )
        }
        when (val pick = ContactMatch.pick(name, loadContacts(c))) {
            is ContactPick.One -> {
                PendingCall.clear()
                return ContactResolution.Found(pick.name, pick.number)
            }
            is ContactPick.Options -> {
                PendingCall.set(pick.options, kind, text, lang, query = name)
                return ContactResolution.Asked(
                    ContactChoicePrompt.text(pick.options, kind), pick.options, kind, text
                )
            }
            ContactPick.None -> PendingCall.clear()
        }
        val digits = if (kind == PendingKind.CALL) name.filter { it.isDigit() || it == '+' }
        else name.filter { it.isDigit() }
        val minDigits = if (kind == PendingKind.CALL) 3 else 5
        if (digits.length >= minDigits) return ContactResolution.Found(digits, digits)
        return ContactResolution.Failed("I did not find $name in your contacts.")
    }

    /** Calls directly when the contact is clear. Asks which one when more than one fits. */
    fun call(c: Context, who: String, lang: String? = null): String =
        when (val r = resolveContact(c, who, PendingKind.CALL, "", lang)) {
            is ContactResolution.Found -> dial(c, r.name, r.number)
            is ContactResolution.Asked -> r.reply
            is ContactResolution.Failed -> r.reply
        }

    /** Finds the contact and asks once to open WhatsApp with the text typed in. Sona never sends it. */
    fun whatsappMessage(c: Context, who: String, message: String, lang: String? = null): String {
        val text = message.trim()
        val kind = PendingKind.WHATSAPP_CHAT
        return when (val r = resolveContact(c, who, kind, text, lang)) {
            is ContactResolution.Found -> PendingConfirm.askContact(kind, r.name, r.number, text, lang)
            is ContactResolution.Asked -> r.reply
            is ContactResolution.Failed -> r.reply
        }
    }

    /** Finds the contact and asks once to open the chat. Cannot start a WhatsApp call. */
    fun whatsappChat(c: Context, who: String, announceCall: Boolean = false, lang: String? = null): String {
        val kind = if (announceCall) PendingKind.WHATSAPP_CALL else PendingKind.WHATSAPP_CHAT
        return when (val r = resolveContact(c, who, kind, "", lang)) {
            is ContactResolution.Found -> PendingConfirm.askContact(kind, r.name, r.number, "", lang)
            is ContactResolution.Asked -> r.reply
            is ContactResolution.Failed -> r.reply
        }
    }

        /** Builds the spoken prompt for a list of contact choices. Calls use 1 or 2 with no cancel. */
    /** Builds the spoken prompt for a list of contact choices. Calls use 1 or 2 with no cancel. */
        private fun askWhichContact(options: List<ContactOption>, action: String): String {
        return ContactChoicePrompt.text(options, pendingKindForAction(action))
    }

    fun openWhatsAppChat(
        c: Context,
        label: String,
        number: String,
        announceCall: Boolean = false,
        text: String = ""
    ): String {
        if (blockedInBackground(c)) return blockedMessage(c)
        val digits = number.filter { it.isDigit() }
        if (digits.length < 5) return "I do not have a phone number for $label."
        val intro = when {
            announceCall ->
                "I cannot start a WhatsApp call. Opening the chat with $label. Tap the call button there."
            text.isNotBlank() ->
                "Opening WhatsApp chat with $label. Your message is typed in. Tap send."
            else ->
                "Opening WhatsApp chat with $label. Type your message and tap send."
        }
        val url = if (text.isBlank()) "https://wa.me/$digits"
        else "https://wa.me/$digits?text=" + Uri.encode(text)
        val tries = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.whatsapp"),
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        )
        return if (startFirst(c, tries)) intro
        else "I could not open WhatsApp. Check that WhatsApp is installed."
    }

    /** Starts the call to one chosen contact. */
    fun dial(c: Context, label: String, number: String): String {
        val canCall = granted(c, Manifest.permission.CALL_PHONE)
        val action = if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:" + Uri.encode(number)))
        val reply = if (canCall) "Calling $label." else "Opening the dialer for $label. Allow the phone permission and I can dial it myself."
        return launch(c, intent, reply, "I could not start the call.")
    }

        fun endCall(c: Context): String {
        val canUseTelecom = Build.VERSION.SDK_INT >= 28 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.ANSWER_PHONE_CALLS) ==
            PackageManager.PERMISSION_GRANTED
        if (canUseTelecom) {
            val telecom = c.getSystemService(TelecomManager::class.java)
            if (telecom != null) {
                try {
                    // Call endCall() directly. Some phones report isInCall false for VoLTE and dual SIM calls.
                    if (telecom.endCall()) return "Call ended."
                } catch (e: Exception) {
                    Log.w(TAG, "endCall failed", e)
                }
            }
        }
        // Phone and WhatsApp calls can block the Telecom route. Tap the red End button on the screen.
        ScreenAgent.hangUpCall(c)?.let { return it }
        if (Build.VERSION.SDK_INT < 28) return "This Android version does not let apps end calls."
        if (!canUseTelecom) return "Allow the End and answer calls permission in Sona Settings first."
        return "There is no call to end, or Android did not let me end it. Check the phone permission. " +
            "Some phones do not let other apps hang up a call. For WhatsApp calls, turn on Screen control in Settings."
    }

    @Suppress("DEPRECATION")
    fun answerCall(c: Context): String {
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED)
            return "Give me the phone permission first, then I can answer calls."
        val telecom = c.getSystemService(TelecomManager::class.java)
            ?: return "This phone has no call service."
        return try {
            telecom.acceptRingingCall()
            "Answering."
        } catch (e: Exception) {
            Log.w(TAG, "answer failed", e)
            "The phone blocked me from answering. Reason: " + FaultText.cause(e)
        }
    }

    // ---- hardware ----

    fun torch(c: Context, on: Boolean): String {
        val manager = c.getSystemService(CameraManager::class.java)
            ?: return "This phone has no flashlight."
        return try {
            val id = manager.cameraIdList.firstOrNull { cameraId ->
                val ch = manager.getCameraCharacteristics(cameraId)
                ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "This phone has no flashlight."
            manager.setTorchMode(id, on)
            if (on) "Flashlight on." else "Flashlight off."
        } catch (e: Exception) {
            Log.w(TAG, "torch failed", e)
            FaultText.actionFailed("change the flashlight", e)
        }
    }

    fun volume(c: Context, up: Boolean): String {
        val audio = c.getSystemService(AudioManager::class.java) ?: return "I could not find the volume."
        return try {
            audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                0
            )
            if (up) "Louder." else "Quieter."
        } catch (e: Exception) {
            Log.w(TAG, "volume failed", e)
            FaultText.actionFailed("change the volume", e)
        }
    }

    fun ringer(c: Context, silent: Boolean): String {
        val audio = c.getSystemService(AudioManager::class.java) ?: return "I could not find the ringer."
        return try {
            audio.ringerMode = if (silent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
            if (silent) "Phone is silent." else "Ringer is on."
        } catch (e: Exception) {
            Log.w(TAG, "ringer failed", e)
            "Android blocked the ringer change. Allow do not disturb access for Sona. Reason: " + FaultText.cause(e)
        }
    }

    // ---- clocks ----

    fun setAlarm(c: Context, hour: Int, minute: Int): String {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Sona alarm")
        }
        val h12 = when {
            hour == 0 -> "12"
            hour > 12 -> (hour - 12).toString()
            else -> hour.toString()
        }
        val ampm = if (hour < 12) "AM" else "PM"
        val time = "$h12:${minute.toString().padStart(2, '0')} $ampm"
        return launch(c, intent, "Alarm set for $time.", "I could not set the alarm.")
    }

    fun setTimer(c: Context, seconds: Int, label: String): String {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Sona timer")
        }
        return launch(c, intent, "Timer started for $label.", "I could not start the timer.")
    }

    // ---- system panels ----

    fun panel(c: Context, which: String): String {
        val intent = when (which) {
            "wifi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                Intent(Settings.Panel.ACTION_WIFI)
            else
                Intent(Settings.ACTION_WIFI_SETTINGS)

            "internet" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            else
                Intent(Settings.ACTION_WIRELESS_SETTINGS)

            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "airplane" -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            "sound" -> Intent(Settings.ACTION_SOUND_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }
        return launch(c, intent, "Opening $which settings. Android does not let me switch it on my own.", "I could not open settings.")
    }

    // ---- search ----

    fun webSearch(c: Context, query: String): String {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        return launch(c, intent, "Searching for $query.", "I could not open the browser.")
    }

    fun navigate(c: Context, place: String): String {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place)))
        return launch(c, intent, "Opening the map for $place.", "I could not open the map.")
    }

    /** Known music apps, best first. */
    private val musicPackages = listOf(
        "com.google.android.apps.youtube.music", "com.spotify.music", "com.jio.media.jiobeats",
        "com.gaana", "com.wynk.music", "com.soundcloud.android", "deezer.android.app", "com.amazon.mp3"
    )

    fun play(c: Context, query: String): String {
        if (blockedInBackground(c)) return blockedMessage(c)
        val q = query.trim()
        if (q.isBlank()) return "What should I play?"
        // Use the last music app first, so repeated songs go to the same place.
        val last = Prefs.lastPlayedApp(c)
        if (last.isNotBlank()) {
            resolveApp(c, last)?.let { return playOnTarget(c, q, it) }
        }
        // Use a known music app on this phone, so one app starts and no chooser opens.
        val known = installedApps(c)
            .filter { it.packageName in musicPackages }
            .minByOrNull { musicPackages.indexOf(it.packageName) }
        if (known != null) {
            return playOnTarget(c, q, AppTarget(known.label, listOf(known.packageName)))
        }
        val generic = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .putExtra(SearchManager.QUERY, q)
        if (startFirst(c, listOf(generic))) {
            Prefs.setLastPlayed(c, q, "")
            return "Playing $q."
        }
        // No default music app. Pick any music app that is really on this phone.
        val music = installedApps(c)
            .filter { AppMatch.isMusicApp(it) && !AppMatch.norm(it.label).contains("record") }
            .sortedBy { AppMatch.norm(it.label).length }
            .firstOrNull()
        if (music != null) {
            return playOnTarget(c, q, AppTarget(music.label, listOf(music.packageName)))
        }
        resolveApp(c, "YouTube")?.let { return playOnTarget(c, q, it) }
        return "I did not find a music app on this phone."
    }

    /** Repeats the last song, video, or app play request. */
    fun playAgain(c: Context): String {
        val query = Prefs.lastPlayedQuery(c)
        if (query.isBlank()) return "Nothing to play again yet. Play a song first."
        val app = Prefs.lastPlayedApp(c)
        return if (app.isBlank()) play(c, query) else playOn(c, query, app)
    }

    /** Opens a web link saved in a user skill. */
    fun openUrl(c: Context, url: String): String {
        val clean = url.trim()
        if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) {
            return "I can only open web links."
        }
        return launch(c, Intent(Intent.ACTION_VIEW, Uri.parse(clean)), "Opening link.", "I could not open the link.")
    }

    // ---- phone info ----

    fun battery(c: Context): String {
        val bm = c.getSystemService(BatteryManager::class.java)
        val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        return if (level < 0) "I could not read the battery." else "The battery is at $level percent."
    }
}
