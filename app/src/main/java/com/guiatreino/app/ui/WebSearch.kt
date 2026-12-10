@file:OptIn(ExperimentalMaterial3Api::class)

package com.guiatreino.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Busca de imagens dentro do app. Você navega, toca e segura numa imagem,
 * recorta como quiser e ela fica salva no exercício.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebSearchScreen(
    query: String,
    onImage: (Uri) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    val crop = rememberCropper { cropped -> onImage(cropped) }

    BackHandler {
        val w = webView
        if (w != null && w.canGoBack()) w.goBack() else onBack()
    }

    Scaffold(
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                TopAppBar(
                    title = {
                        Column {
                            Text("Buscar imagem")
                            Text(query, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Toque numa imagem para ampliar. Depois toque e segure nela para usar.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (progress in 1..99) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webViewClient = WebViewClient()
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        // Tocar e segurar numa imagem → pegar o endereço dela
                        setOnLongClickListener { v ->
                            val w = v as WebView
                            val hit = w.hitTestResult
                            when (hit.type) {
                                WebView.HitTestResult.IMAGE_TYPE -> {
                                    hit.extra?.let { chosen = it }
                                    true
                                }
                                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                                    val handler = Handler(Looper.getMainLooper()) { msg ->
                                        val src = msg.data.getString("src") ?: hit.extra
                                        if (src != null) chosen = src
                                        true
                                    }
                                    w.requestImageRef(handler.obtainMessage())
                                    true
                                }
                                else -> false
                            }
                        }
                        loadUrl("https://www.google.com/search?tbm=isch&q=" + Uri.encode(query))
                        webView = this
                    }
                },
            )
            if (downloading) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { webView?.destroy() }
    }

    chosen?.let { src ->
        AlertDialog(
            onDismissRequest = { chosen = null },
            title = { Text("Usar esta imagem?") },
            text = {
                AsyncImage(
                    model = src,
                    contentDescription = "Imagem escolhida",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(MaterialTheme.shapes.medium),
                )
            },
            confirmButton = {
                Button(onClick = {
                    chosen = null
                    downloading = true
                    scope.launch {
                        val uri = downloadImage(context, src)
                        downloading = false
                        if (uri != null) crop(uri)
                        else Toast.makeText(context, "Não consegui baixar essa imagem. Tente abrir ela maior e segurar de novo.", Toast.LENGTH_LONG).show()
                    }
                }) { Text("Recortar e usar") }
            },
            dismissButton = { TextButton(onClick = { chosen = null }) { Text("Cancelar") } },
        )
    }
}

/** Baixa a imagem (endereço da web ou imagem embutida "data:") para um arquivo temporário. */
private suspend fun downloadImage(context: Context, src: String): Uri? = withContext(Dispatchers.IO) {
    try {
        val dir = File(context.cacheDir, "web").apply {
            mkdirs()
            listFiles()?.forEach { it.delete() }
        }
        val out = File(dir, "img_${System.currentTimeMillis()}.jpg")
        if (src.startsWith("data:")) {
            val data = src.substringAfter(",", "")
            if (data.isEmpty()) return@withContext null
            out.writeBytes(Base64.decode(data, Base64.DEFAULT))
        } else {
            var url = URL(src)
            var conn: HttpURLConnection? = null
            for (attempt in 0..5) {
                val c = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                }
                val code = c.responseCode
                val location = c.getHeaderField("Location")
                if (code in 300..399 && location != null) {
                    // Redirecionamento entre http e https
                    url = URL(url, location)
                    c.disconnect()
                    continue
                }
                if (code !in 200..299) {
                    c.disconnect()
                    return@withContext null
                }
                conn = c
                break
            }
            val ok = conn ?: return@withContext null
            ok.inputStream.use { input -> out.outputStream().use { input.copyTo(it) } }
            ok.disconnect()
        }
        if (out.length() < 1000) null else Uri.fromFile(out)
    } catch (e: Exception) {
        null
    }
}
