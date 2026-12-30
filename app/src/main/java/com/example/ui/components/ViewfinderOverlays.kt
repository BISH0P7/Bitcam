package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitPill
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitYellow
import kotlin.math.roundToInt

@Composable
fun RuleOfThirdsGrid(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val color = Color.White.copy(alpha = 0.32f)
        val stroke = 1.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = stroke)
        drawLine(color, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = stroke)
        drawLine(color, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = stroke)
        drawLine(color, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = stroke)
    }
}

@Composable
fun HorizonLevelIndicator(
    rollDegrees: Float,
    isLevel: Boolean,
    modifier: Modifier = Modifier
) {
    val angle by animateFloatAsState(
        targetValue = rollDegrees,
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.85f),
        label = "horizon_angle"
    )
    Canvas(modifier = modifier.size(120.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = 28.dp.toPx()
        val color = if (isLevel) BitYellow else Color.White.copy(alpha = 0.78f)

        // Outer reference circle
        drawCircle(
            color = Color.White.copy(alpha = 0.48f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx())
        )
        // Small center tick bars
        val tickHalf = 8.dp.toPx()
        for (dy in listOf(-10f, -5f, 5f, 10f)) {
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(cx - tickHalf * (1f - kotlin.math.abs(dy) / 18f), cy + dy.dp.toPx()),
                end = Offset(cx + tickHalf * (1f - kotlin.math.abs(dy) / 18f), cy + dy.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
        // Tilting horizon line
        val rad = Math.toRadians(angle.toDouble())
        val dx = (kotlin.math.cos(rad) * 44.dp.toPx()).toFloat()
        val dy = (kotlin.math.sin(rad) * 44.dp.toPx()).toFloat()
        drawLine(
            color = color,
            start = Offset(cx - dx, cy - dy),
            end = Offset(cx + dx, cy + dy),
            strokeWidth = if (isLevel) 2.2.dp.toPx() else 1.5.dp.toPx()
        )
    }
}

@Composable
fun MiniHistogramCard(
    bins: FloatArray,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(BitPill)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .width(86.dp)
            .height(34.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (bins.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val step = w / (bins.size - 1).coerceAtLeast(1)
            val path = Path().apply {
                moveTo(0f, h)
                for (i in bins.indices) {
                    val x = i * step
                    val y = h - (bins[i].coerceIn(0f, 1f) * h)
                    lineTo(x, y)
                }
                lineTo(w, h)
                close()
            }
            drawPath(path = path, color = Color.White.copy(alpha = 0.88f))
        }
    }
}

@Composable
fun StereoAudioMeter(
    left: Float,
    right: Float,
    modifier: Modifier = Modifier
) {
    val lAnim by animateFloatAsState(targetValue = left.coerceIn(0f, 1f), label = "audio_l")
    val rAnim by animateFloatAsState(targetValue = right.coerceIn(0f, 1f), label = "audio_r")

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(BitPill)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.height(30.dp)
        ) {
            AudioBarColumn(level = lAnim)
            AudioBarColumn(level = rAnim)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("L", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = BitTextPrimary))
            Text("R", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = BitTextPrimary))
        }
    }
}

@Composable
private fun AudioBarColumn(level: Float) {
    val segments = 5
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in segments - 1 downTo 0) {
            val threshold = (i + 1).toFloat() / segments
            val active = level >= threshold * 0.85f
            val color = when {
                !active -> Color.White.copy(alpha = 0.22f)
                i == segments - 1 -> Color(0xFFFF453A)
                i == segments - 2 -> BitYellow
                else -> Color.White
            }
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun FocusReticleOverlay(
    pointNorm: Pair<Float, Float>?,
    locked: Boolean,
    viewWidthPx: Float,
    viewHeightPx: Float
) {
    AnimatedVisibility(
        visible = pointNorm != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        if (pointNorm != null) {
            val sizePx = 68f * 2.5f
            val offsetX = (pointNorm.first * viewWidthPx - sizePx / 2f).roundToInt()
            val offsetY = (pointNorm.second * viewHeightPx - sizePx / 2f).roundToInt()
            Column(
                modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .border(
                            width = 1.6.dp,
                            color = BitYellow,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (locked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "AF/AE locked",
                            tint = BitYellow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (locked) {
                    Text(
                        text = "AF/AE LOCK",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = BitBlack,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(BitYellow)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FoodFocusCircleOverlay(
    centerNorm: Pair<Float, Float>,
    onMove: (Pair<Float, Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val nx = (change.position.x / size.width).coerceIn(0.15f, 0.85f)
                    val ny = (change.position.y / size.height).coerceIn(0.15f, 0.85f)
                    onMove(nx to ny)
                }
            }
    ) {
        val cx = size.width * centerNorm.first
        val cy = size.height * centerNorm.second
        val r = kotlin.math.min(size.width, size.height) * 0.25f
        drawCircle(
            color = Color.White.copy(alpha = 0.8f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawCircle(
            color = BitYellow.copy(alpha = 0.25f),
            radius = r + 6.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
