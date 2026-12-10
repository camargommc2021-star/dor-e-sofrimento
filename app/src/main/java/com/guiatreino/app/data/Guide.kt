package com.guiatreino.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class GuideExercise(
    val id: String,
    val name: String,
    val group: String,
    val muscles: String,
    val steps: List<String>,
    val tips: List<String>,
    /** Foto que já vem no app (pasta assets/fotos), se houver. */
    val photoAsset: String?,
    val videoQuery: String,
    /** Ilustrações do movimento (início e fim), na pasta assets/exemplos. */
    val examples: List<String> = emptyList(),
) {
    val exampleModels: List<String> get() = examples.map { "file:///android_asset/exemplos/$it" }
}

data class FichaItem(val exerciseId: String, val prescription: String)

data class Ficha(val name: String, val focus: String, val items: List<FichaItem>)

data class Guide(val exercises: Map<String, GuideExercise>, val fichas: List<Ficha>, val groups: List<String>) {
    val sortedExercises: List<GuideExercise> by lazy { exercises.values.sortedBy { it.name.lowercase() } }
}

/** Lê o guia (fichas e exercícios) que vem dentro do app. */
object GuideLoader {
    fun load(context: Context): Guide {
        val root = JSONObject(context.assets.open("guia.json").use { it.readBytes().toString(Charsets.UTF_8) })
        val exercises = root.getJSONArray("exercicios").objects().map { o ->
            GuideExercise(
                id = o.getString("id"),
                name = o.getString("nome"),
                group = o.getString("grupo"),
                muscles = o.getString("musculos"),
                steps = o.getJSONArray("passos").strings(),
                tips = o.getJSONArray("dicas").strings(),
                photoAsset = if (o.isNull("foto")) null else o.getString("foto"),
                videoQuery = o.optString("video", o.getString("nome")),
                examples = o.optJSONArray("exemplo")?.strings().orEmpty(),
            )
        }.associateBy { it.id }
        val fichas = root.getJSONArray("fichas").objects().map { f ->
            Ficha(
                name = f.getString("nome"),
                focus = f.optString("foco"),
                items = f.getJSONArray("itens").objects().map { FichaItem(it.getString("exercicio"), it.getString("prescricao")) },
            )
        }
        val groups = root.optJSONArray("grupos")?.strings()
            ?: exercises.values.map { it.group }.distinct()
        return Guide(exercises, fichas, groups)
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
}

/** Uma foto para mostrar: tirada por você (arquivo) ou a que já vem no app. */
data class Photo(val model: Any, val path: String?) {
    val isUser: Boolean get() = path != null
}

/** Fotos que você adiciona, guardadas por exercício. */
class PhotoStore(private val context: Context) {
    private val sp = context.getSharedPreferences("fotos", Context.MODE_PRIVATE)
    private val _photos = MutableStateFlow(readAll())
    val photos: StateFlow<Map<String, List<String>>> = _photos.asStateFlow()

    private fun readAll(): Map<String, List<String>> =
        sp.all.mapNotNull { (k, v) ->
            val list = runCatching { JSONArray(v as String).let { a -> (0 until a.length()).map { a.getString(it) } } }
                .getOrNull()?.filter { File(it).exists() }
            if (list.isNullOrEmpty()) null else k to list
        }.toMap()

    private fun save(id: String, list: List<String>) {
        sp.edit().putString(id, JSONArray(list).toString()).apply()
        _photos.value = _photos.value.toMutableMap().apply { if (list.isEmpty()) remove(id) else put(id, list) }
    }

    suspend fun add(exerciseId: String, uri: Uri): Boolean {
        val path = PhotoStorage.importPhoto(context, uri) ?: return false
        save(exerciseId, _photos.value[exerciseId].orEmpty() + path)
        return true
    }

    /** Troca uma foto pela versão recortada, mantendo a posição. */
    suspend fun replace(exerciseId: String, oldPath: String, uri: Uri): Boolean {
        val path = PhotoStorage.importPhoto(context, uri) ?: return false
        val list = _photos.value[exerciseId].orEmpty()
        save(exerciseId, list.map { if (it == oldPath) path else it }.let { if (oldPath in list) it else it + path })
        PhotoStorage.deleteFile(oldPath)
        return true
    }

    fun delete(exerciseId: String, path: String) {
        save(exerciseId, _photos.value[exerciseId].orEmpty() - path)
        PhotoStorage.deleteFile(path)
    }

    /** Troca todas as fotos (ao restaurar um backup). */
    fun restore(map: Map<String, List<String>>) {
        sp.edit().clear().apply {
            map.forEach { (k, v) -> putString(k, JSONArray(v).toString()) }
        }.apply()
        _photos.value = map
    }

    /** Suas fotos primeiro; depois a que já vem no app. */
    fun photosFor(exercise: GuideExercise, map: Map<String, List<String>>): List<Photo> =
        map[exercise.id].orEmpty().map { Photo(File(it), it) } +
            listOfNotNull(exercise.photoAsset?.let { Photo("file:///android_asset/fotos/$it", null) })
}

/** Preferências simples (ficha escolhida). */
class Settings(context: Context) {
    private val sp = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    var themeMode: Int
        get() = sp.getInt("tema", 0)
        set(value) = sp.edit().putInt("tema", value).apply()

    var selectedTab: Int
        get() = sp.getInt("aba", 0)
        set(value) = sp.edit().putInt("aba", value).apply()

    var selectedFicha: Int
        get() = sp.getInt("ficha", 0)
        set(value) = sp.edit().putInt("ficha", value).apply()
}
