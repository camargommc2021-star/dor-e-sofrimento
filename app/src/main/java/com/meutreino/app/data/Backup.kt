package com.meutreino.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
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

data class BackupSummary(val exercises: Int, val workouts: Int, val photos: Int)

/**
 * Backup em um único arquivo .zip com os dados (dados.json) e as fotos.
 * O usuário escolhe onde salvar: Downloads, Google Drive etc.
 */
object Backup {
    private const val DATA_FILE = "dados.json"
    private const val PHOTOS_DIR = "photos/"

    suspend fun export(context: Context, dao: TreinoDao, uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val exercises = dao.getAllExercises()
        val photos = dao.getAllPhotos()
        val routines = dao.getAllRoutines()
        val routineExercises = dao.getAllRoutineExercises()
        val sessions = dao.getAllSessions()
        val setLogs = dao.getAllSetLogs()
        val body = dao.getAllBody()

        val root = JSONObject()
            .put("app", "dor-e-sofrimento")
            .put("version", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("exercises", JSONArray().apply {
                exercises.forEach {
                    put(JSONObject().put("id", it.id).put("name", it.name).put("muscleGroup", it.muscleGroup).put("notes", it.notes))
                }
            })
            .put("photos", JSONArray().apply {
                photos.forEach {
                    put(JSONObject().put("id", it.id).put("exerciseId", it.exerciseId).put("file", File(it.path).name).put("createdAt", it.createdAt))
                }
            })
            .put("routines", JSONArray().apply {
                routines.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("position", it.position)) }
            })
            .put("routineExercises", JSONArray().apply {
                routineExercises.forEach {
                    put(
                        JSONObject().put("id", it.id).put("routineId", it.routineId).put("exerciseId", it.exerciseId)
                            .put("position", it.position).put("targetSets", it.targetSets).put("targetReps", it.targetReps)
                            .put("targetWeight", it.targetWeight).put("restSeconds", it.restSeconds)
                    )
                }
            })
            .put("sessions", JSONArray().apply {
                sessions.forEach {
                    put(
                        JSONObject().put("id", it.id).put("routineId", it.routineId ?: JSONObject.NULL)
                            .put("routineName", it.routineName).put("startedAt", it.startedAt)
                            .put("finishedAt", it.finishedAt ?: JSONObject.NULL)
                    )
                }
            })
            .put("setLogs", JSONArray().apply {
                setLogs.forEach {
                    put(
                        JSONObject().put("id", it.id).put("sessionId", it.sessionId).put("exerciseId", it.exerciseId)
                            .put("exerciseOrder", it.exerciseOrder).put("setNumber", it.setNumber).put("weight", it.weight)
                            .put("reps", it.reps).put("done", it.done).put("restSeconds", it.restSeconds)
                            .put("doneAt", it.doneAt ?: JSONObject.NULL)
                    )
                }
            })
            .put("body", JSONArray().apply {
                body.forEach {
                    put(
                        JSONObject().put("id", it.id).put("date", it.date)
                            .put("weight", it.weight ?: JSONObject.NULL).put("bodyFat", it.bodyFat ?: JSONObject.NULL)
                            .put("waist", it.waist ?: JSONObject.NULL).put("chest", it.chest ?: JSONObject.NULL)
                            .put("arm", it.arm ?: JSONObject.NULL).put("thigh", it.thigh ?: JSONObject.NULL)
                            .put("notes", it.notes)
                    )
                }
            })

