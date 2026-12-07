package com.darkmatter.nodus.ui.onboarding.guided

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.repository.RoadmapRepository
import com.darkmatter.nodus.ui.theme.NebulaBackground
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Чи показувати онбординг: [Show] у акаунті ще нема дерев, [HasTrees] є, [Unavailable] не вдалося дізнатися. */
sealed interface GuidedGateState {
    data object Checking : GuidedGateState
    data object Show : GuidedGateState
    data object HasTrees : GuidedGateState
    data object Unavailable : GuidedGateState
}

/** Онбординг після входу потрібен лише акаунту без жодного дерева (GET /api/roadmaps). */
class GuidedGateViewModel(
    private val repository: RoadmapRepository = AppContainer.roadmapRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<GuidedGateState>(GuidedGateState.Checking)
    val state: StateFlow<GuidedGateState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = when (val result = repository.getMyRoadmaps()) {
                is ApiResult.Success -> if (result.data.isEmpty()) GuidedGateState.Show else GuidedGateState.HasTrees
                is ApiResult.Error -> GuidedGateState.Unavailable
            }
        }
    }
}

/**
 * Вхід в онбординг після входу: поки перевіряємо дерева, крутиться індикатор. Якщо дерева вже є,
 * [onHasTrees]; якщо мережі нема, [onUnavailable] (покажемо наступного разу); інакше [content],
 * тобто крок 1, форма генерації з KNU-40.
 */
@Composable
fun GuidedGate(
    onHasTrees: () -> Unit,
    onUnavailable: () -> Unit,
    viewModel: GuidedGateViewModel = viewModel { GuidedGateViewModel() },
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state) {
        when (state) {
            GuidedGateState.HasTrees -> onHasTrees()
            GuidedGateState.Unavailable -> onUnavailable()
            else -> Unit
        }
    }
    if (state == GuidedGateState.Show) {
        content()
    } else {
        Box(Modifier.fillMaxSize()) {
            NebulaBackground()
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}
