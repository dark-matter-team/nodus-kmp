package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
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
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.ui.theme.NebulaBackground
import com.darkmatter.nodus.ui.theme.NodusColors

// Від цієї ширини картка вузла стоїть праворуч від полотна, як панель у десктопному макеті
private val WideLayout = 840.dp
private val SidePanelWidth = 380.dp
// Місце під шапку з кнопкою Back, щоб бічна панель під неї не заходила
private val HeaderHeight = 56.dp

/**
 * Дерево цілі на полотні з карткою вибраного вузла. На телефоні картка з'являється під
 * деревом після тапу по зірці, на десктопі панель праворуч є завжди.
 */
@Composable
fun RoadmapScreen(
    roadmapId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoadmapViewModel = viewModel(key = roadmapId) { RoadmapViewModel(roadmapId) },
) {
    val state by viewModel.uiState.collectAsState()
    var selectedNodeId by rememberSaveable(roadmapId) { mutableStateOf<String?>(null) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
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
                TreeWithSheet(
                    roadmap = s.roadmap,
                    selectedNodeId = selectedNodeId,
                    onSelect = { selectedNodeId = it },
                    wide = maxWidth >= WideLayout,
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

@Composable
private fun TreeWithSheet(
    roadmap: RoadmapFullDto,
    selectedNodeId: String?,
    onSelect: (String?) -> Unit,
    wide: Boolean,
) {
    val selectedNode = roadmap.nodes.firstOrNull { it.id == selectedNodeId }
    val canvas: @Composable (Modifier) -> Unit = { canvasModifier ->
        TreeCanvas(
            nodes = roadmap.nodes,
            fitKey = roadmap.id,
            selectedNodeId = selectedNode?.id,
            onNodeClick = { node -> onSelect(node?.id) },
            modifier = canvasModifier,
        )
    }
    if (wide) {
        Row(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            canvas(Modifier.weight(1f))
            NodeSheet(
                node = selectedNode,
                onClose = null,
                modifier = Modifier
                    .width(SidePanelWidth)
                    .fillMaxHeight()
                    .padding(start = 8.dp, end = 16.dp, top = HeaderHeight, bottom = 16.dp),
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f)) { canvas(Modifier) }
            if (selectedNode != null) {
                NodeSheet(
                    node = selectedNode,
                    onClose = { onSelect(null) },
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.5f).padding(12.dp),
                )
            }
        }
    }
}
