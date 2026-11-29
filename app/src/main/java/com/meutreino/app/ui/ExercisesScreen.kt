@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ExercisesScreen(
    onTab: (MainTab) -> Unit,
    onOpenExercise: (Long) -> Unit,
    vm: ExercisesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Exercícios") }) },
        bottomBar = { MainTabBar(MainTab.EXERCISES, onTab) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Novo exercício") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            val list = exercises
            if (list != null && list.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        "Nenhum exercício ainda",
                        "Cadastre os aparelhos da sua academia e salve uma foto de cada um.",
                    )
                }
            }
            if (list != null) {
                items(list, key = { it.id }) { ex ->
                    ListItem(
                        leadingContent = { PhotoThumb(photos[ex.id]?.firstOrNull()?.path, 56.dp) },
                        headlineContent = { Text(ex.name) },
                        supportingContent = if (ex.muscleGroup.isNotBlank()) {
                            { Text(ex.muscleGroup) }
                        } else null,
                        modifier = Modifier.clickable { onOpenExercise(ex.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showNew) {
        TextInputDialog(
            title = "Novo exercício",
            label = "Nome (ex.: Leg press 45°)",
            confirmLabel = "Criar",
            onConfirm = { name ->
                showNew = false
                vm.create(name, onCreated = onOpenExercise)
            },
            onDismiss = { showNew = false },
        )
    }
}
