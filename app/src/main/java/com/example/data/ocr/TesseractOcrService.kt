package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Offline full-page OCR powered by Tesseract 4 LSTM using bundled Bengali (ben)
 * and English (eng) traineddata files.
 */
class TesseractOcrService(
    context: Context,
    private val tessDataManager: TessDataManager = TessDataManager(context)
) {

    private val mutex = Mutex()

    suspend fun recognize(
        bitmap: Bitmap,
        language: OcrLanguage,
        enhanceContrast: Boolean
    ): OcrExtractionResult = withContext(Dispatchers.IO) {
        val tessCode = language.tessCode ?: "ben+eng"
        val requiredFiles = tessCode.split("+").filter { it.isNotBlank() }
        val dataRoot = tessDataManager.ensureTrainedDataReady(requiredFiles)

        mutex.withLock {
            val processed = if (enhanceContrast) {
                ImageProcessor.enhanceBitmapForOcr(bitmap)
            } else {
                ImageProcessor.ensureSoftwareArgbBitmap(bitmap)
            }

            val tess = TessBaseAPI()
            try {
                val initialized = tess.init(
                    dataRoot.absolutePath,
                    tessCode,
                    TessBaseAPI.OEM_LSTM_ONLY
                )
                if (!initialized) {
                    throw IllegalStateException(
                        "Failed to initialize Tesseract OCR for ${language.displayName}."
                    )
                }

                // Full-page automatic layout segmentation: detects paragraphs, columns, headers & bottom text
                tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
                tess.setVariable(TessBaseAPI.VAR_SAVE_BLOB_CHOICES, TessBaseAPI.VAR_FALSE)
                tess.setVariable("preserve_interword_spaces", "1")
                tess.setImage(processed)

                val rawText = tess.utF8Text.orEmpty()
                val normalizedText = OcrTextProcessor.normalize(rawText)
                val confidence = runCatching { tess.meanConfidence() }.getOrNull()
                    ?.takeIf { it in 0..100 }

                val stats = OcrTextProcessor.analyze(normalizedText)
                val looksShortForPage = OcrTextProcessor.isSuspiciouslyShortForPage(
                    wordCount = stats.wordCount,
                    width = bitmap.width,
                    height = bitmap.height
                )
                val lowConfidence = (confidence != null && confidence < LOW_CONFIDENCE_THRESHOLD) ||
                    (stats.wordCount > 0 && looksShortForPage)

                val warning = buildWarning(
                    confidence = confidence,
                    looksShortForPage = looksShortForPage,
                    wordCount = stats.wordCount,
                    language = language
                )

                OcrExtractionResult(
                    text = normalizedText,
                    engineName = "Tesseract 4 LSTM (Offline)",
                    languageLabel = language.displayName,
                    confidencePercent = confidence,
                    isLowConfidence = lowConfidence,
                    warningMessage = warning
                )
            } finally {
                runCatching { tess.recycle() }
                if (processed !== bitmap && !processed.isRecycled) {
                    runCatching { processed.recycle() }
                }
            }
        }
    }

    private fun buildWarning(
        confidence: Int?,
        looksShortForPage: Boolean,
        wordCount: Int,
        language: OcrLanguage
    ): String? = when {
        wordCount == 0 ->
            "No readable text was detected for ${language.displayName}. Check lighting, rotation, language, or contrast setting."
        confidence != null && confidence < 50 ->
            "Low OCR confidence ($confidence%). Please compare closely with the original image and edit any uncertain words."
        looksShortForPage ->
            "Only $wordCount words were extracted from a full-size page. Verify rotation, language (${language.displayName}), or retake a sharper, evenly lit photo."
        confidence != null && confidence < LOW_CONFIDENCE_THRESHOLD ->
            "Moderate-to-low OCR confidence ($confidence%). Please review the extracted text before generating MCQs."
        else -> null
    }

    companion object {
        const val LOW_CONFIDENCE_THRESHOLD = 65
    }
}
