package com.example.data.ocr

object OcrTextProcessor {

    private const val MIN_MEANINGFUL_CHARS = 25
    private const val MIN_MEANINGFUL_WORDS = 5

    data class TextStats(
        val charCount: Int,
        val wordCount: Int,
        val lineCount: Int,
        val isSufficientForMcq: Boolean,
        val issueMessage: String?
    )

    /**
     * Normalizes raw OCR text while strictly preserving names, dates, numbers,
     * percentages, definitions, formulas, and meaningful punctuation.
     */
    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        val unifiedLines = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\u00A0", " ")
            .replace("\u200B", "")
            .replace("ﬁ", "fi")
            .replace("ﬂ", "fl")

        // Fix line-break hyphenation for split English words while keeping numeric ranges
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
            cleaned.isEmpty() -> "No readable text found. Try a clearer image, better lighting, or tighter crop."
            charCount < MIN_MEANINGFUL_CHARS || words.size < MIN_MEANINGFUL_WORDS ->
                "Extracted text is too short to generate reliable MCQs. Scan a fuller paragraph or add more notes."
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
     * Produces a canonical question hash for duplicate detection.
     */
    fun normalizeForDuplicateCheck(text: String): String {
        return text
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
