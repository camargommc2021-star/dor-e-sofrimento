package com.guiatreino.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Exercício criado por você (que não está na biblioteca). */
data class CustomExercise(val id: String, val name: String, val group: String)

/**
 * Biblioteca do app = exercícios que já vêm no app + os seus,
 * e as suas fichas (salvas no celular, editáveis).
 */
class Library(context: Context, private val base: Guide) {
    private val fichasFile = File(context.filesDir, "fichas.json")
    private val customFile = File(context.filesDir, "exercicios_proprios.json")

    private var customs: List<CustomExercise> = readCustoms()
    private var fichas: List<Ficha> = readFichas() ?: base.fichas

    init {
        // Padrão novo: 3 × 15 vira 3 × 15/12/10 (uma vez só, sem mexer no cardio)
        val prefs = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("padrao_15_12_10", false)) {
            if (fichasFile.exists()) {
                fichas = fichas.map { f ->
                    f.copy(items = f.items.map { if (it.prescription == "3 × 15") it.copy(prescription = "3 × 15/12/10") else it })
                }
                fichasFile.writeText(fichasToJson(fichas).toString())
            }
            prefs.edit().putBoolean("padrao_15_12_10", true).apply()
        }
    }

    private val _guide = MutableStateFlow(build())
    val guide: StateFlow<Guide> = _guide.asStateFlow()

    val customExercises: List<CustomExercise> get() = customs
    val userFichas: List<Ficha> get() = fichas

    private fun build(): Guide {
        val all = base.exercises.toMutableMap()
        customs.forEach { c ->
            all[c.id] = GuideExercise(
                id = c.id, name = c.name, group = c.group, muscles = "",
                steps = emptyList(), tips = emptyList(), photoAsset = null,
                videoQuery = "${c.name} execução correta",
            )
        }
        val groups = base.groups + customs.map { it.group }.distinct().filter { it !in base.groups }
        return Guide(all, fichas, groups)
    }

    private fun publish() {
        _guide.value = build()
        fichasFile.writeText(fichasToJson(fichas).toString())
        customFile.writeText(customsToJson(customs).toString())
    }

    // ---------------- Fichas ----------------

    fun addFichas(new: List<Ficha>, replace: Boolean) {
        fichas = if (replace) new else fichas + new
        publish()
    }

    fun deleteFicha(index: Int) {
        fichas = fichas.filterIndexed { i, _ -> i != index }
        publish()
    }

    fun renameFicha(index: Int, name: String) {
        fichas = fichas.mapIndexed { i, f -> if (i == index) f.copy(name = name) else f }
        publish()
    }

    /** Muda as séries de um exercício da ficha (ex.: "3 × 15/12/10"). */
    fun updatePrescription(fichaIndex: Int, itemIndex: Int, prescription: String) {
        fichas = fichas.mapIndexed { i, f ->
            if (i != fichaIndex) f
            else f.copy(items = f.items.mapIndexed { j, it -> if (j == itemIndex) it.copy(prescription = prescription) else it })
        }
        publish()
    }

    /** Aplica o mesmo esquema de séries a todos os exercícios da ficha (menos cardio por tempo). */
    fun applyPrescriptionToAll(fichaIndex: Int, prescription: String) {
        fichas = fichas.mapIndexed { i, f ->
            if (i != fichaIndex) f
            else f.copy(items = f.items.map { if (Series.isTimed(it.prescription)) it else it.copy(prescription = prescription) })
        }
        publish()
    }

    // ---------------- Exercícios próprios ----------------

    /** Cria um exercício novo (ou devolve um seu com o mesmo nome). */
    fun addCustom(name: String, group: String = "Meus exercícios"): String {
        customs.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return it.id }
        val id = "meu_" + System.currentTimeMillis() + "_" + customs.size
        customs = customs + CustomExercise(id, name.trim(), group)
        publish()
        return id
    }

    /** Usado ao restaurar um backup. */
    fun restore(newFichas: List<Ficha>, newCustoms: List<CustomExercise>) {
        fichas = newFichas
        customs = newCustoms
        publish()
    }

    // ---------------- Leitura / escrita ----------------

    private fun readFichas(): List<Ficha>? =
        runCatching { if (fichasFile.exists()) fichasFromJson(JSONArray(fichasFile.readText())) else null }.getOrNull()

    private fun readCustoms(): List<CustomExercise> =
        runCatching { if (customFile.exists()) customsFromJson(JSONArray(customFile.readText())) else emptyList() }
            .getOrDefault(emptyList())

    companion object {
        fun fichasToJson(list: List<Ficha>): JSONArray = JSONArray().apply {
            list.forEach { f ->
                put(
                    JSONObject().put("nome", f.name).put("foco", f.focus).put("itens", JSONArray().apply {
                        f.items.forEach { put(JSONObject().put("exercicio", it.exerciseId).put("prescricao", it.prescription)) }
                    })
                )
            }
        }

        fun fichasFromJson(a: JSONArray): List<Ficha> = (0 until a.length()).map { i ->
            val f = a.getJSONObject(i)
            val items = f.getJSONArray("itens")
            Ficha(
                name = f.getString("nome"),
                focus = f.optString("foco"),
                items = (0 until items.length()).map { j ->
                    val it = items.getJSONObject(j)
                    FichaItem(it.getString("exercicio"), it.optString("prescricao"))
                },
            )
        }

        fun customsToJson(list: List<CustomExercise>): JSONArray = JSONArray().apply {
            list.forEach { put(JSONObject().put("id", it.id).put("nome", it.name).put("grupo", it.group)) }
        }

        fun customsFromJson(a: JSONArray): List<CustomExercise> = (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            CustomExercise(o.getString("id"), o.getString("nome"), o.optString("grupo", "Meus exercícios"))
        }
    }
}
