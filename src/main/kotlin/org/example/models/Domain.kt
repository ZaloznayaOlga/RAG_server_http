package org.example.models

import kotlinx.serialization.Serializable

/**
 * Чанк документа с эмбеддингом
 */
@Serializable
data class DocumentChunk(
    val documentName: String,
    val chunkIndex: Int,
    val text: String,
    val embedding: List<Double>
)

/**
 * Индекс всех документов
 */
@Serializable
data class DocumentIndex(
    val documents: MutableList<DocumentChunk> = mutableListOf()
)
