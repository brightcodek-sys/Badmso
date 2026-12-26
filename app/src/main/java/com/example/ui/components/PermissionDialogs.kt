package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.permissions.BluetoothPermissionHelper
import com.example.ui.theme.ActionShoot
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.FloodlightWhite
import com.example.ui.theme.PitchBorder
import com.example.ui.theme.PitchCard
import com.example.ui.theme.PitchObsidian

@Composable
fun BluetoothRationaleDialog(
    missingPermissions: List<String>,
    onGrantClick: () -> Unit,
    onUseLoopbackClick: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PitchCard,
        titleContentColor = FloodlightWhite,
        textContentColor = ChalkMuted,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Bluetooth,
                contentDescription = null,
                tint = ElectricLime,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.perm_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.perm_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkMuted
                )
                if (missingPermissions.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PitchObsidian)
                            .border(1.dp, PitchBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        missingPermissions.forEach { perm ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = ElectricLime,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = BluetoothPermissionHelper.friendlyPermissionName(perm),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FloodlightWhite
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricLime,
                    contentColor = PitchObsidian
                ),
                modifier = Modifier.testTag("perm_rationale_grant_button")
            ) {
                Text(
                    text = stringResource(R.string.perm_dialog_allow),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onUseLoopbackClick,
                modifier = Modifier.testTag("perm_rationale_loopback_button")
            ) {
                Text(
                    text = stringResource(R.string.perm_dialog_later),
                    color = ChalkMuted,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

@Composable
fun BluetoothDeniedDialog(
    permanentlyDenied: Boolean,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onUseLoopback: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PitchCard,
        titleContentColor = FloodlightWhite,
        textContentColor = ChalkMuted,
        icon = {
            Icon(
                imageVector = Icons.Rounded.BluetoothDisabled,
                contentDescription = null,
                tint = ActionShoot,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.perm_denied_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.perm_denied_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (permanentlyDenied) {
                        "Tip: Android requires enabling Nearby Devices manually from App Settings."
                    } else {
                        "Tip: Tap Try Again to reopen the system permission prompt."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = FloodlightWhite
                )
            }
        },
        confirmButton = {
            if (permanentlyDenied) {
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricLime,
                        contentColor = PitchObsidian
                    ),
                    modifier = Modifier.testTag("perm_denied_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.perm_open_settings),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricLime,
                        contentColor = PitchObsidian
                    ),
                    modifier = Modifier.testTag("perm_denied_retry_button")
                ) {
                    Text(
                        text = stringResource(R.string.perm_retry),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onUseLoopback,
                modifier = Modifier.testTag("perm_denied_loopback_button")
            ) {
                Text(
                    text = stringResource(R.string.perm_dialog_later),
                    color = FloodlightWhite,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}
