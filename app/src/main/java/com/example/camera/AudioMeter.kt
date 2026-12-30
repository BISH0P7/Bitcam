package com.example.camera

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight stereo/mono microphone RMS meter used during Video / Pro Video preview.
 * Automatically stopped while CameraX Recorder owns the microphone to avoid contention.
 */
class AudioMeter(
    private val onLevels: (left: Float, right: Float) -> Unit
) {
    private var job: Job? = null
    private var audioRecord: AudioRecord? = null

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope) {
        if (job != null) return
        job = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val channelConfig = AudioFormat.CHANNEL_IN_STEREO
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                channelConfig,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val useStereo = minBuf > 0
            val effectiveChannel = if (useStereo) channelConfig else AudioFormat.CHANNEL_IN_MONO
            val bufSize = (if (useStereo) minBuf else AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )).coerceAtLeast(1024)

            if (bufSize <= 0) return@launch

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.CAMCORDER,
                    sampleRate,
                    effectiveChannel,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize
                )
            } catch (_: Exception) {
                return@launch
            }
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return@launch
            }
            audioRecord = recorder
            val buffer = ShortArray(512)
            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 1) {
                        var sumL = 0.0
                        var sumR = 0.0
                        if (useStereo) {
                            var i = 0
                            while (i + 1 < read) {
                                val l = buffer[i].toDouble() / 32768.0
                                val r = buffer[i + 1].toDouble() / 32768.0
                                sumL += l * l
                                sumR += r * r
                                i += 2
                            }
                            val n = (read / 2).coerceAtLeast(1)
                            val rmsL = (sqrt(sumL / n) * 4.0).toFloat().coerceIn(0f, 1f)
                            val rmsR = (sqrt(sumR / n) * 4.0).toFloat().coerceIn(0f, 1f)
                            onLevels(rmsL, rmsR)
                        } else {
                            var i = 0
                            while (i < read) {
                                val v = abs(buffer[i].toDouble()) / 32768.0
                                sumL += v * v
                                i++
                            }
                            val rms = (sqrt(sumL / read) * 4.0).toFloat().coerceIn(0f, 1f)
                            onLevels(rms, rms)
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
                audioRecord = null
                onLevels(0f, 0f)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
    }
}
