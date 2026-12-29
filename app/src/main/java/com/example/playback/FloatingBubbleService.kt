package com.example.playback

import android.animation.ValueAnimator
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.ImageButton
import android.widget.LinearLayout
import com.example.MainActivity
import com.example.R
import com.example.SonoraApp
import com.example.data.AudioTrack
import com.example.data.BubbleRingColor
import com.example.data.FloatingBubbleConfig
import com.example.data.PlaybackUiState
import com.example.ui.components.TrackArtworkFetcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min

/**
 * Pure circular system-wide floating album-art bubble over other Android apps.
 * Supports real album photo loading, continuous vinyl spin, transparency, size,
 * border color/width, progress ring, vinyl hole, lock position, and free drag anywhere on screen.
 */
class FloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var bubbleView: CircularBubbleView? = null
    private var controlsPill: LinearLayout? = null
    private var playPauseBtn: ImageButton? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var currentConfig = FloatingBubbleConfig()
    private var currentTrackId: String? = null
    private var isPlaying = false
    private var isExpanded = false
    private var isScreenInteractive = true
    private var isGameMode = false
    private var snapAnimator: ValueAnimator? = null
    private var currentAngle = 0f
    private var lastSpinTickMs = 0L

    // Normalized position within safe visible bounds (0f..1f) so portrait <-> landscape never loses the bubble
    private var fractionX = 1.0f
    private var fractionY = 0.45f
    private val mainHandler = Handler(Looper.getMainLooper())

    private val spinRunnable = object : Runnable {
        override fun run() {
            val bubble = bubbleView ?: return
            val speed = currentConfig.spinSpeed
            if (!isPlaying || !isScreenInteractive) {
                bubble.setRhythmEnergy(0f, 0f)
                return
            }
            val now = System.currentTimeMillis()
            val dt = if (lastSpinTickMs > 0L) (now - lastSpinTickMs).coerceIn(16L, 200L) else 40L
            lastSpinTickMs = now
            if (speed > 0.01f) {
                // Degrees per ms: 1 full turn takes (12_000 / speed) ms
                val degPerMs = 360f / (12_000f / speed).coerceIn(2200f, 45_000f)
                currentAngle = (currentAngle + degPerMs * dt) % 360f
                bubble.setSpinAngle(currentAngle)
            }
            // Music-reactive pulsing glow (disabled in Game Mode or when user turns off bubble rhythm)
            if (!isGameMode && currentConfig.rhythmEnabled) {
                val stale = (System.nanoTime() - AudioReactiveEngine.lastUpdateNanos) > 400_000_000L
                if (!stale && !AudioReactiveEngine.isSilent) {
                    val sens = currentConfig.bassSensitivity.coerceIn(0.5f, 2.5f)
                    val weightedLow = ((AudioReactiveEngine.subBassLevel * 0.65f + AudioReactiveEngine.bassLevel * 0.35f) * sens)
                        .coerceIn(0f, 1f)
                    val weightedBeat = (AudioReactiveEngine.beatPulse * sens).coerceIn(0f, 1f)
                    bubble.setRhythmEnergy(weightedLow, weightedBeat)
                } else {
                    bubble.setRhythmEnergy(0f, 0f)
                }
            } else {
                bubble.setRhythmEnergy(0f, 0f)
            }
            // ~15 FPS in Game Mode, ~28 FPS normal for crisp beat response
            val frameDelayMs = if (isGameMode) 66L else 36L
            mainHandler.postDelayed(this, frameDelayMs)
        }
    }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopSpinLoop()
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    startOrUpdateSpin()
                }
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val app: SonoraApp
        get() = application as SonoraApp

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            registerReceiver(screenStateReceiver, filter)
        }
        buildAndAttachOverlay()

        serviceScope.launch {
            app.preferences.userPreferences.collectLatest { prefs ->
                isGameMode = prefs.performanceConfig.gameModeEnabled || prefs.performanceConfig.performanceModeEnabled
                bubbleView?.setGameMode(isGameMode)
                applyBubbleConfig(prefs.bubbleConfig)
            }
        }
        serviceScope.launch {
            app.playbackController.playbackState.collectLatest { state ->
                updatePlaybackState(state)
            }
        }
        serviceScope.launch {
            app.playbackController.playbackPositionMs.collectLatest { posMs ->
                val dur = app.playbackController.playbackState.value.durationMs
                val progress = if (dur > 0L) (posMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
                bubbleView?.setProgress(progress)
            }
        }
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).toInt()

    private fun glowPadPxFor(config: FloatingBubbleConfig): Int =
        if (config.glowEnabled && !isGameMode) dp(GLOW_PADDING_DP) else 0

    private fun totalBubbleViewSizePx(config: FloatingBubbleConfig): Int =
        dp(config.sizeDp.toFloat()) + glowPadPxFor(config) * 2

    private data class SafeBounds(
        val minX: Int,
        val maxX: Int,
        val minY: Int,
        val maxY: Int,
        val usableWidth: Int,
    )

    private fun computeSafeBounds(sizePx: Int): SafeBounds {
        val wm = windowManager
        val pad = dp(8f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val metrics = wm.currentWindowMetrics
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            val bounds = metrics.bounds
            val usableW = (bounds.width() - insets.left - insets.right).coerceAtLeast(sizePx)
            val usableH = (bounds.height() - insets.top - insets.bottom).coerceAtLeast(sizePx)
            val maxX = (usableW - sizePx - pad).coerceAtLeast(pad)
            val maxY = (usableH - sizePx - pad).coerceAtLeast(pad)
            return SafeBounds(
                minX = pad.coerceAtMost(maxX),
                maxX = maxX,
                minY = pad.coerceAtMost(maxY),
                maxY = maxY,
                usableWidth = usableW,
            )
        }
        val dm = resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val topSafe = dp(24f)
        val maxX = (w - sizePx - pad).coerceAtLeast(pad)
        val maxY = (h - sizePx - dp(24f)).coerceAtLeast(topSafe)
        return SafeBounds(
            minX = pad.coerceAtMost(maxX),
            maxX = maxX,
            minY = topSafe.coerceAtMost(maxY),
            maxY = maxY,
            usableWidth = w,
        )
    }

    private fun saveFractionsFromLayout(x: Int, y: Int, sizePx: Int) {
        val safe = computeSafeBounds(sizePx)
        val spanX = (safe.maxX - safe.minX).coerceAtLeast(1)
        val spanY = (safe.maxY - safe.minY).coerceAtLeast(1)
        fractionX = ((x - safe.minX).toFloat() / spanX.toFloat()).coerceIn(0f, 1f)
        fractionY = ((y - safe.minY).toFloat() / spanY.toFloat()).coerceIn(0f, 1f)
    }

    private fun repositionForCurrentBounds() {
        val lp = layoutParams ?: return
        val container = rootContainer ?: return
        val bubble = bubbleView ?: return
        val pill = controlsPill ?: return
        val sizePx = totalBubbleViewSizePx(currentConfig)
        val safe = computeSafeBounds(sizePx)

        // Close expanded pill on rotation so it doesn't clip off-edge in the new aspect ratio
        if (isExpanded) {
            isExpanded = false
            container.removeAllViews()
            pill.visibility = View.GONE
            container.addView(bubble)
            container.addView(pill)
        }

        val targetX = (safe.minX + ((safe.maxX - safe.minX) * fractionX)).toInt().coerceIn(safe.minX, safe.maxX)
        val targetY = (safe.minY + ((safe.maxY - safe.minY) * fractionY)).toInt().coerceIn(safe.minY, safe.maxY)
        lp.x = targetX
        lp.y = targetY
        runCatching { windowManager?.updateViewLayout(container, lp) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        snapAnimator?.cancel()
        repositionForCurrentBounds()
        // Re-apply shortly after rotation completes because some devices update WindowMetrics asynchronously
        mainHandler.postDelayed({ repositionForCurrentBounds() }, 160L)
        mainHandler.postDelayed({ repositionForCurrentBounds() }, 420L)
    }

    private fun buildAndAttachOverlay() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val initialSize = totalBubbleViewSizePx(currentConfig)
        val safe = computeSafeBounds(initialSize)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (safe.minX + ((safe.maxX - safe.minX) * fractionX)).toInt().coerceIn(safe.minX, safe.maxX)
            y = (safe.minY + ((safe.maxY - safe.minY) * fractionY)).toInt().coerceIn(safe.minY, safe.maxY)
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            alpha = currentConfig.opacity
            clipChildren = false
            clipToPadding = false
        }

        val bubble = CircularBubbleView(this).apply {
            layoutParams = LinearLayout.LayoutParams(initialSize, initialSize)
            setGlowPadPx(glowPadPxFor(currentConfig))
            contentDescription = "Burbuja flotante de Music 3000"
        }

        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24f).toFloat()
            setColor(Color.parseColor("#E6141C17"))
            setStroke(dp(1f), Color.parseColor("#3B4740"))
        }

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg
            setPadding(dp(6f), dp(4f), dp(6f), dp(4f))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(6f)
                bottomMargin = dp(6f)
            }
        }

        val prevBtn = makeMiniControl(android.R.drawable.ic_media_previous, "#F1F5F2", "Anterior") {
            app.playbackController.skipPrevious()
        }
        val playPause = makeMiniControl(android.R.drawable.ic_media_pause, "#6FE3A8", "Reproducir o pausar") {
            app.playbackController.togglePlayPause()
        }
        playPauseBtn = playPause
        val nextBtn = makeMiniControl(android.R.drawable.ic_media_next, "#F1F5F2", "Siguiente") {
            app.playbackController.skipNext()
        }
        val openBtn = makeMiniControl(android.R.drawable.ic_menu_view, "#9AA7F0", "Abrir app") {
            openMainApp()
        }
        val closeBtn = makeMiniControl(android.R.drawable.ic_menu_close_clear_cancel, "#A0ACA3", "Cerrar burbuja") {
            stopSelf()
        }

        pill.addView(prevBtn)
        pill.addView(playPause)
        pill.addView(nextBtn)
        pill.addView(openBtn)
        pill.addView(closeBtn)

        attachDragAndTapHandler(bubble)

        container.addView(bubble)
        container.addView(pill)

        rootContainer = container
        bubbleView = bubble
        controlsPill = pill

        runCatching {
            windowManager?.addView(container, params)
        }.onFailure {
            stopSelf()
        }
        startOrUpdateSpin()
    }

    private fun makeMiniControl(
        iconRes: Int,
        tintHex: String,
        desc: String,
        onClick: () -> Unit,
    ): ImageButton {
        return ImageButton(this).apply {
            setImageResource(iconRes)
            setColorFilter(Color.parseColor(tintHex))
            background = null
            contentDescription = desc
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(36f))
            setOnClickListener { onClick() }
        }
    }

    private fun attachDragAndTapHandler(bubble: CircularBubbleView) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var dragged = false

        bubble.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            val container = rootContainer ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    initialX = lp.x
                    initialY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!currentConfig.locked) {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > 8 || abs(dy) > 8) dragged = true
                        if (dragged) {
                            val sizePx = totalBubbleViewSizePx(currentConfig)
                            val safe = computeSafeBounds(sizePx)
                            lp.x = (initialX + dx).coerceIn(safe.minX, safe.maxX)
                            lp.y = (initialY + dy).coerceIn(safe.minY, safe.maxY)
                            saveFractionsFromLayout(lp.x, lp.y, sizePx)
                            runCatching { windowManager?.updateViewLayout(container, lp) }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        toggleExpandedControls()
                    } else if (!currentConfig.locked && currentConfig.snapToEdge) {
                        snapBubbleToNearestEdge()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun snapBubbleToNearestEdge() {
        val lp = layoutParams ?: return
        val container = rootContainer ?: return
        val sizePx = totalBubbleViewSizePx(currentConfig)
        val safe = computeSafeBounds(sizePx)
        val midX = lp.x + sizePx / 2
        val targetX = if (midX < safe.usableWidth / 2) safe.minX else safe.maxX

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(lp.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                lp.x = (anim.animatedValue as Int).coerceIn(safe.minX, safe.maxX)
                saveFractionsFromLayout(lp.x, lp.y, sizePx)
                runCatching { windowManager?.updateViewLayout(container, lp) }
            }
            start()
        }
    }

    private fun toggleExpandedControls() {
        val container = rootContainer ?: return
        val bubble = bubbleView ?: return
        val pill = controlsPill ?: return
        val lp = layoutParams ?: return
        val sizePx = totalBubbleViewSizePx(currentConfig)
        val safe = computeSafeBounds(sizePx)

        isExpanded = !isExpanded
        container.removeAllViews()
        val isOnRightHalf = lp.x > (safe.minX + safe.maxX) / 2
        val bubbleLp = LinearLayout.LayoutParams(sizePx, sizePx).apply {
            gravity = if (isOnRightHalf) Gravity.END else Gravity.START
        }
        val pillLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = if (isOnRightHalf) Gravity.END else Gravity.START
            topMargin = dp(6f)
            bottomMargin = dp(6f)
        }
        container.gravity = if (isOnRightHalf) Gravity.END else Gravity.START

        if (isExpanded) {
            val nearBottom = lp.y > safe.maxY - dp(68f)
            pill.visibility = View.VISIBLE
            if (nearBottom) {
                container.addView(pill, pillLp)
                container.addView(bubble, bubbleLp)
            } else {
                // Anchor controls DIRECTLY BELOW the bubble so the bubble stays put!
                container.addView(bubble, bubbleLp)
                container.addView(pill, pillLp)
            }
        } else {
            pill.visibility = View.GONE
            container.addView(bubble, bubbleLp)
            container.addView(pill, pillLp)
        }
        runCatching { windowManager?.updateViewLayout(container, lp) }
    }

    private fun applyBubbleConfig(config: FloatingBubbleConfig) {
        currentConfig = config
        val container = rootContainer ?: return
        val bubble = bubbleView ?: return
        val lp = layoutParams ?: return

        container.alpha = config.opacity.coerceIn(0.2f, 1.0f)
        val padPx = glowPadPxFor(config)
        val sizePx = totalBubbleViewSizePx(config)
        bubble.setGlowPadPx(padPx)
        if (bubble.layoutParams.width != sizePx || bubble.layoutParams.height != sizePx) {
            bubble.layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            repositionForCurrentBounds()
        }
        bubble.updateConfig(config)
        startOrUpdateSpin()
    }

    private fun updatePlaybackState(state: PlaybackUiState) {
        isPlaying = state.isPlaying
        val dur = state.durationMs
        val pos = app.playbackController.playbackPositionMs.value
        val progress = if (dur > 0L) {
            (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        } else 0f
        bubbleView?.setProgress(progress)

        playPauseBtn?.setImageResource(
            if (state.isPlaying) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play,
        )

        val track = state.currentTrack
        if (track?.id != currentTrackId) {
            currentTrackId = track?.id
            loadAlbumArtAsync(track)
        }
        startOrUpdateSpin()
    }

    private fun loadAlbumArtAsync(track: AudioTrack?) {
        serviceScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                loadTrackBitmap(track)
            }
            bubbleView?.setAlbumBitmap(bitmap)
        }
    }

    private fun loadTrackBitmap(track: AudioTrack?): Bitmap? {
        if (track != null) {
            TrackArtworkFetcher.loadTrackArtworkBitmap(
                context = this,
                contentUri = track.contentUri,
                albumArtUri = track.albumArtUri,
                targetPx = 256,
            )?.let { return it }
        }
        val fallbackRes = if (track != null && abs(track.id.hashCode()) % 2 == 0) {
            R.drawable.img_album_fallback_emerald
        } else {
            R.drawable.img_album_fallback_indigo
        }
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeResource(resources, fallbackRes, opts)
        }.getOrNull()
    }

    private fun stopSpinLoop() {
        mainHandler.removeCallbacks(spinRunnable)
        lastSpinTickMs = 0L
        bubbleView?.setRhythmEnergy(0f, 0f)
    }

    private fun startOrUpdateSpin() {
        stopSpinLoop()
        if (!isPlaying || !isScreenInteractive) {
            return
        }
        lastSpinTickMs = System.currentTimeMillis()
        mainHandler.post(spinRunnable)
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        stopSelf()
    }

    override fun onDestroy() {
        stopSpinLoop()
        runCatching { unregisterReceiver(screenStateReceiver) }
        mainHandler.removeCallbacksAndMessages(null)
        snapAnimator?.cancel()
        serviceScope.cancel()
        rootContainer?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val forceShow = intent?.getBooleanExtra(EXTRA_FORCE_SHOW, false) == true
        if (appInForeground && !forceShow) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val EXTRA_FORCE_SHOW = "extra_force_show"
        private const val GLOW_PADDING_DP = 16f

        @Volatile
        var appInForeground: Boolean = false

        fun canDrawOverlays(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else true
        }

        fun show(context: Context, force: Boolean = false) {
            if (!canDrawOverlays(context)) return
            if (appInForeground && !force) return
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                putExtra(EXTRA_FORCE_SHOW, force)
            }
            runCatching { context.startService(intent) }
        }

        fun hide(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}

