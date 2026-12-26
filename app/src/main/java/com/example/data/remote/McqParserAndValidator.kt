package com.example.data.remote

import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.model.McqDraft
import com.example.data.ocr.OcrTextProcessor
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.UUID

sealed class McqParseResult {
    data class Success(
        val drafts: List<McqDraft>,
        val skippedInvalidCount: Int,
        val skippedDuplicateCount: Int
    ) : McqParseResult()

    data class InsufficientText(val reason: String) : McqParseResult()
    data class Failure(val message: String) : McqParseResult()
}

object McqParserAndValidator {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val envelopeAdapter = moshi.adapter(RawMcqEnvelope::class.java)
    private val singleItemAdapter = moshi.adapter(RawMcqItem::class.java)

    fun extractJsonObject(rawContent: String): String? {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return null

        // Strip markdown code fences if present
        val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)\\s*```", RegexOption.IGNORE_CASE)
        val fenced = fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
        val candidate = if (!fenced.isNullOrEmpty()) fenced else trimmed

        val firstBrace = candidate.indexOf('{')
        val lastBrace = candidate.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return candidate.substring(firstBrace, lastBrace + 1)
        }
        return null
    }

    fun parseEnvelope(
        rawContent: String,
        sourceText: String,
        defaultTopic: String,
        defaultSourceReference: String,
        existingHashes: Set<String> = emptySet()
    ): McqParseResult {
        val json = extractJsonObject(rawContent)
            ?: return McqParseResult.Failure(
                "AI returned an unreadable response format. Please try generating again."
            )

        val envelope = try {
            envelopeAdapter.fromJson(json)
        } catch (_: Exception) {
            // Try fallback: maybe the model returned a single MCQ object directly
            val single = try {
                singleItemAdapter.fromJson(json)
            } catch (_: Exception) {
                null
            }
            if (single?.question != null && single.options != null) {
                RawMcqEnvelope(questions = listOf(single))
            } else {
                return McqParseResult.Failure(
                    "AI response JSON was malformed and could not be validated."
                )
            }
        } ?: return McqParseResult.Failure("AI returned an empty response payload.")

        val insufficientReason = envelope.insufficientTextReason?.trim()
        val rawQuestions = envelope.questions.orEmpty()
        if (rawQuestions.isEmpty()) {
            return if (!insufficientReason.isNullOrBlank()) {
                McqParseResult.InsufficientText(insufficientReason)
            } else {
                McqParseResult.InsufficientText(
                    "The AI could not extract reliable MCQs from this text. Try scanning a clearer or more informative page."
                )
            }
        }

        val validDrafts = mutableListOf<McqDraft>()
        val seenInBatch = mutableSetOf<String>()
        var skippedInvalid = 0
        var skippedDuplicate = 0

        for (raw in rawQuestions) {
            val draft = validateSingleItem(
                raw = raw,
                sourceText = sourceText,
                defaultTopic = defaultTopic,
                defaultSourceReference = defaultSourceReference,
                existingHashes = existingHashes
            )
            if (draft == null) {
                skippedInvalid++
                continue
            }
            val hash = OcrTextProcessor.normalizeForDuplicateCheck(draft.question)
            if (hash.isEmpty() || !seenInBatch.add(hash)) {
                skippedDuplicate++
                continue
            }
            validDrafts.add(draft)
        }

        if (validDrafts.isEmpty()) {
            return if (!insufficientReason.isNullOrBlank()) {
                McqParseResult.InsufficientText(insufficientReason)
            } else {
                McqParseResult.Failure(
                    "None of the generated questions passed validation (4 distinct options and 1 valid answer required)."
                )
            }
        }

        return McqParseResult.Success(
            drafts = validDrafts,
            skippedInvalidCount = skippedInvalid,
            skippedDuplicateCount = skippedDuplicate
        )
    }

    fun validateSingleItem(
        raw: RawMcqItem,
        sourceText: String,
        defaultTopic: String,
        defaultSourceReference: String,
        existingHashes: Set<String> = emptySet()
    ): McqDraft? {
        val question = raw.question?.trim().orEmpty()
        if (question.isBlank() || question.length < 8) return null

        val rawOpts = raw.options ?: return null
        val optA = rawOpts.A?.trim().orEmpty()
        val optB = rawOpts.B?.trim().orEmpty()
        val optC = rawOpts.C?.trim().orEmpty()
        val optD = rawOpts.D?.trim().orEmpty()
        val options = listOf(optA, optB, optC, optD)
        if (options.any { it.isBlank() }) return null
        // Must have exactly four distinct options (case-insensitive)
        if (options.map { it.lowercase() }.distinct().size != 4) return null

        val correctAnswer = AnswerOption.fromString(raw.correctAnswer) ?: return null
        val explanation = raw.explanation?.trim().orEmpty()
        if (explanation.isBlank()) return null

        val difficulty = Difficulty.fromString(raw.difficulty)
        val topic = raw.topic?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultTopic.trim().takeIf { it.isNotBlank() }
            ?: "General"
        val source = raw.source?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultSourceReference.trim().takeIf { it.isNotBlank() }
            ?: "Scanned page"

        val hash = OcrTextProcessor.normalizeForDuplicateCheck(question)
        val isDuplicate = hash.isNotEmpty() && existingHashes.contains(hash)

        return McqDraft(
            localId = UUID.randomUUID().toString(),
            question = question,
            optionA = optA,
            optionB = optB,
            optionC = optC,
            optionD = optD,
            correctAnswer = correctAnswer,
            explanation = explanation,
            difficulty = difficulty,
            topic = topic,
            sourceReference = source,
            sourceText = sourceText,
            isSelected = !isDuplicate,
            isDuplicateInLibrary = isDuplicate
        )
    }
}
