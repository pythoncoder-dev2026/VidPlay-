package com.python.vidplay.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import com.python.vidplay.R
import org.videolan.libvlc.util.VLCVideoLayout

class PopupOverlayController(
    private val context: Context,
    private val onAttachVlcLayout: (VLCVideoLayout) -> Unit,
    private val onDetachVlcLayout: (VLCVideoLayout) -> Unit,
    private val onPlayPause: () -> Unit,
    private val onNext: () -> Unit,
    private val onSeekTo: (Long) -> Unit,
    private val onExpand: () -> Unit,
    private val onClose: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: View? = null
    private var vlcLayout: VLCVideoLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var titleView: TextView? = null
    private var playPauseBtn: ImageButton? = null
    private var nextBtn: ImageButton? = null
    private var seekBar: SeekBar? = null

    private var isSeeking = false
    private var currentDurationMs: Long = 0L

    val isShowing: Boolean get() = rootView != null

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    fun show(state: PlaybackUiState) {
        if (rootView != null) {
            update(state)
            return
        }

        val density = context.resources.displayMetrics.density
        val screenWidth = context.resources.displayMetrics.widthPixels
        val screenHeight = context.resources.displayMetrics.heightPixels
        val minWidth = (180 * density).toInt()
        val minHeight = (120 * density).toInt()
        val initialWidth = (state.popupSizePreset.widthDp * density).toInt()
            .coerceIn(minWidth, (screenWidth - 24).coerceAtLeast(minWidth))
        val initialHeight = (state.popupSizePreset.heightDp * density).toInt()
            .coerceIn(minHeight, (screenHeight / 2).coerceAtLeast(minHeight))

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            initialWidth,
            initialHeight,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenWidth - initialWidth) / 2).coerceAtLeast(16)
            y = (screenHeight / 6).coerceAtLeast(48)
        }

        val view = LayoutInflater.from(context).inflate(R.layout.view_popup_player, null)
        val vlc = view.findViewById<VLCVideoLayout>(R.id.popup_vlc_layout)
        val title = view.findViewById<TextView>(R.id.popup_title)
        val playPause = view.findViewById<ImageButton>(R.id.popup_btn_play_pause)
        val next = view.findViewById<ImageButton>(R.id.popup_btn_next)
        val expand = view.findViewById<ImageButton>(R.id.popup_btn_expand)
        val close = view.findViewById<ImageButton>(R.id.popup_btn_close)
        val seek = view.findViewById<SeekBar>(R.id.popup_seek_bar)
        val resizeHandle = view.findViewById<View>(R.id.popup_resize_handle)

        playPause.setOnClickListener { onPlayPause() }
        next.setOnClickListener { onNext() }
        expand.setOnClickListener { onExpand() }
        close.setOnClickListener { onClose() }

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) = Unit
            override fun onStartTrackingTouch(sb: SeekBar?) {
                isSeeking = true
            }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                isSeeking = false
                val dur = currentDurationMs
                if (dur > 0L && sb != null) {
                    val target = (sb.progress / 1000.0 * dur).toLong()
                    onSeekTo(target)
                }
            }
        })

        // Dragging via root view / video surface
        var startRawX = 0f
        var startRawY = 0f
        var startParamX = 0
        var startParamY = 0
        val dragListener = View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startParamX = params.x
                    startParamY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = (startParamX + (event.rawX - startRawX)).toInt()
                        .coerceIn(0, (screenWidth - params.width).coerceAtLeast(0))
                    params.y = (startParamY + (event.rawY - startRawY)).toInt()
                        .coerceIn(0, (screenHeight - params.height).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(view, params) }
                    true
                }
                else -> false
            }
        }
        view.findViewById<View>(R.id.popup_top_bar).setOnTouchListener(dragListener)
        vlc.setOnTouchListener(dragListener)

        // Resizing via bottom-right handle
        var resizeRawX = 0f
        var resizeRawY = 0f
        var startW = initialWidth
        var startH = initialHeight
        resizeHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resizeRawX = event.rawX
                    resizeRawY = event.rawY
                    startW = params.width
                    startH = params.height
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val newW = (startW + (event.rawX - resizeRawX)).toInt()
                        .coerceIn(minWidth, (screenWidth - 16).coerceAtLeast(minWidth))
                    val newH = (startH + (event.rawY - resizeRawY)).toInt()
                        .coerceIn(minHeight, (screenHeight / 2).coerceAtLeast(minHeight))
                    params.width = newW
                    params.height = newH
                    runCatching { windowManager.updateViewLayout(view, params) }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(view, params)
        rootView = view
        vlcLayout = vlc
        layoutParams = params
        titleView = title
        playPauseBtn = playPause
        nextBtn = next
        seekBar = seek

        onAttachVlcLayout(vlc)
        update(state)
    }

    fun update(state: PlaybackUiState) {
        if (rootView == null) return
        currentDurationMs = state.durationMs
        titleView?.text = state.currentItem?.title ?: "vidPlay"
        playPauseBtn?.setImageResource(
            if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )
        nextBtn?.alpha = if (state.hasNext) 1f else 0.35f
        nextBtn?.isEnabled = state.hasNext
        if (!isSeeking && state.durationMs > 0L) {
            val prog = ((state.currentPositionMs.toDouble() / state.durationMs.toDouble()) * 1000.0)
                .toInt().coerceIn(0, 1000)
            seekBar?.progress = prog
        }
    }

    fun dismiss() {
        val view = rootView ?: return
        val vlc = vlcLayout
        if (vlc != null) {
            onDetachVlcLayout(vlc)
        }
        runCatching { windowManager.removeView(view) }
        rootView = null
        vlcLayout = null
        layoutParams = null
        titleView = null
        playPauseBtn = null
        nextBtn = null
        seekBar = null
    }
}
