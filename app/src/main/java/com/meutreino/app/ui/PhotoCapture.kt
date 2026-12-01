package com.meutreino.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.meutreino.app.data.PhotoStorage

/** Abre a câmera ou a galeria para um exercício e devolve a foto escolhida. */
class PhotoCapture(
    private val openCamera: (Long) -> Unit,
    private val openGallery: (Long) -> Unit,
) {
    fun camera(exerciseId: Long) = openCamera(exerciseId)
    fun gallery(exerciseId: Long) = openGallery(exerciseId)
}

@Composable
fun rememberPhotoCapture(onPhoto: (exerciseId: Long, uri: Uri) -> Unit): PhotoCapture {
    val context = LocalContext.current
    val currentOnPhoto by rememberUpdatedState(onPhoto)
    // Sobrevive se o Android recriar a tela enquanto a câmera está aberta
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
    var targetId by rememberSaveable { mutableStateOf<Long?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingUri
        val id = targetId
        pendingUri = null
        if (ok && uri != null && id != null) currentOnPhoto(id, Uri.parse(uri))
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = targetId
        if (uri != null && id != null) currentOnPhoto(id, uri)
    }

    return remember(cameraLauncher, galleryLauncher) {
        PhotoCapture(
            openCamera = { id ->
                targetId = id
                val uri = PhotoStorage.newCameraUri(context)
                pendingUri = uri.toString()
                try {
                    cameraLauncher.launch(uri)
                } catch (e: ActivityNotFoundException) {
                    pendingUri = null
                    Toast.makeText(context, "Nenhum app de câmera encontrado", Toast.LENGTH_SHORT).show()
                }
            },
            openGallery = { id ->
                targetId = id
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
    }
}
