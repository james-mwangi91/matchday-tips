package com.matchdaytips.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.matchdaytips.app.data.AppConfig
import com.matchdaytips.app.data.Repository
import com.matchdaytips.app.data.Tips
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val tips: Tips? = null,
    val config: AppConfig? = null,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val _state = MutableStateFlow(UiState(tips = repo.cachedTips(), config = repo.cachedConfig()))
    val state: StateFlow<UiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            val tips = async { runCatching { repo.fetchTips() } }
            val config = async { runCatching { repo.fetchConfig() } }
            val t = tips.await()
            val c = config.await()
            _state.update {
                it.copy(
                    tips = t.getOrNull() ?: it.tips,
                    config = c.getOrNull() ?: it.config,
                    refreshing = false,
                    error = if (t.isFailure) "Couldn't load today's tips. Check your connection and pull to refresh." else null,
                )
            }
        }
    }
}
