package com.darkmatter.nodus.ui.onboarding.guided

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.data.model.ChecklistItemDto
import com.darkmatter.nodus.data.model.NodeDto
import com.darkmatter.nodus.data.model.NodeStatus
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.ui.onboarding.CompactSizes
import com.darkmatter.nodus.ui.onboarding.expandedSizesFor
import com.darkmatter.nodus.ui.onboarding.NextButton
import com.darkmatter.nodus.ui.onboarding.OnboardingSizes
import com.darkmatter.nodus.ui.onboarding.PageDots
import com.darkmatter.nodus.ui.onboarding.SkipButton
import com.darkmatter.nodus.ui.onboarding.onboardingTextStyle
import com.darkmatter.nodus.ui.screens.goallab.GlassCard
import com.darkmatter.nodus.ui.screens.goallab.GoalLabPalette
import com.darkmatter.nodus.ui.screens.goallab.PillButton
import com.darkmatter.nodus.ui.screens.goallab.TimeProgress
import com.darkmatter.nodus.ui.screens.goallab.ProgressLine
import com.darkmatter.nodus.ui.screens.goallab.goalLabTextStyle
import com.darkmatter.nodus.ui.screens.goallab.timeProgress
import com.darkmatter.nodus.ui.screens.roadmap.ChecklistBox
import com.darkmatter.nodus.ui.screens.roadmap.PanelMuted
import com.darkmatter.nodus.ui.screens.roadmap.PanelText
import com.darkmatter.nodus.ui.screens.roadmap.PanelTitle
import com.darkmatter.nodus.ui.screens.roadmap.RoadmapUiState
import com.darkmatter.nodus.ui.screens.roadmap.RoadmapViewModel
import com.darkmatter.nodus.ui.screens.roadmap.StarIcon
import com.darkmatter.nodus.ui.screens.roadmap.TreeCanvas
import com.darkmatter.nodus.ui.screens.roadmap.canComplete
import com.darkmatter.nodus.ui.screens.roadmap.canEditChecklist
import com.darkmatter.nodus.ui.theme.NebulaBackground
import com.darkmatter.nodus.ui.theme.NodusColors
import com.darkmatter.nodus.ui.theme.iosevkaCharonFontFamily
import com.darkmatter.nodus.ui.theme.khandFontFamily
import com.darkmatter.nodus.ui.theme.nebulaFill
import nodus.shared.generated.resources.Res
import nodus.shared.generated.resources.nebula_stars
import org.jetbrains.compose.resources.imageResource

private const val STEP_COUNT = 3
private const val TREE_STEP = 2
private const val PROGRESS_STEP = 3

private val PanelShape = RoundedCornerShape(10.dp)
private val CardTitle = Color(0xFFF8F8F8)
private val TaskRowFill = Color(0xFFB9A8F5).copy(alpha = 0.55f)
private val DottedLine = Color(0xFF2F2BE0)

private class GuidedStep(val title: String, val description: String)

private val Steps = mapOf(
    TREE_STEP to GuidedStep(
        "GET YOUR SKILL TREE",
        "Break down your global goal into clear, step-by-step interactive nodes.",
    ),
    PROGRESS_STEP to GuidedStep(
        "WATCH YOUR TREE GROW",
        "Follow your progress across nodes, recognize every star state, and check off tasks inside each star.",
    ),
)

/**
 * Онбординг після входу (макети "Android Onboarding N" і "Desktop Onboarding N"), кроки 2 і 3 з трьох:
 * щойно згенероване дерево з чеклистом вибраної зірки, потім прогрес, легенда станів зірок і чеклист.
 * Крок 1 (опис цілі) це форма генерації з KNU-40, вона передає сюди id готового дерева.
 * Відмітки й завершення вузла справжні: через той самий [RoadmapViewModel], що й на полотні.
 */
