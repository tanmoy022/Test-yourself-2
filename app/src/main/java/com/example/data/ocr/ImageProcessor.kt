package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.example.data.model.CropRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedPdfInfo(
    val uri: Uri,
    val pageCount: Int,
    val currentPageIndex: Int,
    val bitmap: Bitmap
)

data class CameraCaptureTarget(
    val file: File,
    val uri: Uri
)

class ImageLoadException(message: String, cause: Throwable? = null) : Exception(message, cause)

object ImageProcessor {

    /**
     * Preserves full-page resolution up to 3200px on the longest edge so small printed
     * fonts and fine Bengali matras/conjuncts stay sharp for OCR.
     */
    const val OCR_MAX_DIMENSION = 3200
    private const val MAX_DIMENSION = OCR_MAX_DIMENSION
    private const val SCANS_DIR_NAME = "scans"
    private const val STALE_CACHE_MS = 24L * 60L * 60L * 1000L
    private const val COPY_BUFFER_SIZE = 16 * 1024

    val SUPPORTED_IMAGE_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/jpg",
        "image/pjpeg",
        "image/png",
        "image/x-png",
        "image/webp"
    )

    /**
     * Detects JPEG, PNG, or WebP strictly from magic header bytes so images still
     * load even when a ContentProvider reports a generic or null MIME type.
     */
    fun detectImageFormatFromHeader(header: ByteArray, length: Int = header.size): String? {
        if (length >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) {
            return "image/jpeg"
        }
        if (length >= 8 &&
            header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte() &&
            header[4] == 0x0D.toByte() &&
            header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0x0A.toByte()
        ) {
            return "image/png"
        }
        if (length >= 12 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() &&
            header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() &&
            header[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return null
    }

    private fun isExplicitlyUnsupportedHeader(header: ByteArray, length: Int): Boolean {
        if (length >= 4) {
            val ascii4 = String(header, 0, 4, Charsets.US_ASCII)
            if (ascii4 == "GIF8" || ascii4 == "%PDF" || ascii4 == "<svg" || ascii4 == "<?xm") {
                return true
            }
        }
        if (length >= 2 && header[0] == 'B'.code.toByte() && header[1] == 'M'.code.toByte()) {
            return true
        }
        return false
    }

    fun isSupportedMimeType(mimeType: String?): Boolean {
        val normalized = mimeType?.trim()?.lowercase()?.substringBefore(';') ?: return false
        return normalized in SUPPORTED_IMAGE_MIME_TYPES
    }

    private fun extensionForMimeType(mimeType: String?): String = when (mimeType?.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "jpg"
    }

    private fun getScansDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, SCANS_DIR_NAME)
        if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory) {
            throw ImageLoadException("Unable to access temporary app storage for scanned images.")
        }
        return dir
    }

    private fun cleanupStaleScans(dir: File) {
        val cutoff = System.currentTimeMillis() - STALE_CACHE_MS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    fun createCameraCaptureUri(context: Context): Pair<File, Uri> {
        val target = createCameraCaptureTarget(context)
        return target.file to target.uri
    }

    fun createCameraCaptureTarget(context: Context): CameraCaptureTarget {
        val appContext = context.applicationContext
        val scansDir = getScansDir(appContext)
        cleanupStaleScans(scansDir)

        val file = File(scansDir, "camera_${System.currentTimeMillis()}.jpg")
        try {
            if (!file.exists()) {
                file.createNewFile()
            }
        } catch (e: IOException) {
            throw ImageLoadException("Could not prepare a file for the camera photo.", e)
        }

        val uri = try {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
        } catch (e: IllegalArgumentException) {
            runCatching { file.delete() }
            throw ImageLoadException("Camera storage configuration error. Please try again.", e)
        }
        return CameraCaptureTarget(file = file, uri = uri)
    }

    /**
     * Safely copies any content:// or file:// URI into a private cache file in a SINGLE read pass
     * while the temporary Photo Picker / document URI grant is valid.
     * Falls back to openFileDescriptor() if openInputStream() returns null.
     */
    fun copyUriToCacheFile(
        context: Context,
        uri: Uri,
        prefix: String = "imported"
    ): File {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val reportedMime = runCatching { resolver.getType(uri) }.getOrNull()
        val ext = extensionForMimeType(reportedMime)
        val scansDir = getScansDir(appContext)
        cleanupStaleScans(scansDir)

        val destFile = File(scansDir, "${prefix}_${System.currentTimeMillis()}.$ext")
        try {
            val copiedBytes = copyFromStreamOrDescriptor(resolver, uri, destFile)
            if (copiedBytes <= 0L || !destFile.exists() || destFile.length() <= 0L) {
                runCatching { destFile.delete() }
                throw ImageLoadException("The selected image is empty or unreadable.")
            }
            return destFile
        } catch (e: ImageLoadException) {
            runCatching { destFile.delete() }
            throw e
        } catch (e: SecurityException) {
            runCatching { destFile.delete() }
            throw ImageLoadException(
                "Permission denied while reading the selected image. Please select it again from Gallery.",
                e
            )
        } catch (e: FileNotFoundException) {
            runCatching { destFile.delete() }
            throw ImageLoadException(
                "The selected image could not be found. It may have been moved or deleted.",
                e
            )
        } catch (e: IOException) {
            runCatching { destFile.delete() }
            throw ImageLoadException(
                "Could not read the selected image. Please try another photo.",
                e
            )
        }
    }

    private fun copyFromStreamOrDescriptor(
        resolver: android.content.ContentResolver,
        uri: Uri,
        destFile: File
    ): Long {
        val directStream = try {
            resolver.openInputStream(uri)
        } catch (_: FileNotFoundException) {
            null
        }

        if (directStream != null) {
            return directStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    copyWithBuffer(input, output)
                }
            }
        }

        // Fallback: some providers on Android 13/14+ only expose a readable ParcelFileDescriptor
        val descriptor = resolver.openFileDescriptor(uri, "r")
            ?: throw ImageLoadException("Could not open the selected image. Try picking it from Gallery or Files again.")
        return descriptor.use { pfd ->
            FileInputStream(pfd.fileDescriptor).use { input ->
                FileOutputStream(destFile).use { output ->
                    copyWithBuffer(input, output)
                }
            }
        }
    }

    private fun copyWithBuffer(input: java.io.InputStream, output: FileOutputStream): Long {
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            total += read
        }
        output.flush()
        return total
    }

    suspend fun loadCameraCaptureBitmap(
        context: Context,
        targetFile: File?,
        uri: Uri?
    ): Bitmap = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (targetFile != null && targetFile.exists() && targetFile.length() > 0L) {
            return@withContext decodeBitmapFromFile(targetFile)
        }
        if (uri == null) {
            throw ImageLoadException("No camera photo was received. Please try taking the photo again.")
        }
        decodeBitmapFromUri(appContext, uri)
    }

    suspend fun decodeBitmapFromUri(context: Context, uri: Uri?): Bitmap = withContext(Dispatchers.IO) {
        if (uri == null) {
            throw ImageLoadException("No image was selected. Please choose a photo and try again.")
        }

        val appContext = context.applicationContext
        val reportedMime = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()

        // If the provider gave an explicit non-null, non-octet-stream MIME type that is clearly not JPEG/PNG/WebP, reject cleanly
        if (reportedMime != null &&
            reportedMime.startsWith("image/", ignoreCase = true) &&
            !isSupportedMimeType(reportedMime)
        ) {
            throw ImageLoadException(
                "Unsupported image format ($reportedMime). Please select a JPEG, PNG, or WebP image."
            )
        }

        // Handle direct file:// URIs belonging to our own cache without redundant copy
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val localFile = File(uri.path!!)
            if (localFile.exists() && localFile.canRead()) {
                return@withContext decodeBitmapFromFile(localFile)
            }
        }

        // Copy content:// URI once into app cache so bounds, decode, and EXIF reads never reopen a transient grant
        val cachedFile = copyUriToCacheFile(appContext, uri, prefix = "gallery")
        try {
            decodeBitmapFromFile(cachedFile)
        } catch (e: ImageLoadException) {
            runCatching { cachedFile.delete() }
            throw e
        }
    }

    fun decodeBitmapFromFile(file: File, maxDimension: Int = MAX_DIMENSION): Bitmap {
        if (!file.exists()) {
            throw ImageLoadException("The image file is missing. Please select or capture it again.")
        }
        if (file.length() <= 0L) {
            throw ImageLoadException("The image file is empty. Please capture or choose another photo.")
        }

        val header = ByteArray(16)
        val headerRead = try {
            FileInputStream(file).use { it.read(header) }
        } catch (e: IOException) {
            throw ImageLoadException("Could not read the image file.", e)
        }
        val detectedMime = detectImageFormatFromHeader(header, headerRead)
        if (detectedMime == null && isExplicitlyUnsupportedHeader(header, headerRead)) {
            throw ImageLoadException(
                "Unsupported image format. Please select a JPEG, PNG, or WebP image."
            )
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val decodedMime = bounds.outMimeType?.lowercase() ?: detectedMime

        if (decodedMime != null && !isSupportedMimeType(decodedMime)) {
            throw ImageLoadException(
                "Unsupported image format ($decodedMime). Please use a JPEG, PNG, or WebP image."
            )
        }

        val rawBitmap = try {
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
                    ?: decodeWithImageDecoderFallback(file, maxDimension)
            } else {
                // Fallback for modern WebP variants or headers BitmapFactory bounds couldn't read
                decodeWithImageDecoderFallback(file, maxDimension)
            }
        } catch (e: OutOfMemoryError) {
            throw ImageLoadException(
                "This image is too large to open in memory. Try a smaller image.",
                e
            )
        } ?: throw ImageLoadException(
            if (detectedMime == null && decodedMime == null) {
                "Unsupported or invalid image file. Please select a JPEG, PNG, or WebP image."
            } else {
                "Could not decode the selected image. It may be corrupted."
            }
        )

        val exifRotation = readExifRotationDegrees(file)
        val rotated = if (exifRotation != 0f) rotateBitmap(rawBitmap, exifRotation) else rawBitmap
        return scaleDownIfNeeded(rotated, maxDimension)
    }

    private fun decodeWithImageDecoderFallback(file: File, maxDimension: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Software allocator is mandatory so crop/rotate and ML Kit InputImage never crash on hardware bitmaps
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = max(w, h)
                if (largest > maxDimension && largest > 0) {
                    val ratio = maxDimension.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).roundToInt().coerceAtLeast(1),
                        (h * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }.getOrNull()
    }

    private fun readExifRotationDegrees(file: File): Float {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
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

    /**
     * Ensures a bitmap is stored in software ARGB_8888 format so native OCR engines
     * (Tesseract Pix conversion and ML Kit InputImage) can read pixels safely.
     */
    fun ensureSoftwareArgbBitmap(source: Bitmap): Bitmap {
        val needsSoftwareCopy =
            source.config != Bitmap.Config.ARGB_8888 ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    source.config == Bitmap.Config.HARDWARE)
        if (!needsSoftwareCopy) return source

        val copied = runCatching { source.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        if (copied != null) return copied

        val target = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(target).drawBitmap(source, 0f, 0f, null)
        return target
    }

    /**
     * Produces a separate OCR-optimized grayscale bitmap with gentle contrast enhancement
     * to suppress paper shadows/tints without damaging thin Bengali matras or punctuations.
     * Never mutates the input bitmap so the original color preview remains untouched.
     */
    fun enhanceBitmapForOcr(source: Bitmap): Bitmap {
        val softwareSource = ensureSoftwareArgbBitmap(source)
        val width = softwareSource.width.coerceAtLeast(1)
        val height = softwareSource.height.coerceAtLeast(1)
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val row = IntArray(width)
            for (y in 0 until height) {
                softwareSource.getPixels(row, 0, width, 0, y, width, 1)
                for (x in 0 until width) {
                    val pixel = row[x]
                    val a = (pixel ushr 24) and 0xFF
                    val r = (pixel ushr 16) and 0xFF
                    val g = (pixel ushr 8) and 0xFF
                    val b = pixel and 0xFF
                    // Standard BT.601 luminance grayscale + gentle contrast boost (1.30x - 30)
                    val lum = (299 * r + 587 * g + 114 * b) / 1000
                    val adjusted = ((lum * 130) / 100 - 30).coerceIn(0, 255)
                    row[x] = (a shl 24) or (adjusted shl 16) or (adjusted shl 8) or adjusted
                }
                output.setPixels(row, 0, width, 0, y, width, 1)
            }
            return output
        } finally {
            if (softwareSource !== source && !softwareSource.isRecycled) {
                runCatching { softwareSource.recycle() }
            }
        }
    }

    suspend fun renderPdfPage(
        context: Context,
        uri: Uri,
        pageIndex: Int = 0
    ): LoadedPdfInfo = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val descriptor = try {
            appContext.contentResolver.openFileDescriptor(uri, "r")
        } catch (e: SecurityException) {
            throw ImageLoadException("Permission denied while opening the selected PDF.", e)
        } catch (e: FileNotFoundException) {
            throw ImageLoadException("The selected PDF file could not be found.", e)
        }

        val pfd: ParcelFileDescriptor = descriptor ?: run {
            // Fallback: copy PDF to cache so PdfRenderer can open a seekable local descriptor
            val cachedPdf = copyUriToCacheFile(appContext, uri, prefix = "doc")
            ParcelFileDescriptor.open(cachedPdf, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        pfd.use { openDescriptor ->
            PdfRenderer(openDescriptor).use { renderer ->
                if (renderer.pageCount <= 0) {
                    throw ImageLoadException("This PDF contains no pages.")
                }
                val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val scale = (OCR_MAX_DIMENSION.toFloat() / max(page.width, page.height).coerceAtLeast(1))
                        .coerceIn(1f, 4f)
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
