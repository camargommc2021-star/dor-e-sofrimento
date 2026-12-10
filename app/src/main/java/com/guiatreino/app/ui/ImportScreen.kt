@file:OptIn(ExperimentalMaterial3Api::class)

package com.guiatreino.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.guiatreino.app.data.Guide
import com.guiatreino.app.data.GuideExercise
import com.guiatreino.app.data.Photo
import com.guiatreino.app.data.PhotoStorage
import java.time.LocalDate

@Composable
fun ImportScreen(
    controller: ImportController,
    guide: Guide,
    photosOf: (GuideExercise) -> List<Photo>,
    onImported: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onRestoreBackup: (Uri) -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val stage = controller.stage
    var pendingCamera by rememberSaveable { mutableStateOf<String?>(null) }
    var showPaste by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<Uri?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingCamera
        pendingCamera = null
        if (ok && u != null) controller.readImages(listOf(Uri.parse(u)))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) controller.readImages(uris)
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) controller.readPdf(uri) }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) controller.readFile(uri) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) onExportBackup(uri) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) confirmRestore = uri }

    Scaffold(
        bottomBar = {
            Column {
                if (stage is ImportStage.Review) {
                    val nFichas = controller.drafts.count { r -> r.include && r.exercises.any { it.include } }
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val n = controller.confirm(replace = true)
                                    Toast.makeText(context, "$n ficha(s) salvas no lugar das antigas", Toast.LENGTH_SHORT).show()
                                    onImported()
                                },
                                enabled = nFichas > 0,
                                modifier = Modifier.weight(1f),
                            ) { Text("Substituir minhas") }
                            Button(
                                onClick = {
                                    val n = controller.confirm(replace = false)
                                    Toast.makeText(context, "$n ficha(s) adicionadas", Toast.LENGTH_SHORT).show()
                                    onImported()
                                },
                                enabled = nFichas > 0,
                                modifier = Modifier.weight(1f),
                            ) { Text("Adicionar $nFichas") }
                        }
                    }
                }
                bottomBar()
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
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("TRAGA SUAS FICHAS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text("Importar", style = MaterialTheme.typography.headlineLarge)
                    }
                    if (stage !is ImportStage.Idle) {
                        TextButton(onClick = { controller.reset() }) { Text("Recomeçar") }
                    }
                }
            }

            when (stage) {
                ImportStage.Idle -> {
                    item(key = "intro") {
                        Text(
                            "O app lê os exercícios, séries e reps, liga cada um ao exercício da biblioteca (com as fotos que você já salvou) e você confere antes de salvar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item(key = "s1") {
                        SourceRow(Icons.Default.PhotoLibrary, "Prints ou fotos da ficha", "Até 10 de uma vez (Treino A, B, C…)") {
                            gallery.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                    item(key = "s2") {
                        SourceRow(Icons.Default.PhotoCamera, "Tirar foto da ficha", "Ficha de papel ou tela do computador") {
                            val uri = PhotoStorage.newCameraUri(context)
                            pendingCamera = uri.toString()
                            try {
                                camera.launch(uri)
                            } catch (e: ActivityNotFoundException) {
                                pendingCamera = null
                            }
                        }
                    }
                    item(key = "s3") { SourceRow(Icons.Default.ContentPaste, "Colar texto", "Copie o treino de outro app e cole aqui") { showPaste = true } }
                    item(key = "s4") { SourceRow(Icons.Default.PictureAsPdf, "Abrir PDF", "Até 10 páginas") { pdf.launch(arrayOf("application/pdf")) } }
                    item(key = "s5") {
                        SourceRow(Icons.Default.Description, "Arquivo de fichas (.json)", "Como o fichas-bluefit.json") {
                            file.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                        }
                    }

                    item(key = "backupTitle") {
                        Text(
                            "BACKUP PARA TROCAR DE CELULAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 16.dp, start = 4.dp),
                        )
                    }
                    item(key = "backup") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    "Salva todas as suas fotos, fichas e exercícios num arquivo só. No celular novo, instale o app e toque em Restaurar.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { export.launch("guia-do-treino-backup-${LocalDate.now()}.zip") },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.Upload, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Exportar")
                                    }
                                    OutlinedButton(
                                        onClick = { restore.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restaurar")
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Dica: salve o arquivo no Google Drive ou mande para você mesmo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                ImportStage.Reading -> item(key = "reading") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Lendo a ficha…", style = MaterialTheme.typography.titleMedium)
                    }
                }

                is ImportStage.Failed -> {
                    item(key = "fail") {
                        Text(stage.message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(8.dp))
                    }
                    if (controller.rawText.isNotBlank()) item(key = "raw") { RawText(controller.rawText) }
                }

                ImportStage.Review -> {
                    item(key = "tip") {
                        Text(
                            "✓ verde = ligado a um exercício da biblioteca (usa as fotos dele). Toque para trocar a ligação.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item(key = "fill") { FillAll { s, r -> controller.applyToAll(s, r) } }
                    items(controller.drafts, key = { it.key }) { routine ->
                        DraftRoutineCard(routine, guide, photosOf, controller)
                    }
                    if (controller.rawText.isNotBlank()) item(key = "raw") { RawText(controller.rawText) }
                }
            }
        }
    }

    if (showPaste) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPaste = false },
            title = { Text("Colar treino") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Treino A\nSupino reto 3x15\nCrucifixo 3x12…") },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    showPaste = false
                    controller.readText(text)
                }, enabled = text.isNotBlank()) { Text("Ler") }
            },
            dismissButton = { TextButton(onClick = { showPaste = false }) { Text("Cancelar") } },
        )
    }

    confirmRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("Restaurar backup?") },
            text = { Text("Suas fichas, exercícios e fotos atuais serão trocados pelos do arquivo.") },
            confirmButton = {
                Button(onClick = {
                    confirmRestore = null
                    onRestoreBackup(uri)
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SourceRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun FillAll(onApply: (String, String) -> Unit) {
    var sets by remember { mutableStateOf("3") }
    var reps by remember { mutableStateOf("15/12/10") }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Preencher todos", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(52.dp)) { Inline(sets, { sets = it.filter(Char::isDigit).take(2) }, KeyboardType.Number) }
                Text("  séries  ×  ", style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.weight(1f)) { Inline(reps, { reps = it.take(20) }, KeyboardType.Text) }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = { onApply(sets, reps) }) { Text("Aplicar") }
            }
            Text(
                "Reps diferentes por série: separe com barra, ex.: 15/12/10",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun DraftRoutineCard(
    routine: DraftRoutine,
    guide: Guide,
    photosOf: (GuideExercise) -> List<Photo>,
    controller: ImportController,
) {
    var picking by remember { mutableStateOf<DraftExercise?>(null) }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = routine.include, onCheckedChange = { v -> controller.updateRoutine(routine.key) { it.copy(include = v) } })
                OutlinedTextField(
                    value = routine.name,
                    onValueChange = { v -> controller.updateRoutine(routine.key) { it.copy(name = v.take(50)) } },
                    label = { Text("Nome da ficha") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f),
                )
            }
            if (routine.include) {
                routine.exercises.forEach { ex ->
                    val matched = ex.matchId?.let { guide.exercises[it] }
                    val thumb = matched?.let { m -> photosOf(m).firstOrNull() ?: m.exampleModels.lastOrNull()?.let { Photo(it, null) } }
                    val isDrawing = matched != null && photosOf(matched).isEmpty()
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = ex.include, onCheckedChange = { v -> controller.updateExercise(routine.key, ex.key) { it.copy(include = v) } })
                            Thumb(thumb, 48.dp, drawing = isDrawing)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Inline(ex.name, { v -> controller.updateExercise(routine.key, ex.key, rematch = true) { it.copy(name = v.take(60)) } }, KeyboardType.Text, TextAlign.Start)
                                Row(
                                    Modifier
                                        .padding(top = 4.dp)
                                        .clickable { picking = ex },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (matched != null) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(matched.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    } else {
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Novo exercício · toque para ligar", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                            }
                            IconButton(onClick = { controller.removeExercise(routine.key, ex.key) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remover")
                            }
                        }
                        if (ex.include) {
                            Row(Modifier.padding(start = 48.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (ex.sets.isNotBlank()) {
                                    Box(Modifier.width(48.dp)) {
                                        Inline(ex.sets, { v -> controller.updateExercise(routine.key, ex.key) { it.copy(sets = v.filter(Char::isDigit).take(2)) } }, KeyboardType.Number)
                                    }
                                    Text("  ×  ", style = MaterialTheme.typography.bodyMedium)
                                }
                                Box(Modifier.weight(1f)) {
                                    Inline(ex.reps, { v -> controller.updateExercise(routine.key, ex.key) { it.copy(reps = v.take(20)) } }, KeyboardType.Text)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    picking?.let { ex ->
        ExerciseLinkDialog(
            guide = guide,
            initialQuery = ex.name,
            onPick = { id ->
                controller.updateExercise(routine.key, ex.key) { it.copy(matchId = id) }
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

/** Escolher a qual exercício da biblioteca ligar (ou deixar como novo). */
@Composable
private fun ExerciseLinkDialog(guide: Guide, initialQuery: String, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf(initialQuery.split(' ').firstOrNull().orEmpty()) }
    val list = remember(q) {
        guide.sortedExercises.filter { q.isBlank() || it.name.contains(q.trim(), ignoreCase = true) || it.group.contains(q.trim(), ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ligar a qual exercício?") },
        text = {
            Column {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { onPick(null) }) { Text("Deixar como exercício novo") }
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(list, key = { it.id }) { e ->
                        ListItem(
                            headlineContent = { Text(e.name) },
                            supportingContent = { Text(e.group) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onPick(e.id) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun Inline(
    value: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType,
    align: TextAlign = TextAlign.Center,
) {
    val style = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = align)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart,
            ) { inner() }
        },
    )
}

@Composable
private fun RawText(text: String) {
    var open by remember { mutableStateOf(false) }
    Card(
        onClick = { open = !open },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(if (open) "Texto lido ▲" else "Texto lido ▼", style = MaterialTheme.typography.titleSmall)
            if (open) {
                Spacer(Modifier.height(6.dp))
                Text(text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
        }
    }
}
