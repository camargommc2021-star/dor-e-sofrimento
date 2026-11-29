@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.Exercise
import com.meutreino.app.data.PhotoStorage

@Composable
fun ExerciseDetailScreen(
    onBack: () -> Unit,
    vm: ExerciseDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val exercise by vm.exercise.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val savingPhoto by vm.savingPhoto.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var showDelete by remember { mutableStateOf(false) }
    // Guarda o endereço do arquivo da câmera mesmo se a Activity for recriada
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (ok && uri != null) vm.addPhoto(Uri.parse(uri))
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.addPhoto(uri)
    }

    val openCamera = {
        val uri = PhotoStorage.newCameraUri(context)
        pendingCameraUri = uri.toString()
        try {
            cameraLauncher.launch(uri)
        } catch (e: ActivityNotFoundException) {
            pendingCameraUri = null
            Toast.makeText(context, "Nenhum app de câmera encontrado", Toast.LENGTH_SHORT).show()
        }
    }
    val openGallery = {
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(exercise?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Apagar exercício")
                    }
                },
            )
        },
    ) { padding ->
        val ex = exercise ?: return@Scaffold
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "fields") { ExerciseFields(ex, onSave = { n, g, o -> vm.save(n, g, o) }) }

            item(key = "photosTitle") { SectionTitle("Fotos do aparelho") }
            item(key = "photos") {
                if (photos.isEmpty() && !savingPhoto) {
                    Text(
                        "Tire uma foto do aparelho (e da regulagem, se quiser) para achar fácil na academia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(photos, key = { _, p -> p.id }) { index, photo ->
                            PhotoThumb(photo.path, 120.dp, onClick = { viewerIndex = index })
                        }
                        if (savingPhoto) {
                            item(key = "saving") {
                                Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                    }
                }
            }
            item(key = "photoButtons") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = openCamera, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Câmera")
                    }
                    OutlinedButton(onClick = openGallery, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Galeria")
                    }
                }
            }

            item(key = "historyTitle") { SectionTitle("Histórico") }
            if (history.isEmpty()) {
                item(key = "historyEmpty") {
                    Text(
                        "Ainda sem registros. Finalize um treino com este exercício para ver a evolução.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (history.size >= 2) {
                item(key = "chart") { ProgressChart(history) }
            }
            items(history, key = { it.sessionId }) { day -> HistoryDayRow(day) }
        }
    }

    viewerIndex?.let { index ->
        PhotoViewerDialog(
            photos = photos,
            initialIndex = index,
            onDelete = { vm.deletePhoto(it) },
            onDismiss = { viewerIndex = null },
        )
    }

    if (showDelete) {
        ConfirmDialog(
            title = "Apagar exercício?",
            text = "\"${exercise?.name ?: ""}\" sai de todas as fichas, e as fotos e o histórico dele serão apagados.",
            confirmLabel = "Apagar",
            onConfirm = {
                showDelete = false
                vm.delete(onBack)
            },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ExerciseFields(exercise: Exercise, onSave: (String, String, String) -> Unit) {
    var name by remember(exercise.id) { mutableStateOf(exercise.name) }
    var group by remember(exercise.id) { mutableStateOf(exercise.muscleGroup) }
    var notes by remember(exercise.id) { mutableStateOf(exercise.notes) }
    val caps = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it.take(60)
                onSave(name, group, notes)
            },
            label = { Text("Nome") },
            isError = name.isBlank(),
            singleLine = true,
            keyboardOptions = caps,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = group,
            onValueChange = {
                group = it.take(40)
                onSave(name, group, notes)
            },
            label = { Text("Grupo muscular (opcional)") },
            singleLine = true,
            keyboardOptions = caps,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = notes,
            onValueChange = {
                notes = it.take(500)
                onSave(name, group, notes)
            },
            label = { Text("Observações (ex.: banco no furo 4)") },
            minLines = 2,
            keyboardOptions = caps,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HistoryDayRow(day: HistoryDay) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatShortDate(day.date), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                day.best?.let { best ->
                    Text("Melhor: ${best.weight.fmtKg()} × ${best.reps}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                day.sets.joinToString("  ·  ") { "${it.weight.fmtNum()}×${it.reps}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Gráfico simples da carga máxima por treino (últimos 20). */
@Composable
private fun ProgressChart(history: List<HistoryDay>) {
    val values = history.reversed().map { it.maxWeight }.takeLast(20)
    if (values.size < 2) return
    val lineColor = MaterialTheme.colorScheme.primary
    val baseColor = MaterialTheme.colorScheme.outlineVariant

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Evolução da carga máxima", style = MaterialTheme.typography.labelLarge)
            Text(
                "${values.first().fmtKg()} → ${values.last().fmtKg()}   (recorde: ${values.max().fmtKg()})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val pad = 6.dp.toPx()
                val minV = values.min()
                val maxV = values.max()
                val range = if (maxV - minV > 0) maxV - minV else 1.0
                val w = size.width - 2 * pad
                val h = size.height - 2 * pad
                val stepX = w / (values.size - 1)
                val points = values.mapIndexed { i, v ->
                    val ratio = if (maxV == minV) 0.5f else ((v - minV) / range).toFloat()
                    Offset(pad + i * stepX, pad + (1f - ratio) * h)
                }
                drawLine(baseColor, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                for (i in 0 until points.size - 1) {
                    drawLine(lineColor, points[i], points[i + 1], 3.dp.toPx(), cap = StrokeCap.Round)
                }
                points.forEach { drawCircle(lineColor, 4.dp.toPx(), it) }
            }
        }
    }
}
