@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.BuildConfig
import com.meutreino.app.data.Prefs
import com.meutreino.app.notify.Notifications
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    vm: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val theme by vm.theme.collectAsStateWithLifecycle()
    val reminder by vm.reminder.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val userWeight by vm.userWeight.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.events.collect { snackbar.showSnackbar(it) } }
    var pickTime by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmImport = uri
    }

    Scaffold(
        topBar = { AppTopBar(title = "Ajustes", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---- Aparência ----
            item(key = "themeTitle") { SectionHeader("Aparência") }
            item(key = "theme") {
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            val options = listOf(
                                Prefs.THEME_DARK to "Escuro",
                                Prefs.THEME_LIGHT to "Claro",
                                Prefs.THEME_SYSTEM to "Sistema",
                            )
                            options.forEachIndexed { i, (mode, label) ->
                                SegmentedButton(
                                    selected = theme == mode,
                                    onClick = { vm.setTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                                ) { Text(label) }
                            }
                        }
                    }
                }
            }

            // ---- Perfil ----
            item(key = "profileTitle") { SectionHeader("Perfil") }
            item(key = "profile") {
                var text by remember { mutableStateOf(if (userWeight > 0) userWeight.fmtNum() else "") }
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(Icons.Default.LocalFireDepartment)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Seu peso", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Usado na estimativa de calorias. Se você registrar o peso em Progresso › Corpo, o último registro é usado.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = text,
                            onValueChange = {
                                text = sanitizeDecimal(it)
                                vm.setUserWeight(text.toDecimalOrNull() ?: 0.0)
                            },
                            label = { Text("Peso (kg)") },
                            placeholder = { Text("75") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // ---- Lembretes ----
            item(key = "remTitle") { SectionHeader("Lembretes de treino") }
            item(key = "reminder") {
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(Icons.Default.NotificationsActive)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Me lembrar de treinar", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Não avisa se você já treinou no dia",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = reminder.enabled,
                                onCheckedChange = { vm.setReminder(reminder.copy(enabled = it)) },
                            )
                        }
                        if (reminder.enabled) {
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val labels = listOf("S", "T", "Q", "Q", "S", "S", "D")
                                labels.forEachIndexed { i, label ->
                                    val day = i + 1
                                    val selected = day in reminder.days
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(CircleShape)
                                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                                            .clickable {
                                                val days = if (selected) reminder.days - day else reminder.days + day
                                                vm.setReminder(reminder.copy(days = days))
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            FilledTonalButton(onClick = { pickTime = true }) {
                                Icon(Icons.Default.Schedule, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Às %02d:%02d".format(reminder.hour, reminder.minute))
                            }
                            if (!Notifications.canNotify(context)) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "As notificações do app estão desligadas nas configurações do Android.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            // ---- Backup ----
            item(key = "backupTitle") { SectionHeader("Backup") }
            item(key = "backup") {
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(Icons.Default.CloudUpload)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Salvar tudo num arquivo", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Fichas, treinos, medidas e fotos. Salve no Google Drive para não perder nada se trocar de celular.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    val stamp = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                                    exportLauncher.launch("dor-e-sofrimento-$stamp.zip")
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Exportar")
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Restaurar")
                            }
                        }
                        if (busy) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // ---- Sobre ----
            item(key = "about") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(Brand.Gradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Dor e Sofrimento", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Versão ${BuildConfig.VERSION_NAME}\nSem dor, sem ganho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = reminder.hour, initialMinute = reminder.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text("Horário do lembrete") },
            text = { TimeInput(state = state) },
            confirmButton = {
                Button(onClick = {
                    vm.setReminder(reminder.copy(hour = state.hour, minute = state.minute))
                    pickTime = false
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancelar") } },
        )
    }

    confirmImport?.let { uri ->
        ConfirmDialog(
            title = "Restaurar backup?",
            text = "Todos os dados atuais do app serão substituídos pelos do arquivo. Isso não pode ser desfeito.",
            confirmLabel = "Restaurar",
            onConfirm = {
                confirmImport = null
                vm.import(uri)
            },
            onDismiss = { confirmImport = null },
        )
    }
}

@Composable
private fun IconBubble(icon: ImageVector) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
