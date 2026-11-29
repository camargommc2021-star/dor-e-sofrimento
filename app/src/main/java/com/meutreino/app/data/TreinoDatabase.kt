package com.meutreino.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Exercise::class,
        ExercisePhoto::class,
        Routine::class,
        RoutineExercise::class,
        WorkoutSession::class,
        SetLog::class,
        BodyEntry::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class TreinoDatabase : RoomDatabase() {
    abstract fun dao(): TreinoDao

    companion object {
        /** v1 → v2: tabela de medidas do corpo + biblioteca de exercícios. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `body_entries` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` INTEGER NOT NULL, " +
                        "`weight` REAL, `bodyFat` REAL, `waist` REAL, `chest` REAL, `arm` REAL, `thigh` REAL, " +
                        "`notes` TEXT NOT NULL)"
                )
                ExerciseLibrary.seed(db)
            }
        }

        /** v2 → v3: horário em que cada série foi feita (tempo por exercício). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `set_logs` ADD COLUMN `doneAt` INTEGER")
            }
        }

        fun create(context: Context): TreinoDatabase =
            Room.databaseBuilder(context, TreinoDatabase::class.java, "meu_treino.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        ExerciseLibrary.seed(db)
                    }
                })
                .build()
    }
}
