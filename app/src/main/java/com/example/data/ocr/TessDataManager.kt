package com.example.data.ocr

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Copies bundled Bengali (ben) and English (eng) Tesseract traineddata files
 * from app assets into internal filesDir/tesseract/tessdata once automatically.
 * Users never have to manually download or place OCR files.
 */
class TessDataManager(context: Context) {

    private val appContext = context.applicationContext
    private val copyMutex = Mutex()

    private val dataRootDir: File
        get() = File(appContext.filesDir, "tesseract")

    private val tessDataDir: File
        get() = File(dataRootDir, "tessdata")

    suspend fun ensureTrainedDataReady(languages: List<String>): File = withContext(Dispatchers.IO) {
        copyMutex.withLock {
            if (!tessDataDir.exists() && !tessDataDir.mkdirs()) {
                throw IOException("Unable to create internal OCR data directory.")
            }
            for (lang in languages.distinct()) {
                copyAssetIfNeeded(lang)
            }
            dataRootDir
        }
    }

    private fun copyAssetIfNeeded(langCode: String) {
        val fileName = "$langCode.traineddata"
        val assetPath = "tessdata/$fileName"
        val destFile = File(tessDataDir, fileName)

        val expectedSize = try {
            appContext.assets.openFd(assetPath).use { it.length }
        } catch (_: Exception) {
            -1L
        }

        if (destFile.exists() && destFile.length() > 10_000L) {
            if (expectedSize <= 0L || destFile.length() == expectedSize) {
                return
            }
        }

        val tempFile = File(tessDataDir, "$fileName.tmp")
        try {
            appContext.assets.open(assetPath).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            if (tempFile.length() <= 10_000L) {
                throw IOException("Bundled OCR language file $fileName appears incomplete.")
            }
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }
        } catch (e: IOException) {
            runCatching { tempFile.delete() }
            throw IOException("Failed to prepare bundled $langCode OCR data.", e)
        }
    }
}
