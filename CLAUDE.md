# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run Commands

```bash
# Build the project
./gradlew build

# Run the server (starts on port 8080)
./gradlew run

# Run tests (JUnit 5)
./gradlew test

# Create distributable
./gradlew installDist
# Run: ./build/install/AIDocumentEmbedding/bin/AIDocumentEmbedding.bat
```

## Prerequisites

- **Java 21+** (configured via `jvmToolchain(21)`)
- **Ollama** running locally at `http://localhost:11434` with the `nomic-embed-text` model pulled

## Architecture

RAG HTTP server на Ktor для семантического поиска по документам. Предназначен для Android-клиентов.

**Слои:**
```
routes/ → services/ → models/
   ↓         ↓
utils/   Ollama API
```

**Сервисы:**
- `EmbeddingService` — генерация эмбеддингов через Ktor HTTP Client → Ollama `/api/embeddings`
- `IndexService` — CRUD операции над `document_index.json`, потокобезопасность через `Mutex`
- `SearchService` — поиск по косинусному сходству между эмбеддингами

**Утилиты:**
- `TextChunker` — разбивка текста на чанки (500 символов, 50 overlap) с учётом границ предложений
- `TextExtractor` — извлечение текста из XML/HTML

## API Endpoints

| Method | Endpoint | Описание |
|--------|----------|----------|
| POST | `/api/documents` | Добавить документ (name, content, format) |
| GET | `/api/documents` | Список документов |
| DELETE | `/api/documents/{name}` | Удалить документ |
| DELETE | `/api/documents` | Очистить индекс |
| POST | `/api/search` | Поиск (query, topK) |
| GET | `/api/health` | Статус сервера и Ollama |

## Configuration

Константы в `Application.kt`:
- `SERVER_PORT` = 8080
- `SERVER_HOST` = "0.0.0.0"
- `OLLAMA_URL` = "http://localhost:11434"
- `EMBEDDING_MODEL` = "nomic-embed-text"
- `INDEX_FILE` = "document_index.json"

Параметры чанкинга в `TextChunker.kt`:
- `DEFAULT_CHUNK_SIZE` = 500
- `DEFAULT_CHUNK_OVERLAP` = 50

## Key Files

- `src/main/kotlin/org/example/Application.kt` — точка входа, конфигурация Ktor
- `src/main/kotlin/org/example/routes/DocumentRoutes.kt` — все API endpoints
- `src/main/kotlin/org/example/services/` — бизнес-логика
- `src/main/kotlin/org/example/models/` — data classes для API и домена
- `document_index.json` — персистентный индекс эмбеддингов (gitignored)

## Language

Интерфейс API и комментарии на русском языке.