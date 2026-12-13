package com.darkmatter.nodus.ui.screens.goallab

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NebulaBackground
import androidx.compose.foundation.layout.RowScope
import com.darkmatter.nodus.ui.screens.GoalFormConfirmDialog
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.ic_add
import nodus.shared.generated.resources.ic_archive
import nodus.shared.generated.resources.ic_arrow_forward
import nodus.shared.generated.resources.ic_check
import nodus.shared.generated.resources.ic_unarchive
import nodus.shared.generated.resources.ic_upload
import org.jetbrains.compose.resources.DrawableResource

// Від цієї ширини вмісту шапка й кнопка New Goal як на десктопному макеті
private val WideLayout = 600.dp

/**
 * Goal Lab за макетом "Main Page" (перший екран): мої дерева з прогресом і кнопками
 * Open / Archive / Delete, нижче згорнутий архів. [onNewGoal] веде на форму цілі (KNU-40);
 * поки її немає, кнопка не показується. Goal Tree Preview, Upcoming Quests і Current Status
 * з десктопного макета з'являться окремими задачами.
 */
@Composable
fun GoalLabScreen(
    onOpenRoadmap: (roadmapId: String) -> Unit,
    onNewGoal: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: GoalLabViewModel = viewModel { GoalLabViewModel() },
) {
    val state by viewModel.uiState.collectAsState()
    val isDark = LocalThemeState.current.isDark
    val palette = if (isDark) GoalLabPalette.Dark else GoalLabPalette.Light
    var pendingDelete by remember { mutableStateOf<RoadmapSummaryDto?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Оновлюємо при кожному показі: після холста прогрес дерева міг змінитися
    LaunchedEffect(Unit) { viewModel.refresh() }

    val actionError = (state as? GoalLabUiState.Content)?.actionError
    LaunchedEffect(actionError) {
        if (actionError != null) {
            snackbarHostState.showSnackbar(actionError)
            viewModel.onActionErrorShown()
        }
    }
    val notice = (state as? GoalLabUiState.Content)?.notice
    LaunchedEffect(notice) {
        if (notice != null) {
            snackbarHostState.showSnackbar(notice)
            viewModel.onNoticeShown()
        }
    }
    // Архівування зворотне, тож замість підтвердження снекбар з Undo (так радять Material і HIG)
    val archivedId = (state as? GoalLabUiState.Content)?.archivedId
    LaunchedEffect(archivedId) {
        if (archivedId != null) {
            // Стан скидається після показу: інакше зміна ключа скасувала б снекбар одразу
            val result = snackbarHostState.showSnackbar("Tree moved to the archive", actionLabel = "Undo", duration = SnackbarDuration.Short)
            viewModel.onArchivedShown()
            if (result == SnackbarResult.ActionPerformed) viewModel.restore(archivedId)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayout
        // У темному макеті під екраном туманність; скляні картки soft-light змішуються саме з нею
        if (isDark) NebulaBackground()
        Column(modifier = Modifier.fillMaxSize()) {
            Header(wide = wide, palette = palette, onNewGoal = onNewGoal)
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (val s = state) {
                    is GoalLabUiState.Loading -> CircularProgressIndicator()
                    is GoalLabUiState.Error -> ErrorState(s.message, palette, onRetry = viewModel::refresh)
                    is GoalLabUiState.Content -> RoadmapGrid(
                        state = s,
                        palette = palette,
                        onOpen = onOpenRoadmap,
                        onArchive = viewModel::archive,
                        onRestore = viewModel::restore,
                        onDelete = { pendingDelete = it },
                        onPublish = viewModel::openPublish,
                        onToggleArchive = viewModel::onToggleArchive,
                        onNewGoal = onNewGoal,
                    )
                }
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
    }

    pendingDelete?.let { roadmap ->
        DeleteDialog(
            title = roadmap.title,
            onConfirm = {
                viewModel.delete(roadmap.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }

    val content = state as? GoalLabUiState.Content
    val publish = content?.publish
    val publishing = publish?.let { p -> content.roadmaps.firstOrNull { it.id == p.roadmapId } }
    if (publish != null && publishing != null) {
        PublishDialog(
            roadmap = publishing,
            state = publish,
            onPublish = viewModel::publish,
            onDismiss = viewModel::closePublish,
        )
    }
}

@Composable
private fun Header(wide: Boolean, palette: GoalLabPalette, onNewGoal: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("GOAL LAB", style = goalLabTextStyle(palette.header, if (wide) 48.sp else 40.sp), maxLines = 1)
            if (wide) {
                Text(
                    text = "Goal Manager & Archive",
                    style = goalLabTextStyle(palette.header, 16.sp, FontWeight.Medium),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .border(0.5.dp, palette.header, RoundedCornerShape(5.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        if (onNewGoal != null) NewGoalButton(large = wide, palette = palette, onClick = onNewGoal)
    }
}

@Composable
private fun RoadmapGrid(
    state: GoalLabUiState.Content,
    palette: GoalLabPalette,
    onOpen: (String) -> Unit,
    onArchive: (String) -> Unit,
    onRestore: (String) -> Unit,
    onDelete: (RoadmapSummaryDto) -> Unit,
    onPublish: (String) -> Unit,
    onToggleArchive: () -> Unit,
    onNewGoal: (() -> Unit)?,
) {
    // На телефоні одна колонка карток, на десктопі скільки вміститься
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        fullWidth("title") {
            Text("Active Trees", style = goalLabTextStyle(palette.header, 24.sp, FontWeight.Medium))
        }
        if (state.activeRoadmaps.isEmpty()) {
            fullWidth("empty") { EmptyActive(palette, hasArchived = state.archivedRoadmaps.isNotEmpty(), onNewGoal = onNewGoal) }
        }
        items(state.activeRoadmaps, key = { it.id }) { roadmap ->
            RoadmapCard(
                roadmap = roadmap,
                palette = palette,
                busy = roadmap.id in state.busyIds,
                time = state.times[roadmap.id],
                detailsAction = { enabled ->
                    // Опубліковане дерево можна оновити в каталозі тим самим діалогом
                    PillButton(
                        text = if (roadmap.isPublic) "Published" else "Publish",
                        fill = if (roadmap.isPublic) SolidColor(palette.pillFill) else palette.accentFill,
                        textColor = if (roadmap.isPublic) palette.pillText else palette.accentText,
                        enabled = enabled,
                        onClick = { onPublish(roadmap.id) },
                        modifier = Modifier.padding(start = 12.dp),
                        height = 34.dp,
                        fontSize = 14.sp,
                        icon = if (roadmap.isPublic) Res.drawable.ic_check else Res.drawable.ic_upload,
                    )
                },
            ) { enabled ->
                CardActions(
                    palette = palette,
                    enabled = enabled,
                    secondary = "Archive",
                    secondaryIcon = Res.drawable.ic_archive,
                    onOpen = { onOpen(roadmap.id) },
                    onSecondary = { onArchive(roadmap.id) },
                    onDelete = { onDelete(roadmap) },
                )
            }
        }
        fullWidth("archive") {
            ArchiveHeader(
                count = state.archivedRoadmaps.size,
                expanded = state.archiveExpanded,
                palette = palette,
                onClick = onToggleArchive,
            )
        }
        if (state.archiveExpanded) {
            if (state.archivedRoadmaps.isEmpty()) {
                fullWidth("archive-empty") {
                    Text("No archived trees", style = goalLabTextStyle(palette.cardText, 16.sp, FontWeight.Medium))
                }
            }
            items(state.archivedRoadmaps, key = { it.id }) { roadmap ->
                RoadmapCard(roadmap, palette, busy = roadmap.id in state.busyIds, time = state.times[roadmap.id]) { enabled ->
                    CardActions(
                        palette = palette,
                        enabled = enabled,
                        secondary = "Restore",
                        secondaryIcon = Res.drawable.ic_unarchive,
                        onOpen = { onOpen(roadmap.id) },
                        onSecondary = { onRestore(roadmap.id) },
                        onDelete = { onDelete(roadmap) },
                    )
                }
            }
        }
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun EmptyActive(palette: GoalLabPalette, hasArchived: Boolean, onNewGoal: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            // Якщо всі дерева в архіві, "No goals yet" вводило б в оману
            text = if (hasArchived) {
                "No active trees. Restore one from the archive below or start a new goal"
            } else {
                "No goals yet. Describe one and get your skill tree"
            },
            style = goalLabTextStyle(palette.cardText, 16.sp, FontWeight.Medium),
        )
        if (onNewGoal != null) {
            PillButton(
                text = if (hasArchived) "New goal" else "Create your first tree",
                fill = palette.accentFill,
                textColor = palette.accentText,
                enabled = true,
                onClick = onNewGoal,
                height = 40.dp,
                fontSize = 16.sp,
                icon = Res.drawable.ic_add,
            )
        }
    }
}

@Composable
private fun ErrorState(message: String, palette: GoalLabPalette, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        PillButton("Retry", palette.accentFill, palette.accentText, enabled = true, onClick = onRetry)
    }
}

@Composable
private fun DeleteDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    GoalFormConfirmDialog(
        title = "DELETE TREE?",
        text = "\"$title\" and all its progress will be deleted. This can't be undone.",
        confirm = "DELETE",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/**
 * Кнопки картки дерева: Open (головна, ширша), Archive чи Restore, і червоний кошик у кінці ряду,
 * щоб незворотну дію не натиснули випадково замість сусідньої.
 */
@Composable
private fun RowScope.CardActions(
    palette: GoalLabPalette,
    enabled: Boolean,
    secondary: String,
    secondaryIcon: DrawableResource,
    onOpen: () -> Unit,
    onSecondary: () -> Unit,
    onDelete: () -> Unit,
) {
    // 40 dp заввишки, як кнопки Material 3; з відступами картки область натискання не менша за 48 dp
    PillButton("Open", palette.accentFill, palette.accentText, enabled, onOpen, Modifier.weight(1.2f), height = 40.dp, fontSize = 16.sp, icon = Res.drawable.ic_arrow_forward)
    PillButton(secondary, SolidColor(palette.pillFill), palette.pillText, enabled, onSecondary, Modifier.weight(1f), height = 40.dp, fontSize = 16.sp, icon = secondaryIcon)
    DeleteIconButton(enabled = enabled, onClick = onDelete, description = "Delete tree")
}
