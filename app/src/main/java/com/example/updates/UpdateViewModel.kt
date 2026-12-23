package com.example.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UpdateViewModel(
    private val repository: UpdateRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun buildInitialState(): UpdateUiState {
        val repo = repository.loadGithubRepo()
        val cached = repository.loadCachedRelease()
        val status = when {
            cached != null && UpdateChecker.compareVersions(cached.tagName, BuildConfig.VERSION_NAME) > 0 ->
                UpdateStatus.UpdateAvailable(cached)
            cached != null -> UpdateStatus.UpToDate
            else -> UpdateStatus.Idle
        }
        return UpdateUiState(
            installedVersionName = BuildConfig.VERSION_NAME,
            installedVersionCode = BuildConfig.VERSION_CODE,
            githubRepo = repo,
            autoCheckEnabled = repository.loadAutoCheckEnabled(),
            lastCheckMs = repository.loadLastCheckMs(),
            status = status,
        )
    }

    fun saveGithubRepo(rawRepo: String) {
        val cleaned = UpdateChecker.cleanRepoInput(rawRepo)
        repository.saveGithubRepo(cleaned)
        _uiState.update { it.copy(githubRepo = cleaned, status = UpdateStatus.Idle) }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        repository.saveAutoCheckEnabled(enabled)
        _uiState.update { it.copy(autoCheckEnabled = enabled) }
    }

    fun checkIfDue(lowPowerMode: Boolean) {
        val state = _uiState.value
        if (!state.autoCheckEnabled || lowPowerMode) return
        if (!UpdateChecker.isValidGithubRepo(state.githubRepo)) return
        if (state.status is UpdateStatus.Checking) return
        val ageMs = System.currentTimeMillis() - state.lastCheckMs
        if (ageMs < AUTO_CHECK_INTERVAL_MS && state.lastCheckMs > 0L) return
        checkForUpdates(force = false)
    }

    fun checkForUpdates(force: Boolean = true) {
        val repo = _uiState.value.githubRepo.trim()
        if (!UpdateChecker.isValidGithubRepo(repo)) {
            if (force) {
                val msg = "Configura tu repositorio de GitHub (usuario/repositorio)."
                _uiState.update { it.copy(status = UpdateStatus.Error(msg)) }
                _messages.tryEmit(msg)
            }
            return
        }
        if (_uiState.value.status is UpdateStatus.Checking) return

        _uiState.update { it.copy(status = UpdateStatus.Checking) }
        viewModelScope.launch {
            when (val res = UpdateChecker.fetchLatestRelease(repo)) {
                is UpdateCheckResult.Success -> {
                    val now = System.currentTimeMillis()
                    repository.saveLastResult(res.info, now)
                    val isNewer = UpdateChecker.compareVersions(res.info.tagName, BuildConfig.VERSION_NAME) > 0
                    val nextStatus = if (isNewer) {
                        UpdateStatus.UpdateAvailable(res.info)
                    } else {
                        UpdateStatus.UpToDate
                    }
                    _uiState.update { it.copy(lastCheckMs = now, status = nextStatus) }
                    if (force) {
                        _messages.tryEmit(
                            if (isNewer) "Nueva versión disponible: ${res.info.tagName}"
                            else "Ya tienes la versión más reciente",
                        )
                    }
                }
                is UpdateCheckResult.Failure -> {
                    _uiState.update { it.copy(status = UpdateStatus.Error(res.message)) }
                    if (force) _messages.tryEmit(res.message)
                }
            }
        }
    }

    fun openReleasePage(context: Context, releaseUrl: String) {
        if (!UpdateChecker.isSafeGitHubUrl(releaseUrl)) {
            _messages.tryEmit("El enlace de lanzamiento no pertenece a GitHub.")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            _messages.tryEmit("No se encontró un navegador para abrir GitHub.")
        }
    }

    class Factory(private val appContext: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UpdateViewModel(UpdateRepository(appContext.applicationContext)) as T
        }
    }

    companion object {
        private const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L
    }
}
