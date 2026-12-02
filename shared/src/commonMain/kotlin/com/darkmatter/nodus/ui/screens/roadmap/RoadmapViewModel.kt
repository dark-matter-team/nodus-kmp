package com.darkmatter.nodus.ui.screens.roadmap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.repository.NodeRepository
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.common.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface RoadmapUiState {
    data object Loading : RoadmapUiState

    data class Error(val message: String) : RoadmapUiState

    /**
     * [pendingItemIds]: пункти, чия відмітка ще йде на бекенд. [completingNodeId]: вузол, що зараз
     * завершується. [message]: помилка дії або вітання для снекбара, після показу скидається.
     */
    data class Content(
        val roadmap: RoadmapFullDto,
        val pendingItemIds: Set<String> = emptySet(),
        val completingNodeId: String? = null,
        val message: String? = null,
    ) : RoadmapUiState
}

/** Одне дерево з усіма вузлами (GET /api/roadmaps/{id}), відмітки чеклиста й завершення вузлів. */
class RoadmapViewModel(
    private val roadmapId: String,
    private val repository: RoadmapRepository = AppContainer.roadmapRepository,
    private val nodeRepository: NodeRepository = AppContainer.nodeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<RoadmapUiState>(RoadmapUiState.Loading)
    val uiState: StateFlow<RoadmapUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    /**
     * Відмітка одразу на екрані; бекенд повертає збережене значення. Якщо запит не вдався,
     * пункт повертається до попереднього значення і з'являється текст помилки.
     */
    fun toggleItem(itemId: String) {
        val content = _uiState.value as? RoadmapUiState.Content ?: return
        if (itemId in content.pendingItemIds) return
        val previous = content.roadmap.checklistItemValue(itemId) ?: return
        updateContent {
            it.copy(roadmap = it.roadmap.withChecklistItem(itemId, !previous), pendingItemIds = it.pendingItemIds + itemId)
        }
        viewModelScope.launch {
            val result = nodeRepository.toggleChecklistItem(itemId)
            val message = (result as? ApiResult.Error)?.userMessage()
            updateContent { state ->
                val value = when (result) {
                    is ApiResult.Success -> result.data.isCompleted
                    is ApiResult.Error -> previous
                }
                state.copy(
                    roadmap = state.roadmap.withChecklistItem(itemId, value),
                    pendingItemIds = state.pendingItemIds - itemId,
                    message = message ?: state.message,
                )
            }
        }
    }

    /** Завершення вузла: діти з unlockedNodeIds стають доступними, полотно перемальовується саме. */
    fun completeNode(nodeId: String) {
        val content = _uiState.value as? RoadmapUiState.Content ?: return
        if (content.completingNodeId != null || content.pendingItemIds.isNotEmpty()) return
        updateContent { it.copy(completingNodeId = nodeId) }
        viewModelScope.launch {
            val result = nodeRepository.completeNode(nodeId)
            val message = when (result) {
                is ApiResult.Success -> if (result.data.isRoadmapCompleted) "Tree completed! Every step is done" else null
                is ApiResult.Error -> result.userMessage()
            }
            updateContent { state ->
                val roadmap = if (result is ApiResult.Success) state.roadmap.afterCompletion(result.data) else state.roadmap
                state.copy(roadmap = roadmap, completingNodeId = null, message = message ?: state.message)
            }
        }
    }

    fun onMessageShown() = updateContent { it.copy(message = null) }

    private fun load() {
        _uiState.value = RoadmapUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = repository.getRoadmap(roadmapId)) {
                is ApiResult.Success -> RoadmapUiState.Content(result.data)
                is ApiResult.Error -> RoadmapUiState.Error(result.userMessage())
            }
        }
    }

    private fun updateContent(transform: (RoadmapUiState.Content) -> RoadmapUiState.Content) {
        _uiState.update { state -> if (state is RoadmapUiState.Content) transform(state) else state }
    }
}
