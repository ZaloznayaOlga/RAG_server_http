package org.example.services

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.Json
import org.example.models.RerankConfig
import java.io.File

/**
 * Сервис для управления конфигурацией реранкера.
 * Поддерживает runtime-изменения без перезапуска сервера.
 */
class ConfigService(
    private val configFilePath: String = "rerank_config.json"
) {
    private val mutex = Mutex()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true  // важно: сохранять все поля, даже со значениями по умолчанию
    }

    @Volatile
    private var currentConfig: RerankConfig = loadConfig()

    private fun loadConfig(): RerankConfig {
        val file = File(configFilePath)
        if (!file.exists()) return RerankConfig()
        val content = file.readText()
        if (content.isBlank()) return RerankConfig()
        return try {
            json.decodeFromString<RerankConfig>(content)
        } catch (e: Exception) {
            RerankConfig()
        }
    }

    private fun saveConfig() {
        File(configFilePath).writeText(json.encodeToString(currentConfig))
    }

    /**
     * Получить текущую конфигурацию
     */
    fun getConfig(): RerankConfig = currentConfig

    /**
     * Обновить конфигурацию (runtime)
     */
    suspend fun updateConfig(partialConfig: JsonObject): RerankConfig = mutex.withLock {
        // Мержим частичную конфигурацию с текущей:
        // 1. Берём текущую конфигурацию (из памяти/файла)
        // 2. Поверх неё накладываем только те поля, которые пришли в запросе
        val baseJson = json.encodeToJsonElement(currentConfig).jsonObject
        val mergedMap = baseJson.toMutableMap().apply {
            // значения из partialConfig перекрывают значения из baseJson
            for ((key, value) in partialConfig) {
                this[key] = value
            }
        }

        val mergedConfig = json.decodeFromJsonElement<RerankConfig>(JsonObject(mergedMap))

        currentConfig = mergedConfig
        saveConfig()
        currentConfig
    }

    /**
     * Сбросить к настройкам по умолчанию
     */
    suspend fun resetConfig(): RerankConfig = mutex.withLock {
        currentConfig = RerankConfig()
        saveConfig()
        currentConfig
    }
}
