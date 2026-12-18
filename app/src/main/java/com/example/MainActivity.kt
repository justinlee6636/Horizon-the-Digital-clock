package com.example

import android.Manifest
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.model.ThemeMode
import com.example.ui.HorizonApp
import com.example.ui.HorizonViewModel
import com.example.ui.theme.HorizonTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HorizonViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or ViewModel operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val samiState by viewModel.samiUiState.collectAsStateWithLifecycle()

            var startListeningAfterMicGrant by remember { mutableStateOf(false) }

            val locationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                viewModel.onLocationPermissionResult(granted)
            }

            val micPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                viewModel.onMicPermissionResult(
                    granted = granted,
                    startListeningNow = startListeningAfterMicGrant,
                    showErrorOnDeny = true
                )
                startListeningAfterMicGrant = false
            }

            val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                viewModel.refreshBluetoothDevices()
            }

            val startupPermissionsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                if (Manifest.permission.ACCESS_COARSE_LOCATION in results) {
                    viewModel.onLocationPermissionResult(
                        results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    )
                }
                if (Manifest.permission.RECORD_AUDIO in results) {
                    viewModel.onMicPermissionResult(
                        granted = results[Manifest.permission.RECORD_AUDIO] == true,
                        startListeningNow = false,
                        showErrorOnDeny = false
                    )
                }
            }

            var startupPrompted by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (startupPrompted) return@LaunchedEffect
                startupPrompted = true
                val needed = buildList {
                    if (!uiState.hasLocationPermission) {
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                    if (uiState.settings.samiWakeWordEnabled && !samiState.hasMicPermission) {
                        add(Manifest.permission.RECORD_AUDIO)
                    }
                }
                if (needed.isNotEmpty()) {
                    startupPermissionsLauncher.launch(needed.toTypedArray())
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            viewModel.syncPermissionState()
                            viewModel.onForegroundChanged(true)
                        }
                        Lifecycle.Event.ON_PAUSE -> {
                            viewModel.onForegroundChanged(false)
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val keepScreenOn = uiState.settings.alwaysOnKeepScreenAwake ||
                uiState.isAodMode ||
                uiState.isLandscapeFullscreen ||
                samiState.isOpen
            LaunchedEffect(keepScreenOn) {
                if (keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val targetBrightness = if (uiState.nightDimStage == com.example.ui.NightDimStage.OFF) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                uiState.effectiveWindowBrightness
            }
            LaunchedEffect(targetBrightness) {
                val attrs = window.attributes
                if (attrs.screenBrightness != targetBrightness) {
                    attrs.screenBrightness = targetBrightness
                    window.attributes = attrs
                }
            }

            LaunchedEffect(uiState.isLandscapeFullscreen) {
                requestedOrientation = if (uiState.isLandscapeFullscreen) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            val effectiveTheme = uiState.effectiveThemeMode
            val isDarkTheme = when (effectiveTheme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val useDarkContent = uiState.isAodMode || isDarkTheme || samiState.isOpen
            val useFullscreen = uiState.settings.immersiveFullscreen ||
                uiState.isAodMode ||
                uiState.isLandscapeFullscreen

            LaunchedEffect(useDarkContent, useFullscreen) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !useDarkContent
                controller.isAppearanceLightNavigationBars = !useDarkContent
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (useFullscreen) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            HorizonTheme(themeMode = effectiveTheme) {
                HorizonApp(
                    uiState = uiState,
                    samiState = samiState,
                    viewModel = viewModel,
                    onRequestLocationPermission = {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    onRequestMicPermission = { startListeningNow ->
                        startListeningAfterMicGrant = startListeningNow
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onRequestBluetoothPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        } else {
                            viewModel.refreshBluetoothDevices()
                        }
                    }
                )
            }
        }
    }
}
