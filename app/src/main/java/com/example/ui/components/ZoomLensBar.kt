package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LensChip
import com.example.ui.theme.BitPill
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary
import kotlin.math.abs

@Composable
fun ZoomLensBar(
    chips: List<LensChip>,
    currentZoom: Float,
    useFront: Boolean,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (useFront) return
    val displayChips = chips.ifEmpty {
        listOf(
            LensChip("0", "W", 1.0f, 4.5f, null, false),
            LensChip("0", "2x", 2.0f, 9.0f, null, false)
        )
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(BitPill)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        displayChips.forEach { chip ->
            val selected = abs(currentZoom - chip.zoomRatio) < 0.28f
            val label = if (selected && chip.zoomRatio >= 1f && abs(currentZoom - chip.zoomRatio) >= 0.08f) {
                "%.1fx".format(currentZoom)
            } else {
                chip.label
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(if (selected) Color.White.copy(alpha = 0.26f) else Color.Transparent)
                    .clickable { onSelectZoom(chip.zoomRatio) }
                    .testTag("zoom_chip_${chip.label.lowercase()}")
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (selected) BitTextPrimary else BitTextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}
