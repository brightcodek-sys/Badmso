package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreen
import com.example.model.ControllerPreset
import com.example.permissions.BluetoothPermissionHelper
import com.example.ui.components.BluetoothDeniedDialog
import com.example.ui.components.BluetoothRationaleDialog
import com.example.ui.screens.ControllerScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.theme.PitchPadTheme
import com.example.viewmodel.PitchPadViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: PitchPadViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            PitchPadTheme {
                PitchPadApp(
                    viewModel = viewModel,
                    shouldShowRationale = { permissions ->
                        permissions.any { perm ->
                            ActivityCompat.shouldShowRequestPermissionRationale(this, perm)
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionStatus(showRationaleIfMissing = false)
    }
}

@Composable
private fun PitchPadApp(
    viewModel: PitchPadViewModel,
    shouldShowRationale: (List<String>) -> Boolean
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val deniedKeys = results.filterValues { !it }.keys.toList()
        val anyRationale = shouldShowRationale(deniedKeys)
        viewModel.onPermissionResults(results, anyRationale)
    }

    // Present gentle permission rationale on first launch when Android 12+ BT perms are missing
    LaunchedEffect(Unit) {
        if (!BluetoothPermissionHelper.hasAllBluetoothPermissions(context)) {
            viewModel.requestRationaleDialog()
        }
    }

    Crossfade(
        targetState = uiState.currentScreen,
        animationSpec = tween(durationMillis = 200),
        label = "screen_crossfade"
    ) { screen ->
        when (screen) {
            AppScreen.CONTROLLER -> {
                ControllerScreen(
                    uiState = uiState,
                    onStickChanged = viewModel::onThumbstickChanged,
                    onButtonChanged = viewModel::onButtonChanged,
                    onSelectSlot = viewModel::selectPlayerSlot,
                    onCyclePreset = {
                        val all = ControllerPreset.entries
                        val nextIdx = (all.indexOf(uiState.preset) + 1) % all.size
                        viewModel.applyPreset(all[nextIdx])
                    },
                    onToggleHaptics = viewModel::toggleHaptics,
                    onOpenDiagnostics = viewModel::openDiagnostics,
                    onRequestPermissions = viewModel::requestRationaleDialog,
                    onEnableLoopback = { viewModel.setLoopbackMode(true) }
                )
            }

            AppScreen.DIAGNOSTICS -> {
                DiagnosticsScreen(
                    uiState = uiState,
                    onBack = viewModel::closeDiagnostics,
                    onToggleLoopback = viewModel::setLoopbackMode,
                    onSelectTransport = viewModel::selectTransportMode,
                    onSetRfcommRole = viewModel::setRfcommRole,
                    onStartRfcommServer = viewModel::startRfcommServer,
                    onConnectSelected = viewModel::connectSelectedDevice,
                    onConnectDevice = viewModel::connectToDevice,
                    onDisconnect = viewModel::disconnectTransport,
                    onRefreshDevices = viewModel::refreshPairedDevices,
                    onOpenBluetoothSettings = {
                        runCatching {
                            context.startActivity(BluetoothPermissionHelper.createBluetoothSettingsIntent())
                        }
                    },
                    onRequestPermissions = viewModel::requestRationaleDialog,
                    onSelectPreset = viewModel::applyPreset,
                    onDeadzoneChanged = viewModel::setDeadzone,
                    onTargetHzChanged = viewModel::setTargetHz,
                    onToggleHaptics = viewModel::toggleHaptics,
                    onClearTxLog = viewModel::clearTxLog
                )
            }
        }
    }

    if (uiState.permissions.showRationaleDialog) {
        BluetoothRationaleDialog(
            missingPermissions = uiState.permissions.missingPermissions,
            onGrantClick = {
                viewModel.dismissRationaleDialog()
                val req = BluetoothPermissionHelper.requiredBluetoothPermissions()
                if (req.isNotEmpty()) {
                    permissionLauncher.launch(req)
                } else {
                    viewModel.refreshPermissionStatus(false)
                }
            },
            onUseLoopbackClick = {
                viewModel.setLoopbackMode(true)
            },
            onDismiss = viewModel::dismissRationaleDialog
        )
    }

    if (uiState.permissions.showDeniedSettingsDialog) {
        BluetoothDeniedDialog(
            permanentlyDenied = uiState.permissions.permanentlyDenied,
            onOpenSettings = {
                viewModel.dismissDeniedDialog()
                runCatching {
                    context.startActivity(BluetoothPermissionHelper.createAppSettingsIntent(context))
                }
            },
            onRetry = {
                viewModel.dismissDeniedDialog()
                val req = BluetoothPermissionHelper.requiredBluetoothPermissions()
                if (req.isNotEmpty()) {
                    permissionLauncher.launch(req)
                }
            },
            onUseLoopback = {
                viewModel.setLoopbackMode(true)
            },
            onDismiss = viewModel::dismissDeniedDialog
        )
    }
}
