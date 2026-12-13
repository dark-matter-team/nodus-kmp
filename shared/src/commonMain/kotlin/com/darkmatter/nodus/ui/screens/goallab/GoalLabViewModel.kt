package com.darkmatter.nodus.ui.screens.goallab

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.model.RoadmapStatus
import com.darkmatter.nodus.data.model.RoadmapSummaryDto
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.common.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

sealed interface GoalLabUiState {
    data object Loading : GoalLabUiState

    data class Error(val message: String) : GoalLabUiState

    /**
     * [busyIds]: дерева, для яких зараз іде архівування чи видалення (їхні кнопки вимкнені).
     * [actionError]: текст помилки дії для снекбара, після показу скидається.
     * [publish]: відкритий діалог публікації. [notice]: повідомлення про успіх для снекбара.
     * [times]: пройдений час дерев (дочитується окремо, бо в списку дерев годин вузлів нема).
     * [archivedId]: щойно заархівоване дерево, для снекбара з Undo; після показу скидається.
     */
    data class Content(
        val roadmaps: List<RoadmapSummaryDto>,
        val archiveExpanded: Boolean = false,
        val busyIds: Set<String> = emptySet(),
        val actionError: String? = null,
        val publish: PublishState? = null,
        val notice: String? = null,
        val times: Map<String, TimeProgress> = emptyMap(),
        val archivedId: String? = null,
    ) : GoalLabUiState {
        // Active Trees показує і завершені: в архіві лише те, що користувач прибрав сам
        val activeRoadmaps: List<RoadmapSummaryDto> get() = roadmaps.filter { it.status != RoadmapStatus.Archived }
        val archivedRoadmaps: List<RoadmapSummaryDto> get() = roadmaps.filter { it.status == RoadmapStatus.Archived }

        fun withStatus(id: String, status: RoadmapStatus): Content =
            copy(roadmaps = roadmaps.map { if (it.id == id) it.copy(status = status) else it })

        fun without(id: String): Content = copy(roadmaps = roadmaps.filterNot { it.id == id })

        /** Після публікації дерево позначене публічним, а назва й рівень такі, як у формі. */
        fun published(id: String, form: PublishForm): Content = copy(
            roadmaps = roadmaps.map {
                if (it.id == id) it.copy(isPublic = true, title = form.title.trim(), knowledgeLevel = form.level) else it
            },
        )
    }
}

/** Діалог публікації дерева [roadmapId]: [inProgress] запит іде, [error] текст під полями. */
data class PublishState(
    val roadmapId: String,
    val inProgress: Boolean = false,
    val error: String? = null,
)

class GoalLabViewModel(
    private val repository: RoadmapRepository = AppContainer.roadmapRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<GoalLabUiState>(GoalLabUiState.Loading)
    val uiState: StateFlow<GoalLabUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    /**
     * Екран викликає при кожному показі (прогрес міг змінитися на холсті). Якщо список уже є,
     * він лишається на екрані під час оновлення, а невдале оновлення його не прибирає.
     */
    fun refresh() {
        if (loadJob?.isActive == true) return
        if (_uiState.value !is GoalLabUiState.Content) _uiState.value = GoalLabUiState.Loading
        loadJob = viewModelScope.launch {
            when (val result = repository.getMyRoadmaps()) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        (state as? GoalLabUiState.Content)?.copy(roadmaps = result.data)
                            ?: GoalLabUiState.Content(result.data)
                    }
                    loadTimes(result.data.map { it.id })
                }
                is ApiResult.Error -> if (_uiState.value !is GoalLabUiState.Content) {
                    _uiState.value = GoalLabUiState.Error(result.userMessage())
                }
            }
        }
    }

    fun onToggleArchive() = updateContent { it.copy(archiveExpanded = !it.archiveExpanded) }

    /** Архівування можна скасувати: снекбар показує "Undo", яке повертає дерево ([restore]). */
    fun archive(id: String) = runAction(id, request = { repository.updateRoadmapStatus(id, RoadmapStatus.Archived) }) {
        it.withStatus(id, RoadmapStatus.Archived).copy(archivedId = id)
    }

    fun onArchivedShown() = updateContent { it.copy(archivedId = null) }

    /** Повернення з архіву: бекенд дозволяє лише Active (Completed ставиться тільки завершенням вузла). */
    fun restore(id: String) = changeStatus(id, RoadmapStatus.Active)

    fun delete(id: String) = runAction(id, request = { repository.deleteRoadmap(id) }) { it.without(id) }

    fun onActionErrorShown() = updateContent { it.copy(actionError = null) }

    fun openPublish(id: String) = updateContent { if (it.publish == null) it.copy(publish = PublishState(id)) else it }

    /** Поки запит іде, діалог не закривається: інакше результат прийде вже без нього. */
    fun closePublish() = updateContent { if (it.publish?.inProgress == true) it else it.copy(publish = null) }

    fun publish(form: PublishForm) {
        val state = (_uiState.value as? GoalLabUiState.Content)?.publish ?: return
        if (state.inProgress) return
        form.titleError()?.let { error ->
            updateContent { it.copy(publish = state.copy(error = error)) }
            return
        }
        updateContent { it.copy(publish = state.copy(inProgress = true, error = null)) }
        viewModelScope.launch {
            when (val result = repository.publishRoadmap(state.roadmapId, form.toRequest())) {
                is ApiResult.Success -> updateContent {
                    it.published(state.roadmapId, form).copy(publish = null, notice = "Published to the catalog")
                }
                is ApiResult.Error -> {
                    val message = result.userMessage()
                    updateContent { it.copy(publish = state.copy(inProgress = false, error = message)) }
                }
            }
        }
    }

    fun onNoticeShown() = updateContent { it.copy(notice = null) }

    /**
     * Пройдений час кожного дерева з його вузлів (GET /api/roadmaps/{id}), не більше [TIME_REQUESTS] запитів
     * одночасно. Дерево, яке не завантажилось, лишається з прогресом за вузлами.
     */
    private suspend fun loadTimes(ids: List<String>) = coroutineScope {
        val limit = Semaphore(TIME_REQUESTS)
        ids.forEach { id ->
            launch {
                val result = limit.withPermit { repository.getRoadmap(id) }
                if (result is ApiResult.Success) {
                    val time = result.data.nodes.timeProgress()
                    updateContent { it.copy(times = it.times + (id to time)) }
                }
            }
        }
    }

    private fun changeStatus(id: String, status: RoadmapStatus) =
        runAction(id, request = { repository.updateRoadmapStatus(id, status) }) { it.withStatus(id, status) }

    private fun runAction(
        id: String,
        request: suspend () -> ApiResult<Unit>,
        onSuccess: (GoalLabUiState.Content) -> GoalLabUiState.Content,
    ) {
        val content = _uiState.value as? GoalLabUiState.Content ?: return
        if (id in content.busyIds) return
        updateContent { it.copy(busyIds = it.busyIds + id) }
        viewModelScope.launch {
            val result = request()
            val message = (result as? ApiResult.Error)?.userMessage()
            updateContent { state ->
                val updated = if (result is ApiResult.Success) onSuccess(state) else state.copy(actionError = message)
                updated.copy(busyIds = updated.busyIds - id)
            }
        }
    }

    private fun updateContent(transform: (GoalLabUiState.Content) -> GoalLabUiState.Content) {
        _uiState.update { state -> if (state is GoalLabUiState.Content) transform(state) else state }
    }

    private companion object {
        const val TIME_REQUESTS = 4
    }
}
