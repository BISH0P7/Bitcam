package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Build
import com.example.model.CameraLensInfo
import com.example.model.CameraMode
import com.example.model.DeviceCapabilities
import com.example.model.LensChip
import com.example.model.ModeSupportStatus
import com.example.model.VideoResolutionOption
import kotlin.math.roundToInt

/**
 * Inspects real CameraCharacteristics for every camera on the device.
 * Runs off the main thread on startup so launch remains instantaneous on low-end hardware.
 */
object CameraHardwareProbe {

    fun probe(context: Context): DeviceCapabilities {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return DeviceCapabilities(
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                probed = true
            )

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true

        val lenses = mutableListOf<CameraLensInfo>()
        val rawBackFocalList = mutableListOf<Pair<String, Float>>()

        val cameraIds = try {
            manager.cameraIdList
        } catch (_: Exception) {
            emptyArray()
        }

        for (id in cameraIds) {
            val chars = try {
                manager.getCameraCharacteristics(id)
            } catch (_: Exception) {
                continue
            }

            val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: continue
            val isFront = facing == CameraCharacteristics.LENS_FACING_FRONT
            if (!isFront && facing != CameraCharacteristics.LENS_FACING_BACK) continue

            val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
            val supportsManualSensor = caps.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
            val supportsManualPost = caps.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING)
            val supportsRaw = caps.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW)
            val supportsHighSpeed = caps.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO)

            val hwLevel = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
                else -> "UNKNOWN"
            }

            val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            val focalMm = focalLengths?.firstOrNull() ?: 4.0f
            val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            val aperture = apertures?.firstOrNull()

            val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION) ?: IntArray(0)
            val supportsOis = oisModes.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON)

            val eisModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES) ?: IntArray(0)
            val supportsEis = eisModes.contains(CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON)

            val toneMapModes = chars.get(CameraCharacteristics.TONEMAP_AVAILABLE_TONE_MAP_MODES) ?: IntArray(0)
            val supportsFlatCurve = toneMapModes.contains(CameraMetadata.TONEMAP_MODE_CONTRAST_CURVE) && supportsManualPost

            val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val minFocusDist = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f

            val evRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
            val evStepRat = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
            val evStep = evStepRat?.toFloat() ?: (1f / 3f)

            val streamConfig = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val jpegSizes = streamConfig?.getOutputSizes(ImageFormat.JPEG).orEmpty()
            val maxPixels = jpegSizes.maxOfOrNull { it.width.toLong() * it.height.toLong() } ?: 12_000_000L
            val maxMp = (maxPixels / 1_000_000.0).roundToInt().coerceAtLeast(1)

            val videoSizes = buildVideoOptions(chars)
            val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
            val maxFps = fpsRanges.maxOfOrNull { it.upper } ?: 30
            val highSpeedFps = buildList {
                if (supportsHighSpeed && streamConfig != null) {
                    val hsRanges = try {
                        streamConfig.highSpeedVideoFpsRanges
                    } catch (_: Exception) {
                        emptyArray()
                    }
                    hsRanges.map { it.upper }.filter { it >= 60 }.distinct().sorted().forEach { add(it) }
                }
            }

            val maxZoom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.upper
                    ?: chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4f
            } else {
                chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4f
            }
            val minZoom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.lower ?: 1f
            } else {
                1f
            }

            lenses.add(
                CameraLensInfo(
                    id = id,
                    isFront = isFront,
                    label = if (isFront) "Front $id" else "Rear $id",
                    focalLengthMm = focalMm,
                    aperture = aperture,
                    hardwareLevelName = hwLevel,
                    supportsManualSensor = supportsManualSensor,
                    supportsManualPostProcessing = supportsManualPost,
                    supportsRaw = supportsRaw,
                    supportsOis = supportsOis,
                    supportsEis = supportsEis,
                    supportsFlatCurve = supportsFlatCurve,
                    supportsHighSpeedFps = highSpeedFps.isNotEmpty(),
                    maxFps = maxFps,
                    isoMin = isoRange?.lower,
                    isoMax = isoRange?.upper,
                    exposureMinNs = expRange?.lower,
                    exposureMaxNs = expRange?.upper,
                    minFocusDistance = minFocusDist,
                    evMin = evRange?.lower ?: -6,
                    evMax = evRange?.upper ?: 6,
                    evStep = evStep,
                    maxPhotoMegapixels = maxMp,
                    videoSizes = videoSizes,
                    highSpeedFpsList = highSpeedFps,
                    maxZoom = maxZoom,
                    minZoom = minZoom
                )
            )
            if (!isFront) rawBackFocalList.add(id to focalMm)
        }

        val backLenses = lenses.filter { !it.isFront }
        val primaryBack = backLenses.firstOrNull()
        val backLensChips = buildLensChips(backLenses)

        val concurrentIds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                manager.concurrentCameraIds.isNotEmpty()
            } catch (_: Exception) {
                false
            }
        } else false

        val supportsHdr10 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            primaryBack != null && try {
                val chars = manager.getCameraCharacteristics(primaryBack.id)
                val profiles = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES)
                profiles?.supportedProfiles?.contains(
                    android.hardware.camera2.params.DynamicRangeProfiles.HLG10
                ) == true
            } catch (_: Exception) {
                false
            }
        } else false

        val supportsHeic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            primaryBack != null && try {
                val chars = manager.getCameraCharacteristics(primaryBack.id)
                val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                map?.getOutputSizes(ImageFormat.HEIC)?.isNotEmpty() == true
            } catch (_: Exception) {
                false
            }
        } else false

        val supportsHevc = try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) }
            }
        } catch (_: Exception) {
            false
        }

        val modeSupport = buildModeSupport(primaryBack, supportsHevc)

        return DeviceCapabilities(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            lenses = lenses,
            backLensChips = backLensChips,
            supportsConcurrentCameras = concurrentIds,
            supportsHdr10BitVideo = supportsHdr10,
            supportsHeicOutput = supportsHeic,
            supportsHevcEncode = supportsHevc,
            isLowRamDevice = isLowRam,
            modeSupport = modeSupport,
            backHasManualSensor = primaryBack?.supportsManualSensor == true,
            backHasRaw = primaryBack?.supportsRaw == true,
            backHasFlatCurve = primaryBack?.supportsFlatCurve == true,
            backHasOis = primaryBack?.supportsOis == true,
            backHasEis = primaryBack?.supportsEis == true,
            backIsoRange = if (primaryBack?.isoMin != null && primaryBack.isoMax != null) {
                primaryBack.isoMin to primaryBack.isoMax
            } else null,
            backExposureRangeNs = if (primaryBack?.exposureMinNs != null && primaryBack.exposureMaxNs != null) {
                primaryBack.exposureMinNs to primaryBack.exposureMaxNs
            } else null,
            backMinFocusDistance = primaryBack?.minFocusDistance ?: 0f,
            backEvRange = if (primaryBack != null) primaryBack.evMin to primaryBack.evMax else -6 to 6,
            backEvStep = primaryBack?.evStep ?: (1f / 3f),
            backVideoOptions = primaryBack?.videoSizes ?: defaultVideoOptions(),
            backMaxPhotoMp = primaryBack?.maxPhotoMegapixels ?: 12,
            backAperture = primaryBack?.aperture,
            probed = true
        )
    }

    private fun buildLensChips(backLenses: List<CameraLensInfo>): List<LensChip> {
        val primary = backLenses.firstOrNull() ?: return emptyList()
        val chips = mutableListOf<LensChip>()
        if (primary.minZoom < 0.85f) {
            chips.add(
                LensChip(
                    cameraId = primary.id,
                    label = "UW",
                    zoomRatio = primary.minZoom.coerceAtLeast(0.5f),
                    focalLengthMm = primary.focalLengthMm * primary.minZoom,
                    aperture = primary.aperture,
                    isFront = false
                )
            )
        }
        chips.add(
            LensChip(
                cameraId = primary.id,
                label = "W",
                zoomRatio = 1.0f,
                focalLengthMm = primary.focalLengthMm,
                aperture = primary.aperture,
                isFront = false
            )
        )
        if (primary.maxZoom >= 2.0f) {
            chips.add(
                LensChip(
                    cameraId = primary.id,
                    label = "2x",
                    zoomRatio = 2.0f,
                    focalLengthMm = primary.focalLengthMm * 2f,
                    aperture = primary.aperture,
                    isFront = false
                )
            )
        }
        if (primary.maxZoom >= 3.0f) {
            chips.add(
                LensChip(
                    cameraId = primary.id,
                    label = "3x",
                    zoomRatio = 3.0f,
                    focalLengthMm = primary.focalLengthMm * 3f,
                    aperture = primary.aperture,
                    isFront = false
                )
            )
        }
        if (primary.maxZoom >= 5.0f && chips.size < 4) {
            chips.add(
                LensChip(
                    cameraId = primary.id,
                    label = "5x",
                    zoomRatio = 5.0f,
                    focalLengthMm = primary.focalLengthMm * 5f,
                    aperture = primary.aperture,
                    isFront = false
                )
            )
        }
        return chips
    }

    private fun buildVideoOptions(chars: CameraCharacteristics): List<VideoResolutionOption> {
        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return defaultVideoOptions()
        val videoSizes = try {
            map.getOutputSizes(MediaRecorder::class.java).orEmpty()
        } catch (_: Exception) {
            emptyArray()
        }
        val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
        val has60 = fpsRanges.any { it.upper >= 60 }

        val candidates = listOf(
            Triple("HD", 1280, 720),
            Triple("FHD", 1920, 1080),
            Triple("UHD", 3840, 2160)
        )
        val out = mutableListOf<VideoResolutionOption>()
        for ((name, w, h) in candidates) {
            val supported = videoSizes.any { (it.width == w && it.height == h) || (it.width == h && it.height == w) }
            if (supported) {
                out.add(VideoResolutionOption("${name}_30", "$name 30", w, h, 30))
                if (has60 && w <= 3840) {
                    out.add(VideoResolutionOption("${name}_60", "$name 60", w, h, 60))
                }
            }
        }
        return if (out.isEmpty()) defaultVideoOptions() else out
    }

    private fun defaultVideoOptions(): List<VideoResolutionOption> = listOf(
        VideoResolutionOption("HD_30", "HD 30", 1280, 720, 30),
        VideoResolutionOption("FHD_30", "FHD 30", 1920, 1080, 30)
    )

    private fun buildModeSupport(primaryBack: CameraLensInfo?, supportsHevc: Boolean): List<ModeSupportStatus> {
        val hasCamera = primaryBack != null
        val manual = primaryBack?.supportsManualSensor == true
        val raw = primaryBack?.supportsRaw == true
        val hs = primaryBack?.supportsHighSpeedFps == true
        val focus = (primaryBack?.minFocusDistance ?: 0f) > 0f

        return CameraMode.entries.map { mode ->
            when (mode) {
                CameraMode.PHOTO,
                CameraMode.PORTRAIT,
                CameraMode.VIDEO,
                CameraMode.NIGHT,
                CameraMode.FOOD,
                CameraMode.HYPERLAPSE,
                CameraMode.TIMELAPSE,
                CameraMode.PIXEL_RETRO,
                CameraMode.SPORT,
                CameraMode.DOCUMENT,
                CameraMode.DOUBLE_EXPOSURE -> ModeSupportStatus(
                    mode = mode,
                    supported = hasCamera,
                    reason = if (hasCamera) "Supported on this device" else "No rear camera detected"
                )

                CameraMode.PRO,
                CameraMode.PRO_VIDEO -> ModeSupportStatus(
                    mode = mode,
                    supported = hasCamera,
                    reason = if (manual) {
                        "Full manual sensor control (ISO, Shutter, Focus, EV, WB)"
                    } else {
                        "Partial support: EV & WB available; device lacks MANUAL_SENSOR capability"
                    }
                )

                CameraMode.EXPERT_RAW -> ModeSupportStatus(
                    mode = mode,
                    supported = raw,
                    reason = if (raw) {
                        "RAW DNG capability exposed by camera HAL"
                    } else {
                        "Hidden: camera HAL does not expose REQUEST_AVAILABLE_CAPABILITIES_RAW"
                    }
                )

                CameraMode.SLOW_MOTION -> ModeSupportStatus(
                    mode = mode,
                    supported = hs || (primaryBack?.maxFps ?: 30) >= 60,
                    reason = when {
                        hs -> "High-speed sensor rates: ${primaryBack?.highSpeedFpsList?.joinToString { "${it}fps" }}"
                        (primaryBack?.maxFps ?: 30) >= 60 -> "60fps slow-motion capture supported"
                        else -> "Hidden: sensor only reports standard 30fps capture"
                    }
                )

                CameraMode.MACRO -> ModeSupportStatus(
                    mode = mode,
                    supported = focus,
                    reason = if (focus) {
                        "Close focus supported (min distance diopters: %.1f)".format(primaryBack?.minFocusDistance ?: 0f)
                    } else {
                        "Hidden: fixed-focus lens detected"
                    }
                )
            }
        }
    }
}
