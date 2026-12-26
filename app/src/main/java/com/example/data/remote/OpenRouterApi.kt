package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface OpenRouterApi {
    @Headers("Content-Type: application/json")
    @POST("chat")
    suspend fun chat(@Body request: ChatRequest): Response<ChatResponse>
}
