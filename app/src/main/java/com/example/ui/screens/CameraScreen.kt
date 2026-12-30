package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoStable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.AudioMeter
import com.example.camera.BitCamEngine
import com.example.camera.LevelSensorManager
import com.example.data.MediaStoreHelper
import com.example.model.AspectRatioOption
import com.example.model.CameraMode
import com.example.model.ColorFilterPreset
import com.example.model.DeviceCapabilities
import com.example.model.FlashOption
import com.example.model.Route
import com.example.model.SettingsState
import com.example.ui.components.FoodFocusCircleOverlay
import com.example.ui.components.FocusReticleOverlay
import com.example.ui.components.HorizonLevelIndicator
import com.example.ui.components.MiniHistogramCard
import com.example.ui.components.ModeCarousel
import com.example.ui.components.ProControlsBar
import com.example.ui.components.RuleOfThirdsGrid
import com.example.ui.components.ShutterControlsRow
import com.example.ui.components.StereoAudioMeter
import com.example.ui.components.ZoomLensBar
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitBlue
import com.example.ui.theme.BitCardElevated
import com.example.ui.theme.BitPill
import com.example.ui.theme.BitRed
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary
import com.example.ui.theme.BitYellow
import com.example.viewmodel.CameraUiState
import com.example.viewmodel.CameraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CameraScreen(
    uiState: CameraUiState,
    settings: SettingsState,
    capabilities: DeviceCapabilities,
    hasAudioPermission: Boolean,
    volumeShutterTick: Int,
    onRequestAudioPermission: () -> Unit,
    viewModel: CameraViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val engine = remember { BitCamEngine(context.applicationContext) }
    val previewView = remember {
        PreviewView(context).apply {
            // PERFORMANCE uses SurfaceView: lowest RAM & battery usage on low-end devices
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var flashBlinkVisible by remember { mutableStateOf(false) }

    // Horizon level sensor (minimal battery: stopped immediately on pause or toggle off)
    val levelSensor = remember {
        LevelSensorManager(context.applicationContext) { deg, level ->
            viewModel.updateLevel(deg, level)
        }
    }
    DisposableEffect(lifecycleOwner, settings.levelEnabled, uiState.isOverheating) {
        val active = settings.levelEnabled && !uiState.isOverheating
        if (active) levelSensor.start() else levelSensor.stop()
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (active) levelSensor.start()
                Lifecycle.Event.ON_PAUSE -> levelSensor.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            levelSensor.stop()
        }
    }

    // Audio level meter for Video / Pro Video preview (yields mic while CameraX records)
    val audioMeter = remember {
        AudioMeter { l, r -> viewModel.updateAudioLevels(l, r) }
    }
    LaunchedEffect(uiState.currentMode, hasAudioPermission, uiState.isRecording, uiState.isOverheating) {
        val shouldListen = uiState.currentMode.isVideo && hasAudioPermission && !uiState.isRecording && !uiState.isOverheating
        if (shouldListen) audioMeter.start(scope) else audioMeter.stop()
    }
    DisposableEffect(Unit) {
        onDispose {
            audioMeter.stop()
            engine.release()
        }
    }

    // Auto-request mic permission only when entering a Video mode
    LaunchedEffect(uiState.currentMode) {
        if (uiState.currentMode.isVideo && !hasAudioPermission) {
            onRequestAudioPermission()
        }
    }

    // Bind camera use cases only when needed parameters change
    val enableAnalyzer = (settings.histogramEnabled || settings.sceneDetection) &&
        !uiState.isOverheating && !uiState.showMoreDrawer
    LaunchedEffect(
        lifecycleOwner,
        uiState.currentMode,
        uiState.useFrontCamera,
        uiState.aspectRatio,
        uiState.selectedVideoOption?.id,
        settings.videoStabilization,
        settings.highBitrateVideo,
        settings.hdr10Bit,
        settings.flatProfile,
        enableAnalyzer
    ) {
        engine.bind(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            mode = uiState.currentMode,
            useFront = uiState.useFrontCamera,
            aspectRatio = uiState.aspectRatio,
            flash = uiState.flash,
            settings = settings,
            videoOption = uiState.selectedVideoOption,
            enableAnalyzer = enableAnalyzer,
            supportsFlatCurve = capabilities.backHasFlatCurve,
            supportsHdr10 = capabilities.supportsHdr10BitVideo,
            onHistogram = { bins, hint -> viewModel.updateHistogram(bins, hint) },
            onReady = {
                viewModel.setCameraReady(true)
                engine.setZoomRatio(uiState.zoomRatio)
                if (uiState.currentMode.isPro) {
                    engine.applyProControls(uiState.proState, capabilities.backHasManualSensor)
                }
            },
            onError = { err -> viewModel.setCameraReady(false, err) }
        )
    }

    LaunchedEffect(uiState.zoomRatio) {
        engine.setZoomRatio(uiState.zoomRatio)
    }

    LaunchedEffect(uiState.flash) {
        engine.setFlashMode(uiState.flash)
    }

    LaunchedEffect(uiState.proState, uiState.currentMode) {
        if (uiState.currentMode.isPro) {
            engine.applyProControls(uiState.proState, capabilities.backHasManualSensor)
        }
    }

    // Brief visual shutter flash on photo capture
    LaunchedEffect(uiState.shutterFlashTick) {
        if (uiState.shutterFlashTick > 0) {
            flashBlinkVisible = true
            delay(85)
            flashBlinkVisible = false
        }
    }

    // Auto-clear transient toast banner
    LaunchedEffect(uiState.toastMessage) {
        if (uiState.toastMessage != null) {
            delay(2200)
            viewModel.setToast(null)
        }
    }

    // Auto-hide unlocked focus reticle after 3.5s
    LaunchedEffect(uiState.focusPointNorm, uiState.afAeLocked) {
        if (uiState.focusPointNorm != null && !uiState.afAeLocked) {
            delay(3500)
            viewModel.setFocusReticle(null, false)
        }
    }

    fun performPhotoCapture(saveAsSnapshot: Boolean = false) {
        if (uiState.isCapturing) return
        if (!MediaStoreHelper.hasSufficientStorage(context)) {
            viewModel.setToast("Low storage · Free space to save captures")
            return
        }
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        viewModel.triggerShutterFlash()

        scope.launch {
            viewModel.setCapturing(
                true,
                when {
                    uiState.currentMode == CameraMode.NIGHT -> "Stacking night frames…"
                    uiState.currentMode == CameraMode.PIXEL_RETRO -> "Dithering…"
                    uiState.currentMode == CameraMode.DOCUMENT -> "Creating PDF…"
                    else -> null
                }
            )
            val mode = uiState.currentMode
            val mirror = uiState.useFrontCamera && settings.saveSelfieAsPreviewed
            val watermark = if (settings.watermark) viewModel.buildWatermarkText() else null

            val savedUri = withContext(Dispatchers.Default) {
                when {
                    mode == CameraMode.NIGHT && !saveAsSnapshot -> {
                        // Real multi-frame burst averaged for low-light noise reduction
                        val frames = mutableListOf<android.graphics.Bitmap>()
                        repeat(3) {
                            val bytes = engine.captureJpegBytes()
                            if (bytes != null) {
                                MediaStoreHelper.decodeJpegWithOrientation(bytes, mirror, 1600)
                                    ?.let { frames.add(it) }
                            }
                        }
                        val merged = MediaStoreHelper.averageNightFrames(frames)
                        frames.forEach { if (it !== merged) it.recycle() }
                        if (merged != null) {
                            val finalBmp = MediaStoreHelper.applyColorFilterAndWatermark(
                                merged, uiState.selectedFilter, watermark
                            )
                            if (finalBmp !== merged) merged.recycle()
                            val uri = MediaStoreHelper.saveProcessedBitmap(context, finalBmp, "NIGHT")
                            finalBmp.recycle()
                            uri
                        } else null
                    }

                    mode == CameraMode.DOUBLE_EXPOSURE && !saveAsSnapshot -> {
                        val bytes = engine.captureJpegBytes() ?: return@withContext null
                        val bmp = MediaStoreHelper.decodeJpegWithOrientation(bytes, mirror, 1600)
                            ?: return@withContext null
                        val first = viewModel.consumeDoubleExposureFirst()
                        if (first == null) {
                            withContext(Dispatchers.Main) { viewModel.setDoubleExposureFirst(bmp) }
                            null
                        } else {
                            val blended = MediaStoreHelper.blendDoubleExposure(first, bmp, 0.5f)
                            first.recycle()
                            bmp.recycle()
                            val uri = MediaStoreHelper.saveProcessedBitmap(context, blended, "DBL")
                            blended.recycle()
                            uri
                        }
                    }

                    else -> {
                        val bytes = engine.captureJpegBytes() ?: return@withContext null
                        val bmp = MediaStoreHelper.decodeJpegWithOrientation(bytes, mirror, 2048)
                            ?: return@withContext null
                        val processed = when {
                            saveAsSnapshot -> bmp
                            mode == CameraMode.PIXEL_RETRO -> {
                                val r = MediaStoreHelper.applyPixelRetroFilter(bmp, settings.pixelRetroScale)
                                bmp.recycle()
                                r
                            }
                            mode == CameraMode.DOCUMENT -> {
                                val d = MediaStoreHelper.applyDocumentFilter(bmp)
                                bmp.recycle()
                                MediaStoreHelper.saveDocumentPdf(context, d)
                                d
                            }
                            mode == CameraMode.FOOD -> {
                                val f = MediaStoreHelper.applyFoodOrPortraitLook(
                                    bmp,
                                    uiState.foodFocusNorm.first,
                                    uiState.foodFocusNorm.second,
                                    settings.foodWarmth,
                                    isPortrait = false,
                                    blurStrength = 0.55f
                                )
                                bmp.recycle()
                                f
                            }
                            mode == CameraMode.PORTRAIT -> {
                                val p = MediaStoreHelper.applyFoodOrPortraitLook(
                                    bmp,
                                    0.5f,
                                    0.44f,
                                    0f,
                                    isPortrait = true,
                                    blurStrength = settings.portraitBlurStrength
                                )
                                bmp.recycle()
                                p
                            }
                            else -> bmp
                        }

                        val finalBmp = if (watermark != null || uiState.selectedFilter != ColorFilterPreset.NONE) {
                            val f = MediaStoreHelper.applyColorFilterAndWatermark(
                                processed, uiState.selectedFilter, watermark
                            )
                            if (f !== processed) processed.recycle()
                            f
                        } else processed

                        val usePng = mode == CameraMode.PIXEL_RETRO
                        val prefix = when (mode) {
                            CameraMode.PIXEL_RETRO -> "PIXEL"
                            CameraMode.DOCUMENT -> "DOC"
                            CameraMode.NIGHT -> "NIGHT"
                            CameraMode.EXPERT_RAW -> "RAW"
                            else -> "BITCAM"
                        }
                        val uri = MediaStoreHelper.saveProcessedBitmap(context, finalBmp, prefix, usePng = usePng)
                        finalBmp.recycle()
                        uri
                    }
                }
            }

            viewModel.setCapturing(false)
            if (savedUri != null) {
                val thumb = withContext(Dispatchers.IO) {
                    MediaStoreHelper.loadSmallThumbnail(context, savedUri, 144)
                }
                viewModel.onMediaSaved(savedUri, thumb)
                if (mode == CameraMode.DOCUMENT) {
                    viewModel.setToast("Saved JPEG + PDF to Documents/BitCam")
                } else if (saveAsSnapshot) {
                    viewModel.setToast("Snapshot saved")
                }
            } else if (mode != CameraMode.DOUBLE_EXPOSURE) {
                viewModel.setToast("Capture failed")
            }
        }
    }

    fun handlePrimaryAction() {
        if (uiState.currentMode.isVideo) {
            if (uiState.isRecording) {
                engine.stopRecording()
            } else {
                if (!MediaStoreHelper.hasSufficientStorage(context)) {
                    viewModel.setToast("Low storage · Free space to record")
                    return
                }
                audioMeter.stop()
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                val started = engine.startRecording(
                    hasAudioPermission = hasAudioPermission,
                    onStarted = { viewModel.setRecordingState(true, false, 0L) },
                    onProgress = { dur, amp ->
                        viewModel.setRecordingState(true, uiState.isPaused, dur)
                        viewModel.updateAudioLevels(amp, amp)
                    },
                    onPausedState = { paused ->
                        viewModel.setRecordingState(true, paused, uiState.recordingDurationSec)
                    },
                    onFinalized = { uriStr, err ->
                        viewModel.setRecordingState(false, false, 0L)
                        if (uriStr != null) {
                            viewModel.setToast("Video saved to DCIM/BitCam")
                            viewModel.refreshMediaLibrary()
                        } else if (err != null) {
                            viewModel.setToast(err)
                        }
                    }
                )
                if (!started) {
                    viewModel.setToast("Video recorder not ready")
                }
            }
        } else {
            val timerSec = uiState.timer.seconds
            if (timerSec > 0 && uiState.timerCountdownSec == 0) {
                scope.launch {
                    for (t in timerSec downTo 1) {
                        viewModel.setTimerCountdown(t)
                        delay(1000)
                    }
                    viewModel.setTimerCountdown(0)
                    performPhotoCapture()
                }
            } else {
                performPhotoCapture()
            }
        }
    }

    // Respond to hardware volume key shutter trigger
    LaunchedEffect(volumeShutterTick) {
        if (volumeShutterTick > 0) handlePrimaryAction()
    }

    var accumulatedVerticalSwipe by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BitBlack)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Controls Bar
            CameraTopBar(
                uiState = uiState,
                settings = settings,
                capabilities = capabilities,
                onOpenSettings = { viewModel.navigate(Route.SETTINGS) },
                onCycleFlash = { viewModel.cycleFlash() },
                onCycleTimer = { viewModel.cycleTimer() },
                onCycleAspect = { viewModel.cycleAspectRatio() },
                onCycleVideoRes = { viewModel.cycleVideoResolution() },
                onToggleHistogram = {
                    viewModel.updateSettings { it.copy(histogramEnabled = !it.histogramEnabled) }
                },
                onToggleFilters = { viewModel.toggleFilterStrip() },
                onToggleStab = {
                    viewModel.updateSettings { it.copy(videoStabilization = !it.videoStabilization) }
                },
                onToggleHdr = {
                    viewModel.updateSettings { it.copy(hdr10Bit = !it.hdr10Bit) }
                },
                onToggleFlat = {
                    viewModel.updateSettings { it.copy(flatProfile = !it.flatProfile) }
                }
            )

            // Viewfinder Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val frameModifier = when (uiState.aspectRatio) {
                    AspectRatioOption.RATIO_3_4 -> Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                    AspectRatioOption.RATIO_1_1 -> Modifier.fillMaxWidth().aspectRatio(1f)
                    AspectRatioOption.RATIO_9_16, AspectRatioOption.FULL -> Modifier.fillMaxSize()
                }

                BoxWithConstraints(
                    modifier = frameModifier
                        .clip(RoundedCornerShape(if (uiState.aspectRatio == AspectRatioOption.FULL) 0.dp else 6.dp))
                        .background(Color(0xFF0A0A0C))
                        .pointerInput(uiState.useFrontCamera, uiState.zoomRatio) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    viewModel.setZoomRatio(uiState.zoomRatio * zoom)
                                }
                            }
                        }
                        .pointerInput(settings.swipeToSwitchCamera, uiState.isRecording) {
                            if (settings.swipeToSwitchCamera && !uiState.isRecording) {
                                detectVerticalDragGestures(
                                    onDragStart = { accumulatedVerticalSwipe = 0f },
                                    onDragEnd = {
                                        if (kotlin.math.abs(accumulatedVerticalSwipe) > 130f) {
                                            viewModel.switchCamera()
                                        }
                                        accumulatedVerticalSwipe = 0f
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        accumulatedVerticalSwipe += dragAmount
                                    }
                                )
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { offset ->
                                    engine.focusAt(previewView, offset.x, offset.y, lockAfAe = false)
                                    viewModel.setFocusReticle(
                                        (offset.x / size.width) to (offset.y / size.height),
                                        locked = false
                                    )
                                },
                                onLongPress = { offset ->
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    engine.focusAt(previewView, offset.x, offset.y, lockAfAe = true)
                                    viewModel.setFocusReticle(
                                        (offset.x / size.width) to (offset.y / size.height),
                                        locked = true
                                    )
                                }
                            )
                        }
                ) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (settings.gridEnabled) {
                        RuleOfThirdsGrid()
                    }

                    if (settings.levelEnabled && !uiState.showMoreDrawer) {
                        HorizonLevelIndicator(
                            rollDegrees = uiState.rollDegrees,
                            isLevel = uiState.isLevel,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    if (uiState.currentMode == CameraMode.FOOD) {
                        FoodFocusCircleOverlay(
                            centerNorm = uiState.foodFocusNorm,
                            onMove = { viewModel.setFoodFocus(it) }
                        )
                    }

                    FocusReticleOverlay(
                        pointNorm = uiState.focusPointNorm,
                        locked = uiState.afAeLocked,
                        viewWidthPx = constraints.maxWidth.toFloat(),
                        viewHeightPx = constraints.maxHeight.toFloat()
                    )

                    // Top-left Stereo Audio Meter in Video / Pro Video
                    if (uiState.currentMode.isVideo && hasAudioPermission) {
                        StereoAudioMeter(
                            left = uiState.audioLeft,
                            right = uiState.audioRight,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        )
                    }

                    // Top-right Live Histogram
                    if (settings.histogramEnabled && uiState.histogramBins.isNotEmpty()) {
                        MiniHistogramCard(
                            bins = uiState.histogramBins,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        )
                    }

                    // Recording Timer Badge
                    if (uiState.isRecording) {
                        val mins = uiState.recordingDurationSec / 60
                        val secs = uiState.recordingDurationSec % 60
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(BitRed.copy(alpha = 0.9f))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Text(
                                text = "%02d:%02d".format(mins, secs) + if (uiState.isPaused) " PAUSED" else "",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    // Subtle offline scene hint or overheating pill
                    val topHint = when {
                        uiState.isOverheating -> "Thermal limit · Heavy overlays paused"
                        uiState.captureStatusText != null -> uiState.captureStatusText
                        uiState.currentMode == CameraMode.DOUBLE_EXPOSURE ->
                            if (uiState.doubleExposureFirstReady) "Double Exposure · Shot 2 of 2" else "Double Exposure · Shot 1 of 2"
                        uiState.currentMode == CameraMode.DOCUMENT -> "Document · Saves JPEG + PDF"
                        settings.sceneDetection && !uiState.isRecording -> uiState.sceneHint
                        else -> null
                    }
                    if (!topHint.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = if (uiState.isRecording) 46.dp else 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BitPill)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = topHint,
                                style = MaterialTheme.typography.labelSmall.copy(color = BitYellow)
                            )
                        }
                    }

                    // Timer Countdown Overlay
                    if (uiState.timerCountdownSec > 0) {
                        Text(
                            text = uiState.timerCountdownSec.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 72.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // Camera init error state (honest, never fake preview)
                    if (uiState.cameraError != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(BitPill)
                                .padding(16.dp)
                        ) {
                            Text(uiState.cameraError, color = BitTextPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    // Quick shutter blink animation
                    androidx.compose.animation.AnimatedVisibility(
                        visible = flashBlinkVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)))
                    }

                    // Bottom viewfinder overlay: Pro Controls / Mode-specific slider / Filter strip / Zoom Chips
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (uiState.toastMessage != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BitCardElevated.copy(alpha = 0.92f))
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(uiState.toastMessage, style = MaterialTheme.typography.bodyMedium.copy(color = BitTextPrimary))
                            }
                        }

                        if (uiState.showFilterStrip && !uiState.currentMode.isPro) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(BitPill)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ColorFilterPreset.entries.forEach { preset ->
                                    val selected = uiState.selectedFilter == preset
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) BitYellow else Color.Transparent)
                                            .clickable { viewModel.selectFilter(preset) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (selected) BitBlack else BitTextPrimary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        when (uiState.currentMode) {
                            CameraMode.PRO, CameraMode.PRO_VIDEO, CameraMode.EXPERT_RAW -> {
                                ProControlsBar(
                                    pro = uiState.proState,
                                    capabilities = capabilities,
                                    onSelectParam = { viewModel.setActiveProParam(it) },
                                    onUpdateIso = { viewModel.updateProIso(it) },
                                    onUpdateShutter = { viewModel.updateProShutter(it) },
                                    onUpdateEv = { viewModel.updateProEv(it) },
                                    onUpdateFocus = { viewModel.updateProFocus(it) },
                                    onUpdateWb = { viewModel.updateProWb(it) }
                                )
                            }
                            CameraMode.FOOD -> {
                                MiniSliderStrip(
                                    label = "WARMTH",
                                    value = settings.foodWarmth,
                                    onChange = { v -> viewModel.updateSettings { it.copy(foodWarmth = v) } }
                                )
                            }
                            CameraMode.PORTRAIT -> {
                                MiniSliderStrip(
                                    label = "BLUR",
                                    value = settings.portraitBlurStrength,
                                    onChange = { v -> viewModel.updateSettings { it.copy(portraitBlurStrength = v) } }
                                )
                            }
                            CameraMode.PIXEL_RETRO -> {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(BitPill)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(96, 128, 160, 200).forEach { w ->
                                        val selected = settings.pixelRetroScale == w
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (selected) BitYellow else Color.Transparent)
                                                .clickable { viewModel.updateSettings { it.copy(pixelRetroScale = w) } }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                "${w}px",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = if (selected) BitBlack else BitTextPrimary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            else -> Unit
                        }

                        ZoomLensBar(
                            chips = capabilities.backLensChips,
                            currentZoom = uiState.zoomRatio,
                            useFront = uiState.useFrontCamera,
                            onSelectZoom = { viewModel.setZoomRatio(it) }
                        )
                    }
                }
            }

            // Bottom Pure Black Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BitBlack)
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ShutterControlsRow(
                    lastThumbnail = uiState.lastThumbnail,
                    isVideoMode = uiState.currentMode.isVideo,
                    isRecording = uiState.isRecording,
                    isPaused = uiState.isPaused,
                    isCapturing = uiState.isCapturing,
                    flipRotationCount = uiState.flipRotationCount,
                    onGalleryClick = { viewModel.navigate(Route.GALLERY) },
                    onShutterClick = { handlePrimaryAction() },
                    onPauseResumeClick = {
                        if (uiState.isPaused) engine.resumeRecording() else engine.pauseRecording()
                    },
                    onSnapshotClick = { performPhotoCapture(saveAsSnapshot = true) },
                    onFlipClick = { viewModel.switchCamera() }
                )

                ModeCarousel(
                    carouselModeIds = settings.carouselModeIds,
                    currentMode = uiState.currentMode,
                    moreDrawerOpen = uiState.showMoreDrawer,
                    onSelectMode = { viewModel.selectMode(it) },
                    onToggleMore = { viewModel.toggleMoreDrawer(!uiState.showMoreDrawer) },
                    onEditModes = { viewModel.toggleModeEditor(!uiState.showModeEditor) }
                )
            }
        }

        // Translucent More Modes Grid covering viewfinder area while keeping bottom carousel accessible
        MoreModesOverlay(
            visible = uiState.showMoreDrawer,
            editorOpen = uiState.showModeEditor,
            capabilities = capabilities,
            carouselModeIds = settings.carouselModeIds,
            currentMode = uiState.currentMode,
            onSelectMode = { viewModel.selectMode(it) },
            onTogglePin = { viewModel.toggleCarouselPin(it) },
            onMoveMode = { id, d -> viewModel.moveCarouselMode(id, d) },
            onCloseEditor = { viewModel.toggleModeEditor(false) },
            onOpenDeviceSupport = { viewModel.navigate(Route.DEVICE_SUPPORT) },
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 140.dp)
        )
    }
}

