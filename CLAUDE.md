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
- `ConfigService` — runtime-управление конфигурацией реранкера (`rerank_config.json`)
- `RerankService` — реранкинг и фильтрация результатов поиска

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
| POST | `/api/search` | Поиск (query, topK) — обработка по глобальной конфигурации |
| GET | `/api/config/rerank` | Получить настройки реранкера |
| PUT | `/api/config/rerank` | Обновить настройки реранкера |
| POST | `/api/config/rerank/reset` | Сброс настроек к умолчаниям |
| GET | `/api/health` | Статус сервера и Ollama |

## Configuration

Константы в `Application.kt`:
- `SERVER_PORT` = 8080
- `SERVER_HOST` = "0.0.0.0"
- `OLLAMA_URL` = "http://localhost:11434"
- `EMBEDDING_MODEL` = "nomic-embed-text"
- `INDEX_FILE` = "document_index.json"
- `RERANK_CONFIG_FILE` = "rerank_config.json"

Параметры чанкинга в `TextChunker.kt`:
- `DEFAULT_CHUNK_SIZE` = 500
- `DEFAULT_CHUNK_OVERLAP` = 50

Параметры обработки результатов (runtime, через `/api/config/rerank`):

**Реранкинг (переупорядочивание):**
- `rerankingEnabled` — вкл/выкл реранкинг (default: false)
- `keywordMatchingEnabled` — бустинг за ключевые слова (default: false)
- `keywordBoostFactor` — бонус за совпадение (default: 0.1)
- `codeRelevanceEnabled` — бустинг для кода (default: false)
- `codeBoostFactor` — бонус за код (default: 0.15)

**Фильтрация (отсеивание):**
- `filteringEnabled` — вкл/выкл фильтрацию (default: false)
- `minScore` — минимальный порог схожести 0-1 (default: 0.0)
- `minTextLength` / `maxTextLength` — по длине текста
- `minKeywordMatches` — минимум совпадений ключевых слов
- `maxResults` — лимит результатов (default: 10)

## Key Files

- `src/main/kotlin/org/example/Application.kt` — точка входа, конфигурация Ktor
- `src/main/kotlin/org/example/routes/DocumentRoutes.kt` — все API endpoints
- `src/main/kotlin/org/example/services/` — бизнес-логика
- `src/main/kotlin/org/example/models/` — data classes для API и домена
- `document_index.json` — персистентный индекс эмбеддингов (gitignored)
- `rerank_config.json` — конфигурация реранкера (gitignored, runtime-editable)

## Language

Интерфейс API и комментарии на русском языке.