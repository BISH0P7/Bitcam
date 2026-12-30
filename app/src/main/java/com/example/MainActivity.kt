package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Route
import com.example.model.VolumeKeyAction
import com.example.ui.screens.AdvancedVideoScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.DeviceSupportScreen
import com.example.ui.screens.PermissionGate
import com.example.ui.screens.QuickGalleryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BitCamTheme
import com.example.viewmodel.CameraViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: CameraViewModel by viewModels()
    private val volumeShutterTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )

        setContent {
            BitCamTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()

                var hasCameraPerm by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var cameraPermDeniedOnce by remember { mutableStateOf(false) }

                var hasAudioPerm by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }

                val cameraPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasCameraPerm = granted
                    if (!granted) cameraPermDeniedOnce = true
                }

                val audioPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasAudioPerm = granted
                    if (!granted) {
                        viewModel.setToast("Recording without microphone audio")
                    }
                }

                val locationPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    if (!granted) {
                        viewModel.updateSettings { it.copy(locationTags = false) }
                        viewModel.setToast("Location tags disabled (permission denied)")
                    }
                }

                // Request camera permission cleanly on first launch
                LaunchedEffect(Unit) {
                    if (!hasCameraPerm) {
                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }
                }

                // Keep screen awake ONLY while viewing the active camera preview
                DisposableEffect(uiState.route, hasCameraPerm) {
                    val keepOn = uiState.route == Route.CAMERA && hasCameraPerm
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                // Back navigation for sub-screens and drawers
                BackHandler(
                    enabled = uiState.route != Route.CAMERA || uiState.showMoreDrawer || uiState.showModeEditor
                ) {
                    viewModel.navigateBack()
                }

                if (!hasCameraPerm) {
                    PermissionGate(
                        permanentlyDenied = cameraPermDeniedOnce && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA),
                        onRequestPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) }
                    )
                } else {
                    Crossfade(
                        targetState = uiState.route,
                        label = "route_transition"
                    ) { route ->
                        when (route) {
                            Route.CAMERA -> CameraScreen(
                                uiState = uiState,
                                settings = settings,
                                capabilities = capabilities,
                                hasAudioPermission = hasAudioPerm,
                                volumeShutterTick = volumeShutterTick.intValue,
                                onRequestAudioPermission = {
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                viewModel = viewModel
                            )

                            Route.SETTINGS -> SettingsScreen(
                                settings = settings,
                                capabilities = capabilities,
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onOpenAdvancedVideo = { viewModel.navigate(Route.ADVANCED_VIDEO) },
                                onOpenDeviceSupport = { viewModel.navigate(Route.DEVICE_SUPPORT) },
                                onRequestLocationPermission = {
                                    locationPermLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                onResetSettings = { viewModel.resetSettings() },
                                onBack = { viewModel.navigateBack() }
                            )

                            Route.ADVANCED_VIDEO -> AdvancedVideoScreen(
                                settings = settings,
                                capabilities = capabilities,
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onBack = { viewModel.navigateBack() }
                            )

                            Route.DEVICE_SUPPORT -> DeviceSupportScreen(
                                capabilities = capabilities,
                                freeStorageMb = uiState.freeStorageMb,
                                isOverheating = uiState.isOverheating,
                                onBack = { viewModel.navigateBack() }
                            )

                            Route.GALLERY -> QuickGalleryScreen(
                                items = uiState.recentMedia,
                                selectedIndex = uiState.selectedGalleryIndex,
                                onSelectIndex = { viewModel.selectGalleryIndex(it) },
                                onDelete = { viewModel.deleteGalleryItem(it) },
                                onBack = { viewModel.navigateBack() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (viewModel.uiState.value.route == Route.CAMERA) {
            val action = viewModel.settings.value.volumeKeyAction
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    when (action) {
                        VolumeKeyAction.CAPTURE -> {
                            volumeShutterTick.intValue++
                            return true
                        }
                        VolumeKeyAction.ZOOM -> {
                            viewModel.setZoomRatio(viewModel.uiState.value.zoomRatio + 0.4f)
                            return true
                        }
                        VolumeKeyAction.VOLUME -> Unit
                    }
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    when (action) {
                        VolumeKeyAction.CAPTURE -> {
                            volumeShutterTick.intValue++
                            return true
                        }
                        VolumeKeyAction.ZOOM -> {
                            viewModel.setZoomRatio(viewModel.uiState.value.zoomRatio - 0.4f)
                            return true
                        }
                        VolumeKeyAction.VOLUME -> Unit
                    }
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory()
    }
}
