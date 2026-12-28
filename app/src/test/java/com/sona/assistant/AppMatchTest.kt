package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMatchTest {

    @Test
    fun exactAppNameMatches() {
        val installed = listOf(AppEntry("Free Fire MAX", "com.example.freefiremax"))
        val picked = AppMatch.pick("Free Fire MAX", installed)
        assertEquals(AppEntry("Free Fire MAX", "com.example.freefiremax"), picked)
    }

    @Test
    fun caseInsensitiveAndSpacedQueryMatches() {
        val installed = listOf(AppEntry("Free Fire MAX", "com.example.freefiremax"))
        assertEquals(AppEntry("Free Fire MAX", "com.example.freefiremax"),
            AppMatch.pick("free fire max", installed))
        assertEquals(AppEntry("Free Fire MAX", "com.example.freefiremax"),
            AppMatch.pick("freefiremax", installed))
    }

    @Test
    fun thirdPartyMusicAppMatchesAndIsMusicApp() {
        val spotube = AppEntry("Spotube", "com.example.spotube")
        val musicolet = AppEntry("Musicolet", "com.example.musicolet")
        val pulsar = AppEntry("Pulsar", "com.example.pulsar")
        val installed = listOf(spotube, musicolet, pulsar)
        assertTrue(AppMatch.isMusicApp(spotube))
        assertTrue(AppMatch.isMusicApp(musicolet))
        assertFalse(AppMatch.isMusicApp(pulsar))
        assertEquals(spotube, AppMatch.pick("spotube", installed))
        // Non-music apps still resolve by exact or close name.
        val nonMusic = listOf(AppEntry("Free Fire MAX", "com.example.freefiremax"))
        assertEquals(AppEntry("Free Fire MAX", "com.example.freefiremax"),
            AppMatch.pick("free fire max", nonMusic))
    }

    @Test
    fun aliasesResolve() {
        val installed = listOf(
            AppEntry("WhatsApp", "com.whatsapp"),
            AppEntry("YouTube Music", "com.google.android.apps.youtube.music")
        )
        assertEquals(AppEntry("WhatsApp", "com.whatsapp"), AppMatch.pick("wa", installed))
        assertEquals(AppEntry("YouTube Music", "com.google.android.apps.youtube.music"),
            AppMatch.pick("yt music", installed))
    }

    @Test
    fun noMatchReturnsNull() {
        val installed = listOf(AppEntry("Free Fire MAX", "com.example.freefiremax"))
        assertNull(AppMatch.pick("spotube", installed))
    }

    @Test
    fun packageNameQueryReturnsExact() {
        val installed = listOf(AppEntry("Free Fire MAX", "com.example.freefiremax"))
        assertEquals(AppEntry("Free Fire MAX", "com.example.freefiremax"),
            AppMatch.pick("com.example.freefiremax", installed))
    }

    @Test
    fun galleryWithADateOpensGalleryNotCamera() {
        val installed = listOf(
            AppEntry("Camera", "com.example.camera"),
            AppEntry("Gallery", "com.example.gallery")
        )
        assertEquals(AppEntry("Gallery", "com.example.gallery"),
            AppMatch.pick("the gallery on 6 December", installed))
        assertEquals(AppEntry("Gallery", "com.example.gallery"),
            AppMatch.pick("open photo gallery on 6 december", installed))
        assertTrue(AppMatch.isGallery("gallery on 6 december"))
        assertTrue(AppMatch.isGallery("गैलरी"))
        assertTrue(AppMatch.isGallery("গ্যালারি"))
        assertFalse(AppMatch.isGallery("camera"))
    }
}
