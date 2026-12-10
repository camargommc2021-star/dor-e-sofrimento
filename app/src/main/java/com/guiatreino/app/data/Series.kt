package com.guiatreino.app.data

/**
 * Séries de um exercício na ficha, guardadas como texto:
 * "3 × 15" (todas iguais), "3 × 15/12/10" (reps por série) ou "5 min" (por tempo).
 */
data class Series(val reps: List<String>) {
    val count: Int get() = reps.size

    /** Texto salvo na ficha. */
    fun format(): String {
        if (reps.isEmpty()) return ""
        val clean = reps.map { it.trim().ifBlank { "?" } }
        return if (clean.distinct().size == 1) "${clean.size} × ${clean.first()}" else "${clean.size} × ${clean.joinToString("/")}"
    }

    companion object {
        private val pattern = Regex("""^\s*(\d{1,2})\s*[x×X]\s*(.+?)\s*$""")

        fun isTimed(text: String): Boolean = Regex("""\d+\s*(min|seg|s)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) &&
            !pattern.matches(text)

        /** Lê o texto da ficha. Retorna null se for por tempo ou não der para entender. */
        fun parse(text: String): Series? {
            if (isTimed(text)) return null
            val m = pattern.find(text) ?: return null
            val count = m.groupValues[1].toIntOrNull()?.coerceIn(1, 10) ?: return null
            val parts = m.groupValues[2].split('/', '·', ',').map { it.trim() }.filter { it.isNotEmpty() }
            val reps = when {
                parts.size == count -> parts
                parts.size == 1 -> List(count) { parts[0] }
                parts.size > count -> parts.take(count)
                else -> parts + List(count - parts.size) { parts.last() }
            }
            return Series(reps)
        }

        /** Monta a partir de séries e um texto de reps ("15" ou "15/12/10"). */
        fun of(sets: Int, repsText: String): Series {
            val parts = repsText.split('/', '·', ',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("10") }
            val n = sets.coerceIn(1, 10)
            val reps = when {
                parts.size == 1 -> List(n) { parts[0] }
                parts.size >= n -> parts.take(n)
                else -> parts + List(n - parts.size) { parts.last() }
            }
            return Series(reps)
        }
    }
}
