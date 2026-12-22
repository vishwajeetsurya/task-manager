package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.alarm.AlarmPermissionStatus
import com.example.alarm.AlarmPermissions
import com.example.data.model.ReminderMode
import com.example.ui.theme.UdayaThemeExtras

/**
 * Reusable Reminder Mode picker (`Off` | `Notification` | `Alarm`) displayed whenever
 * a task or habit has a reminder time set.
 *
 * Choosing `Alarm` checks POST_NOTIFICATIONS (API 33+), SCHEDULE_EXACT_ALARM (API 31+),
 * and USE_FULL_SCREEN_INTENT (API 34+) contextually and offers a calm explainer dialog
 * with system Settings links plus a graceful Notification fallback.
 */
@Composable
fun ReminderModePicker(
    selectedMode: ReminderMode,
    onModeChange: (ReminderMode) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "reminder_mode"
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showPermissionDialog by remember { mutableStateOf(false) }
    var permissionStatus by remember { mutableStateOf(AlarmPermissions.check(context)) }

    // Re-check permissions when returning from system settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val updated = AlarmPermissions.check(context)
                permissionStatus = updated
                if (showPermissionDialog && updated.allGranted) {
                    showPermissionDialog = false
                    onModeChange(ReminderMode.ALARM)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        val updated = AlarmPermissions.check(context)
        permissionStatus = updated
        if (updated.allGranted) {
            showPermissionDialog = false
            onModeChange(ReminderMode.ALARM)
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.reminder_mode_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val options = listOf(
                Triple(ReminderMode.OFF, R.string.reminder_mode_off, Icons.Outlined.NotificationsOff),
                Triple(ReminderMode.NOTIFICATION, R.string.reminder_mode_notification, Icons.Outlined.Notifications),
                Triple(ReminderMode.ALARM, R.string.reminder_mode_alarm, Icons.Outlined.Alarm)
            )
            options.forEach { (mode, labelRes, icon) ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = {
                        if (mode == ReminderMode.ALARM) {
                            val current = AlarmPermissions.check(context)
                            permissionStatus = current
                            if (current.allGranted) {
                                onModeChange(ReminderMode.ALARM)
                            } else {
                                showPermissionDialog = true
                            }
                        } else {
                            onModeChange(mode)
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(stringResource(labelRes)) },
                    colors = chipColors,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_${mode.name.lowercase()}")
                )
            }
        }
        if (selectedMode == ReminderMode.ALARM) {
            Text(
                text = stringResource(R.string.reminder_mode_alarm_desc),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showPermissionDialog) {
        AlarmPermissionExplainerDialog(
            status = permissionStatus,
            onRequestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onOpenExactSettings = {
                runCatching { context.startActivity(AlarmPermissions.exactAlarmSettingsIntent(context)) }
            },
            onOpenFullScreenSettings = {
                runCatching { context.startActivity(AlarmPermissions.fullScreenIntentSettingsIntent(context)) }
            },
            onUseNotificationFallback = {
                showPermissionDialog = false
                onModeChange(ReminderMode.NOTIFICATION)
            },
            onDismiss = { showPermissionDialog = false }
        )
    }
}

@Composable
private fun AlarmPermissionExplainerDialog(
    status: AlarmPermissionStatus,
    onRequestNotifications: () -> Unit,
    onOpenExactSettings: () -> Unit,
    onOpenFullScreenSettings: () -> Unit,
    onUseNotificationFallback: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.alarm_perm_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.alarm_perm_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PermissionActionRow(
                    label = stringResource(R.string.alarm_perm_notif_label),
                    granted = status.hasNotifications,
                    onAllow = onRequestNotifications
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PermissionActionRow(
                        label = stringResource(R.string.alarm_perm_exact_label),
                        granted = status.hasExactAlarm,
                        onAllow = onOpenExactSettings
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    PermissionActionRow(
                        label = stringResource(R.string.alarm_perm_fullscreen_label),
                        granted = status.hasFullScreenIntent,
                        onAllow = onOpenFullScreenSettings
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onUseNotificationFallback) {
                Text(stringResource(R.string.alarm_perm_use_notification_fallback))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun PermissionActionRow(
    label: String,
    granted: Boolean,
    onAllow: () -> Unit
) {
    val extended = UdayaThemeExtras.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = extended.success,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.alarm_perm_granted),
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.success
                )
            }
        } else {
            TextButton(onClick = onAllow) {
                Text(stringResource(R.string.alarm_perm_open_settings))
            }
        }
    }
}
