@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.meutreino.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.meutreino.app.data.Exercise
import com.meutreino.app.data.ExercisePhoto
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.format.TextStyle as JTextStyle

// ===================== Abas =====================

enum class MainTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Início", Icons.Default.Home),
    ROUTINES("routines", "Fichas", Icons.Default.FitnessCenter),
    EXERCISES("exercises", "Exercícios", Icons.Default.Category),
    PROGRESS("progress", "Progresso", Icons.Default.Insights),
}

@Composable
fun MainTabBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == current,
                onClick = { if (tab != current) onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
    }
}

/** Barra superior usada nas telas internas. */
@Composable
fun AppTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = { if (onBack != null) BackButton(onBack) },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

/** Título grande das telas principais. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) {
                Text(
                    subtitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(title, style = MaterialTheme.typography.headlineLarge)
        }
        actions()
    }
}

// ===================== Cartões =====================

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = color)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = colors, content = content)
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = colors, content = content)
    }
}

/** Cartão de destaque com o degradê da marca. */
@Composable
fun GradientCard(
    modifier: Modifier = Modifier,
    brush: Brush = Brand.Gradient,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.extraLarge)
        .background(brush)
    Column(
        (if (onClick != null) base.clickable(onClick = onClick) else base).padding(20.dp),
        content = content,
    )
}

@Composable
fun StatTile(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

/** Etiqueta pequena e arredondada. */
@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.primary, icon: ImageVector? = null) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

// ===================== Gráficos =====================

/** Gráfico de linha simples com área preenchida. */
@Composable
fun LineChart(values: List<Double>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    if (values.size < 2) return
    val baseColor = MaterialTheme.colorScheme.outlineVariant
    val dotCenter = MaterialTheme.colorScheme.surface
    Canvas(modifier) {
        val pad = 8.dp.toPx()
        val minV = values.min()
        val maxV = values.max()
        val range = if (maxV - minV > 0) maxV - minV else 1.0
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        val stepX = w / (values.size - 1)
        val points = values.mapIndexed { i, v ->
            val ratio = if (maxV == minV) 0.5f else ((v - minV) / range).toFloat()
            Offset(pad + i * stepX, pad + (1f - ratio) * h)
        }
        val fill = Path().apply {
            moveTo(points.first().x, size.height)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
        drawLine(baseColor, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
        for (i in 0 until points.size - 1) {
            drawLine(color, points[i], points[i + 1], 3.dp.toPx(), cap = StrokeCap.Round)
        }
        points.forEach { drawCircle(color, 4.dp.toPx(), it) }
        drawCircle(dotCenter, 2.dp.toPx(), points.last())
    }
}

/** Barras verticais simples; a última fica em destaque. */
@Composable
fun BarChart(values: List<Double>, labels: List<String>, modifier: Modifier = Modifier) {
    val maxV = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val idle = SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { i, v ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val fraction = (v / maxV).toFloat().coerceIn(0.03f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(100.dp * fraction)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                        .background(if (i == values.lastIndex) Brand.Gradient else idle)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    labels.getOrElse(i) { "" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

// ===================== Fotos =====================

/** Miniatura da foto do aparelho (ou um ícone de halter quando não há foto). */
@Composable
fun PhotoThumb(
    path: String?,
    size: Dp,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(14.dp),
    emptyIcon: ImageVector = Icons.Default.FitnessCenter,
    emptyTint: Color? = null,
) {
    val base = Modifier
        .size(size)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    val modifier = if (onClick != null) base.clickable(onClick = onClick) else base
    Box(modifier, contentAlignment = Alignment.Center) {
        if (path != null) {
            AsyncImage(
                model = File(path),
                contentDescription = "Foto do aparelho",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                emptyIcon,
                contentDescription = null,
                tint = emptyTint ?: MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(size * 0.42f),
            )
        }
    }
}

/** Imagem com zoom de pinça, arrastar e toque duplo. */
@Composable
fun ZoomableImage(path: String, onZoomChanged: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(o: Offset, s: Float): Offset {
        val maxX = (boxSize.width * (s - 1f)) / 2f
        val maxY = (boxSize.height * (s - 1f)) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    val state = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 5f)
        offset = clamp(offset + panChange, newScale)
        scale = newScale
        onZoomChanged(scale > 1.01f)
    }

    AsyncImage(
        model = File(path),
        contentDescription = "Foto do aparelho",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1.01f) {
                        scale = 1f
                        offset = Offset.Zero
                    } else {
                        scale = 2.5f
                    }
                    onZoomChanged(scale > 1.01f)
                })
            }
            .transformable(state = state, canPan = { scale > 1.01f })
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y,
            ),
    )
}

/** Foto em tela cheia, com zoom e deslizar entre as fotos. Se onDelete != null, mostra o botão de apagar. */
@Composable
fun PhotoViewerDialog(
    photos: List<ExercisePhoto>,
    initialIndex: Int,
    onDelete: ((ExercisePhoto) -> Unit)?,
    onDismiss: () -> Unit,
) {
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    var toDelete by remember { mutableStateOf<ExercisePhoto?>(null) }
    var zoomed by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = initialIndex.coerceIn(0, photos.lastIndex)) { photos.size }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { page ->
                val photo = photos.getOrNull(page)
                if (photo != null) {
                    key(photo.id) { ZoomableImage(photo.path, onZoomChanged = { zoomed = it }) }
                }
            }
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onDelete != null) {
                    FilledTonalIconButton(onClick = { toDelete = photos.getOrNull(pager.currentPage) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Apagar foto")
                    }
                }
                FilledTonalIconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar")
                }
            }
            Text(
                if (photos.size > 1) "${pager.currentPage + 1} / ${photos.size} · toque duplo para zoom" else "Toque duplo ou pinça para zoom",
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp),
            )
        }
    }

    toDelete?.let { photo ->
        ConfirmDialog(
            title = "Apagar foto?",
            text = "A foto será removida do app.",
            confirmLabel = "Apagar",
            onConfirm = {
                toDelete = null
                onDelete?.invoke(photo)
            },
            onDismiss = { toDelete = null },
        )
    }
}

