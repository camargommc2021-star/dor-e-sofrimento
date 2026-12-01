@file:OptIn(ExperimentalCoroutinesApi::class)

package com.meutreino.app.ui

import android.net.Uri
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
import com.meutreino.app.data.BodyEntry
import com.meutreino.app.data.CycleInfo
import com.meutreino.app.data.Exercise
import com.meutreino.app.data.ExercisePhoto
import com.meutreino.app.data.LastTime
import com.meutreino.app.data.ReminderConfig
import com.meutreino.app.data.Routine
import com.meutreino.app.data.RoutineEntry
import com.meutreino.app.data.RoutineExercise
import com.meutreino.app.data.SessionSummary
import com.meutreino.app.data.SetLog
import com.meutreino.app.data.Stats
import com.meutreino.app.data.TreinoDao
import com.meutreino.app.data.TreinoRepository
import com.meutreino.app.data.WorkoutSession
import com.meutreino.app.notify.Reminders
import com.meutreino.app.notify.RestTimer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { HomeViewModel(repository()) }
        initializer { RoutinesViewModel(repository()) }
        initializer { RoutineEditViewModel(repository(), createSavedStateHandle()) }
        initializer { ExercisesViewModel(repository()) }
        initializer { ExerciseDetailViewModel(repository(), createSavedStateHandle()) }
        initializer { SessionViewModel(repository(), createSavedStateHandle()) }
        initializer { ProgressViewModel(repository()) }
        initializer { SettingsViewModel(repository()) }
        initializer { ImportViewModel(repository()) }
        initializer { PhotoModeViewModel(repository(), createSavedStateHandle()) }
    }
}

private fun CreationExtras.repository(): TreinoRepository =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TreinoApp).repository

