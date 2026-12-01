package com.meutreino.app.data

import android.content.Context
import android.net.Uri
import androidx.glance.appwidget.updateAll
import androidx.room.withTransaction
import com.meutreino.app.notify.Reminders
import com.meutreino.app.notify.RestTimer
import com.meutreino.app.widget.TreinoWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

data class WidgetInfo(
    val activeRoutine: String?,
    val cycleNumber: Int,
    val cycleDone: Int,
    val cycleTotal: Int,
    val nextRoutine: String?,
    val streakWeeks: Int,
    val weekCount: Int,
    val daysSinceLast: Long?,
)

/** Operações que envolvem mais de uma tabela, arquivos, alarmes ou o widget. */
class TreinoRepository(
    val appContext: Context,
    private val db: TreinoDatabase,
    val prefs: Prefs,
) {
    val dao: TreinoDao = db.dao()

    /** Peso corporal para a estimativa de calorias: último registro em Corpo, senão o dos Ajustes, senão 75 kg. */
    val bodyWeight: Flow<Double> = combine(prefs.userWeight, dao.observeLatestWeight()) { manual, latest ->
        latest ?: manual.takeIf { it > 0 } ?: Stats.DEFAULT_BODY_WEIGHT
    }

    // ---------------- Treino ----------------

    /**
     * Cria um treino a partir de uma ficha. Cada série já vem com a carga e as reps
     * do último treino daquele exercício (ou com o planejado na ficha).
     */
    suspend fun startSession(routineId: Long): Long {
        val id = db.withTransaction {
            val routine = requireNotNull(dao.getRoutine(routineId)) { "Ficha não encontrada" }
            val entries = dao.getRoutineEntries(routineId)
            val now = System.currentTimeMillis()
            val sessionId = dao.insertSession(
                WorkoutSession(routineId = routine.id, routineName = routine.name, startedAt = now)
            )
            val logs = mutableListOf<SetLog>()
            entries.forEachIndexed { order, entry ->
                val item = entry.item
                logs += prefilledSets(
                    sessionId = sessionId,
                    exerciseId = item.exerciseId,
                    order = order,
                    count = item.targetSets.coerceIn(1, 20),
                    plannedReps = firstNumber(item.targetReps),
                    plannedWeight = item.targetWeight,
                    restSeconds = item.restSeconds,
                    before = now,
                )
            }
            dao.insertSetLogs(logs)
            sessionId
        }
        refreshWidget()
        return id
    }

    private suspend fun prefilledSets(
        sessionId: Long,
        exerciseId: Long,
        order: Int,
        count: Int,
        plannedReps: Int,
        plannedWeight: Double,
        restSeconds: Int,
        before: Long,
    ): List<SetLog> {
        val previous = lastTimeBefore(exerciseId, before)?.sets.orEmpty()
        return (1..count).map { n ->
            val prev = previous.getOrNull(n - 1) ?: previous.lastOrNull()
            SetLog(
                sessionId = sessionId,
                exerciseId = exerciseId,
                exerciseOrder = order,
                setNumber = n,
                weight = prev?.weight ?: plannedWeight,
                reps = prev?.reps ?: plannedReps,
                done = false,
                restSeconds = restSeconds,
            )
        }
    }

    /** Finaliza: descarta séries não marcadas. Se nenhuma foi feita, apaga o treino. */
    suspend fun finishSession(sessionId: Long) {
        db.withTransaction {
            if (dao.countDoneSets(sessionId) == 0) {
                dao.deleteSessionById(sessionId)
            } else {
                dao.deleteUndoneSets(sessionId)
                // Se esqueceu de finalizar, o fim vira 1 min depois da última série
                val now = System.currentTimeMillis()
                val lastDone = dao.getLastDoneAt(sessionId)
                val end = if (lastDone != null && now - lastDone > 15 * 60_000L) lastDone + 60_000L else now
                dao.setSessionFinished(sessionId, end)
            }
        }
        if (prefs.restSessionId == sessionId) RestTimer.cancel(appContext)
        refreshWidget()
    }

    suspend fun discardSession(sessionId: Long) {
        dao.deleteSessionById(sessionId)
        if (prefs.restSessionId == sessionId) RestTimer.cancel(appContext)
        refreshWidget()
    }

    suspend fun addExerciseToSession(sessionId: Long, exerciseId: Long) {
        db.withTransaction {
            val order = dao.maxExerciseOrder(sessionId) + 1
            dao.insertSetLogs(
                prefilledSets(sessionId, exerciseId, order, 3, 10, 0.0, 90, System.currentTimeMillis())
            )
        }
    }

    /** Troca o exercício de um bloco do treino (ex.: aparelho ocupado). */
    suspend fun swapExercise(sessionId: Long, order: Int, newExerciseId: Long) {
        db.withTransaction {
            val sets = dao.getGroupSets(sessionId, order)
            val previous = lastTimeBefore(newExerciseId, System.currentTimeMillis())?.sets.orEmpty()
            dao.updateGroupExercise(sessionId, order, newExerciseId)
            sets.filter { !it.done }.forEach { set ->
                val prev = previous.getOrNull(set.setNumber - 1) ?: previous.lastOrNull()
                if (prev != null) dao.setLogWeightReps(set.id, prev.weight, prev.reps)
            }
        }
    }

    suspend fun removeGroup(sessionId: Long, order: Int) = dao.deleteGroup(sessionId, order)

    suspend fun lastTimeBefore(exerciseId: Long, before: Long): LastTime? {
        val history = dao.getExerciseHistoryBefore(exerciseId, before)
        val first = history.firstOrNull() ?: return null
        val sets = history.filter { it.log.sessionId == first.log.sessionId }.map { it.log }
        return LastTime(first.startedAt, sets)
    }

    /** Ciclo atual de fichas (só fichas com exercícios). */
    suspend fun currentCycle(): Pair<List<Routine>, CycleInfo> {
        val counts = dao.getRoutineCounts().associate { it.routineId to it.exerciseCount }
        val routines = dao.getRoutines().filter { (counts[it.id] ?: 0) > 0 }
        return routines to Stats.cycle(routines.map { it.id }, dao.getFinishedSessions())
    }

    /** Próxima ficha: a primeira ainda não concluída no ciclo atual. */
    suspend fun nextRoutine(): Routine? {
        val (routines, cycle) = currentCycle()
        return routines.firstOrNull { it.id == cycle.nextId }
    }

    // ---------------- Widget ----------------

    suspend fun widgetInfo(): WidgetInfo {
        val dates = dao.getFinishedSessionDates()
        val (routines, cycle) = currentCycle()
        return WidgetInfo(
            activeRoutine = dao.getActiveSession()?.routineName,
            cycleNumber = cycle.number,
            cycleDone = cycle.doneCount,
            cycleTotal = cycle.total,
            nextRoutine = routines.firstOrNull { it.id == cycle.nextId }?.name,
            streakWeeks = Stats.weekStreak(dates),
            weekCount = Stats.countThisWeek(dates),
            daysSinceLast = dates.firstOrNull()?.let { Stats.daysSince(it) },
        )
    }

    suspend fun refreshWidget() {
        runCatching { TreinoWidget().updateAll(appContext) }
    }

    // ---------------- Fotos ----------------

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

    // ---------------- Importar ficha ----------------

    data class ImportExercise(
        val name: String,
        val existingId: Long?,
        val sets: Int,
        val reps: String,
        val weight: Double,
        val restSeconds: Int,
    )

    data class ImportRoutine(val name: String, val exercises: List<ImportExercise>)

    /** Cria as fichas importadas; exercícios novos são cadastrados. Retorna quantas fichas foram criadas. */
    suspend fun importRoutines(routines: List<ImportRoutine>, applySeedPhotos: Boolean = true): Int = db.withTransaction {
        var created = 0
        routines.filter { it.exercises.isNotEmpty() }.forEach { r ->
            val routineId = dao.insertRoutine(Routine(name = r.name.ifBlank { "Treino importado" }, position = dao.nextRoutinePosition()))
            r.exercises.forEachIndexed { i, ex ->
                val exerciseId = ex.existingId ?: dao.insertExercise(Exercise(name = ex.name.trim()))
                dao.insertRoutineExercise(
                    RoutineExercise(
                        routineId = routineId,
                        exerciseId = exerciseId,
                        position = i,
                        targetSets = ex.sets.coerceIn(1, 20),
                        targetReps = ex.reps.ifBlank { "10" },
                        targetWeight = ex.weight,
                        restSeconds = ex.restSeconds,
                    )
                )
            }
            created++
        }
        created
    }.also {
        if (applySeedPhotos) runCatching { Seeder.applyPhotos(appContext, this) }
        refreshWidget()
    }

    // ---------------- Backup ----------------

    suspend fun exportBackup(uri: Uri): BackupSummary = Backup.export(appContext, dao, uri)

    suspend fun importBackup(uri: Uri): BackupSummary {
        val summary = Backup.import(appContext, db, uri)
        RestTimer.cancel(appContext)
        Reminders.reschedule(appContext)
        refreshWidget()
        return summary
    }

    private fun firstNumber(text: String): Int =
        Regex("\\d+").find(text)?.value?.toIntOrNull() ?: 0
}
