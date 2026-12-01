@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.PhotoStorage

@Composable
fun ImportScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
    vm: ImportViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val stage by vm.stage.collectAsStateWithLifecycle()
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val rawText by vm.rawText.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (ok && uri != null) vm.readImage(Uri.parse(uri))
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) vm.readImages(uris)
    }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.readFichaFile(uri)
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.readPdf(uri)
    }
    val openCamera: () -> Unit = {
        val uri = PhotoStorage.newCameraUri(context)
        pendingCameraUri = uri.toString()
        try {
            cameraLauncher.launch(uri)
        } catch (e: ActivityNotFoundException) {
            pendingCameraUri = null
            Toast.makeText(context, "Nenhum app de câmera encontrado", Toast.LENGTH_SHORT).show()
        }
    }

    // Voltar na revisão volta para a escolha do arquivo
    BackHandler(enabled = stage !is ImportStage.Idle) { vm.reset() }

    val includedRoutines = drafts.count { r -> r.include && r.exercises.any { it.include } }
    val includedExercises = drafts.filter { it.include }.sumOf { r -> r.exercises.count { it.include } }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Importar ficha",
                subtitle = if (stage is ImportStage.Review) "Confira antes de importar" else "De uma foto ou PDF",
                onBack = { if (stage is ImportStage.Idle) onBack() else vm.reset() },
            )
        },
        bottomBar = {
            if (stage is ImportStage.Review) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 12.dp) {
                    Button(
                        onClick = {
                            vm.confirm { count ->
                                Toast.makeText(
                                    context,
                                    if (count == 1) "1 ficha importada!" else "$count fichas importadas!",
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onDone()
                            }
                        },
                        enabled = includedRoutines > 0,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp)
                            .height(54.dp),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Importar $includedRoutines ficha(s) · $includedExercises exercícios",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
        },
    ) { padding ->
        when (val s = stage) {
            ImportStage.Idle -> SourcePicker(
                modifier = Modifier.padding(padding),
                onCamera = openCamera,
                onGallery = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onPdf = { pdfLauncher.launch(arrayOf("application/pdf")) },
                onFile = { fileLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
            )
            ImportStage.Reading -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text("Lendo a ficha…", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tudo é feito no seu celular, sem internet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is ImportStage.Failed -> LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    EmptyState("Não deu certo", s.message, icon = Icons.Default.ErrorOutline)
                }
                item {
                    Button(onClick = { vm.reset() }, modifier = Modifier.fillMaxWidth()) { Text("Tentar outro arquivo") }
                }
                if (rawText.isNotBlank()) item { RawTextCard(rawText, startExpanded = true) }
            }
            ImportStage.Review -> LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "tip") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Confira os nomes e números. Exercícios com ✓ verde vão usar um que você já tem; os outros serão criados.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                item(key = "fillAll") { FillAllCard(onApply = { sets, reps -> vm.applyToAll(sets, reps) }) }
                items(drafts, key = { it.key }) { routine ->
                    DraftRoutineCard(
                        routine = routine,
                        onRoutine = { t -> vm.updateRoutine(routine.key, t) },
                        onExercise = { exKey, t -> vm.updateExercise(routine.key, exKey, t) },
                        onRemoveExercise = { exKey -> vm.removeExercise(routine.key, exKey) },
                    )
                }
                item(key = "raw") { RawTextCard(rawText, startExpanded = false) }
            }
        }
    }
}

/** Preenche séries e reps de todos os exercícios de uma vez. */
@Composable
private fun FillAllCard(onApply: (String, String) -> Unit) {
    var sets by remember { mutableStateOf("3") }
    var reps by remember { mutableStateOf("15") }
    AppCard {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Preencher todos", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(56.dp)) {
                        InlineField(sets, { sets = sanitizeInt(it, 2) }, KeyboardType.Number, TextAlign.Center, big = true)
                    }
                    Text("  séries  ×  ", style = MaterialTheme.typography.bodyMedium)
                    Box(Modifier.width(72.dp)) {
                        InlineField(reps, { reps = it.take(9) }, KeyboardType.Text, TextAlign.Center, big = true)
                    }
                    Text("  reps", style = MaterialTheme.typography.bodyMedium)
                }
            }
            FilledTonalButton(onClick = { onApply(sets, reps) }) { Text("Aplicar") }
        }
    }
}

