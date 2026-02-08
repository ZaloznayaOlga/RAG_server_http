package org.example.utils

import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Утилиты для извлечения текста из различных форматов
 */
object TextExtractor {

    /**
     * Извлечение текста из XML
     */
    fun extractFromXml(xmlContent: String): String {
        val factory = DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(ByteArrayInputStream(xmlContent.toByteArray(Charsets.UTF_8)))
        val sb = StringBuilder()
        extractText(doc.documentElement, sb)
        return sb.toString().replace(Regex("\\s{2,}"), " ").trim()
    }

    private fun extractText(node: Node, sb: StringBuilder) {
        if (node.nodeType == Node.TEXT_NODE) {
            val text = node.textContent.trim()
            if (text.isNotEmpty()) {
                sb.append(text).append(" ")
            }
            return
        }
        var child = node.firstChild
        while (child != null) {
            extractText(child, sb)
            child = child.nextSibling
        }
    }

    /**
     * Извлечение текста из HTML
     */
    fun extractFromHtml(html: String): String {
        var text = html
        // Удаляем script и style блоки целиком
        text = text.replace(Regex("(?i)<script[^>]*>[\\s\\S]*?</script>"), " ")
        text = text.replace(Regex("(?i)<style[^>]*>[\\s\\S]*?</style>"), " ")
        // Блочные теги заменяем на перенос строки
        text = text.replace(Regex("(?i)<(?:br|p|div|h[1-6]|li|tr|blockquote|section|article|header|footer)[^>]*/?>"), "\n")
        // Удаляем все оставшиеся теги
        text = text.replace(Regex("<[^>]+>"), " ")
        // Декодируем основные HTML-сущности
        text = text.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'").replace("&nbsp;", " ")
        // Декодируем числовые сущности
        text = text.replace(Regex("&#(\\d+);")) { String(charArrayOf(it.groupValues[1].toInt().toChar())) }
        text = text.replace(Regex("&#x([0-9a-fA-F]+);")) { String(charArrayOf(it.groupValues[1].toInt(16).toChar())) }
        // Нормализуем пробелы
        text = text.replace(Regex("[^\\S\\n]+"), " ")
        text = text.replace(Regex("\\n{3,}"), "\n\n")
        return text.trim()
    }

    /**
     * Извлечение текста в зависимости от формата
     */
    fun extract(content: String, format: String): String {
        return when (format.lowercase()) {
            "xml" -> extractFromXml(content)
            "html", "htm" -> extractFromHtml(content)
            else -> content
        }
    }
}
