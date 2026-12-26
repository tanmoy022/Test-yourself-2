package com.example.data.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

/**
 * Google ML Kit Latin-script OCR.
 * Explicitly restricted to English/Latin text — ML Kit does NOT support Bengali script.
 */
class MlKitOcrService : OcrService {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun recognize(
        bitmap: Bitmap,
        language: OcrLanguage,
        enhanceContrast: Boolean
    ): OcrExtractionResult {
        val processed = if (enhanceContrast) {
            ImageProcessor.enhanceBitmapForOcr(bitmap)
        } else {
            ImageProcessor.ensureSoftwareArgbBitmap(bitmap)
        }

        try {
            val inputImage = InputImage.fromBitmap(processed, 0)
            val visionText = recognizer.process(inputImage).await()

            val positionedBlocks = visionText.textBlocks.map { block ->
                val box = block.boundingBox
                PositionedTextBlock(
                    left = box?.left ?: 0,
                    top = box?.top ?: 0,
                    right = box?.right ?: 0,
                    bottom = box?.bottom ?: 0,
                    lines = block.lines.map { line ->
                        val lineBox = line.boundingBox
                        PositionedTextLine(
                            left = lineBox?.left ?: 0,
                            top = lineBox?.top ?: 0,
                            text = line.text
                        )
                    }
                )
            }

            val assembled = OcrReadingOrder.assembleReadingOrder(positionedBlocks)
            val raw = if (assembled.isNotBlank()) assembled else visionText.text
            val normalizedText = OcrTextProcessor.normalize(raw)

            val confidences = visionText.textBlocks
                .flatMap { it.lines }
                .map { it.confidence }
                .filter { it in 0f..1f }
            val avgConfidencePercent = if (confidences.isNotEmpty()) {
                (confidences.average() * 100.0).roundToInt().coerceIn(0, 100)
            } else null

            val stats = OcrTextProcessor.analyze(normalizedText)
            val looksShortForPage = OcrTextProcessor.isSuspiciouslyShortForPage(
                wordCount = stats.wordCount,
                width = bitmap.width,
                height = bitmap.height
            )
            val lowConfidence = (avgConfidencePercent != null && avgConfidencePercent < 65) ||
                (stats.wordCount > 0 && looksShortForPage)

            val warning = when {
                stats.wordCount == 0 ->
                    "No Latin/English text detected. If this page contains Bengali, switch OCR language to Bengali + English."
                looksShortForPage ->
                    "Only ${stats.wordCount} words detected. ML Kit supports Latin/English only — if the page contains Bengali text, switch to Bengali + English (Tesseract)."
                avgConfidencePercent != null && avgConfidencePercent < 65 ->
                    "Low OCR confidence ($avgConfidencePercent%). Review against the original image before generating MCQs."
                else -> null
            }

            return OcrExtractionResult(
                text = normalizedText,
                engineName = "Google ML Kit (Latin only)",
                languageLabel = "English (Latin script)",
                confidencePercent = avgConfidencePercent,
                isLowConfidence = lowConfidence,
                warningMessage = warning
            )
        } finally {
            if (processed !== bitmap && !processed.isRecycled) {
                runCatching { processed.recycle() }
            }
        }
    }
}
