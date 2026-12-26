package com.m57.hermescontrol.ui.skills

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.local.SwrCache
import com.m57.hermescontrol.data.model.Skill
import com.m57.hermescontrol.data.model.ToggleSkillRequest
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.ui.common.ToastHost
import com.m57.hermescontrol.ui.common.safeLaunchSwrLoad
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SkillsUiState(
    val isLoading: Boolean = false,
    val skills: List<Skill> = emptyList(),
    val errorMessage: String? = null,
    val toastMessage: String? = null,
)

class SkillsViewModel(
    application: Application,
    private val scopedApi: HermesApiService?,
) : AndroidViewModel(application),
    ToastHost {
    constructor(application: Application) : this(application, null)

    private val api: HermesApiService
        get() = scopedApi ?: ApiClient.hermesApi

    private val _uiState = MutableStateFlow(SkillsUiState())
    val uiState: StateFlow<SkillsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val skillsCache = SwrCache<String, List<Skill>>()
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    fun loadSkills(forceRefresh: Boolean = false) {
        loadJob =
            safeLaunchSwrLoad(
                cache = skillsCache,
                forceRefresh = forceRefresh,
                currentJob = loadJob,
                onCacheHit = { cached ->
                    _uiState.update { it.copy(isLoading = false, skills = cached, errorMessage = null) }
                },
                apiCall = { safeApiCall { api.getSkills() } },
                onStart = { _uiState.update { it.copy(isLoading = true, errorMessage = null) } },
                onSuccess = { data ->
                    _uiState.update { it.copy(isLoading = false, skills = data.orEmpty()) }
                },
                onError = { errorMsg ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load skills: $errorMsg",
                        )
                    }
                },
            )
    }

    fun toggleSkill(skill: Skill) {
        val originalEnabled = skill.enabled
        val targetEnabled = !originalEnabled
        val requestScope = runCatching { AuthManager.currentDataScope() }.getOrNull()

        // Optimistically update
        _uiState.update { state ->
            state.copy(
                skills =
                    state.skills.map {
                        if (it.name == skill.name) it.copy(enabled = targetEnabled) else it
                    },
            )
        }

        viewModelScope.launch {
            val result =
                withContext(ioDispatcher) {
                    safeApiCall { api.toggleSkill(ToggleSkillRequest(skill.name, targetEnabled)) }
                }
            val currentScope = runCatching { AuthManager.currentDataScope() }.getOrNull()
            if (requestScope != null && currentScope != requestScope) return@launch
            if (result is NetworkResult.Success) {
                val updated = _uiState.value.skills
                if (requestScope != null) {
                    skillsCache.put(requestScope.scopedKey("default"), updated)
                }
            } else if (result is NetworkResult.Failure) {
                revertSkillToggle(
                    skill.name,
                    originalEnabled,
                    "Failed to toggle skill: ${result.error.message}",
                )
                val reverted = _uiState.value.skills
                if (requestScope != null) {
                    skillsCache.put(requestScope.scopedKey("default"), reverted)
                }
            }
        }
    }

    private fun revertSkillToggle(
        name: String,
        originalEnabled: Boolean,
        errorMsg: String,
    ) {
        _uiState.update { state ->
            state.copy(
                skills =
                    state.skills.map {
                        if (it.name == name) it.copy(enabled = originalEnabled) else it
                    },
                toastMessage = errorMsg,
            )
        }
    }

    internal suspend fun readSkill(name: String): NetworkResult<String> =
        withContext(ioDispatcher) {
            when (val result = safeApiCall { api.getSkillContent(name) }) {
                is NetworkResult.Success -> NetworkResult.Success(result.data?.content.orEmpty())
                is NetworkResult.Failure -> result
            }
        }

    override fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
