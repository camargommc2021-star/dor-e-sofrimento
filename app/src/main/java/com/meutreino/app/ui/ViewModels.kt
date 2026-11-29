package com.meutreino.app.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.meutreino.app.TreinoApp
import com.meutreino.app.data.Exercise
import com.meutreino.app.data.ExercisePhoto
import com.meutreino.app.data.Routine
import com.meutreino.app.data.RoutineEntry
import com.meutreino.app.data.RoutineExercise
import com.meutreino.app.data.SessionSummary
import com.meutreino.app.data.SetLog
import com.meutreino.app.data.TreinoRepository
import com.meutreino.app.data.WorkoutSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { RoutinesViewModel(repository()) }
        initializer { RoutineEditViewModel(repository(), createSavedStateHandle()) }
        initializer { ExercisesViewModel(repository()) }
        initializer { ExerciseDetailViewModel(repository(), createSavedStateHandle()) }
        initializer { SessionViewModel(repository(), createSavedStateHandle()) }
        initializer { HistoryViewModel(repository()) }
    }
}

private fun CreationExtras.repository(): TreinoRepository =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TreinoApp).repository

private fun <T> Flow<T>.asState(vm: ViewModel, initial: T): StateFlow<T> =
    stateIn(vm.viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

private fun SavedStateHandle.requireId(): Long = checkNotNull(get<Long>("id")) { "id ausente" }

// ===================== Fichas (tela inicial) =====================

data class RoutineCard(val routine: Routine, val exerciseCount: Int)

class RoutinesViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val dao = repo.dao

    val routines: StateFlow<List<RoutineCard>?> =
        combine(dao.observeRoutines(), dao.observeRoutineCounts()) { routines, counts ->
            val byId = counts.associate { it.routineId to it.exerciseCount }
            routines.map { RoutineCard(it, byId[it.id] ?: 0) }
        }.asState(this, null)

    val activeSession: StateFlow<WorkoutSession?> = dao.observeActiveSession().asState(this, null)

    fun createRoutine(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = dao.insertRoutine(Routine(name = name.trim(), position = dao.nextRoutinePosition()))
            onCreated(id)
        }
    }

    fun startWorkout(routineId: Long, discardActive: Boolean, onStarted: (Long) -> Unit) {
        viewModelScope.launch {
            if (discardActive) activeSession.value?.let { repo.discardSession(it.id) }
            onStarted(repo.startSession(routineId))
        }
    }
}

// ===================== Editar ficha =====================

class RoutineEditViewModel(
    private val repo: TreinoRepository,
    handle: SavedStateHandle,
) : ViewModel() {
    private val dao = repo.dao
    val routineId: Long = handle.requireId()

    val routine: StateFlow<Routine?> = dao.observeRoutine(routineId).asState(this, null)
    val entries: StateFlow<List<RoutineEntry>> = dao.observeRoutineEntries(routineId).asState(this, emptyList())
    val exercises: StateFlow<List<Exercise>> = dao.observeExercises().asState(this, emptyList())
    val photos: StateFlow<Map<Long, List<ExercisePhoto>>> =
        dao.observeAllPhotos().map { list -> list.groupBy { it.exerciseId } }.asState(this, emptyMap())

    fun rename(name: String) {
        viewModelScope.launch { dao.renameRoutine(routineId, name.trim()) }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            dao.deleteRoutineById(routineId)
            onDone()
        }
    }

    fun addExercise(exerciseId: Long) {
        viewModelScope.launch { insertEntry(exerciseId) }
    }

    fun createAndAddExercise(name: String) {
        viewModelScope.launch {
            val id = dao.insertExercise(Exercise(name = name.trim()))
            insertEntry(id)
        }
    }

    private suspend fun insertEntry(exerciseId: Long) {
        dao.insertRoutineExercise(
            RoutineExercise(
                routineId = routineId,
                exerciseId = exerciseId,
                position = dao.nextEntryPosition(routineId),
            )
        )
    }

    fun setSets(id: Long, value: Int) {
        viewModelScope.launch { dao.setTargetSets(id, value) }
    }

    fun setReps(id: Long, value: String) {
        viewModelScope.launch { dao.setTargetReps(id, value) }
    }

    fun setWeight(id: Long, value: Double) {
        viewModelScope.launch { dao.setTargetWeight(id, value) }
    }

    fun setRest(id: Long, value: Int) {
        viewModelScope.launch { dao.setRestSeconds(id, value) }
    }

    fun remove(id: Long) {
        viewModelScope.launch { dao.deleteRoutineExerciseById(id) }
    }

    fun move(index: Int, delta: Int) {
        viewModelScope.launch {
            val list = entries.value.map { it.item }.toMutableList()
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@launch
            val moved = list.removeAt(index)
            list.add(target, moved)
            list.forEachIndexed { i, item -> dao.setEntryPosition(item.id, i) }
        }
    }
}

// ===================== Exercícios =====================

class ExercisesViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val dao = repo.dao

    val exercises: StateFlow<List<Exercise>?> = dao.observeExercises().asState(this, null)
    val photos: StateFlow<Map<Long, List<ExercisePhoto>>> =
        dao.observeAllPhotos().map { list -> list.groupBy { it.exerciseId } }.asState(this, emptyMap())

    fun create(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch { onCreated(dao.insertExercise(Exercise(name = name.trim()))) }
    }
}

/** Séries feitas de um exercício num mesmo treino. */
data class HistoryDay(val sessionId: Long, val date: Long, val sets: List<SetLog>) {
    val best: SetLog? get() = sets.maxWithOrNull(compareBy<SetLog>({ it.weight }, { it.reps }))
    val maxWeight: Double get() = sets.maxOfOrNull { it.weight } ?: 0.0
}

