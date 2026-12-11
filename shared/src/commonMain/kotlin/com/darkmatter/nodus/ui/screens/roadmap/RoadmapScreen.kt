package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.ui.screens.goallab.GoalLabPalette
import com.darkmatter.nodus.ui.screens.goallab.PillButton
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NodusColors

/** Кнопка Back і назва дерева над світлим полотном. */
private val LightHeader = Color(0xFF652C81)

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
    val snackbarHostState = remember { SnackbarHostState() }
    // Вузол, видалення якого чекає підтвердження в діалозі
    var confirmDeleteId by rememberSaveable(roadmapId) { mutableStateOf<String?>(null) }

    // Помилки відміток і завершення (400/403 з текстом бекенда) та вітання із завершеним деревом
    val message = (state as? RoadmapUiState.Content)?.message
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.onMessageShown()
        }
    }
    // Щойно доданий вузол стає вибраним: полотно підсуває його у видиму частину, картка показує його кроки
    val createdNodeId = (state as? RoadmapUiState.Content)?.createdNodeId
    LaunchedEffect(createdNodeId) {
        if (createdNodeId != null) {
            selectedNodeId = createdNodeId
            viewModel.onCreatedNodeShown()
        }
    }

    val dark = LocalThemeState.current.isDark
    val headerColor = if (dark) NodusColors.TreeLabel else LightHeader
    val palette = if (dark) GoalLabPalette.Dark else GoalLabPalette.Light
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().treeBackdrop(dark))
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
                Text("This tree has no nodes yet", color = headerColor, modifier = Modifier.align(Alignment.Center))
            } else {
                TreeWithSheet(
                    state = s,
                    onToggleItem = viewModel::toggleItem,
                    onComplete = viewModel::completeNode,
                    onAddAfter = { viewModel.openNewNode(parentId = it) },
                    onEdit = viewModel::openEditNode,
                    onDelete = { confirmDeleteId = it },
                    selectedNodeId = selectedNodeId,
                    onSelect = { selectedNodeId = it },
                    wide = maxWidth >= WideLayout,
                    dark = dark,
                )
            }
        }
        // Шапка поверх полотна: вузли можуть заходити під неї під час прокрутки
        Row(
            modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Back", color = headerColor) }
            Text(
                text = (state as? RoadmapUiState.Content)?.roadmap?.title.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = headerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state is RoadmapUiState.Content) {
                // Новий вузол іде після вибраного; без вибору стає на початок дерева. У діалозі батька можна змінити
                PillButton(
                    text = "+ NODE",
                    fill = palette.accentFill,
                    textColor = palette.accentText,
                    enabled = true,
                    onClick = { viewModel.openNewNode(parentId = selectedNodeId) },
                    height = 34.dp,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp),
                )
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }

    val content = state as? RoadmapUiState.Content ?: return
    content.editor?.let { editor ->
        NodeEditorDialog(
            node = content.roadmap.nodes.firstOrNull { it.id == editor.nodeId },
            nodes = content.roadmap.nodes,
            editor = editor,
            onSave = viewModel::saveNode,
            onDismiss = viewModel::closeEditor,
        )
    }
    // Після видалення вузла вже нема в дереві, тож діалог зникає сам
    content.roadmap.nodes.firstOrNull { it.id == confirmDeleteId }?.let { node ->
        DeleteNodeDialog(
            node = node,
            deleting = content.deletingNodeId == node.id,
            onDelete = { viewModel.deleteNode(node.id) },
            onDismiss = { confirmDeleteId = null },
        )
    }
}

@Composable
private fun TreeWithSheet(
    state: RoadmapUiState.Content,
    onToggleItem: (String) -> Unit,
    onComplete: (String) -> Unit,
    onAddAfter: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    selectedNodeId: String?,
    onSelect: (String?) -> Unit,
    wide: Boolean,
    dark: Boolean,
) {
    val roadmap = state.roadmap
    val selectedNode = roadmap.nodes.firstOrNull { it.id == selectedNodeId }
    val sheet: @Composable (Modifier, (() -> Unit)?) -> Unit = { sheetModifier, onClose ->
        NodeSheet(
            node = selectedNode,
            onClose = onClose,
            onToggleItem = onToggleItem,
            onComplete = onComplete,
            onAddAfter = onAddAfter,
            onEdit = onEdit,
            onDelete = onDelete,
            pendingItemIds = state.pendingItemIds,
            completing = state.completingNodeId != null,
            modifier = sheetModifier,
        )
    }
    val canvas: @Composable (Modifier) -> Unit = { canvasModifier ->
        TreeCanvas(
            nodes = roadmap.nodes,
            fitKey = roadmap.id,
            selectedNodeId = selectedNode?.id,
            onNodeClick = { node -> onSelect(node?.id) },
            dark = dark,
            modifier = canvasModifier,
        )
    }
    if (wide) {
        Row(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            canvas(Modifier.weight(1f))
            sheet(
                Modifier
                    .width(SidePanelWidth)
                    .fillMaxHeight()
                    .padding(start = 8.dp, end = 16.dp, top = HeaderHeight, bottom = 16.dp),
                null,
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f)) { canvas(Modifier) }
            if (selectedNode != null) {
                sheet(Modifier.fillMaxWidth().fillMaxHeight(0.5f).padding(12.dp)) { onSelect(null) }
            }
        }
    }
}
