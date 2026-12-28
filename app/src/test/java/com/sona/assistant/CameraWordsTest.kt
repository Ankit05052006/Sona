package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Phase 4: camera modes (photo, selfie, video). */
class CameraWordsTest {

    @Test
    fun photoSelfieAndVideoWords() {
        assertEquals(CameraMode.PHOTO, CameraWords.parse("open camera"))
        assertEquals(CameraMode.PHOTO, CameraWords.parse("take a photo"))
        assertEquals(CameraMode.SELFIE, CameraWords.parse("take a selfie"))
        assertEquals(CameraMode.SELFIE, CameraWords.parse("open front camera"))
        assertEquals(CameraMode.VIDEO, CameraWords.parse("record a video"))
        assertEquals(CameraMode.VIDEO, CameraWords.parse("take a video"))
        assertEquals(CameraMode.VIDEO, CameraWords.parse("video camera"))
    }

    @Test
    fun otherPhrasesAreNotCamera() {
        assertNull(CameraWords.parse("play a video"))
        assertNull(CameraWords.parse("volume up"))
        assertNull(CameraWords.parse("open Gmail"))
        // A gallery command must not open the camera.
        assertNull(CameraWords.parse("open the gallery on 6 december"))
        assertNull(CameraWords.parse("open photo gallery on 6 december"))
        assertNull(CameraWords.parse("गैलरी खोलो"))
        assertNull(CameraWords.parse("গ্যালারি খোলো"))
    }

    @Test
    fun toolValuesRoundTrip() {
        CameraMode.values().forEach { mode ->
            assertEquals(mode, CameraWords.parseValue(CameraWords.value(mode)))
        }
        assertEquals(CameraMode.PHOTO, CameraWords.parseValue(""))
        assertEquals(CameraMode.PHOTO, CameraWords.parseValue("unknown"))
    }
}
