@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.RoutineEntry
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun RoutineEditScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    onOpenPhotoMode: (Long) -> Unit,
    vm: RoutineEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val routine by vm.routine.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val capture = rememberPhotoCapture { id, uri -> vm.addPhoto(id, uri) }

    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    // Lista local para o arrastar ficar fluido; o banco é atualizado ao soltar.
    var local by remember { mutableStateOf(entries) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(entries) { if (!dragging) local = entries }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = local.indexOfFirst { it.item.id == from.key }
        val toIdx = local.indexOfFirst { it.item.id == to.key }
        if (fromIdx >= 0 && toIdx >= 0) {
            local = local.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = routine?.name ?: "",
                subtitle = "${local.size} exercícios · segure ⠿ para reordenar",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { onOpenPhotoMode(vm.routineId) }) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = "Fotografar aparelhos")
                    }
                    IconButton(onClick = { showRename = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Renomear")
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Apagar ficha")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showPicker = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Adicionar exercício") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (local.isEmpty()) {
                item(key = "empty") {
                    EmptyState("Ficha vazia", "Adicione os exercícios deste treino na ordem em que você faz.")
                }
            }
            items(local, key = { it.item.id }) { entry ->
                ReorderableItem(reorderState, key = entry.item.id) { isDragging ->
                    val elevation by animateDpAsState(if (isDragging) 12.dp else 0.dp, label = "elevation")
                    val handle = Modifier.draggableHandle(
                        onDragStarted = {
                            dragging = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragStopped = {
                            dragging = false
                            vm.saveOrder(local.map { it.item.id })
                        },
                    )
                    Surface(shadowElevation = elevation, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                        RoutineEntryCard(
                            entry = entry,
                            photoPath = photos[entry.item.exerciseId]?.firstOrNull()?.path,
                            handleModifier = handle,
                            onRemove = { vm.remove(entry.item.id) },
                            onOpenExercise = { onOpenExercise(entry.item.exerciseId) },
                            onAddPhoto = { capture.camera(entry.item.exerciseId) },
                            onSets = { vm.setSets(entry.item.id, it) },
                            onReps = { vm.setReps(entry.item.id, it) },
                            onWeight = { vm.setWeight(entry.item.id, it) },
                            onRest = { vm.setRest(entry.item.id, it) },
                        )
                    }
                }
            }
        }
    }

    if (showRename) {
        TextInputDialog(
            title = "Renomear ficha",
            label = "Nome",
            initial = routine?.name ?: "",
            onConfirm = {
                showRename = false
                vm.rename(it)
            },
            onDismiss = { showRename = false },
        )
    }
    if (showDelete) {
        ConfirmDialog(
            title = "Apagar ficha?",
            text = "A ficha \"${routine?.name ?: ""}\" será apagada. Os exercícios e o histórico continuam salvos.",
            confirmLabel = "Apagar",
            onConfirm = {
                showDelete = false
                vm.delete(onBack)
            },
            onDismiss = { showDelete = false },
        )
    }
    if (showPicker) {
        ExercisePickerDialog(
            title = "Adicionar exercício",
            exercises = exercises,
            markedIds = entries.map { it.item.exerciseId }.toSet(),
            onPick = { vm.addExercise(it) },
            onCreate = { vm.createAndAddExercise(it) },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun RoutineEntryCard(
    entry: RoutineEntry,
    photoPath: String?,
    handleModifier: Modifier,
    onRemove: () -> Unit,
    onOpenExercise: () -> Unit,
    onAddPhoto: () -> Unit,
    onSets: (Int) -> Unit,
    onReps: (String) -> Unit,
    onWeight: (Double) -> Unit,
    onRest: (Int) -> Unit,
) {
    val item = entry.item
    var sets by remember(item.id) { mutableStateOf(item.targetSets.toString()) }
    var reps by remember(item.id) { mutableStateOf(item.targetReps) }
    var weight by remember(item.id) { mutableStateOf(if (item.targetWeight == 0.0) "" else item.targetWeight.fmtNum()) }
    var rest by remember(item.id) { mutableStateOf(item.restSeconds.toString()) }

    Column(Modifier.padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {}, modifier = handleModifier) {
                Icon(Icons.Default.DragIndicator, contentDescription = "Arrastar para reordenar")
            }
            PhotoThumb(
                photoPath,
                52.dp,
                onClick = if (photoPath != null) onOpenExercise else onAddPhoto,
                emptyIcon = Icons.Default.AddAPhoto,
                emptyTint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                entry.exerciseName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenExercise),
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Tirar da ficha")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
            SmallField("Séries", sets, KeyboardType.Number, Modifier.weight(1f)) { text ->
                sets = sanitizeInt(text, 2)
                sets.toIntOrNull()?.takeIf { it in 1..20 }?.let(onSets)
            }
            SmallField("Reps", reps, KeyboardType.Text, Modifier.weight(1f)) { text ->
                reps = text.take(7)
                onReps(reps.trim())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            SmallField("Carga inicial (kg)", weight, KeyboardType.Decimal, Modifier.weight(1f)) { text ->
                weight = sanitizeDecimal(text)
                onWeight(weight.toDecimalOrNull() ?: 0.0)
            }
            SmallField("Descanso (s)", rest, KeyboardType.Number, Modifier.weight(1f)) { text ->
                rest = sanitizeInt(text, 3)
                onRest(rest.toIntOrNull() ?: 0)
            }
        }
    }
}

@Composable
private fun SmallField(
    label: String,
    value: String,
    keyboardType: KeyboardType,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
    )
}
