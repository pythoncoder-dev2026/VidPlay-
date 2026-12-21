package com.python.vidplay.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.python.vidplay.data.local.PlaylistWithCount
import com.python.vidplay.data.model.AspectRatioMode
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.data.model.OrientationMode
import com.python.vidplay.data.model.SleepTimerMode
import com.python.vidplay.player.PlaybackService
import com.python.vidplay.player.PlaybackUiState
import com.python.vidplay.ui.library.MediaThumbnail
import com.python.vidplay.ui.media.AddToPlaylistSheet
import com.python.vidplay.ui.theme.AppIcons
import com.python.vidplay.ui.theme.tvFocusHighlight
import com.python.vidplay.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class DragMode {
    NONE,
    HORIZONTAL_SEEK,
    LEFT_BRIGHTNESS,
    RIGHT_VOLUME
}

@Composable
fun PlayerScreen(
    playbackState: PlaybackUiState,
    serviceInstance: PlaybackService?,
    isInPictureInPicture: Boolean,
    supportsPip: Boolean,
    nightModeEnabled: Boolean,
    nightModeWarmth: Float,
    favoriteKeys: Set<String>,
    playlists: List<PlaylistWithCount>,
    swipeGesturesEnabled: Boolean = true,
    swipeSensitivity: Float = 1.0f,
    doubleTapSkipSeconds: Int = 10,
    keepScreenOnEnabled: Boolean = true,
    orientationMode: OrientationMode = OrientationMode.AUTO,
    popupPlayerEnabled: Boolean = true,
    volumeBoostLimitPercent: Int = 200,
    flagSecurePrivateEnabled: Boolean = true,
    onSetNightMode: (Boolean, Float) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onAddToPlaylist: (Long, String, MediaItem) -> Unit,
    onCreatePlaylistWithItem: (String, MediaItem) -> Unit,
    onNavigateBack: () -> Unit,
    onEnterBackgroundPlay: () -> Unit,
    onEnterPip: () -> Unit,
    onEnterPopupPlayer: () -> Unit,
    onPickExternalSubtitle: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val rootFocusRequester = remember { FocusRequester() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val bgColor = MaterialTheme.colorScheme.background
    val skipMs = (doubleTapSkipSeconds.coerceIn(5, 60)) * 1000L

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }

    var showSubtitlesSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }

    // Pinch-to-zoom & pan state
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(playbackState.currentItem?.uriString) {
        zoomScale = 1f
        panOffset = Offset.Zero
    }

    // Gesture feedback HUD states
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudSubLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudProgress by remember { mutableFloatStateOf(-1f) }
    var gestureHudIcon by remember { mutableStateOf<ImageVector?>(null) }
    var doubleTapIndicator by remember { mutableStateOf<String?>(null) }
    var doubleTapAlignStart by remember { mutableStateOf(true) }

    // Slider scrubbing state
    var isSliderScrubbing by remember { mutableStateOf(false) }
    var sliderScrubMs by remember { mutableLongStateOf(0L) }

    // Apply orientation preference
    LaunchedEffect(activity, orientationMode) {
        activity?.requestedOrientation = when (orientationMode) {
            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    // Keep screen on during normal video playback if enabled in Settings
    DisposableEffect(view, activity, playbackState.audioOnlyMode, keepScreenOnEnabled) {
        view.keepScreenOn = keepScreenOnEnabled && !playbackState.audioOnlyMode
        onDispose {
            view.keepScreenOn = false
            activity?.let { act ->
                val controller = WindowCompat.getInsetsController(act.window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Enforce FLAG_SECURE when playing files from the Private Folder (when enabled)
    val shouldSecure = flagSecurePrivateEnabled && playbackState.currentItem?.isPrivate == true
    DisposableEffect(activity, shouldSecure) {
        if (shouldSecure) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (shouldSecure) {
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    LaunchedEffect(controlsVisible, isInPictureInPicture) {
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (!controlsVisible || isInPictureInPicture) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Auto-hide controls while playing
    val anySheetOpen = showSubtitlesSheet || showAudioSheet || showSpeedSheet ||
        showEqualizerSheet || showSleepTimerSheet || showMoreSheet || showAddToPlaylistSheet
    LaunchedEffect(controlsVisible, playbackState.isPlaying, isLocked, anySheetOpen, isSliderScrubbing) {
        if (controlsVisible && playbackState.isPlaying && !anySheetOpen && !isSliderScrubbing) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(doubleTapIndicator) {
        if (doubleTapIndicator != null) {
            delay(650L)
            doubleTapIndicator = null
        }
    }

    LaunchedEffect(Unit) {
        runCatching { rootFocusRequester.requestFocus() }
    }

    BackHandler(enabled = !isInPictureInPicture) {
        if (isLocked) {
            controlsVisible = true
        } else {
            onNavigateBack()
        }
    }

    var vlcLayoutRef by remember { mutableStateOf<VLCVideoLayout?>(null) }

    DisposableEffect(vlcLayoutRef, serviceInstance) {
        val layout = vlcLayoutRef
        val svc = serviceInstance
        if (layout != null && svc != null) {
            svc.attachVideoView(layout)
        }
        onDispose {
            if (layout != null) {
                svc?.detachVideoView(layout)
            }
        }
    }

    val currentPlaybackState by rememberUpdatedState(playbackState)
    val currentService by rememberUpdatedState(serviceInstance)
    val currentLocked by rememberUpdatedState(isLocked)
    val currentIsPip by rememberUpdatedState(isInPictureInPicture)
    val currentSwipeEnabled by rememberUpdatedState(swipeGesturesEnabled)
    val currentSwipeSensitivity by rememberUpdatedState(swipeSensitivity)
    val currentSkipMs by rememberUpdatedState(skipMs)

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    val triggerScreenshot: () -> Unit = {
        val svc = serviceInstance
        if (svc == null) {
            coroutineScope.launch { snackbarHostState.showSnackbar("Player service not ready.") }
        } else {
            svc.captureScreenshot { _, msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || currentIsPip) return@onPreviewKeyEvent false
                val svc = currentService
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_SPACE -> {
                        if (!currentLocked) {
                            svc?.togglePlayPause()
                            controlsVisible = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        svc?.resume()
                        controlsVisible = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        svc?.pause()
                        controlsVisible = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        if (!currentLocked) {
                            svc?.seekBy(-currentSkipMs)
                            doubleTapAlignStart = true
                            doubleTapIndicator = "-${currentSkipMs / 1000L}s"
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (!currentLocked) {
                            svc?.seekBy(currentSkipMs)
                            doubleTapAlignStart = false
                            doubleTapIndicator = "+${currentSkipMs / 1000L}s"
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        if (!currentLocked) {
                            svc?.playNext()
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        if (!currentLocked) {
                            svc?.playPrevious()
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!controlsVisible && !currentLocked) {
                            svc?.seekBy(-currentSkipMs)
                            doubleTapAlignStart = true
                            doubleTapIndicator = "-${currentSkipMs / 1000L}s"
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!controlsVisible && !currentLocked) {
                            svc?.seekBy(currentSkipMs)
                            doubleTapAlignStart = false
                            doubleTapIndicator = "+${currentSkipMs / 1000L}s"
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_MENU -> {
                        if (!currentLocked) {
                            showMoreSheet = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        val boxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Native libVLC Video Surface with pinch-to-zoom & pan transform
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    vlcLayoutRef = layout
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                }
        )

        // Audio Track OR Audio-Only Mode Surface
        if (playbackState.currentItem?.isAudio == true || playbackState.audioOnlyMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(surfaceVariantColor, bgColor)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 8.dp,
                        border = BorderStroke(1.5.dp, primaryColor.copy(alpha = 0.4f)),
                        modifier = Modifier.size(if (isInPictureInPicture) 80.dp else 190.dp)
                    ) {
                        playbackState.currentItem?.let { item ->
                            MediaThumbnail(item = item, modifier = Modifier.fillMaxSize())
                        }
                    }
                    if (!isInPictureInPicture) {
                        Text(
                            text = playbackState.currentItem?.title ?: "",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        playbackState.currentItem?.artist?.let { artist ->
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.bodyLarge,
                                color = primaryColor
                            )
                        }
                        if (playbackState.audioOnlyMode) {
                            Surface(
                                shape = CircleShape,
                                color = primaryColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "Audio-only mode • Screen can turn off",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primaryColor,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Night Mode Warm Blue-Light Filter Overlay (non-blocking touch pass-through)
        if (nightModeEnabled && !isInPictureInPicture) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF8C24).copy(alpha = (nightModeWarmth * 0.42f).coerceIn(0.05f, 0.44f)))
            )
        }

        // Gesture capture layer (disabled in PiP)
        if (!isInPictureInPicture) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (currentLocked || currentIsPip) return@detectTapGestures
                                val svc = currentService ?: return@detectTapGestures
                                val xFraction = offset.x / boxWidthPx
                                val secs = currentSkipMs / 1000L
                                when {
                                    xFraction < 0.35f -> {
                                        svc.seekBy(-currentSkipMs)
                                        doubleTapAlignStart = true
                                        doubleTapIndicator = "-${secs}s"
                                    }
                                    xFraction > 0.65f -> {
                                        svc.seekBy(currentSkipMs)
                                        doubleTapAlignStart = false
                                        doubleTapIndicator = "+${secs}s"
                                    }
                                    else -> {
                                        svc.togglePlayPause()
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(boxWidthPx, boxHeightPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (currentLocked || currentIsPip) return@awaitEachGesture

                            var dragMode = DragMode.NONE
                            var isPinchGesture = false
                            var totalDx = 0f
                            var totalDy = 0f
                            val touchSlop = viewConfiguration.touchSlop

                            val startPosMs = currentPlaybackState.currentPositionMs
                            val durMs = currentPlaybackState.durationMs
                            var targetSeekMs = startPosMs

                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            var accumVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()

                            var currentBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
                            if (currentBrightness < 0f) currentBrightness = 0.5f

                            while (true) {
                                val event = awaitPointerEvent()
                                val activeCount = event.changes.count { it.pressed }

                                if (activeCount == 0) {
                                    if (!isPinchGesture && dragMode == DragMode.HORIZONTAL_SEEK) {
                                        currentService?.seekTo(targetSeekMs)
                                    }
                                    gestureHudLabel = null
                                    gestureHudSubLabel = null
                                    gestureHudProgress = -1f
                                    gestureHudIcon = null
                                    break
                                }

                                if (activeCount >= 2 || isPinchGesture) {
                                    if (activeCount >= 2) {
                                        isPinchGesture = true
                                        dragMode = DragMode.NONE

                                        val zoomFactor = event.calculateZoom()
                                        val panDelta = event.calculatePan()
                                        val nextZoom = (zoomScale * zoomFactor).coerceIn(1f, 4f)
                                        zoomScale = nextZoom

                                        if (nextZoom <= 1.01f) {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        } else {
                                            val maxX = ((boxWidthPx * (nextZoom - 1f)) / 2f).coerceAtLeast(0f)
                                            val maxY = ((boxHeightPx * (nextZoom - 1f)) / 2f).coerceAtLeast(0f)
                                            panOffset = Offset(
                                                x = (panOffset.x + panDelta.x).coerceIn(-maxX, maxX),
                                                y = (panOffset.y + panDelta.y).coerceIn(-maxY, maxY)
                                            )
                                        }

                                        gestureHudIcon = null
                                        gestureHudLabel = String.format(Locale.US, "%.1fx", zoomScale)
                                        gestureHudSubLabel = "Pinch Zoom & Pan"
                                        gestureHudProgress = -1f

                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                    continue
                                }

                                if (!currentSwipeEnabled) continue

                                val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                val sens = currentSwipeSensitivity.coerceIn(0.4f, 2.0f)

                                if (dragMode == DragMode.NONE) {
                                    if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                        dragMode = if (abs(totalDx) > abs(totalDy)) {
                                            DragMode.HORIZONTAL_SEEK
                                        } else if (down.position.x < boxWidthPx * 0.5f) {
                                            DragMode.LEFT_BRIGHTNESS
                                        } else {
                                            DragMode.RIGHT_VOLUME
                                        }
                                    }
                                }

                                when (dragMode) {
                                    DragMode.HORIZONTAL_SEEK -> {
                                        change.consume()
                                        val spanMs = if (durMs > 0L) minOf(durMs, 120_000L) else 90_000L
                                        val deltaMs = ((totalDx / boxWidthPx) * spanMs * sens).toLong()
                                        targetSeekMs = if (durMs > 0L) {
                                            (startPosMs + deltaMs).coerceIn(0L, durMs)
                                        } else {
                                            (startPosMs + deltaMs).coerceAtLeast(0L)
                                        }
                                        gestureHudIcon = null
                                        gestureHudLabel = FormatUtils.formatDuration(targetSeekMs)
                                        gestureHudSubLabel = FormatUtils.formatDelta(targetSeekMs - startPosMs)
                                        gestureHudProgress = -1f
                                    }
                                    DragMode.LEFT_BRIGHTNESS -> {
                                        change.consume()
                                        val deltaBright = (-delta.y / (boxHeightPx * 0.65f)) * sens
                                        currentBrightness = (currentBrightness + deltaBright).coerceIn(0.01f, 1.0f)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = currentBrightness
                                            win.attributes = lp
                                        }
                                        val pct = (currentBrightness * 100f).roundToInt()
                                        gestureHudIcon = AppIcons.BrightnessHigh
                                        gestureHudLabel = "$pct%"
                                        gestureHudSubLabel = "Brightness"
                                        gestureHudProgress = currentBrightness
                                    }
                                    DragMode.RIGHT_VOLUME -> {
                                        change.consume()
                                        val deltaVol = (-delta.y / (boxHeightPx * 0.65f)) * maxVol * sens
                                        accumVolume = (accumVolume + deltaVol).coerceIn(0f, maxVol.toFloat())
                                        val newVol = accumVolume.roundToInt().coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                        val pct = if (maxVol > 0) ((newVol.toFloat() / maxVol) * 100f).roundToInt() else 0
                                        gestureHudIcon = AppIcons.VolumeUp
                                        gestureHudLabel = "$pct%"
                                        gestureHudSubLabel = "Volume"
                                        gestureHudProgress = if (maxVol > 0) newVol.toFloat() / maxVol else 0f
                                    }
                                    DragMode.NONE -> Unit
                                }
                            }
                        }
                    }
            )
        }

        // Restore Video quick button when Audio-Only mode is active
        if (!isInPictureInPicture && playbackState.audioOnlyMode) {
            Surface(
                shape = CircleShape,
                color = primaryColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 118.dp)
                    .clip(CircleShape)
                    .tvFocusHighlight(CircleShape)
                    .clickable { serviceInstance?.setAudioOnlyMode(false) }
                    .testTag("restore_video_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(AppIcons.Visibility, contentDescription = null, tint = onPrimaryColor)
                    Text("Restore Video", style = MaterialTheme.typography.labelLarge, color = onPrimaryColor)
                }
            }
        }

        // Double tap skip indicator
        doubleTapIndicator?.let { label ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 44.dp),
                contentAlignment = if (doubleTapAlignStart) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (doubleTapAlignStart) AppIcons.Replay10 else AppIcons.Forward10,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(text = label, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }

        // Gesture drag HUD
        gestureHudLabel?.let { mainText ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                            .width(160.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        gestureHudIcon?.let { icon ->
                            Icon(imageVector = icon, contentDescription = null, tint = primaryColor, modifier = Modifier.size(28.dp))
                        }
                        Text(text = mainText, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        gestureHudSubLabel?.let { sub ->
                            Text(text = sub, style = MaterialTheme.typography.labelMedium, color = primaryColor)
                        }
                        if (gestureHudProgress >= 0f) {
                            LinearProgressIndicator(
                                progress = { gestureHudProgress.coerceIn(0f, 1f) },
                                color = primaryColor,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }
        }

        // Reset Zoom floating pill when zoomed in
        if (!isInPictureInPicture && !isLocked && zoomScale > 1.03f && controlsVisible) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 64.dp, end = 16.dp)
                    .sizeIn(minHeight = 48.dp)
                    .clip(CircleShape)
                    .tvFocusHighlight(CircleShape)
                    .clickable {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    }
                    .testTag("reset_zoom_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(AppIcons.RestartAlt, contentDescription = "Reset zoom", tint = primaryColor, modifier = Modifier.size(16.dp))
                    Text(
                        text = String.format(Locale.US, "Zoom %.1fx • Reset", zoomScale),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }

        // Buffering HUD
        if (playbackState.isBuffering && playbackState.errorMessage == null && !isInPictureInPicture) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color.Black.copy(alpha = 0.72f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = primaryColor, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
                        Text(
                            text = if (playbackState.bufferingPercent > 0f) {
                                "Buffering ${playbackState.bufferingPercent.toInt()}%"
                            } else {
                                "Buffering…"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Error overlay
        playbackState.errorMessage?.let { errMsg ->
            if (!isInPictureInPicture) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = surfaceColor,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(20.dp)
                                .width(320.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(36.dp))
                            Text("Playback Error", style = MaterialTheme.typography.titleLarge)
                            Text(text = errMsg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onNavigateBack,
                                    modifier = Modifier.weight(1f).tvFocusHighlight(RoundedCornerShape(24.dp))
                                ) { Text("Back") }
                                Button(
                                    onClick = { serviceInstance?.resume() },
                                    modifier = Modifier.weight(1f).tvFocusHighlight(RoundedCornerShape(24.dp))
                                ) { Text("Retry") }
                            }
                            if (playbackState.hardwareDecodingEnabled && !playbackState.usingSoftwareFallback) {
                                OutlinedButton(
                                    onClick = { serviceInstance?.setHardwareDecoding(false) },
                                    modifier = Modifier.fillMaxWidth().tvFocusHighlight(RoundedCornerShape(24.dp))
                                ) {
                                    Text("Try Software Decoding")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Screen Lock Floating Pill
        AnimatedVisibility(
            visible = !isInPictureInPicture && isLocked && controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.6f)),
                modifier = Modifier
                    .clip(CircleShape)
                    .tvFocusHighlight(CircleShape)
                    .clickable {
                        isLocked = false
                        controlsVisible = true
                    }
                    .testTag("unlock_screen_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(AppIcons.LockOpen, contentDescription = "Unlock screen", tint = primaryColor)
                    Text("Unlock Controls", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Full Player Controls Overlay
        AnimatedVisibility(
            visible = !isInPictureInPicture && !isLocked && controlsVisible && playbackState.errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.74f),
                            0.25f to Color.Black.copy(alpha = 0.14f),
                            0.72f to Color.Black.copy(alpha = 0.14f),
                            1f to Color.Black.copy(alpha = 0.84f)
                        )
                    )
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .tvFocusHighlight(CircleShape)
                            .testTag("player_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playbackState.currentItem?.title ?: "vidPlay",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            val decLabel = when {
                                playbackState.usingSoftwareFallback -> "SW Fallback"
                                playbackState.hardwareDecodingEnabled -> "HW"
                                else -> "SW"
                            }
                            SmallHudTag(text = decLabel)
                            if (abs(playbackState.playbackSpeed - 1.0f) > 0.01f) {
                                SmallHudTag(text = String.format(Locale.US, "%.2fx", playbackState.playbackSpeed))
                            }
                            if (playbackState.volumeBoostPercent > 100) {
                                SmallHudTag(text = "BOOST ${playbackState.volumeBoostPercent}%")
                            }
                            if (playbackState.equalizer.enabled) {
                                SmallHudTag(text = "EQ")
                            }
                            if (playbackState.sleepTimerMode != SleepTimerMode.OFF) {
                                val label = if (playbackState.sleepTimerMode == SleepTimerMode.END_OF_VIDEO) {
                                    "SLEEP END"
                                } else {
                                    "SLEEP ${FormatUtils.formatDuration(playbackState.sleepTimerRemainingMs)}"
                                }
                                SmallHudTag(text = label)
                            }
                            if (nightModeEnabled) {
                                SmallHudTag(text = "NIGHT")
                            }
                            if (playbackState.currentItem?.isNetworkStream == true) {
                                SmallHudTag(text = "STREAM")
                            }
                        }
                    }

                    if (supportsPip && playbackState.currentItem?.isAudio == false && !playbackState.audioOnlyMode) {
                        IconButton(
                            onClick = onEnterPip,
                            modifier = Modifier
                                .tvFocusHighlight(CircleShape)
                                .testTag("pip_button")
                        ) {
                            Icon(AppIcons.PictureInPicture, contentDescription = "Picture in Picture", tint = Color.White)
                        }
                    }

                    IconButton(
                        onClick = { showEqualizerSheet = true },
                        modifier = Modifier
                            .tvFocusHighlight(CircleShape)
                            .testTag("eq_button")
                    ) {
                        Icon(
                            AppIcons.Equalizer,
                            contentDescription = "Equalizer and volume boost",
                            tint = if (playbackState.equalizer.enabled || playbackState.volumeBoostPercent > 100) primaryColor else Color.White
                        )
                    }

                    IconButton(
                        onClick = { showSleepTimerSheet = true },
                        modifier = Modifier
                            .tvFocusHighlight(CircleShape)
                            .testTag("sleep_timer_button")
                    ) {
                        Icon(
                            AppIcons.Bedtime,
                            contentDescription = "Sleep timer",
                            tint = if (playbackState.sleepTimerMode != SleepTimerMode.OFF) primaryColor else Color.White
                        )
                    }

                    IconButton(
                        onClick = { showSubtitlesSheet = true },
                        modifier = Modifier
                            .tvFocusHighlight(CircleShape)
                            .testTag("subtitles_button")
                    ) {
                        Icon(AppIcons.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                    }

                    IconButton(
                        onClick = { showAudioSheet = true },
                        modifier = Modifier
                            .tvFocusHighlight(CircleShape)
                            .testTag("audio_track_button")
                    ) {
                        Icon(AppIcons.Audiotrack, contentDescription = "Audio track and decoder", tint = Color.White)
                    }

                    IconButton(
                        onClick = { showMoreSheet = true },
                        modifier = Modifier
                            .tvFocusHighlight(CircleShape)
                            .testTag("player_more_button")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More tools", tint = Color.White)
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    IconButton(
                        onClick = { serviceInstance?.playPrevious() },
                        enabled = playbackState.hasPrevious || playbackState.currentPositionMs > 4000L,
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusHighlight(CircleShape)
                            .testTag("prev_button")
                    ) {
                        Icon(AppIcons.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    IconButton(
                        onClick = { serviceInstance?.seekBy(-skipMs) },
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusHighlight(CircleShape)
                            .testTag("rewind_10_button")
                    ) {
                        Icon(AppIcons.Replay10, contentDescription = "Rewind ${skipMs / 1000L} seconds", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    Surface(
                        shape = CircleShape,
                        color = primaryColor,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .tvFocusHighlight(CircleShape, Color.White)
                            .clickable { serviceInstance?.togglePlayPause() }
                            .testTag("play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                tint = onPrimaryColor,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { serviceInstance?.seekBy(skipMs) },
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusHighlight(CircleShape)
                            .testTag("forward_10_button")
                    ) {
                        Icon(AppIcons.Forward10, contentDescription = "Forward ${skipMs / 1000L} seconds", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    IconButton(
                        onClick = { serviceInstance?.playNext() },
                        enabled = playbackState.hasNext,
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusHighlight(CircleShape)
                            .testTag("next_button")
                    ) {
                        Icon(
                            AppIcons.SkipNext,
                            contentDescription = "Next",
                            tint = if (playbackState.hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                // Bottom Seekbar + Quick Actions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val displayedPosMs = if (isSliderScrubbing) sliderScrubMs else playbackState.currentPositionMs
                    val durMs = playbackState.durationMs

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(displayedPosMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )

                        Slider(
                            value = if (durMs > 0L) (displayedPosMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { frac ->
                                isSliderScrubbing = true
                                sliderScrubMs = (frac * durMs).toLong()
                            },
                            onValueChangeFinished = {
                                serviceInstance?.seekTo(sliderScrubMs)
                                isSliderScrubbing = false
                            },
                            enabled = durMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = primaryColor,
                                activeTrackColor = primaryColor,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("seek_slider")
                        )

                        Text(
                            text = if (showRemainingTime && durMs > 0L) {
                                "-${FormatUtils.formatDuration((durMs - displayedPosMs).coerceAtLeast(0L))}"
                            } else {
                                FormatUtils.formatDuration(durMs)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clickable { showRemainingTime = !showRemainingTime }
                                .padding(horizontal = 4.dp, vertical = 14.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerActionButton(
                            icon = Icons.Rounded.Lock,
                            label = "Lock",
                            onClick = {
                                isLocked = true
                                controlsVisible = false
                            },
                            tag = "lock_button"
                        )

                        PlayerActionButton(
                            icon = AppIcons.Speed,
                            label = "${playbackState.playbackSpeed}x".replace(".0x", "x"),
                            onClick = { showSpeedSheet = true },
                            tag = "speed_button"
                        )

                        PlayerActionButton(
                            icon = AppIcons.AspectRatio,
                            label = playbackState.aspectRatioMode.label,
                            onClick = {
                                val modes = AspectRatioMode.entries
                                val next = modes[(modes.indexOf(playbackState.aspectRatioMode) + 1) % modes.size]
                                serviceInstance?.setAspectRatioMode(next)
                            },
                            tag = "aspect_ratio_button"
                        )

                        if (playbackState.currentItem?.isAudio == false && !playbackState.audioOnlyMode) {
                            PlayerActionButton(
                                icon = AppIcons.CameraAlt,
                                label = "Capture",
                                onClick = triggerScreenshot,
                                tag = "hud_screenshot_button"
                            )
                        }

                        PlayerActionButton(
                            icon = AppIcons.ScreenRotation,
                            label = "Rotate",
                            onClick = {
                                activity?.let { act ->
                                    act.requestedOrientation =
                                        if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        }
                                }
                            },
                            tag = "rotate_button"
                        )

                        PlayerActionButton(
                            icon = AppIcons.Headphones,
                            label = "Background",
                            onClick = onEnterBackgroundPlay,
                            tag = "background_play_button"
                        )
                    }
                }
            }
        }

        // Snackbar inside PlayerScreen
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        )
    }

    if (showSubtitlesSheet) {
        SubtitleSettingsSheet(
            subtitleTracks = playbackState.subtitleTracks,
            subtitleDelayUs = playbackState.subtitleDelayUs,
            subtitleSizePreset = playbackState.subtitleSizePreset,
            externalSubtitleUri = playbackState.externalSubtitleUri,
            onSelectTrack = { id -> serviceInstance?.selectSubtitleTrack(id) },
            onPickExternalSrt = onPickExternalSubtitle,
            onChangeDelayUs = { us -> serviceInstance?.setSubtitleDelayUs(us) },
            onSelectSizePreset = { preset -> serviceInstance?.setSubtitleSizePreset(preset) },
            onDismiss = { showSubtitlesSheet = false }
        )
    }

    if (showAudioSheet) {
        AudioAndDecoderSheet(
            audioTracks = playbackState.audioTracks,
            hardwareDecodingEnabled = playbackState.hardwareDecodingEnabled,
            usingSoftwareFallback = playbackState.usingSoftwareFallback,
            onSelectAudioTrack = { id -> serviceInstance?.selectAudioTrack(id) },
            onToggleHardwareDecoding = { enabled -> serviceInstance?.setHardwareDecoding(enabled) },
            onDismiss = { showAudioSheet = false }
        )
    }

    if (showSpeedSheet) {
        SpeedAndAspectSheet(
            currentSpeed = playbackState.playbackSpeed,
            currentAspectMode = playbackState.aspectRatioMode,
            onSelectSpeed = { spd -> serviceInstance?.setPlaybackSpeed(spd) },
            onSelectAspectMode = { mode -> serviceInstance?.setAspectRatioMode(mode) },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showEqualizerSheet) {
        EqualizerAndBoostSheet(
            equalizer = playbackState.equalizer,
            volumeBoostPercent = playbackState.volumeBoostPercent,
            volumeBoostLimitPercent = volumeBoostLimitPercent,
            onSetVolumeBoost = { pct -> serviceInstance?.setVolumeBoostPercent(pct) },
            onToggleEqualizer = { en -> serviceInstance?.setEqualizerEnabled(en) },
            onSelectPreset = { idx -> serviceInstance?.selectEqualizerPreset(idx) },
            onChangePreAmp = { db -> serviceInstance?.setEqualizerPreAmp(db) },
            onChangeBand = { idx, db -> serviceInstance?.setEqualizerBand(idx, db) },
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            currentMode = playbackState.sleepTimerMode,
            remainingMs = playbackState.sleepTimerRemainingMs,
            onSelectSleepTimer = { mode, mins -> serviceInstance?.setSleepTimer(mode, mins) },
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showMoreSheet) {
        val currentItem = playbackState.currentItem
        PlayerMoreSheet(
            isAudioItem = currentItem?.isAudio == true,
            nightModeEnabled = nightModeEnabled,
            nightModeWarmth = nightModeWarmth,
            audioOnlyMode = playbackState.audioOnlyMode,
            shuffleEnabled = playbackState.shuffleEnabled,
            repeatMode = playbackState.repeatMode,
            isFavorite = currentItem != null && favoriteKeys.contains(currentItem.mediaKey),
            popupPlayerEnabled = popupPlayerEnabled,
            onSetNightMode = onSetNightMode,
            onToggleAudioOnly = { en -> serviceInstance?.setAudioOnlyMode(en) },
            onToggleShuffle = { serviceInstance?.toggleShuffle() },
            onCycleRepeat = { serviceInstance?.cycleRepeatMode() },
            onCaptureScreenshot = triggerScreenshot,
            onEnterPopupPlayer = onEnterPopupPlayer,
            onToggleFavorite = { currentItem?.let(onToggleFavorite) },
            onAddToPlaylist = {
                if (currentItem != null) {
                    showAddToPlaylistSheet = true
                }
            },
            onDismiss = { showMoreSheet = false }
        )
    }

    if (showAddToPlaylistSheet) {
        playbackState.currentItem?.let { item ->
            AddToPlaylistSheet(
                item = item,
                playlists = playlists,
                onSelectPlaylist = { pid, pname -> onAddToPlaylist(pid, pname, item) },
                onCreatePlaylistWithItem = { pname -> onCreatePlaylistWithItem(pname, item) },
                onDismiss = { showAddToPlaylistSheet = false }
            )
        }
    }
}

@Composable
private fun SmallHudTag(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PlayerActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .tvFocusHighlight(RoundedCornerShape(10.dp), Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1
        )
    }
}