@Composable
fun GuidedOnboardingScreen(
    roadmapId: String,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoadmapViewModel = viewModel(key = "guided-$roadmapId") { RoadmapViewModel(roadmapId) },
) {
    val state by viewModel.uiState.collectAsState()
    var step by rememberSaveable { mutableIntStateOf(TREE_STEP) }
    var selectedNodeId by rememberSaveable { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        NebulaBackground()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Як в інформаційному онбордингу: десктопний макет для широких вікон, мобільний для решти
            val expanded = maxWidth >= 600.dp && maxWidth > maxHeight
            val sizes = if (expanded) expandedSizesFor(maxWidth, maxHeight) else CompactSizes
            Column(Modifier.fillMaxSize().padding(horizontal = if (expanded) 48.dp else 16.dp)) {
                Spacer(Modifier.height(if (expanded) 40.dp else 32.dp))
                StepHeader(step, Steps.getValue(step), sizes)
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = if (expanded) 32.dp else 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (val s = state) {
                        is RoadmapUiState.Loading -> CircularProgressIndicator()
                        is RoadmapUiState.Error -> ErrorState(s.message, onRetry = viewModel::retry)
                        is RoadmapUiState.Content -> {
                            val selected = s.roadmap.nodes.firstOrNull { it.id == selectedNodeId } ?: s.roadmap.firstStepNode()
                            val checklist: @Composable (Modifier, Boolean) -> Unit = { m, detailed ->
                                ChecklistPanel(
                                    node = selected,
                                    pendingItemIds = s.pendingItemIds,
                                    completing = s.completingNodeId != null,
                                    detailed = detailed,
                                    onToggle = viewModel::toggleItem,
                                    onComplete = viewModel::completeNode,
                                    modifier = m,
                                )
                            }
                            if (step == TREE_STEP) {
                                TreeStep(s.roadmap, selected, { selectedNodeId = it }, expanded, checklist)
                            } else {
                                ProgressStep(s.roadmap, expanded, checklist)
                            }
                        }
                    }
                }
                NavigationRow(
                    step = step,
                    sizes = sizes,
                    onSkip = onFinished,
                    onNext = { if (step == TREE_STEP) step = PROGRESS_STEP else onFinished() },
                )
                Spacer(Modifier.height(if (expanded) 40.dp else 24.dp))
            }
        }
    }
}

@Composable
private fun StepHeader(step: Int, texts: GuidedStep, sizes: OnboardingSizes) {
    val khand = khandFontFamily()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            text = "STEP $step/$STEP_COUNT",
            style = onboardingTextStyle(khand, sizes.stepFontSize, NodusColors.StepLabel, shadowOffsetY = 2.dp),
        )
        BasicText(
            text = texts.title,
            style = onboardingTextStyle(
                fontFamily = iosevkaCharonFontFamily(),
                fontSize = sizes.titleFontSize,
                color = NodusColors.Title,
                shadowOffsetY = 1.dp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = sizes.titleFontSize),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        BasicText(
            text = texts.description,
            style = onboardingTextStyle(khand, sizes.descriptionFontSize, NodusColors.Description, shadowOffsetY = 2.dp)
                .copy(lineHeight = sizes.descriptionFontSize * 1.3f),
            modifier = Modifier.widthIn(max = 560.dp).padding(top = 8.dp),
        )
    }
}

