package com.guiatreino.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(val fichas: Int, val photos: Int, val customs: Int)

/**
 * Backup completo em um arquivo .zip: suas fotos, suas fichas e seus exercícios.
 * Serve para trocar de celular: exporte aqui e restaure no novo.
 */
object Backup {
    private const val DATA = "guia-do-treino.json"
    private const val PHOTOS = "fotos/"

    suspend fun export(context: Context, uri: Uri, library: Library, photos: PhotoStore): BackupResult =
        withContext(Dispatchers.IO) {
            val map = photos.photos.value
            val photosJson = JSONObject()
            map.forEach { (exId, paths) -> photosJson.put(exId, JSONArray(paths.map { File(it).name })) }
            val root = JSONObject()
                .put("app", "guia-do-treino")
                .put("versao", 1)
                .put("criadoEm", System.currentTimeMillis())
                .put("fichas", Library.fichasToJson(library.userFichas))
                .put("exercicios", Library.customsToJson(library.customExercises))
                .put("fotos", photosJson)

            val out = context.contentResolver.openOutputStream(uri) ?: error("Não foi possível criar o arquivo")
            var count = 0
            ZipOutputStream(BufferedOutputStream(out)).use { zip ->
                zip.putNextEntry(ZipEntry(DATA))
                zip.write(root.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                map.values.flatten().distinct().forEach { path ->
                    val f = File(path)
                    if (f.exists()) {
                        zip.putNextEntry(ZipEntry(PHOTOS + f.name))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                        count++
                    }
                }
            }
            BackupResult(library.userFichas.size, count, library.customExercises.size)
        }

    /** Substitui fichas, exercícios próprios e fotos pelos do backup. */
    suspend fun restore(context: Context, uri: Uri, library: Library, photos: PhotoStore): BackupResult {
        val parsed = withContext(Dispatchers.IO) {
            val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
            var json: String? = null
            val input = context.contentResolver.openInputStream(uri) ?: error("Não foi possível abrir o arquivo")
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (name == DATA) {
                        json = zip.readBytes().toString(Charsets.UTF_8)
                    } else if (name.startsWith(PHOTOS) && !entry.isDirectory) {
                        val safe = File(name).name // impede caminhos fora da pasta
                        if (safe.isNotBlank()) File(photosDir, safe).outputStream().use { zip.copyTo(it) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val root = JSONObject(json ?: error("Este arquivo não é um backup do Guia do Treino"))
            if (root.optString("app") != "guia-do-treino") error("Este arquivo não é um backup do Guia do Treino")

            val fichas = Library.fichasFromJson(root.optJSONArray("fichas") ?: JSONArray())
            val customs = Library.customsFromJson(root.optJSONArray("exercicios") ?: JSONArray())
            val photosJson = root.optJSONObject("fotos") ?: JSONObject()
            val map = mutableMapOf<String, List<String>>()
            photosJson.keys().forEach { exId ->
                val arr = photosJson.getJSONArray(exId)
                val paths = (0 until arr.length()).map { File(photosDir, File(arr.getString(it)).name) }
                    .filter { it.exists() }
                    .map { it.absolutePath }
                if (paths.isNotEmpty()) map[exId] = paths
            }
            Triple(fichas, customs, map)
        }
        val (fichas, customs, map) = parsed
        library.restore(fichas, customs)
        photos.restore(map)
        return BackupResult(fichas.size, map.values.sumOf { it.size }, customs.size)
    }
}
