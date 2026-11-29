package com.meutreino.app.data

import androidx.sqlite.db.SupportSQLiteDatabase

/** Exercícios mais comuns já cadastrados, para não digitar tudo do zero. */
object ExerciseLibrary {

    val groups = listOf("Peito", "Costas", "Ombros", "Bíceps", "Tríceps", "Pernas", "Glúteos", "Panturrilha", "Abdômen", "Cardio")

    private val exercises: List<Pair<String, String>> = listOf(
        "Supino reto (barra)" to "Peito",
        "Supino reto (halteres)" to "Peito",
        "Supino inclinado (halteres)" to "Peito",
        "Supino inclinado (barra)" to "Peito",
        "Supino declinado" to "Peito",
        "Supino máquina" to "Peito",
        "Crucifixo (halteres)" to "Peito",
        "Crossover (polia)" to "Peito",
        "Peck deck (voador)" to "Peito",
        "Flexão de braço" to "Peito",

        "Puxada frontal (pulley)" to "Costas",
        "Remada baixa (triângulo)" to "Costas",
        "Remada curvada (barra)" to "Costas",
        "Remada unilateral (serrote)" to "Costas",
        "Remada cavalinho" to "Costas",
        "Remada máquina" to "Costas",
        "Barra fixa" to "Costas",
        "Pulldown (braço reto)" to "Costas",
        "Levantamento terra" to "Costas",
        "Hiperextensão lombar" to "Costas",

        "Desenvolvimento (halteres)" to "Ombros",
        "Desenvolvimento máquina" to "Ombros",
        "Elevação lateral" to "Ombros",
        "Elevação lateral na polia" to "Ombros",
        "Elevação frontal" to "Ombros",
        "Crucifixo inverso" to "Ombros",
        "Face pull" to "Ombros",
        "Encolhimento" to "Ombros",

        "Rosca direta (barra)" to "Bíceps",
        "Rosca alternada" to "Bíceps",
        "Rosca martelo" to "Bíceps",
        "Rosca Scott" to "Bíceps",
        "Rosca na polia" to "Bíceps",
        "Rosca concentrada" to "Bíceps",

        "Tríceps pulley (corda)" to "Tríceps",
        "Tríceps pulley (barra)" to "Tríceps",
        "Tríceps testa" to "Tríceps",
        "Tríceps francês" to "Tríceps",
        "Tríceps coice" to "Tríceps",
        "Mergulho no banco" to "Tríceps",
        "Paralelas" to "Tríceps",

        "Agachamento livre" to "Pernas",
        "Agachamento no Smith" to "Pernas",
        "Leg press 45°" to "Pernas",
        "Hack squat" to "Pernas",
        "Cadeira extensora" to "Pernas",
        "Mesa flexora" to "Pernas",
        "Cadeira flexora" to "Pernas",
        "Stiff" to "Pernas",
        "Afundo (passada)" to "Pernas",
        "Agachamento búlgaro" to "Pernas",
        "Cadeira adutora" to "Pernas",

        "Elevação pélvica" to "Glúteos",
        "Cadeira abdutora" to "Glúteos",
        "Glúteo na polia (coice)" to "Glúteos",

        "Panturrilha em pé" to "Panturrilha",
        "Panturrilha sentado" to "Panturrilha",
        "Panturrilha no leg press" to "Panturrilha",

        "Abdominal supra" to "Abdômen",
        "Abdominal na polia" to "Abdômen",
        "Prancha" to "Abdômen",
        "Elevação de pernas" to "Abdômen",
        "Abdominal oblíquo" to "Abdômen",

        "Esteira" to "Cardio",
        "Bicicleta ergométrica" to "Cardio",
        "Elíptico" to "Cardio",
        "Escada" to "Cardio",
    )

    /** Insere só os que ainda não existem (pelo nome). */
    fun seed(db: SupportSQLiteDatabase) {
        exercises.forEach { (name, group) ->
            db.execSQL(
                "INSERT INTO exercises (name, muscleGroup, notes) " +
                    "SELECT ?, ?, '' WHERE NOT EXISTS (SELECT 1 FROM exercises WHERE name = ? COLLATE NOCASE)",
                arrayOf<Any?>(name, group, name),
            )
        }
    }
}
