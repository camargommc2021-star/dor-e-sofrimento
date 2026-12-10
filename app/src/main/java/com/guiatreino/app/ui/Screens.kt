@file:OptIn(ExperimentalMaterial3Api::class)

package com.guiatreino.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.guiatreino.app.data.Guide
import com.guiatreino.app.data.GuideExercise
import com.guiatreino.app.data.Photo

// ===================== Início: biblioteca e fichas =====================

@Composable
fun HomeScreen(
    guide: Guide,
    photosOf: (GuideExercise) -> List<Photo>,
    tab: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    onOpen: (exerciseId: String, fichaIndex: Int, itemIndex: Int) -> Unit,
    onRenameFicha: (Int, String) -> Unit,
    onDeleteFicha: (Int) -> Unit,
    onApplySeriesToAll: (Int, String) -> Unit,
    onGoImport: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    val q = query.trim()
    val filtered = remember(q, group, guide) {
        guide.sortedExercises.filter { e ->
            (group == null || e.group == group) &&
                (q.isEmpty() || e.name.contains(q, ignoreCase = true) || e.group.contains(q, ignoreCase = true) ||
                    e.muscles.contains(q, ignoreCase = true))
        }
    }
    val byGroup = remember(filtered) {
        filtered.groupBy { it.group }.toSortedMap(compareBy { g -> guide.groups.indexOf(g).let { if (it < 0) 999 else it } })
    }
    val ficha = guide.fichas.getOrNull(selected) ?: guide.fichas.firstOrNull()
    val fichaIndex = if (ficha == null) -1 else guide.fichas.indexOf(ficha)
    var showCredits by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var allSeries by remember { mutableStateOf(false) }
    if (showCredits) CreditsDialog { showCredits = false }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = bottomBar) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) {
                    Text(
                        if (tab == 0) "Exercícios" else "Minhas fichas",
                        style = MaterialTheme.typography.displaySmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (tab == 0) {
                        Text(
                            "${guide.exercises.size}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { showCredits = true }) {
                        Icon(Icons.Default.Info, contentDescription = "Sobre e créditos", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (tab == 0) {
                // ---------- Biblioteca ----------
                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        placeholder = { Text("Buscar exercício, aparelho ou músculo") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Limpar") } }
                        } else null,
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item(key = "groups") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(selected = group == null, onClick = { group = null }, label = { Text("Todos") })
                        }
                        items(guide.groups) { g ->
                            FilterChip(
                                selected = group == g,
                                onClick = { group = if (group == g) null else g },
                                label = { Text(g) },
                                leadingIcon = {
                                    Box(
                                        Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(groupColor(g))
                                    )
                                },
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "Nada encontrado. Tente outro nome.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                byGroup.forEach { (g, list) ->
                    item(key = "g_$g") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp, start = 2.dp)) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(groupColor(g))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(g, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                            Text("${list.size}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(list, key = { "e_${it.id}" }) { ex ->
                        ExerciseRow(number = null, exercise = ex, prescription = null, photo = photosOf(ex).firstOrNull()) {
                            onOpen(ex.id, -1, -1)
                        }
                    }
                }
            } else if (ficha == null) {
                // ---------- Sem fichas ----------
                item(key = "noFichas") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Default.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Nenhuma ficha", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Importe suas fichas de um print, PDF ou texto.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onGoImport) { Text("Importar fichas") }
                    }
                }
            } else {
                // ---------- Minhas fichas ----------
                item(key = "fichas") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(guide.fichas) { i, f ->
                            val isSel = i == fichaIndex
                            val short = f.name.removePrefix("Treino ").trim()
                            Column(
                                Modifier
                                    .widthIn(min = 92.dp, max = 160.dp)
                                    .clip(MaterialTheme.shapes.large)
                                    .background(if (isSel) Plate.Yellow else MaterialTheme.colorScheme.surfaceContainer)
                                    .clickable { onSelect(i) }
                                    .padding(14.dp),
                            ) {
                                Text(
                                    short,
                                    style = if (short.length <= 3) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    f.focus.ifBlank { "${f.items.size} exercícios" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                item(key = "title") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp, start = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(ficha.name, style = MaterialTheme.typography.headlineMedium)
                            if (ficha.focus.isNotBlank()) {
                                Text(ficha.focus, style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "${ficha.items.size} exercícios. Toque num deles para ver e editar as séries.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Opções da ficha") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Mudar séries de todos") },
                                    leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        allSeries = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Renomear ficha") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        renaming = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Apagar ficha") },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        deleting = true
                                    },
                                )
                            }
                        }
                    }
                }
                itemsIndexed(ficha.items, key = { i, it -> "f${fichaIndex}_${i}_${it.exerciseId}" }) { i, item ->
                    val ex = guide.exercises[item.exerciseId] ?: return@itemsIndexed
                    ExerciseRow(
                        number = i + 1,
                        exercise = ex,
                        prescription = item.prescription,
                        photo = photosOf(ex).firstOrNull(),
                        onClick = { onOpen(ex.id, fichaIndex, i) },
                    )
                }
            }
        }
    }

    if (ficha != null) {
        if (renaming) {
            var name by remember { mutableStateOf(ficha.name) }
            AlertDialog(
                onDismissRequest = { renaming = false },
                title = { Text("Renomear ficha") },
                text = { OutlinedTextField(value = name, onValueChange = { name = it.take(50) }, singleLine = true) },
                confirmButton = {
                    Button(onClick = {
                        renaming = false
                        onRenameFicha(fichaIndex, name.trim())
                    }, enabled = name.isNotBlank()) { Text("Salvar") }
                },
                dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancelar") } },
            )
        }
        if (deleting) {
            AlertDialog(
                onDismissRequest = { deleting = false },
                title = { Text("Apagar \"${ficha.name}\"?") },
                text = { Text("Os exercícios e as fotos continuam salvos.") },
                confirmButton = {
                    Button(onClick = {
                        deleting = false
                        onDeleteFicha(fichaIndex)
                    }) { Text("Apagar") }
                },
                dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancelar") } },
            )
        }
        if (allSeries) {
            SeriesEditorDialog(
                title = "Séries de todos os exercícios",
                subtitle = "Vale para todos de \"${ficha.name}\", menos cardio por tempo.",
                initial = "3 × 15/12/10",
                onSave = {
                    allSeries = false
                    onApplySeriesToAll(fichaIndex, it)
                },
                onDismiss = { allSeries = false },
            )
        }
    }
}

