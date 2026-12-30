package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeviceCapabilities
import com.example.model.ProManualState
import com.example.model.ProParam
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitCardElevated
import com.example.ui.theme.BitPill
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary
import com.example.ui.theme.BitYellow
import kotlin.math.roundToInt

/**
 * Matches the OneUI-inspired Pro / Expert RAW floating pill bar & ruler dial
 * from the reference screenshot with yellow active accents and an AUTO button.
 */
@Composable
fun ProControlsBar(
    pro: ProManualState,
    capabilities: DeviceCapabilities,
    onSelectParam: (ProParam) -> Unit,
    onUpdateIso: (Int?) -> Unit,
    onUpdateShutter: (Long?) -> Unit,
    onUpdateEv: (Int) -> Unit,
    onUpdateFocus: (Float?) -> Unit,
    onUpdateWb: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Expandable Ruler Dial when a parameter is selected
        AnimatedVisibility(
            visible = pro.activeParam != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val active = pro.activeParam ?: return@AnimatedVisibility
            ProRulerDialPanel(
                param = active,
                pro = pro,
                capabilities = capabilities,
                onUpdateIso = onUpdateIso,
                onUpdateShutter = onUpdateShutter,
                onUpdateEv = onUpdateEv,
                onUpdateFocus = onUpdateFocus,
                onUpdateWb = onUpdateWb
            )
        }

        // Sleek floating pill bar inspired by the reference screenshot
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(BitPill)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (capabilities.backAperture != null) {
                Text(
                    text = "F%.1f".format(capabilities.backAperture),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = BitTextSecondary,
                        fontSize = 11.sp
                    ),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
            if (capabilities.backHasManualSensor) {
                ProParamChip(
                    label = formatShutterLabel(pro.shutterSpeedNs),
                    active = pro.activeParam == ProParam.SPEED,
                    isManual = pro.shutterSpeedNs != null,
                    testTag = "pro_chip_speed",
                    onClick = { onSelectParam(ProParam.SPEED) }
                )
                ProParamChip(
                    label = pro.iso?.let { "ISO$it" } ?: "ISO A",
                    active = pro.activeParam == ProParam.ISO,
                    isManual = pro.iso != null,
                    testTag = "pro_chip_iso",
                    onClick = { onSelectParam(ProParam.ISO) }
                )
            }
            ProParamChip(
                label = "EV%.1f".format(pro.evIndex * capabilities.backEvStep),
                active = pro.activeParam == ProParam.EV,
                isManual = pro.evIndex != 0,
                testTag = "pro_chip_ev",
                onClick = { onSelectParam(ProParam.EV) }
            )
            if (capabilities.backMinFocusDistance > 0f) {
                ProParamChip(
                    label = if (pro.focusDistance == null) "AF" else "MF",
                    active = pro.activeParam == ProParam.FOCUS,
                    isManual = pro.focusDistance != null,
                    testTag = "pro_chip_focus",
                    onClick = { onSelectParam(ProParam.FOCUS) }
                )
            }
            ProParamChip(
                label = pro.wbKelvin?.let { "${it}K" } ?: "AWB",
                active = pro.activeParam == ProParam.WB,
                isManual = pro.wbKelvin != null,
                testTag = "pro_chip_wb",
                onClick = { onSelectParam(ProParam.WB) }
            )
        }
    }
}

@Composable
private fun ProParamChip(
    label: String,
    active: Boolean,
    isManual: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) BitYellow else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = when {
                    active -> BitBlack
                    isManual -> BitYellow
                    else -> BitTextPrimary
                },
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        )
    }
}

