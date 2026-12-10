package com.guiatreino.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.Normalizer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// ===================== Leitura do texto (no próprio celular, sem internet) =====================

object TextReader {
    private const val MAX_PDF_PAGES = 10

    /** Lê o texto de uma foto. Retorna as linhas na ordem de leitura. */
    suspend fun readImage(context: Context, uri: Uri): List<String> {
        val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
        return recognize(image)
    }

    /** Lê o texto de um PDF, página por página. */
    suspend fun readPdf(context: Context, uri: Uri): List<String> {
        val bitmaps = withContext(Dispatchers.IO) { renderPdf(context, uri) }
        val lines = mutableListOf<String>()
        bitmaps.forEach { bmp ->
            lines += recognize(InputImage.fromBitmap(bmp, 0))
            bmp.recycle()
        }
        return lines
    }

    private fun renderPdf(context: Context, uri: Uri): List<Bitmap> {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: error("Não foi possível abrir o PDF")
        val result = mutableListOf<Bitmap>()
        val renderer = PdfRenderer(pfd) // fecha o pfd junto
        try {
            for (i in 0 until min(renderer.pageCount, MAX_PDF_PAGES)) {
                val page = renderer.openPage(i)
                try {
                    // Resolução maior que a da página para o texto ficar nítido
                    val scale = (2000f / max(page.width, page.height)).coerceIn(1.5f, 3f)
                    val w = (page.width * scale).toInt()
                    val h = (page.height * scale).toInt()
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    result += bmp
                } finally {
                    page.close()
                }
            }
        } finally {
            renderer.close()
        }
        return result
    }

    private suspend fun recognize(image: InputImage): List<String> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = recognizer.process(image).await()
            return toRows(text)
        } finally {
            recognizer.close()
        }
    }

    /**
     * Junta pedaços de texto que estão na mesma altura (ex.: colunas de uma tabela
     * "Supino | 4x10 | 60kg") numa única linha, de cima para baixo.
     */
    private fun toRows(text: Text): List<String> {
        data class Piece(val text: String, val top: Int, val bottom: Int, val left: Int) {
            val centerY get() = (top + bottom) / 2
            val height get() = bottom - top
        }
        val pieces = text.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                Piece(line.text, box.top, box.bottom, box.left)
            }
        }.sortedBy { it.centerY }

        val rows = mutableListOf<MutableList<Piece>>()
        for (p in pieces) {
            val row = rows.lastOrNull()
            val ref = row?.first()
            if (row != null && ref != null && abs(p.centerY - ref.centerY) < max(ref.height, p.height) * 0.55) {
                row += p
            } else {
                rows += mutableListOf(p)
            }
        }
        return rows.map { row -> row.sortedBy { it.left }.joinToString("  ") { it.text } }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}

// ===================== Interpretação da ficha =====================

data class ParsedExercise(
    val name: String,
    val sets: Int?,
    val reps: String?,
    val weight: Double?,
    val restSeconds: Int?,
)

data class ParsedRoutine(val name: String, val exercises: List<ParsedExercise>)

object WorkoutParser {

    private val setsReps = Regex(
        """(\d{1,2})\s*(?:x|×|\*|séries?\s+de|series?\s+de|sets?\s+de)\s*(\d{1,3}(?:\s*(?:-|a|/|~|–)\s*\d{1,3})*|falha|máx|max)""",
        RegexOption.IGNORE_CASE,
    )
    private val setsOnly = Regex("""(\d{1,2})\s*(?:séries|series|sets)\b""", RegexOption.IGNORE_CASE)
    private val repsOnly = Regex("""(\d{1,3}(?:\s*(?:-|a|/)\s*\d{1,3})?)\s*(?:reps?|repetições|repeticoes|rep)\b""", RegexOption.IGNORE_CASE)
    private val weightRe = Regex("""(\d{1,3}(?:[.,]\d{1,2})?)\s*(?:kg|quilos?)\b""", RegexOption.IGNORE_CASE)
    private val restSec = Regex("""(\d{1,3})\s*(?:s|seg|segundos|")(?![a-z])""", RegexOption.IGNORE_CASE)
    private val restMin = Regex("""(\d{1,2}(?:[.,]\d)?)\s*(?:min|minutos?|')(?![a-z])""", RegexOption.IGNORE_CASE)

