package com.meutreino.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TreinoDao {

    // ---------- Exercícios ----------

    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun observeExercises(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observeExercise(id: Long): Flow<Exercise?>

    @Insert
    suspend fun insertExercise(exercise: Exercise): Long

    @Query("UPDATE exercises SET name = :name, muscleGroup = :muscleGroup, notes = :notes WHERE id = :id")
    suspend fun updateExerciseFields(id: Long, name: String, muscleGroup: String, notes: String)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteExerciseById(id: Long)

    // ---------- Fotos ----------

    @Query("SELECT * FROM exercise_photos WHERE exerciseId = :exerciseId ORDER BY createdAt")
    fun observePhotos(exerciseId: Long): Flow<List<ExercisePhoto>>

    @Query("SELECT * FROM exercise_photos ORDER BY createdAt")
    fun observeAllPhotos(): Flow<List<ExercisePhoto>>

    @Query("SELECT * FROM exercise_photos WHERE exerciseId = :exerciseId")
    suspend fun getPhotos(exerciseId: Long): List<ExercisePhoto>

    @Insert
    suspend fun insertPhoto(photo: ExercisePhoto): Long

    @Query("DELETE FROM exercise_photos WHERE id = :id")
    suspend fun deletePhotoById(id: Long)

    // ---------- Fichas ----------

    @Query("SELECT * FROM routines ORDER BY position, id")
    fun observeRoutines(): Flow<List<Routine>>

    @Query("SELECT * FROM routines WHERE id = :id")
    fun observeRoutine(id: Long): Flow<Routine?>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutine(id: Long): Routine?

    @Insert
    suspend fun insertRoutine(routine: Routine): Long

    @Query("UPDATE routines SET name = :name WHERE id = :id")
    suspend fun renameRoutine(id: Long, name: String)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutineById(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM routines")
    suspend fun nextRoutinePosition(): Int

    @Query("SELECT routineId, COUNT(*) AS exerciseCount FROM routine_exercises GROUP BY routineId")
    fun observeRoutineCounts(): Flow<List<RoutineCount>>

    @Query(
        "SELECT re.*, e.name AS exerciseName FROM routine_exercises re " +
            "INNER JOIN exercises e ON e.id = re.exerciseId " +
            "WHERE re.routineId = :routineId ORDER BY re.position, re.id"
    )
    fun observeRoutineEntries(routineId: Long): Flow<List<RoutineEntry>>

    @Query(
        "SELECT re.*, e.name AS exerciseName FROM routine_exercises re " +
            "INNER JOIN exercises e ON e.id = re.exerciseId " +
            "WHERE re.routineId = :routineId ORDER BY re.position, re.id"
    )
    suspend fun getRoutineEntries(routineId: Long): List<RoutineEntry>

    @Insert
    suspend fun insertRoutineExercise(item: RoutineExercise): Long

    @Query("UPDATE routine_exercises SET targetSets = :value WHERE id = :id")
    suspend fun setTargetSets(id: Long, value: Int)

    @Query("UPDATE routine_exercises SET targetReps = :value WHERE id = :id")
    suspend fun setTargetReps(id: Long, value: String)

    @Query("UPDATE routine_exercises SET targetWeight = :value WHERE id = :id")
    suspend fun setTargetWeight(id: Long, value: Double)

    @Query("UPDATE routine_exercises SET restSeconds = :value WHERE id = :id")
    suspend fun setRestSeconds(id: Long, value: Int)

    @Query("UPDATE routine_exercises SET position = :position WHERE id = :id")
    suspend fun setEntryPosition(id: Long, position: Int)

    @Query("DELETE FROM routine_exercises WHERE id = :id")
    suspend fun deleteRoutineExerciseById(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM routine_exercises WHERE routineId = :routineId")
    suspend fun nextEntryPosition(routineId: Long): Int

    // ---------- Treinos (sessões) ----------

    @Query("SELECT * FROM sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveSession(): Flow<WorkoutSession?>

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observeSession(id: Long): Flow<WorkoutSession?>

    @Insert
    suspend fun insertSession(session: WorkoutSession): Long

    @Query("UPDATE sessions SET finishedAt = :finishedAt WHERE id = :id")
    suspend fun setSessionFinished(id: Long, finishedAt: Long)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query(
        "SELECT s.*, COUNT(l.id) AS setCount, COALESCE(SUM(l.weight * l.reps), 0) AS volume " +
            "FROM sessions s LEFT JOIN set_logs l ON l.sessionId = s.id AND l.done = 1 " +
            "WHERE s.finishedAt IS NOT NULL GROUP BY s.id ORDER BY s.startedAt DESC"
    )
    fun observeHistory(): Flow<List<SessionSummary>>

    // ---------- Séries ----------

    @Query(
        "SELECT l.*, e.name AS exerciseName FROM set_logs l " +
            "INNER JOIN exercises e ON e.id = l.exerciseId " +
            "WHERE l.sessionId = :sessionId ORDER BY l.exerciseOrder, l.setNumber"
    )
    fun observeSessionSets(sessionId: Long): Flow<List<SetEntry>>

    @Insert
    suspend fun insertSetLogs(logs: List<SetLog>)

    @Insert
    suspend fun insertSetLog(log: SetLog): Long

    @Query("UPDATE set_logs SET weight = :weight WHERE id = :id")
    suspend fun setLogWeight(id: Long, weight: Double)

    @Query("UPDATE set_logs SET reps = :reps WHERE id = :id")
    suspend fun setLogReps(id: Long, reps: Int)

    @Query("UPDATE set_logs SET done = :done WHERE id = :id")
    suspend fun setLogDone(id: Long, done: Boolean)

    @Query("DELETE FROM set_logs WHERE id = :id")
    suspend fun deleteSetLogById(id: Long)

    @Query("DELETE FROM set_logs WHERE sessionId = :sessionId AND done = 0")
    suspend fun deleteUndoneSets(sessionId: Long)

    @Query("SELECT COUNT(*) FROM set_logs WHERE sessionId = :sessionId AND done = 1")
    suspend fun countDoneSets(sessionId: Long): Int

    @Query(
        "SELECT l.*, s.startedAt AS startedAt FROM set_logs l " +
            "INNER JOIN sessions s ON s.id = l.sessionId " +
            "WHERE l.exerciseId = :exerciseId AND l.done = 1 AND s.finishedAt IS NOT NULL " +
            "ORDER BY s.startedAt DESC, l.setNumber"
    )
    fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseSetHistory>>

    @Query(
        "SELECT l.*, s.startedAt AS startedAt FROM set_logs l " +
            "INNER JOIN sessions s ON s.id = l.sessionId " +
            "WHERE l.exerciseId = :exerciseId AND l.done = 1 AND s.finishedAt IS NOT NULL " +
            "ORDER BY s.startedAt DESC, l.setNumber"
    )
    suspend fun getExerciseHistory(exerciseId: Long): List<ExerciseSetHistory>
}
