package com.sona.assistant

import java.util.Locale

/** One media key Sona can send to the phone's music app. */
enum class MediaKey { PLAY_PAUSE, NEXT, PREVIOUS, STOP }

/**
 * Reads "pause music", "next song", "previous track" and "stop music".
 * Pure Kotlin, so it has unit tests. "Play <song>" stays a search command.
 */
object MediaRules {

    fun parse(raw: String): MediaKey? {
        val t = raw.lowercase(Locale.US).trim().trimEnd('.', '!', '?').replace(Regex("\\s+"), " ")
        return when (t) {
            "pause", "pause music", "pause song", "pause the music", "pause the song",
            "resume", "resume music", "resume song", "continue music", "continue the music",
            "play pause", "play or pause" -> MediaKey.PLAY_PAUSE
            "next", "next song", "next track", "next music", "skip song", "skip track", "skip" -> MediaKey.NEXT
            "previous", "previous song", "previous track", "last song", "back song",
            "previous music" -> MediaKey.PREVIOUS
            "stop music", "stop song", "stop the music", "stop the song" -> MediaKey.STOP
            else -> null
        }
    }

    /** Reads the tool value: play_pause, next, previous or stop. */
    fun fromValue(value: String): MediaKey? {
        val t = value.trim().lowercase(Locale.US).replace(' ', '_').replace('-', '_')
        return when (t) {
            "play_pause", "pause", "resume" -> MediaKey.PLAY_PAUSE
            "next", "next_track", "skip" -> MediaKey.NEXT
            "previous", "prev", "previous_track" -> MediaKey.PREVIOUS
            "stop" -> MediaKey.STOP
            else -> null
        }
    }

    fun value(key: MediaKey): String = when (key) {
        MediaKey.PLAY_PAUSE -> "play_pause"
        MediaKey.NEXT -> "next"
        MediaKey.PREVIOUS -> "previous"
        MediaKey.STOP -> "stop"
    }
}
