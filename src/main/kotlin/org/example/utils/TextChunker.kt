package org.example.utils

/**
 * Утилиты для разбивки текста на чанки
 */
object TextChunker {

    const val DEFAULT_CHUNK_SIZE = 500
    const val DEFAULT_CHUNK_OVERLAP = 50

    /**
     * Разбивка текста на предложения
     */
    fun splitIntoSentences(text: String): List<String> {
        val sentences = mutableListOf<String>()
        val pattern = Regex("(?<=[.!?])\\s+|\\n{2,}")
        var lastEnd = 0
        for (match in pattern.findAll(text)) {
            val sentence = text.substring(lastEnd, match.range.first + 1).trim()
            if (sentence.isNotEmpty()) sentences.add(sentence)
            lastEnd = match.range.last + 1
        }
        val tail = text.substring(lastEnd).trim()
        if (tail.isNotEmpty()) sentences.add(tail)
        return sentences
    }

    /**
     * Разбивка текста на чанки с перекрытием
     */
    fun splitIntoChunks(
        text: String,
        chunkSize: Int = DEFAULT_CHUNK_SIZE,
        overlap: Int = DEFAULT_CHUNK_OVERLAP
    ): List<String> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return emptyList()
        if (cleanText.length <= chunkSize) return listOf(cleanText)

        val sentences = splitIntoSentences(cleanText)
        if (sentences.isEmpty()) return listOf(cleanText)

        val chunks = mutableListOf<String>()
        var i = 0
        while (i < sentences.size) {
            val chunkParts = mutableListOf<String>()
            var currentLen = 0
            val startIdx = i

            // Набираем предложения пока влезают в chunkSize
            while (i < sentences.size) {
                val s = sentences[i]
                val addLen = if (chunkParts.isEmpty()) s.length else s.length + 1
                if (chunkParts.isNotEmpty() && currentLen + addLen > chunkSize) break
                chunkParts.add(s)
                currentLen += addLen
                i++
            }

            chunks.add(chunkParts.joinToString(" "))

            // Overlap: возвращаемся на несколько предложений назад
            if (i < sentences.size) {
                var overlapLen = 0
                var back = 0
                for (j in (i - 1) downTo (startIdx + 1)) {
                    overlapLen += sentences[j].length + 1
                    if (overlapLen >= overlap) break
                    back++
                }
                i -= back
            }
        }
        return chunks
    }
}
