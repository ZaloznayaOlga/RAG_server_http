package org.example.services

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.example.models.DocumentChunk
import org.example.models.DocumentIndex
import org.example.models.DocumentInfo
import java.io.File

/**
 * Сервис для управления индексом документов
 */
class IndexService(
    private val indexFilePath: String = "document_index.json"
) {
    private val mutex = Mutex()
    private val json = Json { prettyPrint = true }
    private var index: DocumentIndex = loadIndex()

    private fun loadIndex(): DocumentIndex {
        val file = File(indexFilePath)
        if (!file.exists()) return DocumentIndex()
        val content = file.readText()
        if (content.isBlank()) return DocumentIndex()
        return json.decodeFromString<DocumentIndex>(content)
    }

    private fun saveIndex() {
        File(indexFilePath).writeText(json.encodeToString(index))
    }

    /**
     * Добавить чанки в индекс
     */
    suspend fun addChunks(chunks: List<DocumentChunk>) = mutex.withLock {
        index.documents.addAll(chunks)
        saveIndex()
    }

    /**
     * Удалить документ по имени
     */
    suspend fun removeDocument(name: String): Int = mutex.withLock {
        val removed = index.documents.count { it.documentName == name }
        index.documents.removeAll { it.documentName == name }
        if (removed > 0) saveIndex()
        removed
    }

    /**
     * Очистить весь индекс
     */
    suspend fun clearIndex(): Int = mutex.withLock {
        val count = index.documents.size
        index.documents.clear()
        saveIndex()
        count
    }

    /**
     * Получить список документов с количеством чанков
     */
    fun getDocuments(): List<DocumentInfo> {
        return index.documents
            .groupBy { it.documentName }
            .map { (name, chunks) -> DocumentInfo(name, chunks.size) }
    }

    /**
     * Получить все чанки
     */
    fun getAllChunks(): List<DocumentChunk> = index.documents.toList()

    /**
     * Проверить существование документа
     */
    fun documentExists(name: String): Boolean {
        return index.documents.any { it.documentName == name }
    }

    /**
     * Количество документов
     */
    fun getDocumentsCount(): Int = getDocuments().size

    /**
     * Количество чанков
     */
    fun getChunksCount(): Int = index.documents.size
}
