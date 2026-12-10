package com.guiatreino.app.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.activity.compose.rememberLauncherForActivityResult
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView

/**
 * Abre a tela de recorte (arrastar os cantos, girar) e devolve a imagem recortada.
 * Retorna uma função: chame com a imagem de origem.
 */
@Composable
fun rememberCropper(onCropped: (Uri) -> Unit): (Uri) -> Unit {
    val current by rememberUpdatedState(onCropped)
    val launcher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) result.uriContent?.let { current(it) }
    }
    return remember(launcher) {
        { source: Uri ->
            launcher.launch(
                CropImageContractOptions(
                    source,
                    CropImageOptions(
                        guidelines = CropImageView.Guidelines.ON,
                        fixAspectRatio = false,
                        allowRotation = true,
                        allowFlipping = false,
                        activityTitle = "Recortar foto",
                        cropMenuCropButtonTitle = "Usar",
                        outputCompressFormat = Bitmap.CompressFormat.JPEG,
                        outputCompressQuality = 90,
                        imageSourceIncludeCamera = false,
                        imageSourceIncludeGallery = false,
                    ),
                )
            )
        }
    }
}
