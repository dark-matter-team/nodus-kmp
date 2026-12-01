package com.darkmatter.nodus.ui.screens.roadmap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.model.RoadmapFullDto
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.common.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface RoadmapUiState {
    data object Loading : RoadmapUiState

    data class Error(val message: String) : RoadmapUiState

    data class Content(val roadmap: RoadmapFullDto) : RoadmapUiState
}

/** Одне дерево з усіма вузлами: GET /api/roadmaps/{id}. */
class RoadmapViewModel(
    private val roadmapId: String,
    private val repository: RoadmapRepository = AppContainer.roadmapRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<RoadmapUiState>(RoadmapUiState.Loading)
    val uiState: StateFlow<RoadmapUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        _uiState.value = RoadmapUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = repository.getRoadmap(roadmapId)) {
                is ApiResult.Success -> RoadmapUiState.Content(result.data)
                is ApiResult.Error -> RoadmapUiState.Error(result.userMessage())
            }
        }
    }
}
