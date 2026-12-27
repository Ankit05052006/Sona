package com.sona.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Phase 4 actions: calendar, media keys, SMS compose, brightness, web answers. */
object MoreActions {
    private const val TAG = "SonaMore"

    // ---- calendar ----

    /** Opens the calendar app with a filled event. The user taps save. */
    fun calendarAdd(c: Context, event: CalendarEvent): String {
        val begin = event.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val end = begin + event.durationMinutes * 60_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, event.title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
        }
        val ok = "Opening the calendar for ${event.title} at " +
            CalendarPlan.describeWhen(event.at) + ". Tap save."
        return Actions.launch(c, intent, ok, "I could not open the calendar.")
    }

    /** Reads the calendar between two times. Needs the Calendar permission. */
    fun calendarRead(c: Context, ask: CalendarAsk): String {
        if (!Permissions.granted(c, Manifest.permission.READ_CALENDAR)) {
            return "Allow Calendar for Sona in Settings, then ask again."
        }
        val from = ask.from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val to = ask.to.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = ArrayList<CalendarEvent>()
        var failure: String? = null
        try {
            c.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART),
                "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} < ? " +
                    "AND ${CalendarContract.Events.DELETED} = 0",
                arrayOf(from.toString(), to.toString()),
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { cur ->
                while (cur.moveToNext() && events.size < 5) {
                    if (cur.isNull(1)) continue
                    val title = cur.getString(0)?.trim().orEmpty().ifBlank { "Event" }
                    val start = cur.getLong(1)
                    val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(start), ZoneId.systemDefault())
                    events.add(CalendarEvent(title, at))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "calendar read failed", e)
            failure = FaultText.cause(e)
        }
        if (failure != null) return "I could not read the calendar on this phone. Reason: " + failure
        return CalendarPlan.formatList(events, ask.label)
    }

    // ---- media keys ----

    fun mediaKey(c: Context, key: MediaKey): String {
        val audio = c.getSystemService(AudioManager::class.java)
            ?: return "I could not find the media controls."
        val code = when (key) {
            MediaKey.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaKey.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaKey.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            MediaKey.STOP -> KeyEvent.KEYCODE_MEDIA_STOP
        }
        return try {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            when (key) {
                MediaKey.PLAY_PAUSE -> "Play or pause sent to the music app."
                MediaKey.NEXT -> "Next track."
                MediaKey.PREVIOUS -> "Previous track."
                MediaKey.STOP -> "Stop sent to the music app."
            }
        } catch (e: Exception) {
            Log.w(TAG, "media key failed", e)
            FaultText.actionFailed("control the music", e)
        }
    }

    // ---- SMS compose ----

    /** Opens the SMS app with the number and text filled in. Sona never taps send. */
    fun openSmsCompose(c: Context, label: String, number: String, text: String): String {
        val digits = number.filter { it.isDigit() || it == '+' }
        if (digits.length < 3) return "I do not have a phone number for $label."
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
            if (text.isNotBlank()) putExtra("sms_body", text)
        }
        val ok = if (text.isBlank()) "Opening a text message to $label."
        else "Opening a text message to $label. Your text is typed in. Tap send."
        return Actions.launch(c, intent, ok, "I could not open the message app.")
    }

    // ---- brightness ----

    fun brightness(c: Context, cmd: BrightnessCmd): String {
        // Android needs the special "Modify system settings" access for this.
        if (!Settings.System.canWrite(c)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:" + c.packageName)
            )
            return Actions.launch(
                c, intent,
                "Allow Modify system settings for Sona, then ask again.",
                "I could not open settings."
            )
        }
        return try {
            val current = Settings.System.getInt(
                c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128
            ).coerceIn(0, 255)
            val next = when (cmd) {
                BrightnessCmd.Up -> (current + 51).coerceAtMost(255)
                BrightnessCmd.Down -> (current - 51).coerceAtLeast(0)
                BrightnessCmd.Max -> 255
                is BrightnessCmd.Set -> Math.round(cmd.percent * 255 / 100.0).toInt().coerceIn(0, 255)
            }
            val saved = Settings.System.putInt(
                c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, next
            )
            if (!saved) return "Android did not let me change the brightness."
            val percent = Math.round(next * 100 / 255.0).toInt()
            when (cmd) {
                BrightnessCmd.Up -> "Brighter. Brightness is at $percent percent."
                BrightnessCmd.Down -> "Dimmer. Brightness is at $percent percent."
                else -> "Brightness set to $percent percent."
            }
        } catch (e: Exception) {
            Log.w(TAG, "brightness failed", e)
            FaultText.actionFailed("change the brightness", e)
        }
    }

    // ---- web answers with sources ----

    suspend fun webAnswer(c: Context, query: String): String = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext "What should I look up?"
        if (Prefs.localOnly(c)) return@withContext "Local-only mode is on, so I cannot search the web."
        val raw = try {
            val address = "https://api.duckduckgo.com/?q=" +
                URLEncoder.encode(q, "UTF-8") +
                "&format=json&no_html=1&skip_disambig=1"
            val conn = (URL(address).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("User-Agent", "SonaAssistant")
            }
            try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAG, "web answer failed", e)
            return@withContext "I could not reach the web. Reason: " + FaultText.cause(e)
        }
        val result = WebAnswer.parseJson(raw)
        if (result == null) {
            "I did not find a quick answer for $q. Say search $q to open the web."
        } else {
            WebAnswer.format(result)
        }
    }

    // ---- translation ----

    suspend fun translate(c: Context, ask: TranslateAsk): String =
        Llm.askWithPrompt(c, TranslatePlan.system(), TranslatePlan.prompt(ask), 200)
}
