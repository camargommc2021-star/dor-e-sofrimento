@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.Stats
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HomeScreen(
    onTab: (MainTab) -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPhotoMode: () -> Unit,
    vm: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val missingPhotos by vm.missingPhotos.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = { MainTabBar(MainTab.HOME, onTab) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                ScreenHeader(title = "Dor e Sofrimento", subtitle = "${greeting()} · sem dor, sem ganho") {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Ajustes")
                    }
                }
            }

            item(key = "hero") {
                when {
                    !state.loaded -> Spacer(Modifier.height(180.dp))
                    state.active != null -> ActiveHero(state, onContinue = { state.active?.let { onOpenSession(it.id) } })
                    state.next != null -> NextHero(state, onStart = { id -> vm.start(id, onOpenSession) })
                    else -> EmptyHero(hasRoutines = state.hasRoutines, onGo = { onTab(MainTab.ROUTINES) })
                }
            }

            item(key = "stats") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        value = "${state.streakWeeks}",
                        label = if (state.streakWeeks == 1) "semana seguida" else "semanas seguidas",
                        icon = Icons.Default.LocalFireDepartment,
                        accent = Brand.Orange,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = "${state.weekCount}",
                        label = "nesta semana",
                        icon = Icons.Default.CalendarMonth,
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = state.weekVolume.fmtVolume(),
                        label = "levantados",
                        icon = Icons.Default.FitnessCenter,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (missingPhotos > 0) {
                item(key = "photos") {
                    AppCard(onClick = onOpenPhotoMode) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (missingPhotos == 1) "1 aparelho sem foto" else "$missingPhotos aparelhos sem foto",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    "Fotografe numa volta pela academia",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }

            item(key = "calendar") { TrainingCalendar(state.trainedDays, state.monthCount) }

            state.last?.let { last ->
                item(key = "last") {
                    Column {
                    SectionHeader("Último treino")
                    AppCard(onClick = { onOpenSession(last.session.id) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(last.session.routineName, style = MaterialTheme.typography.titleMedium)
                                val s = last.session
                                val duration = (s.finishedAt ?: s.startedAt) - s.startedAt
                                Text(
                                    "${relativeDay(Stats.daysSince(s.startedAt)).replaceFirstChar { it.uppercase() }} · " +
                                        "${formatDuration(duration)} · ≈ ${sessionKcal(s, last.setCount, state.bodyWeight)} kcal · ${last.volume.fmtVolume()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun NextHero(state: HomeState, onStart: (Long) -> Unit) {
    val next = state.next ?: return
    GradientCard {
        val cycle = state.cycle
        val label = when {
            cycle == null || cycle.total <= 1 -> "HOJE É DIA DE"
            cycle.doneCount == 0 && cycle.number > 1 -> "CICLO ${cycle.number - 1} CONCLUÍDO! 🔥 RECOMEÇANDO COM"
            else -> "CICLO ${cycle.number} · PRÓXIMA FICHA"
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        Text(
            next.routine.name,
            style = MaterialTheme.typography.displaySmall,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            next.exerciseNames.take(4).joinToString(" · ") + if (next.exerciseCount > 4) " +${next.exerciseCount - 4}" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        state.cycle?.let { cycle ->
            if (cycle.total > 1) {
                Spacer(Modifier.height(14.dp))
                CycleStrip(state.cycleCards, cycle)
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onStart(next.routine.id) },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1A0A05)),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Começar treino", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun ActiveHero(state: HomeState, onContinue: () -> Unit) {
    val session = state.active ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val progress = if (state.activeTotal == 0) 0f else state.activeDone.toFloat() / state.activeTotal
    GradientCard(onClick = onContinue) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TREINO EM ANDAMENTO", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                Text(session.routineName, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${formatElapsed(now - session.startedAt)} · ${state.activeDone}/${state.activeTotal} séries",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(64.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    strokeWidth = 6.dp,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                Text("${(progress * 100).toInt()}%", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onContinue,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1A0A05)),
        ) {
            Text("Continuar", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun EmptyHero(hasRoutines: Boolean, onGo: () -> Unit) {
    GradientCard(onClick = onGo) {
        Text("BEM-VINDO À DOR", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        Text(
            if (hasRoutines) "Adicione exercícios às suas fichas" else "Monte sua primeira ficha",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Crie o Treino A, B, C… e escolha os exercícios. Já tem mais de 60 cadastrados pra você.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.9f),
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onGo,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1A0A05)),
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Criar ficha", style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Calendário do mês com os dias treinados em destaque. */
@Composable
private fun TrainingCalendar(trainedDays: Set<LocalDate>, monthCount: Int) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    val countInMonth = trainedDays.count { YearMonth.from(it) == month }

    AppCard {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(formatMonth(month.atDay(1)), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (countInMonth == 1) "1 treino" else "$countInMonth treinos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { month = month.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mês anterior")
                }
                IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < YearMonth.now()) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo mês")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                listOf("S", "T", "Q", "Q", "S", "S", "D").forEach {
                    Text(
                        it,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val first = month.atDay(1)
            val leading = first.dayOfWeek.value - 1 // segunda = 0
            val days = month.lengthOfMonth()
            val cells = leading + days
            val rows = (cells + 6) / 7
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until 7) {
                        val dayNumber = r * 7 + c - leading + 1
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (dayNumber in 1..days) {
                                val date = month.atDay(dayNumber)
                                val trained = date in trainedDays
                                val isToday = date == today
                                val base = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                val styled = when {
                                    trained -> base.background(Brand.Gradient)
                                    isToday -> base.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    else -> base
                                }
                                Box(styled, contentAlignment = Alignment.Center) {
                                    Text(
                                        "$dayNumber",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (trained || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            trained -> Color.White
                                            date.isAfter(today) -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Selos das fichas do ciclo: concluídas, próxima e pendentes. */
@Composable
private fun CycleStrip(cards: List<RoutineCard>, cycle: com.meutreino.app.data.CycleInfo) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            cards.forEachIndexed { i, card ->
                val done = card.routine.id in cycle.doneAt
                val isNext = card.routine.id == cycle.nextId
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (done) Color.White else Color.White.copy(alpha = 0.18f))
                        .then(if (isNext) Modifier.border(2.dp, Color.White, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        Icon(Icons.Default.Check, contentDescription = "Concluída", tint = Brand.Red, modifier = Modifier.size(20.dp))
                    } else {
                        Text(('A' + (i % 26)).toString(), color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${cycle.doneCount} de ${cycle.total} fichas concluídas neste ciclo",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.9f),
        )
    }
}
