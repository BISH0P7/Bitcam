package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DeviceCapabilities
import com.example.model.SettingsState
import com.example.model.VideoCodecOption
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitBlue
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary

@Composable
fun AdvancedVideoScreen(
    settings: SettingsState,
    capabilities: DeviceCapabilities,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BitBlack)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        SettingsTopBar(
            title = stringResource(R.string.advanced_video_title),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader("Codec")
            SettingsCard {
                VideoCodecOption.entries.forEachIndexed { idx, codec ->
                    val available = codec == VideoCodecOption.H264 || capabilities.supportsHevcEncode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = available) {
                                onUpdateSettings { it.copy(videoCodec = codec) }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.videoCodec == codec,
                            onClick = { if (available) onUpdateSettings { it.copy(videoCodec = codec) } },
                            enabled = available,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = BitBlue,
                                unselectedColor = BitTextSecondary
                            )
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(
                                text = codec.label,
                                color = if (available) BitTextPrimary else BitTextSecondary,
                                fontSize = 15.sp
                            )
                            if (!available) {
                                Text("Encoder not reported by this device", color = BitTextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                    if (idx == 0) CardDivider()
                }
            }

            SettingsCard {
                SettingsToggleRow(
                    title = "High bitrate videos",
                    subtitle = "Increase video recording bitrate in Video and Pro Video modes for sharper detail.",
                    checked = settings.highBitrateVideo,
                    testTag = "toggle_high_bitrate",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(highBitrateVideo = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "HDR (10-bit HLG)",
                    subtitle = if (capabilities.supportsHdr10BitVideo) {
                        "Capture wider color and contrast in 10-bit HDR."
                    } else {
                        "Not supported on this device's camera HAL or Android version."
                    },
                    checked = settings.hdr10Bit && capabilities.supportsHdr10BitVideo,
                    enabled = capabilities.supportsHdr10BitVideo,
                    testTag = "toggle_hdr10",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hdr10Bit = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Flat tone curve",
                    subtitle = if (capabilities.backHasFlatCurve) {
                        "Applies a custom flat contrast curve (not a true vendor Log profile)."
                    } else {
                        "Unavailable: sensor does not expose TONEMAP_MODE_CONTRAST_CURVE."
                    },
                    subtitleColor = if (capabilities.backHasFlatCurve) BitBlue else BitTextSecondary,
                    checked = settings.flatProfile && capabilities.backHasFlatCurve,
                    enabled = capabilities.backHasFlatCurve,
                    testTag = "toggle_flat_profile",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(flatProfile = v) } }
                )
            }

            SectionHeader("Audio")
            SettingsCard {
                SettingsToggleRow(
                    title = "Audio playback",
                    subtitle = "Allow music and other audio to keep playing while you record video.",
                    checked = settings.keepAudioPlaying,
                    testTag = "toggle_adv_audio_playback",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(keepAudioPlaying = v) } }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
