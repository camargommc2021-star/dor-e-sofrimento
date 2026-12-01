@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Passa pelos aparelhos sem foto, um por vez: tirar foto, galeria ou pular.
 * Ao salvar a foto, já vai para o próximo.
 */
@Composable
fun PhotoModeScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    vm: PhotoModeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val targets by vm.targets.collectAsStateWithLifecycle()
    val title by vm.title.collectAsStateWithLifecycle()
    val capture = rememberPhotoCapture { id, uri -> vm.addPhoto(id, uri) }
    val skipped = remember { mutableStateListOf<Long>() }

    val all = targets.orEmpty()
    val withPhoto = all.count { it.photoCount > 0 }
    val pending = all.filter { it.photoCount == 0 }
    val current = pending.firstOrNull { it.exercise.id !in skipped } ?: pending.firstOrNull()?.takeIf { skipped.isEmpty() }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Fotografar aparelhos",
                subtitle = if (targets != null) "$title · $withPhoto de ${all.size} com foto" else null,
                onBack = onBack,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "progress") {
                LinearProgressIndicator(
                    progress = { if (all.isEmpty()) 0f else withPhoto.toFloat() / all.size },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    drawStopIndicator = {},
                )
            }

            item(key = "current") {
                when {
                    targets == null -> Spacer(Modifier.height(240.dp))
                    all.isEmpty() -> EmptyState(
                        "Nenhum aparelho",
                        "Crie uma ficha com exercícios primeiro.",
                        icon = Icons.Default.PhotoCamera,
                    )
                    pending.isEmpty() -> EmptyState(
                        "Todos os aparelhos com foto! 📸",
                        "Agora é só treinar. Para trocar uma foto, toque no aparelho na lista abaixo.",
                        icon = Icons.Default.CheckCircle,
                    )
                    current == null -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            "Você pulou os que faltam",
                            "${pending.size} aparelho(s) ainda sem foto.",
                            icon = Icons.Default.SkipNext,
                        )
                        Button(onClick = { skipped.clear() }) { Text("Voltar aos pulados") }
                    }
                    else -> AnimatedContent(
                        targetState = current,
                        transitionSpec = {
                            (fadeIn() + slideInHorizontally { it / 4 }) togetherWith (fadeOut() + slideOutHorizontally { -it / 4 })
                        },
                        contentKey = { it.exercise.id },
                        label = "current",
                    ) { target ->
                        CurrentCard(
                            target = target,
                            position = all.indexOf(target) + 1,
                            total = all.size,
                            onCamera = { capture.camera(target.exercise.id) },
                            onGallery = { capture.gallery(target.exercise.id) },
                            onSkip = { skipped += target.exercise.id },
                        )
                    }
                }
            }

            if (all.isNotEmpty()) {
                item(key = "listTitle") { SectionHeader("Aparelhos") }
                items(all, key = { it.exercise.id }) { t ->
                    val isCurrent = t.exercise.id == current?.exercise?.id
                    AppCard(
                        onClick = { onOpenExercise(t.exercise.id) },
                        color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            PhotoThumb(
                                t.firstPhoto,
                                48.dp,
                                onClick = if (t.photoCount == 0) ({ capture.camera(t.exercise.id) }) else null,
                                emptyIcon = Icons.Default.AddAPhoto,
                                emptyTint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.exercise.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    t.routineName ?: t.exercise.muscleGroup,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (t.photoCount > 0) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Com foto", tint = MaterialTheme.colorScheme.tertiary)
                            } else if (t.exercise.id in skipped) {
                                Text("pulado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentCard(
    target: PhotoTarget,
    position: Int,
    total: Int,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onSkip: () -> Unit,
) {
    GradientCard {
        Text("APARELHO $position DE $total", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(4.dp))
        Text(
            target.exercise.name,
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val sub = listOfNotNull(target.routineName, target.exercise.muscleGroup.takeIf { it.isNotBlank() }).joinToString(" · ")
        if (sub.isNotBlank()) {
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        }
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(MaterialTheme.shapes.large)
                .background(Color.White.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Dica: pegue o aparelho inteiro e, se quiser,\ntire outra da regulagem do banco",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onCamera,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1A0A05)),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Icon(Icons.Default.PhotoCamera, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Tirar foto", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onGallery,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Galeria")
            }
            OutlinedButton(
                onClick = onSkip,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.SkipNext, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Pular")
            }
        }
    }
}
