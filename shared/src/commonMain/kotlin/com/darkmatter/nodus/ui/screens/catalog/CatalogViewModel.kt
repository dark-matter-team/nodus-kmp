package com.darkmatter.nodus.ui.screens.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.model.PublicRoadmapFullDto
import com.darkmatter.nodus.data.model.PublicRoadmapSummaryDto
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.common.userMessage
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CatalogUiState {
    data object Loading : CatalogUiState

    data class Error(val message: String) : CatalogUiState

    /**
     * [searching]: новий пошук ще йде, старий список лишається на екрані.
     * [space]: що з каталогу вже є в просторі користувача (свої дерева й копії), їх не клонують, а відкривають.
     */
    data class Content(
        val roadmaps: List<PublicRoadmapSummaryDto>,
        val searching: Boolean = false,
        val space: MySpace = MySpace.Empty,
    ) : CatalogUiState
}

/** Права панель "Public Tree (Preview)": нічого не вибрано, завантаження, дерево або помилка. */
sealed interface PreviewUiState {
    data object None : PreviewUiState

    data class Loading(val id: String) : PreviewUiState

    data class Error(val id: String, val message: String) : PreviewUiState

    data class Loaded(val roadmap: PublicRoadmapFullDto) : PreviewUiState
}

/**
 * Клонування: [cloningId] публічне дерево, яке зараз копіюється (кнопки вимкнені),
 * [clonedRoadmapId] нове приватне дерево, яке екран має відкрити, [error] текст для снекбара.
 */
data class CloneUiState(
    val cloningId: String? = null,
    val clonedRoadmapId: String? = null,
    val error: String? = null,
)

/** Стрічка публічних дерев (GET /api/public-roadmaps?search=) і перегляд одного (GET /api/public-roadmaps/{id}). */
@OptIn(FlowPreview::class)
class CatalogViewModel(
    private val repository: RoadmapRepository = AppContainer.roadmapRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<CatalogUiState>(CatalogUiState.Loading)
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _preview = MutableStateFlow<PreviewUiState>(PreviewUiState.None)
    val preview: StateFlow<PreviewUiState> = _preview.asStateFlow()

    private val _clone = MutableStateFlow(CloneUiState())
    val clone: StateFlow<CloneUiState> = _clone.asStateFlow()

    // Кожен Retry повторює запит з тим самим текстом пошуку
    private val retries = MutableStateFlow(0)
    private var previewJob: Job? = null

    // Копії, зроблені за цю сесію (id публічного дерева -> id копії): бекенд поки не віддає clonedFromId
    private val sessionCopies = mutableMapOf<String, String>()

    init {
        viewModelScope.launch {
            _query
                .map { it.trim() }
                .distinctUntilChanged()
                // Пошук іде на бекенд після паузи у введенні; перший запит і очищений пошук одразу
                .debounce { if (it.isEmpty()) 0L else SEARCH_DEBOUNCE_MS }
                .combine(retries) { query, _ -> query }
                // Новий текст скасовує запит, що ще йде, тож старі результати не перезапишуть нові
                .collectLatest(::search)
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    /**
     * Повернення на вкладку: стрічка й свої дерева перечитуються, бо дерево могли щойно опублікувати,
     * зняти чи видалити в Goal Lab. Старий список лишається на екрані, поки йде запит. Під час першого
     * завантаження нічого не робить: воно вже йде.
     */
    fun refresh() {
        if (_uiState.value !is CatalogUiState.Loading) retries.update { it + 1 }
    }

    fun retry() {
        _uiState.value = CatalogUiState.Loading
        retries.update { it + 1 }
    }

    fun openPreview(id: String) {
        val current = _preview.value
        if (current is PreviewUiState.Loaded && current.roadmap.id == id) return
        previewJob?.cancel()
        _preview.value = PreviewUiState.Loading(id)
        previewJob = viewModelScope.launch {
            _preview.value = when (val result = repository.getPublicRoadmap(id)) {
                is ApiResult.Success -> PreviewUiState.Loaded(result.data)
                is ApiResult.Error -> PreviewUiState.Error(id, result.userMessage())
            }
        }
    }

    fun retryPreview() {
        val error = _preview.value as? PreviewUiState.Error ?: return
        openPreview(error.id)
    }

    fun closePreview() {
        previewJob?.cancel()
        _preview.value = PreviewUiState.None
    }

    /**
     * Одне клонування за раз: повторний тап не створить другу копію. Якщо копія цього дерева вже є,
     * відкривається вона, а не робиться ще одна.
     */
    fun cloneRoadmap(id: String) {
        if (_clone.value.cloningId != null) return
        val existing = (_uiState.value as? CatalogUiState.Content)?.space?.target(id)
        if (existing != null) {
            _clone.update { it.copy(clonedRoadmapId = existing) }
            return
        }
        _clone.update { it.copy(cloningId = id) }
        viewModelScope.launch {
            when (val result = repository.clonePublicRoadmap(id)) {
                is ApiResult.Success -> {
                    sessionCopies[id] = result.data
                    _uiState.update { state ->
                        if (state is CatalogUiState.Content) {
                            state.copy(space = MySpace(state.space.ownIds + result.data, state.space.copies + (id to result.data)))
                        } else {
                            state
                        }
                    }
                    _clone.update { it.copy(cloningId = null, clonedRoadmapId = result.data) }
                }
                is ApiResult.Error -> {
                    val message = result.userMessage()
                    _clone.update { it.copy(cloningId = null, error = message) }
                }
            }
        }
    }

    /** Екран уже відкрив нове дерево; після повернення в каталог воно не відкриється вдруге. */
    fun onClonedRoadmapOpened() = _clone.update { it.copy(clonedRoadmapId = null) }

    fun onCloneErrorShown() = _clone.update { it.copy(error = null) }

    private suspend fun search(query: String) = coroutineScope {
        _uiState.update { if (it is CatalogUiState.Content) it.copy(searching = true) else CatalogUiState.Loading }
        // Свої дерева разом зі стрічкою: дерево могли щойно опублікувати в Goal Lab. Якщо список
        // не завантажився, лишаються кнопки "Clone": бекенд дозволяє клонувати й своє дерево
        val mine = async { repository.getMyRoadmaps() }
        val result = repository.getPublicRoadmaps(search = query.takeIf { it.isNotEmpty() })
        val space = mySpace((mine.await() as? ApiResult.Success)?.data.orEmpty(), sessionCopies)
        _uiState.value = when (result) {
            is ApiResult.Success -> CatalogUiState.Content(result.data, space = space)
            is ApiResult.Error -> CatalogUiState.Error(result.userMessage())
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}
