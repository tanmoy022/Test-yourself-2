package com.example

import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.ocr.OcrTextProcessor
import com.example.data.remote.McqParseResult
import com.example.data.remote.McqParserAndValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class McqParserAndValidatorTest {

    @Test
    fun parseValidEnvelope_returnsValidatedDrafts() {
        val json = """
            {
              "questions": [
                {
                  "question": "What is the capital of Bangladesh?",
                  "options": {
                    "A": "Dhaka",
                    "B": "Chittagong",
                    "C": "Khulna",
                    "D": "Rajshahi"
                  },
                  "correctAnswer": "A",
                  "explanation": "Dhaka is the capital of Bangladesh.",
                  "difficulty": "easy",
                  "topic": "Geography",
                  "source": "Page 1"
                }
              ],
              "insufficientTextReason": null
            }
        """.trimIndent()

        val result = McqParserAndValidator.parseEnvelope(
            rawContent = json,
            sourceText = "Dhaka is the capital of Bangladesh.",
            defaultTopic = "GK",
            defaultSourceReference = "Scanned page"
        )

        assertTrue(result is McqParseResult.Success)
        val success = result as McqParseResult.Success
        assertEquals(1, success.drafts.size)
        assertEquals(0, success.skippedInvalidCount)
        assertEquals(0, success.skippedDuplicateCount)
        val q = success.drafts.first()
        assertEquals(AnswerOption.A, q.correctAnswer)
        assertEquals(Difficulty.EASY, q.difficulty)
        assertEquals("Geography", q.topic)
    }

    @Test
    fun parseMarkdownFencedJson_extractsSuccessfully() {
        val wrapped = """
            Here are your questions:
            ```json
            {
              "questions": [
                {
                  "question": "Which planet is closest to the Sun?",
                  "options": {"A": "Venus", "B": "Mercury", "C": "Earth", "D": "Mars"},
                  "correctAnswer": "b)",
                  "explanation": "Mercury orbits closest to the Sun.",
                  "difficulty": "basic"
                }
              ]
            }
            ```
        """.trimIndent()

        val result = McqParserAndValidator.parseEnvelope(
            rawContent = wrapped,
            sourceText = "Mercury is closest to the Sun.",
            defaultTopic = "Astronomy",
            defaultSourceReference = "Notes"
        )

        assertTrue(result is McqParseResult.Success)
        val draft = (result as McqParseResult.Success).drafts.first()
        assertEquals(AnswerOption.B, draft.correctAnswer)
        assertEquals(Difficulty.EASY, draft.difficulty)
    }

    @Test
    fun rejectsQuestionsWithoutExactlyFourDistinctOptions() {
        val json = """
            {
              "questions": [
                {
                  "question": "Missing option D should be rejected?",
                  "options": {"A": "One", "B": "Two", "C": "Three", "D": "  "},
                  "correctAnswer": "A",
                  "explanation": "Invalid blank option."
                },
                {
                  "question": "Duplicate option values should be rejected?",
                  "options": {"A": "Paris", "B": "paris", "C": "Rome", "D": "Berlin"},
                  "correctAnswer": "A",
                  "explanation": "Duplicate option."
                },
                {
                  "question": "Which gas makes up most of Earth's atmosphere?",
                  "options": {"A": "Oxygen", "B": "Nitrogen", "C": "Argon", "D": "Carbon dioxide"},
                  "correctAnswer": "B",
                  "explanation": "Nitrogen makes up about 78% of Earth's atmosphere.",
                  "difficulty": "medium"
                }
              ]
            }
        """.trimIndent()

        val result = McqParserAndValidator.parseEnvelope(
            rawContent = json,
            sourceText = "Earth's atmosphere is 78% nitrogen.",
            defaultTopic = "Science",
            defaultSourceReference = "Page 4"
        )

        assertTrue(result is McqParseResult.Success)
        val success = result as McqParseResult.Success
        assertEquals(1, success.drafts.size)
        assertEquals(2, success.skippedInvalidCount)
    }

    @Test
    fun rejectsInvalidCorrectAnswerKey() {
        val json = """
            {
              "questions": [
                {
                  "question": "Question with invalid answer key?",
                  "options": {"A": "1", "B": "2", "C": "3", "D": "4"},
                  "correctAnswer": "E",
                  "explanation": "E is not a valid option."
                },
                {
                  "question": "Question with multiple answer keys?",
                  "options": {"A": "1", "B": "2", "C": "3", "D": "4"},
                  "correctAnswer": "A, B",
                  "explanation": "Only one answer allowed."
                }
              ]
            }
        """.trimIndent()

        val result = McqParserAndValidator.parseEnvelope(
            rawContent = json,
            sourceText = "Numbers 1 2 3 4.",
            defaultTopic = "",
            defaultSourceReference = ""
        )

        assertTrue(result is McqParseResult.Failure)
    }

    @Test
    fun skipsDuplicatesInsideBatchAndFlagsExistingLibraryDuplicates() {
        val existingHash = OcrTextProcessor.normalizeForDuplicateCheck("Who wrote Hamlet?")
        val json = """
            {
              "questions": [
                {
                  "question": "Who wrote Hamlet?",
                  "options": {"A": "Shakespeare", "B": "Milton", "C": "Keats", "D": "Wordsworth"},
                  "correctAnswer": "A",
                  "explanation": "William Shakespeare wrote Hamlet."
                },
                {
                  "question": "Who wrote hamlet?!",
                  "options": {"A": "Shakespeare", "B": "Milton", "C": "Keats", "D": "Wordsworth"},
                  "correctAnswer": "A",
                  "explanation": "Duplicate in same batch."
                }
              ]
            }
        """.trimIndent()

        val result = McqParserAndValidator.parseEnvelope(
            rawContent = json,
            sourceText = "William Shakespeare wrote Hamlet.",
            defaultTopic = "Literature",
            defaultSourceReference = "Page 2",
            existingHashes = setOf(existingHash)
        )

        assertTrue(result is McqParseResult.Success)
        val success = result as McqParseResult.Success
        assertEquals(1, success.drafts.size)
        assertEquals(1, success.skippedDuplicateCount)
        assertTrue(success.drafts.first().isDuplicateInLibrary)
        assertTrue(!success.drafts.first().isSelected)
    }

    @Test
    fun returnsInsufficientTextReasonWhenAiCannotGenerate() {
        val json = """
            {
              "questions": [],
              "insufficientTextReason": "The scanned text contains only blurry fragments."
            }
        """.trimIndent()

        val result = McqParserAndValidator.parseEnvelope(
            rawContent = json,
            sourceText = "blur x y z",
            defaultTopic = "",
            defaultSourceReference = ""
        )

        assertTrue(result is McqParseResult.InsufficientText)
        assertEquals(
            "The scanned text contains only blurry fragments.",
            (result as McqParseResult.InsufficientText).reason
        )
    }
}
