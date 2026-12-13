package com.darkmatter.nodus.ui.screens.roadmap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.ui.screens.goallab.GoalLabPalette
import com.darkmatter.nodus.ui.screens.goallab.PillButton
import com.darkmatter.nodus.ui.screens.goallab.goalLabTextStyle
import com.darkmatter.nodus.ui.screens.goallab.hoursLabel
import com.darkmatter.nodus.ui.screens.goallab.timeProgress
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NodusColors
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.ic_add
import nodus.shared.generated.resources.ic_arrow_back
import org.jetbrains.compose.resources.painterResource

/** Текст порожнього дерева на світлому полотні. */
private val LightHeader = Color(0xFF652C81)

// Матова шапка: майже непрозора смуга кольору фону, щоб дерево під нею не проглядало й не плутало
private val HeaderBarDark = Color(0xFF0B0640).copy(alpha = 0.9f)
private val HeaderBarLight = Color(0xFFF1D3F4).copy(alpha = 0.92f)
private val HeaderTitleDark = Color(0xFFF8F8F8)
private val HeaderSubtitleDark = Color(0xFFADA9DA)
private val HeaderSubtitleLight = Color(0xFF822CAD)
private val BackButtonSize = 40.dp

// Від цієї ширини картка вузла стоїть праворуч від полотна, як панель у десктопному макеті
private val WideLayout = 840.dp
private val SidePanelWidth = 380.dp

/** Шапка вже відступає від статус-бара, тож під нею лишаються лише бокові й нижній відступи системи. */
@Composable
private fun belowHeaderInsets(): WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)

/** Прогрес під назвою дерева за часом, як у Goal Lab: "40% · 6 of 15 h done". */
private fun RoadmapFullDto.progressText(): String {
    val time = nodes.timeProgress()
    return "${time.percent}% · ${time.hoursLabel()}"
}

/**
 * Шапка дерева окремою матовою смугою над полотном (заходить під статус-бар): кругла кнопка назад зі стрілкою,
 * назва дерева шрифтом заголовків застосунку з прогресом під нею, "+ NODE" праворуч ([onAddNode] null, поки дерево вантажиться).
 */
@Composable
private fun TreeHeader(title: String, subtitle: String?, dark: Boolean, onBack: () -> Unit, onAddNode: (() -> Unit)?) {
    val palette = if (dark) GoalLabPalette.Dark else GoalLabPalette.Light
    val titleColor = if (dark) HeaderTitleDark else LightHeader
    val line = titleColor.copy(alpha = 0.15f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (dark) HeaderBarDark else HeaderBarLight)
            .drawBehind { drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(BackButtonSize)
                .clip(CircleShape)
                .background(titleColor.copy(alpha = 0.1f))
                .border(0.5.dp, titleColor.copy(alpha = 0.4f), CircleShape)
                .clickable(onClickLabel = "Back", onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(Res.drawable.ic_arrow_back), contentDescription = null, tint = titleColor, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = goalLabTextStyle(titleColor, 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(
                    text = it,
                    style = goalLabTextStyle(if (dark) HeaderSubtitleDark else HeaderSubtitleLight, 13.sp, FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
        onAddNode?.let {
            PillButton(
                text = "NODE",
                fill = palette.accentFill,
                textColor = palette.accentText,
                enabled = true,
                onClick = it,
                height = 36.dp,
                fontSize = 16.sp,
                icon = Res.drawable.ic_add,
            )
        }
    }
}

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
    val content = state as? RoadmapUiState.Content
    Box(modifier = modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().treeBackdrop(dark))
        Column(Modifier.fillMaxSize()) {
            TreeHeader(
                title = content?.roadmap?.title.orEmpty(),
                subtitle = content?.roadmap?.progressText(),
                dark = dark,
                onBack = onBack,
                // Новий вузол іде після вибраного; без вибору стає на початок дерева. У діалозі батька можна змінити
                onAddNode = content?.let { { viewModel.openNewNode(parentId = selectedNodeId) } },
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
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
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }

    if (content == null) return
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
        Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(belowHeaderInsets())) {
            canvas(Modifier.weight(1f))
            sheet(
                Modifier
                    .width(SidePanelWidth)
                    .fillMaxHeight()
                    .padding(start = 8.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                null,
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(belowHeaderInsets())) {
            Box(Modifier.weight(1f)) { canvas(Modifier) }
            if (selectedNode != null) {
                sheet(Modifier.fillMaxWidth().fillMaxHeight(0.6f).padding(12.dp)) { onSelect(null) }
            }
        }
    }
}
