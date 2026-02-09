package org.example.routes

import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.example.models.*
import org.example.services.*
import org.example.utils.TextChunker
import org.example.utils.TextExtractor

/**
 * Определение API маршрутов для работы с документами
 */
fun Route.documentRoutes(
    indexService: IndexService,
    embeddingService: EmbeddingService,
    searchService: SearchService,
    configService: ConfigService,
    rerankService: RerankService
) {
    route("/api") {

        // POST /api/documents - добавить документ
        post("/documents") {
            try {
                val request = call.receive<AddDocumentRequest>()

                if (request.name.isBlank()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(error = "Имя документа не указано")
                    )
                    return@post
                }

                if (request.content.isBlank()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(error = "Контент документа пуст")
                    )
                    return@post
                }

                // Извлекаем текст в зависимости от формата
                val text = TextExtractor.extract(request.content, request.format)

                if (text.isBlank()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(error = "Не удалось извлечь текст из документа")
                    )
                    return@post
                }

                // Разбиваем на чанки
                val chunkTexts = TextChunker.splitIntoChunks(text)

                // Генерируем эмбеддинги и создаем чанки
                val chunks = chunkTexts.mapIndexed { index, chunkText ->
                    val embedding = embeddingService.generateEmbedding(chunkText)
                    DocumentChunk(
                        documentName = request.name,
                        chunkIndex = index,
                        text = chunkText,
                        embedding = embedding
                    )
                }

                // Сохраняем в индекс
                indexService.addChunks(chunks)

                call.respond(
                    HttpStatusCode.Created,
                    AddDocumentResponse(
                        success = true,
                        message = "Документ '${request.name}' успешно добавлен",
                        chunksCount = chunks.size
                    )
                )
            } catch (e: OllamaException) {
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    ErrorResponse(error = "Ollama недоступен: ${e.message}")
                )
            } catch (e: Exception) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse(error = "Ошибка при добавлении документа: ${e.message}")
                )
            }
        }

        // GET /api/documents - список документов
        get("/documents") {
            val docs = indexService.getDocuments()
            call.respond(
                DocumentListResponse(
                    documents = docs,
                    totalDocuments = docs.size,
                    totalChunks = docs.sumOf { it.chunksCount }
                )
            )
        }

        // DELETE /api/documents/{name} - удалить документ по имени
        delete("/documents/{name}") {
            val name = call.parameters["name"]

            if (name.isNullOrBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(error = "Имя документа не указано")
                )
                return@delete
            }

            val deletedCount = indexService.removeDocument(name)

            if (deletedCount == 0) {
                call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse(error = "Документ '$name' не найден")
                )
                return@delete
            }

            call.respond(
                DeleteResponse(
                    success = true,
                    message = "Документ '$name' удален",
                    deletedChunks = deletedCount
                )
            )
        }

        // DELETE /api/documents - очистить весь индекс
        delete("/documents") {
            val count = indexService.clearIndex()
            call.respond(
                DeleteResponse(
                    success = true,
                    message = "Индекс очищен",
                    deletedChunks = count
                )
            )
        }

        // POST /api/search - поиск (с реранкингом/фильтрацией по глобальной конфигурации)
        post("/search") {
            try {
                val request = call.receive<SearchRequest>()

                if (request.query.isBlank()) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(error = "Поисковый запрос пуст")
                    )
                    return@post
                }

                val topK = request.topK.coerceIn(1, 50)

                // Если обработка отключена — простой поиск
                if (!rerankService.isProcessingEnabled()) {
                    val results = searchService.search(request.query, topK)
                    call.respond(
                        SearchResponse(
                            query = request.query,
                            results = results
                        )
                    )
                    return@post
                }

                // Обработка включена — расширенный поиск
                val (candidates, _) = searchService.advancedSearch(request.query, topK)
                val processedResults = rerankService.process(request.query, candidates)

                call.respond(
                    SearchResponse(
                        query = request.query,
                        results = processedResults,
                        totalCandidates = candidates.size,
                        filteredCount = candidates.size - processedResults.size
                    )
                )
            } catch (e: OllamaException) {
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    ErrorResponse(error = "Ollama недоступен: ${e.message}")
                )
            } catch (e: Exception) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse(error = "Ошибка при поиске: ${e.message}")
                )
            }
        }

        // GET /api/health - проверка здоровья сервера
        get("/health") {
            val ollamaOk = embeddingService.checkConnection()
            val status = if (ollamaOk) "ok" else "degraded"

            call.respond(
                HealthResponse(
                    status = status,
                    ollamaConnected = ollamaOk,
                    documentsCount = indexService.getDocumentsCount(),
                    chunksCount = indexService.getChunksCount()
                )
            )
        }

        // --- Настройки реранкера ---

        // GET /api/config/rerank - получить текущие настройки
        get("/config/rerank") {
            val config = configService.getConfig()
            call.respond(
                ConfigResponse(
                    success = true,
                    config = config
                )
            )
        }

        // PUT /api/config/rerank - обновить настройки
        put("/config/rerank") {
            try {
                val request = call.receive<ConfigUpdateRequest>()
                val updatedConfig = configService.updateConfig(request.config)
                call.respond(
                    ConfigResponse(
                        success = true,
                        config = updatedConfig,
                        message = "Конфигурация обновлена"
                    )
                )
            } catch (e: Exception) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(error = "Ошибка обновления конфигурации: ${e.message}")
                )
            }
        }

        // POST /api/config/rerank/reset - сброс к настройкам по умолчанию
        post("/config/rerank/reset") {
            val config = configService.resetConfig()
            call.respond(
                ConfigResponse(
                    success = true,
                    config = config,
                    message = "Конфигурация сброшена к значениям по умолчанию"
                )
            )
        }

    }
}
