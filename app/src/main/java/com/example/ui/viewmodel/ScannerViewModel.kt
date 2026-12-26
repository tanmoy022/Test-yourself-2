package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnswerOption
import com.example.data.model.CropRect
import com.example.data.model.Difficulty
import com.example.data.model.McqDraft
import com.example.data.ocr.ImageProcessor
import com.example.data.ocr.OcrLanguage
import com.example.data.ocr.OcrService
import com.example.data.ocr.OcrTextProcessor
import com.example.data.remote.AiGenerationOutcome
import com.example.data.remote.AiQuestionClient
import com.example.data.repository.QuestionRepository
import com.example.data.repository.SaveQuestionsResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ScannerUiState(
    val originalBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val pdfUri: Uri? = null,
    val pdfPageCount: Int = 0,
    val pdfPageIndex: Int = 0,
    val isLoadingImage: Boolean = false,
    val isCropMode: Boolean = false,
    val cropRect: CropRect = CropRect(),
    val isExtractingOcr: Boolean = false,
    val selectedOcrLanguage: OcrLanguage = OcrLanguage.BENGALI_ENGLISH,
    val enhanceContrastForOcr: Boolean = true,
    val ocrEngineName: String? = null,
    val ocrLanguageLabel: String? = null,
    val ocrConfidencePercent: Int? = null,
    val isLowConfidence: Boolean = false,
    val ocrWarningMessage: String? = null,
    val isTextApproved: Boolean = false,
    val extractedText: String = "",
    val topicInput: String = "",
    val sourceReference: String = "Scanned page",
    val isGeneratingMcqs: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val reviewDrafts: List<McqDraft> = emptyList(),
    val skippedInvalidCount: Int = 0,
    val skippedDuplicateCount: Int = 0,
    val isSavingDrafts: Boolean = false,
    val lastSaveResult: SaveQuestionsResult? = null
)

