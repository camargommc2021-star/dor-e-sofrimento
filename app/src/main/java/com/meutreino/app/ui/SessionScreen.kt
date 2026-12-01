@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.ExercisePhoto
import com.meutreino.app.data.LastTime
import com.meutreino.app.data.SetLog
import kotlinx.coroutines.delay

private sealed interface PickerMode {
    data object Add : PickerMode
    data class Swap(val group: ExerciseGroup) : PickerMode
}

@Composable
fun SessionScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    vm: SessionViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val session by vm.session.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val previousMax by vm.previousMax.collectAsStateWithLifecycle()
    val lastTime by vm.lastTime.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val restLeft by vm.restLeft.collectAsStateWithLifecycle()
    val restTotal by vm.restTotal.collectAsStateWithLifecycle()
    val bodyWeight by vm.bodyWeight.collectAsStateWithLifecycle()
    val groupTimes by vm.groupTimes.collectAsStateWithLifecycle()
    val capture = rememberPhotoCapture { id, uri -> vm.addPhoto(id, uri) }

    val current = session
    val isActive = current != null && current.finishedAt == null
    KeepScreenOn(isActive)

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.events.collect { snackbar.showSnackbar(it) } }

    var showFinish by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var viewerPhotos by remember { mutableStateOf<List<ExercisePhoto>?>(null) }
    var picker by remember { mutableStateOf<PickerMode?>(null) }
    var toRemove by remember { mutableStateOf<ExerciseGroup?>(null) }

    val now = rememberNow()
    val total = groups.sumOf { it.sets.size }
    val done = groups.sumOf { g -> g.sets.count { it.done } }
    val volume = groups.sumOf { g -> g.sets.filter { it.done }.sumOf { it.weight * it.reps } }
    val elapsed = current?.let { (if (isActive) now else (it.finishedAt ?: it.startedAt)) - it.startedAt } ?: 0L
    val kcal = com.meutreino.app.data.Stats.estimateKcal(elapsed, done, bodyWeight)

    Scaffold(
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                AppTopBar(
                    title = current?.routineName ?: "",
                    subtitle = current?.let {
                        if (isActive) "Começou às ${formatTime(it.startedAt)} · $done/$total séries"
                        else formatDateTime(it.startedAt)
                    },
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = { showDiscard = true }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = if (isActive) "Descartar treino" else "Apagar treino")
                        }
                    },
                )
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else done.toFloat() / total },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    strokeCap = StrokeCap.Butt,
                    drawStopIndicator = {},
                )
            }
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
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "stats") {
                SessionStats(
                    elapsed = elapsed,
                    running = isActive,
                    kcal = kcal,
                    volume = volume,
                )
            }
            items(groups, key = { it.order }) { group ->
                val exPhotos = photos[group.exerciseId].orEmpty()
                ExerciseBlock(
                    group = group,
                    photos = exPhotos,
                    last = lastTime[group.exerciseId],
                    previousMax = previousMax[group.exerciseId],
                    suggestion = if (isActive) suggestions[group.order] else null,
                    timeSpent = groupTimes[group.order],
                    editable = isActive,
                    onOpenPhotos = { viewerPhotos = exPhotos },
                    onOpenExercise = { onOpenExercise(group.exerciseId) },
                    onAddPhoto = { capture.camera(group.exerciseId) },
                    onWeight = { id, w -> vm.setWeight(id, w) },
                    onReps = { id, r -> vm.setReps(id, r) },
                    onDone = { log, d -> vm.setDone(log, d, group.name) },
                    onAddSet = { vm.addSet(group) },
                    onRemoveSet = { vm.removeLastSet(group) },
                    onApplySuggestion = { w -> vm.applySuggestion(group, w) },
                    onSwap = { picker = PickerMode.Swap(group) },
                    onRemove = { toRemove = group },
                )
            }
            if (isActive) {
                item(key = "add") {
                    OutlinedButton(
                        onClick = { picker = PickerMode.Add },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Adicionar exercício")
                    }
                }
            }
        }
    }

    viewerPhotos?.let { list ->
        PhotoViewerDialog(photos = list, initialIndex = 0, onDelete = null, onDismiss = { viewerPhotos = null })
    }

    when (val mode = picker) {
        PickerMode.Add -> ExercisePickerDialog(
            title = "Adicionar ao treino",
            exercises = exercises,
            markedIds = groups.map { it.exerciseId }.toSet(),
            closeOnPick = true,
            onPick = { vm.addExercise(it) },
            onCreate = { vm.createAndAddExercise(it) },
            onDismiss = { picker = null },
        )
        is PickerMode.Swap -> ExercisePickerDialog(
            title = "Trocar ${mode.group.name} por…",
            exercises = exercises.filter { it.id != mode.group.exerciseId },
            closeOnPick = true,
            onPick = { vm.swapExercise(mode.group, it) },
            onCreate = { vm.createAndSwap(mode.group, it) },
            onDismiss = { picker = null },
        )
        null -> {}
    }

    toRemove?.let { group ->
        ConfirmDialog(
            title = "Remover do treino?",
            text = "\"${group.name}\" e as séries dele saem deste treino. A ficha não muda.",
            confirmLabel = "Remover",
            onConfirm = {
                toRemove = null
                vm.removeGroup(group)
            },
            onDismiss = { toRemove = null },
        )
    }

    if (showFinish) {
        val text = when {
            done == 0 -> "Nenhuma série foi marcada como feita, então o treino será descartado."
            done < total -> "⏱ ${formatDuration(elapsed)} · 🔥 ≈ $kcal kcal · ${volume.fmtVolume()}\n\n" +
                "$done de $total séries feitas. As séries não marcadas serão descartadas."
            else -> "⏱ ${formatDuration(elapsed)} · 🔥 ≈ $kcal kcal · ${volume.fmtVolume()}\n\n" +
                "Todas as $total séries feitas. Que sofrimento lindo!"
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
            text = if (isActive) "O que foi registrado neste treino será perdido." else "Este treino sairá do histórico.",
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
    last: LastTime?,
    previousMax: Double?,
    suggestion: Double?,
    timeSpent: Long?,
    editable: Boolean,
    onOpenPhotos: () -> Unit,
    onOpenExercise: () -> Unit,
    onAddPhoto: () -> Unit,
    onWeight: (Long, Double) -> Unit,
    onReps: (Long, Int) -> Unit,
    onDone: (SetLog, Boolean) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: () -> Unit,
    onApplySuggestion: (Double) -> Unit,
    onSwap: () -> Unit,
    onRemove: () -> Unit,
) {
    val doneCount = group.sets.count { it.done }
    val complete = doneCount == group.sets.size && group.sets.isNotEmpty()
    var menu by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        if (complete) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f) else Color.Transparent,
        label = "border",
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, borderColor, MaterialTheme.shapes.large)
            .animateContentSize(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PhotoThumb(
                    path = photos.firstOrNull()?.path,
                    size = 72.dp,
                    onClick = if (photos.isNotEmpty()) onOpenPhotos else onAddPhoto,
                    shape = RoundedCornerShape(18.dp),
                    emptyIcon = Icons.Default.AddAPhoto,
                    emptyTint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        group.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(onClick = onOpenExercise),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill(
                            "$doneCount/${group.sets.size}",
                            color = if (complete) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = if (complete) Icons.Default.Check else null,
                        )
                        if (timeSpent != null && timeSpent > 0) {
                            Pill(formatShortDuration(timeSpent), color = MaterialTheme.colorScheme.secondary, icon = Icons.Default.Timer)
                        }
                        if (previousMax != null) {
                            Pill("PR ${previousMax.fmtKg()}", color = Brand.Gold, icon = Icons.Default.EmojiEvents)
                        }
                    }
                }
                if (editable) {
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Opções")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Trocar exercício") },
                                leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onSwap()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Ver exercício") },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onOpenExercise()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Remover do treino") },
                                leadingIcon = { Icon(Icons.Default.RemoveCircleOutline, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onRemove()
                                },
                            )
                        }
                    }
                }
            }

            if (last != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Última vez (${formatShortDate(last.date)}): " +
                            last.sets.joinToString(" · ") { "${it.weight.fmtNum()}×${it.reps}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            AnimatedVisibility(
                visible = suggestion != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                val s = suggestion ?: 0.0
                Row(
                    Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f))
                        .clickable { onApplySuggestion(s) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Hora de subir a carga!",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            "Você fez todas as reps da última vez. Tentar ${s.fmtKg()}?",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text("Aplicar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderText("SÉRIE", Modifier.width(40.dp))
                HeaderText("KG", Modifier.weight(1f))
                HeaderText("REPS", Modifier.weight(1f))
                HeaderText("", Modifier.width(52.dp))
            }
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                group.sets.forEach { log ->
                    val isPr = log.done && previousMax != null && log.weight > previousMax
                    SetRow(
                        log = log,
                        isPr = isPr,
                        editable = editable,
                        onWeight = { onWeight(log.id, it) },
                        onReps = { onReps(log.id, it) },
                        onDone = { onDone(log, it) },
                    )
                }
            }
            if (editable) {
                Row(Modifier.padding(top = 6.dp)) {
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
}

/** Faixa com tempo, calorias e volume do treino. */
@Composable
private fun SessionStats(elapsed: Long, running: Boolean, kcal: Int, volume: Double) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brand.Gradient)
            .padding(vertical = 14.dp, horizontal = 8.dp),
    ) {
        StatCell(formatElapsed(elapsed), if (running) "tempo" else "duração", Icons.Default.Timer, Modifier.weight(1f))
        StatCell("≈ $kcal", "kcal", Icons.Default.LocalFireDepartment, Modifier.weight(1f))
        StatCell(volume.fmtVolume(), "volume", Icons.Default.FitnessCenter, Modifier.weight(1f))
    }
}

