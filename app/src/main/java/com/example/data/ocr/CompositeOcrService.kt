package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap

/**
 * Routes OCR requests to the appropriate real engine:
 * - Bengali, Bengali+English, English (Tesseract) -> TesseractOcrService (bundled ben/eng traineddata)
 * - English (ML Kit) -> MlKitOcrService (Latin script only)
 */
class CompositeOcrService(
    context: Context,
    private val tesseractService: TesseractOcrService = TesseractOcrService(context),
    private val mlKitService: MlKitOcrService = MlKitOcrService()
) : OcrService {

    override suspend fun recognize(
        bitmap: Bitmap,
        language: OcrLanguage,
        enhanceContrast: Boolean
    ): OcrExtractionResult {
        return when (language.engineType) {
            OcrEngineType.TESSERACT -> tesseractService.recognize(bitmap, language, enhanceContrast)
            OcrEngineType.ML_KIT -> mlKitService.recognize(bitmap, language, enhanceContrast)
        }
    }
}