// ===================== Diálogos =====================

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String = "",
    confirmLabel: String = "Salvar",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(60) },
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { Button(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.FitnessCenter,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Brand.SoftGradient),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Busca e escolha de exercício (com opção de criar um novo). */
@Composable
fun ExercisePickerDialog(
    title: String,
    exercises: List<Exercise>,
    markedIds: Set<Long> = emptySet(),
    closeOnPick: Boolean = false,
    onPick: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val filtered = remember(exercises, q) {
        if (q.isEmpty()) exercises
        else exercises.filter { it.name.contains(q, ignoreCase = true) || it.muscleGroup.contains(q, ignoreCase = true) }
    }
    val exactExists = exercises.any { it.name.equals(q, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(60) },
                    placeholder = { Text("Buscar ou criar novo") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (q.isNotEmpty() && !exactExists) {
                    TextButton(onClick = {
                        onCreate(q)
                        query = ""
                        if (closeOnPick) onDismiss()
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Criar \"$q\"")
                    }
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(filtered, key = { it.id }) { ex ->
                        val marked = ex.id in markedIds
                        ListItem(
                            headlineContent = { Text(ex.name) },
                            supportingContent = if (ex.muscleGroup.isNotBlank()) {
                                { Text(ex.muscleGroup) }
                            } else null,
                            trailingContent = if (marked) {
                                { Icon(Icons.Default.CheckCircle, contentDescription = "Já adicionado", tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                onPick(ex.id)
                                if (closeOnPick) onDismiss()
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (closeOnPick) "Cancelar" else "Pronto") } },
    )
}

// ===================== Formatação =====================

val ptBR: Locale = Locale.forLanguageTag("pt-BR")
private val dateTimeFmt = DateTimeFormatter.ofPattern("EEE, dd/MM 'às' HH:mm", ptBR)
private val fullDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBR)
private val shortDateFmt = DateTimeFormatter.ofPattern("dd/MM", ptBR)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", ptBR)

private fun zoned(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())

fun formatDateTime(ms: Long): String = dateTimeFmt.format(zoned(ms)).replaceFirstChar { it.uppercase() }
fun formatFullDate(ms: Long): String = fullDateFmt.format(zoned(ms))
fun formatShortDate(ms: Long): String = shortDateFmt.format(zoned(ms))
fun formatTime(ms: Long): String = timeFmt.format(zoned(ms))
fun formatMonth(date: LocalDate): String =
    "${date.month.getDisplayName(JTextStyle.FULL, ptBR).replaceFirstChar { it.uppercase() }} ${date.year}"

fun relativeDay(days: Long): String = when (days) {
    0L -> "hoje"
    1L -> "ontem"
    else -> "há $days dias"
}

fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}

/** 1:30 */
fun formatClock(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

/** 42:10 ou 1:02:10 */
fun formatElapsed(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** 52 min / 1h05 */
fun formatDuration(ms: Long): String {
    val minutes = (ms / 60_000).coerceAtLeast(0)
    return if (minutes >= 60) "%dh%02d".format(minutes / 60, minutes % 60) else "$minutes min"
}

/** 40 / 42,5 / 1,25 */
fun Double.fmtNum(): String =
    if (this % 1.0 == 0.0) toLong().toString()
    else String.format(ptBR, "%.2f", this).trimEnd('0').trimEnd(',')

fun Double.fmtKg(): String = "${fmtNum()} kg"

/** 4.320 */
fun Double.fmtThousands(): String = String.format(ptBR, "%,.0f", this)

/** 4,3 t ou 850 kg */
fun Double.fmtVolume(): String =
    if (this >= 1000) String.format(ptBR, "%.1f t", this / 1000) else "${fmtThousands()} kg"

/** Calorias estimadas de um treino já finalizado. */
fun sessionKcal(session: com.meutreino.app.data.WorkoutSession, doneSets: Int, bodyWeight: Double): Int =
    com.meutreino.app.data.Stats.estimateKcal((session.finishedAt ?: session.startedAt) - session.startedAt, doneSets, bodyWeight)

/** 6 min / 1h05 / 45 s */
fun formatShortDuration(ms: Long): String {
    val sec = ms / 1000
    return when {
        sec < 60 -> "$sec s"
        sec < 3600 -> "${sec / 60} min"
        else -> "%dh%02d".format(sec / 3600, (sec % 3600) / 60)
    }
}

fun String.toDecimalOrNull(): Double? = replace(',', '.').toDoubleOrNull()

/** Aceita só dígitos e um separador decimal. */
fun sanitizeDecimal(input: String): String {
    val sb = StringBuilder()
    var hasSep = false
    for (c in input) {
        when {
            c.isDigit() -> sb.append(c)
            (c == ',' || c == '.') && !hasSep -> {
                sb.append(',')
                hasSep = true
            }
        }
    }
    return sb.toString().take(6)
}

fun sanitizeInt(input: String, maxLen: Int = 3): String = input.filter { it.isDigit() }.take(maxLen)
