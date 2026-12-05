package com.darkmatter.nodus.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.model.UserDto
import com.darkmatter.nodus.data.repository.AuthRepository
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.common.userMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ProfileUiState {
    data object Loading : ProfileUiState

    data class Error(val message: String) : ProfileUiState

    /**
     * [stats] null: список дерев не завантажився, лічильники показуються прочерком.
     * [deleting]: запит на видалення акаунта ще йде. [actionError]: текст для снекбара.
     */
    data class Content(
        val user: UserDto,
        val stats: RoadmapStats?,
        val deleting: Boolean = false,
        val actionError: String? = null,
    ) : ProfileUiState
}

/**
 * Профіль (GET /api/users/me) і лічильники дерев (GET /api/roadmaps).
 * Один на всю оболонку: з нього ж бере нікнейм бічне меню десктопа.
 */
class ProfileViewModel(
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val roadmapRepository: RoadmapRepository = AppContainer.roadmapRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    /** Лічильники могли змінитись у Goal Lab, тому оновлюються щоразу при відкритті профілю. */
    fun refreshStats() {
        if (_uiState.value !is ProfileUiState.Content) return
        viewModelScope.launch {
            val result = roadmapRepository.getMyRoadmaps()
            if (result is ApiResult.Success) updateContent { it.copy(stats = result.data.toStats()) }
        }
    }

    /** Перехід на екран входу робить AppNavHost, коли сесія завершується. */
    fun logout() = authRepository.logout()

    /** Після успіху сесія завершується в репозиторії, і AppNavHost відкриває вхід. */
    fun deleteAccount() {
        val content = _uiState.value as? ProfileUiState.Content ?: return
        if (content.deleting) return
        updateContent { it.copy(deleting = true) }
        viewModelScope.launch {
            val result = authRepository.deleteAccount()
            if (result is ApiResult.Error) {
                val message = result.userMessage()
                updateContent { it.copy(deleting = false, actionError = message) }
            }
        }
    }

    fun onActionErrorShown() = updateContent { it.copy(actionError = null) }

    private fun load() {
        _uiState.value = ProfileUiState.Loading
        viewModelScope.launch {
            val roadmaps = async { roadmapRepository.getMyRoadmaps() }
            _uiState.value = when (val user = authRepository.getCurrentUser()) {
                is ApiResult.Success -> ProfileUiState.Content(
                    user = user.data,
                    stats = (roadmaps.await() as? ApiResult.Success)?.data?.toStats(),
                )
                is ApiResult.Error -> {
                    roadmaps.cancel()
                    ProfileUiState.Error(user.userMessage())
                }
            }
        }
    }

    private fun updateContent(transform: (ProfileUiState.Content) -> ProfileUiState.Content) {
        _uiState.update { state -> if (state is ProfileUiState.Content) transform(state) else state }
    }
}
