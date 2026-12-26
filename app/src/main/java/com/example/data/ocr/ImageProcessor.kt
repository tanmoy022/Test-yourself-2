package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.example.data.model.CropRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedPdfInfo(
    val uri: Uri,
    val pageCount: Int,
    val currentPageIndex: Int,
    val bitmap: Bitmap
)

object ImageProcessor {

    private const val MAX_DIMENSION = 2048

    fun createCameraCaptureUri(context: Context): Pair<File, Uri> {
        val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File(scansDir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    suspend fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: throw IllegalStateException("Could not open the selected image.")

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException("The selected file is not a valid image.")
        }

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalStateException("Failed to decode the selected image.")

        val exifRotation = resolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        val rotated = if (exifRotation != 0f) rotateBitmap(decoded, exifRotation) else decoded
        scaleDownIfNeeded(rotated, MAX_DIMENSION)
    }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val normalized = ((degrees % 360f) + 360f) % 360f
        if (normalized == 0f) return source
        val matrix = Matrix().apply { postRotate(normalized) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun cropBitmap(source: Bitmap, rect: CropRect): Bitmap {
        if (rect.isFullImage) return source
        val left = (rect.left.coerceIn(0f, 0.95f) * source.width).roundToInt()
        val top = (rect.top.coerceIn(0f, 0.95f) * source.height).roundToInt()
        val right = (rect.right.coerceIn(0.05f, 1f) * source.width).roundToInt()
        val bottom = (rect.bottom.coerceIn(0.05f, 1f) * source.height).roundToInt()
        val width = (right - left).coerceAtLeast(32).coerceAtMost(source.width - left)
        val height = (bottom - top).coerceAtLeast(32).coerceAtMost(source.height - top)
        if (width <= 0 || height <= 0) return source
        return Bitmap.createBitmap(source, left, top, width, height)
    }

    suspend fun renderPdfPage(
        context: Context,
        uri: Uri,
        pageIndex: Int = 0
    ): LoadedPdfInfo = withContext(Dispatchers.IO) {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Unable to open the selected PDF file.")
        descriptor.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount <= 0) {
                    throw IllegalStateException("This PDF contains no pages.")
                }
                val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val scale = (MAX_DIMENSION.toFloat() / max(page.width, page.height).coerceAtLeast(1))
                        .coerceIn(1f, 3f)
                    val targetWidth = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val targetHeight = (page.height * scale).roundToInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    LoadedPdfInfo(
                        uri = uri,
                        pageCount = renderer.pageCount,
                        currentPageIndex = safeIndex,
                        bitmap = bitmap
                    )
                }
            }
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (max(width / sample, height / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
