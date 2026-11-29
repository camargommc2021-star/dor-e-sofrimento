@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.Exercise
import com.meutreino.app.data.RoutineEntry

@Composable
fun RoutineEditScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    vm: RoutineEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val routine by vm.routine.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()

    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(routine?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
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
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (entries.isEmpty()) {
                item(key = "empty") {
                    EmptyState("Ficha vazia", "Adicione os exercícios deste treino na ordem em que você faz.")
                }
            }
            itemsIndexed(entries, key = { _, e -> e.item.id }) { index, entry ->
                RoutineEntryCard(
                    entry = entry,
                    photoPath = photos[entry.item.exerciseId]?.firstOrNull()?.path,
                    isFirst = index == 0,
                    isLast = index == entries.lastIndex,
                    onMoveUp = { vm.move(index, -1) },
                    onMoveDown = { vm.move(index, +1) },
                    onRemove = { vm.remove(entry.item.id) },
                    onOpenExercise = { onOpenExercise(entry.item.exerciseId) },
                    onSets = { vm.setSets(entry.item.id, it) },
                    onReps = { vm.setReps(entry.item.id, it) },
                    onWeight = { vm.setWeight(entry.item.id, it) },
                    onRest = { vm.setRest(entry.item.id, it) },
                )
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
            exercises = exercises,
            addedIds = entries.map { it.item.exerciseId }.toSet(),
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
    isFirst: Boolean,
    isLast: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onOpenExercise: () -> Unit,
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

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PhotoThumb(photoPath, 48.dp, onClick = onOpenExercise)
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
                IconButton(onClick = onMoveUp, enabled = !isFirst) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Subir")
                }
                IconButton(onClick = onMoveDown, enabled = !isLast) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Descer")
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Close, contentDescription = "Tirar da ficha")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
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
                SmallField("Carga (kg)", weight, KeyboardType.Decimal, Modifier.weight(1f)) { text ->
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
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
    )
}

@Composable
private fun ExercisePickerDialog(
    exercises: List<Exercise>,
    addedIds: Set<Long>,
    onPick: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val filtered = if (q.isEmpty()) exercises else exercises.filter { it.name.contains(q, ignoreCase = true) }
    val exactExists = exercises.any { it.name.equals(q, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar exercício") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(60) },
                    label = { Text("Buscar ou criar novo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (q.isNotEmpty() && !exactExists) {
                    TextButton(onClick = {
                        onCreate(q)
                        query = ""
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Criar \"$q\"")
                    }
                }
                if (exercises.isEmpty() && q.isEmpty()) {
                    Text(
                        "Digite o nome do primeiro exercício (ex.: Supino reto).",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it.id }) { ex ->
                        val added = ex.id in addedIds
                        ListItem(
                            headlineContent = { Text(ex.name) },
                            supportingContent = if (ex.muscleGroup.isNotBlank()) {
                                { Text(ex.muscleGroup) }
                            } else null,
                            trailingContent = if (added) {
                                { Icon(Icons.Default.Check, contentDescription = "Já na ficha") }
                            } else null,
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onPick(ex.id) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto") } },
    )
}