private fun <T> Flow<T>.asState(vm: ViewModel, initial: T): StateFlow<T> =
    stateIn(vm.viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

private fun SavedStateHandle.requireId(): Long = checkNotNull(get<Long>("id")) { "id ausente" }

// ===================== Compartilhado =====================

data class RoutineCard(val routine: Routine, val exerciseNames: List<String>) {
    val exerciseCount: Int get() = exerciseNames.size
}

private fun routineCards(dao: TreinoDao): Flow<List<RoutineCard>> =
    combine(dao.observeRoutines(), dao.observeRoutinePreviews()) { routines, previews ->
        val byRoutine = previews.groupBy { it.routineId }
        routines.map { r -> RoutineCard(r, byRoutine[r.id].orEmpty().map { it.exerciseName }) }
    }

private fun photosByExercise(dao: TreinoDao): Flow<Map<Long, List<ExercisePhoto>>> =
    dao.observeAllPhotos().map { list -> list.groupBy { it.exerciseId } }

/** Ciclo atual a partir das fichas e do histórico. */
private fun cycleOf(cards: List<RoutineCard>, history: List<SessionSummary>): CycleInfo =
    Stats.cycle(
        cards.filter { it.exerciseCount > 0 }.map { it.routine.id },
        history.map { it.session },
    )

/** Salva a foto de um aparelho e avisa o resultado. */
private suspend fun savePhoto(repo: TreinoRepository, exerciseId: Long, uri: Uri) {
    val ok = repo.addPhoto(exerciseId, uri)
    Toast.makeText(
        repo.appContext,
        if (ok) "Foto salva ✓" else "Não foi possível salvar a foto",
        Toast.LENGTH_SHORT,
    ).show()
}

/** Quantos aparelhos das fichas ainda estão sem foto. */
private fun missingPhotosCount(dao: TreinoDao): Flow<Int> =
    combine(dao.observeAllRoutineExercises(), dao.observeAllPhotos()) { links, photos ->
        val withPhoto = photos.map { it.exerciseId }.toSet()
        links.map { it.exerciseId }.distinct().count { it !in withPhoto }
    }

// ===================== Início =====================

data class HomeState(
    val loaded: Boolean = false,
    val active: WorkoutSession? = null,
    val activeDone: Int = 0,
    val activeTotal: Int = 0,
    val next: RoutineCard? = null,
    val hasRoutines: Boolean = false,
    val streakWeeks: Int = 0,
    val weekCount: Int = 0,
    val monthCount: Int = 0,
    val weekVolume: Double = 0.0,
    val trainedDays: Set<LocalDate> = emptySet(),
    val last: SessionSummary? = null,
    val totalWorkouts: Int = 0,
    val bodyWeight: Double = Stats.DEFAULT_BODY_WEIGHT,
    val cycle: CycleInfo? = null,
    /** Fichas do ciclo, na ordem (para os selos A ✓ B ✓ C D). */
    val cycleCards: List<RoutineCard> = emptyList(),
)

private data class ActiveProgress(val session: WorkoutSession?, val done: Int, val total: Int)

class HomeViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val dao = repo.dao

    private val activeProgress: Flow<ActiveProgress> = dao.observeActiveSession().flatMapLatest { s ->
        if (s == null) flowOf(ActiveProgress(null, 0, 0))
        else dao.observeSessionSets(s.id).map { sets -> ActiveProgress(s, sets.count { it.log.done }, sets.size) }
    }

    val state: StateFlow<HomeState> =
        combine(activeProgress, routineCards(dao), dao.observeHistory(), repo.bodyWeight) { active, cards, history, weight ->
            val dates = history.map { it.session.startedAt }
            val today = LocalDate.now()
            val weekStart = Stats.weekStart(today)
            val usable = cards.filter { it.exerciseCount > 0 }
            val cycle = cycleOf(cards, history)
            HomeState(
                loaded = true,
                active = active.session,
                activeDone = active.done,
                activeTotal = active.total,
                next = usable.firstOrNull { it.routine.id == cycle.nextId },
                cycle = cycle,
                cycleCards = usable,
                hasRoutines = cards.isNotEmpty(),
                streakWeeks = Stats.weekStreak(dates, today),
                weekCount = Stats.countThisWeek(dates, today),
                monthCount = Stats.countThisMonth(dates, today),
                weekVolume = history.filter { !Stats.toLocalDate(it.session.startedAt).isBefore(weekStart) }.sumOf { it.volume },
                trainedDays = dates.map { Stats.toLocalDate(it) }.toSet(),
                last = history.firstOrNull(),
                totalWorkouts = history.size,
                bodyWeight = weight,
            )
        }.asState(this, HomeState())

    val missingPhotos: StateFlow<Int> = missingPhotosCount(dao).asState(this, 0)

    fun start(routineId: Long, onStarted: (Long) -> Unit) {
        viewModelScope.launch { onStarted(repo.startSession(routineId)) }
    }
}

// ===================== Fichas =====================

class RoutinesViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val dao = repo.dao

    val routines: StateFlow<List<RoutineCard>?> = routineCards(dao).asState(this, null)
    val cycle: StateFlow<CycleInfo?> =
        combine(routineCards(dao), dao.observeHistory()) { cards, history -> cycleOf(cards, history) }
            .asState(this, null)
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