    private val header = Regex(
        """^\s*(?:(?:treino|ficha|dia|day|workout|rotina)\s*[a-z0-9]{0,3}\b.*|[a-e]\s*[-–:).]\s*.{0,40}|(?:segunda|terça|terca|quarta|quinta|sexta|sábado|sabado|domingo)(?:-feira)?\b.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val uiNoise = setOf(
        "iniciar treino", "começar treino", "comecar treino", "treinos", "meus treinos", "voltar",
        "resumo", "histórico", "historico", "meus resultados", "finalizar", "salvar",
    )
    private val noiseKeys = listOf(
        "nome", "aluno", "aluna", "professor", "instrutor", "personal", "data", "academia", "objetivo",
        "observa", "obs", "telefone", "validade", "início", "inicio", "frequência", "frequencia", "cref", "assinatura",
    )
    private val columnWords = Regex(
        """\b(exerc[ií]cios?|s[ée]ries?|repeti[cç][oõ]es|reps?|carga|peso|descanso|intervalo|obs\.?)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(lines: List<String>): List<ParsedRoutine> {
        val routines = mutableListOf<Pair<String, MutableList<ParsedExercise>>>()
        fun current(): MutableList<ParsedExercise> {
            if (routines.isEmpty()) routines += "Treino importado" to mutableListOf()
            return routines.last().second
        }

        for (raw in lines) {
            val line = raw.replace('\t', ' ').replace(Regex("\\s+"), " ").trim()
            if (line.length < 2) continue
            if (isNoise(line)) continue

            val hasNumbers = setsReps.containsMatchIn(line) || weightRe.containsMatchIn(line)
            if (!hasNumbers && header.matches(line) && line.length <= 50) {
                routines += cleanHeader(line) to mutableListOf()
                continue
            }

            val list = current()
            // Nome que quebrou em duas linhas ("Panturrilha sentado" + "aparelho")
            val prevEx = list.lastOrNull()
            if (!hasNumbers && prevEx != null && line.first().isLowerCase() &&
                prevEx.sets == null && prevEx.reps == null && line.split(' ').size <= 3
            ) {
                list[list.lastIndex] = prevEx.copy(name = "${prevEx.name} $line")
                continue
            }

            val parsed = parseExerciseLine(line) ?: continue
            // Linha só com números: completa o exercício anterior (tabelas quebradas)
            if (parsed.name.isBlank()) {
                val prev = list.lastOrNull()
                if (prev != null) {
                    list[list.lastIndex] = prev.copy(
                        sets = prev.sets ?: parsed.sets,
                        reps = prev.reps ?: parsed.reps,
                        weight = prev.weight ?: parsed.weight,
                        restSeconds = prev.restSeconds ?: parsed.restSeconds,
                    )
                }
                continue
            }
            list += parsed
        }
        return routines
            .map { (name, list) -> ParsedRoutine(name, list.filter { it.name.length >= 3 }) }
            .filter { it.exercises.isNotEmpty() }
    }

    private fun isNoise(line: String): Boolean {
        val lower = line.lowercase()
        if (lower.trim() in uiNoise) return true
        if (noiseKeys.any { lower.startsWith(it) && (lower.contains(':') || lower.length < 25) }) return true
        // Cabeçalho de tabela: "Exercício  Séries  Reps  Carga"
        val stripped = columnWords.replace(lower, "").replace(Regex("[^a-zà-ú]"), "")
        if (columnWords.containsMatchIn(lower) && stripped.length <= 3) return true
        // Só números/datas/símbolos
        if (!lower.any { it.isLetter() }) return !setsReps.containsMatchIn(lower)
        return false
    }

    private fun cleanHeader(line: String): String {
        val t = line.trim().trimEnd(':', '-', '–', '.').trim()
        // "A - Peito e tríceps" → "Treino A – Peito e tríceps"
        val single = Regex("""^([a-eA-E])\s*[-–:).]\s*(.*)$""").find(t)
        if (single != null) {
            val rest = single.groupValues[2].trim()
            return "Treino ${single.groupValues[1].uppercase()}" + if (rest.isNotBlank()) " – $rest" else ""
        }
        // "TREINO A - PEITO" → "Treino A - Peito"
        if (t == t.uppercase()) {
            return t.lowercase().split(' ').joinToString(" ") { w ->
                if (w.length == 1 || w in setOf("e", "de", "da", "do")) {
                    if (w.length == 1 && w[0].isLetter() && w != "e") w.uppercase() else w
                } else {
                    w.replaceFirstChar { it.uppercase() }
                }
            }
        }
        return t.replaceFirstChar { it.uppercase() }
    }

    private fun parseExerciseLine(line: String): ParsedExercise? {
        var rest = line
        var sets: Int? = null
        var reps: String? = null
        var weight: Double? = null
        var restSeconds: Int? = null

        setsReps.find(rest)?.let { m ->
            sets = m.groupValues[1].toIntOrNull()
            reps = normalizeReps(m.groupValues[2])
            rest = rest.removeRange(m.range)
        }
        if (sets == null) setsOnly.find(rest)?.let { m ->
            sets = m.groupValues[1].toIntOrNull()
            rest = rest.removeRange(m.range)
        }
        if (reps == null) repsOnly.find(rest)?.let { m ->
            reps = normalizeReps(m.groupValues[1])
            rest = rest.removeRange(m.range)
        }
        weightRe.find(rest)?.let { m ->
            weight = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            rest = rest.removeRange(m.range)
        }
        // Tempo só vira descanso se a linha tiver séries ou a palavra descanso/intervalo;
        // senão faz parte do nome ("Esteira 5 min", "Prancha 30s").
        val restContext = sets != null || reps != null ||
            Regex("(?i)desc|interv|pausa").containsMatchIn(rest)
        if (restContext) {
            restMin.find(rest)?.let { m ->
                restSeconds = m.groupValues[1].replace(',', '.').toDoubleOrNull()?.let { (it * 60).toInt() }
                rest = rest.removeRange(m.range)
            }
            if (restSeconds == null) restSec.find(rest)?.let { m ->
                restSeconds = m.groupValues[1].toIntOrNull()
                rest = rest.removeRange(m.range)
            }
        }

        val name = cleanName(rest)
        val anyNumber = sets != null || reps != null || weight != null || restSeconds != null
        if (name.isBlank() && !anyNumber) return null
        // Texto solto sem números e sem cara de exercício (frases longas) é ignorado
        if (!anyNumber && (name.split(' ').size > 7 || name.length > 50)) return null
        return ParsedExercise(name, sets?.coerceIn(1, 20), reps, weight, restSeconds?.coerceIn(0, 600))
    }

    private fun normalizeReps(text: String): String {
        val t = text.lowercase().trim()
        if (t.startsWith("falha")) return "falha"
        if (t.startsWith("máx") || t.startsWith("max")) return "máx"
        return t.replace(Regex("\\s*(?:a|~|–)\\s*"), "-").replace(Regex("\\s+"), "").take(9)
    }

    private fun cleanName(text: String): String {
        var t = text
        t = t.replace(Regex("""(?i)\b(descanso|intervalo|carga|peso|séries?|series?|repetições|repeticoes|reps?|obs\.?)\b[:\s]*"""), " ")
        t = t.replace(Regex("""^[\s\-–•*·.,;:)>\d]+(?=[A-Za-zÀ-ú])"""), "") // numeração e marcadores no início
        t = t.replace(Regex("""[|_]+"""), " ")
        t = t.replace(Regex("""[\s\-–:;,.]+$"""), "")
        t = t.replace(Regex("\\s+"), " ").trim()
        return t.replaceFirstChar { it.uppercase() }
    }
}

// ===================== Casamento com os exercícios já cadastrados =====================

object ExerciseMatcher {

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val stopWords = setOf("de", "da", "do", "com", "na", "no", "em", "e", "a", "o")

