package com.darkmatter.nodus.ui.screens.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.model.PublicRoadmapFullDto
import com.darkmatter.nodus.data.model.PublicRoadmapSummaryDto
import com.darkmatter.nodus.ui.screens.auth.softLightFill
import com.darkmatter.nodus.ui.screens.goallab.GlassCard
import com.darkmatter.nodus.ui.screens.goallab.GoalLabPalette
import com.darkmatter.nodus.ui.screens.goallab.PillButton
import com.darkmatter.nodus.ui.screens.goallab.goalLabTextStyle
import com.darkmatter.nodus.ui.screens.goallab.hoursPerWeekLabel
import com.darkmatter.nodus.ui.screens.roadmap.TreeCanvas
import com.darkmatter.nodus.ui.screens.roadmap.treeBackdrop
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NebulaBackground
import com.darkmatter.nodus.ui.theme.khandFontFamily
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.ic_arrow_forward
import nodus.shared.generated.resources.ic_copy
import nodus.shared.generated.resources.ic_eye
import nodus.shared.generated.resources.ic_search
import org.jetbrains.compose.resources.painterResource

// Від цієї ширини стрічка і перегляд стоять поруч, як у "Desktop Public Roadmaps L"
private val WideLayout = 900.dp
private val FeedWidth = 300.dp
private val PanelShape = RoundedCornerShape(10.dp)
private val ChipShape = RoundedCornerShape(10.dp)

// Кольори з макетів "Android Main Page Dark-3 / Light-1" і "Desktop Public Roadmaps L";
// картки й кнопки ті самі, що в Goal Lab, тож решта береться з GoalLabPalette
private val Header = Color(0xFFECECEC)
private val PreviewTitle = Color(0xFFF8F8F8)
private val SearchFill = Color(0xFF291780).copy(alpha = 0.47f)
private val FeedFill = Color(0xFF281B6D).copy(alpha = 0.47f)
private val PanelBorder = Color(0xFFF8F8F8)
private val LevelChipFill = Color.White.copy(alpha = 0.7f)
private val DescriptionDark = Color(0xFF8C66F2)
private val DescriptionLight = Color(0xFFBE64EA)

/**
 * "Community & Roadmaps": пошук, стрічка публічних дерев і перегляд дерева на полотні лише для читання.
 * Leaderboard, рейтинг і XP з макета в Icebox, тож їх нема. На телефоні перегляд відкривається
 * замість стрічки, на широкому екрані стоїть праворуч від неї.
 * "Clone to my Space" копіює дерево в акаунт і відкриває копію через [onOpenRoadmap]; власне дерево
 * користувача не клонується, а відкривається кнопкою "Open in my Space".
 */