@Composable
private fun CameraTopBar(
    uiState: CameraUiState,
    settings: SettingsState,
    capabilities: DeviceCapabilities,
    onOpenSettings: () -> Unit,
    onCycleFlash: () -> Unit,
    onCycleTimer: () -> Unit,
    onCycleAspect: () -> Unit,
    onCycleVideoRes: () -> Unit,
    onToggleHistogram: () -> Unit,
    onToggleFilters: () -> Unit,
    onToggleStab: () -> Unit,
    onToggleHdr: () -> Unit,
    onToggleFlat: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BitBlack)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("top_settings_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                tint = BitTextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        IconButton(
            onClick = onCycleFlash,
            modifier = Modifier.testTag("top_flash_button")
        ) {
            val icon = when (uiState.flash) {
                FlashOption.OFF -> Icons.Rounded.FlashOff
                FlashOption.AUTO -> Icons.Rounded.FlashAuto
                FlashOption.ON -> Icons.Rounded.FlashOn
                FlashOption.TORCH -> Icons.Rounded.Highlight
            }
            Icon(
                imageVector = icon,
                contentDescription = stringResource(R.string.cd_flash),
                tint = if (uiState.flash == FlashOption.OFF) BitTextPrimary else BitYellow,
                modifier = Modifier.size(22.dp)
            )
        }

        if (uiState.currentMode.isVideo) {
            TopTextPill(
                text = uiState.selectedVideoOption?.label ?: "FHD 30",
                highlighted = false,
                testTag = "top_video_res_button",
                onClick = onCycleVideoRes
            )
            IconButton(onClick = onToggleStab, modifier = Modifier.testTag("top_stab_button")) {
                Icon(
                    imageVector = Icons.Rounded.VideoStable,
                    contentDescription = stringResource(R.string.cd_stabilization),
                    tint = if (settings.videoStabilization) BitYellow else BitTextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (capabilities.supportsHdr10BitVideo) {
                TopBadgePill(
                    text = "HDR",
                    active = settings.hdr10Bit,
                    testTag = "top_hdr_button",
                    onClick = onToggleHdr
                )
            }
            if (capabilities.backHasFlatCurve) {
                TopBadgePill(
                    text = "FLAT",
                    active = settings.flatProfile,
                    testTag = "top_flat_button",
                    onClick = onToggleFlat
                )
            }
        } else {
            IconButton(onClick = onCycleTimer, modifier = Modifier.testTag("top_timer_button")) {
                if (uiState.timer.seconds > 0) {
                    Text(
                        text = uiState.timer.label,
                        style = MaterialTheme.typography.labelSmall.copy(color = BitYellow, fontWeight = FontWeight.Bold)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = stringResource(R.string.cd_timer),
                        tint = BitTextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            TopTextPill(
                text = uiState.aspectRatio.label,
                highlighted = false,
                testTag = "top_aspect_button",
                onClick = onCycleAspect
            )
            TopTextPill(
                text = "${capabilities.backMaxPhotoMp}M",
                highlighted = false,
                testTag = "top_mp_label",
                onClick = onCycleAspect
            )
            IconButton(onClick = onToggleFilters, modifier = Modifier.testTag("top_filters_button")) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.cd_filters),
                    tint = if (uiState.showFilterStrip || uiState.selectedFilter != ColorFilterPreset.NONE) BitYellow else BitTextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        IconButton(onClick = onToggleHistogram, modifier = Modifier.testTag("top_histogram_button")) {
            Icon(
                imageVector = Icons.Rounded.BarChart,
                contentDescription = stringResource(R.string.cd_histogram),
                tint = if (settings.histogramEnabled) BitYellow else BitTextSecondary,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun TopTextPill(
    text: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (highlighted) BitYellow else BitTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        )
    }
}

@Composable
private fun TopBadgePill(
    text: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = 1.dp,
                color = if (active) BitYellow else BitTextSecondary.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) BitYellow else BitTextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun MiniSliderStrip(
    label: String,
    value: Float,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(BitPill)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = BitYellow, fontWeight = FontWeight.Bold)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            colors = SliderDefaults.colors(
                thumbColor = BitYellow,
                activeTrackColor = BitYellow,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(2.dp))
    }
}