private class CircularBubbleView(context: Context) : View(context) {
    private var rawAlbumBitmap: Bitmap? = null
    private var cachedCircleBitmap: Bitmap? = null
    private var cachedArtSizePx: Int = 0
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val drawMatrix = Matrix()
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#18211C")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trackRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#33FFFFFF")
        style = Paint.Style.STROKE
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#101612")
        style = Paint.Style.FILL
    }
    private val holeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#88FFFFFF")
        style = Paint.Style.STROKE
    }
    private val arcRect = RectF()

    private var config = FloatingBubbleConfig()
    private var spinAngle = 0f
    private var progress = 0f
    private var bassEnergy = 0f
    private var beatEnergy = 0f
    private var glowPadPx = 0
    private var gameMode = false
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val radialGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private var cachedGlowColor: Int = 0
    private var cachedGlowRadius: Float = -1f
    private var cachedGlowShader: RadialGradient? = null
    private val glowMatrix = Matrix()

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    private fun dpF(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    )

    fun setAlbumBitmap(bmp: Bitmap?) {
        rawAlbumBitmap = bmp
        cachedCircleBitmap = null
        cachedArtSizePx = 0
        invalidate()
    }

    private fun ensureCircularBitmap(diameterPx: Int): Bitmap? {
        val src = rawAlbumBitmap ?: return null
        if (diameterPx <= 1) return null
        val existing = cachedCircleBitmap
        if (existing != null && cachedArtSizePx == diameterPx && !existing.isRecycled) {
            return existing
        }
        val out = Bitmap.createBitmap(diameterPx, diameterPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val sh = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = diameterPx.toFloat() / min(src.width, src.height).toFloat()
        val dx = (diameterPx - src.width * scale) / 2f
        val dy = (diameterPx - src.height * scale) / 2f
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        sh.setLocalMatrix(m)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = sh }
        val r = diameterPx / 2f
        c.drawCircle(r, r, r, p)
        cachedCircleBitmap = out
        cachedArtSizePx = diameterPx
        return out
    }

    fun updateConfig(cfg: FloatingBubbleConfig) {
        config = cfg
        invalidate()
    }

    fun setSpinAngle(angle: Float) {
        spinAngle = angle
        invalidate()
    }

    fun setProgress(value: Float) {
        if (abs(value - progress) > 0.004f) {
            progress = value.coerceIn(0f, 1f)
            invalidate()
        }
    }

    fun setRhythmEnergy(bass: Float, beat: Float) {
        val nextBass = bass.coerceIn(0f, 1f)
        val nextBeat = beat.coerceIn(0f, 1f)
        if (abs(nextBass - bassEnergy) > 0.02f || abs(nextBeat - beatEnergy) > 0.02f) {
            bassEnergy = nextBass
            beatEnergy = nextBeat
            invalidate()
        }
    }

    fun setGlowPadPx(padPx: Int) {
        if (glowPadPx != padPx) {
            glowPadPx = padPx.coerceAtLeast(0)
            cachedGlowRadius = -1f
            invalidate()
        }
    }

    fun setGameMode(enabled: Boolean) {
        if (gameMode != enabled) {
            gameMode = enabled
            invalidate()
        }
    }

    private fun ensureGlowShader(baseColorInt: Int, radius: Float): RadialGradient {
        val existing = cachedGlowShader
        if (existing != null && cachedGlowColor == baseColorInt && abs(cachedGlowRadius - radius) < 1f) {
            return existing
        }
        val r = Color.red(baseColorInt)
        val g = Color.green(baseColorInt)
        val b = Color.blue(baseColorInt)
        val shader = RadialGradient(
            0f,
            0f,
            radius.coerceAtLeast(1f),
            intArrayOf(
                Color.argb(190, r, g, b),
                Color.argb(110, r, g, b),
                Color.argb(36, r, g, b),
                Color.argb(0, r, g, b),
            ),
            floatArrayOf(0f, 0.48f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        cachedGlowShader = shader
        cachedGlowColor = baseColorInt
        cachedGlowRadius = radius
        return shader
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val borderPx = dpF(config.borderWidthDp)
        val progressPx = if (config.showProgressRing) dpF(2.5f) else 0f
        val outerInset = (borderPx.coerceAtLeast(progressPx) / 2f) + dpF(3f)
        val outerRadius = ((min(width, height) / 2f) - glowPadPx - outerInset).coerceAtLeast(4f)
        if (outerRadius <= 0f) return

        val ringHex = config.ringColor.hex
        val ringColorInt = if (config.ringColor == BubbleRingColor.NONE) Color.TRANSPARENT
        else Color.parseColor(ringHex)
        val baseGlowColor = if (config.ringColor != BubbleRingColor.NONE) ringColorInt else Color.parseColor("#6FE3A8")
        val showGlow = config.glowEnabled && !gameMode
        val intensity = config.glowIntensity.coerceIn(0.2f, 2.0f)

        val pulseScale = 1f + beatEnergy * 0.055f + bassEnergy * 0.025f

        // Layered unclipped radial glow behind the bubble (zero per-frame allocations)
        if (showGlow && glowPadPx > 0) {
            val baseGlowRadius = outerRadius + glowPadPx * 0.92f
            val shader = ensureGlowShader(baseGlowColor, baseGlowRadius)
            val spreadScale = (0.86f + intensity * 0.08f + bassEnergy * 0.14f + beatEnergy * 0.18f)
                .coerceIn(0.75f, 1.32f)
            val maxAllowedScale = (min(width, height) / 2f) / baseGlowRadius.coerceAtLeast(1f)
            val clampedScale = spreadScale.coerceAtMost(maxAllowedScale.coerceAtLeast(0.9f))
            glowMatrix.reset()
            glowMatrix.setScale(clampedScale, clampedScale)
            glowMatrix.postTranslate(cx, cy)
            shader.setLocalMatrix(glowMatrix)
            radialGlowPaint.shader = shader
            val baseAlpha = 0.34f * intensity
            val reactiveAlpha = (bassEnergy * 0.38f + beatEnergy * 0.48f) * intensity
            radialGlowPaint.alpha = ((baseAlpha + reactiveAlpha).coerceIn(0.10f, 0.98f) * 255f).toInt()
            canvas.drawCircle(cx, cy, baseGlowRadius * clampedScale, radialGlowPaint)
        }

        canvas.save()
        canvas.scale(pulseScale, pulseScale, cx, cy)

        val artRadius = (outerRadius - borderPx * 0.65f - dpF(1f)).coerceAtLeast(1f)

        canvas.drawCircle(cx, cy, artRadius, bgPaint)

        // Blit pre-masked circular bitmap with simple GPU-friendly rotation (zero per-frame shader math)
        val artDiameter = (artRadius * 2f).toInt().coerceAtLeast(2)
        val circleBmp = ensureCircularBitmap(artDiameter)
        if (circleBmp != null) {
            val half = circleBmp.width / 2f
            drawMatrix.reset()
            drawMatrix.postTranslate(-half, -half)
            drawMatrix.postRotate(spinAngle)
            drawMatrix.postTranslate(cx, cy)
            canvas.drawBitmap(circleBmp, drawMatrix, imagePaint)
        }

        // Optional vinyl record center hole
        if (config.vinylHole) {
            val holeR = artRadius * 0.24f
            canvas.drawCircle(cx, cy, holeR, holePaint)
            holeRingPaint.strokeWidth = dpF(1.2f)
            canvas.drawCircle(cx, cy, holeR, holeRingPaint)
            canvas.drawCircle(cx, cy, holeR * 0.28f, bgPaint)
        }

        // Border ring
        if (config.borderWidthDp > 0f && config.ringColor != BubbleRingColor.NONE && !config.showProgressRing) {
            borderPaint.color = ringColorInt
            borderPaint.strokeWidth = borderPx
            canvas.drawCircle(cx, cy, outerRadius, borderPaint)
        }

        // Live progress ring around the circular bubble
        if (config.showProgressRing) {
            val strokeW = borderPx.coerceAtLeast(dpF(2f))
            arcRect.set(cx - outerRadius, cy - outerRadius, cx + outerRadius, cy + outerRadius)
            trackRingPaint.strokeWidth = strokeW
            canvas.drawArc(arcRect, -90f, 360f, false, trackRingPaint)

            if (config.ringColor != BubbleRingColor.NONE) {
                progressPaint.color = ringColorInt
                progressPaint.strokeWidth = strokeW
                canvas.drawArc(arcRect, -90f, 360f * progress, false, progressPaint)
            }
        }

        // Outer ring halo (always soft when glow is enabled, surges on bass/beat)
        if (showGlow || beatEnergy > 0.04f || bassEnergy > 0.08f) {
            val baseIdle = if (showGlow) 0.22f * intensity else 0f
            val reactive = (bassEnergy * 0.40f + beatEnergy * 0.50f) * (if (showGlow) intensity else 1f)
            val haloAlpha = ((baseIdle + reactive).coerceIn(0f, 0.92f) * 255f).toInt()
            if (haloAlpha > 4) {
                glowPaint.color = Color.argb(
                    haloAlpha,
                    Color.red(baseGlowColor),
                    Color.green(baseGlowColor),
                    Color.blue(baseGlowColor),
                )
                glowPaint.strokeWidth = dpF(1.6f + (if (showGlow) 1.0f * intensity else 0f) + beatEnergy * 3.2f)
                canvas.drawCircle(cx, cy, outerRadius + dpF(1.3f), glowPaint)
            }
        }
        canvas.restore()
    }
}
