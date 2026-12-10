package com.guiatreino.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.guiatreino.app.data.ExerciseMatcher
import com.guiatreino.app.data.Ficha
import com.guiatreino.app.data.FichaFile
import com.guiatreino.app.data.FichaItem
import com.guiatreino.app.data.GuideExercise
import com.guiatreino.app.data.Library
import com.guiatreino.app.data.ParsedRoutine
import com.guiatreino.app.data.Series
import com.guiatreino.app.data.TextReader
import com.guiatreino.app.data.WorkoutParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class DraftExercise(
    val key: Int,
    val name: String,
    /** Séries (vazio quando é por tempo, como "Esteira 5 min"). */
    val sets: String,
    /** Reps: "15" ou "15/12/10" (ou "5 min"). */
    val reps: String,
    val include: Boolean,
    /** Exercício da biblioteca ligado (para usar fotos e ilustração). */
    val matchId: String?,
)

data class DraftRoutine(val key: Int, val name: String, val include: Boolean, val exercises: List<DraftExercise>)

sealed interface ImportStage {
    data object Idle : ImportStage
    data object Reading : ImportStage
    data object Review : ImportStage
    data class Failed(val message: String) : ImportStage
}

/** Reps padrão quando a ficha não informa. */
const val DEFAULT_REPS = "15/12/10"

/** Guarda o estado da importação (fica vivo ao trocar de aba). */
class ImportController(
    private val context: Context,
    private val library: Library,
    private val scope: CoroutineScope,
) {
    var stage by mutableStateOf<ImportStage>(ImportStage.Idle)
        private set
    var drafts by mutableStateOf<List<DraftRoutine>>(emptyList())
        private set
    var rawText by mutableStateOf("")
        private set
    private var nextKey = 0

    private val exercises: Collection<GuideExercise> get() = library.guide.value.exercises.values

    fun reset() {
        stage = ImportStage.Idle
        drafts = emptyList()
        rawText = ""
    }

    fun readImages(uris: List<Uri>) = readLines { uris.flatMap { TextReader.readImage(context, it) } }
    fun readPdf(uri: Uri) = readLines { TextReader.readPdf(context, uri) }
    fun readText(text: String) = readLines { text.lines() }

    fun readFile(uri: Uri) {
        scope.launch {
            stage = ImportStage.Reading
            try {
                val parsed = FichaFile.read(context, uri)
                rawText = ""
                if (parsed.isEmpty()) stage = ImportStage.Failed("O arquivo não tem fichas.") else show(parsed)
            } catch (e: Exception) {
                stage = ImportStage.Failed(
                    "Este não parece um arquivo de fichas. Para restaurar um backup, use \"Restaurar backup\" mais abaixo."
                )
            }
        }
    }

    private fun readLines(block: suspend () -> List<String>) {
        scope.launch {
            stage = ImportStage.Reading
            try {
                val lines = block()
                rawText = lines.joinToString("\n")
                val parsed = WorkoutParser.parse(lines)
                if (parsed.isEmpty()) {
                    stage = ImportStage.Failed(
                        if (lines.isEmpty()) "Não consegui ler nenhum texto. Tente uma foto mais nítida, reta e bem iluminada."
                        else "Li o texto, mas não encontrei exercícios. Confira o texto lido abaixo."
                    )
                } else {
                    show(parsed)
                }
            } catch (e: Exception) {
                stage = ImportStage.Failed("Erro ao ler: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun show(parsed: List<ParsedRoutine>) {
        drafts = parsed.map { r ->
            DraftRoutine(
                key = nextKey++,
                name = r.name,
                include = true,
                exercises = r.exercises.map { e ->
                    val minutes = Regex("""(\d+)\s*min""", RegexOption.IGNORE_CASE).find(e.name)?.groupValues?.get(1)
                    val repsIsTime = e.reps?.let { Regex("(?i)\\d+\\s*(min|seg|s)\\b").containsMatchIn(it) } == true
                    val timed = repsIsTime || (e.sets == null && e.reps == null && minutes != null)
                    DraftExercise(
                        key = nextKey++,
                        name = e.name,
                        sets = if (timed) "" else (e.sets ?: 3).toString(),
                        reps = when {
                            repsIsTime -> e.reps.orEmpty()
                            timed -> "$minutes min"
                            else -> e.reps ?: DEFAULT_REPS
                        },
                        include = true,
                        matchId = match(e.name),
                    )
                },
            )
        }
        stage = ImportStage.Review
    }

    private fun match(name: String): String? = ExerciseMatcher.bestMatch(name, exercises, { it.name })?.id

    // ---------------- Edição na revisão ----------------

    fun updateRoutine(key: Int, transform: (DraftRoutine) -> DraftRoutine) {
        drafts = drafts.map { if (it.key == key) transform(it) else it }
    }

    fun updateExercise(routineKey: Int, exKey: Int, rematch: Boolean = false, transform: (DraftExercise) -> DraftExercise) {
        updateRoutine(routineKey) { r ->
            r.copy(exercises = r.exercises.map { e ->
                if (e.key != exKey) e
                else transform(e).let { u -> if (rematch && u.name != e.name) u.copy(matchId = match(u.name)) else u }
            })
        }
    }

    fun removeExercise(routineKey: Int, exKey: Int) {
        updateRoutine(routineKey) { r -> r.copy(exercises = r.exercises.filter { it.key != exKey }) }
    }

    /** Preenche séries e reps (ex.: 3 e "15/12/10") em todos, menos os por tempo. */
    fun applyToAll(sets: String, reps: String) {
        drafts = drafts.map { r ->
            r.copy(exercises = r.exercises.map { e ->
                if (!e.include || e.sets.isBlank()) e else e.copy(sets = sets.ifBlank { e.sets }, reps = reps.ifBlank { e.reps })
            })
        }
    }

    /** Salva as fichas. Retorna quantas foram criadas. */
    fun confirm(replace: Boolean): Int {
        val fichas = drafts.filter { it.include }.mapNotNull { r ->
            val items = r.exercises.filter { it.include && it.name.isNotBlank() }.map { e ->
                val id = e.matchId ?: library.addCustom(e.name)
                val prescription = if (e.sets.isBlank()) e.reps.trim()
                else Series.of(e.sets.toIntOrNull() ?: 3, e.reps).format()
                FichaItem(id, prescription)
            }
            if (items.isEmpty()) null else Ficha(r.name.trim().ifBlank { "Treino" }, "", items)
        }
        library.addFichas(fichas, replace)
        reset()
        return fichas.size
    }
}
