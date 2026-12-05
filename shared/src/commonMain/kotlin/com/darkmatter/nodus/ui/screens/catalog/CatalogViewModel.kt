package com.darkmatter.nodus.ui.screens.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.model.PublicRoadmapFullDto
import com.darkmatter.nodus.data.model.PublicRoadmapSummaryDto
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.common.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CatalogUiState {
    data object Loading : CatalogUiState

    data class Error(val message: String) : CatalogUiState

    /** [searching]: новий пошук ще йде, старий список лишається на екрані. */
    data class Content(
        val roadmaps: List<PublicRoadmapSummaryDto>,
        val searching: Boolean = false,
    ) : CatalogUiState
}

/** Права панель "Public Tree (Preview)": нічого не вибрано, завантаження, дерево або помилка. */
sealed interface PreviewUiState {
    data object None : PreviewUiState

    data class Loading(val id: String) : PreviewUiState

    data class Error(val id: String, val message: String) : PreviewUiState

    data class Loaded(val roadmap: PublicRoadmapFullDto) : PreviewUiState
}

/** Стрічка публічних дерев (GET /api/public-roadmaps?search=) і перегляд одного (GET /api/public-roadmaps/{id}). */
class CatalogViewModel(
    private val repository: RoadmapRepository = AppContainer.roadmapRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<CatalogUiState>(CatalogUiState.Loading)
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _preview = MutableStateFlow<PreviewUiState>(PreviewUiState.None)
    val preview: StateFlow<PreviewUiState> = _preview.asStateFlow()

    private var searchJob: Job? = null
    private var previewJob: Job? = null

    init {
        search(debounce = false)
    }

    /** Пошук іде на бекенд після паузи у введенні, щоб не слати запит на кожну літеру. */
    fun onQueryChange(value: String) {
        if (value == _query.value) return
        _query.value = value
        search(debounce = true)
    }

    fun retry() {
        _uiState.value = CatalogUiState.Loading
        search(debounce = false)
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

    private fun search(debounce: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(SEARCH_DEBOUNCE_MS)
            _uiState.update { if (it is CatalogUiState.Content) it.copy(searching = true) else CatalogUiState.Loading }
            val search = _query.value.trim().takeIf { it.isNotEmpty() }
            _uiState.value = when (val result = repository.getPublicRoadmaps(search = search)) {
                is ApiResult.Success -> CatalogUiState.Content(result.data)
                is ApiResult.Error -> CatalogUiState.Error(result.userMessage())
            }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}
