@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.meutreino.app.data.Exercise
import com.meutreino.app.data.ExerciseLibrary
import com.meutreino.app.data.ExercisePhoto
import com.meutreino.app.data.PhotoStorage
import java.io.File

@Composable
fun ExerciseDetailScreen(
    onBack: () -> Unit,
    vm: ExerciseDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val exercise by vm.exercise.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val savingPhoto by vm.savingPhoto.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var showDelete by remember { mutableStateOf(false) }
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (ok && uri != null) vm.addPhoto(Uri.parse(uri))
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.addPhoto(uri)
    }
    val openCamera: () -> Unit = {
        val uri = PhotoStorage.newCameraUri(context)
        pendingCameraUri = uri.toString()
        try {
            cameraLauncher.launch(uri)
        } catch (e: ActivityNotFoundException) {
            pendingCameraUri = null
            Toast.makeText(context, "Nenhum app de câmera encontrado", Toast.LENGTH_SHORT).show()
        }
    }
    val openGallery: () -> Unit = {
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = exercise?.name ?: "",
                subtitle = exercise?.muscleGroup?.takeIf { it.isNotBlank() },
                onBack = onBack,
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "photos") {
                PhotoHero(
                    photos = photos,
                    saving = savingPhoto,
                    onOpen = { viewerIndex = it },
                    onCamera = openCamera,
                    onGallery = openGallery,
                )
            }

            stats?.let { s ->
                item(key = "stats") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(s.maxWeight.fmtKg(), "recorde", Icons.Default.EmojiEvents, Modifier.weight(1f), accent = Brand.Gold)
                        StatTile(s.best1Rm.fmtNum(), "1RM estimado", Icons.Default.Bolt, Modifier.weight(1f), accent = MaterialTheme.colorScheme.primary)
                        StatTile("${s.sessions}", if (s.sessions == 1) "treino" else "treinos", Icons.Default.Repeat, Modifier.weight(1f), accent = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }

            item(key = "fields") { ExerciseFields(ex, onSave = { n, g, o -> vm.save(n, g, o) }) }

            if (history.size >= 2) {
                item(key = "chart") {
                    val values = history.reversed().map { it.maxWeight }.takeLast(20)
                    AppCard {
                        Column(Modifier.padding(16.dp)) {
                            Text("Evolução da carga máxima", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${values.first().fmtKg()} → ${values.last().fmtKg()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            LineChart(values, Modifier.fillMaxWidth().height(140.dp))
                        }
                    }
                }
            }

            item(key = "historyTitle") { SectionHeader("Histórico") }
            if (history.isEmpty()) {
                item(key = "historyEmpty") {
                    Text(
                        "Ainda sem registros. Finalize um treino com este exercício para ver a evolução.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(history, key = { it.sessionId }) { day ->
                val isRecord = stats?.maxWeight == day.maxWeight && day.maxWeight > 0
                HistoryDayRow(day, isRecord)
            }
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

/** Foto grande do aparelho no topo (deslize para ver as outras). */
@Composable
private fun PhotoHero(
    photos: List<ExercisePhoto>,
    saving: Boolean,
    onOpen: (Int) -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
) {
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            if (photos.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .clickable(onClick = onCamera),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Brand.Gradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Fotografe o aparelho", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "e a regulagem, para achar fácil na academia",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val pager = rememberPagerState { photos.size }
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    val photo = photos.getOrNull(page)
                    if (photo != null) {
                        AsyncImage(
                            model = File(photo.path),
                            contentDescription = "Foto do aparelho",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { onOpen(page) },
                        )
                    }
                }
                // Sombra embaixo para os indicadores
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f))))
                )
                if (photos.size > 1) {
                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        repeat(photos.size) { i ->
                            Box(
                                Modifier
                                    .size(if (i == pager.currentPage) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.5f))
                            )
                        }
                    }
                }
                Text(
                    "Toque para ampliar",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                )
            }
            if (saving) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(color = Color.White) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onCamera, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Câmera")
            }
            FilledTonalButton(onClick = onGallery, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Galeria")
            }
        }
    }
}

@Composable
private fun ExerciseFields(exercise: Exercise, onSave: (String, String, String) -> Unit) {
    var name by remember(exercise.id) { mutableStateOf(exercise.name) }
    var group by remember(exercise.id) { mutableStateOf(exercise.muscleGroup) }
    var notes by remember(exercise.id) { mutableStateOf(exercise.notes) }
    val caps = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(60)
                    onSave(name, group, notes)
                },
                label = { Text("Nome") },
                isError = name.isBlank(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = caps,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Grupo muscular", style = MaterialTheme.typography.labelLarge)
            FlowRowChips(ExerciseLibrary.groups, selected = group) {
                group = if (group == it) "" else it
                onSave(name, group, notes)
            }
            OutlinedTextField(
                value = notes,
                onValueChange = {
                    notes = it.take(500)
                    onSave(name, group, notes)
                },
                label = { Text("Observações (ex.: banco no furo 4)") },
                leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null) },
                minLines = 2,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = caps,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HistoryDayRow(day: HistoryDay, isRecord: Boolean) {
    AppCard {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(56.dp)) {
                Text(formatShortDate(day.date), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(
                    formatFullDate(day.date).takeLast(4),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    day.best?.let { best ->
                        Text("${best.weight.fmtKg()} × ${best.reps}", style = MaterialTheme.typography.titleSmall)
                    }
                    if (isRecord) {
                        Spacer(Modifier.width(8.dp))
                        Pill("Recorde", color = Brand.Gold, icon = Icons.Default.EmojiEvents)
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
}
