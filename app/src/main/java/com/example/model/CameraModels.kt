package com.example.model

import androidx.compose.runtime.Immutable

enum class CameraMode(
    val id: String,
    val label: String,
    val isVideo: Boolean = false,
    val isPro: Boolean = false,
    val defaultInCarousel: Boolean = false
) {
    PORTRAIT("portrait", "PORTRAIT", defaultInCarousel = true),
    PHOTO("photo", "PHOTO", defaultInCarousel = true),
    VIDEO("video", "VIDEO", isVideo = true, defaultInCarousel = true),
    PRO("pro", "PRO", isPro = true),
    PRO_VIDEO("pro_video", "PRO VIDEO", isVideo = true, isPro = true),
    NIGHT("night", "NIGHT"),
    FOOD("food", "FOOD"),
    EXPERT_RAW("expert_raw", "EXPERT RAW", isPro = true),
    SLOW_MOTION("slow_motion", "SLOW MOTION", isVideo = true),
    HYPERLAPSE("hyperlapse", "HYPERLAPSE", isVideo = true),
    TIMELAPSE("timelapse", "TIME-LAPSE", isVideo = true),
    PIXEL_RETRO("pixel_retro", "PIXEL RETRO"),
    MACRO("macro", "MACRO"),
    SPORT("sport", "SPORT"),
    DOCUMENT("document", "DOCUMENT"),
    DOUBLE_EXPOSURE("double_exposure", "DOUBLE EXP");

    companion object {
        fun fromId(id: String): CameraMode = entries.firstOrNull { it.id == id } ?: PHOTO
    }
}

enum class FlashOption(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On"),
    TORCH("Torch")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    TWO(2, "2s"),
    FIVE(5, "5s"),
    TEN(10, "10s");

    fun next(): TimerOption = when (this) {
        OFF -> TWO
        TWO -> FIVE
        FIVE -> TEN
        TEN -> OFF
    }
}

enum class AspectRatioOption(val label: String, val ratioValue: Float) {
    RATIO_3_4("3:4", 3f / 4f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_1_1("1:1", 1f),
    FULL("FULL", 0f);

    fun next(): AspectRatioOption = entries[(ordinal + 1) % entries.size]
}

enum class ColorFilterPreset(val label: String) {
    NONE("Original"),
    WARM("Warm"),
    COOL("Cool"),
    BW("Mono"),
    HIGH_CONTRAST("Punch"),
    VINTAGE("Film"),
    PIXEL_MONO("Pixel 4-bit")
}

enum class MeteringMode(val label: String) {
    MATRIX("Matrix"),
    CENTER("Center"),
    SPOT("Spot")
}

enum class ProParam(val shortLabel: String) {
    ISO("ISO"),
    SPEED("SPEED"),
    EV("EV"),
    FOCUS("FOCUS"),
    WB("WB")
}

enum class ShutterSwipeAction(val label: String) {
    BURST("Take burst shot"),
    GIF("Save retro sequence"),
    NONE("Off")
}

enum class VolumeKeyAction(val label: String) {
    CAPTURE("Take picture or record"),
    ZOOM("Zoom in/out"),
    VOLUME("System volume")
}

enum class VideoCodecOption(val label: String) {
    H264("H.264 (most compatible)"),
    HEVC("HEVC (high efficiency)")
}

enum class Route {
    CAMERA,
    SETTINGS,
    ADVANCED_VIDEO,
    DEVICE_SUPPORT,
    GALLERY
}

@Immutable
data class ProManualState(
    val iso: Int? = null, // null = AUTO
    val shutterSpeedNs: Long? = null, // null = AUTO
    val evIndex: Int = 0,
    val focusDistance: Float? = null, // null = AF
    val wbKelvin: Int? = null, // null = AWB
    val metering: MeteringMode = MeteringMode.MATRIX,
    val activeParam: ProParam? = null
)

@Immutable
data class LensChip(
    val cameraId: String,
    val label: String,
    val zoomRatio: Float,
    val focalLengthMm: Float,
    val aperture: Float?,
    val isFront: Boolean
)

@Immutable
data class VideoResolutionOption(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
    val fps: Int
)

@Immutable
data class SettingsState(
    // Smart
    val sceneDetection: Boolean = true,
    val shotSuggestions: Boolean = false,
    // Photos
    val autoHdr: Boolean = true,
    val heifFormat: Boolean = false,
    val shutterSwipeAction: ShutterSwipeAction = ShutterSwipeAction.BURST,
    val watermark: Boolean = false,
    // Videos
    val videoCodec: VideoCodecOption = VideoCodecOption.H264,
    val highBitrateVideo: Boolean = false,
    val videoStabilization: Boolean = true,
    val hdr10Bit: Boolean = false,
    val flatProfile: Boolean = false,
    val flatPreviewLut: Boolean = true,
    val keepAudioPlaying: Boolean = true,
    // General
    val gridEnabled: Boolean = true,
    val levelEnabled: Boolean = true,
    val histogramEnabled: Boolean = false,
    val locationTags: Boolean = false,
    val saveSelfieAsPreviewed: Boolean = false,
    val swipeToSwitchCamera: Boolean = true,
    val volumeKeyAction: VolumeKeyAction = VolumeKeyAction.CAPTURE,
    val keepSettingsOnExit: Boolean = false,
    val lastModeId: String = CameraMode.PHOTO.id,
    val carouselModeIds: List<String> = listOf(
        CameraMode.PORTRAIT.id,
        CameraMode.PHOTO.id,
        CameraMode.VIDEO.id
    ),
    // Extra mode tuning
    val portraitBlurStrength: Float = 0.55f,
    val foodWarmth: Float = 0.35f,
    val timelapseIntervalSec: Int = 2,
    val pixelRetroScale: Int = 160
)

@Immutable
data class CapturedMediaItem(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val isVideo: Boolean
)
