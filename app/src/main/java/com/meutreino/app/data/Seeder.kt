package com.meutreino.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/**
 * Conteúdo que já vem dentro do app:
 * - as fichas da Bluefit (só se o app ainda não tiver nenhuma ficha);
 * - as fotos dos aparelhos, colocadas no exercício certo pelo nome.
 * Cada coisa é aplicada uma única vez (se você apagar a foto, ela não volta).
 */
object Seeder {
    private const val FICHAS = "seed/fichas.json"
    private const val PHOTOS = "seed/photos.json"

    suspend fun run(context: Context, repo: TreinoRepository) {
        runCatching { seedFichas(context, repo) }
        runCatching { applyPhotos(context, repo) }
    }

    private suspend fun seedFichas(context: Context, repo: TreinoRepository) {
        val prefs = repo.prefs
        if (prefs.seededFichas) return
        val dao = repo.dao
        if (dao.getRoutines().isEmpty()) {
            val text = withContext(Dispatchers.IO) {
                context.assets.open(FICHAS).use { it.readBytes().toString(Charsets.UTF_8) }
            }
            val parsed = FichaFile.parse(text)
            val known = dao.getAllExercises()
            repo.importRoutines(
                parsed.map { r ->
                    TreinoRepository.ImportRoutine(
                        name = r.name,
                        exercises = r.exercises.map { e ->
                            TreinoRepository.ImportExercise(
                                name = e.name,
                                existingId = ExerciseMatcher.bestMatch(e.name, known)?.id,
                                sets = e.sets ?: 3,
                                reps = e.reps ?: "15",
                                weight = e.weight ?: 0.0,
                                restSeconds = e.restSeconds ?: 60,
                            )
                        },
                    )
                },
                applySeedPhotos = false,
            )
        }
        prefs.seededFichas = true
    }

    /** Coloca as fotos embutidas nos exercícios que ainda não têm foto. */
    suspend fun applyPhotos(context: Context, repo: TreinoRepository) {
        val prefs = repo.prefs
        val dao = repo.dao
        val list = withContext(Dispatchers.IO) {
            context.assets.open(PHOTOS).use { JSONArray(it.readBytes().toString(Charsets.UTF_8)) }
        }
        val applied = prefs.appliedSeedPhotos.toMutableSet()
        val all = dao.getAllExercises()
        val inRoutines = dao.getAllRoutineExercises().map { it.exerciseId }.toSet()
        val routineExercises = all.filter { it.id in inRoutines }

        for (i in 0 until list.length()) {
            val item = list.getJSONObject(i)
            val file = item.getString("file")
            if (file in applied) continue
            val name = item.getString("exercise")
            val match = ExerciseMatcher.bestMatch(name, routineExercises, threshold = 0.8)
                ?: ExerciseMatcher.bestMatch(name, all, threshold = 0.9)
                ?: continue // o exercício ainda não existe: tenta de novo depois
            if (dao.getPhotos(match.id).isEmpty()) {
                val path = withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "photos").apply { mkdirs() }
                    val out = File(dir, "seed_$file")
                    context.assets.open("seed/photos/$file").use { input ->
                        out.outputStream().use { input.copyTo(it) }
                    }
                    out.absolutePath
                }
                dao.insertPhoto(ExercisePhoto(exerciseId = match.id, path = path))
            }
            applied += file
        }
        prefs.appliedSeedPhotos = applied
    }
}
