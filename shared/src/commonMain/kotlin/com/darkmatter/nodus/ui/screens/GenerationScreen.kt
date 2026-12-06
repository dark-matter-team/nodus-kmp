package com.darkmatter.nodus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.data.model.GenerationStatus
import com.darkmatter.nodus.data.model.KnowledgeLevel
import kotlin.math.roundToInt

/**
 * Екран генерації дерева: форма (3 поля) -> прогрес (з кнопкою "Cancel") -> готове дерево або помилка з кнопкою "Retry".
 * [onRoadmapReady] викликається один раз, коли дерево створене; екран сам повертається до форми.
 * [onBack] кнопка "Back": вихід з екрана. Генерація, що триває, не губиться: її підхоплять при поверненні.
 */
@Composable
fun GenerationScreen(
    onRoadmapReady: (roadmapId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GenerationViewModel = viewModel { GenerationViewModel() },
) {
    val state by viewModel.uiState.collectAsState()
    val form by viewModel.form.collectAsState()

    LaunchedEffect(state) {
        val current = state
        if (current is GenerationUiState.Completed) {
            onRoadmapReady(current.roadmapId)
            viewModel.backToForm()
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TextButton(onClick = onBack) {
                    Text("\u2190 Back")
                }

                Text("Generate a tree", style = MaterialTheme.typography.headlineSmall)

                when (val s = state) {
                    GenerationUiState.Form -> GenerationFormFields(
                        form = form,
                        onGoalChange = viewModel::onGoalChange,
                        onKnowledgeLevelChange = viewModel::onKnowledgeLevelChange,
                        onHoursPerWeekChange = viewModel::onHoursPerWeekChange,
                        onSubmit = viewModel::submit,
                    )

                    is GenerationUiState.Generating -> GenerationProgress(s.status, onCancel = viewModel::cancel)

                    is GenerationUiState.Failed -> GenerationFailure(
                        message = s.message,
                        onRetry = viewModel::retry,
                        onEdit = viewModel::backToForm,
                    )

                    // Мить, поки LaunchedEffect відкриває дерево.
                    is GenerationUiState.Completed -> GenerationProgress(GenerationStatus.Completed)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GenerationFormFields(
    form: GenerationForm,
    onGoalChange: (String) -> Unit,
    onKnowledgeLevelChange: (KnowledgeLevel) -> Unit,
    onHoursPerWeekChange: (Int) -> Unit,
    onSubmit: () -> Unit,
) {
    OutlinedTextField(
        value = form.goal,
        onValueChange = onGoalChange,
        label = { Text("What do you want to learn?") },
        supportingText = { Text("${form.goal.length}/${GenerationForm.MAX_GOAL_LENGTH}") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )

    Text("Your level", style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KnowledgeLevel.entries.forEach { level ->
            FilterChip(
                selected = level == form.knowledgeLevel,
                onClick = { onKnowledgeLevelChange(level) },
                label = { Text(level.label()) },
            )
        }
    }

    Text("Hours per week: ${form.hoursPerWeek}", style = MaterialTheme.typography.titleSmall)
    Slider(
        value = form.hoursPerWeek.toFloat(),
        onValueChange = { onHoursPerWeekChange(it.roundToInt()) },
        valueRange = GenerationForm.MIN_HOURS.toFloat()..GenerationForm.MAX_HOURS.toFloat(),
        steps = GenerationForm.MAX_HOURS - GenerationForm.MIN_HOURS - 1,
    )

    Button(
        onClick = onSubmit,
        enabled = form.isValid,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Generate tree")
    }
}

@Composable
private fun GenerationProgress(
    status: GenerationStatus,
    onCancel: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(
            text = when (status) {
                GenerationStatus.Queued -> "Request queued…"
                GenerationStatus.Completed -> "Your tree is ready!"
                else -> "Creating your tree…"
            },
            style = MaterialTheme.typography.titleMedium,
        )
        Text("This can take a few minutes.", style = MaterialTheme.typography.bodyMedium)
        // Скасувати можна, поки генерація триває (не під час відкриття готового дерева).
        if (onCancel != null) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun GenerationFailure(
    message: String,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
) {
    Text(message, color = MaterialTheme.colorScheme.error)
    // Значення форми лишаються у ViewModel, тому "Повторити" надсилає те саме, що ввів користувач.
    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
        Text("Retry")
    }
    TextButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
        Text("Edit details")
    }
}

private fun KnowledgeLevel.label(): String = when (this) {
    KnowledgeLevel.Beginner -> "Beginner"
    KnowledgeLevel.Intermediate -> "Intermediate"
    KnowledgeLevel.Advanced -> "Advanced"
}
