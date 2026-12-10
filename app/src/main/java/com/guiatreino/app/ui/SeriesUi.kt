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

/** Séries como números simples (15 · 12 · 10). Toque para editar. */
@Composable
fun SeriesCard(prescription: String, onEdit: () -> Unit) {
    val series = Series.parse(prescription)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onEdit)
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (series == null) "Tempo" else "${series.count} séries",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text("Editar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(8.dp))
        if (series == null) {
            Text(prescription.ifBlank { "—" }, style = MaterialTheme.typography.displayMedium)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                series.reps.forEachIndexed { i, r ->
                    if (i > 0) {
                        Text(
                            "/",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                    }
                    Text(r, style = MaterialTheme.typography.displayMedium)
                }
                Text(
                    "  reps",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
}

/** Linha de texto discreta para as listas: "15, 12, 10 reps" ou "5 min". */
fun seriesSummary(prescription: String): String {
    val series = Series.parse(prescription) ?: return prescription
    val distinct = series.reps.distinct()
    return if (distinct.size == 1) "${series.count} × ${distinct.first()} reps"
    else series.reps.joinToString(", ") + " reps"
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
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center,
                            ) { Text("${i + 1}", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge) }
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
