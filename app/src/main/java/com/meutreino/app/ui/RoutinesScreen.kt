@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.Routine
import com.meutreino.app.data.WorkoutSession

@Composable
fun RoutinesScreen(
    onTab: (MainTab) -> Unit,
    onOpenRoutine: (Long) -> Unit,
    onOpenSession: (Long) -> Unit,
    vm: RoutinesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val routines by vm.routines.collectAsStateWithLifecycle()
    val active by vm.activeSession.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }
    var conflict by remember { mutableStateOf<Routine?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Dor e Sofrimento") }) },
        bottomBar = { MainTabBar(MainTab.ROUTINES, onTab) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nova ficha") },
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
            active?.let { session ->
                item(key = "active") {
                    ActiveSessionCard(session, onContinue = { onOpenSession(session.id) })
                }
            }
            val list = routines
            if (list != null && list.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = "Nenhuma ficha ainda",
                        message = "Toque em \"Nova ficha\" para criar seu Treino A, B, C… " +
                            "e depois adicione os exercícios.",
                    )
                }
            }
            if (list != null) {
                items(list, key = { it.routine.id }) { card ->
                    RoutineCardView(
                        card = card,
                        onEdit = { onOpenRoutine(card.routine.id) },
                        onStart = {
                            if (active != null) {
                                conflict = card.routine
                            } else {
                                vm.startWorkout(card.routine.id, discardActive = false, onStarted = onOpenSession)
                            }
                        },
                    )
                }
            }
        }
    }

    if (showNew) {
        TextInputDialog(
            title = "Nova ficha",
            label = "Nome (ex.: Treino A – Peito e tríceps)",
            confirmLabel = "Criar",
            onConfirm = { name ->
                showNew = false
                vm.createRoutine(name, onCreated = onOpenRoutine)
            },
            onDismiss = { showNew = false },
        )
    }

    conflict?.let { routine ->
        val current = active
        AlertDialog(
            onDismissRequest = { conflict = null },
            title = { Text("Treino em andamento") },
            text = {
                Text(
                    "Você já tem um treino aberto (${current?.routineName ?: ""}). " +
                        "Quer continuar nele ou descartá-lo e começar \"${routine.name}\"?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    conflict = null
                    current?.let { onOpenSession(it.id) }
                }) { Text("Continuar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    conflict = null
                    vm.startWorkout(routine.id, discardActive = true, onStarted = onOpenSession)
                }) { Text("Descartar e começar") }
            },
        )
    }
}

@Composable
private fun ActiveSessionCard(session: WorkoutSession, onContinue: () -> Unit) {
    Card(
        onClick = onContinue,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Treino em andamento", style = MaterialTheme.typography.labelLarge)
                Text(session.routineName, style = MaterialTheme.typography.titleLarge)
                Text("Começou às ${formatTime(session.startedAt)}", style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onContinue) { Text("Continuar") }
        }
    }
}

@Composable
private fun RoutineCardView(card: RoutineCard, onEdit: () -> Unit, onStart: () -> Unit) {
    Card(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(card.routine.name, style = MaterialTheme.typography.titleMedium)
                val n = card.exerciseCount
                Text(
                    when (n) {
                        0 -> "Sem exercícios – toque para editar"
                        1 -> "1 exercício"
                        else -> "$n exercícios"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = onStart, enabled = card.exerciseCount > 0) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Começar")
            }
        }
    }
}
