package com.meutreino.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Operações que envolvem mais de uma tabela ou arquivos de foto. */
class TreinoRepository(
    val appContext: Context,
    private val db: TreinoDatabase,
) {
    val dao: TreinoDao = db.dao()

    /**
     * Cria um treino a partir de uma ficha. Cada série já vem preenchida com a
     * carga e as reps do último treino daquele exercício (ou com o planejado na ficha).
     */
    suspend fun startSession(routineId: Long): Long = db.withTransaction {
        val routine = requireNotNull(dao.getRoutine(routineId)) { "Ficha não encontrada" }
        val entries = dao.getRoutineEntries(routineId)
        val sessionId = dao.insertSession(
            WorkoutSession(
                routineId = routine.id,
                routineName = routine.name,
                startedAt = System.currentTimeMillis(),
            )
        )

        val logs = mutableListOf<SetLog>()
        entries.forEachIndexed { order, entry ->
            val item = entry.item
            val previous = lastSessionSets(item.exerciseId)
            val plannedReps = firstNumber(item.targetReps)
            for (n in 1..item.targetSets.coerceIn(1, 20)) {
                val prev = previous.getOrNull(n - 1) ?: previous.lastOrNull()
                logs += SetLog(
                    sessionId = sessionId,
                    exerciseId = item.exerciseId,
                    exerciseOrder = order,
                    setNumber = n,
                    weight = prev?.weight ?: item.targetWeight,
                    reps = prev?.reps ?: plannedReps,
                    done = false,
                    restSeconds = item.restSeconds,
                )
            }
        }
        dao.insertSetLogs(logs)
        sessionId
    }

    /** Finaliza: descarta séries não marcadas. Se nenhuma foi feita, apaga o treino. */
    suspend fun finishSession(sessionId: Long) {
        db.withTransaction {
            if (dao.countDoneSets(sessionId) == 0) {
                dao.deleteSessionById(sessionId)
            } else {
                dao.deleteUndoneSets(sessionId)
                dao.setSessionFinished(sessionId, System.currentTimeMillis())
            }
        }
    }

    suspend fun discardSession(sessionId: Long) = dao.deleteSessionById(sessionId)

    suspend fun addPhoto(exerciseId: Long, uri: Uri): Boolean {
        val path = PhotoStorage.importPhoto(appContext, uri) ?: return false
        dao.insertPhoto(ExercisePhoto(exerciseId = exerciseId, path = path))
        return true
    }

    suspend fun deletePhoto(photo: ExercisePhoto) {
        dao.deletePhotoById(photo.id)
        withContext(Dispatchers.IO) { PhotoStorage.deleteFile(photo.path) }
    }

    suspend fun deleteExercise(exerciseId: Long) {
        val photos = dao.getPhotos(exerciseId)
        dao.deleteExerciseById(exerciseId) // fotos, itens de ficha e séries saem em cascata
        withContext(Dispatchers.IO) { photos.forEach { PhotoStorage.deleteFile(it.path) } }
    }

    private suspend fun lastSessionSets(exerciseId: Long): List<SetLog> {
        val history = dao.getExerciseHistory(exerciseId)
        val lastSessionId = history.firstOrNull()?.log?.sessionId ?: return emptyList()
        return history.filter { it.log.sessionId == lastSessionId }.map { it.log }
    }

    private fun firstNumber(text: String): Int =
        Regex("\\d+").find(text)?.value?.toIntOrNull() ?: 0
}