class RoutineEditViewModel(
    private val repo: TreinoRepository,
    handle: SavedStateHandle,
) : ViewModel() {
    private val dao = repo.dao
    val routineId: Long = handle.requireId()

    val routine: StateFlow<Routine?> = dao.observeRoutine(routineId).asState(this, null)
    val entries: StateFlow<List<RoutineEntry>> = dao.observeRoutineEntries(routineId).asState(this, emptyList())
    val exercises: StateFlow<List<Exercise>> = dao.observeExercises().asState(this, emptyList())
    val photos: StateFlow<Map<Long, List<ExercisePhoto>>> = photosByExercise(dao).asState(this, emptyMap())

    fun rename(name: String) {
        viewModelScope.launch { dao.renameRoutine(routineId, name.trim()) }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            dao.deleteRoutineById(routineId)
            repo.refreshWidget()
            onDone()
        }
    }

    fun addExercise(exerciseId: Long) {
        viewModelScope.launch { insertEntry(exerciseId) }
    }

    fun createAndAddExercise(name: String) {
        viewModelScope.launch { insertEntry(dao.insertExercise(Exercise(name = name.trim()))) }
    }

    private suspend fun insertEntry(exerciseId: Long) {
        dao.insertRoutineExercise(
            RoutineExercise(routineId = routineId, exerciseId = exerciseId, position = dao.nextEntryPosition(routineId))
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

    fun addPhoto(exerciseId: Long, uri: Uri) {
        viewModelScope.launch { savePhoto(repo, exerciseId, uri) }
    }

    fun saveOrder(ids: List<Long>) {
        viewModelScope.launch { ids.forEachIndexed { i, id -> dao.setEntryPosition(id, i) } }
    }
}

// ===================== Exercícios =====================

class ExercisesViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val dao = repo.dao

    val exercises: StateFlow<List<Exercise>?> = dao.observeExercises().asState(this, null)
    val photos: StateFlow<Map<Long, List<ExercisePhoto>>> = photosByExercise(dao).asState(this, emptyMap())
    val missingPhotos: StateFlow<Int> = missingPhotosCount(dao).asState(this, 0)

    fun create(name: String, group: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch { onCreated(dao.insertExercise(Exercise(name = name.trim(), muscleGroup = group))) }
    }
}

/** Séries feitas de um exercício num mesmo treino. */
data class HistoryDay(val sessionId: Long, val date: Long, val sets: List<SetLog>) {
    val best: SetLog? get() = sets.maxWithOrNull(compareBy<SetLog>({ it.weight }, { it.reps }))
    val maxWeight: Double get() = sets.maxOfOrNull { it.weight } ?: 0.0
    val volume: Double get() = sets.sumOf { it.weight * it.reps }
}

data class ExerciseStats(val maxWeight: Double, val best1Rm: Double, val sessions: Int, val totalSets: Int)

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

    val stats: StateFlow<ExerciseStats?> = history.map { days ->
        if (days.isEmpty()) null
        else {
            val allSets = days.flatMap { it.sets }
            ExerciseStats(
                maxWeight = days.maxOf { it.maxWeight },
                best1Rm = allSets.maxOf { Stats.estimated1Rm(it.weight, it.reps) },
                sessions = days.size,
                totalSets = allSets.size,
            )
        }
    }.asState(this, null)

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

