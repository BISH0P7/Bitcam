package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DeviceCapabilities
import com.example.model.SettingsState
import com.example.model.ShutterSwipeAction
import com.example.model.VolumeKeyAction
import com.example.ui.components.PixelCameraLogo
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitBlue
import com.example.ui.theme.BitCard
import com.example.ui.theme.BitCardElevated
import com.example.ui.theme.BitDivider
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary

@Composable
fun SettingsScreen(
    settings: SettingsState,
    capabilities: DeviceCapabilities,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onOpenAdvancedVideo: () -> Unit,
    onOpenDeviceSupport: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onResetSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showSwipeDialog by remember { mutableStateOf(false) }
    var showVolumeDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BitBlack)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        SettingsTopBar(
            title = stringResource(R.string.settings_title),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader("Smart features")
            SettingsCard {
                SettingsToggleRow(
                    title = "Scene detection",
                    subtitle = "Show subtle on-device lighting and contrast hints",
                    checked = settings.sceneDetection,
                    testTag = "toggle_scene_detection",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(sceneDetection = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Shot suggestions",
                    subtitle = "Highlight horizon level cues to frame straight shots",
                    checked = settings.shotSuggestions,
                    testTag = "toggle_shot_suggestions",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(shotSuggestions = v) } }
                )
            }

            SectionHeader("Photos")
            SettingsCard {
                SettingsToggleRow(
                    title = "Auto HDR",
                    subtitle = "Balance bright highlights and dark shadows where supported",
                    checked = settings.autoHdr,
                    testTag = "toggle_auto_hdr",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoHdr = v) } }
                )
                if (capabilities.supportsHeicOutput) {
                    CardDivider()
                    SettingsToggleRow(
                        title = "High efficiency pictures (HEIF)",
                        subtitle = "Save storage space using HEIF where supported",
                        checked = settings.heifFormat,
                        testTag = "toggle_heif",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(heifFormat = v) } }
                    )
                }
                CardDivider()
                SettingsValueRow(
                    title = "Swipe Shutter button to",
                    valueText = settings.shutterSwipeAction.label,
                    testTag = "row_shutter_swipe",
                    onClick = { showSwipeDialog = true }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Watermark",
                    subtitle = "Stamp BitCam and capture timestamp in the corner",
                    checked = settings.watermark,
                    testTag = "toggle_watermark",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(watermark = v) } }
                )
            }

            SectionHeader("Videos")
            SettingsCard {
                SettingsLinkRow(
                    title = "Advanced video options",
                    subtitle = "${settings.videoCodec.name} · ${if (settings.highBitrateVideo) "High bitrate" else "Standard"}",
                    testTag = "row_advanced_video",
                    onClick = onOpenAdvancedVideo
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Video stabilization",
                    subtitle = "Reduce camera shake while recording",
                    checked = settings.videoStabilization,
                    testTag = "toggle_video_stab",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(videoStabilization = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Audio playback",
                    subtitle = "Keep music playing while recording video",
                    checked = settings.keepAudioPlaying,
                    testTag = "toggle_audio_playback",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(keepAudioPlaying = v) } }
                )
            }

            SectionHeader("General")
            SettingsCard {
                SettingsToggleRow(
                    title = "Composition grid",
                    subtitle = "Show 3×3 rule-of-thirds overlay",
                    checked = settings.gridEnabled,
                    testTag = "toggle_grid",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gridEnabled = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Horizon level",
                    subtitle = "Show tilt indicator in viewfinder",
                    checked = settings.levelEnabled,
                    testTag = "toggle_level",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(levelEnabled = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Live histogram",
                    subtitle = "Uses extra CPU on low-end phones when active",
                    checked = settings.histogramEnabled,
                    testTag = "toggle_histogram",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(histogramEnabled = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Location tags",
                    subtitle = "Off by default; saves GPS coordinates when granted",
                    checked = settings.locationTags,
                    testTag = "toggle_location_tags",
                    onCheckedChange = { enabled ->
                        if (enabled) onRequestLocationPermission()
                        onUpdateSettings { it.copy(locationTags = enabled) }
                    }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Save selfies as previewed",
                    subtitle = "Keep front-camera photos mirrored horizontally",
                    checked = settings.saveSelfieAsPreviewed,
                    testTag = "toggle_selfie_mirror",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(saveSelfieAsPreviewed = v) } }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Swipe preview up/down to",
                    subtitle = if (settings.swipeToSwitchCamera) "Switch cameras" else "Disabled",
                    subtitleColor = BitBlue,
                    checked = settings.swipeToSwitchCamera,
                    testTag = "toggle_swipe_switch",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(swipeToSwitchCamera = v) } }
                )
                CardDivider()
                SettingsValueRow(
                    title = "Volume keys action",
                    valueText = settings.volumeKeyAction.label,
                    testTag = "row_volume_keys",
                    onClick = { showVolumeDialog = true }
                )
                CardDivider()
                SettingsToggleRow(
                    title = "Keep last mode on exit",
                    subtitle = "Reopen in the camera mode you used last",
                    checked = settings.keepSettingsOnExit,
                    testTag = "toggle_keep_settings",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(keepSettingsOnExit = v) } }
                )
            }

            SectionHeader("Privacy & hardware")
            SettingsCard {
                SettingsLinkRow(
                    title = "Device support",
                    subtitle = "Inspect real lenses, RAW, manual sensor & hidden modes",
                    testTag = "row_device_support",
                    onClick = onOpenDeviceSupport
                )
                CardDivider()
                SettingsLinkRow(
                    title = "Permissions",
                    subtitle = "Manage Camera, Microphone & Location access",
                    testTag = "row_permissions",
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }
                )
            }

            SettingsCard {
                SettingsSimpleActionRow("Reset settings", "row_reset_settings") {
                    showResetConfirm = true
                }
                CardDivider()
                SettingsSimpleActionRow("About BitCam", "row_about") {
                    showAboutDialog = true
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showSwipeDialog) {
        AlertDialog(
            onDismissRequest = { showSwipeDialog = false },
            containerColor = BitCardElevated,
            title = { Text("Swipe Shutter button to", color = BitTextPrimary) },
            text = {
                Column {
                    ShutterSwipeAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateSettings { it.copy(shutterSwipeAction = action) }
                                    showSwipeDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = action.label,
                                color = if (settings.shutterSwipeAction == action) BitBlue else BitTextPrimary,
                                fontWeight = if (settings.shutterSwipeAction == action) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwipeDialog = false }) { Text("Close", color = BitBlue) }
            }
        )
    }

    if (showVolumeDialog) {
        AlertDialog(
            onDismissRequest = { showVolumeDialog = false },
            containerColor = BitCardElevated,
            title = { Text("Volume keys action", color = BitTextPrimary) },
            text = {
                Column {
                    VolumeKeyAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateSettings { it.copy(volumeKeyAction = action) }
                                    showVolumeDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = action.label,
                                color = if (settings.volumeKeyAction == action) BitBlue else BitTextPrimary,
                                fontWeight = if (settings.volumeKeyAction == action) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVolumeDialog = false }) { Text("Close", color = BitBlue) }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = BitCardElevated,
            title = { Text("Reset settings?", color = BitTextPrimary) },
            text = { Text("This restores all camera toggles and mode order back to defaults. Your photos and videos are never deleted.", color = BitTextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    onResetSettings()
                }) { Text("Reset", color = BitBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = BitTextSecondary) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = BitCardElevated,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PixelCameraLogo(modifier = Modifier.size(40.dp))
                    Column {
                        Text("BitCam", color = BitTextPrimary, fontWeight = FontWeight.Bold)
                        Text("Version 1.0 · Offline-first", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            text = {
                Text(
                    "Built for low-end and flagship Android devices with minimal RAM and battery use. Zero ads, zero analytics, zero network permissions.",
                    color = BitTextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("OK", color = BitBlue) }
            }
        )
    }
}

@Composable
fun SettingsTopBar(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(BitCard)
                .testTag("settings_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = BitTextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium.copy(
            color = BitTextSecondary,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp
        ),
        modifier = Modifier.padding(start = 12.dp, top = 6.dp)
    )
}

@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(BitCard)
            .padding(vertical = 4.dp),
        content = content
    )
}

@Composable
fun CardDivider() {
    HorizontalDivider(
        color = BitDivider,
        thickness = 0.8.dp,
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String? = null,
    subtitleColor: Color = BitTextSecondary,
    checked: Boolean,
    enabled: Boolean = true,
    testTag: String = "",
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = if (enabled) BitTextPrimary else BitTextSecondary,
                    fontSize = 16.sp
                )
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = subtitleColor,
                        fontSize = 13.sp
                    )
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = BitBlue,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFF424248),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
fun SettingsValueRow(
    title: String,
    valueText: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 18.dp, vertical = 15.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.bodyMedium.copy(color = BitBlue, fontSize = 13.sp)
        )
    }
}

@Composable
fun SettingsLinkRow(
    title: String,
    subtitle: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp))
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = BitTextSecondary
        )
    }
}

@Composable
fun SettingsSimpleActionRow(
    title: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp))
    }
}
