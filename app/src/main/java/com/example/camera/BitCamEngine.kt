package com.example.camera

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.TonemapCurve
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.MediaStoreHelper
import com.example.model.AspectRatioOption
import com.example.model.CameraMode
import com.example.model.FlashOption
import com.example.model.ProManualState
import com.example.model.SettingsState
import com.example.model.VideoResolutionOption
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Lightweight CameraX + Camera2Interop engine.
 * Single dedicated single-thread executor for analysis to keep CPU & RAM footprint tiny.
 */
class BitCamEngine(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var previewUseCase: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var activeRecording: Recording? = null
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    @OptIn(ExperimentalCamera2Interop::class)
    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        useFront: Boolean,
        aspectRatio: AspectRatioOption,
        flash: FlashOption,
        settings: SettingsState,
        videoOption: VideoResolutionOption?,
        enableAnalyzer: Boolean,
        supportsFlatCurve: Boolean,
        supportsHdr10: Boolean,
        onHistogram: (FloatArray, String?) -> Unit,
        onReady: () -> Unit,
        onError: (String) -> Unit
    ) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                provider.unbindAll()

                val selector = if (useFront && provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val targetRatio = when (aspectRatio) {
                    AspectRatioOption.RATIO_9_16, AspectRatioOption.FULL -> AspectRatio.RATIO_16_9
                    else -> AspectRatio.RATIO_4_3
                }

                val resSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(
                        AspectRatioStrategy(targetRatio, AspectRatioStrategy.FALLBACK_RULE_AUTO)
                    )
                    .build()

                val previewBuilder = Preview.Builder()
                    .setResolutionSelector(resSelector)

                val previewInterop = Camera2Interop.Extender(previewBuilder)
                if (mode.isVideo && settings.videoStabilization) {
                    previewInterop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                    )
                }
                if (settings.flatProfile && supportsFlatCurve) {
                    applyFlatToneCurve(previewInterop)
                }

                val preview = previewBuilder.build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                previewUseCase = preview

                val captureMode = when {
                    mode == CameraMode.SPORT -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                    mode == CameraMode.NIGHT -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                    else -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                }

                val imageCaptureBuilder = ImageCapture.Builder()
                    .setCaptureMode(captureMode)
                    .setResolutionSelector(resSelector)
                    .setFlashMode(
                        when (flash) {
                            FlashOption.ON -> ImageCapture.FLASH_MODE_ON
                            FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
                            else -> ImageCapture.FLASH_MODE_OFF
                        }
                    )
                if (mode == CameraMode.EXPERT_RAW || mode == CameraMode.NIGHT) {
                    val capInterop = Camera2Interop.Extender(imageCaptureBuilder)
                    capInterop.setCaptureRequestOption(
                        CaptureRequest.NOISE_REDUCTION_MODE,
                        CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY
                    )
                }
                val imgCap = imageCaptureBuilder.build()
                imageCapture = imgCap

                // Bind optional ImageAnalysis ONLY when histogram/scene hints active to save battery
                val analysis = if (enableAnalyzer) {
                    ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setResolutionSelector(
                            ResolutionSelector.Builder()
                                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                                .build()
                        )
                        .build()
                        .also { it.setAnalyzer(analysisExecutor, FrameAnalyzer(onHistogram)) }
                } else null
                imageAnalysis = analysis

                camera = if (mode.isVideo) {
                    val quality = when {
                        videoOption?.height == 2160 -> Quality.UHD
                        videoOption?.height == 1080 -> Quality.FHD
                        videoOption?.height == 720 -> Quality.HD
                        else -> Quality.FHD
                    }
                    val qualitySelector = QualitySelector.from(
                        quality,
                        FallbackStrategy.higherQualityOrLowerThan(Quality.HD)
                    )
                    val recorderBuilder = Recorder.Builder()
                        .setQualitySelector(qualitySelector)
                    if (settings.highBitrateVideo) {
                        recorderBuilder.setTargetVideoEncodingBitRate(
                            when (quality) {
                                Quality.UHD -> 45_000_000
                                Quality.FHD -> 20_000_000
                                else -> 10_000_000
                            }
                        )
                    }
                    val recorder = recorderBuilder.build()
                    val vcBuilder = VideoCapture.Builder(recorder)
                    if (settings.hdr10Bit && supportsHdr10 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        vcBuilder.setDynamicRange(DynamicRange.HLG_10_BIT)
                    }
                    if (videoOption != null && videoOption.fps >= 60) {
                        vcBuilder.setTargetFrameRate(Range(videoOption.fps, videoOption.fps))
                    }
                    val vc = vcBuilder.build()
                    videoCapture = vc

                    try {
                        val useCases = listOfNotNull(preview, vc, imgCap, analysis)
                        provider.bindToLifecycle(lifecycleOwner, selector, *useCases.toTypedArray())
                    } catch (_: Exception) {
                        // Low-end hardware fallback: bind Preview + VideoCapture only
                        imageCapture = null
                        imageAnalysis = null
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                    }
                } else {
                    videoCapture = null
                    try {
                        val useCases = listOfNotNull(preview, imgCap, analysis)
                        provider.bindToLifecycle(lifecycleOwner, selector, *useCases.toTypedArray())
                    } catch (_: Exception) {
                        imageAnalysis = null
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imgCap)
                    }
                }

                camera?.cameraControl?.enableTorch(flash == FlashOption.TORCH)
                onReady()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Failed to initialize camera")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyFlatToneCurve(extender: Camera2Interop.Extender<*>) {
        // Gentle flat log-like tone curve for post color grading
        val points = floatArrayOf(
            0.0f, 0.06f,
            0.25f, 0.32f,
            0.50f, 0.56f,
            0.75f, 0.76f,
            1.0f, 0.94f
        )
        val curve = TonemapCurve(points, points, points)
        extender.setCaptureRequestOption(CaptureRequest.TONEMAP_MODE, CaptureRequest.TONEMAP_MODE_CONTRAST_CURVE)
        extender.setCaptureRequestOption(CaptureRequest.TONEMAP_CURVE, curve)
    }

    fun setZoomRatio(ratio: Float) {
        try {
            camera?.cameraControl?.setZoomRatio(ratio)
        } catch (_: Exception) {
        }
    }

    fun setTorch(enabled: Boolean) {
        try {
            camera?.cameraControl?.enableTorch(enabled)
        } catch (_: Exception) {
        }
    }

    fun setFlashMode(flash: FlashOption) {
        imageCapture?.flashMode = when (flash) {
            FlashOption.ON -> ImageCapture.FLASH_MODE_ON
            FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
        setTorch(flash == FlashOption.TORCH)
    }

    fun focusAt(previewView: PreviewView, x: Float, y: Float, lockAfAe: Boolean) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val flags = if (lockAfAe) {
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        } else {
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        }
        val actionBuilder = FocusMeteringAction.Builder(point, flags)
        if (lockAfAe) {
            actionBuilder.disableAutoCancel()
        } else {
            actionBuilder.setAutoCancelDuration(4, TimeUnit.SECONDS)
        }
        try {
            cam.cameraControl.startFocusAndMetering(actionBuilder.build())
        } catch (_: Exception) {
        }
    }

    fun setExposureCompensation(evIndex: Int) {
        try {
            camera?.cameraControl?.setExposureCompensationIndex(evIndex)
        } catch (_: Exception) {
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyProControls(pro: ProManualState, supportsManualSensor: Boolean) {
        val cam = camera ?: return
        try {
            cam.cameraControl.setExposureCompensationIndex(pro.evIndex)
            val c2 = Camera2CameraControl.from(cam.cameraControl)
            val opts = CaptureRequestOptions.Builder()

            if (supportsManualSensor && (pro.iso != null || pro.shutterSpeedNs != null)) {
                opts.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                pro.iso?.let {
                    opts.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, it)
                }
                pro.shutterSpeedNs?.let {
                    opts.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, it)
                }
            } else {
                opts.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            }

            if (pro.focusDistance != null) {
                opts.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                opts.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, pro.focusDistance)
            } else {
                opts.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
            }

            if (pro.wbKelvin != null) {
                val awbPreset = when {
                    pro.wbKelvin <= 3200 -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
                    pro.wbKelvin <= 4200 -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
                    pro.wbKelvin <= 5600 -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
                    else -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
                }
                opts.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbPreset)
            } else {
                opts.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
            }

            c2.setCaptureRequestOptions(opts.build())
        } catch (_: Exception) {
        }
    }

    suspend fun captureJpegBytes(): ByteArray? = suspendCancellableCoroutine { cont ->
        val cap = imageCapture
        if (cap == null) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        try {
            cap.takePicture(
                analysisExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bytes = try {
                            val buf = image.planes[0].buffer
                            val arr = ByteArray(buf.remaining())
                            buf.get(arr)
                            arr
                        } catch (_: Exception) {
                            null
                        } finally {
                            image.close()
                        }
                        if (cont.isActive) cont.resume(bytes)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            )
        } catch (_: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        hasAudioPermission: Boolean,
        onStarted: () -> Unit,
        onProgress: (durationSec: Long, audioAmplitude: Float) -> Unit,
        onPausedState: (Boolean) -> Unit,
        onFinalized: (uriString: String?, errorMessage: String?) -> Unit
    ): Boolean {
        val vc = videoCapture ?: return false
        val fileName = MediaStoreHelper.newPhotoFileName("VID", "mp4")
        val contentValues = MediaStoreHelper.createVideoContentValues(fileName)
        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
            .setContentValues(contentValues)
            .build()

        var pending = vc.output.prepareRecording(context, outputOptions)
        if (hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> onStarted()
                is VideoRecordEvent.Pause -> onPausedState(true)
                is VideoRecordEvent.Resume -> onPausedState(false)
                is VideoRecordEvent.Status -> {
                    val durSec = TimeUnit.NANOSECONDS.toSeconds(event.recordingStats.recordedDurationNanos)
                    val amp = event.recordingStats.audioStats.audioAmplitude.toFloat().coerceIn(0f, 1f)
                    onProgress(durSec, amp)
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    if (event.hasError()) {
                        onFinalized(null, "Recording stopped (code ${event.error})")
                    } else {
                        onFinalized(event.outputResults.outputUri.toString(), null)
                    }
                }
            }
        }
        return true
    }

    fun pauseRecording() {
        try {
            activeRecording?.pause()
        } catch (_: Exception) {
        }
    }

    fun resumeRecording() {
        try {
            activeRecording?.resume()
        } catch (_: Exception) {
        }
    }

    fun stopRecording() {
        try {
            activeRecording?.stop()
        } catch (_: Exception) {
        }
        activeRecording = null
    }

    fun getTargetRotation(): Int = previewUseCase?.targetRotation ?: Surface.ROTATION_0

    fun release() {
        stopRecording()
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
        analysisExecutor.shutdown()
    }
}
