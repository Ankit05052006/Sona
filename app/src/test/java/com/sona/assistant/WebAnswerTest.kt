package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4: web answers with a source. */
class WebAnswerTest {

    @Test
    fun readsAbstractAndSource() {
        val json = """
            {"Heading":"Delhi","AbstractText":"Delhi is the capital of India.",
             "AbstractSource":"Wikipedia","AbstractURL":"https://en.wikipedia.org/wiki/Delhi"}
        """.trimIndent()
        val r = WebAnswer.parseJson(json)
        assertNotNull(r)
        assertEquals("Delhi is the capital of India.", r!!.answer)
        assertEquals("Wikipedia", r.source)
        assertEquals("https://en.wikipedia.org/wiki/Delhi", r.url)
    }

    @Test
    fun readsDirectAnswer() {
        val json = """{"Answer":"42","AbstractText":"","AbstractSource":"","AbstractURL":""}"""
        val r = WebAnswer.parseJson(json)!!
        assertEquals("42", r.answer)
        assertEquals("DuckDuckGo", r.source)
    }

    @Test
    fun readsFirstRelatedTopicWhenThereIsNoAbstract() {
        val json = """
            {"AbstractText":"","Answer":"","RelatedTopics":[
              {"FirstURL":"https://en.wikipedia.org/wiki/India","Text":"India, officially the Republic of India"}
            ]}
        """.trimIndent()
        val r = WebAnswer.parseJson(json)!!
        assertEquals("India, officially the Republic of India", r.answer)
        assertEquals("en.wikipedia.org", r.source)
    }

    @Test
    fun readsEscapedText() {
        val json = """{"AbstractText":"He said \"hello\" to 2\npeople.","AbstractSource":"Site","AbstractURL":""}"""
        val r = WebAnswer.parseJson(json)!!
        assertTrue(r.answer.contains("\"hello\""))
        assertTrue(r.answer.contains("people."))
    }

    @Test
    fun emptyOrBadJsonGivesNull() {
        assertNull(WebAnswer.parseJson(""))
        assertNull(WebAnswer.parseJson("{}"))
        assertNull(WebAnswer.parseJson("not json"))
    }

    @Test
    fun answerLineEndsWithSource() {
        val line = WebAnswer.format(WebResult("Delhi is the capital of India.", "Wikipedia", ""))
        assertEquals("Delhi is the capital of India. Source: Wikipedia.", line)
        val fromUrl = WebAnswer.format(WebResult("A fact", "", "https://www.example.com/page?x=1"))
        assertEquals("A fact. Source: example.com.", fromUrl)
        // Text from the web is data only: tags are removed.
        val dirty = WebAnswer.format(WebResult("Hello <script> there", "Site", ""))
        assertTrue(!dirty.contains("<script>"))
    }

    @Test
    fun lookUpPhrases() {
        assertEquals("capital of France", WebAnswer.lookUp("look up capital of France"))
        assertEquals("tallest mountain", WebAnswer.lookUp("web answer tallest mountain"))
        assertNull(WebAnswer.lookUp("look up"))
        assertNull(WebAnswer.lookUp("open camera"))
    }

    @Test
    fun sourceNameStripsSchemeAndWww() {
        assertEquals("en.wikipedia.org", WebAnswer.sourceName("https://en.wikipedia.org/wiki/Delhi"))
        assertEquals("example.com", WebAnswer.sourceName("http://www.example.com/a?b=1"))
        assertEquals("", WebAnswer.sourceName(""))
    }
}