@Composable
private fun StatCell(value: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun HeaderText(text: String, modifier: Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun SetRow(
    log: SetLog,
    isPr: Boolean,
    editable: Boolean,
    onWeight: (Double) -> Unit,
    onReps: (Int) -> Unit,
    onDone: (Boolean) -> Unit,
) {
    var weight by remember(log.id) { mutableStateOf(if (log.weight == 0.0) "" else log.weight.fmtNum()) }
    var reps by remember(log.id) { mutableStateOf(if (log.reps == 0) "" else log.reps.toString()) }
    // Atualiza o campo quando a carga muda por fora (ex.: sugestão aplicada)
    LaunchedEffect(log.weight) {
        if ((weight.toDecimalOrNull() ?: 0.0) != log.weight) weight = if (log.weight == 0.0) "" else log.weight.fmtNum()
    }
    LaunchedEffect(log.reps) {
        if ((reps.toIntOrNull() ?: 0) != log.reps) reps = if (log.reps == 0) "" else log.reps.toString()
    }
    val haptics = LocalHapticFeedback.current
    val rowColor by animateColorAsState(
        when {
            isPr -> Brand.Gold.copy(alpha = 0.14f)
            log.done -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "row",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(rowColor)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
            if (isPr) {
                Icon(Icons.Default.EmojiEvents, contentDescription = "Recorde", tint = Brand.Gold, modifier = Modifier.size(22.dp))
            } else {
                Text("${log.setNumber}", fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
            }
        }
        NumberBox(
            value = weight,
            enabled = editable,
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        ) {
            weight = sanitizeDecimal(it)
            onWeight(weight.toDecimalOrNull() ?: 0.0)
        }
        NumberBox(
            value = reps,
            enabled = editable,
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(1f),
        ) {
            reps = sanitizeInt(it, 3)
            onReps(reps.toIntOrNull() ?: 0)
        }
        DoneButton(
            done = log.done,
            enabled = editable,
            onToggle = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDone(!log.done)
            },
        )
    }
}

/** Campo numérico compacto e centralizado. */
@Composable
private fun NumberBox(
    value: String,
    enabled: Boolean,
    keyboardType: KeyboardType,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    val textStyle = MaterialTheme.typography.titleMedium.copy(
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
    BasicTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) {
                    Text("–", style = textStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                }
                inner()
            }
        },
    )
}

@Composable
private fun DoneButton(done: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val bg by animateColorAsState(
        if (done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHighest,
        label = "done",
    )
    Box(
        Modifier
            .size(52.dp, 44.dp)
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .clickable(enabled = enabled, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = if (done) "Feita" else "Marcar como feita",
            tint = if (done) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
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
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 12.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            AnimatedVisibility(visible = restLeft != null) {
                val left = restLeft ?: 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { left.toFloat() / restTotal.coerceAtLeast(1) },
                            modifier = Modifier.size(56.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeWidth = 5.dp,
                            strokeCap = StrokeCap.Round,
                        )
                        Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("DESCANSO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatClock(left), style = MaterialTheme.typography.headlineMedium)
                    }
                    FilledTonalButton(onClick = { onAdjust(-15) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("−15") }
                    Spacer(Modifier.width(6.dp))
                    FilledTonalButton(onClick = { onAdjust(15) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+15") }
                    IconButton(onClick = onSkip) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Pular descanso")
                    }
                }
            }
            Button(
                onClick = onFinish,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Icon(Icons.Default.Flag, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Finalizar treino", style = MaterialTheme.typography.titleSmall)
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
