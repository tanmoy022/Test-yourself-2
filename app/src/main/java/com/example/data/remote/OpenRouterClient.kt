package com.example.data.remote

import com.example.data.model.AiConnectionState
import com.example.data.model.McqDraft
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed class AiGenerationOutcome {
    data class Success(
        val drafts: List<McqDraft>,
        val skippedInvalidCount: Int,
        val skippedDuplicateCount: Int
    ) : AiGenerationOutcome()

    data class InsufficientText(val reason: String) : AiGenerationOutcome()
    data class Error(val message: String, val isRateLimit: Boolean = false) : AiGenerationOutcome()
}

interface AiQuestionClient {
    val endpointHost: String
    suspend fun generateMcqs(
        sourceText: String,
        topic: String,
        sourceReference: String,
        existingHashes: Set<String>
    ): AiGenerationOutcome

    suspend fun regenerateSingleMcq(
        sourceText: String,
        topic: String,
        sourceReference: String,
        avoidQuestions: List<String>
    ): AiGenerationOutcome

    suspend fun checkConnection(): AiConnectionState
}

class OpenRouterClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val api: OpenRouterApi = buildApi(baseUrl)
) : AiQuestionClient {

    override val endpointHost: String = baseUrl
        .removePrefix("https://")
        .removePrefix("http://")
        .trimEnd('/')

    override suspend fun generateMcqs(
        sourceText: String,
        topic: String,
        sourceReference: String,
        existingHashes: Set<String>
    ): AiGenerationOutcome {
        val cleanedSource = sourceText.trim()
        if (cleanedSource.isBlank()) {
            return AiGenerationOutcome.InsufficientText("Source text is empty. Scan or paste study material first.")
        }
        val prompt = buildGeneratePrompt(cleanedSource, topic, sourceReference)
        return executePrompt(prompt, cleanedSource, topic, sourceReference, existingHashes)
    }

    override suspend fun regenerateSingleMcq(
        sourceText: String,
        topic: String,
        sourceReference: String,
        avoidQuestions: List<String>
    ): AiGenerationOutcome {
        val cleanedSource = sourceText.trim()
        if (cleanedSource.isBlank()) {
            return AiGenerationOutcome.Error("No source text is available to regenerate this question.")
        }
        val prompt = buildRegeneratePrompt(cleanedSource, topic, sourceReference, avoidQuestions)
        return executePrompt(prompt, cleanedSource, topic, sourceReference, emptySet())
    }

    override suspend fun checkConnection(): AiConnectionState {
        val start = System.currentTimeMillis()
        return try {
            val response = api.chat(
                ChatRequest(
                    messages = listOf(
                        ChatMessage(
                            role = "user",
                            content = "Reply with strictly the word READY."
                        )
                    )
                )
            )
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            when {
                response.isSuccessful -> {
                    val content = response.body()?.choices?.firstOrNull()?.message?.content?.trim()
                    if (!content.isNullOrBlank()) {
                        AiConnectionState.Connected(elapsed, "Worker reachable (${elapsed} ms)")
                    } else {
                        AiConnectionState.Error("Endpoint responded without message content.")
                    }
                }
                response.code() == 429 ->
                    AiConnectionState.RateLimited("Rate limit reached (HTTP 429). Please wait and try again.")
                else ->
                    AiConnectionState.Error("Server returned HTTP ${response.code()}.")
            }
        } catch (_: UnknownHostException) {
            AiConnectionState.Offline("No internet connection or host unreachable.")
        } catch (_: ConnectException) {
            AiConnectionState.Offline("Could not connect to AI endpoint.")
        } catch (_: SocketTimeoutException) {
            AiConnectionState.Error("Connection timed out while reaching AI endpoint.")
        } catch (_: IOException) {
            AiConnectionState.Offline("Network error while checking AI endpoint.")
        } catch (_: Exception) {
            AiConnectionState.Error("Unexpected error while checking AI connection.")
        }
    }

    private suspend fun executePrompt(
        prompt: String,
        sourceText: String,
        topic: String,
        sourceReference: String,
        existingHashes: Set<String>
    ): AiGenerationOutcome {
        return try {
            val response = api.chat(
                ChatRequest(
                    messages = listOf(ChatMessage(role = "user", content = prompt))
                )
            )
            if (!response.isSuccessful) {
                return when (response.code()) {
                    429 -> {
                        val retryAfter = response.headers()["Retry-After"]
                        val waitHint = if (!retryAfter.isNullOrBlank()) " Retry after ${retryAfter}s." else ""
                        AiGenerationOutcome.Error(
                            message = "AI service is temporarily rate-limited (HTTP 429). Please wait a moment and try again.$waitHint",
                            isRateLimit = true
                        )
                    }
                    in 500..599 -> AiGenerationOutcome.Error(
                        "AI server encountered a temporary error (HTTP ${response.code()}). Please try again shortly."
                    )
                    400, 422 -> AiGenerationOutcome.Error(
                        "The request could not be processed (HTTP ${response.code()}). Try shortening the text slightly."
                    )
                    else -> AiGenerationOutcome.Error(
                        "Request failed with HTTP ${response.code()}. Please try again."
                    )
                }
            }

            val body = response.body()
                ?: return AiGenerationOutcome.Error("AI returned an empty HTTP body.")

            val content = body.choices?.firstOrNull()?.message?.content?.trim()
            if (content.isNullOrBlank()) {
                val errMsg = body.error?.message?.takeIf { it.isNotBlank() }
                return AiGenerationOutcome.Error(
                    errMsg ?: "AI returned an empty message. Please try again."
                )
            }

            when (
                val parsed = McqParserAndValidator.parseEnvelope(
                    rawContent = content,
                    sourceText = sourceText,
                    defaultTopic = topic,
                    defaultSourceReference = sourceReference,
                    existingHashes = existingHashes
                )
            ) {
                is McqParseResult.Success -> AiGenerationOutcome.Success(
                    drafts = parsed.drafts,
                    skippedInvalidCount = parsed.skippedInvalidCount,
                    skippedDuplicateCount = parsed.skippedDuplicateCount
                )
                is McqParseResult.InsufficientText -> AiGenerationOutcome.InsufficientText(parsed.reason)
                is McqParseResult.Failure -> AiGenerationOutcome.Error(parsed.message)
            }
        } catch (_: SocketTimeoutException) {
            AiGenerationOutcome.Error("AI request timed out. Check your connection and try again.")
        } catch (_: UnknownHostException) {
            AiGenerationOutcome.Error("You appear to be offline. Connect to the internet to generate MCQs.")
        } catch (_: ConnectException) {
            AiGenerationOutcome.Error("Could not connect to the AI service. Check your internet connection.")
        } catch (_: IOException) {
            AiGenerationOutcome.Error("Network interrupted during MCQ generation. Please try again.")
        } catch (_: Exception) {
            AiGenerationOutcome.Error("Failed to parse the AI response. Please try again.")
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://testyourself.akash065056.workers.dev/"

        fun buildApi(baseUrl: String): OpenRouterApi {
            val normalizedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            // No sensitive body/header logging to protect user data and keep release clean
            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(normalizedUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(OpenRouterApi::class.java)
        }

        fun buildGeneratePrompt(
            sourceText: String,
            topic: String,
            sourceReference: String
        ): String {
            val topicHint = if (topic.isNotBlank()) "Preferred topic label: $topic" else "Infer a concise topic label from the text."
            val sourceHint = if (sourceReference.isNotBlank()) "Source reference: $sourceReference" else "Source reference: Scanned page"
            return """
You are an expert exam question writer. Convert ONLY the factual information in the SOURCE TEXT below into high-quality multiple-choice questions (MCQs).

STRICT RULES:
1. Return ONLY valid JSON. Do not include markdown fences or extra commentary.
2. Every MCQ MUST have:
   - "question": clear, unambiguous, self-contained question directly grounded in the source text.
   - "options": object with EXACTLY four distinct, plausible, non-empty options keyed "A", "B", "C", "D".
   - "correctAnswer": exactly one of "A", "B", "C", or "D".
   - "explanation": concise, accurate explanation citing the fact from the source text.
   - "difficulty": one of "easy", "medium", or "hard" — include a balanced mix.
   - "topic": concise subject/topic label.
   - "source": "$sourceHint".
3. Preserve exact names, dates, numbers, statistics, formulas, and definitions from the source text.
4. Do NOT invent outside facts unsupported by the source text.
5. If the SOURCE TEXT is written in Bengali (বাংলা), write the question, all four options, and the explanation in clear Bengali while preserving original names, dates, numbers, and technical terms. If mixed Bengali and English, keep the primary language consistent.
6. Do NOT create duplicate or repetitive questions.
7. Generate a reasonable number of questions proportional to the useful content (typically 3 to 12 questions for one page).
8. If the source text is too unclear, corrupted, or lacks factual content for reliable MCQs, return:
   {"questions": [], "insufficientTextReason": "Clear explanation why"}

$topicHint

REQUIRED JSON FORMAT:
{
  "questions": [
    {
      "question": "Question text here?",
      "options": {
        "A": "Option A",
        "B": "Option B",
        "C": "Option C",
        "D": "Option D"
      },
      "correctAnswer": "A",
      "explanation": "Explanation based strictly on the source text.",
      "difficulty": "medium",
      "topic": "Topic name",
      "source": "$sourceReference"
    }
  ],
  "insufficientTextReason": null
}

SOURCE TEXT:
$sourceText
""".trimIndent()
        }

        fun buildRegeneratePrompt(
            sourceText: String,
            topic: String,
            sourceReference: String,
            avoidQuestions: List<String>
        ): String {
            val avoidBlock = if (avoidQuestions.isNotEmpty()) {
                "DO NOT repeat or closely paraphrase any of these existing questions:\n" +
                    avoidQuestions.joinToString("\n") { "- $it" }
            } else {
                ""
            }
            return """
You are an expert exam question writer. Generate EXACTLY ONE new, distinct MCQ strictly from the SOURCE TEXT below.

$avoidBlock

Return ONLY valid JSON with this exact format (no markdown, no commentary):
{
  "questions": [
    {
      "question": "New distinct question?",
      "options": {
        "A": "Option A",
        "B": "Option B",
        "C": "Option C",
        "D": "Option D"
      },
      "correctAnswer": "B",
      "explanation": "Explanation grounded in the source text.",
      "difficulty": "medium",
      "topic": "${topic.ifBlank { "General" }}",
      "source": "${sourceReference.ifBlank { "Scanned page" }}"
    }
  ],
  "insufficientTextReason": null
}

If no additional distinct factual question can be generated from the source text, return:
{"questions": [], "insufficientTextReason": "Explain why"}

SOURCE TEXT:
$sourceText
""".trimIndent()
        }
    }
}
