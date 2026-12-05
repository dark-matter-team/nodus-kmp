
package com.darkmatter.nodus.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.core.network.ErrorKind
import com.darkmatter.nodus.data.model.GenerationDto
import com.darkmatter.nodus.data.model.GenerationStatus
import com.darkmatter.nodus.data.model.KnowledgeLevel
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.common.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Три поля форми генерації. Живуть у ViewModel, тому "Повторити" не губить введене. */
data class GenerationForm(
    val goal: String = "",
    val knowledgeLevel: KnowledgeLevel = KnowledgeLevel.Beginner,
    val hoursPerWeek: Int = DEFAULT_HOURS,
) {
    val isValid: Boolean
        get() = goal.isNotBlank() && hoursPerWeek in MIN_HOURS..MAX_HOURS

    companion object {
        const val MAX_GOAL_LENGTH = 500
        const val MIN_HOURS = 1
        const val MAX_HOURS = 40
        const val DEFAULT_HOURS = 5
    }
}

/** Що зараз показує екран генерації. */
sealed interface GenerationUiState {
    /** Користувач заповнює форму. */
    data object Form : GenerationUiState

    /** Генерація триває; [status] це Queued або Generating. */
    data class Generating(val status: GenerationStatus) : GenerationUiState

    /** Помилка (мережа, тайм-аут, 409, 429, збій ШІ). Форма не очищується, можна повторити. */
    data class Failed(val message: String) : GenerationUiState

    /** Дерево готове: екран відкриває його за [roadmapId]. */
    data class Completed(val roadmapId: String) : GenerationUiState
}

class GenerationViewModel(
    private val repository: RoadmapRepository = AppContainer.roadmapRepository,
) : ViewModel() {

    private val _form = MutableStateFlow(GenerationForm())
    val form: StateFlow<GenerationForm> = _form.asStateFlow()

    private val _uiState = MutableStateFlow<GenerationUiState>(GenerationUiState.Form)
    val uiState: StateFlow<GenerationUiState> = _uiState.asStateFlow()

    /** Опитування поточної генерації та її generationId: потрібні, щоб скасувати. */
    private var pollJob: Job? = null
    private var generationId: String? = null

    fun onGoalChange(goal: String) =
        _form.update { it.copy(goal = goal.take(GenerationForm.MAX_GOAL_LENGTH)) }

    fun onKnowledgeLevelChange(level: KnowledgeLevel) =
        _form.update { it.copy(knowledgeLevel = level) }

    fun onHoursPerWeekChange(hours: Int) =
        _form.update { it.copy(hoursPerWeek = hours.coerceIn(GenerationForm.MIN_HOURS, GenerationForm.MAX_HOURS)) }

    /** Запускає генерацію. Ігнорується, якщо форма невалідна або генерація вже триває (подвійний клік). */
    fun submit() {
        val form = _form.value
        if (!form.isValid || _uiState.value is GenerationUiState.Generating) return

        _uiState.value = GenerationUiState.Generating(GenerationStatus.Queued)
        generationId = null
        pollJob = viewModelScope.launch {
            when (val result = repository.startGeneration(form.goal, form.knowledgeLevel, form.hoursPerWeek)) {
                is ApiResult.Success -> {
                    generationId = result.data.generationId
                    pollGeneration(
                        started = result.data,
                        fetch = { id -> repository.getGeneration(id) },
                        onState = { _uiState.value = it },
                    )
                }
                is ApiResult.Error -> _uiState.value = result.toStartFailure()
            }
        }
    }

    /**
     * Кнопка "Скасувати". Просить сервер скасувати генерацію; якщо вдалося, зупиняє опитування
     * і повертає форму. Якщо сервер відповів помилкою (наприклад, генерація встигла завершитись),
     * опитування триває і саме покаже справжній фінальний стан.
     */
    fun cancel() {
        val id = generationId ?: return
        if (_uiState.value !is GenerationUiState.Generating) return

        viewModelScope.launch {
            val result = repository.cancelGeneration(id)
            if (result is ApiResult.Success) {
                pollJob?.cancel()
                val generation = result.data
                _uiState.value =
                    if (generation.status == GenerationStatus.Completed) generation.toFinalState()
                    else GenerationUiState.Form
            }
        }
    }

    /** Кнопка "Повторити": ті самі значення форми, новий запуск. */
    fun retry() = submit()

    /** Повернення до форми (після помилки або після відкриття готового дерева). */
    fun backToForm() {
        if (_uiState.value !is GenerationUiState.Generating) {
            _uiState.value = GenerationUiState.Form
        }
    }
}

