@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.ExercisePhoto
import com.meutreino.app.data.SetLog
import kotlinx.coroutines.delay

@Composable
fun SessionScreen(
    onBack: () -> Unit,
    vm: SessionViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val session by vm.session.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val restLeft by vm.restLeft.collectAsStateWithLifecycle()
    val restTotal by vm.restTotal.collectAsStateWithLifecycle()

    val current = session
    val isActive = current != null && current.finishedAt == null
    KeepScreenOn(isActive)

    var showFinish by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var viewerPhotos by remember { mutableStateOf<List<ExercisePhoto>?>(null) }

    val now = rememberNow()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(current?.routineName ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (current != null) {
                            val subtitle = if (isActive) {
                                "Duração ${formatElapsed(now - current.startedAt)}"
                            } else {
                                val end = current.finishedAt ?: current.startedAt
                                "${formatDateTime(current.startedAt)} · ${formatDuration(end - current.startedAt)}"
                            }
                            Text(subtitle, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { showDiscard = true }) {
                        Icon(Icons.Default.Delete, contentDescription = if (isActive) "Descartar treino" else "Apagar treino")
                    }
                },
            )
        },
        bottomBar = {
            if (isActive) {
                SessionBottomBar(
                    restLeft = restLeft,
                    restTotal = restTotal,
                    onAdjust = { vm.adjustRest(it) },
                    onSkip = { vm.skipRest() },
                    onFinish = { showFinish = true },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(groups, key = { it.order }) { group ->
                val exPhotos = photos[group.exerciseId].orEmpty()
                ExerciseBlock(
                    group = group,
                    photos = exPhotos,
                    onOpenPhotos = { viewerPhotos = exPhotos },
                    onWeight = { id, w -> vm.setWeight(id, w) },
                    onReps = { id, r -> vm.setReps(id, r) },
                    onDone = { log, done -> vm.setDone(log, done) },
                    onAddSet = { vm.addSet(group) },
                    onRemoveSet = { vm.removeLastSet(group) },
                )
            }
        }
    }

    viewerPhotos?.let { list ->
        PhotoViewerDialog(photos = list, initialIndex = 0, onDelete = null, onDismiss = { viewerPhotos = null })
    }

    if (showFinish) {
        val total = groups.sumOf { it.sets.size }
        val done = groups.sumOf { g -> g.sets.count { it.done } }
        val text = when {
            done == 0 -> "Nenhuma série foi marcada como feita, então o treino será descartado."
            done < total -> "$done de $total séries feitas. As séries não marcadas serão descartadas."
            else -> "Todas as $total séries feitas. Mandou bem!"
        }
        ConfirmDialog(
            title = "Finalizar treino?",
            text = text,
            confirmLabel = "Finalizar",
            onConfirm = {
                showFinish = false
                vm.finish(onBack)
            },
            onDismiss = { showFinish = false },
        )
    }

    if (showDiscard) {
        ConfirmDialog(
            title = if (isActive) "Descartar treino?" else "Apagar treino?",
            text = if (isActive) "O que foi registrado neste treino será perdido."
            else "Este treino sairá do histórico.",
            confirmLabel = if (isActive) "Descartar" else "Apagar",
            onConfirm = {
                showDiscard = false
                vm.discard(onBack)
            },
            onDismiss = { showDiscard = false },
        )
    }
}

@Composable
private fun ExerciseBlock(
    group: ExerciseGroup,
    photos: List<ExercisePhoto>,
    onOpenPhotos: () -> Unit,
    onWeight: (Long, Double) -> Unit,
    onReps: (Long, Int) -> Unit,
    onDone: (SetLog, Boolean) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: () -> Unit,
) {
    val doneCount = group.sets.count { it.done }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PhotoThumb(
                    path = photos.firstOrNull()?.path,
                    size = 64.dp,
                    onClick = if (photos.isNotEmpty()) onOpenPhotos else null,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(group.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "$doneCount de ${group.sets.size} séries",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (doneCount == group.sets.size) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            // Cabeçalho
            Row(
                Modifier.padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderText("Série", Modifier.weight(0.6f))
                HeaderText("Kg", Modifier.weight(1f))
                HeaderText("Reps", Modifier.weight(1f))
                HeaderText("Feito", Modifier.width(48.dp))
            }
            group.sets.forEach { log ->
                SetRow(
                    log = log,
                    onWeight = { onWeight(log.id, it) },
                    onReps = { onReps(log.id, it) },
                    onDone = { onDone(log, it) },
                )
            }
            Row {
                TextButton(onClick = onAddSet) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Série")
                }
                TextButton(onClick = onRemoveSet, enabled = group.sets.size > 1) {
                    Icon(Icons.Default.Remove, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Série")
                }
            }
        }
    }
}

@Composable
private fun HeaderText(text: String, modifier: Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun SetRow(
    log: SetLog,
    onWeight: (Double) -> Unit,
    onReps: (Int) -> Unit,
    onDone: (Boolean) -> Unit,
) {
    var weight by remember(log.id) { mutableStateOf(if (log.weight == 0.0) "" else log.weight.fmtNum()) }
    var reps by remember(log.id) { mutableStateOf(if (log.reps == 0) "" else log.reps.toString()) }
    val background = if (log.done) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent
    val centered = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${log.setNumber}",
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(0.6f),
        )
        OutlinedTextField(
            value = weight,
            onValueChange = {
                weight = sanitizeDecimal(it)
                onWeight(weight.toDecimalOrNull() ?: 0.0)
            },
            placeholder = { Text("0", style = centered, modifier = Modifier.fillMaxWidth()) },
            singleLine = true,
            textStyle = centered,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = reps,
            onValueChange = {
                reps = sanitizeInt(it, 3)
                onReps(reps.toIntOrNull() ?: 0)
            },
            placeholder = { Text("0", style = centered, modifier = Modifier.fillMaxWidth()) },
            singleLine = true,
            textStyle = centered,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        Checkbox(
            checked = log.done,
            onCheckedChange = onDone,
            modifier = Modifier.width(48.dp),
        )
    }
}

@Composable
private fun SessionBottomBar(
    restLeft: Int?,
    restTotal: Int,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
) {
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (restLeft != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Descanso", style = MaterialTheme.typography.labelMedium)
                        Text(formatClock(restLeft), style = MaterialTheme.typography.headlineSmall)
                    }
                    TextButton(onClick = { onAdjust(-15) }) { Text("−15s") }
                    TextButton(onClick = { onAdjust(15) }) { Text("+15s") }
                    TextButton(onClick = onSkip) { Text("Pular") }
                }
                LinearProgressIndicator(
                    progress = { restLeft.toFloat() / restTotal.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
            Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Finalizar treino")
            }
        }
    }
}

/** Mantém a tela acesa durante o treino. */
@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

/** Hora atual, atualizada a cada segundo. */
@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    return now
}