/** Крок 2: дерево на полотні ("Constellation Tree Panel") і чеклист вибраної зірки. */
@Composable
private fun TreeStep(
    roadmap: RoadmapFullDto,
    selected: NodeDto?,
    onSelect: (String) -> Unit,
    expanded: Boolean,
    checklist: @Composable (Modifier, Boolean) -> Unit,
) {
    val tree: @Composable (Modifier) -> Unit = { m ->
        GlassCard(m) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Text(
                    text = roadmap.title,
                    style = goalLabTextStyle(PanelTitle, 20.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(PanelShape)
                        .nebulaFill(imageResource(Res.drawable.nebula_stars), PanelShape),
                ) {
                    TreeCanvas(
                        nodes = roadmap.nodes,
                        fitKey = roadmap.id,
                        selectedNodeId = selected?.id,
                        onNodeClick = { node -> node?.let { onSelect(it.id) } },
                        dark = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
    if (expanded) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            tree(Modifier.weight(0.63f).fillMaxHeight())
            checklist(Modifier.weight(0.37f).fillMaxHeight(), false)
        }
    } else {
        Column(Modifier.fillMaxSize().widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            tree(Modifier.weight(1f).fillMaxWidth())
            checklist(Modifier.fillMaxWidth().heightIn(max = 260.dp), false)
        }
    }
}

/** Крок 3: прогрес дерева, легенда станів зірок і докладний чеклист вибраної зірки. */
@Composable
private fun ProgressStep(roadmap: RoadmapFullDto, expanded: Boolean, checklist: @Composable (Modifier, Boolean) -> Unit) {
    val progress = roadmap.treeProgress()
    // Відсоток за пройденим часом, як у Goal Lab; лічильники вузлів окремо
    val time = roadmap.nodes.timeProgress()
    if (expanded) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                TreeProgressCard(progress, time)
                StarStatesCard()
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                checklist(Modifier, true)
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TreeProgressCard(progress, time)
            StarStatesCard()
            checklist(Modifier.fillMaxWidth(), true)
        }
    }
}

@Composable
private fun TreeProgressCard(progress: TreeProgress, time: TimeProgress) {
    GuidedCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tree Progress", style = goalLabTextStyle(CardTitle, 24.sp), modifier = Modifier.weight(1f))
            Text("${progress.done} of ${progress.total} nodes", style = goalLabTextStyle(PanelTitle, 14.sp, FontWeight.Medium))
        }
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressLine(time.fraction, Modifier.weight(1f))
            Text("${time.percent}%", style = goalLabTextStyle(PanelTitle, 14.sp), modifier = Modifier.padding(start = 12.dp))
        }
        Text(
            text = "${progress.done} done • ${progress.active} active • ${progress.locked} locked",
            style = goalLabTextStyle(PanelTitle, 13.sp, FontWeight.Medium),
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** Легенда з макета: чотири стани зірки, з'єднані пунктиром. */
@Composable
private fun StarStatesCard() {
    GuidedCard {
        Text("Star States", style = goalLabTextStyle(CardTitle, 24.sp))
        Text(
            text = "Tap a task in the checklist to light up the active star",
            style = goalLabTextStyle(PanelTitle, 13.sp, FontWeight.Medium),
            modifier = Modifier.padding(top = 4.dp),
        )
        val states = listOf(
            Triple("Completed", NodeStatus.Completed, NodusColors.StarCompletedMark),
            Triple("Active", NodeStatus.Available, Color(0xFFF3E8FF)),
            Triple("Available", NodeStatus.Available, NodusColors.StarAvailableBorder),
            Triple("Locked", NodeStatus.Locked, NodusColors.StarLockedFill),
        )
        Box(Modifier.fillMaxWidth().padding(top = 16.dp)) {
            // Пунктир по центрах зірок; зірки малюються поверх нього
            Canvas(Modifier.matchParentSize()) {
                val y = size.height - 28.dp.toPx()
                val step = size.width / states.size
                drawLine(
                    color = DottedLine,
                    start = Offset(step / 2f, y),
                    end = Offset(size.width - step / 2f, y),
                    strokeWidth = 3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
                )
            }
            Row(Modifier.fillMaxWidth()) {
                states.forEachIndexed { index, (label, status, color) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, style = goalLabTextStyle(color, 15.sp, FontWeight.Medium).copy(shadow = null), maxLines = 1)
                        StarIcon(status = status, active = index == 1, modifier = Modifier.padding(top = 6.dp).size(56.dp))
                    }
                }
            }
        }
    }
}

/**
 * "Node Checklist": на кроці 2 короткий список, на кроці 3 ([detailed]) зі зіркою вибраного вузла,
 * рядками-плашками, лічильником залишку й кнопкою завершення, коли все відмічено.
 */
