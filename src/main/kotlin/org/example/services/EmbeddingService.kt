package org.example.services

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.example.models.OllamaEmbeddingRequest
import org.example.models.OllamaEmbeddingResponse

/**
 * Сервис для генерации эмбеддингов через Ollama API
 */
class EmbeddingService(
    private val ollamaUrl: String = "http://localhost:11434",
    private val model: String = "nomic-embed-text",
    private val timeoutMs: Long = 60000
) {
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = timeoutMs
            connectTimeoutMillis = 10000
        }
    }

    /**
     * Генерация эмбеддинга для текста
     */
    suspend fun generateEmbedding(text: String): List<Double> {
        val response = client.post("$ollamaUrl/api/embeddings") {
            contentType(ContentType.Application.Json)
            setBody(OllamaEmbeddingRequest(model = model, prompt = text))
        }

        if (response.status != HttpStatusCode.OK) {
            throw OllamaException("Ошибка Ollama API: ${response.status}")
        }

        return response.body<OllamaEmbeddingResponse>().embedding
    }

    /**
     * Проверка подключения к Ollama
     */
    suspend fun checkConnection(): Boolean {
        return try {
            val response = client.get("$ollamaUrl/api/tags")
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            false
        }
    }

    fun close() {
        client.close()
    }
}

class OllamaException(message: String) : RuntimeException(message)
