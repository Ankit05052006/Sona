package com.sona.assistant

import java.util.Locale

/** What the camera should open for. */
enum class CameraMode { PHOTO, SELFIE, VIDEO }

/**
 * Reads "take a photo", "take a selfie", "record a video" and "open camera".
 * Pure Kotlin, so it has unit tests.
 */
object CameraWords {

    fun parse(raw: String): CameraMode? {
        val t = raw.lowercase(Locale.US).trim().trimEnd('.', '!', '?')
        // "photo gallery" and "open gallery" are not camera commands.
        if (AppMatch.isGallery(raw)) return null
        return when {
            Regex("\\b(selfie|front camera|front cam)\\b").containsMatchIn(t) -> CameraMode.SELFIE
            Regex("\\b(record|shoot|take|capture)\\b.*\\bvideo\\b|\\bvideo camera\\b|\\bvideo recording\\b")
                .containsMatchIn(t) -> CameraMode.VIDEO
            Regex("\\b(camera|photo|picture|pic|snap)\\b").containsMatchIn(t) -> CameraMode.PHOTO
            else -> null
        }
    }

    fun value(mode: CameraMode): String = mode.name.lowercase(Locale.US)

    fun parseValue(text: String): CameraMode = when (text.trim().lowercase(Locale.US)) {
        "selfie" -> CameraMode.SELFIE
        "video" -> CameraMode.VIDEO
        else -> CameraMode.PHOTO
    }
}
