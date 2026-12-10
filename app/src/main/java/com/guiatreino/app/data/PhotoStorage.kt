package com.guiatreino.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Cuida dos arquivos de foto:
 * - cria um arquivo temporário para a câmera do sistema gravar;
 * - copia a foto (da câmera ou da galeria) para a pasta interna do app,
 *   corrigindo a rotação e reduzindo o tamanho.
 */
object PhotoStorage {

    /** Lado maior da foto salva, em pixels. */
    private const val MAX_SIDE = 1600
    private const val JPEG_QUALITY = 85

    fun newCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "captura_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** Retorna o caminho do arquivo salvo, ou null se não conseguiu ler a imagem. */
    suspend fun importPhoto(context: Context, source: Uri): String? = withContext(Dispatchers.IO) {
        val result: String? = try {
            decodeAndSave(context, source)
        } catch (e: Exception) {
            null
        }
        clearCameraCache(context)
        result
    }

    fun deleteFile(path: String) {
        runCatching { File(path).delete() }
    }

    private fun decodeAndSave(context: Context, source: Uri): String? {
        val resolver = context.contentResolver

        // 1) Lê só as dimensões
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        // 2) Decodifica já reduzida (potência de 2) para economizar memória
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: return null

        // 3) Corrige rotação (EXIF) e ajusta o tamanho final
        val rotation = resolver.openInputStream(source)?.use { exifRotation(it) } ?: 0
        val longest = maxOf(decoded.width, decoded.height)
        val scale = if (longest > MAX_SIDE) MAX_SIDE.toFloat() / longest else 1f
        val matrix = Matrix().apply {
            if (scale != 1f) postScale(scale, scale)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        val finalBitmap = if (matrix.isIdentity) {
            decoded
        } else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        }

        // 4) Salva em JPEG na pasta interna do app
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val out = File(dir, "foto_${System.currentTimeMillis()}.jpg")
        FileOutputStream(out).use { finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }

        if (finalBitmap !== decoded) finalBitmap.recycle()
        decoded.recycle()
        return out.absolutePath
    }

    private fun exifRotation(input: InputStream): Int =
        when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

    private fun clearCameraCache(context: Context) {
        File(context.cacheDir, "camera").listFiles()?.forEach { it.delete() }
    }
}
