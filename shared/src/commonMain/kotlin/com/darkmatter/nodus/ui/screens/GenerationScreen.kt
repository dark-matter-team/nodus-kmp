package com.darkmatter.nodus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.data.model.GenerationStatus
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.ui.onboarding.CompactSizes
import com.darkmatter.nodus.ui.onboarding.expandedSizesFor
import com.darkmatter.nodus.ui.onboarding.OnboardingSizes
import com.darkmatter.nodus.ui.onboarding.PageDots
import com.darkmatter.nodus.ui.onboarding.onboardingTextStyle
import com.darkmatter.nodus.ui.theme.LocalThemeState
import com.darkmatter.nodus.ui.theme.NebulaBackground
import com.darkmatter.nodus.ui.theme.iosevkaCharonFontFamily
import com.darkmatter.nodus.ui.theme.khandFontFamily

/** Онбординг після входу має три кроки; цей екран у ньому перший. */
private const val GUIDED_STEP_COUNT = 3

/**
 * Екран генерації дерева за макетом "Describe your goal" ("Android/Desktop Onboarding 1"): ціль, рівень,
 * години на тиждень і приклади тем -> прогрес (з кнопкою "Cancel") -> готове дерево або помилка з "Retry".
 * [onRoadmapReady] викликається один раз, коли дерево створене; екран сам повертається до форми.
 * [onBack] вихід з екрана (BACK, а в онбордингу SKIP). Генерація, що триває, не губиться: її підхоплять при поверненні.
 * [guided]: перший крок онбордингу після входу (STEP 1/3, SKIP, крапки, NEXT). Кроки 2 і 3 завжди темні,
 * тож і цей крок темний; поза онбордингом екран іде за темою застосунку.
 */
@Composable
fun GenerationScreen(
    onRoadmapReady: (roadmapId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    guided: Boolean = false,
    viewModel: GenerationViewModel = viewModel { GenerationViewModel() },
) {
    val state by viewModel.uiState.collectAsState()
    val form by viewModel.form.collectAsState()
    val dark = guided || LocalThemeState.current.isDark
    val palette = if (dark) GoalFormPalette.Dark else GoalFormPalette.Light

    LaunchedEffect(state) {
        val current = state
        if (current is GenerationUiState.Completed) {
            onRoadmapReady(current.roadmapId)
            viewModel.backToForm()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (dark) NebulaBackground()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Як в онбордингу: десктопний макет для широких вікон, мобільний для решти
            val expanded = maxWidth >= 600.dp && maxWidth > maxHeight
            val sizes = if (expanded) expandedSizesFor(maxWidth, maxHeight) else CompactSizes
            Column(Modifier.fillMaxSize().padding(horizontal = if (expanded) 48.dp else 16.dp)) {
                Spacer(Modifier.height(if (expanded) 40.dp else 32.dp))
                GoalHeader(guided, palette, sizes)
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = if (expanded) 28.dp else 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (val s = state) {
                        GenerationUiState.Form -> GoalForm(
                            form = form,
                            palette = palette,
                            expanded = expanded,
                            onGoalChange = viewModel::onGoalChange,
                            onKnowledgeLevelChange = viewModel::onKnowledgeLevelChange,
                            onHoursPerWeekChange = viewModel::onHoursPerWeekChange,
                        )
                        is GenerationUiState.Generating -> GenerationProgress(s.status, palette, onCancel = viewModel::cancel)
                        is GenerationUiState.Failed -> GenerationFailure(
                            message = s.message,
                            palette = palette,
                            onRetry = viewModel::retry,
                            onEdit = viewModel::backToForm,
                        )
                        // Мить, поки LaunchedEffect відкриває дерево
                        is GenerationUiState.Completed -> GenerationProgress(GenerationStatus.Completed, palette, onCancel = null)
                    }
                }
                BottomRow(
                    guided = guided,
                    palette = palette,
                    sizes = sizes,
                    showAction = state == GenerationUiState.Form,
                    actionEnabled = form.isValid,
                    onBack = onBack,
                    onSubmit = viewModel::submit,
                )
                Spacer(Modifier.height(if (expanded) 40.dp else 24.dp))
            }
        }
    }
}

