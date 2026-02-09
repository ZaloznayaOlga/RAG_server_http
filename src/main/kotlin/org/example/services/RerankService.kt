package org.example.services

import org.example.models.RerankConfig
import org.example.models.SearchResultItem

/**
 * Сервис для обработки результатов поиска.
 * Содержит два независимых этапа:
 * 1. Реранкинг — переупорядочивание (бустинг score)
 * 2. Фильтрация — отсеивание нерелевантных результатов
 */
class RerankService(
    private val configService: ConfigService
) {
    // Паттерны для определения "вопроса про код"
    private val codeQueryPatterns = listOf(
        Regex("(?i)(код|code|функци|function|метод|method|класс|class|implement)"),
        Regex("(?i)(как (написать|сделать|реализовать))"),
        Regex("(?i)(пример|example|snippet|синтаксис|syntax)")
    )

    // Паттерны для определения "кодового" контента
    private val codeContentPatterns = listOf(
        Regex("(fun |class |interface |val |var |const |def |function )"),
        Regex("\\{[^}]*\\}"),  // блоки кода
        Regex("\\([^)]*\\)\\s*[:{]"),  // сигнатуры функций
        Regex("import\\s+[\\w.]+"),
        Regex("(if|for|while|when|switch)\\s*\\(")
    )

    // Стоп-слова для русского и английского
    private val stopWords = setOf(
        "и", "в", "на", "с", "по", "для", "как", "что", "это", "от", "к", "из",
        "а", "о", "не", "но", "да", "же", "ли", "бы", "то", "все", "так",
        "the", "a", "an", "is", "are", "was", "were", "be", "been", "being",
        "have", "has", "had", "do", "does", "did", "will", "would", "could",
        "should", "may", "might", "must", "shall", "can", "to", "of", "in",
        "for", "on", "with", "at", "by", "from", "or", "and", "but", "if",
        "this", "that", "these", "those", "it", "its", "he", "she", "they"
    )

    // Внутренний класс для обработки
    private data class ScoredItem(
        val item: SearchResultItem,
        val adjustedScore: Double,
        val keywordMatches: Int,
        val isCodeRelevant: Boolean
    )

    /**
     * Проверяет, нужна ли обработка (реранкинг или фильтрация)
     */
    fun isProcessingEnabled(): Boolean {
        val config = configService.getConfig()
        return config.rerankingEnabled || config.filteringEnabled
    }

    /**
     * Обработка результатов поиска.
     * Применяет реранкинг и/или фильтрацию в зависимости от конфигурации.
     */
    fun process(
        query: String,
        results: List<SearchResultItem>
    ): List<SearchResultItem> {
        val config = configService.getConfig()

        // Если ничего не включено — возвращаем как есть (с лимитом)
        if (!config.rerankingEnabled && !config.filteringEnabled) {
            return results.take(config.maxResults)
        }

        val queryKeywords = extractKeywords(query)
        val isCodeQuery = isCodeRelatedQuery(query)

        // Этап 1: Обогащение данными (всегда нужно для метаданных)
        var scored = results.map { item ->
            enrichItem(item, queryKeywords, isCodeQuery, config)
        }

        // Этап 2: Реранкинг (переупорядочивание)
        if (config.rerankingEnabled) {
            scored = scored.sortedByDescending { it.adjustedScore }
        }

        // Этап 3: Фильтрация (отсеивание)
        if (config.filteringEnabled) {
            scored = scored.filter { passesFilters(it, config) }
        }

        // Лимит и конвертация в результат
        return scored
            .take(config.maxResults)
            .map { toResultItem(it, config) }
    }

    /**
     * Обогащение результата метаданными и расчёт adjustedScore
     */
    private fun enrichItem(
        item: SearchResultItem,
        queryKeywords: List<String>,
        isCodeQuery: Boolean,
        config: RerankConfig
    ): ScoredItem {
        var adjustedScore = item.score

        // Подсчет совпадений ключевых слов
        val keywordMatches = if (config.keywordMatchingEnabled) {
            countKeywordMatches(item.text, queryKeywords)
        } else 0

        // Бустинг за ключевые слова (только если реранкинг включен)
        if (config.rerankingEnabled && config.keywordMatchingEnabled && keywordMatches > 0) {
            adjustedScore += keywordMatches * config.keywordBoostFactor
        }

        // Проверка релевантности кода
        val isCodeRelevant = isCodeContent(item.text)

        // Бустинг для кода (только если реранкинг включен)
        if (config.rerankingEnabled && config.codeRelevanceEnabled && isCodeQuery && isCodeRelevant) {
            adjustedScore += config.codeBoostFactor
        }

        // Нормализация score (не больше 1.0)
        adjustedScore = adjustedScore.coerceAtMost(1.0)

        return ScoredItem(
            item = item,
            adjustedScore = adjustedScore,
            keywordMatches = keywordMatches,
            isCodeRelevant = isCodeRelevant
        )
    }

    /**
     * Проверка прохождения фильтров
     */
    private fun passesFilters(
        scored: ScoredItem,
        config: RerankConfig
    ): Boolean {
        // Фильтр по минимальному score (используем adjustedScore)
        if (scored.adjustedScore < config.minScore) return false

        // Фильтр по длине текста
        val textLength = scored.item.text.length
        if (textLength < config.minTextLength) return false
        if (textLength > config.maxTextLength) return false

        // Фильтр по минимальному количеству ключевых слов
        if (config.keywordMatchingEnabled &&
            scored.keywordMatches < config.minKeywordMatches) return false

        return true
    }

    /**
     * Конвертация в результат с метаданными
     */
    private fun toResultItem(scored: ScoredItem, config: RerankConfig): SearchResultItem {
        // Если реранкинг включен — добавляем метаданные
        return if (config.rerankingEnabled) {
            SearchResultItem(
                documentName = scored.item.documentName,
                chunkIndex = scored.item.chunkIndex,
                text = scored.item.text,
                score = scored.item.score,
                adjustedScore = scored.adjustedScore,
                keywordMatches = if (config.keywordMatchingEnabled) scored.keywordMatches else null,
                isCodeRelevant = if (config.codeRelevanceEnabled) scored.isCodeRelevant else null
            )
        } else {
            // Только фильтрация — без метаданных реранкинга
            scored.item
        }
    }

    /**
     * Извлечение ключевых слов из запроса
     */
    private fun extractKeywords(query: String): List<String> {
        return query
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 2 && it !in stopWords }
            .distinct()
    }

    /**
     * Подсчет совпадений ключевых слов в тексте
     */
    private fun countKeywordMatches(text: String, keywords: List<String>): Int {
        val lowerText = text.lowercase()
        return keywords.count { keyword ->
            lowerText.contains(keyword)
        }
    }

    /**
     * Определение: запрос про код?
     */
    private fun isCodeRelatedQuery(query: String): Boolean {
        return codeQueryPatterns.any { it.containsMatchIn(query) }
    }

    /**
     * Определение: контент содержит код?
     */
    private fun isCodeContent(text: String): Boolean {
        return codeContentPatterns.any { it.containsMatchIn(text) }
    }
}
