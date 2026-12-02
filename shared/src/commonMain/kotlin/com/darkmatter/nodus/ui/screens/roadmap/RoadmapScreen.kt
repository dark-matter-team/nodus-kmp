package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.ui.theme.NebulaBackground
import com.darkmatter.nodus.ui.theme.NodusColors

/** Дерево цілі на полотні. Тап по вузлу виділяє його; картка вузла відкриватиметься в KNU-47. */
@Composable
fun RoadmapScreen(
    roadmapId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoadmapViewModel = viewModel(key = roadmapId) { RoadmapViewModel(roadmapId) },
) {
    val state by viewModel.uiState.collectAsState()
    var selectedNodeId by rememberSaveable(roadmapId) { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        NebulaBackground()
        when (val s = state) {
            is RoadmapUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            is RoadmapUiState.Error -> Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(s.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                Button(onClick = viewModel::retry) { Text("Retry") }
            }
            is RoadmapUiState.Content -> if (s.roadmap.nodes.isEmpty()) {
                Text("This tree has no nodes yet", color = NodusColors.TreeLabel, modifier = Modifier.align(Alignment.Center))
            } else {
                TreeCanvas(
                    nodes = s.roadmap.nodes,
                    fitKey = s.roadmap.id,
                    selectedNodeId = selectedNodeId,
                    onNodeClick = { node -> selectedNodeId = node.id },
                    modifier = Modifier.safeDrawingPadding(),
                )
            }
        }
        // Шапка поверх полотна: вузли можуть заходити під неї під час прокрутки
        Row(
            modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Back", color = NodusColors.TreeLabel) }
            Text(
                text = (state as? RoadmapUiState.Content)?.roadmap?.title.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = NodusColors.TreeLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