@Composable
private fun ProRulerDialPanel(
    param: ProParam,
    pro: ProManualState,
    capabilities: DeviceCapabilities,
    onUpdateIso: (Int?) -> Unit,
    onUpdateShutter: (Long?) -> Unit,
    onUpdateEv: (Int) -> Unit,
    onUpdateFocus: (Float?) -> Unit,
    onUpdateWb: (Int?) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    val readout: String
    val isAuto: Boolean
    val normalizedValue: Float

    when (param) {
        ProParam.ISO -> {
            val min = capabilities.backIsoRange?.first ?: 100
            val max = (capabilities.backIsoRange?.second ?: 3200).coerceAtMost(6400)
            readout = pro.iso?.let { "ISO $it" } ?: "AUTO"
            isAuto = pro.iso == null
            normalizedValue = if (pro.iso == null) 0.5f else ((pro.iso - min).toFloat() / (max - min).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
        ProParam.SPEED -> {
            readout = pro.shutterSpeedNs?.let { formatShutterLabel(it) } ?: "AUTO"
            isAuto = pro.shutterSpeedNs == null
            normalizedValue = shutterToNorm(pro.shutterSpeedNs)
        }
        ProParam.EV -> {
            val min = capabilities.backEvRange.first
            val max = capabilities.backEvRange.second
            readout = "EV %+.1f".format(pro.evIndex * capabilities.backEvStep)
            isAuto = pro.evIndex == 0
            normalizedValue = ((pro.evIndex - min).toFloat() / (max - min).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
        ProParam.FOCUS -> {
            val maxD = capabilities.backMinFocusDistance.coerceAtLeast(1f)
            readout = if (pro.focusDistance == null) "AUTO AF" else "MF %.1f".format(pro.focusDistance / maxD)
            isAuto = pro.focusDistance == null
            normalizedValue = ((pro.focusDistance ?: 0f) / maxD).coerceIn(0f, 1f)
        }
        ProParam.WB -> {
            readout = pro.wbKelvin?.let { "${it}K" } ?: "AWB 5200K"
            isAuto = pro.wbKelvin == null
            normalizedValue = (((pro.wbKelvin ?: 5200) - 2300f) / (8500f - 2300f)).coerceIn(0f, 1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(BitPill)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = readout,
            style = MaterialTheme.typography.labelSmall.copy(
                color = BitYellow,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isAuto) BitCardElevated else Color(0xFF3A3A3E))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (param) {
                            ProParam.ISO -> onUpdateIso(null)
                            ProParam.SPEED -> onUpdateShutter(null)
                            ProParam.EV -> onUpdateEv(0)
                            ProParam.FOCUS -> onUpdateFocus(null)
                            ProParam.WB -> onUpdateWb(null)
                        }
                    }
                    .testTag("pro_auto_button")
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AUTO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (isAuto) BitYellow else BitTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            // Interactive tick-mark ruler dial
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .pointerInput(param, normalizedValue) {
                        var current = normalizedValue
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = dragAmount / (size.width * 1.1f)
                            current = (current + delta).coerceIn(0f, 1f)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            when (param) {
                                ProParam.ISO -> {
                                    val min = capabilities.backIsoRange?.first ?: 100
                                    val max = (capabilities.backIsoRange?.second ?: 3200).coerceAtMost(6400)
                                    val stepped = (((min + (max - min) * current) / 50f).roundToInt() * 50)
                                        .coerceIn(min, max)
                                    onUpdateIso(stepped)
                                }
                                ProParam.SPEED -> {
                                    onUpdateShutter(normToShutter(current))
                                }
                                ProParam.EV -> {
                                    val min = capabilities.backEvRange.first
                                    val max = capabilities.backEvRange.second
                                    onUpdateEv((min + (max - min) * current).roundToInt())
                                }
                                ProParam.FOCUS -> {
                                    val maxD = capabilities.backMinFocusDistance.coerceAtLeast(1f)
                                    onUpdateFocus((current * maxD).coerceIn(0f, maxD))
                                }
                                ProParam.WB -> {
                                    val k = (((2300f + current * 6200f) / 100f).roundToInt() * 100)
                                        .coerceIn(2300, 8500)
                                    onUpdateWb(k)
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val ticks = 28
                    val w = size.width
                    val h = size.height
                    val centerIdx = (normalizedValue * ticks).roundToInt()
                    for (i in 0..ticks) {
                        val x = (i.toFloat() / ticks) * w
                        val isMajor = i % 5 == 0
                        val isCurrent = i == centerIdx
                        val tickH = when {
                            isCurrent -> h * 0.72f
                            isMajor -> h * 0.50f
                            else -> h * 0.30f
                        }
                        val color = when {
                            isCurrent -> BitYellow
                            isMajor -> Color.White.copy(alpha = 0.8f)
                            else -> Color.White.copy(alpha = 0.36f)
                        }
                        drawLine(
                            color = color,
                            start = Offset(x, (h - tickH) / 2f),
                            end = Offset(x, (h + tickH) / 2f),
                            strokeWidth = if (isCurrent) 2.6.dp.toPx() else 1.4.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}

private val SHUTTER_STEPS_NS = longArrayOf(
    250_000L,       // 1/4000
    500_000L,       // 1/2000
    1_000_000L,     // 1/1000
    2_000_000L,     // 1/500
    4_000_000L,     // 1/250
    8_000_000L,     // 1/125
    16_666_666L,    // 1/60
    33_333_333L,    // 1/30
    66_666_666L,    // 1/15
    125_000_000L,   // 1/8
    250_000_000L,   // 1/4
    500_000_000L,   // 1/2
    1_000_000_000L  // 1s
)

private fun shutterToNorm(ns: Long?): Float {
    if (ns == null) return 0.5f
    var bestIdx = 0
    var bestDiff = Long.MAX_VALUE
    for (i in SHUTTER_STEPS_NS.indices) {
        val d = kotlin.math.abs(SHUTTER_STEPS_NS[i] - ns)
        if (d < bestDiff) {
            bestDiff = d
            bestIdx = i
        }
    }
    return bestIdx.toFloat() / SHUTTER_STEPS_NS.lastIndex
}

private fun normToShutter(norm: Float): Long {
    val idx = (norm * SHUTTER_STEPS_NS.lastIndex).roundToInt().coerceIn(0, SHUTTER_STEPS_NS.lastIndex)
    return SHUTTER_STEPS_NS[idx]
}

private fun formatShutterLabel(ns: Long?): String {
    if (ns == null) return "1/S A"
    return if (ns >= 1_000_000_000L) {
        "${ns / 1_000_000_000L}s"
    } else {
        val denom = (1_000_000_000.0 / ns).roundToInt().coerceAtLeast(1)
        "1/${denom}s"
    }
}