        val output = context.contentResolver.openOutputStream(uri) ?: error("Não foi possível criar o arquivo")
        var photoCount = 0
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_FILE))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            photos.forEach { photo ->
                val file = File(photo.path)
                if (file.exists()) {
                    zip.putNextEntry(ZipEntry(PHOTOS_DIR + file.name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    photoCount++
                }
            }
        }
        BackupSummary(exercises.size, sessions.count { it.finishedAt != null }, photoCount)
    }

    /** Substitui TODOS os dados do app pelos do backup. */
    suspend fun import(context: Context, db: TreinoDatabase, uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "import").apply {
            deleteRecursively()
            mkdirs()
        }
        var json: String? = null
        val input = context.contentResolver.openInputStream(uri) ?: error("Não foi possível abrir o arquivo")
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name == DATA_FILE) {
                    json = zip.readBytes().toString(Charsets.UTF_8)
                } else if (name.startsWith(PHOTOS_DIR) && !entry.isDirectory) {
                    val safeName = File(name).name // impede caminhos maliciosos
                    if (safeName.isNotBlank()) File(tmp, safeName).outputStream().use { zip.copyTo(it) }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val root = JSONObject(json ?: error("Este arquivo não é um backup do app"))
        if (root.optString("app") != "dor-e-sofrimento") error("Este arquivo não é um backup do app")

        val photosDir = File(context.filesDir, "photos").apply { mkdirs() }

        val exercises = root.getJSONArray("exercises").objects().map {
            Exercise(it.getLong("id"), it.getString("name"), it.optString("muscleGroup"), it.optString("notes"))
        }
        val photos = root.getJSONArray("photos").objects().mapNotNull {
            val fileName = File(it.getString("file")).name
            if (!File(tmp, fileName).exists()) return@mapNotNull null
            ExercisePhoto(it.getLong("id"), it.getLong("exerciseId"), File(photosDir, fileName).absolutePath, it.getLong("createdAt"))
        }
        val routines = root.getJSONArray("routines").objects().map {
            Routine(it.getLong("id"), it.getString("name"), it.optInt("position"))
        }
        val routineExercises = root.getJSONArray("routineExercises").objects().map {
            RoutineExercise(
                id = it.getLong("id"), routineId = it.getLong("routineId"), exerciseId = it.getLong("exerciseId"),
                position = it.optInt("position"), targetSets = it.optInt("targetSets", 3),
                targetReps = it.optString("targetReps", "10"), targetWeight = it.optDouble("targetWeight", 0.0),
                restSeconds = it.optInt("restSeconds", 90),
            )
        }
        val sessions = root.getJSONArray("sessions").objects().map {
            WorkoutSession(
                id = it.getLong("id"), routineId = it.longOrNull("routineId"), routineName = it.getString("routineName"),
                startedAt = it.getLong("startedAt"), finishedAt = it.longOrNull("finishedAt"),
            )
        }
        val setLogs = root.getJSONArray("setLogs").objects().map {
            SetLog(
                id = it.getLong("id"), sessionId = it.getLong("sessionId"), exerciseId = it.getLong("exerciseId"),
                exerciseOrder = it.getInt("exerciseOrder"), setNumber = it.getInt("setNumber"),
                weight = it.getDouble("weight"), reps = it.getInt("reps"), done = it.getBoolean("done"),
                restSeconds = it.optInt("restSeconds", 90),
                doneAt = if (it.has("doneAt")) it.longOrNull("doneAt") else null,
            )
        }
        val body = (root.optJSONArray("body") ?: JSONArray()).objects().map {
            BodyEntry(
                id = it.getLong("id"), date = it.getLong("date"),
                weight = it.doubleOrNull("weight"), bodyFat = it.doubleOrNull("bodyFat"),
                waist = it.doubleOrNull("waist"), chest = it.doubleOrNull("chest"),
                arm = it.doubleOrNull("arm"), thigh = it.doubleOrNull("thigh"),
                notes = it.optString("notes"),
            )
        }

        val dao = db.dao()
        db.withTransaction {
            dao.deleteAllSetLogs()
            dao.deleteAllSessions()
            dao.deleteAllRoutineExercises()
            dao.deleteAllRoutines()
            dao.deleteAllPhotos()
            dao.deleteAllExercises()
            dao.deleteAllBody()
            dao.insertExercises(exercises)
            dao.insertPhotos(photos)
            dao.insertRoutines(routines)
            dao.insertRoutineExercises(routineExercises)
            dao.insertSessions(sessions)
            dao.insertAllSetLogs(setLogs)
            dao.insertBodyEntries(body)
        }

        // Troca os arquivos de foto
        photosDir.listFiles()?.forEach { it.delete() }
        tmp.listFiles()?.forEach { file ->
            file.copyTo(File(photosDir, file.name), overwrite = true)
            file.delete()
        }
        BackupSummary(exercises.size, sessions.count { it.finishedAt != null }, photos.size)
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
    private fun JSONObject.doubleOrNull(key: String): Double? = if (isNull(key)) null else getDouble(key)
}
