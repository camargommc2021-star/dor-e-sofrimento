package com.guiatreino.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.guiatreino.app.data.Series

/** Cor do número sobre a anilha (escuro nas anilhas claras). */
private fun onPlate(c: Color): Color = if (c == Plate.Yellow || c == Plate.White) Color(0xFF14130F) else Color.White

/** Uma anilha com o número de reps no centro. */
@Composable
private fun PlateDisc(reps: String, color: Color, size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(width = size * 0.07f, color = Color.Black.copy(alpha = 0.18f), shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // Furo central da anilha, atrás do número
        Box(
            Modifier
                .size(size * 0.22f)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.16f))
        )
        Text(
            reps,
            style = MaterialTheme.typography.displaySmall.copy(fontSize = (size.value * 0.36f).sp, lineHeight = (size.value * 0.36f).sp),
            color = onPlate(color),
            maxLines = 1,
        )
    }
}

/**
 * As séries como anilhas numa barra: a 1ª é a maior, como a pirâmide de carga
 * (15 / 12 / 10 = vermelha, azul, amarela). Toque para editar.
 */
@Composable
fun SeriesCard(prescription: String, onEdit: () -> Unit) {
    val series = Series.parse(prescription)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onEdit)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (series == null) "Por tempo" else "${series.count} séries",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Editar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (series == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = Plate.Violet, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(10.dp))
                Text(prescription.ifBlank { "—" }, style = MaterialTheme.typography.displayMedium)
            }
        } else {
            val n = series.count
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                // A barra que atravessa as anilhas
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF8C939C), Color(0xFF4B5058), Color(0xFF8C939C))))
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    series.reps.forEachIndexed { i, r ->
                        val base = if (n <= 3) 96f else if (n <= 4) 76f else 60f
                        val size = (base - i * (base * 0.1f)).coerceAtLeast(40f).dp
                        PlateDisc(r, Plate.seriesOrder[i % Plate.seriesOrder.size], size)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                series.reps.forEachIndexed { i, _ ->
                    Text("${i + 1}ª série", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Versão pequena para as listas: anilhas mini com as reps. */
@Composable
fun MiniPlates(prescription: String) {
    val series = Series.parse(prescription)
    if (series == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Timer, contentDescription = null, tint = Plate.Violet, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(prescription, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        series.reps.forEachIndexed { i, r ->
            val c = Plate.seriesOrder[i % Plate.seriesOrder.size]
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(c),
                contentAlignment = Alignment.Center,
            ) {
                Text(r, style = MaterialTheme.typography.labelMedium.copy(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold), color = onPlate(c), maxLines = 1)
            }
        }
    }
}

/** Editar séries: quantidade e reps de cada uma (ex.: 15 / 12 / 10), ou tempo. */
@Composable
fun SeriesEditorDialog(
    title: String,
    subtitle: String?,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val parsed = remember(initial) { Series.parse(initial) }
    var timed by remember { mutableStateOf(parsed == null && initial.isNotBlank()) }
    var time by remember { mutableStateOf(if (parsed == null) initial else "5 min") }
    val reps = remember { mutableStateListOf<String>().apply { addAll(parsed?.reps ?: listOf("15", "12", "10")) } }

    fun setCount(n: Int) {
        val target = n.coerceIn(1, 10)
        while (reps.size < target) reps.add(reps.lastOrNull() ?: "10")
        while (reps.size > target) reps.removeAt(reps.lastIndex)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !timed, onClick = { timed = false }, label = { Text("Séries e reps") })
                    FilterChip(selected = timed, onClick = { timed = true }, label = { Text("Por tempo") })
                }
                Spacer(Modifier.height(12.dp))
                if (timed) {
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it.take(20) },
                        label = { Text("Tempo (ex.: 5 min, 30 s)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    // Atalhos
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("15/12/10", "3 × 15", "3 × 12", "4 × 10", "12/10/8", "4 × 8")) { preset ->
                            AssistChip(
                                onClick = {
                                    val s = if (preset.contains('×')) Series.parse(preset) else Series.of(3, preset)
                                    if (s != null) {
                                        reps.clear()
                                        reps.addAll(s.reps)
                                    }
                                },
                                label = { Text(preset) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Séries", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        FilledTonalIconButton(onClick = { setCount(reps.size - 1) }, enabled = reps.size > 1) {
                            Icon(Icons.Default.Remove, contentDescription = "Menos uma série")
                        }
                        Text("${reps.size}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(40.dp), textAlign = TextAlign.Center)
                        FilledTonalIconButton(onClick = { setCount(reps.size + 1) }, enabled = reps.size < 10) {
                            Icon(Icons.Default.Add, contentDescription = "Mais uma série")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    reps.forEachIndexed { i, r ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Plate.seriesOrder[i % Plate.seriesOrder.size]),
                                contentAlignment = Alignment.Center,
                            ) { Text("${i + 1}", color = onPlate(Plate.seriesOrder[i % Plate.seriesOrder.size]), style = MaterialTheme.typography.labelLarge) }
                            Spacer(Modifier.width(10.dp))
                            Text("Série ${i + 1}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = r,
                                onValueChange = { v -> reps[i] = v.take(8) },
                                singleLine = true,
                                suffix = { Text("reps") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.width(120.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(if (timed) time.trim() else Series(reps.toList()).format())
            }, enabled = if (timed) time.isNotBlank() else reps.all { it.isNotBlank() }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
