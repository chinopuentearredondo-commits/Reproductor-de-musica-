package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.AudioTrack
import com.example.data.CustomEqPreset
import com.example.data.EqualizerConfig
import com.example.data.EqualizerState
import com.example.data.PersistedPlaybackSession
import com.example.data.ReverbPreset
import com.example.data.PlaybackUiState
import com.example.data.PreferencesRepository
import com.example.data.RepeatModeState
import com.example.data.SleepTimerState
import com.example.data.SonoraRepository
import com.example.data.SortOption
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlaybackController(
    private val context: Context,
    private val repository: SonoraRepository,
    private val preferences: PreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    // Dedicated high-frequency clock stream so 500ms position ticks don't recompose unrelated screens
    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _sessionListenedMs = MutableStateFlow(0L)
    val sessionListenedMs: StateFlow<Long> = _sessionListenedMs.asStateFlow()

    val equalizerState: StateFlow<EqualizerState> = SonoraEqEngine.state

    private var lastAccumulatedTickMs = 0L
    private var pendingPersistMs = 0L
    private var lastRecordedTrackId: String? = null
    private var currentQueue: List<AudioTrack> = emptyList()
    private var latestLibraryTracks: List<AudioTrack> = emptyList()
    private var currentSortOption: SortOption = SortOption.DATE_MODIFIED
    private var eqLoadedOnce = false
    private var cachedPersistedSession: PersistedPlaybackSession? = null
    private var hasLoadedPersistedSession = false
    private var hasAttemptedRestore = false
    private var hasUserInteractedWithQueue = false
    private var lastSessionSaveElapsedMs = 0L
    private var pendingRestoredPositionMs: Long? = null
    @Volatile private var isAppInForeground = true
    @Volatile private var isGameModeEnabled = false
    @Volatile private var isAutoOptimizeOnExit = true

    val isLowPowerEffective: Boolean
        get() = isGameModeEnabled || (isAutoOptimizeOnExit && !isAppInForeground)

    init {
        scope.launch {
            cachedPersistedSession = preferences.loadLastPlaybackSession()
            hasLoadedPersistedSession = true
            maybeRestoreSession()
        }
        scope.launch {
            preferences.userPreferences.collect { prefs ->
                currentSortOption = prefs.displayOptions.sortOption
                isGameModeEnabled = prefs.performanceConfig.gameModeEnabled
                isAutoOptimizeOnExit = prefs.performanceConfig.autoOptimizeOnExit
                if (!eqLoadedOnce) {
                    eqLoadedOnce = true
                    SonoraEqEngine.applyConfig(prefs.eqConfig, prefs.customEqPresets)
                }
                _playbackState.update { state ->
                    state.copy(sleepTimer = state.sleepTimer.copy(fadeOutEnabled = prefs.sleepFadeOut))
                }
                ensureTickerState()
            }
        }
        connect()
    }

    fun setAppInForeground(inForeground: Boolean) {
        if (isAppInForeground == inForeground) return
        isAppInForeground = inForeground
        if (!inForeground) {
            flushListeningTime()
            persistPlaybackSession(force = true)
        } else {
            syncFromController()
            maybeRestoreSession()
        }
        ensureTickerState()
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, SonoraMediaService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncFromController()
                    maybeRestoreSession()
                    startTicker()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                pendingRestoredPositionMs = null
                lastAccumulatedTickMs = System.currentTimeMillis()
            } else {
                flushListeningTime()
                persistPlaybackSession(force = true)
                lastAccumulatedTickMs = 0L
            }
            syncFromController()
            ensureTickerState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val sleep = _playbackState.value.sleepTimer
            if (sleep.isActive && sleep.stopAtEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                cancelSleepTimer()
                mediaController?.pause()
                mediaController?.volume = 1f
            }
            syncFromController()
            if (hasAttemptedRestore || hasUserInteractedWithQueue) {
                persistPlaybackSession(force = true)
            }
            val currentTrack = _playbackState.value.currentTrack
            if (currentTrack != null && currentTrack.id != lastRecordedTrackId) {
                lastRecordedTrackId = currentTrack.id
                val shouldUpdateLastPlayed = currentSortOption != SortOption.LAST_PLAYED
                scope.launch {
                    repository.recordTrackStarted(currentTrack.id, shouldUpdateLastPlayed)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _playbackState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            persistPlaybackSession(force = true)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                else -> RepeatModeState.OFF
            }
            _playbackState.update { it.copy(repeatMode = mapped) }
            persistPlaybackSession(force = true)
        }
    }

    private fun ensureTickerState() {
        val controller = mediaController
        if (controller != null && controller.isPlaying) {
            if (tickerJob?.isActive != true) {
                startTicker()
            }
        } else {
            tickerJob?.cancel()
            tickerJob = null
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val controller = mediaController ?: break
                val isPlaying = controller.isPlaying
                if (!isPlaying) {
                    flushListeningTime()
                    lastAccumulatedTickMs = 0L
                    _playbackState.update { it.copy(isPlaying = false) }
                    break
                }

                val pos = controller.currentPosition.coerceAtLeast(0L)
                val dur = controller.duration.takeIf { it > 0L }
                    ?: _playbackState.value.currentTrack?.durationMs
                    ?: 0L

                val now = System.currentTimeMillis()
                if (lastAccumulatedTickMs > 0L) {
                    val delta = (now - lastAccumulatedTickMs).coerceIn(0L, 5000L)
                    _sessionListenedMs.update { it + delta }
                    pendingPersistMs += delta
                    // Flush SQLite every 20s while playing (5× fewer disk writes during gaming)
                    if (pendingPersistMs >= 20_000L) {
                        flushListeningTime()
                    }
                }
                lastAccumulatedTickMs = now

                _playbackPositionMs.value = pos

                if (now - lastSessionSaveElapsedMs >= 10_000L) {
                    persistPlaybackSession(force = false)
                }

                if (isAppInForeground) {
                    val cur = _playbackState.value
                    if (!cur.isPlaying || cur.durationMs != dur) {
                        _playbackState.update { state ->
                            state.copy(
                                isPlaying = true,
                                durationMs = dur,
                            )
                        }
                    }
                }

                val intervalMs = when {
                    !isAppInForeground -> 2_000L
                    isGameModeEnabled -> 1_000L
                    else -> 500L
                }
                delay(intervalMs)
            }
        }
    }

    private fun flushListeningTime() {
        val delta = pendingPersistMs
        val trackId = _playbackState.value.currentTrack?.id ?: return
        if (delta <= 0L) return
        pendingPersistMs = 0L
        scope.launch {
            repository.addListeningDuration(trackId, delta)
        }
    }

    private fun syncFromController() {
        val controller = mediaController ?: return
        val index = controller.currentMediaItemIndex
        val activeId = controller.currentMediaItem?.mediaId
        val track = currentQueue.firstOrNull { it.id == activeId }
            ?: currentQueue.getOrNull(index)
        val dur = controller.duration.takeIf { it > 0L } ?: track?.durationMs ?: 0L
        val repeat = when (controller.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
            else -> RepeatModeState.OFF
        }
        val rawPos = controller.currentPosition.coerceAtLeast(0L)
        val restoredOverride = pendingRestoredPositionMs
        val pos = if (rawPos == 0L && restoredOverride != null && restoredOverride > 0L) {
            restoredOverride
        } else {
            if (rawPos > 0L) pendingRestoredPositionMs = null
            rawPos
        }
        _playbackPositionMs.value = pos
        _playbackState.update { state ->
            state.copy(
                currentTrack = track,
                queue = if (state.queue === currentQueue) state.queue else currentQueue,
                currentIndex = index,
                isPlaying = controller.isPlaying,
                positionMs = pos,
                durationMs = dur,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeat,
            )
        }
    }

    private fun maybeRestoreSession() {
        val controller = mediaController ?: return
        if (latestLibraryTracks.isEmpty() || hasUserInteractedWithQueue) return

        // Case A: MediaService stayed alive while Activity/UI recreated
        if (controller.mediaItemCount > 0 && currentQueue.isEmpty()) {
            val byId = latestLibraryTracks.associateBy { it.id }
            val rebuilt = buildList {
                for (i in 0 until controller.mediaItemCount) {
                    val id = controller.getMediaItemAt(i).mediaId
                    byId[id]?.let { add(it) }
                }
            }
            if (rebuilt.isNotEmpty()) {
                currentQueue = rebuilt
                hasAttemptedRestore = true
                lastRecordedTrackId = controller.currentMediaItem?.mediaId
                syncFromController()
                persistPlaybackSession(force = false)
            }
            return
        }

        // Case B: Cold start after long idle / process death -> restore last session in PAUSED state
        if (controller.mediaItemCount != 0 || currentQueue.isNotEmpty() || hasAttemptedRestore) return
        if (!hasLoadedPersistedSession) return

        val session = cachedPersistedSession ?: run {
            hasAttemptedRestore = true
            return
        }
        val byId = latestLibraryTracks.associateBy { it.id }
        val resolvedQueue = session.queueIds.mapNotNull { byId[it] }
            .ifEmpty { listOfNotNull(byId[session.trackId]) }

        if (resolvedQueue.isEmpty()) {
            // Keep waiting in case MediaStore scan hasn't finished returning tracks yet
            return
        }

        val targetIndex = resolvedQueue.indexOfFirst { it.id == session.trackId }.coerceAtLeast(0)
        val targetTrack = resolvedQueue[targetIndex]
        val safePos = if (targetTrack.id == session.trackId) {
            val maxPos = (targetTrack.durationMs - 1000L).coerceAtLeast(0L)
            if (targetTrack.durationMs > 0L) session.positionMs.coerceIn(0L, maxPos) else session.positionMs.coerceAtLeast(0L)
        } else {
            0L
        }

        val exoRepeat = when (session.repeatMode) {
            RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        }

        hasAttemptedRestore = true
        currentQueue = resolvedQueue
        pendingRestoredPositionMs = safePos
        lastRecordedTrackId = targetTrack.id

        controller.volume = 1f
        controller.shuffleModeEnabled = session.shuffleEnabled
        controller.repeatMode = exoRepeat
        controller.setMediaItems(resolvedQueue.map { it.toMediaItem() }, targetIndex, safePos)
        controller.prepare()
        syncFromController()
    }

    private fun persistPlaybackSession(force: Boolean) {
        val controller = mediaController
        val activeTrack = _playbackState.value.currentTrack
            ?: currentQueue.getOrNull(controller?.currentMediaItemIndex ?: 0)
            ?: return
        if (currentQueue.isEmpty()) return

        val now = System.currentTimeMillis()
        if (!force && now - lastSessionSaveElapsedMs < 8_000L) return
        lastSessionSaveElapsedMs = now

        val rawIdx = currentQueue.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0)
        val maxWindow = 500
        val windowedQueue = if (currentQueue.size <= maxWindow) {
            currentQueue
        } else {
            val half = maxWindow / 2
            val start = (rawIdx - half).coerceIn(0, currentQueue.size - maxWindow)
            currentQueue.subList(start, start + maxWindow)
        }

        val pos = controller?.currentPosition?.coerceAtLeast(0L)
            ?: _playbackPositionMs.value.coerceAtLeast(0L)
        val repeatMode = when (controller?.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
            else -> _playbackState.value.repeatMode
        }
        val shuffle = controller?.shuffleModeEnabled ?: _playbackState.value.shuffleEnabled

        val snapshot = PersistedPlaybackSession(
            trackId = activeTrack.id,
            queueIds = windowedQueue.map { it.id },
            positionMs = pos,
            shuffleEnabled = shuffle,
            repeatMode = repeatMode,
        )
        cachedPersistedSession = snapshot
        scope.launch {
            preferences.saveLastPlaybackSession(snapshot)
        }
    }

    fun playQueue(tracks: List<AudioTrack>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        hasUserInteractedWithQueue = true
        hasAttemptedRestore = true
        pendingRestoredPositionMs = null
        currentQueue = tracks
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val controller = mediaController ?: run {
            connect()
            return
        }
        val items = tracks.map { it.toMediaItem() }
        controller.volume = 1f
        controller.shuffleModeEnabled = shuffle
        controller.setMediaItems(items, if (shuffle) tracks.indices.random() else safeIndex, 0L)
        controller.prepare()
        controller.play()
        lastAccumulatedTickMs = System.currentTimeMillis()
        syncFromController()
        persistPlaybackSession(force = true)
    }

    fun playTrackAtQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.prepare()
            controller.play()
        }
    }

    fun addTracksToQueue(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        val controller = mediaController ?: return
        val existingIds = currentQueue.map { it.id }.toSet()
        val toAdd = tracks.filter { it.id !in existingIds }
        if (toAdd.isEmpty()) return
        if (currentQueue.isEmpty()) {
            playQueue(toAdd, 0, false)
        } else {
            currentQueue = currentQueue + toAdd
            controller.addMediaItems(toAdd.map { it.toMediaItem() })
            syncFromController()
            persistPlaybackSession(force = true)
        }
    }

    fun removeTrackFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index !in currentQueue.indices) return
        val mutable = currentQueue.toMutableList()
        mutable.removeAt(index)
        currentQueue = mutable
        controller.removeMediaItem(index)
        syncFromController()
        if (currentQueue.isEmpty()) {
            cachedPersistedSession = null
            scope.launch { preferences.clearLastPlaybackSession() }
        } else {
            persistPlaybackSession(force = true)
        }
    }

    fun clearQueue() {
        flushListeningTime()
        hasUserInteractedWithQueue = true
        pendingRestoredPositionMs = null
        currentQueue = emptyList()
        cachedPersistedSession = null
        mediaController?.clearMediaItems()
        mediaController?.pause()
        syncFromController()
        scope.launch { preferences.clearLastPlaybackSession() }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.mediaItemCount == 0 && currentQueue.isNotEmpty()) {
                playQueue(currentQueue, 0)
            } else {
                controller.volume = 1f
                controller.play()
            }
        }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
        }
        controller.play()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(controller.mediaItemCount - 1)
        }
        controller.play()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        pendingRestoredPositionMs = null
        mediaController?.seekTo(clamped)
        _playbackPositionMs.value = clamped
        _playbackState.update { it.copy(positionMs = clamped) }
        persistPlaybackSession(force = true)
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        _playbackState.update { it.copy(shuffleEnabled = controller.shuffleModeEnabled) }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
    }

    fun setNowPlayingOpen(open: Boolean) {
        _playbackState.update {
            it.copy(
                isNowPlayingOpen = open,
                isInAppBubbleVisible = if (open) false else it.isInAppBubbleVisible,
            )
        }
    }

    fun setInAppBubbleVisible(visible: Boolean) {
        _playbackState.update {
            it.copy(
                isInAppBubbleVisible = visible,
                isNowPlayingOpen = if (visible) false else it.isNowPlayingOpen,
            )
        }
    }

    fun refreshTrackMetadata(updatedTracks: List<AudioTrack>) {
        latestLibraryTracks = updatedTracks
        if (currentQueue.isEmpty()) {
            maybeRestoreSession()
            return
        }
        val byId = updatedTracks.associateBy { it.id }
        currentQueue = currentQueue.map { byId[it.id] ?: it }
        val activeId = _playbackState.value.currentTrack?.id
        _playbackState.update { state ->
            state.copy(
                queue = currentQueue,
                currentTrack = activeId?.let { byId[it] } ?: state.currentTrack,
            )
        }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        sleepTimerJob?.cancel()
        val totalMs = minutes * 60_000L
        scope.launch {
            val fadeOut = preferences.userPreferences.first().sleepFadeOut
            _playbackState.update {
                it.copy(
                    sleepTimer = SleepTimerState(
                        isActive = true,
                        remainingMs = totalMs,
                        totalMs = totalMs,
                        stopAtEndOfTrack = false,
                        fadeOutEnabled = fadeOut,
                    ),
                )
            }
            sleepTimerJob = scope.launch {
                val endTime = System.currentTimeMillis() + totalMs
                while (true) {
                    val remaining = (endTime - System.currentTimeMillis()).coerceAtLeast(0L)
                    val currentFade = _playbackState.value.sleepTimer.fadeOutEnabled
                    _playbackState.update {
                        it.copy(sleepTimer = it.sleepTimer.copy(remainingMs = remaining))
                    }
                    if (currentFade && remaining in 1L..10_000L) {
                        val vol = (remaining.toFloat() / 10_000f).coerceIn(0.05f, 1f)
                        mediaController?.volume = vol
                    }
                    if (remaining <= 0L) {
                        flushListeningTime()
                        mediaController?.pause()
                        mediaController?.volume = 1f
                        _playbackState.update {
                            it.copy(
                                sleepTimer = SleepTimerState(
                                    isActive = false,
                                    fadeOutEnabled = currentFade,
                                ),
                            )
                        }
                        break
                    }
                    delay(500L)
                }
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        _playbackState.update {
            it.copy(
                sleepTimer = it.sleepTimer.copy(
                    isActive = true,
                    remainingMs = 0L,
                    totalMs = 0L,
                    stopAtEndOfTrack = true,
                ),
            )
        }
    }

    fun setSleepFadeOut(enabled: Boolean) {
        scope.launch {
            preferences.setSleepFadeOut(enabled)
        }
        _playbackState.update {
            it.copy(sleepTimer = it.sleepTimer.copy(fadeOutEnabled = enabled))
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        mediaController?.volume = 1f
        _playbackState.update {
            it.copy(
                sleepTimer = SleepTimerState(
                    isActive = false,
                    fadeOutEnabled = it.sleepTimer.fadeOutEnabled,
                ),
            )
        }
    }

    fun resetSessionCounter() {
        _sessionListenedMs.value = 0L
        pendingPersistMs = 0L
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        updateEqConfig { it.copy(enabled = enabled) }
    }

    fun setEqualizerBandLevel(bandIndex: Short, levelMb: Short) {
        updateEqConfig { cfg ->
            val list = cfg.bandsMb.toMutableList()
            while (list.size < SonoraEqEngine.centerFrequenciesHz.size) list.add(0)
            val idx = bandIndex.toInt()
            if (idx in list.indices) {
                list[idx] = levelMb.toInt().coerceIn(SonoraEqEngine.MIN_MB.toInt(), SonoraEqEngine.MAX_MB.toInt())
            }
            cfg.copy(bandsMb = list, presetIndex = -1, enabled = true)
        }
    }

    fun setEqualizerBassBoost(percent: Int) {
        updateEqConfig { it.copy(bassBoost = percent.coerceIn(0, 100), toneEnabled = true) }
    }

    fun setEqualizerTrebleBoost(percent: Int) {
        updateEqConfig { it.copy(trebleBoost = percent.coerceIn(0, 100), toneEnabled = true) }
    }

    fun setEqualizerToneEnabled(enabled: Boolean) {
        updateEqConfig { it.copy(toneEnabled = enabled) }
    }

    fun setEqualizerLimiterEnabled(enabled: Boolean) {
        updateEqConfig { it.copy(limiterEnabled = enabled) }
    }

    fun setEqualizerPreampDb(db: Float) {
        updateEqConfig { it.copy(preampDb = db.coerceIn(SonoraEqEngine.MIN_PREAMP_DB, SonoraEqEngine.MAX_PREAMP_DB)) }
    }

    fun setEqualizerVirtualizer(percent: Int) {
        updateEqConfig { it.copy(virtualizer = percent.coerceIn(0, 100)) }
    }

    fun setEqualizerReverbEnabled(enabled: Boolean) {
        updateEqConfig { cfg ->
            val targetPreset = if (enabled && cfg.reverbPreset == ReverbPreset.OFF) ReverbPreset.ROOM else cfg.reverbPreset
            val targetMix = if (enabled && cfg.reverbMix == 0) targetPreset.defaultMix else cfg.reverbMix
            cfg.copy(reverbEnabled = enabled, reverbPreset = targetPreset, reverbMix = targetMix)
        }
    }

    fun setEqualizerReverbPreset(preset: ReverbPreset) {
        updateEqConfig {
            it.copy(
                reverbPreset = preset,
                reverbEnabled = preset != ReverbPreset.OFF,
                reverbMix = if (preset == ReverbPreset.OFF) 0 else preset.defaultMix,
            )
        }
    }

    fun setEqualizerReverbMix(mix: Int) {
        updateEqConfig {
            val clamped = mix.coerceIn(0, 100)
            it.copy(
                reverbMix = clamped,
                reverbEnabled = clamped > 0 && it.reverbPreset != ReverbPreset.OFF,
            )
        }
    }

    fun setEqualizerBalance(balance: Float) {
        updateEqConfig { it.copy(balance = balance.coerceIn(-1f, 1f)) }
    }

    fun setEqualizerMono(enabled: Boolean) {
        updateEqConfig { it.copy(monoEnabled = enabled) }
    }

    fun applyEqualizerPreset(presetIndex: Int) {
        val preset = SonoraEqEngine.presets.getOrNull(presetIndex) ?: return
        updateEqConfig {
            it.copy(
                enabled = true,
                bandsMb = preset.gainsMb,
                presetIndex = presetIndex,
                bassBoost = preset.bassBoost,
                trebleBoost = preset.trebleBoost,
                toneEnabled = preset.toneEnabled,
                preampDb = preset.preampDb,
            )
        }
    }

    fun applyCustomEqualizerPreset(customIndex: Int) {
        val custom = SonoraEqEngine.getCustomPresets().getOrNull(customIndex) ?: return
        updateEqConfig {
            it.copy(
                enabled = true,
                bandsMb = custom.bandsMb,
                presetIndex = -(100 + customIndex),
                preampDb = custom.preampDb,
                bassBoost = custom.bassBoost,
                trebleBoost = custom.trebleBoost,
                toneEnabled = custom.toneEnabled,
            )
        }
    }

    fun saveCurrentAsCustomPreset(name: String) {
        val clean = name.trim().take(28)
        if (clean.isEmpty()) return
        val cfg = SonoraEqEngine.getConfig()
        val existing = SonoraEqEngine.getCustomPresets().toMutableList()
        val entry = CustomEqPreset(
            name = clean,
            bandsMb = cfg.bandsMb,
            preampDb = cfg.preampDb,
            bassBoost = cfg.bassBoost,
            trebleBoost = cfg.trebleBoost,
            toneEnabled = cfg.toneEnabled,
        )
        val replaceIdx = existing.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
        val finalIdx = if (replaceIdx >= 0) {
            existing[replaceIdx] = entry
            replaceIdx
        } else {
            existing.add(entry)
            existing.lastIndex
        }
        val nextCfg = cfg.copy(presetIndex = -(100 + finalIdx))
        SonoraEqEngine.applyConfig(nextCfg, existing)
        scope.launch {
            preferences.saveCustomEqPresets(existing)
            preferences.saveEqConfig(nextCfg)
        }
    }

    fun deleteCustomPreset(customIndex: Int) {
        val existing = SonoraEqEngine.getCustomPresets().toMutableList()
        if (customIndex !in existing.indices) return
        existing.removeAt(customIndex)
        val cfg = SonoraEqEngine.getConfig()
        val nextCfg = if (cfg.presetIndex == -(100 + customIndex)) cfg.copy(presetIndex = -1) else cfg
        SonoraEqEngine.applyConfig(nextCfg, existing)
        scope.launch {
            preferences.saveCustomEqPresets(existing)
            preferences.saveEqConfig(nextCfg)
        }
    }

    fun resetEqualizer() {
        updateEqConfig {
            it.copy(
                enabled = true,
                bandsMb = List(SonoraEqEngine.centerFrequenciesHz.size) { 0 },
                presetIndex = 0,
                bassBoost = 0,
                trebleBoost = 0,
                toneEnabled = false,
                limiterEnabled = true,
                preampDb = 0f,
                virtualizer = 0,
                reverbEnabled = false,
                reverbPreset = ReverbPreset.OFF,
                reverbMix = 0,
                balance = 0f,
                monoEnabled = false,
            )
        }
    }

    private fun updateEqConfig(transform: (EqualizerConfig) -> EqualizerConfig) {
        val next = transform(SonoraEqEngine.getConfig())
        SonoraEqEngine.applyConfig(next, SonoraEqEngine.getCustomPresets())
        scope.launch { preferences.saveEqConfig(next) }
    }

    fun release() {
        flushListeningTime()
        persistPlaybackSession(force = true)
        tickerJob?.cancel()
        sleepTimerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val artworkProxyUri = Uri.Builder()
            .scheme(ARTWORK_PROXY_SCHEME)
            .authority(ARTWORK_PROXY_AUTHORITY)
            .appendQueryParameter("id", id)
            .appendQueryParameter("trackUri", contentUri)
            .apply {
                if (!albumArtUri.isNullOrBlank()) {
                    appendQueryParameter("albumUri", albumArtUri)
                }
            }
            .build()

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkProxyUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metadata)
            .build()
    }

    companion object {
        const val ARTWORK_PROXY_SCHEME = "sonora-art"
        const val ARTWORK_PROXY_AUTHORITY = "track"
    }
}
