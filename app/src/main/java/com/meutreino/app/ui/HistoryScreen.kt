@file:OptIn(ExperimentalMaterial3Api::class)

package com.meutreino.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meutreino.app.data.SessionSummary

@Composable
fun HistoryScreen(
    onTab: (MainTab) -> Unit,
    onOpenSession: (Long) -> Unit,
    vm: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val sessions by vm.sessions.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Histórico") }) },
        bottomBar = { MainTabBar(MainTab.HISTORY, onTab) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val list = sessions
            if (list != null && list.isEmpty()) {
                item(key = "empty") {
                    EmptyState("Nenhum treino finalizado", "Seus treinos aparecem aqui depois que você toca em \"Finalizar treino\".")
                }
            }
            if (list != null) {
                items(list, key = { it.session.id }) { summary ->
                    SessionCard(summary, onClick = { onOpenSession(summary.session.id) })
                }
            }
        }
    }
}

@Composable
private fun SessionCard(summary: SessionSummary, onClick: () -> Unit) {
    val s = summary.session
    val duration = (s.finishedAt ?: s.startedAt) - s.startedAt
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(s.routineName, style = MaterialTheme.typography.titleMedium)
            Text(
                formatDateTime(s.startedAt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${formatDuration(duration)}  ·  ${summary.setCount} séries  ·  ${summary.volume.fmtThousands()} kg levantados",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
