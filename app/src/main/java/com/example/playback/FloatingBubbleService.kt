package com.example.playback

import android.animation.ValueAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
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
    private var spinAnimator: ValueAnimator? = null
    private var snapAnimator: ValueAnimator? = null
    private var currentAngle = 0f

    // Normalized position within safe visible bounds (0f..1f) so portrait <-> landscape never loses the bubble
    private var fractionX = 1.0f
    private var fractionY = 0.45f
    private val mainHandler = Handler(Looper.getMainLooper())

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
        buildAndAttachOverlay()

        serviceScope.launch {
            app.preferences.userPreferences.collectLatest { prefs ->
                applyBubbleConfig(prefs.bubbleConfig)
            }
        }
        serviceScope.launch {
            app.playbackController.playbackState.collectLatest { state ->
                updatePlaybackState(state)
            }
        }
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).toInt()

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
        val sizePx = dp(currentConfig.sizeDp.toFloat())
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

        val initialSize = dp(currentConfig.sizeDp.toFloat())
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
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            alpha = currentConfig.opacity
        }

        val bubble = CircularBubbleView(this).apply {
            layoutParams = LinearLayout.LayoutParams(initialSize, initialSize)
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
                marginStart = dp(6f)
                marginEnd = dp(6f)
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
                            val sizePx = dp(currentConfig.sizeDp.toFloat())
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
        val sizePx = dp(currentConfig.sizeDp.toFloat())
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
        val sizePx = dp(currentConfig.sizeDp.toFloat())
        val safe = computeSafeBounds(sizePx)

        isExpanded = !isExpanded
        container.removeAllViews()
        if (isExpanded) {
            val isOnRightHalf = lp.x > (safe.minX + safe.maxX) / 2
            pill.visibility = View.VISIBLE
            if (isOnRightHalf) {
                container.addView(pill)
                container.addView(bubble)
            } else {
                container.addView(bubble)
                container.addView(pill)
            }
        } else {
            pill.visibility = View.GONE
            container.addView(bubble)
            container.addView(pill)
        }
        runCatching { windowManager?.updateViewLayout(container, lp) }
    }

    private fun applyBubbleConfig(config: FloatingBubbleConfig) {
        currentConfig = config
        val container = rootContainer ?: return
        val bubble = bubbleView ?: return
        val lp = layoutParams ?: return

        container.alpha = config.opacity.coerceIn(0.2f, 1.0f)
        val sizePx = dp(config.sizeDp.toFloat())
        if (bubble.layoutParams.width != sizePx || bubble.layoutParams.height != sizePx) {
            bubble.layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            repositionForCurrentBounds()
        }
        bubble.updateConfig(config)
        startOrUpdateSpin()
    }

    private fun updatePlaybackState(state: PlaybackUiState) {
        isPlaying = state.isPlaying
        val progress = if (state.durationMs > 0L) {
            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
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
        if (track?.albumArtUri != null) {
            runCatching {
                contentResolver.openInputStream(Uri.parse(track.albumArtUri))?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeStream(stream, null, opts)?.let { return it }
                }
            }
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

    private fun startOrUpdateSpin() {
        val bubble = bubbleView ?: return
        val speed = currentConfig.spinSpeed
        spinAnimator?.cancel()
        if (!isPlaying || speed <= 0.01f) {
            return
        }
        val durationMs = (12_000f / speed).toLong().coerceIn(2200L, 45_000L)
        spinAnimator = ValueAnimator.ofFloat(currentAngle, currentAngle + 360f).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { anim ->
                currentAngle = (anim.animatedValue as Float) % 360f
                bubble.setSpinAngle(currentAngle)
            }
            start()
        }
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        stopSelf()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        spinAnimator?.cancel()
        snapAnimator?.cancel()
        serviceScope.cancel()
        rootContainer?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        super.onDestroy()
    }

    companion object {
        fun canDrawOverlays(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else true
        }

        fun show(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingBubbleService::class.java)
            runCatching { context.startService(intent) }
        }

        fun hide(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}

private class CircularBubbleView(context: Context) : View(context) {
    private var albumBitmap: Bitmap? = null
    private var shader: BitmapShader? = null
    private val shaderMatrix = Matrix()

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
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

    private fun dpF(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    )

    fun setAlbumBitmap(bmp: Bitmap?) {
        albumBitmap = bmp
        shader = bmp?.let { BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        imagePaint.shader = shader
        invalidate()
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
        progress = value.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val borderPx = dpF(config.borderWidthDp)
        val progressPx = if (config.showProgressRing) dpF(2.5f) else 0f
        val outerInset = (borderPx.coerceAtLeast(progressPx) / 2f) + dpF(2f)
        val outerRadius = (min(width, height) / 2f) - outerInset
        if (outerRadius <= 0f) return

        val artRadius = (outerRadius - borderPx * 0.65f - dpF(1f)).coerceAtLeast(1f)

        // Base dark circle behind album photo
        canvas.drawCircle(cx, cy, artRadius, bgPaint)

        // Rotating real circular album photo
        val bmp = albumBitmap
        val sh = shader
        if (bmp != null && sh != null) {
            val scale = (artRadius * 2f) / min(bmp.width, bmp.height).toFloat()
            val dx = cx - (bmp.width * scale) / 2f
            val dy = cy - (bmp.height * scale) / 2f
            shaderMatrix.reset()
            shaderMatrix.setScale(scale, scale)
            shaderMatrix.postTranslate(dx, dy)
            sh.setLocalMatrix(shaderMatrix)

            canvas.save()
            canvas.rotate(spinAngle, cx, cy)
            canvas.drawCircle(cx, cy, artRadius, imagePaint)
            canvas.restore()
        }

        // Optional vinyl record center hole
        if (config.vinylHole) {
            val holeR = artRadius * 0.24f
            canvas.drawCircle(cx, cy, holeR, holePaint)
            holeRingPaint.strokeWidth = dpF(1.2f)
            canvas.drawCircle(cx, cy, holeR, holeRingPaint)
            canvas.drawCircle(cx, cy, holeR * 0.28f, bgPaint)
        }

        val ringHex = config.ringColor.hex
        val ringColorInt = if (config.ringColor == BubbleRingColor.NONE) Color.TRANSPARENT
        else Color.parseColor(ringHex)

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
    }
}
