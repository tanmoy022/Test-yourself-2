package com.example.data.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

interface OcrService {
    suspend fun recognizeText(bitmap: Bitmap): String
}

class MlKitOcrService : OcrService {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun recognizeText(bitmap: Bitmap): String {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val visionText = recognizer.process(inputImage).await()
        val blocksText = visionText.textBlocks
            .sortedBy { it.boundingBox?.top ?: 0 }
            .joinToString("\n\n") { block ->
                block.lines.joinToString("\n") { it.text }
            }
        val raw = if (blocksText.isNotBlank()) blocksText else visionText.text
        return OcrTextProcessor.normalize(raw)
    }
}
