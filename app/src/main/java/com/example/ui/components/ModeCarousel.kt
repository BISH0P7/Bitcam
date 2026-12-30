package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CameraMode
import com.example.ui.theme.BitCardElevated
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary

@Composable
fun ModeCarousel(
    carouselModeIds: List<String>,
    currentMode: CameraMode,
    moreDrawerOpen: Boolean,
    onSelectMode: (CameraMode) -> Unit,
    onToggleMore: () -> Unit,
    onEditModes: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pinnedModes = carouselModeIds.map { CameraMode.fromId(it) }
    val isExtraModeActive = !moreDrawerOpen && pinnedModes.none { it == currentMode }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            pinnedModes.forEach { mode ->
                val selected = !moreDrawerOpen && currentMode == mode
                ModeTabItem(
                    label = mode.label,
                    selected = selected,
                    testTag = "mode_tab_${mode.id}",
                    onClick = { onSelectMode(mode) }
                )
            }
            if (isExtraModeActive) {
                ModeTabItem(
                    label = currentMode.label,
                    selected = true,
                    testTag = "mode_tab_active_extra",
                    onClick = { onSelectMode(currentMode) }
                )
            }
            ModeTabItem(
                label = "MORE",
                selected = moreDrawerOpen,
                testTag = "mode_tab_more",
                onClick = onToggleMore
            )
        }
        if (moreDrawerOpen) {
            IconButton(
                onClick = onEditModes,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(BitCardElevated)
                    .testTag("edit_modes_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_edit_modes),
                    tint = BitTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun ModeTabItem(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) BitCardElevated else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected) BitTextPrimary else BitTextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 0.8.sp
            ),
            maxLines = 1
        )
    }
}
