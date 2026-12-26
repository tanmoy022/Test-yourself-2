package com.example.data.ocr

object OcrTextProcessor {

    private const val MIN_MEANINGFUL_CHARS = 25
    private const val MIN_MEANINGFUL_WORDS = 5
    private const val FULL_PAGE_MIN_DIMENSION = 1000
    private const val FULL_PAGE_SUSPICIOUS_WORD_THRESHOLD = 30

    data class TextStats(
        val charCount: Int,
        val wordCount: Int,
        val lineCount: Int,
        val isSufficientForMcq: Boolean,
        val issueMessage: String?
    )

    /**
     * Normalizes raw OCR text while strictly preserving Bengali (বাংলা) Unicode letters,
     * vowel signs (kar), conjuncts (hasanta), Bengali & English digits, dates, numbers,
     * dari (।), definitions, and paragraph breaks. Never invents or replaces uncertain words.
     */
    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        val unifiedLines = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\u00A0", " ")
            .replace("\u200B", "")
            .replace("\uFEFF", "")
            .replace("ﬁ", "fi")
            .replace("ﬂ", "fl")

        // Fix line-break hyphenation ONLY for ASCII English words; leave Bengali intact
        val dehyphenated = unifiedLines.replace(
            Regex("([A-Za-z])\\s*-\\s*\\n\\s*([a-z])")
        ) { match ->
            "${match.groupValues[1]}${match.groupValues[2]}"
        }

        val cleanedLines = dehyphenated
            .split("\n")
            .map { line ->
                line.replace(Regex("[ \\t]{2,}"), " ").trim()
            }

        val result = mutableListOf<String>()
        var consecutiveBlank = 0
        for (line in cleanedLines) {
            if (line.isEmpty()) {
                consecutiveBlank++
                if (consecutiveBlank <= 1 && result.isNotEmpty()) {
                    result.add("")
                }
            } else {
                consecutiveBlank = 0
                result.add(line)
            }
        }
        return result.joinToString("\n").trim()
    }

    fun analyze(text: String): TextStats {
        val cleaned = text.trim()
        val charCount = cleaned.length
        val words = if (cleaned.isEmpty()) {
            emptyList()
        } else {
            cleaned.split(Regex("\\s+")).filter { token ->
                token.any { it.isLetterOrDigit() }
            }
        }
        val lineCount = if (cleaned.isEmpty()) 0 else cleaned.lines().count { it.isNotBlank() }
        val issue = when {
            cleaned.isEmpty() ->
                "No readable text found. Check OCR language, lighting, rotation, or contrast."
            charCount < MIN_MEANINGFUL_CHARS || words.size < MIN_MEANINGFUL_WORDS ->
                "Extracted text is too short to generate reliable MCQs. Scan a fuller page or add more text."
            else -> null
        }
        return TextStats(
            charCount = charCount,
            wordCount = words.size,
            lineCount = lineCount,
            isSufficientForMcq = issue == null,
            issueMessage = issue
        )
    }

    /**
     * Flags when a full-page document image yields surprisingly few words so the user
     * is warned to verify language selection (e.g., Bengali vs English), focus, or rotation.
     */
    fun isSuspiciouslyShortForPage(wordCount: Int, width: Int, height: Int): Boolean {
        val maxSide = maxOf(width, height)
        return maxSide >= FULL_PAGE_MIN_DIMENSION && wordCount in 1 until FULL_PAGE_SUSPICIOUS_WORD_THRESHOLD
    }

    /**
     * Checks whether text contains Bengali Unicode block characters (U+0980..U+09FF).
     */
    fun containsBengaliScript(text: String): Boolean =
        text.any { ch -> ch in '\u0980'..'\u09FF' }

    /**
     * Produces a Unicode-aware canonical hash for duplicate detection.
     * Supports BOTH Bengali (letters, matras/marks, Bengali digits) and English.
     */
    fun normalizeForDuplicateCheck(text: String): String {
        return text
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
