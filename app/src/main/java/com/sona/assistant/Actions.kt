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
            fail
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
     * The only apps "open <app>" can start. Android Play does not allow scanning all apps.
     * Each package is also listed in AndroidManifest.xml under <queries>.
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

    /** Short names and common Hindi names for apps. */
    private val appAliases: Map<String, String> = mapOf(
        "wa" to "whatsapp", "wp" to "whatsapp", "watsapp" to "whatsapp",
        "व्हाट्सएप" to "whatsapp", "वट्सएप" to "whatsapp",
        "yt" to "youtube", "यूट्यूब" to "youtube", "yt music" to "youtube music",
        "insta" to "instagram", "इंस्टा" to "instagram", "इंस्टाग्राम" to "instagram",
        "fb" to "facebook", "फेसबुक" to "facebook",
        "जीमेल" to "gmail", "मैप्स" to "maps", "नक्शा" to "maps",
        "प्ले स्टोर" to "play store", "गैलरी" to "photos", "कैलकुलेटर" to "calculator",
        "घड़ी" to "clock", "कैमरा" to "camera"
    )

    /** Canonical app name for a spoken name, or null when nothing fits. */
    internal fun appName(query: String): String? = findApp(query)?.first

    private fun findApp(query: String): Pair<String, List<String>>? {
        val raw = query.lowercase().trim()
        val q = (appAliases[raw] ?: raw).removePrefix("the ").trim()
        if (q.isBlank()) return null
        val flat = q.replace(" ", "")
        // An exact name wins, so "YouTube Music" is not treated as "YouTube".
        appList.firstOrNull { (name, _) ->
            val n = name.lowercase()
            n == q || n.replace(" ", "") == flat
        }?.let { return it }
        return appList.firstOrNull { (name, _) ->
            val n = name.lowercase()
            n.startsWith(q) || n.contains(q) || q.contains(n)
        }
    }

    fun openApp(c: Context, query: String): String {
        if (query.trim().isBlank()) return "Which app?"
        val app = findApp(query) ?: return "I did not find an app called $query. I can open " +
            appList.joinToString(", ") { it.first } + "."
        val pm = c.packageManager
        val intent = app.second.firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }
            ?: return "I did not find ${app.first} on this phone."
        return launch(c, intent, "Opening ${app.first}.", "I could not open ${app.first}.")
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

    /** Plays or searches a song in one named app. */
    fun playOn(c: Context, query: String, appQuery: String): String {
        if (blockedInBackground(c)) return blockedMessage(c)
        val q = query.trim()
        if (q.isBlank()) return "What should I play?"
        val app = findApp(appQuery) ?: return "I did not find an app called $appQuery."
        Prefs.setLastPlayed(c, q, app.first)
        if (app.first == "YouTube") return youtubeSearch(c, q)
        val pm = c.packageManager
        val pkg = app.second.firstOrNull { pm.getLaunchIntentForPackage(it) != null }
            ?: return "I did not find ${app.first} on this phone."
        if (app.first == "YouTube Music") {
            val url = "https://music.youtube.com/search?q=" + Uri.encode(q)
            val tries = listOf(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pkg),
                Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(SearchManager.QUERY, q).setPackage(pkg)
            )
            if (startFirst(c, tries)) return "Opening YouTube Music for $q."
        }
        val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(SearchManager.QUERY, q)
            setPackage(pkg)
        }
        if (startFirst(c, listOf(playIntent))) return "Playing $q on ${app.first}."
        val home = pm.getLaunchIntentForPackage(pkg)
            ?: return "I did not find ${app.first} on this phone."
        return launch(c, home, "Opening ${app.first}. Search for $q and press play.", "I could not open ${app.first}.")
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
                val action = when (kind) {
                    PendingKind.CALL -> "call"
                    PendingKind.SMS -> "open the message"
                    else -> "open the chat"
                }
                return ContactResolution.Asked(
                    askWhichContact(pick.options, action), pick.options, kind, text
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

    /** Lists the contact choices and waits for "first", "second", or "cancel". */
    private fun askWhichContact(options: List<ContactOption>, action: String): String {
        val nameCounts = options.groupingBy { ContactMatch.norm(it.name) }.eachCount()
        val list = options.mapIndexed { i, o ->
            val tail = o.number.filter { it.isDigit() }.takeLast(4)
            val label = if ((nameCounts[ContactMatch.norm(o.name)] ?: 0) > 1 && tail.length == 4)
                "${o.name} (ending $tail)" else o.name
            "${i + 1}. $label"
        }.joinToString(", ")
        return if (options.size == 1)
            "I did not find an exact match. Did you mean $list? Say yes or first to $action, or cancel."
        else
            "I found more than one contact: $list. Say first, second, or cancel."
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
        if (Build.VERSION.SDK_INT < 28) return "This Android version does not let apps end calls."
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED
        ) return "Give me the phone permission first, then I can end calls."
        val telecom = c.getSystemService(TelecomManager::class.java)
            ?: return "This phone has no call service."
        return try {
            if (!telecom.isInCall) {
                "There is no call to end."
            } else if (telecom.endCall()) {
                "Call ended."
            } else {
                "The phone did not let me end the call."
            }
        } catch (e: Exception) {
            Log.w(TAG, "endCall failed", e)
            "The phone blocked me from ending the call. Turn on call screening in Settings."
        }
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
            "The phone blocked me from answering."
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
            "I could not change the flashlight."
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
            "I could not change the volume."
        }
    }

    fun ringer(c: Context, silent: Boolean): String {
        val audio = c.getSystemService(AudioManager::class.java) ?: return "I could not find the ringer."
        return try {
            audio.ringerMode = if (silent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
            if (silent) "Phone is silent." else "Ringer is on."
        } catch (e: Exception) {
            "Android blocked the ringer change. Allow do not disturb access for Sona."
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

    fun play(c: Context, query: String): String {
        Prefs.setLastPlayed(c, query, "")
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .putExtra(SearchManager.QUERY, query)
        return launch(c, intent, "Playing $query.", "I could not find music for $query.")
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
