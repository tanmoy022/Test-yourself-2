package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ChatRequest(
    val messages: List<ChatMessage>
)

@JsonClass(generateAdapter = true)
data class ChatMessage(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class ChatResponse(
    val choices: List<ChatChoice>? = null,
    val error: ChatErrorBody? = null
)

@JsonClass(generateAdapter = true)
data class ChatChoice(
    val message: ChatChoiceMessage? = null
)

@JsonClass(generateAdapter = true)
data class ChatChoiceMessage(
    val role: String? = null,
    val content: String? = null
)

@JsonClass(generateAdapter = true)
data class ChatErrorBody(
    val message: String? = null,
    val code: String? = null
)

@JsonClass(generateAdapter = true)
data class RawMcqEnvelope(
    val questions: List<RawMcqItem>? = null,
    val insufficientTextReason: String? = null
)

@JsonClass(generateAdapter = true)
data class RawMcqItem(
    val question: String? = null,
    val options: RawMcqOptions? = null,
    val correctAnswer: String? = null,
    val explanation: String? = null,
    val difficulty: String? = null,
    val topic: String? = null,
    val source: String? = null
)

@JsonClass(generateAdapter = true)
data class RawMcqOptions(
    val A: String? = null,
    val B: String? = null,
    val C: String? = null,
    val D: String? = null
)
