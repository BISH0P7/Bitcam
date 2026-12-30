package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.R
import com.example.data.MediaStoreHelper
import com.example.model.CapturedMediaItem
import com.example.ui.components.PixelCameraLogo
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitBlue
import com.example.ui.theme.BitCard
import com.example.ui.theme.BitCardElevated
import com.example.ui.theme.BitRed
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QuickGalleryScreen(
    items: List<CapturedMediaItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDelete: (CapturedMediaItem) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val currentItem = items.getOrNull(selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(currentItem?.uriString) {
        previewBitmap?.recycle()
        previewBitmap = null
        if (currentItem != null) {
            val loaded = withContext(Dispatchers.IO) {
                if (currentItem.isVideo) {
                    MediaStoreHelper.loadSmallThumbnail(context, currentItem.uriString.toUri(), 720)
                } else {
                    MediaStoreHelper.loadSampledBitmap(context, currentItem.uriString.toUri(), 1280)
                }
            }
            previewBitmap = loaded
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewBitmap?.recycle()
            previewBitmap = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BitBlack)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(BitCard)
                    .testTag("gallery_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = BitTextPrimary
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    text = currentItem?.displayName ?: stringResource(R.string.no_media_yet),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
                if (currentItem != null) {
                    val kb = currentItem.sizeBytes / 1024
                    Text(
                        text = "${if (currentItem.isVideo) "Video" else "Photo"} · ${kb}KB",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Spacer(modifier = Modifier.size(48.dp))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (currentItem == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelCameraLogo(modifier = Modifier.size(84.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.no_media_yet), style = MaterialTheme.typography.titleMedium)
                    Text("Photos and videos save to DCIM/BitCam", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap!!.asImageBitmap(),
                    contentDescription = currentItem.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                if (currentItem.isVideo) {
                    IconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(currentItem.uriString.toUri(), currentItem.mimeType)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(BitCard.copy(alpha = 0.85f))
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "Play video",
                            tint = BitTextPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }

        if (currentItem != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    enabled = selectedIndex < items.lastIndex,
                    onClick = { onSelectIndex(selectedIndex + 1) }
                ) {
                    Text("Older", color = if (selectedIndex < items.lastIndex) BitTextPrimary else BitTextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = currentItem.mimeType
                                putExtra(Intent.EXTRA_STREAM, currentItem.uriString.toUri())
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share")) }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(BitCard)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.cd_share), tint = BitTextPrimary)
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(BitCard)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.cd_delete), tint = BitRed)
                    }
                }
                TextButton(
                    enabled = selectedIndex > 0,
                    onClick = { onSelectIndex(selectedIndex - 1) }
                ) {
                    Text("Newer", color = if (selectedIndex > 0) BitTextPrimary else BitTextSecondary)
                }
            }
        }
    }

    if (showDeleteConfirm && currentItem != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = BitCardElevated,
            title = { Text("Delete capture?", color = BitTextPrimary) },
            text = { Text("Remove ${currentItem.displayName} from your device?", color = BitTextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(currentItem)
                }) { Text("Delete", color = BitRed) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = BitBlue) }
            }
        )
    }
}