@Composable
private fun GoalHeader(guided: Boolean, palette: GoalFormPalette, sizes: OnboardingSizes) {
    val khand = khandFontFamily()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (guided) {
            BasicText(
                text = "STEP 1/$GUIDED_STEP_COUNT",
                style = onboardingTextStyle(khand, sizes.stepFontSize, palette.step, shadowOffsetY = 2.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        BasicText(
            text = "DESCRIBE YOUR GOAL",
            style = onboardingTextStyle(
                fontFamily = iosevkaCharonFontFamily(),
                fontSize = sizes.titleFontSize,
                color = palette.title,
                shadowOffsetY = 1.dp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = sizes.titleFontSize),
            modifier = Modifier.fillMaxWidth(),
        )
        BasicText(
            text = "Describe any goal, and AI will generate your personal skill path.",
            style = onboardingTextStyle(khand, sizes.descriptionFontSize, palette.description, shadowOffsetY = 2.dp)
                .copy(lineHeight = sizes.descriptionFontSize * 1.3f),
            modifier = Modifier.widthIn(max = 560.dp).padding(top = 8.dp),
        )
    }
}

/** Форма: на телефоні все в один стовпчик, на широкому екрані картки ліворуч, приклади тем праворуч. */
@Composable
private fun GoalForm(
    form: GenerationForm,
    palette: GoalFormPalette,
    expanded: Boolean,
    onGoalChange: (String) -> Unit,
    onKnowledgeLevelChange: (KnowledgeLevel) -> Unit,
    onHoursPerWeekChange: (Int) -> Unit,
) {
    val cardTitle = if (expanded) 28.sp else 20.sp
    val chipText = if (expanded) 15.sp else 14.sp
    val cards: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(GoalFormGap)) {
            GoalFormCard("Knowledge Level", palette, Modifier.fillMaxWidth(), cardTitle) {
                LevelChips(form.knowledgeLevel, onKnowledgeLevelChange, chipText)
            }
            GoalFormCard(
                title = "Time Commitment",
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                titleSize = cardTitle,
                trailing = { HoursBadge(form.hoursPerWeek, palette, if (expanded) 18.sp else 16.sp) },
            ) {
                HoursSlider(
                    hours = form.hoursPerWeek,
                    range = GenerationForm.MIN_HOURS..GenerationForm.MAX_HOURS,
                    onChange = onHoursPerWeekChange,
                    palette = palette,
                    labelSize = chipText,
                )
            }
        }
    }
    val tags: @Composable (Modifier) -> Unit = { m ->
        ExampleTags(
            tags = if (expanded) ExampleTags else ExampleTags.take(COMPACT_TAG_COUNT),
            onTag = { onGoalChange(withExampleTag(form.goal, it)) },
            palette = palette,
            titleSize = if (expanded) 32.sp else 20.sp,
            tagSize = if (expanded) 22.sp else 15.sp,
            modifier = m,
        )
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (expanded) 32.dp else 20.dp),
    ) {
        GoalTextField(
            value = form.goal,
            onValueChange = onGoalChange,
            placeholder = "Write your goal here...",
            palette = palette,
            fontSize = if (expanded) 24.sp else 18.sp,
            maxLength = GenerationForm.MAX_GOAL_LENGTH,
            modifier = Modifier.fillMaxWidth().height(goalFieldHeight(expanded)),
        )
        if (expanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(56.dp)) {
                cards(Modifier.weight(0.42f).padding(start = 46.dp))
                tags(Modifier.weight(0.58f))
            }
        } else {
            cards(Modifier.fillMaxWidth())
            tags(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GenerationProgress(status: GenerationStatus, palette: GoalFormPalette, onCancel: (() -> Unit)?) {
    StatusCard(palette) {
        CircularProgressIndicator(color = palette.title)
        BasicText(
            text = when (status) {
                GenerationStatus.Queued -> "Request queued…"
                GenerationStatus.Completed -> "Your tree is ready!"
                else -> "Creating your tree…"
            },
            style = goalFormTextStyle(palette.cardTitle, 22.sp, align = TextAlign.Center),
        )
        BasicText("This can take a few minutes.", style = khandTextStyle(palette.description, 16.sp))
        // Скасувати можна, поки генерація триває (не під час відкриття готового дерева)
        if (onCancel != null) {
            OutlineFormButton("CANCEL", palette, 20.sp, onCancel, Modifier.fillMaxWidth().height(40.dp))
        }
    }
}

@Composable
private fun GenerationFailure(message: String, palette: GoalFormPalette, onRetry: () -> Unit, onEdit: () -> Unit) {
    StatusCard(palette) {
        BasicText(message, style = khandTextStyle(palette.error, 18.sp).copy(shadow = null))
        // Значення форми лишаються у ViewModel, тому "Retry" надсилає те саме, що ввів користувач
        ActionFormButton("RETRY", palette, 20.sp, enabled = true, onClick = onRetry, modifier = Modifier.fillMaxWidth().height(40.dp))
        OutlineFormButton("EDIT DETAILS", palette, 20.sp, onEdit, Modifier.fillMaxWidth().height(40.dp))
    }
}

@Composable
private fun StatusCard(palette: GoalFormPalette, content: @Composable () -> Unit) {
    GoalFormCard(title = null, palette = palette, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
    }
}

/** Низ екрана: SKIP/BACK ліворуч, крапки кроків в онбордингу, NEXT/GENERATE праворуч (лише на формі). */
@Composable
private fun BottomRow(
    guided: Boolean,
    palette: GoalFormPalette,
    sizes: OnboardingSizes,
    showAction: Boolean,
    actionEnabled: Boolean,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(sizes.buttonSize.height)) {
        OutlineFormButton(
            text = if (guided) "SKIP" else "BACK",
            palette = palette,
            fontSize = sizes.buttonFontSize,
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart).size(sizes.buttonSize),
        )
        if (guided) PageDots(count = GUIDED_STEP_COUNT, current = 0, sizes = sizes, modifier = Modifier.align(Alignment.Center))
        if (showAction) {
            ActionFormButton(
                text = if (guided) "NEXT" else "GENERATE",
                palette = palette,
                fontSize = sizes.buttonFontSize,
                enabled = actionEnabled,
                onClick = onSubmit,
                modifier = Modifier.align(Alignment.CenterEnd).size(sizes.buttonSize),
            )
        }
    }
}