internal const val POLL_INTERVAL_MS = 3_000L
internal const val MAX_POLLS = 80 // 80 x 3 с = 4 хвилини, більше за 180 с дедлайн бекенда (KNU-38)
internal const val MAX_FAILED_POLLS = 3 // стільки помилок мережі підряд витримуємо

internal const val ALREADY_GENERATING = "Генерація вже триває. Дочекайтеся її завершення й спробуйте ще раз."
internal const val TOO_MANY_REQUESTS = "Забагато запусків підряд. Зачекайте трохи й спробуйте ще раз."
internal const val GENERIC_FAILURE = "Не вдалося створити дерево. Спробуйте ще раз."
internal const val CANCELLED = "Генерацію скасовано."
internal const val NO_ROADMAP = "Сервер не повернув готове дерево. Спробуйте ще раз."
internal const val TIMEOUT = "Генерація триває надто довго. Спробуйте ще раз."

/**
 * Питає сервер про стан генерації кожні [POLL_INTERVAL_MS], поки статус не фінальний,
 * і повідомляє про кожну зміну через [onState]. Завжди закінчується: за [MAX_POLLS] опитувань
 * або за [MAX_FAILED_POLLS] помилок підряд.
 * Окрема проста функція (без ViewModel і мережі), щоб її можна було перевірити тестом.
 */
internal suspend fun pollGeneration(
    started: GenerationDto,
    fetch: suspend (id: String) -> ApiResult<GenerationDto>,
    onState: (GenerationUiState) -> Unit,
    errorMessage: suspend (ApiResult.Error) -> String = { it.userMessage() },
) {
    var generation = started
    var failedPolls = 0

    repeat(MAX_POLLS) {
        if (generation.status.isFinished) {
            onState(generation.toFinalState())
            return
        }
        onState(GenerationUiState.Generating(generation.status))
        delay(POLL_INTERVAL_MS)

        when (val result = fetch(generation.generationId)) {
            is ApiResult.Success -> {
                generation = result.data
                failedPolls = 0
            }
            is ApiResult.Error -> {
                failedPolls++
                if (failedPolls >= MAX_FAILED_POLLS) {
                    onState(GenerationUiState.Failed(errorMessage(result)))
                    return
                }
            }
        }
    }

    // Ліміт опитувань вичерпано: остання відповідь могла бути фінальною, інакше це тайм-аут.
    onState(if (generation.status.isFinished) generation.toFinalState() else GenerationUiState.Failed(TIMEOUT))
}

/** Фінальний статус генерації -> що показати на екрані. */
internal fun GenerationDto.toFinalState(): GenerationUiState = when (status) {
    GenerationStatus.Completed ->
        roadmapId?.let { GenerationUiState.Completed(it) } ?: GenerationUiState.Failed(NO_ROADMAP)
    GenerationStatus.Cancelled -> GenerationUiState.Failed(CANCELLED)
    else -> GenerationUiState.Failed(error?.takeIf { it.isNotBlank() } ?: GENERIC_FAILURE)
}

/** Помилка запуску: 409 (вже є активна генерація) і 429 (ліміт запусків) отримують окремі повідомлення. */
internal suspend fun ApiResult.Error.toStartFailure(): GenerationUiState.Failed =
    GenerationUiState.Failed(
        when {
            kind == ErrorKind.Client && code == 409 -> ALREADY_GENERATING
            code == 429 -> TOO_MANY_REQUESTS
            else -> userMessage()
        },
    )