@Composable
fun CatalogScreen(
    onOpenRoadmap: (roadmapId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CatalogViewModel = viewModel { CatalogViewModel() },
) {
    val state by viewModel.uiState.collectAsState()
    val query by viewModel.query.collectAsState()
    val preview by viewModel.preview.collectAsState()
    val clone by viewModel.clone.collectAsState()
    val isDark = LocalThemeState.current.isDark
    val palette = if (isDark) GoalLabPalette.Dark else GoalLabPalette.Light
    val snackbarHostState = remember { SnackbarHostState() }
    val space = (state as? CatalogUiState.Content)?.space ?: MySpace.Empty

    LaunchedEffect(Unit) { viewModel.refresh() }

    // Копія вже в акаунті: одразу відкриваємо її на полотні, у Goal Lab вона теж з'явиться
    LaunchedEffect(clone.clonedRoadmapId) {
        clone.clonedRoadmapId?.let {
            viewModel.onClonedRoadmapOpened()
            onOpenRoadmap(it)
        }
    }
    LaunchedEffect(clone.error) {
        clone.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onCloneErrorShown()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayout
        if (isDark) NebulaBackground()
        Column(modifier = Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
            Text(
                text = "COMMUNITY & ROADMAPS",
                style = goalLabTextStyle(Header, if (wide) 48.sp else 32.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TabLabel("PUBLISHED ROADMAPS", Modifier.padding(top = 12.dp))
            SearchField(query, viewModel::onQueryChange, Modifier.padding(top = 16.dp))
            val previewContent: @Composable (Modifier) -> Unit = { m ->
                PreviewPanel(
                    state = preview,
                    palette = palette,
                    isDark = isDark,
                    space = space,
                    cloningId = clone.cloningId,
                    onClone = viewModel::cloneRoadmap,
                    onOpen = onOpenRoadmap,
                    onRetry = viewModel::retryPreview,
                    onClose = viewModel::closePreview,
                    modifier = m,
                )
            }
            val feed: @Composable (Modifier) -> Unit = { m ->
                Feed(
                    state = state,
                    palette = palette,
                    hasQuery = query.isNotBlank(),
                    selectedId = preview.selectedId(),
                    cloningId = clone.cloningId,
                    onView = viewModel::openPreview,
                    onClone = viewModel::cloneRoadmap,
                    onOpen = onOpenRoadmap,
                    onRetry = viewModel::retry,
                    framed = wide,
                    modifier = m,
                )
            }
            val contentModifier = Modifier.weight(1f).fillMaxWidth().padding(top = 24.dp, bottom = 16.dp)
            if (wide) {
                Row(modifier = contentModifier, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    feed(Modifier.width(FeedWidth).fillMaxSize())
                    previewContent(Modifier.weight(1f).fillMaxSize())
                }
            } else {
                Box(modifier = contentModifier, contentAlignment = Alignment.TopCenter) {
                    val narrow = Modifier.widthIn(max = 480.dp).fillMaxSize()
                    if (preview == PreviewUiState.None) feed(narrow) else previewContent(narrow)
                }
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
    }
}

private fun PreviewUiState.selectedId(): String? = when (this) {
    PreviewUiState.None -> null
    is PreviewUiState.Loading -> id
    is PreviewUiState.Error -> id
    is PreviewUiState.Loaded -> roadmap.id
}

/** Єдина вкладка макета (без Leaderboard): підкреслений підпис над тонкою лінією на всю ширину. */
@Composable
private fun TabLabel(text: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text, style = goalLabTextStyle(Header, 14.sp, FontWeight.Medium))
        Box(Modifier.padding(top = 6.dp).width(140.dp).height(3.dp).background(Header, RoundedCornerShape(2.dp)))
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Header))
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val textStyle = goalLabTextStyle(Header, 16.sp, FontWeight.Medium).copy(shadow = null)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .softLightFill(SearchFill, corner = 10.dp)
            .border(0.5.dp, PanelBorder, PanelShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(Res.drawable.ic_search), contentDescription = null, tint = Header, modifier = Modifier.size(22.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(Header),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search public trees", style = textStyle.copy(color = Header.copy(alpha = 0.6f)))
                    inner()
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = goalLabTextStyle(Header, 16.sp, FontWeight.Medium), modifier = Modifier.padding(bottom = 12.dp))
}

/** "Public Trees Feed": [framed] на широкому екрані, де стрічка стоїть у власній темній рамці. */
@Composable
private fun Feed(
    state: CatalogUiState,
    palette: GoalLabPalette,
    hasQuery: Boolean,
    selectedId: String?,
    cloningId: String?,
    onView: (String) -> Unit,
    onClone: (String) -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    framed: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SectionLabel("Public Trees Feed")
        val frame = if (framed) {
            Modifier.softLightFill(FeedFill, corner = 10.dp).border(0.5.dp, PanelBorder, PanelShape)
        } else {
            Modifier
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth().then(frame), contentAlignment = Alignment.Center) {
            when (state) {
                is CatalogUiState.Loading -> CircularProgressIndicator()
                is CatalogUiState.Error -> ErrorMessage(state.message, palette, onRetry)
                is CatalogUiState.Content -> {
                    if (state.roadmaps.isEmpty()) {
                        Text(
                            text = if (hasQuery) "No public trees match your search" else "No public trees yet",
                            style = goalLabTextStyle(Header, 16.sp, FontWeight.Medium),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(if (framed) 14.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.roadmaps, key = { it.id }) { roadmap ->
                                PublicTreeCard(
                                    roadmap = roadmap,
                                    palette = palette,
                                    selected = roadmap.id == selectedId,
                                    inSpace = state.space.state(roadmap.id),
                                    cloningId = cloningId,
                                    onView = { onView(roadmap.id) },
                                    onClone = { onClone(roadmap.id) },
                                    onOpen = { state.space.target(roadmap.id)?.let(onOpen) },
                                )
                            }
                        }
                    }
                    if (state.searching) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicTreeCard(
    roadmap: PublicRoadmapSummaryDto,
    palette: GoalLabPalette,
    selected: Boolean,
    inSpace: InSpace,
    cloningId: String?,
    onView: () -> Unit,
    onClone: () -> Unit,
    onOpen: () -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(
                    text = roadmap.title.orEmpty(),
                    style = goalLabTextStyle(palette.cardTitle, 20.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                roadmap.authorNickname?.let {
                    Text(it, style = goalLabTextStyle(palette.cardText, 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = roadmap.knowledgeLevel.name,
                    style = goalLabTextStyle(palette.cardText, 13.sp, FontWeight.Medium),
                    modifier = Modifier
                        .border(0.5.dp, Color.Black, ChipShape)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                )
                roadmap.hoursPerWeek?.let {
                    Text(hoursPerWeekLabel(it), style = goalLabTextStyle(palette.cardText, 13.sp, FontWeight.Medium))
                }
            }
            CloneButton(
                inSpace = inSpace,
                upperCase = false,
                palette = palette,
                cloning = cloningId == roadmap.id,
                enabled = inSpace != InSpace.None || cloningId == null,
                onClick = if (inSpace == InSpace.None) onClone else onOpen,
                height = 40.dp,
                fontSize = 14.sp,
            )
            PillButton(
                text = "View",
                fill = SolidColor(palette.pillFill),
                textColor = palette.pillText,
                enabled = !selected,
                icon = Res.drawable.ic_eye,
                onClick = onView,
                modifier = Modifier.fillMaxWidth(),
                height = 40.dp,
            )
        }
    }
}

/** Права панель (на телефоні замість стрічки): назва, рівень, опис і дерево на полотні. */
@Composable
private fun PreviewPanel(
    state: PreviewUiState,
    palette: GoalLabPalette,
    isDark: Boolean,
    space: MySpace,
    cloningId: String?,
    onClone: (String) -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SectionLabel("Public Tree (Preview)")
        GlassCard(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                when (state) {
                    PreviewUiState.None -> Text(
                        text = "Tap View on a tree to see it here",
                        style = goalLabTextStyle(palette.cardText, 16.sp, FontWeight.Medium),
                        textAlign = TextAlign.Center,
                    )
                    is PreviewUiState.Loading -> CircularProgressIndicator()
                    is PreviewUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ErrorMessage(state.message, palette, onRetry)
                        CloseButton(palette, onClose, Modifier.padding(top = 12.dp).width(160.dp))
                    }
                    is PreviewUiState.Loaded -> PreviewContent(
                        roadmap = state.roadmap,
                        palette = palette,
                        isDark = isDark,
                        inSpace = space.state(state.roadmap.id),
                        cloningId = cloningId,
                        onClone = { onClone(state.roadmap.id) },
                        onOpen = { space.target(state.roadmap.id)?.let(onOpen) },
                        onClose = onClose,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewContent(
    roadmap: PublicRoadmapFullDto,
    palette: GoalLabPalette,
    isDark: Boolean,
    inSpace: InSpace,
    cloningId: String?,
    onClone: () -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = roadmap.title.orEmpty(),
            style = goalLabTextStyle(PreviewTitle, 26.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        roadmap.authorNickname?.let {
            Text("by $it", style = goalLabTextStyle(palette.cardText, 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LevelChip(roadmap.knowledgeLevel)
            roadmap.hoursPerWeek?.let {
                Text(hoursPerWeekLabel(it), style = goalLabTextStyle(palette.cardText, 14.sp, FontWeight.Medium))
            }
        }
        roadmap.publicDescription?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = goalLabTextStyle(if (isDark) DescriptionDark else DescriptionLight, 14.sp, FontWeight.Medium),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(PanelShape)
                .treeBackdrop(isDark, PanelShape)
                .border(0.5.dp, PanelBorder, PanelShape),
            contentAlignment = Alignment.Center,
        ) {
            if (roadmap.nodes.isEmpty()) {
                Text("This tree has no nodes", style = goalLabTextStyle(palette.cardTitle, 14.sp, FontWeight.Medium))
            } else {
                TreeCanvas(
                    nodes = roadmap.nodes.asPreviewNodes(),
                    fitKey = roadmap.id,
                    selectedNodeId = null,
                    onNodeClick = {},
                    dark = isDark,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        CloneButton(
            inSpace = inSpace,
            upperCase = true,
            palette = palette,
            cloning = cloningId == roadmap.id,
            enabled = inSpace != InSpace.None || cloningId == null,
            onClick = if (inSpace == InSpace.None) onClone else onOpen,
            height = 44.dp,
            fontSize = 20.sp,
        )
        CloseButton(palette, onClose, Modifier.fillMaxWidth())
    }
}

/**
 * Фіолетова кнопка з макета: "Clone to my Space" з іконкою копіювання, а для дерева, що вже є в просторі,
 * "Open in my Space" (своє) чи "Open my copy" (копія) зі стрілкою. Поки йде копіювання, крутиться індикатор.
 */
@Composable
private fun CloneButton(
    inSpace: InSpace,
    upperCase: Boolean,
    palette: GoalLabPalette,
    cloning: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    height: Dp,
    fontSize: TextUnit,
) {
    PillButton(
        text = when (inSpace) {
            InSpace.None -> "Clone to my Space"
            InSpace.Own -> "Open in my Space"
            InSpace.Copy -> "Open my copy"
        }.let { if (upperCase) it.uppercase() else it },
        fill = palette.accentFill,
        textColor = palette.accentText,
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        height = height,
        fontSize = fontSize,
        leading = if (cloning) {
            { CircularProgressIndicator(Modifier.size(fontSize.value.dp), color = palette.accentText, strokeWidth = 2.dp) }
        } else {
            val icon = if (inSpace == InSpace.None) Res.drawable.ic_copy else Res.drawable.ic_arrow_forward
            { Icon(painterResource(icon), contentDescription = null, tint = palette.accentText, modifier = Modifier.size(fontSize.value.dp * 1.15f)) }
        },
    )
}

/** Біла плашка рівня з макета (Khand, чорний текст). */
@Composable
private fun LevelChip(level: KnowledgeLevel) {
    Text(
        text = level.name,
        style = goalLabTextStyle(Color.Black, 15.sp, FontWeight.Medium).copy(fontFamily = khandFontFamily(), shadow = null),
        modifier = Modifier
            .background(LevelChipFill, ChipShape)
            .border(0.5.dp, Color.White, ChipShape)
            .padding(horizontal = 18.dp, vertical = 2.dp),
    )
}

@Composable
private fun CloseButton(palette: GoalLabPalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PillButton(
        text = "CLOSE",
        fill = SolidColor(palette.pillFill),
        textColor = palette.pillText,
        enabled = true,
        onClick = onClick,
        modifier = modifier,
        height = 40.dp,
        fontSize = 18.sp,
    )
}

@Composable
private fun ErrorMessage(message: String, palette: GoalLabPalette, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(message, style = goalLabTextStyle(Header, 15.sp, FontWeight.Medium), textAlign = TextAlign.Center)
        PillButton(
            text = "Retry",
            fill = SolidColor(palette.pillFill),
            textColor = palette.pillText,
            enabled = true,
            onClick = onRetry,
            modifier = Modifier.width(140.dp),
            height = 32.dp,
            fontSize = 16.sp,
        )
    }
}
