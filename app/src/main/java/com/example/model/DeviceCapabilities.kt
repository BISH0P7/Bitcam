package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class CameraLensInfo(
    val id: String,
    val isFront: Boolean,
    val label: String,
    val focalLengthMm: Float,
    val aperture: Float?,
    val hardwareLevelName: String,
    val supportsManualSensor: Boolean,
    val supportsManualPostProcessing: Boolean,
    val supportsRaw: Boolean,
    val supportsOis: Boolean,
    val supportsEis: Boolean,
    val supportsFlatCurve: Boolean,
    val supportsHighSpeedFps: Boolean,
    val maxFps: Int,
    val isoMin: Int?,
    val isoMax: Int?,
    val exposureMinNs: Long?,
    val exposureMaxNs: Long?,
    val minFocusDistance: Float,
    val evMin: Int,
    val evMax: Int,
    val evStep: Float,
    val maxPhotoMegapixels: Int,
    val videoSizes: List<VideoResolutionOption>,
    val highSpeedFpsList: List<Int>,
    val maxZoom: Float,
    val minZoom: Float
)

@Immutable
data class ModeSupportStatus(
    val mode: CameraMode,
    val supported: Boolean,
    val reason: String
)

@Immutable
data class DeviceCapabilities(
    val deviceModel: String = "",
    val androidVersion: String = "",
    val lenses: List<CameraLensInfo> = emptyList(),
    val backLensChips: List<LensChip> = emptyList(),
    val supportsConcurrentCameras: Boolean = false,
    val supportsHdr10BitVideo: Boolean = false,
    val supportsHeicOutput: Boolean = false,
    val supportsHevcEncode: Boolean = true,
    val isLowRamDevice: Boolean = false,
    val modeSupport: List<ModeSupportStatus> = emptyList(),
    val backHasManualSensor: Boolean = false,
    val backHasRaw: Boolean = false,
    val backHasFlatCurve: Boolean = false,
    val backHasOis: Boolean = false,
    val backHasEis: Boolean = false,
    val backIsoRange: Pair<Int, Int>? = null,
    val backExposureRangeNs: Pair<Long, Long>? = null,
    val backMinFocusDistance: Float = 0f,
    val backEvRange: Pair<Int, Int> = -6 to 6,
    val backEvStep: Float = 1f / 3f,
    val backVideoOptions: List<VideoResolutionOption> = emptyList(),
    val backMaxPhotoMp: Int = 12,
    val backAperture: Float? = null,
    val probed: Boolean = false
) {
    fun isModeSupported(mode: CameraMode): Boolean {
        val status = modeSupport.firstOrNull { it.mode == mode }
        return status?.supported ?: true
    }
}
