package com.darkmatter.nodus.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darkmatter.nodus.core.di.AppContainer
import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Дані для оболонки застосунку: зараз це лише ім'я користувача для бічного меню. */
class ShellViewModel(
    private val authRepository: AuthRepository = AppContainer.authRepository,
) : ViewModel() {

    // Спершу збережений нікнейм (є й офлайн), порожній рядок, якщо його ще немає
    private val _username = MutableStateFlow(authRepository.savedNickname().orEmpty())
    val username: StateFlow<String> = _username.asStateFlow()

    init {
        refresh()
    }

    /** Помилка мережі нічого не ламає: лишається збережене ім'я. */
    private fun refresh() {
        viewModelScope.launch {
            val result = authRepository.getCurrentUser()
            if (result is ApiResult.Success) _username.value = result.data.nickname
        }
    }
}
