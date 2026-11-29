@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.meutreino.app.data.ExercisePhoto
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ===================== Abas =====================

enum class MainTab(val route: String, val label: String, val icon: ImageVector) {
    ROUTINES("routines", "Treinos", Icons.Default.FitnessCenter),
    EXERCISES("exercises", "Exercícios", Icons.Default.Category),
    HISTORY("history", "Histórico", Icons.Default.History),
}

@Composable
fun MainTabBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    NavigationBar {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == current,
                onClick = { if (tab != current) onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.label) },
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

// ===================== Fotos =====================

/** Miniatura da foto do aparelho (ou um ícone de halter quando não há foto). */
@Composable
fun PhotoThumb(path: String?, size: Dp, onClick: (() -> Unit)? = null) {
    val base = Modifier
        .size(size)
        .clip(RoundedCornerShape(10.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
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
                Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Foto em tela cheia, com deslizar entre as fotos. Se onDelete != null, mostra o botão de apagar. */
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = initialIndex.coerceIn(0, photos.lastIndex)) { photos.size }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val photo = photos.getOrNull(page)
                if (photo != null) {
                    AsyncImage(
                        model = File(photo.path),
                        contentDescription = "Foto do aparelho",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
            ) {
                if (onDelete != null) {
                    IconButton(onClick = { toDelete = photos.getOrNull(pager.currentPage) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Apagar foto", tint = Color.White)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                }
            }
            if (photos.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${photos.size}",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp),
                )
            }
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
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) {
                Text(confirmLabel)
            }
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
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Default.FitnessCenter,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// ===================== Formatação =====================

private val ptBR: Locale = Locale.forLanguageTag("pt-BR")
private val dateTimeFmt = DateTimeFormatter.ofPattern("EEE, dd/MM/yyyy 'às' HH:mm", ptBR)
private val shortDateFmt = DateTimeFormatter.ofPattern("dd/MM/yy", ptBR)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", ptBR)

private fun zoned(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())

fun formatDateTime(ms: Long): String = dateTimeFmt.format(zoned(ms)).replaceFirstChar { it.uppercase() }
fun formatShortDate(ms: Long): String = shortDateFmt.format(zoned(ms))
fun formatTime(ms: Long): String = timeFmt.format(zoned(ms))

/** 1:30 */
fun formatClock(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

/** 0:42:10 */
fun formatElapsed(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
}

/** 52 min / 1h 05min */
fun formatDuration(ms: Long): String {
    val minutes = (ms / 60_000).coerceAtLeast(0)
    return if (minutes >= 60) "%dh %02dmin".format(minutes / 60, minutes % 60) else "$minutes min"
}

/** 40 / 42,5 / 1,25 */
fun Double.fmtNum(): String =
    if (this % 1.0 == 0.0) toLong().toString()
    else String.format(ptBR, "%.2f", this).trimEnd('0').trimEnd(',')

fun Double.fmtKg(): String = "${fmtNum()} kg"

/** 4.320 */
fun Double.fmtThousands(): String = String.format(ptBR, "%,.0f", this)

fun String.toDecimalOrNull(): Double? = replace(',', '.').toDoubleOrNull()

/** Aceita só dígitos e um separador decimal. */
fun sanitizeDecimal(input: String): String {
    val sb = StringBuilder()
    var hasSep = false
    for (c in input) {
        when {
            c.isDigit() -> sb.append(c)
            (c == ',' || c == '.') && !hasSep -> {
                sb.append(','); hasSep = true
            }
        }
    }
    return sb.toString().take(6)
}

fun sanitizeInt(input: String, maxLen: Int = 3): String = input.filter { it.isDigit() }.take(maxLen)
