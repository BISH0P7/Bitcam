package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CameraMode
import com.example.model.SettingsState
import com.example.model.ShutterSwipeAction
import com.example.model.VideoCodecOption
import com.example.model.VolumeKeyAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.bitCamDataStore: DataStore<Preferences> by preferencesDataStore(name = "bitcam_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SCENE_DETECTION = booleanPreferencesKey("scene_detection")
        val SHOT_SUGGESTIONS = booleanPreferencesKey("shot_suggestions")
        val AUTO_HDR = booleanPreferencesKey("auto_hdr")
        val HEIF_FORMAT = booleanPreferencesKey("heif_format")
        val SHUTTER_SWIPE = stringPreferencesKey("shutter_swipe")
        val WATERMARK = booleanPreferencesKey("watermark")
        val VIDEO_CODEC = stringPreferencesKey("video_codec")
        val HIGH_BITRATE = booleanPreferencesKey("high_bitrate")
        val VIDEO_STAB = booleanPreferencesKey("video_stab")
        val HDR_10 = booleanPreferencesKey("hdr_10")
        val FLAT_PROFILE = booleanPreferencesKey("flat_profile")
        val FLAT_LUT = booleanPreferencesKey("flat_lut")
        val KEEP_AUDIO = booleanPreferencesKey("keep_audio")
        val GRID = booleanPreferencesKey("grid")
        val LEVEL = booleanPreferencesKey("level")
        val HISTOGRAM = booleanPreferencesKey("histogram")
        val LOCATION_TAGS = booleanPreferencesKey("location_tags")
        val SELFIE_MIRROR = booleanPreferencesKey("selfie_mirror")
        val SWIPE_SWITCH = booleanPreferencesKey("swipe_switch")
        val VOLUME_ACTION = stringPreferencesKey("volume_action")
        val KEEP_SETTINGS = booleanPreferencesKey("keep_settings")
        val LAST_MODE = stringPreferencesKey("last_mode")
        val CAROUSEL_MODES = stringPreferencesKey("carousel_modes")
        val PORTRAIT_BLUR = floatPreferencesKey("portrait_blur")
        val FOOD_WARMTH = floatPreferencesKey("food_warmth")
        val TIMELAPSE_INTERVAL = intPreferencesKey("timelapse_interval")
        val PIXEL_RETRO_SCALE = intPreferencesKey("pixel_retro_scale")
    }

    val settingsFlow: Flow<SettingsState> = context.bitCamDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw ex
        }
        .map { p ->
            val defaultCarousel = listOf(
                CameraMode.PORTRAIT.id,
                CameraMode.PHOTO.id,
                CameraMode.VIDEO.id
            )
            val savedCarousel = p[Keys.CAROUSEL_MODES]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.takeIf { it.isNotEmpty() }
                ?: defaultCarousel

            SettingsState(
                sceneDetection = p[Keys.SCENE_DETECTION] ?: true,
                shotSuggestions = p[Keys.SHOT_SUGGESTIONS] ?: false,
                autoHdr = p[Keys.AUTO_HDR] ?: true,
                heifFormat = p[Keys.HEIF_FORMAT] ?: false,
                shutterSwipeAction = p[Keys.SHUTTER_SWIPE]?.let { name ->
                    ShutterSwipeAction.entries.firstOrNull { it.name == name }
                } ?: ShutterSwipeAction.BURST,
                watermark = p[Keys.WATERMARK] ?: false,
                videoCodec = p[Keys.VIDEO_CODEC]?.let { name ->
                    VideoCodecOption.entries.firstOrNull { it.name == name }
                } ?: VideoCodecOption.H264,
                highBitrateVideo = p[Keys.HIGH_BITRATE] ?: false,
                videoStabilization = p[Keys.VIDEO_STAB] ?: true,
                hdr10Bit = p[Keys.HDR_10] ?: false,
                flatProfile = p[Keys.FLAT_PROFILE] ?: false,
                flatPreviewLut = p[Keys.FLAT_LUT] ?: true,
                keepAudioPlaying = p[Keys.KEEP_AUDIO] ?: true,
                gridEnabled = p[Keys.GRID] ?: true,
                levelEnabled = p[Keys.LEVEL] ?: true,
                histogramEnabled = p[Keys.HISTOGRAM] ?: false,
                locationTags = p[Keys.LOCATION_TAGS] ?: false,
                saveSelfieAsPreviewed = p[Keys.SELFIE_MIRROR] ?: false,
                swipeToSwitchCamera = p[Keys.SWIPE_SWITCH] ?: true,
                volumeKeyAction = p[Keys.VOLUME_ACTION]?.let { name ->
                    VolumeKeyAction.entries.firstOrNull { it.name == name }
                } ?: VolumeKeyAction.CAPTURE,
                keepSettingsOnExit = p[Keys.KEEP_SETTINGS] ?: false,
                lastModeId = p[Keys.LAST_MODE] ?: CameraMode.PHOTO.id,
                carouselModeIds = savedCarousel,
                portraitBlurStrength = p[Keys.PORTRAIT_BLUR] ?: 0.55f,
                foodWarmth = p[Keys.FOOD_WARMTH] ?: 0.35f,
                timelapseIntervalSec = p[Keys.TIMELAPSE_INTERVAL] ?: 2,
                pixelRetroScale = p[Keys.PIXEL_RETRO_SCALE] ?: 160
            )
        }

    suspend fun update(transform: (SettingsState) -> SettingsState) {
        context.bitCamDataStore.edit { p ->
            val current = SettingsState(
                sceneDetection = p[Keys.SCENE_DETECTION] ?: true,
                shotSuggestions = p[Keys.SHOT_SUGGESTIONS] ?: false,
                autoHdr = p[Keys.AUTO_HDR] ?: true,
                heifFormat = p[Keys.HEIF_FORMAT] ?: false,
                shutterSwipeAction = p[Keys.SHUTTER_SWIPE]?.let { n ->
                    ShutterSwipeAction.entries.firstOrNull { it.name == n }
                } ?: ShutterSwipeAction.BURST,
                watermark = p[Keys.WATERMARK] ?: false,
                videoCodec = p[Keys.VIDEO_CODEC]?.let { n ->
                    VideoCodecOption.entries.firstOrNull { it.name == n }
                } ?: VideoCodecOption.H264,
                highBitrateVideo = p[Keys.HIGH_BITRATE] ?: false,
                videoStabilization = p[Keys.VIDEO_STAB] ?: true,
                hdr10Bit = p[Keys.HDR_10] ?: false,
                flatProfile = p[Keys.FLAT_PROFILE] ?: false,
                flatPreviewLut = p[Keys.FLAT_LUT] ?: true,
                keepAudioPlaying = p[Keys.KEEP_AUDIO] ?: true,
                gridEnabled = p[Keys.GRID] ?: true,
                levelEnabled = p[Keys.LEVEL] ?: true,
                histogramEnabled = p[Keys.HISTOGRAM] ?: false,
                locationTags = p[Keys.LOCATION_TAGS] ?: false,
                saveSelfieAsPreviewed = p[Keys.SELFIE_MIRROR] ?: false,
                swipeToSwitchCamera = p[Keys.SWIPE_SWITCH] ?: true,
                volumeKeyAction = p[Keys.VOLUME_ACTION]?.let { n ->
                    VolumeKeyAction.entries.firstOrNull { it.name == n }
                } ?: VolumeKeyAction.CAPTURE,
                keepSettingsOnExit = p[Keys.KEEP_SETTINGS] ?: false,
                lastModeId = p[Keys.LAST_MODE] ?: CameraMode.PHOTO.id,
                carouselModeIds = p[Keys.CAROUSEL_MODES]?.split(",")?.filter { it.isNotBlank() }
                    ?: listOf(CameraMode.PORTRAIT.id, CameraMode.PHOTO.id, CameraMode.VIDEO.id),
                portraitBlurStrength = p[Keys.PORTRAIT_BLUR] ?: 0.55f,
                foodWarmth = p[Keys.FOOD_WARMTH] ?: 0.35f,
                timelapseIntervalSec = p[Keys.TIMELAPSE_INTERVAL] ?: 2,
                pixelRetroScale = p[Keys.PIXEL_RETRO_SCALE] ?: 160
            )
            val next = transform(current)
            p[Keys.SCENE_DETECTION] = next.sceneDetection
            p[Keys.SHOT_SUGGESTIONS] = next.shotSuggestions
            p[Keys.AUTO_HDR] = next.autoHdr
            p[Keys.HEIF_FORMAT] = next.heifFormat
            p[Keys.SHUTTER_SWIPE] = next.shutterSwipeAction.name
            p[Keys.WATERMARK] = next.watermark
            p[Keys.VIDEO_CODEC] = next.videoCodec.name
            p[Keys.HIGH_BITRATE] = next.highBitrateVideo
            p[Keys.VIDEO_STAB] = next.videoStabilization
            p[Keys.HDR_10] = next.hdr10Bit
            p[Keys.FLAT_PROFILE] = next.flatProfile
            p[Keys.FLAT_LUT] = next.flatPreviewLut
            p[Keys.KEEP_AUDIO] = next.keepAudioPlaying
            p[Keys.GRID] = next.gridEnabled
            p[Keys.LEVEL] = next.levelEnabled
            p[Keys.HISTOGRAM] = next.histogramEnabled
            p[Keys.LOCATION_TAGS] = next.locationTags
            p[Keys.SELFIE_MIRROR] = next.saveSelfieAsPreviewed
            p[Keys.SWIPE_SWITCH] = next.swipeToSwitchCamera
            p[Keys.VOLUME_ACTION] = next.volumeKeyAction.name
            p[Keys.KEEP_SETTINGS] = next.keepSettingsOnExit
            p[Keys.LAST_MODE] = next.lastModeId
            p[Keys.CAROUSEL_MODES] = next.carouselModeIds.joinToString(",")
            p[Keys.PORTRAIT_BLUR] = next.portraitBlurStrength
            p[Keys.FOOD_WARMTH] = next.foodWarmth
            p[Keys.TIMELAPSE_INTERVAL] = next.timelapseIntervalSec
            p[Keys.PIXEL_RETRO_SCALE] = next.pixelRetroScale
        }
    }

    suspend fun resetAll() {
        context.bitCamDataStore.edit { it.clear() }
    }
}