@Composable
private fun SourcePicker(modifier: Modifier, onCamera: () -> Unit, onGallery: () -> Unit, onPdf: () -> Unit, onFile: () -> Unit) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GradientCard {
                Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(10.dp))
                Text("Traga sua ficha pronta", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text(
                    "Tire foto da ficha de papel ou escolha o PDF que o professor mandou. O app lê os exercícios, séries, reps, carga e descanso, e você confere antes de salvar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
        }
        item { SourceButton(Icons.Default.PhotoCamera, "Tirar foto", "Da ficha de papel ou da tela", onCamera) }
        item { SourceButton(Icons.Default.PhotoLibrary, "Escolher prints ou fotos", "Até 10 de uma vez (ex.: Treino A, B, C)", onGallery) }
        item { SourceButton(Icons.Default.PictureAsPdf, "Abrir PDF", "Até 10 páginas", onPdf) }
        item { SourceButton(Icons.Default.Description, "Arquivo de fichas", "Arquivo .json pronto (ex.: enviado por alguém)", onFile) }
        item {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Dicas para ler melhor", style = MaterialTheme.typography.titleSmall)
                    listOf(
                        "Foto reta, de cima, com boa luz e sem sombra",
                        "Cada exercício numa linha, tipo \"Supino reto 4x10 60kg\"",
                        "Títulos como \"Treino A\", \"Treino B – Costas\" ou \"Segunda\" separam as fichas",
                        "Letra de mão funciona melhor se for de forma",
                    ).forEach { tip ->
                        Row {
                            Text("•  ", color = MaterialTheme.colorScheme.primary)
                            Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceButton(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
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
private fun DraftRoutineCard(
    routine: DraftRoutine,
    onRoutine: ((DraftRoutine) -> DraftRoutine) -> Unit,
    onExercise: (Int, (DraftExercise) -> DraftExercise) -> Unit,
    onRemoveExercise: (Int) -> Unit,
) {
    AppCard {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = routine.include, onCheckedChange = { v -> onRoutine { it.copy(include = v) } })
                OutlinedTextField(
                    value = routine.name,
                    onValueChange = { v -> onRoutine { it.copy(name = v.take(60)) } },
                    label = { Text("Nome da ficha") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f),
                )
            }
            if (routine.include) {
                Spacer(Modifier.height(8.dp))
                routine.exercises.forEach { ex ->
                    DraftExerciseRow(
                        ex = ex,
                        onChange = { t -> onExercise(ex.key, t) },
                        onRemove = { onRemoveExercise(ex.key) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun DraftExerciseRow(
    ex: DraftExercise,
    onChange: ((DraftExercise) -> DraftExercise) -> Unit,
    onRemove: () -> Unit,
) {
    Column(Modifier.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = ex.include, onCheckedChange = { v -> onChange { it.copy(include = v) } })
            Column(Modifier.weight(1f)) {
                InlineField(
                    value = ex.name,
                    onChange = { v -> onChange { it.copy(name = v.take(60)) } },
                    keyboardType = KeyboardType.Text,
                    textAlign = TextAlign.Start,
                    big = true,
                )
                val match = ex.match
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    if (match != null) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Usar: ${match.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.clickable { onChange { it.copy(match = null) } },
                        )
                    } else {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Novo exercício", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Remover")
            }
        }
        if (ex.include) {
            Row(
                Modifier.padding(start = 48.dp, top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LabeledInline("séries", ex.sets, KeyboardType.Number, Modifier.weight(1f)) { v -> onChange { it.copy(sets = sanitizeInt(v, 2)) } }
                LabeledInline("reps", ex.reps, KeyboardType.Text, Modifier.weight(1f)) { v -> onChange { it.copy(reps = v.take(9)) } }
                LabeledInline("kg", ex.weight, KeyboardType.Decimal, Modifier.weight(1f)) { v -> onChange { it.copy(weight = sanitizeDecimal(v)) } }
                LabeledInline("desc. s", ex.rest, KeyboardType.Number, Modifier.weight(1f)) { v -> onChange { it.copy(rest = sanitizeInt(v, 3)) } }
            }
        }
    }
}

@Composable
private fun LabeledInline(label: String, value: String, keyboardType: KeyboardType, modifier: Modifier, onChange: (String) -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        InlineField(value, onChange, keyboardType, TextAlign.Center, big = false)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InlineField(
    value: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType,
    textAlign: TextAlign,
    big: Boolean,
) {
    val style = (if (big) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge).copy(
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = textAlign,
    )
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
                contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart,
            ) { inner() }
        },
    )
}

@Composable
private fun RawTextCard(text: String, startExpanded: Boolean) {
    var expanded by remember { mutableStateOf(startExpanded) }
    AppCard(onClick = { expanded = !expanded }) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TextSnippet, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text("Texto lido", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text.ifBlank { "(nada)" },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
