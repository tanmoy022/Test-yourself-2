package com.example

import com.example.data.ocr.OcrTextProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTextProcessorTest {

    @Test
    fun normalize_preservesDatesNumbersNamesAndFixesHyphenation() {
        val raw = "  In   1971,\tBangladesh gained   inde-\npendence.  GDP grew   by 7.2%  in 2022.\r\n\r\n\r\nDr.  Rahman  noted ﬁndings. "
        val normalized = OcrTextProcessor.normalize(raw)

        assertTrue(normalized.contains("1971"))
        assertTrue(normalized.contains("Bangladesh"))
        assertTrue(normalized.contains("independence"))
        assertTrue(normalized.contains("7.2%"))
        assertTrue(normalized.contains("2022"))
        assertTrue(normalized.contains("findings"))
        assertFalse(normalized.contains("\r"))
        assertFalse(normalized.contains("\n\n\n"))
    }

    @Test
    fun analyze_rejectsEmptyAndTooShortText() {
        val empty = OcrTextProcessor.analyze("   ")
        assertFalse(empty.isSufficientForMcq)
        assertEquals(0, empty.wordCount)

        val short = OcrTextProcessor.analyze("Too short.")
        assertFalse(short.isSufficientForMcq)
    }

    @Test
    fun analyze_acceptsInformativeParagraph() {
        val paragraph = "Photosynthesis converts light energy into chemical energy in plants using chlorophyll and carbon dioxide."
        val stats = OcrTextProcessor.analyze(paragraph)
        assertTrue(stats.isSufficientForMcq)
        assertTrue(stats.wordCount >= 10)
    }

    @Test
    fun normalizeForDuplicateCheck_ignoresCaseAndPunctuation() {
        val h1 = OcrTextProcessor.normalizeForDuplicateCheck("What is the boiling point of water?")
        val h2 = OcrTextProcessor.normalizeForDuplicateCheck("  what IS the   boiling point of water! ")
        assertEquals(h1, h2)
    }
}