// ===================== Treino =====================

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
    private val ctx = repo.appContext
    val sessionId: Long = handle.requireId()

    val session: StateFlow<WorkoutSession?> = dao.observeSession(sessionId).asState(this, null)
    val groups: StateFlow<List<ExerciseGroup>> = dao.observeSessionSets(sessionId).map { rows ->
        rows.groupBy { it.log.exerciseOrder }.map { (order, list) ->
            ExerciseGroup(order, list.first().log.exerciseId, list.first().exerciseName, list.map { it.log })
        }
    }.asState(this, emptyList())
    val photos: StateFlow<Map<Long, List<ExercisePhoto>>> = photosByExercise(dao).asState(this, emptyMap())
    val exercises: StateFlow<List<Exercise>> = dao.observeExercises().asState(this, emptyList())

    val bodyWeight: StateFlow<Double> = repo.bodyWeight.asState(this, Stats.DEFAULT_BODY_WEIGHT)

    /** Tempo gasto em cada bloco (ordem → ms). */
    val groupTimes: StateFlow<Map<Int, Long>> = combine(session.filterNotNull(), groups) { s, gs ->
        Stats.timePerGroup(
            s.startedAt,
            gs.flatMap { g -> g.sets.mapNotNull { set -> set.doneAt?.takeIf { set.done }?.let { g.order to it } } },
        )
    }.asState(this, emptyMap())

    /** Maior carga já feita em cada exercício ANTES deste treino. */
    val previousMax: StateFlow<Map<Long, Double>> = session.filterNotNull()
        .map { it.startedAt }
        .distinctUntilChanged()
        .flatMapLatest { before -> dao.observeMaxWeightsBefore(before) }
        .map { list -> list.associate { it.exerciseId to it.maxWeight } }
        .asState(this, emptyMap())

    /** O que foi feito da última vez em cada exercício. */
    val lastTime: StateFlow<Map<Long, LastTime>> =
        combine(
            session.filterNotNull(),
            groups.map { gs -> gs.map { it.exerciseId }.toSet() }.distinctUntilChanged(),
        ) { s, ids -> s.startedAt to ids }
            .distinctUntilChanged()
            .mapLatest { (before, ids) ->
                buildMap { ids.forEach { id -> repo.lastTimeBefore(id, before)?.let { put(id, it) } } }
            }
            .asState(this, emptyMap())

    private val targets: StateFlow<Map<Long, String>> = session.filterNotNull()
        .map { it.routineId }
        .distinctUntilChanged()
        .mapLatest { rid ->
            if (rid == null) emptyMap() else dao.getRoutineEntries(rid).associate { it.item.exerciseId to it.item.targetReps }
        }
        .asState(this, emptyMap())

    /** Sugestão de nova carga por bloco (ordem → carga). */
    val suggestions: StateFlow<Map<Int, Double>> =
        combine(groups, lastTime, targets) { gs, last, tg ->
            gs.mapNotNull { g -> suggestionFor(g, last[g.exerciseId], tg[g.exerciseId])?.let { g.order to it } }.toMap()
        }.asState(this, emptyMap())

    private fun suggestionFor(group: ExerciseGroup, last: LastTime?, target: String?): Double? {
        if (last == null || last.sets.isEmpty() || target == null) return null
        val top = Stats.topReps(target) ?: return null
        if (top <= 0) return null
        val lastMax = last.sets.maxOf { it.weight }
        if (lastMax <= 0) return null
        if (!last.sets.all { it.reps >= top }) return null
        val undone = group.sets.filter { !it.done }
        if (undone.isEmpty() || undone.any { it.weight > lastMax }) return null
        return lastMax + Stats.increment(lastMax)
    }

    // ---- Cronômetro de descanso (lido do alarme salvo, então sobrevive ao app fechado) ----
    private val _restLeft = MutableStateFlow<Int?>(null)
    val restLeft: StateFlow<Int?> = _restLeft.asStateFlow()
    private val _restTotal = MutableStateFlow(1)
    val restTotal: StateFlow<Int> = _restTotal.asStateFlow()

    private val _events = Channel<String>(Channel.BUFFERED)
    val events: Flow<String> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            while (true) {
                val left = RestTimer.remainingMs(ctx)
                val mine = repo.prefs.restSessionId == sessionId
                _restLeft.value = if (left > 0 && mine) ((left + 999) / 1000).toInt() else null
                _restTotal.value = repo.prefs.restTotal.coerceAtLeast(1)
                delay(250)
            }
        }
    }

    fun setWeight(id: Long, weight: Double) {
        viewModelScope.launch { dao.setLogWeight(id, weight) }
    }

    fun setReps(id: Long, reps: Int) {
        viewModelScope.launch { dao.setLogReps(id, reps) }
    }

    fun setDone(log: SetLog, done: Boolean, exerciseName: String) {
        viewModelScope.launch { dao.setLogDone(log.id, done, if (done) System.currentTimeMillis() else null) }
        val active = session.value?.finishedAt == null
        if (!done || !active) return
        if (log.restSeconds > 0) RestTimer.start(ctx, log.restSeconds, sessionId)
        val prev = previousMax.value[log.exerciseId]
        if (prev != null && log.weight > prev) {
            _events.trySend("🏆 Novo recorde em $exerciseName: ${log.weight.fmtKg()}!")
        }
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

    fun addPhoto(exerciseId: Long, uri: Uri) {
        viewModelScope.launch { savePhoto(repo, exerciseId, uri) }
    }

    fun applySuggestion(group: ExerciseGroup, weight: Double) {
        viewModelScope.launch { dao.setUndoneWeights(sessionId, group.order, weight) }
    }

    fun addExercise(exerciseId: Long) {
        viewModelScope.launch { repo.addExerciseToSession(sessionId, exerciseId) }
    }

    fun createAndAddExercise(name: String) {
        viewModelScope.launch { repo.addExerciseToSession(sessionId, dao.insertExercise(Exercise(name = name.trim()))) }
    }

    fun swapExercise(group: ExerciseGroup, exerciseId: Long) {
        viewModelScope.launch { repo.swapExercise(sessionId, group.order, exerciseId) }
    }

    fun createAndSwap(group: ExerciseGroup, name: String) {
        viewModelScope.launch { repo.swapExercise(sessionId, group.order, dao.insertExercise(Exercise(name = name.trim()))) }
    }

    fun removeGroup(group: ExerciseGroup) {
        viewModelScope.launch { repo.removeGroup(sessionId, group.order) }
    }

    fun adjustRest(deltaSeconds: Int) = RestTimer.adjust(ctx, deltaSeconds)

    fun skipRest() = RestTimer.cancel(ctx)

    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.finishSession(sessionId)
            onDone()
        }
    }

    fun discard(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.discardSession(sessionId)
            onDone()
        }
    }
}

