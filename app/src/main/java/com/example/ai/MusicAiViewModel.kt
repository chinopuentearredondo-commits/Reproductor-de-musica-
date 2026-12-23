package com.example.ai

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AudioTrack
import com.example.data.ListeningStatsSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "MusicAiViewModel"

sealed interface AiTextUiState {
    data object Idle : AiTextUiState
    data object Loading : AiTextUiState
    data class Streaming(val text: String) : AiTextUiState
    data class Success(val text: String) : AiTextUiState
    data class Error(val message: String) : AiTextUiState
}

sealed interface AiPlaylistUiState {
    data object Idle : AiPlaylistUiState
    data object Loading : AiPlaylistUiState
    data class Success(val suggestion: SmartPlaylistSuggestion) : AiPlaylistUiState
    data class Error(val message: String) : AiPlaylistUiState
}

class MusicAiViewModel(
    private val aiRepository: MusicAiRepository = MusicAiRepository(),
) : ViewModel() {

    private val _assistantState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val assistantState: StateFlow<AiTextUiState> = _assistantState.asStateFlow()

    private val _playlistState = MutableStateFlow<AiPlaylistUiState>(AiPlaylistUiState.Idle)
    val playlistState: StateFlow<AiPlaylistUiState> = _playlistState.asStateFlow()

    private var lastTextPrompt: String? = null
    private var lastPlaylistArgs: Pair<String, List<AudioTrack>>? = null

    fun askAssistant(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        lastTextPrompt = clean
        runStreamingPrompt(clean)
    }

    fun analyzeListeningStats(stats: ListeningStatsSummary, tracks: List<AudioTrack>) {
        val prompt = aiRepository.buildListeningInsightPrompt(stats, tracks)
        lastTextPrompt = prompt
        runStreamingPrompt(prompt)
    }

    fun analyzeCurrentTrack(track: AudioTrack) {
        val prompt = aiRepository.buildTrackInsightPrompt(track)
        lastTextPrompt = prompt
        runStreamingPrompt(prompt)
    }

    fun retryLastAssistantPrompt() {
        val prompt = lastTextPrompt ?: return
        runStreamingPrompt(prompt)
    }

    private fun runStreamingPrompt(prompt: String) {
        viewModelScope.launch {
            _assistantState.value = AiTextUiState.Loading
            var finalText = ""
            try {
                aiRepository.streamAssistantReply(prompt).collect { accumulated ->
                    finalText = accumulated
                    _assistantState.value = AiTextUiState.Streaming(accumulated)
                }
                if (finalText.isNotBlank()) {
                    _assistantState.value = AiTextUiState.Success(finalText)
                } else {
                    _assistantState.value = AiTextUiState.Error("El asistente no devolvió texto.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI streaming timed out", e)
                _assistantState.value = AiTextUiState.Error("La solicitud tardó demasiado. Verifica tu conexión e inténtalo de nuevo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI streaming failed", e)
                _assistantState.value = AiTextUiState.Error(formatAiError(e))
            }
        }
    }

    fun generateSmartPlaylist(moodRequest: String, availableTracks: List<AudioTrack>) {
        val clean = moodRequest.trim()
        if (clean.isEmpty()) return
        if (availableTracks.isEmpty()) {
            _playlistState.value = AiPlaylistUiState.Error(
                "Primero agrega canciones a tu biblioteca o crea las pistas de prueba.",
            )
            return
        }
        lastPlaylistArgs = clean to availableTracks
        viewModelScope.launch {
            _playlistState.value = AiPlaylistUiState.Loading
            try {
                val suggestion = aiRepository.generateSmartPlaylist(clean, availableTracks)
                _playlistState.value = AiPlaylistUiState.Success(suggestion)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart playlist timed out", e)
                _playlistState.value = AiPlaylistUiState.Error("Tiempo de espera agotado al crear la lista.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart playlist generation failed", e)
                _playlistState.value = AiPlaylistUiState.Error(formatAiError(e))
            }
        }
    }

    fun retryLastPlaylist() {
        val args = lastPlaylistArgs ?: return
        generateSmartPlaylist(args.first, args.second)
    }

    fun clearPlaylistResult() {
        _playlistState.value = AiPlaylistUiState.Idle
    }

    private fun formatAiError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "default firebaseapp is not initialized" in lower ->
                "Firebase no pudo inicializarse en esta instalación. Asegúrate de tener la versión más reciente con google-services.json incluido."
            "app check" in lower || "403" in lower ->
                "Verificación de seguridad (App Check) rechazada. Revisa tu conexión o actualiza la app."
            "network" in lower || "unable to resolve host" in lower || "unknownhost" in lower ->
                "Sin conexión a internet. Conéctate a Wi-Fi o datos móviles e inténtalo de nuevo."
            "429" in lower || "quota" in lower || "resource exhausted" in lower ->
                "Límite temporal alcanzado. Espera unos segundos y pulsa Reintentar."
            raw.isNotBlank() -> raw
            else -> "No se pudo conectar con el Asistente IA."
        }
    }

    class Factory(
        private val appContext: Context? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MusicAiViewModel(
                aiRepository = MusicAiRepository(appContext?.applicationContext ?: appContext),
            ) as T
        }
    }
}
