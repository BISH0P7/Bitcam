package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CameraHardwareProbe
import com.example.data.MediaStoreHelper
import com.example.data.SettingsRepository
import com.example.model.AspectRatioOption
import com.example.model.CameraMode
import com.example.model.CapturedMediaItem
import com.example.model.ColorFilterPreset
import com.example.model.DeviceCapabilities
import com.example.model.FlashOption
import com.example.model.MeteringMode
import com.example.model.ProManualState
import com.example.model.ProParam
import com.example.model.Route
import com.example.model.SettingsState
import com.example.model.TimerOption
import com.example.model.VideoResolutionOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class CameraUiState(
    val route: Route = Route.CAMERA,
    val currentMode: CameraMode = CameraMode.PHOTO,
    val showMoreDrawer: Boolean = false,
    val showModeEditor: Boolean = false,
    val showFilterStrip: Boolean = false,
    val useFrontCamera: Boolean = false,
    val zoomRatio: Float = 1.0f,
    val flash: FlashOption = FlashOption.OFF,
    val timer: TimerOption = TimerOption.OFF,
    val timerCountdownSec: Int = 0,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_3_4,
    val selectedFilter: ColorFilterPreset = ColorFilterPreset.NONE,
    val selectedVideoOption: VideoResolutionOption? = null,
    val proState: ProManualState = ProManualState(),
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val recordingDurationSec: Long = 0L,
    val isCapturing: Boolean = false,
    val captureStatusText: String? = null,
    val doubleExposureFirstReady: Boolean = false,
    val shutterFlashTick: Int = 0,
    val rollDegrees: Float = 0f,
    val isLevel: Boolean = true,
    val histogramBins: FloatArray = FloatArray(0),
    val sceneHint: String? = null,
    val audioLeft: Float = 0f,
    val audioRight: Float = 0f,
    val focusPointNorm: Pair<Float, Float>? = null,
    val afAeLocked: Boolean = false,
    val foodFocusNorm: Pair<Float, Float> = 0.5f to 0.48f,
    val lastThumbnail: Bitmap? = null,
    val recentMedia: List<CapturedMediaItem> = emptyList(),
    val selectedGalleryIndex: Int = 0,
    val toastMessage: String? = null,
    val isOverheating: Boolean = false,
    val freeStorageMb: Long = -1L,
    val cameraError: String? = null,
    val cameraReady: Boolean = false,
    val flipRotationCount: Int = 0
)

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application.applicationContext)

    val settings: StateFlow<SettingsState> = settingsRepo.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsState()
        )

    private val _capabilities = MutableStateFlow(DeviceCapabilities())
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    // Cached first shot for Double Exposure mode (recycled immediately after blending or mode exit)
    var doubleExposureFirstFrame: Bitmap? = null
        private set

    private var appliedInitialMode = false

    init {
        probeHardware()
        refreshMediaLibrary()
        checkThermalAndStorage()
    }

    private fun probeHardware() {
        viewModelScope.launch(Dispatchers.Default) {
            val caps = CameraHardwareProbe.probe(getApplication())
            _capabilities.value = caps
            val defaultVid = caps.backVideoOptions.firstOrNull { it.height == 1080 && it.fps == 30 }
                ?: caps.backVideoOptions.firstOrNull()
            _uiState.update { state ->
                state.copy(selectedVideoOption = state.selectedVideoOption ?: defaultVid)
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                if (!appliedInitialMode && s.keepSettingsOnExit) {
                    appliedInitialMode = true
                    val restored = CameraMode.fromId(s.lastModeId)
                    _uiState.update { it.copy(currentMode = restored) }
                }
            }
        }
    }

    fun checkThermalAndStorage() {
        val ctx = getApplication<Application>()
        val freeMb = MediaStoreHelper.formatFreeStorageMb(ctx)
        val hot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val pm = ctx.getSystemService(PowerManager::class.java)
                (pm?.currentThermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_SEVERE
            } catch (_: Exception) {
                false
            }
        } else false
        _uiState.update { it.copy(freeStorageMb = freeMb, isOverheating = hot) }
    }

    fun refreshMediaLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val items = MediaStoreHelper.queryRecentMedia(ctx, limit = 24)
            val thumb = items.firstOrNull()?.let { first ->
                MediaStoreHelper.loadSmallThumbnail(ctx, first.uriString.toUri(), 144)
            }
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        recentMedia = items,
                        lastThumbnail = thumb ?: it.lastThumbnail
                    )
                }
            }
        }
    }

    fun onTrimMemory() {
        // Release double exposure temp bitmap immediately under memory pressure
        doubleExposureFirstFrame?.recycle()
        doubleExposureFirstFrame = null
        _uiState.update { it.copy(doubleExposureFirstReady = false) }
    }

    fun navigate(route: Route) {
        if (route == Route.GALLERY) refreshMediaLibrary()
        if (route == Route.DEVICE_SUPPORT) checkThermalAndStorage()
        _uiState.update { it.copy(route = route, showMoreDrawer = false, showModeEditor = false) }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        return when {
            state.showModeEditor -> {
                _uiState.update { it.copy(showModeEditor = false) }
                true
            }
            state.showMoreDrawer -> {
                _uiState.update { it.copy(showMoreDrawer = false) }
                true
            }
            state.route == Route.ADVANCED_VIDEO -> {
                _uiState.update { it.copy(route = Route.SETTINGS) }
                true
            }
            state.route == Route.DEVICE_SUPPORT -> {
                _uiState.update { it.copy(route = Route.SETTINGS) }
                true
            }
            state.route != Route.CAMERA -> {
                _uiState.update { it.copy(route = Route.CAMERA) }
                true
            }
            else -> false
        }
    }

    fun selectMode(mode: CameraMode) {
        if (mode != CameraMode.DOUBLE_EXPOSURE) {
            doubleExposureFirstFrame?.recycle()
            doubleExposureFirstFrame = null
        }
        _uiState.update {
            it.copy(
                currentMode = mode,
                showMoreDrawer = false,
                showModeEditor = false,
                showFilterStrip = false,
                doubleExposureFirstReady = false,
                proState = if (mode.isPro) it.proState else ProManualState()
            )
        }
        viewModelScope.launch {
            settingsRepo.update { it.copy(lastModeId = mode.id) }
        }
    }

    fun toggleMoreDrawer(show: Boolean) {
        _uiState.update { it.copy(showMoreDrawer = show, showModeEditor = if (!show) false else it.showModeEditor) }
    }

    fun toggleModeEditor(show: Boolean) {
        _uiState.update { it.copy(showModeEditor = show) }
    }

    fun toggleFilterStrip() {
        _uiState.update { it.copy(showFilterStrip = !it.showFilterStrip) }
    }

    fun selectFilter(preset: ColorFilterPreset) {
        _uiState.update { it.copy(selectedFilter = preset) }
    }

    fun cycleFlash() {
        _uiState.update {
            val next = when (it.flash) {
                FlashOption.OFF -> if (it.currentMode.isVideo) FlashOption.TORCH else FlashOption.AUTO
                FlashOption.AUTO -> FlashOption.ON
                FlashOption.ON -> FlashOption.TORCH
                FlashOption.TORCH -> FlashOption.OFF
            }
            it.copy(flash = next)
        }
    }

    fun cycleTimer() {
        _uiState.update { it.copy(timer = it.timer.next()) }
    }

    fun setTimerCountdown(seconds: Int) {
        _uiState.update { it.copy(timerCountdownSec = seconds) }
    }

    fun cycleAspectRatio() {
        _uiState.update { it.copy(aspectRatio = it.aspectRatio.next()) }
    }

    fun cycleVideoResolution() {
        val options = _capabilities.value.backVideoOptions
        if (options.isEmpty()) return
        _uiState.update { state ->
            val idx = options.indexOfFirst { it.id == state.selectedVideoOption?.id }
            val next = options[(idx + 1) % options.size]
            state.copy(selectedVideoOption = next)
        }
    }

    fun switchCamera() {
        _uiState.update {
            it.copy(
                useFrontCamera = !it.useFrontCamera,
                zoomRatio = 1.0f,
                focusPointNorm = null,
                afAeLocked = false,
                flipRotationCount = it.flipRotationCount + 1
            )
        }
    }

    fun setZoomRatio(ratio: Float) {
        val maxZ = if (_uiState.value.useFrontCamera) 4f else {
            _capabilities.value.lenses.firstOrNull { !it.isFront }?.maxZoom ?: 8f
        }
        val minZ = if (_uiState.value.useFrontCamera) 1f else {
            _capabilities.value.lenses.firstOrNull { !it.isFront }?.minZoom ?: 1f
        }
        _uiState.update { it.copy(zoomRatio = ratio.coerceIn(minZ, maxZ)) }
    }

    fun setFocusReticle(point: Pair<Float, Float>?, locked: Boolean) {
        _uiState.update { it.copy(focusPointNorm = point, afAeLocked = locked) }
    }

    fun setFoodFocus(point: Pair<Float, Float>) {
        _uiState.update {
            it.copy(foodFocusNorm = point.first.coerceIn(0.15f, 0.85f) to point.second.coerceIn(0.15f, 0.85f))
        }
    }

    fun updateLevel(degrees: Float, isLevel: Boolean) {
        _uiState.update { it.copy(rollDegrees = degrees, isLevel = isLevel) }
    }

    fun updateHistogram(bins: FloatArray, hint: String?) {
        _uiState.update { it.copy(histogramBins = bins, sceneHint = hint) }
    }

    fun updateAudioLevels(left: Float, right: Float) {
        _uiState.update { it.copy(audioLeft = left, audioRight = right) }
    }

    fun setCameraReady(ready: Boolean, error: String? = null) {
        _uiState.update { it.copy(cameraReady = ready, cameraError = error) }
    }

    fun triggerShutterFlash() {
        _uiState.update { it.copy(shutterFlashTick = it.shutterFlashTick + 1) }
    }

    fun setCapturing(capturing: Boolean, status: String? = null) {
        _uiState.update { it.copy(isCapturing = capturing, captureStatusText = status) }
    }

    fun setRecordingState(recording: Boolean, paused: Boolean = false, durationSec: Long = 0L) {
        _uiState.update {
            it.copy(
                isRecording = recording,
                isPaused = paused,
                recordingDurationSec = durationSec
            )
        }
    }

    fun setActiveProParam(param: ProParam?) {
        _uiState.update {
            val next = if (it.proState.activeParam == param) null else param
            it.copy(proState = it.proState.copy(activeParam = next))
        }
    }

    fun updateProIso(iso: Int?) {
        _uiState.update { it.copy(proState = it.proState.copy(iso = iso)) }
    }

    fun updateProShutter(ns: Long?) {
        _uiState.update { it.copy(proState = it.proState.copy(shutterSpeedNs = ns)) }
    }

    fun updateProEv(evIndex: Int) {
        val range = _capabilities.value.backEvRange
        _uiState.update {
            it.copy(proState = it.proState.copy(evIndex = evIndex.coerceIn(range.first, range.second)))
        }
    }

    fun updateProFocus(distance: Float?) {
        _uiState.update { it.copy(proState = it.proState.copy(focusDistance = distance)) }
    }

    fun updateProWb(kelvin: Int?) {
        _uiState.update { it.copy(proState = it.proState.copy(wbKelvin = kelvin)) }
    }

    fun cycleMetering() {
        _uiState.update {
            val entries = MeteringMode.entries
            val next = entries[(it.proState.metering.ordinal + 1) % entries.size]
            it.copy(proState = it.proState.copy(metering = next))
        }
    }

    fun setToast(message: String?) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun buildWatermarkText(): String {
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        return "BitCam · $date"
    }

    fun setDoubleExposureFirst(bitmap: Bitmap) {
        doubleExposureFirstFrame?.recycle()
        doubleExposureFirstFrame = bitmap
        _uiState.update { it.copy(doubleExposureFirstReady = true) }
        setToast("Base frame saved · Take second shot")
    }

    fun consumeDoubleExposureFirst(): Bitmap? {
        val bmp = doubleExposureFirstFrame
        doubleExposureFirstFrame = null
        _uiState.update { it.copy(doubleExposureFirstReady = false) }
        return bmp
    }

    fun onMediaSaved(uri: Uri, thumbnail: Bitmap?) {
        _uiState.update {
            it.copy(lastThumbnail = thumbnail ?: it.lastThumbnail)
        }
        refreshMediaLibrary()
    }

    fun selectGalleryIndex(index: Int) {
        _uiState.update { it.copy(selectedGalleryIndex = index.coerceAtLeast(0)) }
    }

    fun deleteGalleryItem(item: CapturedMediaItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = MediaStoreHelper.deleteMedia(getApplication(), item.uriString.toUri())
            withContext(Dispatchers.Main) {
                if (ok) {
                    setToast("Deleted")
                    refreshMediaLibrary()
                } else {
                    setToast("Could not delete item")
                }
            }
        }
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        viewModelScope.launch {
            settingsRepo.update(transform)
        }
    }

    fun resetSettings() {
        viewModelScope.launch {
            settingsRepo.resetAll()
            _uiState.update {
                it.copy(
                    flash = FlashOption.OFF,
                    timer = TimerOption.OFF,
                    aspectRatio = AspectRatioOption.RATIO_3_4,
                    selectedFilter = ColorFilterPreset.NONE,
                    proState = ProManualState()
                )
            }
            setToast("Settings reset to defaults")
        }
    }

    fun toggleCarouselPin(modeId: String) {
        viewModelScope.launch {
            settingsRepo.update { current ->
                val list = current.carouselModeIds.toMutableList()
                if (list.contains(modeId)) {
                    if (list.size > 1) list.remove(modeId)
                } else if (list.size < 5) {
                    list.add(modeId)
                }
                current.copy(carouselModeIds = list)
            }
        }
    }

    fun moveCarouselMode(modeId: String, delta: Int) {
        viewModelScope.launch {
            settingsRepo.update { current ->
                val list = current.carouselModeIds.toMutableList()
                val idx = list.indexOf(modeId)
                if (idx == -1) return@update current
                val target = (idx + delta).coerceIn(0, list.lastIndex)
                if (idx != target) {
                    val item = list.removeAt(idx)
                    list.add(target, item)
                }
                current.copy(carouselModeIds = list)
            }
        }
    }

    override fun onCleared() {
        doubleExposureFirstFrame?.recycle()
        doubleExposureFirstFrame = null
        super.onCleared()
    }
}
