package org.example.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// --- Конфигурация реранкера и фильтрации ---

/**
 * Конфигурация обработки результатов поиска.
 * Содержит два независимых этапа:
 * 1. Реранкинг — переупорядочивание результатов (бустинг score)
 * 2. Фильтрация — отсеивание нерелевантных результатов
 *
 * Каждый этап можно включить/выключить независимо.
 * Все параметры могут быть изменены во время работы сервера через API.
 */
@Serializable
data class RerankConfig(
    // === РЕРАНКИНГ (переупорядочивание) ===
    val rerankingEnabled: Boolean = false,

    // Keyword matching — бустинг за совпадение ключевых слов
    val keywordMatchingEnabled: Boolean = false,
    val keywordBoostFactor: Double = 0.1,  // бонус к score за каждое совпадение

    // Code relevance — бустинг для кодовых запросов
    val codeRelevanceEnabled: Boolean = false,
    val codeBoostFactor: Double = 0.15,    // бонус если запрос про код и контент — код

    // === ФИЛЬТРАЦИЯ (отсеивание) ===
    val filteringEnabled: Boolean = false,

    // Фильтр по score
    val minScore: Double = 0.0,            // минимальный порог схожести (0-1)

    // Фильтр по длине текста
    val minTextLength: Int = 0,            // минимальная длина текста чанка
    val maxTextLength: Int = Int.MAX_VALUE, // максимальная длина текста чанка

    // Фильтр по ключевым словам (работает только если keywordMatchingEnabled = true)
    val minKeywordMatches: Int = 0,        // минимум совпадений для прохождения фильтра

    // Лимит результатов
    val maxResults: Int = 10               // максимум результатов после обработки
)

// --- API для управления настройками ---

/**
 * Запрос на обновление конфигурации
 */
@Serializable
data class ConfigUpdateRequest(
    val config: JsonObject
)

/**
 * Ответ с конфигурацией
 */
@Serializable
data class ConfigResponse(
    val success: Boolean,
    val config: RerankConfig,
    val message: String = ""
)