@Composable
private fun ChecklistPanel(
    node: NodeDto?,
    pendingItemIds: Set<String>,
    completing: Boolean,
    detailed: Boolean,
    onToggle: (String) -> Unit,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    GuidedCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Node Checklist", style = goalLabTextStyle(PanelTitle, 24.sp))
                node?.let {
                    Text(
                        text = "Selected: ${it.title}",
                        style = goalLabTextStyle(PanelTitle, 14.sp, FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (detailed && node != null) StarIcon(node.status, active = true, modifier = Modifier.size(48.dp))
        }
        when {
            node == null -> Hint("Tap a star on your tree to see its tasks")
            node.checklist.isEmpty() -> Hint("This star has no tasks")
            else -> {
                val editable = node.canEditChecklist()
                // На кроці 2 картка обмежена по висоті й список гортається; на кроці 3 гортається весь екран
                val listModifier = if (detailed) Modifier else Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                Column(
                    modifier = Modifier.padding(top = 14.dp).then(listModifier),
                    verticalArrangement = Arrangement.spacedBy(if (detailed) 10.dp else 8.dp),
                ) {
                    node.checklist.sortedBy { it.sortOrder }.forEach { item ->
                        TaskRow(
                            item = item,
                            detailed = detailed,
                            onClick = if (editable && item.id !in pendingItemIds) ({ onToggle(item.id) }) else null,
                        )
                    }
                }
                if (detailed) {
                    DottedDivider()
                    Text(
                        text = if (node.status == NodeStatus.Locked) "Finish the previous star to unlock this one" else tasksLeftLabel(node.tasksLeft()),
                        style = goalLabTextStyle(PanelTitle, 14.sp, FontWeight.Medium),
                    )
                    if (node.canComplete()) {
                        PillButton(
                            text = "COMPLETE NODE",
                            fill = SolidColor(GoalLabPalette.Dark.pillFill),
                            textColor = GoalLabPalette.Dark.pillText,
                            enabled = pendingItemIds.isEmpty() && !completing,
                            onClick = { onComplete(node.id) },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            height = 40.dp,
                            fontSize = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

/** Рядок чеклиста: на кроці 3 світла плашка на всю ширину, як у макеті. */
@Composable
private fun TaskRow(item: ChecklistItemDto, detailed: Boolean, onClick: (() -> Unit)?) {
    val rowShape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .then(if (detailed) Modifier.background(TaskRowFill, rowShape).border(0.5.dp, CardTitle, rowShape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(if (detailed) 6.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChecklistBox(item.isCompleted)
        Text(
            text = item.title,
            style = goalLabTextStyle(if (detailed) Color(0xFF2B1F6B) else PanelText, 15.sp, FontWeight.Medium).copy(shadow = null),
        )
    }
}

@Composable
private fun DottedDivider() {
    Canvas(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(3.dp)) {
        drawLine(
            color = DottedLine,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
        )
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = goalLabTextStyle(PanelMuted, 15.sp, FontWeight.Medium), modifier = Modifier.padding(top = 12.dp))
}

/** Скляна картка кроку з відступами з макета. */
@Composable
private fun GuidedCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), content = content)
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(message, style = goalLabTextStyle(PanelText, 15.sp, FontWeight.Medium), textAlign = TextAlign.Center)
        PillButton(
            text = "Retry",
            fill = SolidColor(GoalLabPalette.Dark.pillFill),
            textColor = GoalLabPalette.Dark.pillText,
            enabled = true,
            onClick = onRetry,
            modifier = Modifier.widthIn(min = 140.dp),
            height = 32.dp,
            fontSize = 16.sp,
        )
    }
}

@Composable
private fun NavigationRow(step: Int, sizes: OnboardingSizes, onSkip: () -> Unit, onNext: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(sizes.buttonSize.height)) {
        SkipButton(sizes = sizes, onClick = onSkip, modifier = Modifier.align(Alignment.CenterStart))
        PageDots(count = STEP_COUNT, current = step - 1, sizes = sizes, modifier = Modifier.align(Alignment.Center))
        NextButton(
            isLastPage = step == PROGRESS_STEP,
            sizes = sizes,
            onClick = onNext,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}
