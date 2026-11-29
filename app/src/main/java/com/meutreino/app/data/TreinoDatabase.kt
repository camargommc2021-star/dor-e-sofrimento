package com.meutreino.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Exercise::class,
        ExercisePhoto::class,
        Routine::class,
        RoutineExercise::class,
        WorkoutSession::class,
        SetLog::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TreinoDatabase : RoomDatabase() {
    abstract fun dao(): TreinoDao

    companion object {
        fun create(context: Context): TreinoDatabase =
            Room.databaseBuilder(context, TreinoDatabase::class.java, "meu_treino.db").build()
    }
}
