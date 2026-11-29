package com.meutreino.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Um exercício/aparelho (ex.: "Leg Press 45°"). */
@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String = "",
    val notes: String = "",
)

/** Foto do aparelho. O arquivo fica na pasta interna do app; aqui guardamos só o caminho. */
@Entity(
    tableName = "exercise_photos",
    foreignKeys = [
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("exerciseId")],
)
data class ExercisePhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long,
    val path: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Ficha de treino (Treino A, B, C...). */
@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val position: Int = 0,
)

/** Exercício dentro de uma ficha, com o planejado: séries, reps, carga e descanso. */
@Entity(
    tableName = "routine_exercises",
    foreignKeys = [
        ForeignKey(
            entity = Routine::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routineId"), Index("exerciseId")],
)
data class RoutineExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val position: Int,
    val targetSets: Int = 3,
    val targetReps: String = "10",
    val targetWeight: Double = 0.0,
    val restSeconds: Int = 90,
)

/** Um treino realizado (ou em andamento, quando finishedAt é nulo). */
@Entity(tableName = "sessions")
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long?,
    val routineName: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
)

/** Uma série registrada num treino. */
@Entity(
    tableName = "set_logs",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val exerciseOrder: Int,
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
    val done: Boolean = false,
    val restSeconds: Int = 90,
    /** Quando a série foi marcada como feita. */
    val doneAt: Long? = null,
)

// ---- Resultados de consultas ----

data class RoutineEntry(
    @Embedded val item: RoutineExercise,
    val exerciseName: String,
)

data class RoutineCount(
    val routineId: Long,
    val exerciseCount: Int,
)

data class SessionSummary(
    @Embedded val session: WorkoutSession,
    val setCount: Int,
    val volume: Double,
)

data class SetEntry(
    @Embedded val log: SetLog,
    val exerciseName: String,
)

data class ExerciseSetHistory(
    @Embedded val log: SetLog,
    val startedAt: Long,
)

/** Registro de peso corporal e medidas (campos vazios = não medido). */
@Entity(tableName = "body_entries")
data class BodyEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val weight: Double? = null,
    val bodyFat: Double? = null,
    val waist: Double? = null,
    val chest: Double? = null,
    val arm: Double? = null,
    val thigh: Double? = null,
    val notes: String = "",
)

data class ExerciseMax(
    val exerciseId: Long,
    val maxWeight: Double,
)

data class RoutinePreview(
    val routineId: Long,
    val exerciseName: String,
    val position: Int,
)

/** Séries feitas na última vez em que o exercício foi treinado. */
data class LastTime(
    val date: Long,
    val sets: List<SetLog>,
)
