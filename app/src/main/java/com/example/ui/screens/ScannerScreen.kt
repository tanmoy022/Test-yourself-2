package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.CropRect
import com.example.data.ocr.ImageProcessor
import com.example.data.ocr.OcrLanguage
import com.example.data.ocr.OcrTextProcessor
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.ScannerUiState
import com.example.ui.viewmodel.ScannerViewModel

@Composable
fun ScannerScreen(
    state: ScannerUiState,
    viewModel: ScannerViewModel,
    onNavigateToReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColors = LocalStatusColors.current
    var savedCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var savedCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var showOriginalDialog by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            val filePath = savedCameraFilePath
            val uriStr = savedCameraUriString
            if (filePath != null && uriStr != null) {
                viewModel.setPendingCameraTarget(java.io.File(filePath), Uri.parse(uriStr))
            }
            savedCameraFilePath = null
            savedCameraUriString = null
            viewModel.loadCapturedCameraImage(context)
        } else {
            savedCameraFilePath = null
            savedCameraUriString = null
            viewModel.clearPendingCameraTarget()
        }
    }

    fun launchCameraCapture() {
        runCatching { ImageProcessor.createCameraCaptureTarget(context) }
            .onSuccess { target ->
                savedCameraFilePath = target.file.absolutePath
                savedCameraUriString = target.uri.toString()
                viewModel.setPendingCameraTarget(target.file, target.uri)
                try {
                    cameraLauncher.launch(target.uri)
                } catch (_: ActivityNotFoundException) {
                    savedCameraFilePath = null
                    savedCameraUriString = null
                    viewModel.clearPendingCameraTarget()
                    viewModel.setPermissionError(
                        "No camera app found on this device. You can choose an image from Gallery instead."
                    )
                } catch (_: SecurityException) {
                    savedCameraFilePath = null
                    savedCameraUriString = null
                    viewModel.clearPendingCameraTarget()
                    viewModel.setPermissionError(
                        "Camera permission denied. Please grant camera access or use Gallery."
                    )
                }
            }
            .onFailure { err ->
                savedCameraFilePath = null
                savedCameraUriString = null
                viewModel.clearPendingCameraTarget()
                viewModel.setPermissionError(
                    err.message ?: "Unable to start camera on this device."
                )
            }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.setPermissionError(
                "Camera permission denied. You can still choose a photo from your Gallery or import a PDF."
            )
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadImageFromUri(context, uri, "Gallery image")
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadPdfFromUri(context, uri, pageIndex = 0)
        }
    }

    val textStats = remember(state.extractedText) { OcrTextProcessor.analyze(state.extractedText) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Scan & Extract",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Scan one page at a time, edit extracted text, and generate validated MCQs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Source Selection Row (Camera / Gallery / PDF)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScanSourceButton(
                    icon = Icons.Rounded.CameraAlt,
                    label = "Camera",
                    testTag = "scanner_camera_button",
                    modifier = Modifier.weight(1f),
                    isPrimary = true,
                    onClick = {
                        val hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPermission) {
                            launchCameraCapture()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                )
                ScanSourceButton(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = "Gallery",
                    testTag = "scanner_gallery_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                ScanSourceButton(
                    icon = Icons.Rounded.PictureAsPdf,
                    label = "PDF Page",
                    testTag = "scanner_pdf_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    }
                )
            }
        }

        // OCR Language & Preprocessing Controls
        item {
            OcrLanguageSelectorCard(
                selectedLanguage = state.selectedOcrLanguage,
                enhanceContrast = state.enhanceContrastForOcr,
                isExtracting = state.isExtractingOcr,
                onSelectLanguage = { viewModel.selectOcrLanguage(it) },
                onToggleContrast = { viewModel.toggleEnhanceContrast() }
            )
        }

        // Feedback Banner
        item {
            AnimatedVisibility(visible = state.errorMessage != null) {
                state.errorMessage?.let { msg ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = statusColors.errorContainer,
                        border = BorderStroke(1.dp, statusColors.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.clearMessages() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = statusColors.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(visible = state.isLoadingImage) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = state.infoMessage ?: "Loading image...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            AnimatedVisibility(visible = !state.isLoadingImage && state.infoMessage != null && state.errorMessage == null) {
                state.infoMessage?.let { msg ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Image Preview + Rotation & Crop Tools
        if (state.previewBitmap != null) {
            item {
                ScanPreviewCard(
                    bitmap = state.previewBitmap,
                    isCropMode = state.isCropMode,
                    cropRect = state.cropRect,
                    isExtracting = state.isExtractingOcr,
                    pdfPageCount = state.pdfPageCount,
                    pdfPageIndex = state.pdfPageIndex,
                    onRotateLeft = { viewModel.rotatePreview(-90f) },
                    onRotateRight = { viewModel.rotatePreview(90f) },
                    onToggleCrop = { viewModel.toggleCropMode() },
                    onCropChange = { viewModel.updateCropRect(it) },
                    onApplyCrop = { viewModel.applyCrop() },
                    onReset = { viewModel.resetImage() },
                    onReExtract = { viewModel.runOcrOnCurrentBitmap() },
                    onCompareOriginal = { showOriginalDialog = true },
                    onPreviousPdfPage = {
                        state.pdfUri?.let { uri ->
                            viewModel.loadPdfFromUri(context, uri, (state.pdfPageIndex - 1).coerceAtLeast(0))
                        }
                    },
                    onNextPdfPage = {
                        state.pdfUri?.let { uri ->
                            viewModel.loadPdfFromUri(context, uri, state.pdfPageIndex + 1)
                        }
                    },
                    onClearScan = { viewModel.clearScan() }
                )
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No page selected yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Use Camera, Gallery, or PDF Page above — or type/paste notes directly into the text box below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }

        // Extracted Text Review & Edit
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Extracted Text",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (state.isExtractingOcr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Reading...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Text(
                                text = "${textStats.wordCount} words · ${textStats.charCount} chars",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (state.ocrEngineName != null || state.ocrConfidencePercent != null) {
                        val metaParts = buildList {
                            state.ocrEngineName?.let { add(it) }
                            state.ocrLanguageLabel?.let { add(it) }
                            state.ocrConfidencePercent?.let { add("Confidence: $it%") }
                        }
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isLowConfidence) {
                                statusColors.warning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("scanner_ocr_metadata")
                        )
                    }

                    if (state.ocrWarningMessage != null) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = statusColors.warningContainer,
                            border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scanner_ocr_warning_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Low confidence warning",
                                    tint = statusColors.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.ocrWarningMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusColors.warning,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.extractedText,
                        onValueChange = { viewModel.updateExtractedText(it) },
                        placeholder = {
                            Text(
                                text = "Extracted OCR text appears here. You can fix typos or paste study material directly.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .testTag("scanner_extracted_text_input"),
                        shape = MaterialTheme.shapes.medium,
                        textStyle = MaterialTheme.typography.bodyMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = state.topicInput,
                            onValueChange = { viewModel.updateTopicInput(it) },
                            label = { Text("Topic (optional)") },
                            placeholder = { Text("e.g. Biology") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scanner_topic_input"),
                            shape = MaterialTheme.shapes.small
                        )
                        OutlinedTextField(
                            value = state.sourceReference,
                            onValueChange = { viewModel.updateSourceReference(it) },
                            label = { Text("Source") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scanner_source_input"),
                            shape = MaterialTheme.shapes.small
                        )
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (state.isTextApproved) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(
                                role = Role.Checkbox,
                                enabled = !state.isExtractingOcr && !state.isGeneratingMcqs
                            ) {
                                viewModel.setTextApproved(!state.isTextApproved)
                            }
                            .testTag("scanner_approve_text_checkbox")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Checkbox(
                                checked = state.isTextApproved,
                                onCheckedChange = { viewModel.setTextApproved(it) },
                                enabled = !state.isExtractingOcr && !state.isGeneratingMcqs
                            )
                            Text(
                                text = "I reviewed and approve this extracted text",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.generateMcqs(onNavigateToReview) },
                        enabled = !state.isGeneratingMcqs &&
                            !state.isExtractingOcr &&
                            textStats.isSufficientForMcq &&
                            state.isTextApproved,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("scanner_generate_mcqs_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (state.isGeneratingMcqs) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Generating MCQs...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate MCQs")
                        }
                    }

                    if (state.reviewDrafts.isNotEmpty() && !state.isGeneratingMcqs) {
                        OutlinedButton(
                            onClick = onNavigateToReview,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scanner_open_review_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("Review ${state.reviewDrafts.size} Generated Question(s)")
                        }
                    }
                }
            }
        }
    }

    if (showOriginalDialog) {
        val original = state.originalBitmap ?: state.previewBitmap
        if (original != null) {
            OriginalImageCompareDialog(
                bitmap = original,
                onDismiss = { showOriginalDialog = false }
            )
        } else {
            showOriginalDialog = false
        }
    }
}

@Composable
private fun OcrLanguageSelectorCard(
    selectedLanguage: OcrLanguage,
    enhanceContrast: Boolean,
    isExtracting: Boolean,
    onSelectLanguage: (OcrLanguage) -> Unit,
    onToggleContrast: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "OCR Language & Engine",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FilterChip(
                    selected = enhanceContrast,
                    enabled = !isExtracting,
                    onClick = onToggleContrast,
                    label = { Text("Contrast", maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = "Toggle contrast enhancement",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("ocr_contrast_toggle")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OcrLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        enabled = !isExtracting,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.shortLabel, maxLines = 1) },
                        modifier = Modifier.testTag("ocr_lang_${lang.id}")
                    )
                }
            }

            Text(
                text = "Tesseract bundles Bengali & English offline. ML Kit supports English (Latin) only.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OriginalImageCompareDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Original Page (${bitmap.width}×${bitmap.height})",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (scale > 1.05f) {
                            TextButton(
                                onClick = {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            ) {
                                Text("Reset Zoom", color = Color.White)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("scanner_close_compare_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = Color.White
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = newScale
                                if (newScale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Original scanned page for comparison",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                    )
                }

                Text(
                    text = "Pinch to zoom and pan to compare extracted text against the original page.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier
                        .padding(16.dp)
                        .align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun ScanSourceButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(74.dp)
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        color = if (isPrimary) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (isPrimary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isPrimary) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isPrimary) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScanPreviewCard(
    bitmap: Bitmap,
    isCropMode: Boolean,
    cropRect: CropRect,
    isExtracting: Boolean,
    pdfPageCount: Int,
    pdfPageIndex: Int,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onToggleCrop: () -> Unit,
    onCropChange: (CropRect) -> Unit,
    onApplyCrop: () -> Unit,
    onReset: () -> Unit,
    onReExtract: () -> Unit,
    onCompareOriginal: () -> Unit,
    onPreviousPdfPage: () -> Unit,
    onNextPdfPage: () -> Unit,
    onClearScan: () -> Unit
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val aspect = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
        .coerceIn(0.6f, 1.8f)
    val cropColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (pdfPageCount > 1) {
                        "PDF Page ${pdfPageIndex + 1} / $pdfPageCount"
                    } else {
                        "Page Preview"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(
                        onClick = onCompareOriginal,
                        modifier = Modifier.testTag("scanner_compare_original_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "Compare original image",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Original")
                    }
                    TextButton(onClick = onClearScan) {
                        Text("Remove")
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.Black)
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = stringResource(R.string.cd_scanned_preview),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
                if (isCropMode) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val left = cropRect.left * size.width
                        val top = cropRect.top * size.height
                        val right = cropRect.right * size.width
                        val bottom = cropRect.bottom * size.height

                        // Dimmed outside regions
                        val dim = Color.Black.copy(alpha = 0.55f)
                        drawRect(dim, Offset.Zero, Size(size.width, top))
                        drawRect(dim, Offset(0f, bottom), Size(size.width, size.height - bottom))
                        drawRect(dim, Offset(0f, top), Size(left, bottom - top))
                        drawRect(dim, Offset(right, top), Size(size.width - right, bottom - top))

                        // Crop frame border
                        drawRect(
                            color = cropColor,
                            topLeft = Offset(left, top),
                            size = Size(right - left, bottom - top),
                            style = Stroke(width = 4f)
                        )
                    }
                }
            }

            if (isCropMode) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Adjust crop boundaries",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Left", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                        Slider(
                            value = cropRect.left,
                            onValueChange = { onCropChange(cropRect.copy(left = it)) },
                            valueRange = 0f..0.7f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Right", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                        Slider(
                            value = cropRect.right,
                            onValueChange = { onCropChange(cropRect.copy(right = it)) },
                            valueRange = 0.3f..1f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Top", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                        Slider(
                            value = cropRect.top,
                            onValueChange = { onCropChange(cropRect.copy(top = it)) },
                            valueRange = 0f..0.7f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Bottom", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                        Slider(
                            value = cropRect.bottom,
                            onValueChange = { onCropChange(cropRect.copy(bottom = it)) },
                            valueRange = 0.3f..1f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onToggleCrop,
                            modifier = Modifier.weight(1f)
                        ) { Text("Cancel") }
                        Button(
                            onClick = onApplyCrop,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scanner_apply_crop_button")
                        ) { Text("Apply Crop") }
                    }
                }
            } else {
                // Image toolbar: rotate left/right, crop, reset, re-run OCR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onRotateLeft,
                        modifier = Modifier.testTag("scanner_rotate_left")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.RotateLeft,
                            contentDescription = stringResource(R.string.cd_rotate_left)
                        )
                    }
                    IconButton(
                        onClick = onRotateRight,
                        modifier = Modifier.testTag("scanner_rotate_right")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                            contentDescription = stringResource(R.string.cd_rotate_right)
                        )
                    }
                    IconButton(
                        onClick = onToggleCrop,
                        modifier = Modifier.testTag("scanner_crop_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Crop,
                            contentDescription = stringResource(R.string.cd_crop)
                        )
                    }
                    IconButton(onClick = onReset) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset image"
                        )
                    }
                    OutlinedButton(
                        onClick = onReExtract,
                        enabled = !isExtracting,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.testTag("scanner_reextract_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Run OCR", maxLines = 1)
                    }
                }

                if (pdfPageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onPreviousPdfPage,
                            enabled = pdfPageIndex > 0
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                            Text("Prev Page")
                        }
                        Text(
                            text = "Page ${pdfPageIndex + 1} of $pdfPageCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onNextPdfPage,
                            enabled = pdfPageIndex < pdfPageCount - 1
                        ) {
                            Text("Next Page")
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}
