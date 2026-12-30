package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DeviceCapabilities
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitGreen
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary
import com.example.ui.theme.BitYellow

/**
 * Displays real CameraCharacteristics reported by the phone, plus explicit reasons
 * why any unsupported modes or features are hidden.
 */
@Composable
fun DeviceSupportScreen(
    capabilities: DeviceCapabilities,
    freeStorageMb: Long,
    isOverheating: Boolean,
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
            title = stringResource(R.string.device_support_title),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader("Device overview")
            SettingsCard {
                InfoRow("Model", capabilities.deviceModel.ifBlank { "Unknown" })
                CardDivider()
                InfoRow("Android", capabilities.androidVersion.ifBlank { "—" })
                CardDivider()
                InfoRow("Low-RAM mode", if (capabilities.isLowRamDevice) "Yes (extra frugal)" else "Standard")
                CardDivider()
                InfoRow("Free storage", if (freeStorageMb >= 0) "$freeStorageMb MB" else "Checking…")
                CardDivider()
                InfoRow("Thermal status", if (isOverheating) "Hot (overlays throttled)" else "Normal")
                CardDivider()
                InfoRow("Concurrent cameras (Dual Rec)", if (capabilities.supportsConcurrentCameras) "Supported" else "Not exposed")
                CardDivider()
                InfoRow("10-bit HLG HDR video", if (capabilities.supportsHdr10BitVideo) "Supported" else "Not exposed")
                CardDivider()
                InfoRow("HEIF still capture", if (capabilities.supportsHeicOutput) "Supported" else "Not exposed")
                CardDivider()
                InfoRow("HEVC video encoder", if (capabilities.supportsHevcEncode) "Supported" else "Not exposed")
            }

            if (capabilities.lenses.isNotEmpty()) {
                SectionHeader("Detected cameras (${capabilities.lenses.size})")
                capabilities.lenses.forEach { lens ->
                    SettingsCard {
                        InfoRow(
                            lens.label,
                            "${lens.hardwareLevelName} · ${lens.maxPhotoMegapixels}MP · %.1fmm".format(lens.focalLengthMm)
                        )
                        CardDivider()
                        val isoText = if (lens.isoMin != null && lens.isoMax != null) "${lens.isoMin}–${lens.isoMax}" else "Auto only"
                        InfoRow("ISO range", isoText)
                        CardDivider()
                        InfoRow(
                            "Capabilities",
                            buildList {
                                if (lens.supportsManualSensor) add("MANUAL")
                                if (lens.supportsRaw) add("RAW")
                                if (lens.supportsOis) add("OIS")
                                if (lens.supportsEis) add("EIS")
                                if (lens.supportsFlatCurve) add("FLAT")
                                if (lens.supportsHighSpeedFps) add("HS-FPS")
                            }.ifEmpty { listOf("Standard Auto") }.joinToString(" · ")
                        )
                    }
                }
            }

            SectionHeader("Mode availability")
            SettingsCard {
                capabilities.modeSupport.forEachIndexed { idx, status ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(status.mode.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp))
                            Text(status.reason, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp))
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (status.supported) BitGreen.copy(alpha = 0.2f)
                                    else BitYellow.copy(alpha = 0.2f)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (status.supported) "ON" else "HIDDEN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (status.supported) BitGreen else BitYellow,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                    if (idx < capabilities.modeSupport.lastIndex) CardDivider()
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp), modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                color = BitTextSecondary,
                fontSize = 12.sp
            )
        )
    }
}
