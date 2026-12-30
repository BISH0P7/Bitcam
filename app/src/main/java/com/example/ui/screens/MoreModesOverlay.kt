package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Filter
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.RawOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraMode
import com.example.model.DeviceCapabilities
import com.example.ui.theme.BitBlue
import com.example.ui.theme.BitCard
import com.example.ui.theme.BitCardElevated
import com.example.ui.theme.BitScrim
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary

/**
 * Reference-accurate translucent dark mode grid (uses flat scrim instead of expensive blur for low-end GPUs).
 * Shows only hardware-supported modes; unsupported modes are listed with reasons on Device Support.
 */
@Composable
fun MoreModesOverlay(
    visible: Boolean,
    editorOpen: Boolean,
    capabilities: DeviceCapabilities,
    carouselModeIds: List<String>,
    currentMode: CameraMode,
    onSelectMode: (CameraMode) -> Unit,
    onTogglePin: (String) -> Unit,
    onMoveMode: (String, Int) -> Unit,
    onCloseEditor: () -> Unit,
    onOpenDeviceSupport: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val supportedModes = CameraMode.entries.filter { capabilities.isModeSupported(it) }
        val extraModes = supportedModes.filter { mode -> !carouselModeIds.contains(mode.id) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BitScrim)
                .padding(horizontal = 20.dp)
        ) {
            if (editorOpen) {
                ModeReorderEditor(
                    supportedModes = supportedModes,
                    carouselModeIds = carouselModeIds,
                    onTogglePin = onTogglePin,
                    onMoveMode = onMoveMode,
                    onDone = onCloseEditor
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 72.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(extraModes, key = { it.id }) { mode ->
                            val isSelected = currentMode == mode
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectMode(mode) }
                                    .testTag("more_mode_${mode.id}")
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) Color.White.copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.06f)
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isSelected) BitBlue else Color.White.copy(alpha = 0.85f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = modeIcon(mode),
                                        contentDescription = mode.label,
                                        tint = BitTextPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = BitTextPrimary,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.6.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    // Small honest link showing why any hidden modes are unavailable
                    val hiddenCount = CameraMode.entries.size - supportedModes.size
                    if (hiddenCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(BitCardElevated)
                                .clickable(onClick = onOpenDeviceSupport)
                                .testTag("more_device_support_link")
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "$hiddenCount mode${if (hiddenCount > 1) "s" else ""} hidden · Device support",
                                style = MaterialTheme.typography.bodyMedium.copy(color = BitTextSecondary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeReorderEditor(
    supportedModes: List<CameraMode>,
    carouselModeIds: List<String>,
    onTogglePin: (String) -> Unit,
    onMoveMode: (String, Int) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 64.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Edit camera modes",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Pin up to 5 modes to the main bar",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(BitBlue)
                    .clickable(onClick = onDone)
                    .testTag("mode_editor_done")
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = BitTextPrimary, modifier = Modifier.size(16.dp))
                    Text("Done", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("PINNED BAR", style = MaterialTheme.typography.labelSmall.copy(color = BitTextSecondary))
        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val pinned = carouselModeIds.map { CameraMode.fromId(it) }
            items(pinned, key = { "pin_${it.id}" }) { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BitCard)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(modeIcon(mode), contentDescription = null, tint = BitTextPrimary, modifier = Modifier.size(22.dp))
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    )
                    IconButton(onClick = { onMoveMode(mode.id, -1) }) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = BitTextSecondary)
                    }
                    IconButton(onClick = { onMoveMode(mode.id, 1) }) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = BitTextSecondary)
                    }
                    IconButton(onClick = { onTogglePin(mode.id) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Unpin", tint = BitTextSecondary)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text("AVAILABLE IN MORE", style = MaterialTheme.typography.labelSmall.copy(color = BitTextSecondary))
            }

            val unpinned = supportedModes.filter { !carouselModeIds.contains(it.id) }
            items(unpinned, key = { "avail_${it.id}" }) { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BitCard)
                        .clickable { onTogglePin(mode.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(modeIcon(mode), contentDescription = null, tint = BitTextSecondary, modifier = Modifier.size(22.dp))
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    )
                    Icon(Icons.Rounded.Add, contentDescription = "Pin to bar", tint = BitBlue)
                }
            }
        }
    }
}

fun modeIcon(mode: CameraMode): ImageVector = when (mode) {
    CameraMode.PORTRAIT -> Icons.Rounded.Portrait
    CameraMode.PHOTO -> Icons.Rounded.Camera
    CameraMode.VIDEO -> Icons.Rounded.Videocam
    CameraMode.PRO -> Icons.Rounded.Tune
    CameraMode.PRO_VIDEO -> Icons.Rounded.Videocam
    CameraMode.NIGHT -> Icons.Rounded.Bedtime
    CameraMode.FOOD -> Icons.Rounded.Restaurant
    CameraMode.EXPERT_RAW -> Icons.Rounded.RawOn
    CameraMode.SLOW_MOTION -> Icons.Rounded.SlowMotionVideo
    CameraMode.HYPERLAPSE -> Icons.Rounded.Speed
    CameraMode.TIMELAPSE -> Icons.Rounded.Timelapse
    CameraMode.PIXEL_RETRO -> Icons.Rounded.Grid4x4
    CameraMode.MACRO -> Icons.Rounded.FilterVintage
    CameraMode.SPORT -> Icons.Rounded.DirectionsRun
    CameraMode.DOCUMENT -> Icons.Rounded.Description
    CameraMode.DOUBLE_EXPOSURE -> Icons.Rounded.Filter
}
