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

    @Test
    fun normalize_preservesBengaliLettersMatrasConjunctsDigitsAndDari() {
        val raw = "\uFEFF  ১৯৭১   সালে বাংলাদেশের   স্বাধীনতা যুদ্ধ সংঘটিত হয়।\r\n\r\n\r\nবিজ্ঞান ও প্রযুক্তি ২০২৪।  "
        val normalized = OcrTextProcessor.normalize(raw)

        assertFalse(normalized.contains("\uFEFF"))
        assertTrue(normalized.contains("১৯৭১"))
        assertTrue(normalized.contains("বাংলাদেশের"))
        assertTrue(normalized.contains("স্বাধীনতা"))
        assertTrue(normalized.contains("হয়।"))
        assertTrue(normalized.contains("২০২৪।"))
        assertFalse(normalized.contains("\n\n\n"))
    }

    @Test
    fun normalizeForDuplicateCheck_preservesDistinctBengaliHashes() {
        val q1 = OcrTextProcessor.normalizeForDuplicateCheck("বাংলাদেশের রাজধানী কী?")
        val q2 = OcrTextProcessor.normalizeForDuplicateCheck("  বাংলাদেশের   রাজধানী কী ")
        val q3 = OcrTextProcessor.normalizeForDuplicateCheck("বাংলাদেশের জাতীয় ফুল কী?")

        assertTrue("Bengali hash must not be empty", q1.isNotBlank())
        assertEquals(q1, q2)
        assertFalse("Distinct Bengali questions must have distinct hashes", q1 == q3)
    }

    @Test
    fun containsBengaliScript_detectsBengaliVsEnglish() {
        assertTrue(OcrTextProcessor.containsBengaliScript("এটি বাংলা লেখা এবং 2025"))
        assertFalse(OcrTextProcessor.containsBengaliScript("This is purely English text 2025."))
    }

    @Test
    fun isSuspiciouslyShortForPage_flagsShortFullPageOnly() {
        assertTrue(OcrTextProcessor.isSuspiciouslyShortForPage(wordCount = 18, width = 2000, height = 3000))
        assertFalse(OcrTextProcessor.isSuspiciouslyShortForPage(wordCount = 120, width = 2000, height = 3000))
        assertFalse(OcrTextProcessor.isSuspiciouslyShortForPage(wordCount = 18, width = 600, height = 400))
        assertFalse(OcrTextProcessor.isSuspiciouslyShortForPage(wordCount = 0, width = 2000, height = 3000))
    }
}
