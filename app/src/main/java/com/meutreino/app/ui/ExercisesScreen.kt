@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.meutreino.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.ExerciseLibrary

@Composable
fun ExercisesScreen(
    onTab: (MainTab) -> Unit,
    onOpenExercise: (Long) -> Unit,
    onOpenPhotoMode: () -> Unit,
    vm: ExercisesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val missingPhotos by vm.missingPhotos.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }

    val all = exercises.orEmpty()
    val groups = remember(all) {
        val used = all.map { it.muscleGroup }.filter { it.isNotBlank() }.toSet()
        ExerciseLibrary.groups.filter { it in used } + used.filter { it !in ExerciseLibrary.groups }.sorted()
    }
    val filtered = remember(all, query, group) {
        all.filter { ex ->
            (group == null || ex.muscleGroup == group) &&
                (query.isBlank() || ex.name.contains(query.trim(), ignoreCase = true))
        }
    }
    val grouped = remember(filtered) {
        filtered.groupBy { it.muscleGroup.ifBlank { "Outros" } }
            .toSortedMap(compareBy { g -> ExerciseLibrary.groups.indexOf(g).let { if (it < 0) 999 else it } })
    }

    Scaffold(
        bottomBar = { MainTabBar(MainTab.EXERCISES, onTab) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Novo") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item(key = "header") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    ScreenHeader("Exercícios", subtitle = "${all.size} cadastrados · ${photos.size} com foto") {
                        FilledTonalButton(onClick = onOpenPhotoMode) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (missingPhotos > 0) "Fotografar ($missingPhotos)" else "Fotografar")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        placeholder = { Text("Buscar exercício") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Limpar") } }
                        } else null,
                        singleLine = true,
                        shape = CircleShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(selected = group == null, onClick = { group = null }, label = { Text("Todos") })
                    }
                    items(groups) { g ->
                        FilterChip(
                            selected = group == g,
                            onClick = { group = if (group == g) null else g },
                            label = { Text(g) },
                        )
                    }
                }
            }
            if (exercises != null && filtered.isEmpty()) {
                item(key = "empty") {
                    EmptyState("Nada encontrado", "Toque em \"Novo\" para cadastrar este exercício.", icon = Icons.Default.SearchOff)
                }
            }
            grouped.forEach { (groupName, list) ->
                stickyHeader(key = "h_$groupName") {
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            groupName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                }
                items(list, key = { it.id }) { ex ->
                    val exPhotos = photos[ex.id].orEmpty()
                    ListItem(
                        leadingContent = { PhotoThumb(exPhotos.firstOrNull()?.path, 52.dp) },
                        headlineContent = { Text(ex.name) },
                        supportingContent = if (exPhotos.isNotEmpty()) {
                            { Text(if (exPhotos.size == 1) "1 foto" else "${exPhotos.size} fotos") }
                        } else null,
                        trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .clickable { onOpenExercise(ex.id) }
                            .padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }

    if (showNew) {
        NewExerciseDialog(
            initialGroup = group,
            onConfirm = { name, g ->
                showNew = false
                vm.create(name, g, onCreated = onOpenExercise)
            },
            onDismiss = { showNew = false },
        )
    }
}

@Composable
private fun NewExerciseDialog(initialGroup: String?, onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(initialGroup ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo exercício") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nome (ex.: Leg press 45°)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("Grupo muscular", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRowChips(ExerciseLibrary.groups, selected = group, onSelect = { group = if (group == it) "" else it })
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name.trim(), group) }, enabled = name.isNotBlank()) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowChips(options: List<String>, selected: String?, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        options.forEach { option ->
            FilterChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(option) })
        }
    }
}
