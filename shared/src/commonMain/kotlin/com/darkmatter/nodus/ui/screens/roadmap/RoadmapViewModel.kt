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
     * [editor]: відкритий діалог вузла, [deletingNodeId]: вузол, що зараз видаляється,
     * [createdNodeId]: щойно доданий вузол, який екран має вибрати (після цього скидається).
     */
    data class Content(
        val roadmap: RoadmapFullDto,
        val pendingItemIds: Set<String> = emptySet(),
        val completingNodeId: String? = null,
        val message: String? = null,
        val editor: NodeEditorState? = null,
        val deletingNodeId: String? = null,
        val createdNodeId: String? = null,
    ) : RoadmapUiState
}

/**
 * Діалог вузла: [nodeId] null для нового вузла, тоді [parentId] його батько за замовчуванням.
 * [saving]: запит іде, [error]: помилка перевірки чи бекенда під полями.
 */
data class NodeEditorState(
    val nodeId: String?,
    val parentId: String? = null,
    val saving: Boolean = false,
    val error: String? = null,
)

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

    fun onCreatedNodeShown() = updateContent { it.copy(createdNodeId = null) }

    /** Діалог нового вузла; [parentId] батько за замовчуванням (вибраний вузол), у діалозі його можна змінити. */
    fun openNewNode(parentId: String?) = updateContent { it.copy(editor = NodeEditorState(nodeId = null, parentId = parentId)) }

    fun openEditNode(nodeId: String) = updateContent { it.copy(editor = NodeEditorState(nodeId = nodeId)) }

    /** Поки запит іде, діалог не закривається: інакше результат прийшов би вже без нього. */
    fun closeEditor() = updateContent { if (it.editor?.saving == true) it else it.copy(editor = null) }

    /**
     * Новий вузол стає у вільне місце сітки біля батька. При зміні батька вузол разом з гілкою
     * переїжджає до нового батька (PATCH position для кожного), бо бекенд позицій не перераховує.
     * Після успіху дерево перечитується: статуси вузлів міг змінити бекенд.
     */
    internal fun saveNode(form: NodeForm) {
        val content = _uiState.value as? RoadmapUiState.Content ?: return
        val editor = content.editor ?: return
        if (editor.saving) return
        form.error()?.let { error ->
            updateContent { it.copy(editor = editor.copy(error = error)) }
            return
        }
        updateContent { it.copy(editor = editor.copy(saving = true, error = null)) }
        viewModelScope.launch {
            val nodes = content.roadmap.nodes
            val editedId = editor.nodeId
            val result = if (editedId == null) {
                val (x, y) = nodes.newNodePosition(form.parentId)
                nodeRepository.createNode(roadmapId, form.toCreateRequest(x, y))
            } else {
                nodeRepository.updateNode(editedId, form.toUpdateRequest())
            }
            when (result) {
                is ApiResult.Error -> {
                    val message = result.userMessage()
                    updateContent { it.copy(editor = it.editor?.copy(saving = false, error = message)) }
                }
                is ApiResult.Success -> {
                    val moved = editedId == null ||
                        nodes.firstOrNull { it.id == editedId }?.parentNodeId == form.parentId ||
                        moveNodes(nodes.moveSubtree(editedId, form.parentId))
                    refresh(
                        message = when {
                            !moved -> "Node saved, but its place on the canvas was not updated"
                            editedId == null -> "Node added"
                            else -> "Node saved"
                        },
                        createdNodeId = if (editedId == null) result.data.id else null,
                    )
                }
            }
        }
    }

    /** Видалення: діти вузла переходять до його батька (так робить бекенд), полотно перечитується. */
    fun deleteNode(nodeId: String) {
        val content = _uiState.value as? RoadmapUiState.Content ?: return
        if (content.deletingNodeId != null) return
        updateContent { it.copy(deletingNodeId = nodeId) }
        viewModelScope.launch {
            when (val result = nodeRepository.deleteNode(nodeId)) {
                is ApiResult.Success -> refresh(message = "Node deleted")
                is ApiResult.Error -> {
                    val message = result.userMessage()
                    updateContent { it.copy(deletingNodeId = null, message = message) }
                }
            }
        }
    }

    /** true, якщо всі позиції збереглися. */
    private suspend fun moveNodes(moves: List<NodeMove>): Boolean =
        moves.map { nodeRepository.updateNodePosition(it.nodeId, it.x, it.y) }.all { it is ApiResult.Success }

    /** Перечитує дерево після зміни вузлів; діалог і видалення закриваються. */
    private suspend fun refresh(message: String, createdNodeId: String? = null) {
        val result = repository.getRoadmap(roadmapId)
        val error = (result as? ApiResult.Error)?.userMessage()
        updateContent { state ->
            state.copy(
                roadmap = (result as? ApiResult.Success)?.data ?: state.roadmap,
                editor = null,
                deletingNodeId = null,
                createdNodeId = createdNodeId,
                message = error ?: message,
            )
        }
    }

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