// ===================== Progresso =====================

data class WeekBar(val weekStart: LocalDate, val volume: Double, val count: Int)

class ProgressViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val dao = repo.dao

    val history: StateFlow<List<SessionSummary>?> = dao.observeHistory().asState(this, null)
    val cycle: StateFlow<CycleInfo?> =
        combine(routineCards(dao), dao.observeHistory()) { cards, history -> cycleOf(cards, history) }
            .asState(this, null)
    val body: StateFlow<List<BodyEntry>> = dao.observeBody().asState(this, emptyList())
    val bodyWeight: StateFlow<Double> = repo.bodyWeight.asState(this, Stats.DEFAULT_BODY_WEIGHT)

    /** Volume das últimas 8 semanas (a última é a atual). */
    val weeks: StateFlow<List<WeekBar>> = dao.observeHistory().map { list ->
        val current = Stats.weekStart(LocalDate.now())
        (7 downTo 0).map { back ->
            val start = current.minusWeeks(back.toLong())
            val inWeek = list.filter { Stats.weekStart(Stats.toLocalDate(it.session.startedAt)) == start }
            WeekBar(start, inWeek.sumOf { it.volume }, inWeek.size)
        }
    }.asState(this, emptyList())

    fun saveBody(entry: BodyEntry) {
        viewModelScope.launch { dao.upsertBody(entry) }
    }

    fun deleteBody(id: Long) {
        viewModelScope.launch { dao.deleteBodyById(id) }
    }
}

// ===================== Ajustes =====================

class SettingsViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val prefs = repo.prefs
    val theme: StateFlow<Int> = prefs.theme
    val reminder: StateFlow<ReminderConfig> = prefs.reminder
    val userWeight: StateFlow<Double> = prefs.userWeight

    fun setUserWeight(kg: Double) = prefs.setUserWeight(kg)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _events = Channel<String>(Channel.BUFFERED)
    val events: Flow<String> = _events.receiveAsFlow()

    fun setTheme(mode: Int) = prefs.setTheme(mode)

    fun setReminder(config: ReminderConfig) {
        prefs.setReminder(config)
        Reminders.reschedule(repo.appContext)
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            val msg = runCatching { repo.exportBackup(uri) }.fold(
                onSuccess = { "Backup salvo: ${it.exercises} exercícios, ${it.workouts} treinos e ${it.photos} fotos." },
                onFailure = { "Erro ao salvar o backup: ${it.message}" },
            )
            _busy.value = false
            _events.trySend(msg)
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            val msg = runCatching { repo.importBackup(uri) }.fold(
                onSuccess = { "Backup restaurado: ${it.exercises} exercícios, ${it.workouts} treinos e ${it.photos} fotos." },
                onFailure = { "Erro ao restaurar: ${it.message}" },
            )
            _busy.value = false
            _events.trySend(msg)
        }
    }
}

// ===================== Importar ficha =====================

data class DraftExercise(
    val key: Int,
    val name: String,
    val sets: String,
    val reps: String,
    val weight: String,
    val rest: String,
    val include: Boolean,
    val match: Exercise?,
)

