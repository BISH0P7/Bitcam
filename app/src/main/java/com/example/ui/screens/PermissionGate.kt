package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.PixelCameraLogo
import com.example.ui.theme.BitBlack
import com.example.ui.theme.BitBlue
import com.example.ui.theme.BitTextPrimary
import com.example.ui.theme.BitTextSecondary

@Composable
fun PermissionGate(
    permanentlyDenied: Boolean,
    onRequestPermission: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BitBlack)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PixelCameraLogo(modifier = Modifier.size(96.dp))
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.permission_camera_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.permission_camera_body),
            style = MaterialTheme.typography.bodyMedium.copy(color = BitTextSecondary),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = {
                if (permanentlyDenied) {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                } else {
                    onRequestPermission()
                }
            },
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BitBlue,
                contentColor = BitTextPrimary
            ),
            modifier = Modifier
                .height(50.dp)
                .testTag("grant_camera_permission_button")
        ) {
            Text(
                text = stringResource(
                    if (permanentlyDenied) R.string.permission_open_settings else R.string.permission_grant
                ),
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (permanentlyDenied) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(24.dp)
            ) {
                Text("Retry", color = BitTextPrimary)
            }
        }
    }
}
