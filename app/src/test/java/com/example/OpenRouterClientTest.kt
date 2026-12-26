package com.example

import com.example.data.model.AiConnectionState
import com.example.data.remote.AiGenerationOutcome
import com.example.data.remote.OpenRouterClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpenRouterClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OpenRouterClient

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        client = OpenRouterClient(baseUrl = server.url("/").toString())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun generateMcqs_sendsExpectedRequestFormatAndParsesChoiceContent() = runTest {
        val aiPayload = """
            {
              "choices": [
                {
                  "message": {
                    "role": "assistant",
                    "content": "{\"questions\":[{\"question\":\"Which unit measures electrical resistance?\",\"options\":{\"A\":\"Volt\",\"B\":\"Ohm\",\"C\":\"Ampere\",\"D\":\"Watt\"},\"correctAnswer\":\"B\",\"explanation\":\"Resistance is measured in ohms.\",\"difficulty\":\"easy\",\"topic\":\"Physics\"}]}"
                  }
                }
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(aiPayload))

        val outcome = client.generateMcqs(
            sourceText = "Electrical resistance is measured in ohms.",
            topic = "Physics",
            sourceReference = "Chapter 2",
            existingHashes = emptySet()
        )

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/chat", recorded.path)
        assertTrue(recorded.getHeader("Content-Type")?.contains("application/json") == true)
        assertNull("App must never send an Authorization header / API key", recorded.getHeader("Authorization"))
        val bodyText = recorded.body.readUtf8()
        assertTrue(bodyText.contains("\"messages\""))
        assertTrue(bodyText.contains("\"role\":\"user\""))
        assertTrue(bodyText.contains("Electrical resistance is measured in ohms."))

        assertTrue(outcome is AiGenerationOutcome.Success)
        val success = outcome as AiGenerationOutcome.Success
        assertEquals(1, success.drafts.size)
        assertEquals("Which unit measures electrical resistance?", success.drafts.first().question)
    }

    @Test
    fun generateMcqs_handlesHttp429RateLimit() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .addHeader("Retry-After", "12")
                .setBody("""{"error":{"message":"Rate limit exceeded"}}""")
        )

        val outcome = client.generateMcqs(
            sourceText = "Water freezes at 0 degrees Celsius under standard atmospheric pressure.",
            topic = "Science",
            sourceReference = "Page 1",
            existingHashes = emptySet()
        )

        assertTrue(outcome is AiGenerationOutcome.Error)
        val error = outcome as AiGenerationOutcome.Error
        assertTrue(error.isRateLimit)
        assertTrue(error.message.contains("429"))
        assertTrue(error.message.contains("12"))
    }

    @Test
    fun generateMcqs_handlesServerErrorWithoutCreatingFakeQuestions() = runTest {
        server.enqueue(MockResponse().setResponseCode(503).setBody("Service Unavailable"))

        val outcome = client.generateMcqs(
            sourceText = "Light travels at roughly 299,792 kilometers per second in vacuum.",
            topic = "Physics",
            sourceReference = "Page 3",
            existingHashes = emptySet()
        )

        assertTrue(outcome is AiGenerationOutcome.Error)
        assertTrue((outcome as AiGenerationOutcome.Error).message.contains("503"))
    }

    @Test
    fun generateMcqs_handlesEmptyChoices() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"choices":[]}"""))

        val outcome = client.generateMcqs(
            sourceText = "Photosynthesis occurs inside chloroplasts.",
            topic = "Biology",
            sourceReference = "Page 7",
            existingHashes = emptySet()
        )

        assertTrue(outcome is AiGenerationOutcome.Error)
    }

    @Test
    fun checkConnection_reportsConnectedAndRateLimited() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"choices":[{"message":{"role":"assistant","content":"READY"}}]}""")
        )
        val ok = client.checkConnection()
        assertTrue(ok is AiConnectionState.Connected)

        server.enqueue(MockResponse().setResponseCode(429))
        val limited = client.checkConnection()
        assertTrue(limited is AiConnectionState.RateLimited)
    }
}
