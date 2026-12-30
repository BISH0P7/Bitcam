package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Renders the pixel-art BitCam logo with nearest-neighbor scaling (FilterQuality.None)
 * so every pixel stays razor sharp.
 */
@Composable
fun PixelCameraLogo(
    modifier: Modifier = Modifier,
    contentDescription: String? = stringResource(R.string.cd_app_logo)
) {
    val bitmap = ImageBitmap.imageResource(id = R.drawable.ic_launcher_logo)
    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None
    )
}
