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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapFullDto

/** Дерево цілі. Вміст (полотно з вузлами) з'являється в KNU-43; тут шапка й стани завантаження. */
@Composable
fun RoadmapScreen(
    roadmapId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoadmapViewModel = viewModel(key = roadmapId) { RoadmapViewModel(roadmapId) },
) {
    val state by viewModel.uiState.collectAsState()

    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("Back") }
                Text(
                    text = (state as? RoadmapUiState.Content)?.roadmap?.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (val s = state) {
                    is RoadmapUiState.Loading -> CircularProgressIndicator()
                    is RoadmapUiState.Error -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(s.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        Button(onClick = viewModel::retry) { Text("Retry") }
                    }
                    is RoadmapUiState.Content -> RoadmapOverview(s.roadmap)
                }
            }
        }
    }
}

@Composable
private fun RoadmapOverview(roadmap: RoadmapFullDto) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        roadmap.description?.let { Text(it, textAlign = TextAlign.Center) }
        val completed = roadmap.nodes.count { it.status == NodeStatus.Completed }
        Text("$completed / ${roadmap.nodes.size} nodes completed", style = MaterialTheme.typography.bodySmall)
    }
}
