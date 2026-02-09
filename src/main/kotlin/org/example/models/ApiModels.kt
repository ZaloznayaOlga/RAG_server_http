package org.example.models

import kotlinx.serialization.Serializable

// --- Запросы ---

@Serializable
data class AddDocumentRequest(
    val name: String,
    val content: String,
    val format: String = "text"  // text | xml | html
)

@Serializable
data class SearchRequest(
    val query: String,
    val topK: Int = 5
)

// --- Ответы ---

@Serializable
data class AddDocumentResponse(
    val success: Boolean,
    val message: String,
    val chunksCount: Int
)

@Serializable
data class DocumentInfo(
    val name: String,
    val chunksCount: Int
)

@Serializable
data class DocumentListResponse(
    val documents: List<DocumentInfo>,
    val totalDocuments: Int,
    val totalChunks: Int
)

@Serializable
data class SearchResultItem(
    val documentName: String,
    val chunkIndex: Int,
    val text: String,
    val score: Double,
    // Метаданные реранкинга (опционально)
    val adjustedScore: Double? = null,
    val keywordMatches: Int? = null,
    val isCodeRelevant: Boolean? = null
)

@Serializable
data class SearchResponse(
    val query: String,
    val results: List<SearchResultItem>,
    // Метаданные обработки (опционально, если включен реранкинг или фильтрация)
    val totalCandidates: Int? = null,
    val filteredCount: Int? = null
)

@Serializable
data class DeleteResponse(
    val success: Boolean,
    val message: String,
    val deletedChunks: Int = 0
)

@Serializable
data class HealthResponse(
    val status: String,
    val ollamaConnected: Boolean,
    val documentsCount: Int,
    val chunksCount: Int
)

@Serializable
data class ErrorResponse(
    val success: Boolean = false,
    val error: String
)

// --- Внутренние модели для Ollama API ---

@Serializable
data class OllamaEmbeddingRequest(
    val model: String,
    val prompt: String
)

@Serializable
data class OllamaEmbeddingResponse(
    val embedding: List<Double>
)