class ScannerViewModel(
    private val ocrService: OcrService,
    private val aiClient: AiQuestionClient,
    private val questionRepository: QuestionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private var pendingCameraFile: File? = null
    private var pendingCameraUri: Uri? = null

    fun setPendingCameraTarget(file: File, uri: Uri) {
        pendingCameraFile = file
        pendingCameraUri = uri
    }

    fun clearPendingCameraTarget() {
        pendingCameraFile = null
        pendingCameraUri = null
    }

    fun loadCapturedCameraImage(context: Context) {
        val file = pendingCameraFile
        val uri = pendingCameraUri
        val appContext = context.applicationContext
        if (file == null && uri == null) {
            _uiState.update {
                it.copy(
                    isLoadingImage = false,
                    infoMessage = null,
                    errorMessage = "Could not recover the captured camera photo. Please try taking it again."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingImage = true,
                    errorMessage = null,
                    infoMessage = "Loading camera photo...",
                    pdfUri = null,
                    pdfPageCount = 0,
                    pdfPageIndex = 0,
                    isCropMode = false,
                    cropRect = CropRect()
                )
            }
            runCatching { ImageProcessor.loadCameraCaptureBitmap(appContext, file, uri) }
                .onSuccess { bitmap ->
                    clearPendingCameraTarget()
                    _uiState.update {
                        it.copy(
                            isLoadingImage = false,
                            originalBitmap = bitmap,
                            previewBitmap = bitmap,
                            sourceReference = "Camera scan",
                            ocrEngineName = null,
                            ocrLanguageLabel = null,
                            ocrConfidencePercent = null,
                            isLowConfidence = false,
                            ocrWarningMessage = null,
                            isTextApproved = false,
                            infoMessage = null,
                            errorMessage = null
                        )
                    }
                    runOcrOnCurrentBitmap()
                }
                .onFailure { err ->
                    clearPendingCameraTarget()
                    _uiState.update {
                        it.copy(
                            isLoadingImage = false,
                            infoMessage = null,
                            errorMessage = err.message ?: "Could not open the captured photo."
                        )
                    }
                }
        }
    }

    fun loadImageFromUri(context: Context, uri: Uri?, sourceLabel: String) {
        if (uri == null) {
            _uiState.update {
                it.copy(
                    isLoadingImage = false,
                    infoMessage = null,
                    errorMessage = "No image was selected. Please pick a JPEG, PNG, or WebP image."
                )
            }
            return
        }

        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingImage = true,
                    errorMessage = null,
                    infoMessage = "Loading image...",
                    pdfUri = null,
                    pdfPageCount = 0,
                    pdfPageIndex = 0,
                    isCropMode = false,
                    cropRect = CropRect()
                )
            }
            runCatching { ImageProcessor.decodeBitmapFromUri(appContext, uri) }
                .onSuccess { bitmap ->
                    // Show preview immediately before starting OCR
                    _uiState.update {
                        it.copy(
                            isLoadingImage = false,
                            originalBitmap = bitmap,
                            previewBitmap = bitmap,
                            sourceReference = sourceLabel,
                            ocrEngineName = null,
                            ocrLanguageLabel = null,
                            ocrConfidencePercent = null,
                            isLowConfidence = false,
                            ocrWarningMessage = null,
                            isTextApproved = false,
                            infoMessage = null,
                            errorMessage = null
                        )
                    }
                    runOcrOnCurrentBitmap()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingImage = false,
                            infoMessage = null,
                            errorMessage = err.message ?: "Could not open the selected image."
                        )
                    }
                }
        }
    }

    fun loadPdfFromUri(context: Context, uri: Uri?, pageIndex: Int = 0) {
        if (uri == null) {
            _uiState.update {
                it.copy(
                    isLoadingImage = false,
                    errorMessage = "No PDF file was selected."
                )
            }
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingImage = true,
                    errorMessage = null,
                    infoMessage = "Rendering PDF page...",
                    isCropMode = false,
                    cropRect = CropRect()
                )
            }
            runCatching { ImageProcessor.renderPdfPage(appContext, uri, pageIndex) }
                .onSuccess { pdfInfo ->
                    _uiState.update {
                        it.copy(
                            isLoadingImage = false,
                            originalBitmap = pdfInfo.bitmap,
                            previewBitmap = pdfInfo.bitmap,
                            pdfUri = pdfInfo.uri,
                            pdfPageCount = pdfInfo.pageCount,
                            pdfPageIndex = pdfInfo.currentPageIndex,
                            sourceReference = "PDF page ${pdfInfo.currentPageIndex + 1} of ${pdfInfo.pageCount}",
                            ocrEngineName = null,
                            ocrLanguageLabel = null,
                            ocrConfidencePercent = null,
                            isLowConfidence = false,
                            ocrWarningMessage = null,
                            isTextApproved = false,
                            infoMessage = null,
                            errorMessage = null
                        )
                    }
                    runOcrOnCurrentBitmap()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingImage = false,
                            infoMessage = null,
                            errorMessage = err.message ?: "Failed to open PDF file."
                        )
                    }
                }
        }
    }

    fun rotatePreview(degrees: Float) {
        val current = _uiState.value.previewBitmap ?: return
        val rotated = ImageProcessor.rotateBitmap(current, degrees)
        _uiState.update {
            it.copy(
                previewBitmap = rotated,
                isCropMode = false,
                cropRect = CropRect(),
                errorMessage = null
            )
        }
    }

    fun toggleCropMode() {
        _uiState.update {
            it.copy(
                isCropMode = !it.isCropMode,
                cropRect = CropRect(left = 0.05f, top = 0.05f, right = 0.95f, bottom = 0.95f)
            )
        }
    }

    fun updateCropRect(rect: CropRect) {
        val safeLeft = rect.left.coerceIn(0f, 0.85f)
        val safeTop = rect.top.coerceIn(0f, 0.85f)
        val safeRight = rect.right.coerceIn(safeLeft + 0.1f, 1f)
        val safeBottom = rect.bottom.coerceIn(safeTop + 0.1f, 1f)
        _uiState.update {
            it.copy(cropRect = CropRect(safeLeft, safeTop, safeRight, safeBottom))
        }
    }

    fun applyCrop() {
        val state = _uiState.value
        val current = state.previewBitmap ?: return
        val cropped = ImageProcessor.cropBitmap(current, state.cropRect)
        _uiState.update {
            it.copy(
                previewBitmap = cropped,
                isCropMode = false,
                cropRect = CropRect(),
                infoMessage = "Crop applied. Re-extracting text..."
            )
        }
        runOcrOnCurrentBitmap()
    }

    fun resetImage() {
        val original = _uiState.value.originalBitmap ?: return
        _uiState.update {
            it.copy(
                previewBitmap = original,
                isCropMode = false,
                cropRect = CropRect(),
                infoMessage = "Image reset."
            )
        }
    }

    fun clearScan() {
        _uiState.update {
            ScannerUiState(
                selectedOcrLanguage = it.selectedOcrLanguage,
                enhanceContrastForOcr = it.enhanceContrastForOcr,
                reviewDrafts = it.reviewDrafts,
                skippedInvalidCount = it.skippedInvalidCount,
                skippedDuplicateCount = it.skippedDuplicateCount
            )
        }
    }

    fun selectOcrLanguage(language: OcrLanguage) {
        val current = _uiState.value
        if (current.selectedOcrLanguage == language) return
        _uiState.update {
            it.copy(
                selectedOcrLanguage = language,
                isTextApproved = false,
                errorMessage = null
            )
        }
        if (current.previewBitmap != null && !current.isExtractingOcr) {
            runOcrOnCurrentBitmap()
        }
    }

    fun toggleEnhanceContrast() {
        val current = _uiState.value
        _uiState.update {
            it.copy(
                enhanceContrastForOcr = !it.enhanceContrastForOcr,
                isTextApproved = false,
                errorMessage = null
            )
        }
        if (current.previewBitmap != null && !current.isExtractingOcr) {
            runOcrOnCurrentBitmap()
        }
    }

    fun setTextApproved(approved: Boolean) {
        _uiState.update {
            it.copy(
                isTextApproved = approved,
                errorMessage = if (approved && it.errorMessage?.contains("approve", ignoreCase = true) == true) {
                    null
                } else {
                    it.errorMessage
                }
            )
        }
    }

    fun runOcrOnCurrentBitmap() {
        val snapshot = _uiState.value
        val bitmap = snapshot.previewBitmap ?: return
        val selectedLanguage = snapshot.selectedOcrLanguage
        val enhanceContrast = snapshot.enhanceContrastForOcr
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExtractingOcr = true,
                    isTextApproved = false,
                    ocrWarningMessage = null,
                    isLowConfidence = false,
                    ocrConfidencePercent = null,
                    errorMessage = null,
                    infoMessage = "Extracting text with ${selectedLanguage.displayName}..."
                )
            }
            try {
                val result = ocrService.recognize(
                    bitmap = bitmap,
                    language = selectedLanguage,
                    enhanceContrast = enhanceContrast
                )
                val stats = OcrTextProcessor.analyze(result.text)
                _uiState.update {
                    it.copy(
                        isExtractingOcr = false,
                        extractedText = result.text,
                        ocrEngineName = result.engineName,
                        ocrLanguageLabel = result.languageLabel,
                        ocrConfidencePercent = result.confidencePercent,
                        isLowConfidence = result.isLowConfidence,
                        ocrWarningMessage = result.warningMessage,
                        isTextApproved = false,
                        infoMessage = if (stats.isSufficientForMcq && !result.isLowConfidence) {
                            "Extracted ${stats.wordCount} words. Compare with the original image and approve before generating MCQs."
                        } else {
                            null
                        },
                        errorMessage = if (!stats.isSufficientForMcq && result.warningMessage == null) {
                            stats.issueMessage
                        } else {
                            null
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExtractingOcr = false,
                        ocrEngineName = selectedLanguage.engineType.displayName,
                        ocrLanguageLabel = selectedLanguage.displayName,
                        ocrConfidencePercent = null,
                        isLowConfidence = false,
                        ocrWarningMessage = null,
                        isTextApproved = false,
                        infoMessage = null,
                        errorMessage = e.message ?: "Text recognition failed. Try a clearer image."
                    )
                }
            }
        }
    }

    fun updateExtractedText(text: String) {
        _uiState.update { it.copy(extractedText = text, errorMessage = null) }
    }

    fun updateTopicInput(topic: String) {
        _uiState.update { it.copy(topicInput = topic) }
    }

    fun updateSourceReference(source: String) {
        _uiState.update { it.copy(sourceReference = source) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun setPermissionError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun generateMcqs(onSuccessNavigateToReview: () -> Unit) {
        val state = _uiState.value
        val stats = OcrTextProcessor.analyze(state.extractedText)
        if (!stats.isSufficientForMcq) {
            _uiState.update {
                it.copy(errorMessage = stats.issueMessage ?: "Please provide more readable text.")
            }
            return
        }
        if (!state.isTextApproved) {
            _uiState.update {
                it.copy(
                    errorMessage = "Please review and approve the extracted text before generating MCQs."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingMcqs = true,
                    errorMessage = null,
                    infoMessage = null,
                    lastSaveResult = null
                )
            }
            val existingHashes = questionRepository.getAllNormalizedHashes()
            when (
                val outcome = aiClient.generateMcqs(
                    sourceText = state.extractedText,
                    topic = state.topicInput,
                    sourceReference = state.sourceReference,
                    existingHashes = existingHashes
                )
            ) {
                is AiGenerationOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            isGeneratingMcqs = false,
                            reviewDrafts = outcome.drafts,
                            skippedInvalidCount = outcome.skippedInvalidCount,
                            skippedDuplicateCount = outcome.skippedDuplicateCount
                        )
                    }
                    onSuccessNavigateToReview()
                }
                is AiGenerationOutcome.InsufficientText -> {
                    _uiState.update {
                        it.copy(
                            isGeneratingMcqs = false,
                            errorMessage = outcome.reason
                        )
                    }
                }
                is AiGenerationOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            isGeneratingMcqs = false,
                            errorMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun toggleDraftSelected(localId: String) {
        _uiState.update { state ->
            state.copy(
                reviewDrafts = state.reviewDrafts.map { draft ->
                    if (draft.localId == localId) draft.copy(isSelected = !draft.isSelected) else draft
                }
            )
        }
    }

    fun selectAllDrafts(selected: Boolean) {
        _uiState.update { state ->
            state.copy(
                reviewDrafts = state.reviewDrafts.map { it.copy(isSelected = selected) }
            )
        }
    }

    fun updateDraft(updated: McqDraft) {
        _uiState.update { state ->
            state.copy(
                reviewDrafts = state.reviewDrafts.map { if (it.localId == updated.localId) updated else it }
            )
        }
    }

    fun deleteDraft(localId: String) {
        _uiState.update { state ->
            state.copy(reviewDrafts = state.reviewDrafts.filterNot { it.localId == localId })
        }
    }

    fun regenerateDraft(localId: String) {
        val state = _uiState.value
        val target = state.reviewDrafts.firstOrNull { it.localId == localId } ?: return
        val sourceText = target.sourceText.ifBlank { state.extractedText }
        if (sourceText.isBlank()) {
            _uiState.update {
                it.copy(
                    reviewDrafts = it.reviewDrafts.map { d ->
                        if (d.localId == localId) d.copy(regenerationError = "Source text missing.") else d
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    reviewDrafts = current.reviewDrafts.map {
                        if (it.localId == localId) it.copy(isRegenerating = true, regenerationError = null) else it
                    }
                )
            }
            val avoidList = _uiState.value.reviewDrafts.map { it.question }
            when (
                val outcome = aiClient.regenerateSingleMcq(
                    sourceText = sourceText,
                    topic = target.topic,
                    sourceReference = target.sourceReference,
                    avoidQuestions = avoidList
                )
            ) {
                is AiGenerationOutcome.Success -> {
                    val replacement = outcome.drafts.firstOrNull()
                    if (replacement != null) {
                        val existingHashes = questionRepository.getAllNormalizedHashes()
                        val hash = OcrTextProcessor.normalizeForDuplicateCheck(replacement.question)
                        val isDup = existingHashes.contains(hash)
                        _uiState.update { current ->
                            current.copy(
                                reviewDrafts = current.reviewDrafts.map { d ->
                                    if (d.localId == localId) {
                                        replacement.copy(
                                            localId = localId,
                                            isDuplicateInLibrary = isDup,
                                            isSelected = !isDup
                                        )
                                    } else d
                                }
                            )
                        }
                    } else {
                        markRegenError(localId, "No valid replacement question was returned.")
                    }
                }
                is AiGenerationOutcome.InsufficientText -> markRegenError(localId, outcome.reason)
                is AiGenerationOutcome.Error -> markRegenError(localId, outcome.message)
            }
        }
    }

    private fun markRegenError(localId: String, message: String) {
        _uiState.update { current ->
            current.copy(
                reviewDrafts = current.reviewDrafts.map {
                    if (it.localId == localId) it.copy(isRegenerating = false, regenerationError = message) else it
                }
            )
        }
    }

    fun saveSelectedDrafts(onComplete: (SaveQuestionsResult) -> Unit) {
        val selected = _uiState.value.reviewDrafts.filter { it.isSelected }
        if (selected.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one valid question to save.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingDrafts = true, errorMessage = null) }
            val result = questionRepository.saveDrafts(selected)
            val remaining = _uiState.value.reviewDrafts.filterNot { it.isSelected }
            _uiState.update {
                it.copy(
                    isSavingDrafts = false,
                    reviewDrafts = remaining,
                    lastSaveResult = result,
                    infoMessage = buildString {
                        append("Saved ${result.savedCount} question(s).")
                        if (result.duplicateCount > 0) append(" Skipped ${result.duplicateCount} duplicate(s).")
                        if (result.invalidCount > 0) append(" Skipped ${result.invalidCount} invalid.")
                    }
                )
            }
            onComplete(result)
        }
    }

    fun createDraftEdit(
        draft: McqDraft,
        question: String,
        optionA: String,
        optionB: String,
        optionC: String,
        optionD: String,
        correctAnswer: AnswerOption,
        explanation: String,
        difficulty: Difficulty,
        topic: String
    ): McqDraft = draft.copy(
        question = question.trim(),
        optionA = optionA.trim(),
        optionB = optionB.trim(),
        optionC = optionC.trim(),
        optionD = optionD.trim(),
        correctAnswer = correctAnswer,
        explanation = explanation.trim(),
        difficulty = difficulty,
        topic = topic.trim().ifBlank { "General" },
        regenerationError = null
    )
}
