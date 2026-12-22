package com.example.playback

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.R
import com.example.SonoraApp
import com.example.data.PlaybackUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * System-wide floating music bubble using WindowManager + TYPE_APPLICATION_OVERLAY.
 * Floats above other Android apps when the user leaves Sonora while playing music,
 * offering draggable positioning and quick Play/Pause, Next, Open App, and Dismiss controls.
 */
class FloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var expandedPanel: LinearLayout? = null
    private var titleText: TextView? = null
    private var subtitleText: TextView? = null
    private var playPauseBtn: ImageButton? = null
    private var collapsedIcon: ImageView? = null

    private var isExpanded = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val playbackController: PlaybackController
        get() = (application as SonoraApp).playbackController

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
            playbackController.playbackState.collectLatest { state ->
                updateUi(state)
            }
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    private fun buildAndAttachOverlay() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(220)
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        // Circular glowing bubble button
        val bubbleBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            colors = intArrayOf(Color.parseColor("#243A2C"), Color.parseColor("#111714"))
            setStroke(dp(2), Color.parseColor("#6FE3A8"))
        }

        val bubbleView = ImageView(this).apply {
            setImageResource(R.drawable.ic_sonora_launcher)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = bubbleBg
            setPadding(dp(6), dp(6), dp(6), dp(6))
            clipToOutline = true
            contentDescription = "Burbuja de Music 3000"
            layoutParams = LinearLayout.LayoutParams(dp(58), dp(58))
        }
        collapsedIcon = bubbleView

        // Expandable pill panel with basic playback controls (play/pause, next, open, close)
        val panelBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(26).toFloat()
            setColor(Color.parseColor("#E817201B"))
            setStroke(dp(1), Color.parseColor("#3E4A42"))
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = panelBg
            setPadding(dp(12), dp(6), dp(8), dp(6))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(58),
            ).apply {
                marginStart = dp(6)
            }
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(dp(126), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { openMainApp() }
        }

        val title = TextView(this).apply {
            text = "Music 3000"
            setTextColor(Color.parseColor("#F1F5F2"))
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val subtitle = TextView(this).apply {
            text = "Reproduciendo"
            setTextColor(Color.parseColor("#A0ACA3"))
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(title)
        textCol.addView(subtitle)
        titleText = title
        subtitleText = subtitle

        val playPause = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_media_pause)
            setColorFilter(Color.parseColor("#6FE3A8"))
            background = null
            contentDescription = getString(R.string.cd_play_pause)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setOnClickListener { playbackController.togglePlayPause() }
        }
        playPauseBtn = playPause

        val nextBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_media_next)
            setColorFilter(Color.parseColor("#F1F5F2"))
            background = null
            contentDescription = getString(R.string.cd_next_track)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setOnClickListener { playbackController.skipNext() }
        }

        val closeBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.parseColor("#A0ACA3"))
            background = null
            contentDescription = "Cerrar burbuja"
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { stopSelf() }
        }

        panel.addView(textCol)
        panel.addView(playPause)
        panel.addView(nextBtn)
        panel.addView(closeBtn)
        expandedPanel = panel

        // Handle smooth drag vs tap toggle on bubble
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        bubbleView.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) isDragging = true
                    if (isDragging) {
                        lp.x = (initialX + dx).coerceAtLeast(0)
                        lp.y = (initialY + dy).coerceAtLeast(dp(40))
                        runCatching { windowManager?.updateViewLayout(container, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        toggleExpanded()
                    }
                    true
                }
                else -> false
            }
        }

        container.addView(bubbleView)
        container.addView(panel)

        rootView = container
        runCatching {
            windowManager?.addView(container, params)
        }.onFailure {
            stopSelf()
        }
    }

    private fun toggleExpanded() {
        isExpanded = !isExpanded
        expandedPanel?.visibility = if (isExpanded) View.VISIBLE else View.GONE
        val lp = layoutParams ?: return
        rootView?.let { v ->
            runCatching { windowManager?.updateViewLayout(v, lp) }
        }
    }

    private fun updateUi(state: PlaybackUiState) {
        val track = state.currentTrack
        titleText?.text = track?.title ?: "Music 3000"
        subtitleText?.text = track?.let { "${it.artist} • ${it.format.uppercase()}" } ?: "Sin pista activa"
        playPauseBtn?.setImageResource(
            if (state.isPlaying) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play,
        )
        val borderColor = if (state.isPlaying) "#6FE3A8" else "#7786E0"
        (collapsedIcon?.background as? GradientDrawable)?.setStroke(dp(2), Color.parseColor(borderColor))
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        rootView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootView = null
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
