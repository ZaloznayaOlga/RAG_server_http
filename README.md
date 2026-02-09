# RAG Server HTTP

HTTP-сервер для семантического поиска по документам с использованием локальных эмбеддингов через Ollama. Предназначен для Android-клиентов и других приложений.

## Описание

REST API сервер на Kotlin/Ktor, реализующий RAG (Retrieval-Augmented Generation) пайплайн:
- Приём документов через HTTP API
- Разбивка текста на чанки с перекрытием
- Генерация векторных эмбеддингов через Ollama
- Семантический поиск по косинусному сходству

### Основные возможности

- **REST API** для управления документами и поиска
- **Поддержка форматов**: plain text, XML, HTML (с извлечением текста)
- **Интеллектуальный чанкинг**: разбивка с учётом границ предложений (500 символов, 50 overlap)
- **Локальные эмбеддинги**: модель `nomic-embed-text` через Ollama
- **Реранкинг результатов**: бустинг по ключевым словам и релевантности кода
- **Фильтрация результатов**: по score, длине текста, количеству совпадений
- **Runtime-конфигурация**: изменение параметров обработки без перезапуска
- **Персистентность**: JSON-индекс для хранения эмбеддингов
- **CORS**: поддержка кросс-доменных запросов

## Требования

- **Java 21+**
- **Ollama** с установленной моделью `nomic-embed-text`
  ```bash
  ollama pull nomic-embed-text
  ```

## Установка и запуск

```bash
# Клонировать репозиторий
git clone https://github.com/ZaloznayaOlga/RAG_server_http.git
cd RAG_server_http

# Запустить сервер (порт 8080)
./gradlew run

# Или собрать дистрибутив
./gradlew installDist
./build/install/AIDocumentEmbedding/bin/AIDocumentEmbedding.bat
```

Сервер запустится на `http://0.0.0.0:8080`

## API Endpoints

### Документы

| Метод | Endpoint | Описание |
|-------|----------|----------|
| POST | `/api/documents` | Добавить документ |
| GET | `/api/documents` | Список документов |
| DELETE | `/api/documents/{name}` | Удалить документ |
| DELETE | `/api/documents` | Очистить индекс |
| POST | `/api/search` | Семантический поиск (с реранкингом/фильтрацией) |
| GET | `/api/health` | Статус сервера |

### Конфигурация реранкера

| Метод | Endpoint | Описание |
|-------|----------|----------|
| GET | `/api/config/rerank` | Получить текущие настройки |
| PUT | `/api/config/rerank` | Обновить настройки |
| POST | `/api/config/rerank/reset` | Сброс к значениям по умолчанию |

## Примеры использования

### Добавить документ

```bash
curl -X POST http://localhost:8080/api/documents \
  -H "Content-Type: application/json" \
  -d '{
    "name": "example.txt",
    "content": "Текст документа для индексации...",
    "format": "text"
  }'
```

Ответ:
```json
{
  "success": true,
  "message": "Документ 'example.txt' успешно добавлен",
  "chunksCount": 3
}
```

### Поиск

```bash
curl -X POST http://localhost:8080/api/search \
  -H "Content-Type: application/json" \
  -d '{
    "query": "как настроить базу данных",
    "topK": 5
  }'
```

Ответ:
```json
{
  "query": "как настроить базу данных",
  "results": [
    {
      "documentName": "example.txt",
      "chunkIndex": 2,
      "text": "Для настройки базы данных необходимо...",
      "score": 0.8523
    }
  ]
}
```

### Список документов

```bash
curl http://localhost:8080/api/documents
```

### Проверка здоровья

```bash
curl http://localhost:8080/api/health
```

### Настройка реранкера

Получить текущие настройки:
```bash
curl http://localhost:8080/api/config/rerank
```

Включить реранкинг с бустингом по ключевым словам:
```bash
curl -X PUT http://localhost:8080/api/config/rerank \
  -H "Content-Type: application/json" \
  -d '{
    "config": {
      "rerankingEnabled": true,
      "keywordMatchingEnabled": true,
      "keywordBoostFactor": 0.1
    }
  }'
```

Включить фильтрацию по минимальному score:
```bash
curl -X PUT http://localhost:8080/api/config/rerank \
  -H "Content-Type: application/json" \
  -d '{
    "config": {
      "filteringEnabled": true,
      "minScore": 0.5,
      "maxResults": 5
    }
  }'
```

Сбросить настройки:
```bash
curl -X POST http://localhost:8080/api/config/rerank/reset
```

## Реранкинг и фильтрация

Сервер поддерживает два независимых этапа постобработки результатов поиска:

### Реранкинг (переупорядочивание)

Переупорядочивает результаты на основе дополнительных факторов:

| Параметр | По умолчанию | Описание |
|----------|--------------|----------|
| `rerankingEnabled` | false | Включить реранкинг |
| `keywordMatchingEnabled` | false | Бустинг за совпадение ключевых слов |
| `keywordBoostFactor` | 0.1 | Бонус к score за каждое совпадение |
| `codeRelevanceEnabled` | false | Бустинг для запросов про код |
| `codeBoostFactor` | 0.15 | Бонус если запрос про код и контент — код |

При включенном реранкинге в ответе появляются дополнительные поля:
- `adjustedScore` — скорректированный score после бустинга
- `keywordMatches` — количество совпавших ключевых слов
- `isCodeRelevant` — является ли контент кодом

### Фильтрация (отсеивание)

Отфильтровывает нерелевантные результаты:

| Параметр | По умолчанию | Описание |
|----------|--------------|----------|
| `filteringEnabled` | false | Включить фильтрацию |
| `minScore` | 0.0 | Минимальный порог схожести (0-1) |
| `minTextLength` | 0 | Минимальная длина текста чанка |
| `maxTextLength` | MAX_INT | Максимальная длина текста чанка |
| `minKeywordMatches` | 0 | Минимум совпадений ключевых слов |
| `maxResults` | 10 | Лимит результатов после обработки |

При включенной фильтрации в ответе поиска появляются:
- `totalCandidates` — общее число кандидатов до фильтрации
- `filteredCount` — сколько результатов отфильтровано

## Архитектура

```
┌─────────────┐     ┌──────────────┐     ┌─────────────┐
│   Client    │────▶│  Ktor HTTP   │────▶│   Routes    │
│  (Android)  │     │   Server     │     │             │
└─────────────┘     └──────────────┘     └──────┬──────┘
                                                │
                    ┌───────────────────────────┼───────────────────────────┐
                    │                           ▼                           │
              ┌─────┴─────┐           ┌─────────────────┐           ┌───────┴───────┐
              │  Index    │◀─────────▶│     Search      │──────────▶│   Embedding   │
              │  Service  │           │     Service     │           │    Service    │
              └─────┬─────┘           └─────────────────┘           └───────┬───────┘
                    │                                                       │
                    ▼                                                       ▼
           ┌────────────────┐                                      ┌────────────────┐
           │ document_index │                                      │  Ollama API    │
           │     .json      │                                      │  (embeddings)  │
           └────────────────┘                                      └────────────────┘
```

**Сервисы:**
- `EmbeddingService` — генерация эмбеддингов через Ollama API
- `IndexService` — CRUD операции с индексом, потокобезопасность через Mutex
- `SearchService` — поиск по косинусному сходству
- `ConfigService` — runtime-управление конфигурацией реранкера
- `RerankService` — реранкинг и фильтрация результатов поиска

**Утилиты:**
- `TextChunker` — разбивка текста на чанки с учётом границ предложений
- `TextExtractor` — извлечение текста из XML/HTML

## Конфигурация

Параметры в `Application.kt`:

| Параметр | Значение | Описание |
|----------|----------|----------|
| `SERVER_PORT` | 8080 | Порт сервера |
| `SERVER_HOST` | 0.0.0.0 | Хост (все интерфейсы) |
| `OLLAMA_URL` | http://localhost:11434 | Адрес Ollama API |
| `EMBEDDING_MODEL` | nomic-embed-text | Модель эмбеддингов |
| `INDEX_FILE` | document_index.json | Файл индекса |
| `RERANK_CONFIG_FILE` | rerank_config.json | Файл конфигурации реранкера |

Параметры чанкинга в `TextChunker.kt`:

| Параметр | Значение | Описание |
|----------|----------|----------|
| `DEFAULT_CHUNK_SIZE` | 500 | Размер чанка (символы) |
| `DEFAULT_CHUNK_OVERLAP` | 50 | Перекрытие между чанками |

## Структура проекта

```
RAG_server_http/
├── src/main/kotlin/org/example/
│   ├── Application.kt           # Точка входа, конфигурация Ktor
│   ├── routes/
│   │   └── DocumentRoutes.kt    # API endpoints
│   ├── services/
│   │   ├── EmbeddingService.kt  # Работа с Ollama
│   │   ├── IndexService.kt      # Управление индексом
│   │   ├── SearchService.kt     # Логика поиска
│   │   ├── ConfigService.kt     # Управление конфигурацией
│   │   └── RerankService.kt     # Реранкинг и фильтрация
│   ├── models/
│   │   ├── Domain.kt            # DocumentChunk, DocumentIndex
│   │   ├── ApiModels.kt         # Request/Response DTO
│   │   └── RerankModels.kt      # Модели реранкера
│   └── utils/
│       ├── TextChunker.kt       # Разбивка на чанки
│       └── TextExtractor.kt     # Извлечение текста
├── build.gradle.kts
└── README.md
```

## Технологии

- **Kotlin 2.2.20**
- **Ktor 3.0.3** — HTTP сервер и клиент
- **kotlinx-serialization-json** — сериализация
- **Ollama** — локальные эмбеддинги