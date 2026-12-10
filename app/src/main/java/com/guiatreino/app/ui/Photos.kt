@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.guiatreino.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.guiatreino.app.data.Photo
import com.guiatreino.app.data.PhotoStorage

/** Miniatura do aparelho (ou ícone quando não há foto). */
@Composable
fun Thumb(photo: Photo?, size: Dp, modifier: Modifier = Modifier, drawing: Boolean = false) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(if (drawing) Color.White else MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            AsyncImage(
                model = photo.model,
                contentDescription = if (drawing) "Ilustração do exercício" else "Foto do aparelho",
                contentScale = if (drawing) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (drawing) 4.dp else 0.dp),
            )
        } else {
            Icon(
                Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(size * 0.42f),
            )
        }
    }
}

/** Abre a câmera ou a galeria e devolve a foto escolhida. */
class PhotoPicker(val camera: () -> Unit, val gallery: () -> Unit)

@Composable
fun rememberPhotoPicker(onPhoto: (Uri) -> Unit): PhotoPicker {
    val context = LocalContext.current
    val current by rememberUpdatedState(onPhoto)
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    // Toda foto passa pelo recorte antes de ser salva
    val crop = rememberCropper { cropped -> current(cropped) }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pending
        pending = null
        if (ok && u != null) crop(Uri.parse(u))
    }
    val gal = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) crop(uri)
    }
    return remember(cam, gal) {
        PhotoPicker(
            camera = {
                val uri = PhotoStorage.newCameraUri(context)
                pending = uri.toString()
                try {
                    cam.launch(uri)
                } catch (e: ActivityNotFoundException) {
                    pending = null
                    Toast.makeText(context, "Nenhum app de câmera encontrado", Toast.LENGTH_SHORT).show()
                }
            },
            gallery = { gal.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
    }
}

/** Imagem com zoom de pinça e toque duplo. */
@Composable
private fun ZoomableImage(model: Any, onZoomChanged: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(o: Offset, s: Float): Offset {
        val mx = box.width * (s - 1f) / 2f
        val my = box.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    val state = rememberTransformableState { zoom, pan, _ ->
        val s = (scale * zoom).coerceIn(1f, 5f)
        offset = clamp(offset + pan, s)
        scale = s
        onZoomChanged(scale > 1.01f)
    }

    AsyncImage(
        model = model,
        contentDescription = "Foto do aparelho",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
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
            .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
    )
}

/** Fotos em tela cheia. Só as fotos que você adicionou podem ser apagadas. */
@Composable
fun PhotoViewer(
    photos: List<Photo>,
    startIndex: Int,
    onDelete: (Photo) -> Unit,
    onRecrop: (Photo) -> Unit,
    onDismiss: () -> Unit,
) {
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    var zoomed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Photo?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, photos.lastIndex)) { photos.size }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { page ->
                photos.getOrNull(page)?.let { p -> key(p.model) { ZoomableImage(p.model) { zoomed = it } } }
            }
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val current = photos.getOrNull(pager.currentPage)
                if (current?.isUser == true) {
                    FilledTonalIconButton(onClick = { onRecrop(current) }) {
                        Icon(Icons.Default.Crop, contentDescription = "Recortar foto")
                    }
                    FilledTonalIconButton(onClick = { confirm = current }) {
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
    confirm?.let { p ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Apagar foto?") },
            confirmButton = {
                Button(onClick = {
                    confirm = null
                    onDelete(p)
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } },
        )
    }
}
