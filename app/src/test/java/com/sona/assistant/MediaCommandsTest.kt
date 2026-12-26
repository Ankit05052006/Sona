package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaCommandsTest {

    private fun kind(s: String) = PhraseMatcher.match(s)?.kind
    private fun arg(s: String) = PhraseMatcher.match(s)?.arg

    @Test
    fun youtubeSearchFromOpenAndPlay() {
        assertEquals(CommandKind.YOUTUBE_SEARCH, kind("open the latest episode of Shinchan in YouTube"))
        assertEquals("the latest episode of shinchan", arg("open the latest episode of Shinchan in YouTube"))
        assertEquals(CommandKind.YOUTUBE_SEARCH, kind("play the latest episode of Shinchan on YouTube"))
        assertEquals(CommandKind.YOUTUBE_SEARCH, kind("find lofi songs on YouTube"))
        assertEquals(CommandKind.YOUTUBE_SEARCH, kind("search YouTube for lofi songs"))
        assertEquals("lofi songs", arg("search YouTube for lofi songs"))
        assertEquals("lofi songs", arg("youtube search for lofi songs"))
        assertEquals(CommandKind.YOUTUBE_SEARCH, kind("open latest episode of Shinchan in YouTube app"))
        assertEquals("lofi songs", arg("search for lofi songs on YouTube"))
    }

    @Test
    fun openYoutubeStillOpensTheApp() {
        assertEquals(CommandKind.OPEN_APP, kind("open YouTube"))
        assertEquals("youtube", arg("open YouTube"))
        assertEquals(CommandKind.OPEN_APP, kind("open YouTube Music"))
        assertEquals("youtube music", arg("open YouTube Music"))
    }

    @Test
    fun playOnNamedMusicApp() {
        assertEquals(CommandKind.PLAY_ON, kind("play shape of you on Spotify"))
        assertEquals("shape of you|||spotify", arg("play shape of you on Spotify"))
        assertEquals("song|||youtube music", arg("play song on YouTube Music"))
        assertEquals("kesariya|||jiosaavn", arg("play kesariya on JioSaavn"))
        assertEquals(CommandKind.PLAY, kind("play shape of you"))
    }

    @Test
    fun appAliasesResolve() {
        assertEquals("WhatsApp", Actions.appName("wa"))
        assertEquals("WhatsApp", Actions.appName("व्हाट्सएप"))
        assertEquals("YouTube", Actions.appName("yt"))
        assertEquals("YouTube Music", Actions.appName("yt music"))
        assertEquals("Instagram", Actions.appName("insta"))
        assertEquals("Facebook", Actions.appName("fb"))
    }

    @Test
    fun whatsappChatAndCall() {
        assertEquals(CommandKind.WHATSAPP_CALL, kind("call Ritam on WhatsApp"))
        assertEquals("ritam", arg("call Ritam on WhatsApp"))
        assertEquals(CommandKind.WHATSAPP_CALL, kind("whatsapp call Ritam"))
        assertEquals(CommandKind.WHATSAPP_CHAT, kind("whatsapp Ritam"))
        assertEquals("ritam", arg("whatsapp Ritam"))
        assertEquals(CommandKind.WHATSAPP_CHAT, kind("message Ritam on whatsapp"))
        assertEquals(CommandKind.WHATSAPP_CHAT, kind("message Ritam"))
        assertEquals(CommandKind.END_CALL, kind("hang up my WhatsApp call"))
        assertEquals(CommandKind.END_CALL, kind("end the call"))
    }
}
