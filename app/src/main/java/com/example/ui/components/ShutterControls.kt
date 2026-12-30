package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BitCardElevated
import com.example.ui.theme.BitRed
import com.example.ui.theme.BitTextPrimary

@Composable
fun ShutterControlsRow(
    lastThumbnail: android.graphics.Bitmap?,
    isVideoMode: Boolean,
    isRecording: Boolean,
    isPaused: Boolean,
    isCapturing: Boolean,
    flipRotationCount: Int,
    onGalleryClick: () -> Unit,
    onShutterClick: () -> Unit,
    onPauseResumeClick: () -> Unit,
    onSnapshotClick: () -> Unit,
    onFlipClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val flipAngle by animateFloatAsState(
        targetValue = flipRotationCount * 180f,
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.72f),
        label = "flip_angle"
    )
    val shutterScale by animateFloatAsState(
        targetValue = if (isCapturing) 0.90f else 1f,
        animationSpec = spring(stiffness = 400f, dampingRatio = 0.65f),
        label = "shutter_scale"
    )
    val innerSize by animateDpAsState(
        targetValue = when {
            isRecording -> 26.dp
            isVideoMode -> 28.dp
            else -> 62.dp
        },
        animationSpec = spring(stiffness = 320f, dampingRatio = 0.78f),
        label = "inner_shutter_size"
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 6.dp else 31.dp,
        animationSpec = spring(stiffness = 320f, dampingRatio = 0.78f),
        label = "inner_shutter_corner"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left slot: Last shot thumbnail OR Pause/Resume when recording
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isRecording) {
                IconButton(
                    onClick = onPauseResumeClick,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(BitCardElevated)
                        .testTag("pause_resume_button")
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = stringResource(
                            if (isPaused) R.string.cd_resume_record else R.string.cd_pause_record
                        ),
                        tint = BitTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(BitCardElevated)
                        .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable(onClick = onGalleryClick)
                        .testTag("gallery_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (lastThumbnail != null) {
                        Image(
                            bitmap = lastThumbnail.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_gallery),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PixelCameraLogo(
                            modifier = Modifier.size(34.dp),
                            contentDescription = stringResource(R.string.cd_gallery)
                        )
                    }
                }
            }
        }

        // Center: Animated Shutter / Video Record Button
        Box(
            modifier = Modifier
                .size(78.dp)
                .scale(shutterScale)
                .clip(CircleShape)
                .border(
                    width = 3.5.dp,
                    color = if (isRecording) Color.White.copy(alpha = 0.9f) else BitTextPrimary,
                    shape = CircleShape
                )
                .clickable(onClick = onShutterClick)
                .testTag("shutter_button"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(innerSize)
                    .clip(RoundedCornerShape(innerCorner))
                    .background(if (isVideoMode || isRecording) BitRed else BitTextPrimary)
            )
        }

        // Right slot: Flip Camera OR Video Snapshot while recording
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isRecording,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(BitCardElevated)
                        .clickable(onClick = onSnapshotClick)
                        .testTag("snapshot_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(BitTextPrimary)
                    )
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = !isRecording,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                IconButton(
                    onClick = onFlipClick,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(BitCardElevated)
                        .testTag("flip_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        tint = BitTextPrimary,
                        modifier = Modifier
                            .size(25.dp)
                            .rotate(flipAngle)
                    )
                }
            }
        }
    }
}
