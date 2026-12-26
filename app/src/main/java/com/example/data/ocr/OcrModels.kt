package com.example.data.ocr

import android.graphics.Bitmap

enum class OcrEngineType(val displayName: String) {
    TESSERACT("Tesseract OCR (Offline)"),
    ML_KIT("Google ML Kit (Latin only)")
}

/**
 * Supported OCR language/engine combinations.
 * Note: Google ML Kit Text Recognition does NOT support Bengali script,
 * so Bengali and Bengali+English always run through Tesseract with bundled traineddata.
 */
enum class OcrLanguage(
    val id: String,
    val shortLabel: String,
    val displayName: String,
    val engineType: OcrEngineType,
    val tessCode: String?
) {
    BENGALI_ENGLISH(
        id = "ben+eng",
        shortLabel = "বাংলা + EN",
        displayName = "Bengali + English",
        engineType = OcrEngineType.TESSERACT,
        tessCode = "ben+eng"
    ),
    BENGALI(
        id = "ben",
        shortLabel = "বাংলা",
        displayName = "Bengali",
        engineType = OcrEngineType.TESSERACT,
        tessCode = "ben"
    ),
    ENGLISH_MLKIT(
        id = "eng_mlkit",
        shortLabel = "EN (ML Kit)",
        displayName = "English (ML Kit · Latin only)",
        engineType = OcrEngineType.ML_KIT,
        tessCode = null
    ),
    ENGLISH_TESSERACT(
        id = "eng",
        shortLabel = "EN (Tesseract)",
        displayName = "English (Tesseract)",
        engineType = OcrEngineType.TESSERACT,
        tessCode = "eng"
    )
}

data class OcrExtractionResult(
    val text: String,
    val engineName: String,
    val languageLabel: String,
    val confidencePercent: Int? = null,
    val isLowConfidence: Boolean = false,
    val warningMessage: String? = null
)

interface OcrService {
    suspend fun recognize(
        bitmap: Bitmap,
        language: OcrLanguage = OcrLanguage.BENGALI_ENGLISH,
        enhanceContrast: Boolean = true
    ): OcrExtractionResult

    suspend fun recognizeText(bitmap: Bitmap): String =
        recognize(bitmap).text
}

data class PositionedTextBlock(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val lines: List<PositionedTextLine>
)

data class PositionedTextLine(
    val left: Int,
    val top: Int,
    val text: String
)

/**
 * Pure Kotlin reading-order sorter so paragraphs, multi-column regions, and lines
 * stay ordered top-to-bottom (and left-to-right within the same horizontal band).
 */
object OcrReadingOrder {

    fun assembleReadingOrder(blocks: List<PositionedTextBlock>): String {
        if (blocks.isEmpty()) return ""

        val heights = blocks.map { (it.bottom - it.top).coerceAtLeast(1) }.sorted()
        val medianHeight = heights[heights.size / 2]
        val bandTolerance = (medianHeight * 0.45f).toInt().coerceIn(16, 80)

        val sortedByTop = blocks.sortedWith(compareBy({ it.top }, { it.left }))
        val bands = mutableListOf<MutableList<PositionedTextBlock>>()

        for (block in sortedByTop) {
            val existingBand = bands.lastOrNull()
            if (existingBand != null) {
                val bandAnchorTop = existingBand.first().top
                val bandBottom = existingBand.maxOf { it.bottom }
                // Group blocks into the same row band ONLY if they start close vertically
                // (avoids merging distinct full-width paragraphs stacked vertically)
                val closeStart = kotlin.math.abs(block.top - bandAnchorTop) <= bandTolerance
                val horizontalDisjoint = existingBand.all { prev ->
                    block.left >= prev.right - 10 || block.right <= prev.left + 10
                }
                if (closeStart && horizontalDisjoint && block.top < bandBottom) {
                    existingBand.add(block)
                    continue
                }
            }
            bands.add(mutableListOf(block))
        }

        val paragraphs = mutableListOf<String>()
        for (band in bands) {
            val orderedInBand = band.sortedBy { it.left }
            for (block in orderedInBand) {
                val orderedLines = block.lines
                    .sortedWith(compareBy({ it.top }, { it.left }))
                    .map { it.text.trim() }
                    .filter { it.isNotEmpty() }
                if (orderedLines.isNotEmpty()) {
                    paragraphs.add(orderedLines.joinToString("\n"))
                }
            }
        }
        return paragraphs.joinToString("\n\n")
    }
}