    private fun tokens(s: String) = normalize(s).split(' ').filter { it.length > 1 && it !in stopWords }.toSet()

    /** Semelhança entre 0 e 1. */
    fun similarity(a: String, b: String): Double {
        val na = normalize(a)
        val nb = normalize(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        if (na == nb) return 1.0
        val ta = tokens(a)
        val tb = tokens(b)
        val tokenScore = if (ta.isEmpty() || tb.isEmpty()) 0.0
        else {
            val common = ta.count { t -> tb.any { u -> u == t || (t.length >= 4 && u.startsWith(t.take(4))) } }
            common.toDouble() / max(ta.size, tb.size)
        }
        val lev = 1.0 - levenshtein(na, nb).toDouble() / max(na.length, nb.length)
        val contains = if (nb.contains(na) || na.contains(nb)) 0.85 else 0.0
        return maxOf(tokenScore, lev, contains)
    }

    /** O item mais parecido com o nome (ou null se nenhum passar do limite). */
    fun <T> bestMatch(name: String, items: Collection<T>, nameOf: (T) -> String, threshold: Double = 0.62): T? =
        items.map { it to similarity(name, nameOf(it)) }
            .filter { it.second >= threshold }
            .maxByOrNull { it.second }
            ?.first

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return dp[b.length]
    }
}

// ===================== Arquivo de fichas (.json) =====================

/**
 * Formato simples para trocar fichas:
 * {"app":"dor-e-sofrimento-fichas","routines":[{"name":"Treino A","exercises":[
 *   {"name":"Supino reto","sets":3,"reps":"15","weight":40,"rest":60}]}]}
 */
object FichaFile {
    suspend fun read(context: Context, uri: Uri): List<ParsedRoutine> = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Não foi possível abrir o arquivo")
        parse(text)
    }

    fun parse(text: String): List<ParsedRoutine> {
        val root = org.json.JSONObject(text.trim().removePrefix("\uFEFF"))
        val routines = root.optJSONArray("routines") ?: error("Arquivo sem fichas")
        return (0 until routines.length()).map { i ->
            val r = routines.getJSONObject(i)
            val exs = r.optJSONArray("exercises") ?: org.json.JSONArray()
            ParsedRoutine(
                name = r.optString("name", "Treino ${i + 1}"),
                exercises = (0 until exs.length()).map { j ->
                    val e = exs.getJSONObject(j)
                    ParsedExercise(
                        name = e.getString("name"),
                        sets = if (e.has("sets")) e.optInt("sets", 3) else null,
                        reps = if (e.has("reps")) e.optString("reps") else null,
                        weight = if (e.has("weight") && !e.isNull("weight")) e.optDouble("weight").takeIf { it > 0 } else null,
                        restSeconds = if (e.has("rest")) e.optInt("rest", 90) else null,
                    )
                },
            )
        }.filter { it.exercises.isNotEmpty() }
    }
}
