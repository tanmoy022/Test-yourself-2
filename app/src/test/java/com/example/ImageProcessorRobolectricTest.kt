package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.model.CropRect
import com.example.data.ocr.ImageLoadException
import com.example.data.ocr.ImageProcessor
import com.example.data.ocr.OcrService
import com.example.data.remote.AiGenerationOutcome
import com.example.data.remote.AiQuestionClient
import com.example.data.model.AiConnectionState
import com.example.data.repository.QuestionRepository
import com.example.ui.viewmodel.ScannerViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageProcessorRobolectricTest {

    private lateinit var context: Context
    private val tempFiles = mutableListOf<File>()

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        tempFiles.forEach { runCatching { it.delete() } }
        tempFiles.clear()
    }

    private fun createBitmapBytes(format: Bitmap.CompressFormat, width: Int = 120, height: Int = 80): ByteArray {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return ByteArrayOutputStream().use { out ->
            bmp.compress(format, 90, out)
            out.toByteArray()
        }
    }

    private fun writeTempFile(name: String, bytes: ByteArray, subDir: String? = null): File {
        val parent = if (subDir != null) {
            File(context.cacheDir, subDir).apply { mkdirs() }
        } else {
            context.cacheDir
        }
        val file = File(parent, name)
        FileOutputStream(file).use { it.write(bytes) }
        tempFiles.add(file)
        return file
    }

    @Test
    fun detectImageFormatFromHeader_identifiesJpegPngWebpAndRejectsOthers() {
        val jpeg = createBitmapBytes(Bitmap.CompressFormat.JPEG)
        val png = createBitmapBytes(Bitmap.CompressFormat.PNG)
        // Use real RIFF....WEBP magic header because Robolectric's legacy Bitmap.compress(WEBP) outputs PNG
        val webpHeader = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            0x24, 0x00, 0x00, 0x00,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte()
        )
        val gifHeader = "GIF89a......".toByteArray()

        assertEquals("image/jpeg", ImageProcessor.detectImageFormatFromHeader(jpeg))
        assertEquals("image/png", ImageProcessor.detectImageFormatFromHeader(png))
        assertEquals("image/webp", ImageProcessor.detectImageFormatFromHeader(webpHeader))
        assertNull(ImageProcessor.detectImageFormatFromHeader(gifHeader))
    }

    @Test
    fun decodeBitmapFromUri_handlesNullUriGracefully() = runTest {
        val result = runCatching { ImageProcessor.decodeBitmapFromUri(context, null) }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ImageLoadException)
    }

    @Test
    fun decodeBitmapFromUri_readsOneShotContentUriAcrossFormatsAndFolders() = runTest {
        val shadowResolver = shadowOf(context.contentResolver)

        val cases = listOf(
            Triple("content://media/picker/101/photo.jpg", createBitmapBytes(Bitmap.CompressFormat.JPEG), "image/jpeg"),
            Triple("content://com.android.providers.downloads.documents/document/202", createBitmapBytes(Bitmap.CompressFormat.PNG), "image/png"),
            @Suppress("DEPRECATION")
            Triple("content://com.example.whatsapp/folder/303.webp", createBitmapBytes(Bitmap.CompressFormat.WEBP), "image/webp")
        )

        for ((uriString, bytes, _) in cases) {
            val uri = Uri.parse(uriString)
            // Register a single-shot stream (fails if opened more than once!)
            shadowResolver.registerInputStream(uri, ByteArrayInputStream(bytes))

            val bitmap = ImageProcessor.decodeBitmapFromUri(context, uri)
            assertNotNull("Expected bitmap for $uriString", bitmap)
            assertEquals(120, bitmap.width)
            assertEquals(80, bitmap.height)

            // Verify rotate and crop still work on decoded software bitmap
            val rotated = ImageProcessor.rotateBitmap(bitmap, 90f)
            assertEquals(80, rotated.width)
            assertEquals(120, rotated.height)

            val cropped = ImageProcessor.cropBitmap(bitmap, CropRect(0.1f, 0.1f, 0.9f, 0.9f))
            assertTrue(cropped.width < bitmap.width)
            assertTrue(cropped.height < bitmap.height)
        }
    }

    @Test
    fun decodeBitmapFromUri_rejectsEmptyAndUnsupportedFormats() = runTest {
        val shadowResolver = shadowOf(context.contentResolver)

        val emptyUri = Uri.parse("content://media/picker/empty_img")
        shadowResolver.registerInputStream(emptyUri, ByteArrayInputStream(ByteArray(0)))
        val emptyResult = runCatching { ImageProcessor.decodeBitmapFromUri(context, emptyUri) }
        assertTrue(emptyResult.isFailure)
        assertTrue(emptyResult.exceptionOrNull()?.message?.contains("empty", ignoreCase = true) == true)

        val badFile = writeTempFile("fake.gif", "GIF89a1234567890".toByteArray(), "other_folder")
        val badResult = runCatching { ImageProcessor.decodeBitmapFromFile(badFile) }
        assertTrue(badResult.isFailure)
        assertTrue(badResult.exceptionOrNull()?.message?.contains("Unsupported", ignoreCase = true) == true)
    }

    @Test
    fun cameraCaptureTarget_createsValidFileProviderUriAndReopensSavedPhoto() = runTest {
        val target = ImageProcessor.createCameraCaptureTarget(context)
        tempFiles.add(target.file)

        assertTrue(target.file.exists())
        assertEquals("content", target.uri.scheme)
        assertTrue(target.uri.authority?.endsWith(".fileprovider") == true)

        // Simulate camera app writing a JPEG into the capture target file
        val jpegBytes = createBitmapBytes(Bitmap.CompressFormat.JPEG, width = 160, height = 100)
        FileOutputStream(target.file).use { it.write(jpegBytes) }

        val bitmap = ImageProcessor.loadCameraCaptureBitmap(context, target.file, target.uri)
        assertEquals(160, bitmap.width)
        assertEquals(100, bitmap.height)
    }

    @Test
    fun scannerViewModel_showsPreviewBeforeOcrCompletesAndHandlesErrors() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(testDispatcher)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val ocrGate = CompletableDeferred<String>()
            val fakeOcr = object : OcrService {
                override suspend fun recognizeText(bitmap: Bitmap): String = ocrGate.await()
            }
            val fakeAi = object : AiQuestionClient {
                override val endpointHost: String = "test"
                override suspend fun generateMcqs(
                    sourceText: String,
                    topic: String,
                    sourceReference: String,
                    existingHashes: Set<String>
                ): AiGenerationOutcome = AiGenerationOutcome.Error("unused")
                override suspend fun regenerateSingleMcq(
                    sourceText: String,
                    topic: String,
                    sourceReference: String,
                    avoidQuestions: List<String>
                ): AiGenerationOutcome = AiGenerationOutcome.Error("unused")
                override suspend fun checkConnection(): AiConnectionState = AiConnectionState.Idle
            }
            val vm = ScannerViewModel(fakeOcr, fakeAi, QuestionRepository(db.questionDao(), db.categoryDao()))

            // Null URI should set clear error without crashing
            vm.loadImageFromUri(context, null, "Gallery image")
            assertNotNull(vm.uiState.value.errorMessage)

            // Valid content:// URI should populate previewBitmap BEFORE OCR completes
            val uri = Uri.parse("content://media/picker/preview_test.png")
            shadowOf(context.contentResolver).registerInputStream(
                uri,
                ByteArrayInputStream(createBitmapBytes(Bitmap.CompressFormat.PNG, width = 100, height = 60))
            )
            vm.loadImageFromUri(context, uri, "Gallery image")
            repeat(60) {
                advanceUntilIdle()
                if (vm.uiState.value.previewBitmap != null && vm.uiState.value.isExtractingOcr) return@repeat
                Thread.sleep(20)
            }

            assertNotNull("Preview bitmap must appear while OCR is still running", vm.uiState.value.previewBitmap)
            assertTrue("OCR should be in progress after preview appears", vm.uiState.value.isExtractingOcr)
            assertNull(vm.uiState.value.errorMessage)

            ocrGate.complete("Water boils at 100 degrees Celsius at standard atmospheric pressure.")
            advanceUntilIdle()
            assertTrue(!vm.uiState.value.isExtractingOcr)
            assertTrue(vm.uiState.value.extractedText.contains("100 degrees Celsius"))
        } finally {
            db.close()
            Dispatchers.resetMain()
        }
    }
}
