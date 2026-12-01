@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.BodyEntry
import com.meutreino.app.data.SessionSummary
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
fun ProgressScreen(
    onTab: (MainTab) -> Unit,
    onOpenSession: (Long) -> Unit,
    vm: ProgressViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val history by vm.history.collectAsStateWithLifecycle()
    val body by vm.body.collectAsStateWithLifecycle()
    val weeks by vm.weeks.collectAsStateWithLifecycle()
    val bodyWeight by vm.bodyWeight.collectAsStateWithLifecycle()
    val cycle by vm.cycle.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<BodyEntry?>(null) }

    Scaffold(
        bottomBar = { MainTabBar(MainTab.PROGRESS, onTab) },
        floatingActionButton = {
            if (tab == 1) {
                ExtendedFloatingActionButton(
                    onClick = { editing = BodyEntry(date = System.currentTimeMillis()) },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Registrar") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") { ScreenHeader("Progresso", subtitle = "Sua evolução") }
            item(key = "tabs") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Treinos") }
                    SegmentedButton(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Corpo") }
                }
            }

            if (tab == 0) {
                val list = history
                item(key = "summary") { WorkoutSummary(list.orEmpty(), weeks, bodyWeight) }
                if (list != null && list.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            "Nenhum treino finalizado",
                            "Seus treinos aparecem aqui depois que você toca em \"Finalizar treino\".",
                            icon = Icons.Default.History,
                        )
                    }
                }
                if (!list.isNullOrEmpty()) item(key = "histTitle") { SectionHeader("Histórico") }
                // Agrupa por ciclo (do mais recente para o mais antigo)
                var lastCycle: Int? = null
                list.orEmpty().forEach { summary ->
                    val n = cycle?.sessionCycle?.get(summary.session.id)
                    if (n != null && n != lastCycle && (cycle?.total ?: 0) > 1) {
                        lastCycle = n
                        val isCurrent = n == cycle?.number
                        item(key = "c_$n") {
                            Text(
                                if (isCurrent) "CICLO $n · ATUAL" else "CICLO $n · CONCLUÍDO",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                            )
                        }
                    }
                    item(key = "s_${summary.session.id}") {
                        SessionCard(summary, bodyWeight, onClick = { onOpenSession(summary.session.id) })
                    }
                }
            } else {
                item(key = "bodySummary") { BodySummary(body) }
                if (body.isEmpty()) {
                    item(key = "bodyEmpty") {
                        EmptyState(
                            "Sem medidas ainda",
                            "Registre seu peso e medidas de tempos em tempos para ver a evolução.",
                            icon = Icons.Default.MonitorWeight,
                        )
                    }
                } else {
                    item(key = "bodyTitle") { SectionHeader("Registros") }
                }
                items(body, key = { "b_${it.id}" }) { entry ->
                    BodyRow(entry, onClick = { editing = entry })
                }
            }
        }
    }

    editing?.let { entry ->
        BodyEntryDialog(
            initial = entry,
            onSave = {
                vm.saveBody(it)
                editing = null
            },
            onDelete = if (entry.id != 0L) {
                {
                    vm.deleteBody(entry.id)
                    editing = null
                }
            } else null,
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun WorkoutSummary(history: List<SessionSummary>, weeks: List<WeekBar>, bodyWeight: Double) {
    val totalTime = history.sumOf { (it.session.finishedAt ?: it.session.startedAt) - it.session.startedAt }
    val totalKcal = history.sumOf { sessionKcal(it.session, it.setCount, bodyWeight) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("${history.size}", "treinos", Icons.Default.EventAvailable, Modifier.weight(1f))
            StatTile(formatDuration(totalTime), "treinando", Icons.Default.Timer, Modifier.weight(1f), accent = MaterialTheme.colorScheme.tertiary)
            StatTile(totalKcal.toDouble().fmtThousands(), "kcal (estim.)", Icons.Default.LocalFireDepartment, Modifier.weight(1f), accent = Brand.Orange)
        }
        if (weeks.isNotEmpty()) {
            AppCard {
                Column(Modifier.padding(16.dp)) {
                    Text("Volume por semana", style = MaterialTheme.typography.titleSmall)
                    val current = weeks.last()
                    Text(
                        "Esta semana: ${current.volume.fmtVolume()} em ${current.count} treino(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    BarChart(
                        values = weeks.map { it.volume },
                        labels = weeks.map { formatShortDate(it.weekStart.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionCard(summary: SessionSummary, bodyWeight: Double, onClick: () -> Unit) {
    val s = summary.session
    val duration = (s.finishedAt ?: s.startedAt) - s.startedAt
    AppCard(onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .size(52.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val date = formatShortDate(s.startedAt)
                Text(date.substringBefore('/'), style = MaterialTheme.typography.titleMedium)
                Text(
                    formatMonth(Instant.ofEpochMilli(s.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()).take(3).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.routineName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${formatTime(s.startedAt)} · ⏱ ${formatDuration(duration)} · 🔥 ≈ ${sessionKcal(s, summary.setCount, bodyWeight)} kcal",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(summary.volume.fmtVolume(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun BodySummary(body: List<BodyEntry>) {
    val weights = body.filter { it.weight != null }.sortedBy { it.date }
    val latest = body.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (weights.isNotEmpty()) {
            AppCard {
                Column(Modifier.padding(16.dp)) {
                    val last = weights.last().weight ?: 0.0
                    val first = weights.first().weight ?: 0.0
                    val diff = last - first
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(last.fmtNum(), style = MaterialTheme.typography.displaySmall)
                        Text(" kg", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
                        Spacer(Modifier.weight(1f))
                        if (weights.size >= 2) {
                            Pill(
                                (if (diff > 0) "+" else "") + diff.fmtNum() + " kg",
                                color = if (diff <= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                icon = if (diff > 0) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            )
                        }
                    }
                    Text("Peso corporal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (weights.size >= 2) {
                        Spacer(Modifier.height(12.dp))
                        LineChart(weights.map { it.weight ?: 0.0 }.takeLast(30), Modifier.fillMaxWidth().height(140.dp))
                    }
                }
            }
        }
        if (latest != null) {
            val tiles = listOfNotNull(
                latest.bodyFat?.let { Triple("${it.fmtNum()}%", "gordura", Icons.Default.WaterDrop) },
                latest.waist?.let { Triple("${it.fmtNum()} cm", "cintura", Icons.Default.Straighten) },
                latest.chest?.let { Triple("${it.fmtNum()} cm", "peito", Icons.Default.Straighten) },
                latest.arm?.let { Triple("${it.fmtNum()} cm", "braço", Icons.Default.Straighten) },
                latest.thigh?.let { Triple("${it.fmtNum()} cm", "coxa", Icons.Default.Straighten) },
            )
            tiles.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (v, l, i) -> StatTile(v, l, i, Modifier.weight(1f), accent = MaterialTheme.colorScheme.secondary) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun BodyRow(entry: BodyEntry, onClick: () -> Unit) {
    val parts = listOfNotNull(
        entry.weight?.let { it.fmtKg() },
        entry.bodyFat?.let { "${it.fmtNum()}% gordura" },
        entry.waist?.let { "cintura ${it.fmtNum()}" },
        entry.chest?.let { "peito ${it.fmtNum()}" },
        entry.arm?.let { "braço ${it.fmtNum()}" },
        entry.thigh?.let { "coxa ${it.fmtNum()}" },
    )
    AppCard(onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.MonitorWeight, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(formatFullDate(entry.date), style = MaterialTheme.typography.titleSmall)
                Text(
                    parts.joinToString(" · ").ifBlank { "—" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Default.Edit, contentDescription = "Editar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BodyEntryDialog(
    initial: BodyEntry,
    onSave: (BodyEntry) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    fun fmt(v: Double?) = v?.fmtNum() ?: ""
    var date by remember { mutableLongStateOf(initial.date) }
    var weight by remember { mutableStateOf(fmt(initial.weight)) }
    var fat by remember { mutableStateOf(fmt(initial.bodyFat)) }
    var waist by remember { mutableStateOf(fmt(initial.waist)) }
    var chest by remember { mutableStateOf(fmt(initial.chest)) }
    var arm by remember { mutableStateOf(fmt(initial.arm)) }
    var thigh by remember { mutableStateOf(fmt(initial.thigh)) }
    var pickDate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Registrar medidas" else "Editar medidas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { pickDate = true },
                    label = { Text(formatFullDate(date)) },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, Modifier.size(18.dp)) },
                )
                MeasureField("Peso (kg)", weight, Modifier.fillMaxWidth()) { weight = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MeasureField("Gordura (%)", fat, Modifier.weight(1f)) { fat = it }
                    MeasureField("Cintura (cm)", waist, Modifier.weight(1f)) { waist = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MeasureField("Peito (cm)", chest, Modifier.weight(1f)) { chest = it }
                    MeasureField("Braço (cm)", arm, Modifier.weight(1f)) { arm = it }
                }
                MeasureField("Coxa (cm)", thigh, Modifier.fillMaxWidth()) { thigh = it }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Apagar registro")
                    }
                }
            }
        },
        confirmButton = {
            val entry = initial.copy(
                date = date,
                weight = weight.toDecimalOrNull(),
                bodyFat = fat.toDecimalOrNull(),
                waist = waist.toDecimalOrNull(),
                chest = chest.toDecimalOrNull(),
                arm = arm.toDecimalOrNull(),
                thigh = thigh.toDecimalOrNull(),
            )
            val hasAny = listOf(entry.weight, entry.bodyFat, entry.waist, entry.chest, entry.arm, entry.thigh).any { it != null }
            Button(onClick = { onSave(entry) }, enabled = hasAny) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )

    if (pickDate) {
        // O DatePicker trabalha em UTC: convertemos para não "pular" um dia.
        val localDate = Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault()).toLocalDate()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        val picked = Instant.ofEpochMilli(utc).atZone(ZoneOffset.UTC).toLocalDate()
                        date = picked.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancelar") } },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun MeasureField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(sanitizeDecimal(it)) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}
