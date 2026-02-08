package org.example.services

import org.example.models.SearchResultItem
import kotlin.math.sqrt

/**
 * Сервис для поиска по индексу
 */
class SearchService(
    private val indexService: IndexService,
    private val embeddingService: EmbeddingService
) {
    /**
     * Поиск по запросу
     */
    suspend fun search(query: String, topK: Int = 5): List<SearchResultItem> {
        val chunks = indexService.getAllChunks()
        if (chunks.isEmpty()) return emptyList()

        val queryEmbedding = embeddingService.generateEmbedding(query)

        return chunks
            .map { chunk ->
                val score = cosineSimilarity(queryEmbedding, chunk.embedding)
                SearchResultItem(
                    documentName = chunk.documentName,
                    chunkIndex = chunk.chunkIndex,
                    text = chunk.text,
                    score = score
                )
            }
            .sortedByDescending { it.score }
            .take(topK)
    }

    /**
     * Вычисление косинусного сходства между двумя векторами
     */
    private fun cosineSimilarity(a: List<Double>, b: List<Double>): Double {
        if (a.size != b.size) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0.0) 0.0 else dot / denom
    }
}
