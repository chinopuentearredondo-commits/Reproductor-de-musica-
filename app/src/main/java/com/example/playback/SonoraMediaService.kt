package com.example.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.ui.components.TrackArtworkFetcher
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class SonoraMediaService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var primaryPlayer: ExoPlayer? = null
    private var fadeOutPlayer: ExoPlayer? = null
    private var notificationBitmapLoader: SonoraNotificationBitmapLoader? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var crossfadeJob: Job? = null
    private var isCrossfading = false
    private var ignoreOwnTransition = false
    private var lastCrossfadedFromId: String? = null

    private companion object {
        const val CROSSFADE_MS = 2_000L
        const val MIN_TRACK_DURATION_FOR_CROSSFADE_MS = 6_000L
        const val POLL_INTERVAL_MS = 120L
        const val FADE_STEP_MS = 40L
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Tight audio-optimized buffers so ExoPlayer consumes minimal RAM while heavy games run
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 2_000,
                /* maxBufferMs = */ 10_000,
                /* bufferForPlaybackMs = */ 500,
                /* bufferForPlaybackAfterRebufferMs = */ 1_000,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val eqProcessor = SonoraEqualizerAudioProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(eqProcessor))
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // Secondary deck handles only the 2-second fade-out tail with audio focus disabled
        val secondaryLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(1_000, 4_000, 250, 500)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val secondaryPlayer = ExoPlayer.Builder(this)
            .setLoadControl(secondaryLoadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying && isCrossfading) {
                    cancelCrossfade()
                }
                if (isPlaying) {
                    ensureMonitorRunning()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (isCrossfading && !ignoreOwnTransition && reason == Player.DISCONTINUITY_REASON_SEEK) {
                    cancelCrossfade()
                }
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (!ignoreOwnTransition) {
                    if (isCrossfading) cancelCrossfade()
                    lastCrossfadedFromId = null
                }
            }
        })

        primaryPlayer = player
        fadeOutPlayer = secondaryPlayer

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val bitmapLoader = SonoraNotificationBitmapLoader(this)
        notificationBitmapLoader = bitmapLoader

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setBitmapLoader(bitmapLoader)
            .build()
        ensureMonitorRunning()
    }

    private fun ensureMonitorRunning() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive) {
                val player = primaryPlayer ?: break
                if (player.isPlaying && !isCrossfading &&
                    player.repeatMode != Player.REPEAT_MODE_ONE &&
                    player.hasNextMediaItem()
                ) {
                    val duration = player.duration
                    val pos = player.currentPosition
                    val currentItem = player.currentMediaItem
                    if (duration > MIN_TRACK_DURATION_FOR_CROSSFADE_MS &&
                        currentItem != null &&
                        currentItem.mediaId != lastCrossfadedFromId
                    ) {
                        val remaining = duration - pos
                        if (remaining in 180L..CROSSFADE_MS) {
                            startTwoSecondCrossfade(
                                player = player,
                                outgoingItem = currentItem,
                                outgoingPosMs = pos,
                                fadeDurationMs = remaining.coerceIn(600L, CROSSFADE_MS),
                            )
                        }
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun startTwoSecondCrossfade(
        player: ExoPlayer,
        outgoingItem: androidx.media3.common.MediaItem,
        outgoingPosMs: Long,
        fadeDurationMs: Long,
    ) {
        val outDeck = fadeOutPlayer ?: return
        isCrossfading = true
        lastCrossfadedFromId = outgoingItem.mediaId

        crossfadeJob?.cancel()
        crossfadeJob = serviceScope.launch {
            try {
                // Start the outgoing track tail on the secondary deck first to avoid audible gap
                outDeck.stop()
                outDeck.clearMediaItems()
                outDeck.volume = 1f
                outDeck.setMediaItem(outgoingItem, outgoingPosMs)
                outDeck.prepare()
                outDeck.play()

                var waitedMs = 0L
                while (!outDeck.isPlaying && waitedMs < 240L && isActive) {
                    delay(15L)
                    waitedMs += 15L
                }

                if (!isActive || !player.isPlaying || !player.hasNextMediaItem()) {
                    cancelCrossfade()
                    return@launch
                }

                // Switch primary MediaSession player to Track 2 at volume 0 and blend with equal-power curve
                ignoreOwnTransition = true
                player.volume = 0f
                player.seekToNextMediaItem()
                player.play()
                ignoreOwnTransition = false

                val steps = (fadeDurationMs / FADE_STEP_MS).toInt().coerceAtLeast(10)
                val stepDelay = fadeDurationMs / steps
                for (step in 1..steps) {
                    if (!isActive || !isCrossfading) break
                    val t = (step.toDouble() / steps.toDouble()).coerceIn(0.0, 1.0)
                    val outVol = cos(t * Math.PI / 2.0).toFloat().coerceIn(0f, 1f)
                    val inVol = sin(t * Math.PI / 2.0).toFloat().coerceIn(0f, 1f)
                    outDeck.volume = outVol
                    player.volume = inVol
                    delay(stepDelay)
                }
            } finally {
                ignoreOwnTransition = false
                outDeck.stop()
                outDeck.clearMediaItems()
                outDeck.volume = 1f
                player.volume = 1f
                isCrossfading = false
            }
        }
    }

    private fun cancelCrossfade() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        ignoreOwnTransition = false
        fadeOutPlayer?.let {
            it.stop()
            it.clearMediaItems()
            it.volume = 1f
        }
        primaryPlayer?.volume = 1f
        isCrossfading = false
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        cancelCrossfade()
        monitorJob?.cancel()
        serviceScope.cancel()
        notificationBitmapLoader?.release()
        notificationBitmapLoader = null
        fadeOutPlayer?.release()
        fadeOutPlayer = null
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        primaryPlayer = null
        super.onDestroy()
    }
}

/**
 * Custom Media3 BitmapLoader that intercepts `sonora-art://track` URIs and extracts
 * each track's OWN embedded artwork first (via TrackArtworkFetcher) so notifications,
 * lock screen, and Bluetooth controls always match the cover shown inside the app.
 */
@OptIn(UnstableApi::class)
private class SonoraNotificationBitmapLoader(
    context: Context,
) : BitmapLoader {

    private val appContext = context.applicationContext
    private val executor = MoreExecutors.listeningDecorator(Executors.newFixedThreadPool(2))
    private val delegate = DataSourceBitmapLoader(appContext)
    private val memoryCache = LruCache<String, Bitmap>(16)

    override fun supportsMimeType(mimeType: String): Boolean {
        return delegate.supportsMimeType(mimeType)
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return delegate.decodeBitmap(data)
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        if (uri.scheme == PlaybackController.ARTWORK_PROXY_SCHEME) {
            val trackId = uri.getQueryParameter("id").orEmpty()
            val trackUri = uri.getQueryParameter("trackUri").orEmpty()
            val albumUri = uri.getQueryParameter("albumUri")
            val cacheKey = "$trackId|$trackUri"
            val cached = synchronized(memoryCache) {
                memoryCache.get(cacheKey)?.takeIf { !it.isRecycled }
            }
            if (cached != null) {
                return Futures.immediateFuture(cached)
            }
            return executor.submit<Bitmap> {
                val loaded = if (trackUri.isNotBlank()) {
                    TrackArtworkFetcher.loadTrackArtworkBitmap(
                        context = appContext,
                        contentUri = trackUri,
                        albumArtUri = albumUri,
                        targetPx = 512,
                        trackId = trackId.ifBlank { null },
                    )
                } else {
                    null
                }
                val finalBitmap = loaded ?: loadFallbackBitmap(trackId)
                    ?: throw IllegalStateException("No artwork available for $trackId")
                synchronized(memoryCache) {
                    memoryCache.put(cacheKey, finalBitmap)
                }
                finalBitmap
            }
        }
        return delegate.loadBitmap(uri)
    }

    private fun loadFallbackBitmap(trackId: String): Bitmap? {
        val fallbackRes = if (abs(trackId.hashCode()) % 2 == 0) {
            R.drawable.img_album_fallback_emerald
        } else {
            R.drawable.img_album_fallback_indigo
        }
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeResource(appContext.resources, fallbackRes, opts)
        }.getOrNull()
    }

    fun release() {
        runCatching { executor.shutdownNow() }
        synchronized(memoryCache) {
            memoryCache.evictAll()
        }
    }
}