data class DraftRoutine(
    val key: Int,
    val name: String,
    val include: Boolean,
    val exercises: List<DraftExercise>,
)

sealed interface ImportStage {
    data object Idle : ImportStage
    data object Reading : ImportStage
    data object Review : ImportStage
    data class Failed(val message: String) : ImportStage
}

class ImportViewModel(private val repo: TreinoRepository) : ViewModel() {
    private val dao = repo.dao
    private var known: List<Exercise> = emptyList()
    private var nextKey = 0

    private val _stage = MutableStateFlow<ImportStage>(ImportStage.Idle)
    val stage: StateFlow<ImportStage> = _stage.asStateFlow()

    private val _drafts = MutableStateFlow<List<DraftRoutine>>(emptyList())
    val drafts: StateFlow<List<DraftRoutine>> = _drafts.asStateFlow()

    private val _rawText = MutableStateFlow("")
    val rawText: StateFlow<String> = _rawText.asStateFlow()

    fun readImage(uri: Uri) = read { com.meutreino.app.data.TextReader.readImage(repo.appContext, uri) }

    /** Vários prints de uma vez: o texto de todos é lido em sequência. */
    fun readImages(uris: List<Uri>) = read { uris.flatMap { com.meutreino.app.data.TextReader.readImage(repo.appContext, it) } }

    /** Arquivo de fichas (.json): já vem estruturado, sem leitura de texto. */
    fun readFichaFile(uri: Uri) {
        viewModelScope.launch {
            _stage.value = ImportStage.Reading
            try {
                known = dao.getAllExercises()
                val parsed = com.meutreino.app.data.FichaFile.read(repo.appContext, uri)
                _rawText.value = ""
                if (parsed.isEmpty()) {
                    _stage.value = ImportStage.Failed("O arquivo não tem fichas.")
                } else {
                    showDrafts(parsed)
                }
            } catch (e: Exception) {
                _stage.value = ImportStage.Failed("Este não parece um arquivo de fichas do app (${e.message ?: e.javaClass.simpleName}).")
            }
        }
    }

    /** Preenche séries e reps de todos os exercícios marcados. */
    fun applyToAll(sets: String, reps: String) {
        _drafts.value = _drafts.value.map { r ->
            r.copy(exercises = r.exercises.map { e ->
                if (!e.include) e
                else e.copy(
                    sets = sets.ifBlank { e.sets },
                    reps = reps.ifBlank { e.reps },
                )
            })
        }
    }

    fun readPdf(uri: Uri) = read { com.meutreino.app.data.TextReader.readPdf(repo.appContext, uri) }

    fun reset() {
        _stage.value = ImportStage.Idle
        _drafts.value = emptyList()
        _rawText.value = ""
    }

