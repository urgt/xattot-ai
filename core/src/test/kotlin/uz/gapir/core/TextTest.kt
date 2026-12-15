package uz.gapir.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextTest {
    private fun words(vararg texts: String) = texts.mapIndexed { i, t -> Word(t, i * 0.5f, i * 0.5f + 0.4f) }

    @Test
    fun plainTextKeepsBreaksAndJoinedWords() {
        val words = listOf(Word("Привет.", 0f, 1f), Word("\n\n", 1f, 1f, true), Word("Как", 1f, 2f), Word("дела?", 2f, 3f))
        assertEquals("Привет.\n\nКак дела?", words.plainText())
        assertEquals("ab", listOf(Word("a", 0f, 1f), Word("b", 1f, 2f, joined = true)).plainText())
        assertEquals(2, words.paragraphs().size)
    }

    @Test
    fun uzbekClassicLetters() {
        assertEquals("koʻrinyapti chiqdi shahar", UzbekClassicLetters.convert("körinyapti çiqdi şahar"))
        assertEquals("SHOH Sher", UzbekClassicLetters.convert("ŞOH Şer"))
        val german = words("schön")
        assertEquals(german, UzbekClassicLetters.process(german, "de"))
    }

    @Test
    fun srtSplitsAtSentenceEndsAndPauses() {
        val words = listOf(
            Word("Salom.", 0f, 1.5f),
            Word("Yaxshimisiz?", 1.6f, 2.2f),
            Word("Ha.", 5f, 5.5f),
        )
        val srt = SrtExporter.export(ExportDocument(words, words.plainText()))
        assertEquals(
            "1\n00:00:00,000 --> 00:00:01,500\nSalom.\n\n" +
                "2\n00:00:01,600 --> 00:00:02,200\nYaxshimisiz?\n\n" +
                "3\n00:00:05,000 --> 00:00:05,500\nHa.\n",
            srt,
        )
    }

    @Test
    fun languageCodes() {
        assertEquals("uz", languageBase("uz-Latin-Russian"))
        assertEquals("sr", languageBase("sr_latn"))
        assertEquals("Cyrl", languageVariant("uz-Cyrl"))
        assertNull(languageVariant("ru"))
    }
}
