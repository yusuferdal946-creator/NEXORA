package dev.zeka.core.llm

/**
 * Öz eleştiri modülü. Üretilen bir yanıtı kural tabanlı ölçütlerle
 * eleştirel biçimde değerlendirir ve iyileştirme önerileri üretir.
 */
object Critique {

    data class Assessment(
        val score: Int, // 0-100
        val issues: List<String>,
    )

    fun assess(text: String): Assessment {
        val issues = mutableListOf<String>()
        var score = 100

        if (text.isBlank()) {
            issues.add("Yanıt boş.")
            score -= 40
        }

        if (text.length < 20) {
            issues.add("Yanıt çok kısa; daha ayrıntılı olabilir.")
            score -= 15
        }

        if (text.length > 2000) {
            issues.add("Yanıt çok uzun; özetlenebilir.")
            score -= 10
        }

        if (!text.endsWith(".") && !text.endsWith("?") && !text.endsWith("!") && !text.endsWith("…")) {
            issues.add("Yanıt noktalama işaretiyle bitmiyor.")
            score -= 5
        }

        val repeated = Regex("(\\b\\w+\\b)\\s+\\1").containsMatchIn(text)
        if (repeated) {
            issues.add("Tekrarlayan sözcükler var.")
            score -= 10
        }

        return Assessment(score.coerceIn(0, 100), issues)
    }
}