    private fun read(block: suspend () -> List<String>) {
        viewModelScope.launch {
            _stage.value = ImportStage.Reading
            try {
                known = dao.getAllExercises()
                val lines = block()
                _rawText.value = lines.joinToString("\n")
                val parsed = com.meutreino.app.data.WorkoutParser.parse(lines)
                if (parsed.isEmpty()) {
                    _stage.value = ImportStage.Failed(
                        if (lines.isEmpty()) "Não consegui ler nenhum texto. Tente uma foto mais nítida, reta e bem iluminada."
                        else "Li o texto, mas não encontrei exercícios. Confira o texto lido abaixo."
                    )
                    return@launch
                }
                showDrafts(parsed)
            } catch (e: Exception) {
                _stage.value = ImportStage.Failed("Erro ao ler o arquivo: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun showDrafts(parsed: List<com.meutreino.app.data.ParsedRoutine>) {
                _drafts.value = parsed.map { r ->
                    DraftRoutine(
                        key = nextKey++,
                        name = r.name,
                        include = true,
                        exercises = r.exercises.map { e ->
                            DraftExercise(
                                key = nextKey++,
                                name = e.name,
                                sets = (e.sets ?: 3).toString(),
                                reps = e.reps ?: "10",
                                weight = e.weight?.fmtNum() ?: "",
                                rest = (e.restSeconds ?: 90).toString(),
                                include = true,
                                match = com.meutreino.app.data.ExerciseMatcher.bestMatch(e.name, known),
                            )
                        },
                    )
                }
                _stage.value = ImportStage.Review
    }

    fun updateRoutine(key: Int, transform: (DraftRoutine) -> DraftRoutine) {
        _drafts.value = _drafts.value.map { if (it.key == key) transform(it) else it }
    }

    fun updateExercise(routineKey: Int, exKey: Int, transform: (DraftExercise) -> DraftExercise) {
        updateRoutine(routineKey) { r ->
            r.copy(exercises = r.exercises.map { e ->
                if (e.key != exKey) e
                else {
                    val updated = transform(e)
                    if (updated.name != e.name) updated.copy(match = com.meutreino.app.data.ExerciseMatcher.bestMatch(updated.name, known))
                    else updated
                }
            })
        }
    }

    fun removeExercise(routineKey: Int, exKey: Int) {
        updateRoutine(routineKey) { r -> r.copy(exercises = r.exercises.filter { it.key != exKey }) }
    }

    fun confirm(onDone: (Int) -> Unit) {
        val routines = _drafts.value.filter { it.include }.map { r ->
            TreinoRepository.ImportRoutine(
                name = r.name.trim(),
                exercises = r.exercises.filter { it.include && it.name.isNotBlank() }.map { e ->
                    TreinoRepository.ImportExercise(
                        name = e.name.trim(),
                        existingId = e.match?.id,
                        sets = e.sets.toIntOrNull() ?: 3,
                        reps = e.reps.trim(),
                        weight = e.weight.toDecimalOrNull() ?: 0.0,
                        restSeconds = e.rest.toIntOrNull() ?: 90,
                    )
                },
            )
        }
        viewModelScope.launch { onDone(repo.importRoutines(routines)) }
    }
}

// ===================== Fotografar aparelhos =====================

data class PhotoTarget(
    val exercise: Exercise,
    val routineName: String?,
    val photoCount: Int,
    val firstPhoto: String?,
)

class PhotoModeViewModel(
    private val repo: TreinoRepository,
    handle: SavedStateHandle,
) : ViewModel() {
    private val dao = repo.dao
    /** Ficha específica, ou -1 para todas. */
    val routineId: Long = handle.get<Long>("routine") ?: -1L

    val title: StateFlow<String> = dao.observeRoutine(routineId)
        .map { it?.name ?: "Todas as fichas" }
        .asState(this, "")

    /** Aparelhos das fichas na ordem do treino (ou todos, se não houver fichas). */
    val targets: StateFlow<List<PhotoTarget>?> = combine(
        dao.observeExercises(),
        dao.observeAllPhotos(),
        dao.observeAllRoutineExercises(),
        dao.observeRoutines(),
    ) { exercises, photos, links, routines ->
        val byId = exercises.associateBy { it.id }
        val photosBy = photos.groupBy { it.exerciseId }
        val routinePos = routines.withIndex().associate { (i, r) -> r.id to i }
        val routineNames = routines.associate { it.id to it.name }
        val ordered = links
            .filter { routineId <= 0 || it.routineId == routineId }
            .sortedWith(compareBy({ routinePos[it.routineId] ?: 999 }, { it.position }, { it.id }))
        val ids = ordered.map { it.exerciseId }.distinct()
            .ifEmpty { if (routineId <= 0) exercises.map { it.id } else emptyList() }
        ids.mapNotNull { id ->
            val ex = byId[id] ?: return@mapNotNull null
            val p = photosBy[id].orEmpty()
            PhotoTarget(
                exercise = ex,
                routineName = ordered.firstOrNull { it.exerciseId == id }?.let { routineNames[it.routineId] },
                photoCount = p.size,
                firstPhoto = p.firstOrNull()?.path,
            )
        }
    }.asState(this, null)

    fun addPhoto(exerciseId: Long, uri: Uri) {
        viewModelScope.launch { savePhoto(repo, exerciseId, uri) }
    }
}
