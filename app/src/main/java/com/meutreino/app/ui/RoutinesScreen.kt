@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.Routine

@Composable
fun RoutinesScreen(
    onTab: (MainTab) -> Unit,
    onOpenRoutine: (Long) -> Unit,
    onOpenSession: (Long) -> Unit,
    onImport: () -> Unit,
    vm: RoutinesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val routines by vm.routines.collectAsStateWithLifecycle()
    val active by vm.activeSession.collectAsStateWithLifecycle()
    val cycle by vm.cycle.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }
    var conflict by remember { mutableStateOf<Routine?>(null) }

    Scaffold(
        bottomBar = { MainTabBar(MainTab.ROUTINES, onTab) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nova ficha") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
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
            item(key = "header") {
                ScreenHeader("Fichas", subtitle = "Seus treinos") {
                    FilledTonalButton(onClick = onImport) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Importar")
                    }
                }
            }
            val list = routines
            cycle?.takeIf { it.total > 1 }?.let { c ->
                item(key = "cycle") { CycleCard(c) }
            }
            if (list != null && list.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = "Nenhuma ficha ainda",
                        message = "Toque em \"Nova ficha\" para criar seu Treino A, B, C… e depois adicione os exercícios.",
                        icon = Icons.Default.Assignment,
                    )
                }
                item(key = "emptyImport") {
                    OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Ou importe de uma foto ou PDF")
                    }
                }
            }
            if (list != null) {
                itemsIndexed(list, key = { _, card -> card.routine.id }) { index, card ->
                    RoutineCardView(
                        index = index,
                        card = card,
                        isActive = active?.routineId == card.routine.id,
                        doneAt = cycle?.doneAt?.get(card.routine.id),
                        isNext = cycle?.nextId == card.routine.id && (cycle?.total ?: 0) > 1,
                        onEdit = { onOpenRoutine(card.routine.id) },
                        onStart = {
                            val current = active
                            if (current != null && current.routineId == card.routine.id) {
                                onOpenSession(current.id)
                            } else if (current != null) {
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
                Button(onClick = {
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
private fun RoutineCardView(
    index: Int,
    card: RoutineCard,
    isActive: Boolean,
    doneAt: Long?,
    isNext: Boolean,
    onEdit: () -> Unit,
    onStart: () -> Unit,
) {
    val letter = ('A' + (index % 26)).toString()
    val done = doneAt != null
    AppCard(
        onClick = onEdit,
        color = if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (done) androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.tertiary) else Brand.Gradient),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Default.Check, contentDescription = "Concluída", tint = MaterialTheme.colorScheme.onTertiary)
                } else {
                    Text(letter, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(card.routine.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (done || isNext) {
                    Spacer(Modifier.height(2.dp))
                    if (doneAt != null) {
                        val days = com.meutreino.app.data.Stats.daysSince(doneAt)
                        Pill(
                            if (days == 0L) "Concluída hoje" else "Concluída ${formatShortDate(doneAt)}",
                            color = MaterialTheme.colorScheme.tertiary,
                            icon = Icons.Default.CheckCircle,
                        )
                    } else {
                        Pill("Próxima", color = MaterialTheme.colorScheme.primary, icon = Icons.Default.PlayArrow)
                    }
                    Spacer(Modifier.height(2.dp))
                }
                val n = card.exerciseCount
                Text(
                    when (n) {
                        0 -> "Sem exercícios – toque para editar"
                        1 -> "1 exercício"
                        else -> "$n exercícios"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (n > 0) {
                    Text(
                        card.exerciseNames.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = onStart,
                enabled = card.exerciseCount > 0,
                modifier = Modifier.size(48.dp),
                colors = if (done && !isActive) IconButtonDefaults.filledTonalIconButtonColors() else IconButtonDefaults.filledIconButtonColors(),
            ) {
                Icon(
                    if (isActive) Icons.Default.Replay else Icons.Default.PlayArrow,
                    contentDescription = if (isActive) "Continuar treino" else "Começar treino",
                )
            }
        }
    }
}

/** Progresso do ciclo atual de fichas. */
@Composable
private fun CycleCard(cycle: com.meutreino.app.data.CycleInfo) {
    AppCard {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Autorenew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Ciclo ${cycle.number}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "${cycle.doneCount} de ${cycle.total} concluídas",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { if (cycle.total == 0) 0f else cycle.doneCount.toFloat() / cycle.total },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (cycle.doneCount == 0 && cycle.number > 1) "Ciclo ${cycle.number - 1} completo! Recomeçando da primeira ficha."
                else "Quando terminar todas, o ciclo recomeça da primeira. O histórico fica guardado.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