class ExerciseDetailViewModel(
    private val repo: TreinoRepository,
    handle: SavedStateHandle,
) : ViewModel() {
    private val dao = repo.dao
    val exerciseId: Long = handle.requireId()

    val exercise: StateFlow<Exercise?> = dao.observeExercise(exerciseId).asState(this, null)
    val photos: StateFlow<List<ExercisePhoto>> = dao.observePhotos(exerciseId).asState(this, emptyList())
    val history: StateFlow<List<HistoryDay>> = dao.observeExerciseHistory(exerciseId).map { rows ->
        rows.groupBy { it.log.sessionId }.map { (sessionId, sets) ->
            HistoryDay(sessionId, sets.first().startedAt, sets.map { it.log })
        }
    }.asState(this, emptyList())

    private val _savingPhoto = MutableStateFlow(false)
    val savingPhoto: StateFlow<Boolean> = _savingPhoto.asStateFlow()

    fun save(name: String, muscleGroup: String, notes: String) {
        if (name.isBlank()) return
        viewModelScope.launch { dao.updateExerciseFields(exerciseId, name.trim(), muscleGroup.trim(), notes) }
    }

    fun addPhoto(uri: Uri) {
        viewModelScope.launch {
            _savingPhoto.value = true
            val ok = repo.addPhoto(exerciseId, uri)
            _savingPhoto.value = false
            if (!ok) Toast.makeText(repo.appContext, "Não foi possível salvar a foto", Toast.LENGTH_SHORT).show()
        }
    }

    fun deletePhoto(photo: ExercisePhoto) {
        viewModelScope.launch { repo.deletePhoto(photo) }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteExercise(exerciseId)
            onDone()
        }
    }
}

// ===================== Treino (em andamento ou do histórico) =====================

data class ExerciseGroup(
    val order: Int,
    val exerciseId: Long,
    val name: String,
    val sets: List<SetLog>,
)

class SessionViewModel(
    private val repo: TreinoRepository,
    handle: SavedStateHandle,
) : ViewModel() {
    private val dao = repo.dao
    val sessionId: Long = handle.requireId()

    val session: StateFlow<WorkoutSession?> = dao.observeSession(sessionId).asState(this, null)
    val groups: StateFlow<List<ExerciseGroup>> = dao.observeSessionSets(sessionId).map { rows ->
        rows.groupBy { it.log.exerciseOrder }.map { (order, list) ->
            ExerciseGroup(order, list.first().log.exerciseId, list.first().exerciseName, list.map { it.log })
        }
    }.asState(this, emptyList())
    val photos: StateFlow<Map<Long, List<ExercisePhoto>>> =
        dao.observeAllPhotos().map { list -> list.groupBy { it.exerciseId } }.asState(this, emptyMap())

    // ---- Cronômetro de descanso ----
    private val _restLeft = MutableStateFlow<Int?>(null)
    val restLeft: StateFlow<Int?> = _restLeft.asStateFlow()
    private val _restTotal = MutableStateFlow(1)
    val restTotal: StateFlow<Int> = _restTotal.asStateFlow()
    private var restEndAt = 0L
    private var timerJob: Job? = null

    fun setWeight(id: Long, weight: Double) {
        viewModelScope.launch { dao.setLogWeight(id, weight) }
    }

    fun setReps(id: Long, reps: Int) {
        viewModelScope.launch { dao.setLogReps(id, reps) }
    }

    fun setDone(log: SetLog, done: Boolean) {
        viewModelScope.launch { dao.setLogDone(log.id, done) }
        val active = session.value?.finishedAt == null
        if (done && active && log.restSeconds > 0) startRest(log.restSeconds)
    }

    fun addSet(group: ExerciseGroup) {
        val last = group.sets.lastOrNull() ?: return
        viewModelScope.launch {
            dao.insertSetLog(last.copy(id = 0, setNumber = last.setNumber + 1, done = false))
        }
    }

    fun removeLastSet(group: ExerciseGroup) {
        if (group.sets.size <= 1) return
        viewModelScope.launch { dao.deleteSetLogById(group.sets.last().id) }
    }

    fun startRest(seconds: Int) {
        restEndAt = SystemClock.elapsedRealtime() + seconds * 1000L
        _restTotal.value = seconds.coerceAtLeast(1)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val leftMs = restEndAt - SystemClock.elapsedRealtime()
                if (leftMs <= 0) {
                    _restLeft.value = null
                    alertRestOver()
                    break
                }
                _restLeft.value = ((leftMs + 999) / 1000).toInt()
                delay(200)
            }
        }
    }

    fun adjustRest(deltaSeconds: Int) {
        if (_restLeft.value == null) return
        restEndAt += deltaSeconds * 1000L
        val total = ((restEndAt - SystemClock.elapsedRealtime()) / 1000).toInt()
        if (total > _restTotal.value) _restTotal.value = total
        if (restEndAt <= SystemClock.elapsedRealtime()) skipRest()
    }

    fun skipRest() {
        timerJob?.cancel()
        _restLeft.value = null
    }

    fun finish(onDone: () -> Unit) {
        skipRest()
        viewModelScope.launch {
            repo.finishSession(sessionId)
            onDone()
        }
    }

    fun discard(onDone: () -> Unit) {
        skipRest()
        viewModelScope.launch {
            repo.discardSession(sessionId)
            onDone()
        }
    }

    @Suppress("DEPRECATION")
    private fun alertRestOver() {
        val ctx = repo.appContext
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1))
        }
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
            viewModelScope.launch {
                delay(800)
                tone.release()
            }
        }
    }
}

// ===================== Histórico =====================

class HistoryViewModel(repo: TreinoRepository) : ViewModel() {
    val sessions: StateFlow<List<SessionSummary>?> = repo.dao.observeHistory().asState(this, null)
}
