package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.AudioTrack
import com.example.data.ListeningStatsSummary
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MusicAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SmartPlaylistSuggestion(
    val name: String,
    val description: String,
    val recommendedEqTip: String,
    val matchedTrackIds: List<String>,
)

class MusicAiRepository(
    private val appContext: Context? = null,
) {

    private fun requireFirebaseReady() {
        val ctx = appContext
        if (ctx != null) {
            val status = ensureFirebaseInitialized(ctx)
            if (!status.isReady) {
                throw IllegalStateException(
                    status.detail
                        ?: "Firebase no está inicializado en esta compilación. Actualiza o reinstala la app.",
                )
            }
        } else {
            val apps = runCatching { FirebaseApp.getInstance() }
            if (apps.isFailure) {
                throw IllegalStateException(
                    "Firebase no está inicializado en este dispositivo. Cierra y vuelve a abrir la app.",
                )
            }
        }
    }

    private val systemPrompt = content {
        text(
            "Eres el asistente musical integrado en Music 3000, un reproductor de música para Android. " +
                "Responde siempre en español natural, claro, breve y útil. " +
                "Cuando el usuario pregunte sobre sus canciones, hábitos o ecualizador de 10 bandas (31 Hz a 16 kHz), da consejos prácticos.",
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryTextModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val playlistSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "name" to Schema.string(description = "Nombre corto y atractivo para la lista de reproducción en español"),
                "description" to Schema.string(description = "Breve descripción del ambiente musical en español"),
                "eqTip" to Schema.string(description = "Sugerencia breve de ecualización de 10 bandas para esta lista"),
                "trackIds" to Schema.array(
                    items = Schema.string(description = "ID exacto de la canción seleccionada de la biblioteca proporcionada"),
                    description = "IDs exactos de las canciones seleccionadas",
                ),
            ),
            optionalProperties = listOf("eqTip"),
        )
    }

    private fun createPlaylistModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = playlistSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryPlaylistModel by lazy {
        createPlaylistModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackPlaylistModel by lazy {
        createPlaylistModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamAssistantReply(prompt: String): Flow<String> = flow {
        requireFirebaseReady()
        val emitted = StringBuilder()
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryTextModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emitted.append(delta)
                        emit(emitted.toString())
                    }
                }
            }
            return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary stream timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary stream transient error; falling back", e)
        }

        emitted.clear()
        withTimeout(FALLBACK_TIMEOUT_MS) {
            fallbackTextModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    emitted.append(delta)
                    emit(emitted.toString())
                }
            }
        }
    }

    suspend fun generateSmartPlaylist(
        moodRequest: String,
        availableTracks: List<AudioTrack>,
    ): SmartPlaylistSuggestion {
        requireFirebaseReady()
        val catalogLines = availableTracks.take(80).joinToString("\n") { t ->
            "- id=\"${t.id}\" | titulo=\"${t.title}\" | artista=\"${t.artist}\" | album=\"${t.album}\" | duracion=${t.durationMs / 1000}s | formato=${t.format} | carpeta=\"${t.folderName}\" | estrellas=${t.rating}"
        }
        val prompt = """
            El usuario quiere crear una lista inteligente para: "$moodRequest".
            Biblioteca disponible:
            $catalogLines

            Selecciona únicamente IDs exactos de la lista anterior que mejor encajen con la petición del usuario.
            Si hay pocas canciones, elige las más adecuadas disponibles.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryPlaylistModel,
            fallback = fallbackPlaylistModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("El modelo devolvió una respuesta vacía.")
        }

        val json = JSONObject(jsonString)
        val validIds = availableTracks.map { it.id }.toSet()
        val rawIds = json.optJSONArray("trackIds")
        val matched = buildList {
            if (rawIds != null) {
                for (i in 0 until rawIds.length()) {
                    val candidate = rawIds.optString(i)
                    if (candidate in validIds && candidate !in this) {
                        add(candidate)
                    }
                }
            }
        }
        return SmartPlaylistSuggestion(
            name = json.optString("name", "Lista IA").ifBlank { "Lista IA" },
            description = json.optString("description", "Creada según tu petición."),
            recommendedEqTip = json.optString("eqTip", ""),
            matchedTrackIds = matched,
        )
    }

    fun buildListeningInsightPrompt(
        stats: ListeningStatsSummary,
        allTracks: List<AudioTrack>,
    ): String {
        val top = allTracks
            .filter { it.totalListenedMs > 0L }
            .sortedByDescending { it.totalListenedMs }
            .take(5)
            .joinToString(", ") { "${it.title} (${it.totalListenedMs / 1000}s)" }
            .ifBlank { "Aún sin historial suficiente" }

        val formats = allTracks.groupBy { it.format.uppercase() }
            .entries.joinToString(", ") { "${it.key}: ${it.value.size}" }
            .ifBlank { "Sin archivos aún" }

        return """
            Analiza brevemente los hábitos de escucha del usuario en Music 3000 y dale 2 recomendaciones prácticas (por ejemplo, temporizador para dormir, ecualizador o cómo organizar carpetas):
            - Sesión actual: ${stats.sessionMs / 1000} segundos
            - Hoy: ${stats.todayMs / 60000} minutos
            - Últimos 7 días: ${stats.weekMs / 60000} minutos
            - Total acumulado: ${stats.totalMs / 60000} minutos
            - Total de canciones en biblioteca: ${allTracks.size}
            - Formatos: $formats
            - Más escuchadas: $top
        """.trimIndent()
    }

    fun buildTrackInsightPrompt(track: AudioTrack): String {
        val yr = if (track.year > 0) " (${track.year})" else ""
        return """
            El usuario está escuchando: "${track.title}" de "${track.artist}", álbum "${track.album}"$yr, formato ${track.format.uppercase()}, duración ${track.durationMs / 1000}s, carpeta "${track.folderName}".
            Dale una respuesta concisa en español con:
            1. Estilo o ambiente probable de la pista.
            2. Qué ajuste de ecualizador de 10 bandas (31 Hz a 16 kHz) recomiendas.
            3. Qué tipo de música similar combinaría bien en una lista.
        """.trimIndent()
    }
}