@Composable
private fun ExerciseRow(number: Int?, exercise: GuideExercise, prescription: String?, photo: Photo?, onClick: () -> Unit) {
    val thumb = photo ?: exercise.exampleModels.lastOrNull()?.let { Photo(it, null) }
    val isDrawing = photo == null && thumb != null
    val color = groupColor(exercise.group)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (number != null) {
                // A ordem na ficha é uma sequência de verdade
                Text(
                    "$number",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(30.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Box(
                Modifier
                    .width(4.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
            Spacer(Modifier.width(10.dp))
            Thumb(thumb, 64.dp, drawing = isDrawing)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                if (prescription != null) {
                    MiniPlates(prescription)
                } else {
                    Text(exercise.group, style = MaterialTheme.typography.labelMedium, color = color)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = if (number != null) 50.dp else 14.dp))
    }
}

@Composable
private fun Tag(text: String, color: Color, icon: ImageVector? = null) {
    Row(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

// ===================== Busca =====================

@Composable
fun SearchScreen(
    guide: Guide,
    photosOf: (GuideExercise) -> List<Photo>,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val results = remember(q) {
        guide.sortedExercises.filter {
            q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.group.contains(q, ignoreCase = true) ||
                it.muscles.contains(q, ignoreCase = true)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        placeholder = { Text("Exercício, grupo ou músculo") },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (results.isEmpty()) {
                item { Text("Nada encontrado.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(results, key = { it.id }) { ex ->
                ExerciseRow(number = guide.sortedExercises.indexOf(ex) + 1, exercise = ex, prescription = null, photo = photosOf(ex).firstOrNull()) {
                    onOpen(ex.id)
                }
            }
        }
    }
}

// ===================== Exercício: aparelho + como fazer =====================

@Composable
fun ExerciseScreen(
    guide: Guide,
    exerciseId: String,
    fichaIndex: Int?,
    itemIndex: Int?,
    photosOf: (GuideExercise) -> List<Photo>,
    onAddPhoto: (String, Uri) -> Unit,
    onDeletePhoto: (String, Photo) -> Unit,
    onReplacePhoto: (String, String, Uri) -> Unit,
    onSearchWeb: (String) -> Unit,
    onEditPrescription: (fichaIndex: Int, itemIndex: Int, prescription: String) -> Unit,
    onOpen: (exerciseId: String, itemIndex: Int) -> Unit,
    onBack: () -> Unit,
) {
    val ex = guide.exercises[exerciseId] ?: run {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    val photos = photosOf(ex)
    val picker = rememberPhotoPicker { uri -> onAddPhoto(ex.id, uri) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    // Recortar de novo uma foto já salva
    var recropping by remember { mutableStateOf<String?>(null) }
    val recrop = rememberCropper { uri ->
        recropping?.let { old -> onReplacePhoto(ex.id, old, uri) }
        recropping = null
    }

    // Posição na ficha (para "anterior / próximo")
    val ficha = fichaIndex?.let { guide.fichas.getOrNull(it) }
    val pos = when {
        ficha == null -> -1
        itemIndex != null && ficha.items.getOrNull(itemIndex)?.exerciseId == ex.id -> itemIndex
        else -> ficha.items.indexOfFirst { it.exerciseId == ex.id }
    }
    val prescription = ficha?.items?.getOrNull(pos)?.prescription
    val prev = if (ficha != null && pos > 0) ficha.items[pos - 1].exerciseId to (pos - 1) else null
    val next = if (ficha != null && pos >= 0 && pos < ficha.items.lastIndex) ficha.items[pos + 1].exerciseId to (pos + 1) else null
    var editingSeries by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(ex.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (ficha != null && pos >= 0) {
                            Text(
                                "${ficha.name}, ${pos + 1} de ${ficha.items.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            if (ficha != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(onClick = { prev?.let { onOpen(it.first, it.second) } }, enabled = prev != null, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = null)
                            Text("Anterior")
                        }
                        Button(onClick = { next?.let { onOpen(it.first, it.second) } }, enabled = next != null, modifier = Modifier.weight(1f)) {
                            Text("Próximo")
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---- Nome do exercício e grupo ----
            item(key = "head") {
                Column(Modifier.padding(top = 4.dp)) {
                    Text(ex.name, style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .width(22.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(groupColor(ex.group))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(ex.group, style = MaterialTheme.typography.titleSmall, color = groupColor(ex.group))
                    }
                }
            }

            // ---- Foto do aparelho ----
            item(key = "photo") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    if (photos.isEmpty()) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .clickable { picker.camera() },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Plate.Yellow),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary) }
                            Spacer(Modifier.height(10.dp))
                            Text("Fotografe este aparelho", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Na próxima vez ele aparece aqui",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        val pager = rememberPagerState { photos.size }
                        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                            photos.getOrNull(page)?.let { p ->
                                AsyncImage(
                                    model = p.model,
                                    contentDescription = "Foto do aparelho",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { viewerIndex = page },
                                )
                            }
                        }
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                        )
                        Icon(
                            Icons.Default.ZoomIn,
                            contentDescription = "Toque para ampliar",
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                        )
                        if (photos.size > 1) {
                            Row(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                repeat(photos.size) { i ->
                                    Box(
                                        Modifier
                                            .size(if (i == pager.currentPage) 8.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.5f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item(key = "photoButtons") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoSourceButton(Icons.Default.PhotoCamera, "Câmera", Modifier.weight(1f), picker.camera)
                    PhotoSourceButton(Icons.Default.PhotoLibrary, "Galeria", Modifier.weight(1f), picker.gallery)
                    PhotoSourceButton(Icons.Default.TravelExplore, "Internet", Modifier.weight(1f)) { onSearchWeb(ex.id) }
                }
            }

            // ---- Séries desta ficha (editável) ----
            if (ficha != null && pos >= 0 && prescription != null) {
                item(key = "series") {
                    SeriesCard(prescription) { editingSeries = true }
                }
            }

            // ---- Vídeo de exemplo ----
            item(key = "video") {
                Button(
                    onClick = { openVideo(context, ex.videoQuery) },
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.YouTube, contentColor = Color.White),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Icon(Icons.Default.PlayCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Ver vídeo de exemplo", style = MaterialTheme.typography.titleSmall)
                }
            }

            // ---- Exemplo do movimento (ilustração animada) ----
            if (ex.examples.isNotEmpty()) {
                item(key = "example") { ExampleCard(ex.exampleModels) }
            }

            // ---- Músculos ----
            if (ex.muscles.isNotBlank()) item(key = "muscles") {
                InfoCard(Icons.Default.AccessibilityNew, "Músculos trabalhados") {
                    Text(ex.muscles, style = MaterialTheme.typography.bodyLarge)
                }
            }

            // ---- Como fazer ----
            if (ex.steps.isNotEmpty()) item(key = "steps") {
                InfoCard(Icons.Default.FormatListNumbered, "Como fazer") {
                    ex.steps.forEachIndexed { i, step ->
                        Row(Modifier.padding(vertical = 6.dp)) {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Plate.Yellow),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }
            }

            // ---- Dicas ----
            if (ex.tips.isNotEmpty()) item(key = "tips") {
                InfoCard(Icons.Default.Lightbulb, "Dicas e cuidados", accent = MaterialTheme.colorScheme.tertiary) {
                    ex.tips.forEach { tip ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 2.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(tip, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item(key = "note") {
                Text(
                    "Orientação geral. Ajuste a carga e a execução com o seu professor ou personal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (editingSeries && ficha != null && fichaIndex != null && pos >= 0) {
        SeriesEditorDialog(
            title = "Séries de ${ex.name}",
            subtitle = ficha.name,
            initial = prescription ?: "3 × 15",
            onSave = {
                editingSeries = false
                onEditPrescription(fichaIndex, pos, it)
            },
            onDismiss = { editingSeries = false },
        )
    }

    viewerIndex?.let { idx ->
        PhotoViewer(
            photos = photos,
            startIndex = idx,
            onDelete = { p -> onDeletePhoto(ex.id, p) },
            onRecrop = { p ->
                val path = p.path
                if (path != null) {
                    viewerIndex = null
                    recropping = path
                    recrop(Uri.fromFile(java.io.File(path)))
                }
            },
            onDismiss = { viewerIndex = null },
        )
    }
}

@Composable
private fun InfoCard(
    icon: ImageVector,
    title: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** Abre vídeos de exemplo no YouTube (app ou navegador). */
private fun openVideo(context: android.content.Context, query: String) {
    val url = "https://www.youtube.com/results?search_query=" + Uri.encode(query)
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Não encontrei um app para abrir o vídeo", Toast.LENGTH_SHORT).show()
    }
}

/** Ilustração do movimento: alterna início e fim como uma animação. Toque para pausar. */
@Composable
private fun ExampleCard(frames: List<String>) {
    var frame by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    LaunchedEffect(playing, frames) {
        while (playing && frames.size > 1) {
            kotlinx.coroutines.delay(1100)
            frame = (frame + 1) % frames.size
        }
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Animation, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(10.dp))
                Text("Exemplo do movimento", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { playing = !playing }) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = if (playing) "Pausar" else "Animar")
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.White)
                    .clickable { playing = !playing },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.Crossfade(targetState = frame, label = "frame") { f ->
                    AsyncImage(
                        model = frames.getOrNull(f),
                        contentDescription = if (f == 0) "Posição inicial" else "Posição final",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                frames.indices.forEach { i ->
                    FilterChip(
                        selected = frame == i,
                        onClick = {
                            playing = false
                            frame = i
                        },
                        label = { Text(if (i == 0) "Início" else "Fim") },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Ilustração: Everkinetic, CC BY-SA 4.0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Créditos das ilustrações (exigidos pela licença CC BY-SA 4.0). */
@Composable
fun CreditsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sobre e créditos") },
        text = {
            Text(
                "Guia do Treino – orientações gerais; confirme a execução com seu professor.\n\n" +
                    "Ilustrações dos exercícios: Everkinetic (everkinetic.com, de Greg Priday), " +
                    "via github.com/everkinetic/data, sob a licença Creative Commons " +
                    "Atribuição-CompartilhaIgual 4.0 (CC BY-SA 4.0). As imagens foram convertidas " +
                    "para tons de cinza e reduzidas, e continuam sob a mesma licença.\n\n" +
                    "Fotos dos aparelhos: tiradas por você."
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

@Composable
private fun PhotoSourceButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
