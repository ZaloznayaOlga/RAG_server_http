package org.example

import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import org.example.models.ErrorResponse
import org.example.routes.documentRoutes
import org.example.services.ConfigService
import org.example.services.EmbeddingService
import org.example.services.IndexService
import org.example.services.OllamaException
import org.example.services.RerankService
import org.example.services.SearchService

// --- Конфигурация ---
const val SERVER_PORT = 8080
const val SERVER_HOST = "0.0.0.0"
const val OLLAMA_URL = "http://localhost:11434"
const val EMBEDDING_MODEL = "nomic-embed-text"
const val INDEX_FILE = "document_index.json"
const val RERANK_CONFIG_FILE = "rerank_config.json"

fun main() {
    embeddedServer(Netty, port = SERVER_PORT, host = SERVER_HOST) {
        module()
    }.start(wait = true)
}

fun Application.module() {
    // JSON сериализация
    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            isLenient = true
            ignoreUnknownKeys = true
        })
    }

    // CORS для Android клиентов
    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowMethod(HttpMethod.Options)
    }

    // Обработка ошибок
    install(StatusPages) {
        exception<OllamaException> { call, cause ->
            call.respond(
                HttpStatusCode.ServiceUnavailable,
                ErrorResponse(error = "Ollama недоступен: ${cause.message}")
            )
        }
        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Unhandled exception", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse(error = "Внутренняя ошибка сервера: ${cause.message}")
            )
        }
    }

    // Инициализация сервисов
    val embeddingService = EmbeddingService(
        ollamaUrl = OLLAMA_URL,
        model = EMBEDDING_MODEL
    )
    val indexService = IndexService(indexFilePath = INDEX_FILE)
    val searchService = SearchService(indexService, embeddingService)
    val configService = ConfigService(configFilePath = RERANK_CONFIG_FILE)
    val rerankService = RerankService(configService)

    // Маршруты
    routing {
        documentRoutes(indexService, embeddingService, searchService, configService, rerankService)
    }

    environment.log.info("═══════════════════════════════════════════")
    environment.log.info("  RAG Server для Android")
    environment.log.info("  http://$SERVER_HOST:$SERVER_PORT")
    environment.log.info("  Ollama: $OLLAMA_URL | Модель: $EMBEDDING_MODEL")
    environment.log.info("  Индекс: $INDEX_FILE")
    environment.log.info("  Реранкер: $RERANK_CONFIG_FILE")
    environment.log.info("═══════════════════════════════════════════")
}
