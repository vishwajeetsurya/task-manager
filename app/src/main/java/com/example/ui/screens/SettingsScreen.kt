package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.alarm.AlarmMath
import com.example.data.backup.BackupValidationResult
import com.example.data.backup.UdayaBackupPayload
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import com.example.ui.theme.UdayaThemeExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onMorningReminderChange: (Boolean) -> Unit,
    onQuietHoursChange: (Boolean, Int, Int) -> Unit,
    onAllowAlarmsDuringQuietHoursChange: (Boolean) -> Unit = {},
    onExportBackupJson: suspend () -> String,
    onValidateBackupJson: (String) -> BackupValidationResult,
    onConfirmImportBackup: (UdayaBackupPayload, (Boolean) -> Unit) -> Unit,
    onOpenPrivacyInfo: () -> Unit,
    onDeleteAllData: (() -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var nameDraft by remember(preferences.displayName) { mutableStateOf(preferences.displayName) }
    var nameTouched by remember { mutableStateOf(false) }
    val isNameValid = AlarmMath.isValidDisplayName(nameDraft)
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var pendingImportPayload by remember { mutableStateOf<UdayaBackupPayload?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val timeFormatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onMorningReminderChange(true)
        } else {
            permissionDeniedNote = true
            onMorningReminderChange(false)
        }
    }

    // Zero-permission SAF JSON Export
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val json = onExportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
            }.isSuccess
            onShowMessage(
                context.getString(
                    if (ok) R.string.backup_export_success else R.string.backup_export_failed
                )
            )
        }
    }

    // Zero-permission SAF JSON Import
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: ""
                }
            }.getOrDefault("")
            when (val result = onValidateBackupJson(raw)) {
                is BackupValidationResult.Valid -> pendingImportPayload = result.payload
                is BackupValidationResult.Invalid -> {
                    onShowMessage(context.getString(R.string.backup_import_invalid))
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Appearance
        item(key = "settings_appearance") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_appearance),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val labelRes = when (mode) {
                            ThemeMode.SYSTEM -> R.string.theme_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                        }
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.settings_dynamic_color),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.settings_dynamic_color_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.dynamicColor,
                            onCheckedChange = onDynamicColorChange,
                            modifier = Modifier.testTag("dynamic_color_switch")
                        )
                    }
                }
            }
        }

        // Language
        item(key = "settings_language") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_language),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.language == AppLanguage.SYSTEM,
                            onClick = { onLanguageChange(AppLanguage.SYSTEM) },
                            label = { Text(stringResource(R.string.lang_system)) },
                            modifier = Modifier.testTag("lang_chip_system")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.language == AppLanguage.ENGLISH,
                            onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                            label = { Text(stringResource(R.string.lang_english)) },
                            modifier = Modifier.testTag("lang_chip_en")
                        )
                        FilterChip(
                            selected = preferences.language == AppLanguage.MARATHI,
                            onClick = { onLanguageChange(AppLanguage.MARATHI) },
                            label = { Text(stringResource(R.string.lang_marathi)) },
                            modifier = Modifier.testTag("lang_chip_mr")
                        )
                    }
                }
            }
        }

        // Personalization
        item(key = "settings_profile") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.settings_profile),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        nameTouched = true
                    },
                    label = { Text(stringResource(R.string.settings_display_name)) },
                    isError = (nameTouched || preferences.displayName.isBlank()) && !isNameValid,
                    supportingText = {
                        Text(
                            if ((nameTouched || preferences.displayName.isBlank()) && !isNameValid) {
                                stringResource(R.string.settings_display_name_error_required)
                            } else {
                                stringResource(R.string.settings_display_name_hint)
                            }
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_display_name_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    UdayaButton(
                        text = stringResource(R.string.action_save),
                        onClick = { onDisplayNameChange(nameDraft.trim()) },
                        variant = UdayaButtonVariant.TONAL,
                        enabled = isNameValid && nameDraft.trim() != preferences.displayName,
                        modifier = Modifier.testTag("settings_display_name_save_button")
                    )
                }
            }
        }

        // Reminders & Quiet Hours
        item(key = "settings_reminders") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_morning_reminder),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.settings_morning_reminder_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = preferences.morningReminderEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    permissionDeniedNote = false
                                    onMorningReminderChange(true)
                                } else {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onMorningReminderChange(enable)
                            }
                        }
                    )
                }
                if (permissionDeniedNote) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.permission_notif_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Quiet Hours
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_quiet_hours),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.settings_quiet_hours_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = preferences.quietHoursEnabled,
                        onCheckedChange = { enabled ->
                            onQuietHoursChange(
                                enabled,
                                preferences.quietHoursStartMinutes,
                                preferences.quietHoursEndMinutes
                            )
                        },
                        modifier = Modifier.testTag("quiet_hours_switch")
                    )
                }
                if (preferences.quietHoursEnabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val startTime = LocalTime.of(
                        preferences.quietHoursStartMinutes / 60,
                        preferences.quietHoursStartMinutes % 60
                    )
                    val endTime = LocalTime.of(
                        preferences.quietHoursEndMinutes / 60,
                        preferences.quietHoursEndMinutes % 60
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AssistChip(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m ->
                                        onQuietHoursChange(true, h * 60 + m, preferences.quietHoursEndMinutes)
                                    },
                                    startTime.hour,
                                    startTime.minute,
                                    false
                                ).show()
                            },
                            label = {
                                Text("${stringResource(R.string.settings_quiet_start)}: ${startTime.format(timeFormatter)}")
                            }
                        )
                        AssistChip(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m ->
                                        onQuietHoursChange(true, preferences.quietHoursStartMinutes, h * 60 + m)
                                    },
                                    endTime.hour,
                                    endTime.minute,
                                    false
                                ).show()
                            },
                            label = {
                                Text("${stringResource(R.string.settings_quiet_end)}: ${endTime.format(timeFormatter)}")
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_allow_alarms_quiet_hours),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = stringResource(R.string.settings_allow_alarms_quiet_hours_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = preferences.allowAlarmsDuringQuietHours,
                            onCheckedChange = onAllowAlarmsDuringQuietHoursChange,
                            modifier = Modifier.testTag("allow_alarms_quiet_hours_switch")
                        )
                    }
                }
            }
        }

        // Local Backup (SAF Export / Import JSON)
        item(key = "settings_backup") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Backup,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_backup_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_backup_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UdayaButton(
                        text = stringResource(R.string.settings_export_json),
                        onClick = {
                            exportLauncher.launch("udaya-backup-${LocalDate.now()}.json")
                        },
                        variant = UdayaButtonVariant.TONAL,
                        leadingIcon = Icons.Outlined.FileUpload,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_export_json_button")
                    )
                    UdayaButton(
                        text = stringResource(R.string.settings_import_json),
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/*"))
                        },
                        variant = UdayaButtonVariant.OUTLINED,
                        leadingIcon = Icons.Outlined.FileDownload,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_import_json_button")
                    )
                }
            }
        }

        // Offline Privacy Card (clickable -> PrivacyInfoScreen)
        item(key = "settings_privacy") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("settings_privacy_info_card"),
                onClick = onOpenPrivacyInfo,
                containerColor = UdayaThemeExtras.colors.successContainer.copy(alpha = 0.6f),
                borderColor = null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = UdayaThemeExtras.colors.success,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_privacy_info),
                            style = MaterialTheme.typography.titleSmall,
                            color = UdayaThemeExtras.colors.onSuccessContainer
                        )
                        Text(
                            text = stringResource(R.string.settings_privacy_info_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = UdayaThemeExtras.colors.onSuccessContainer.copy(alpha = 0.85f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = UdayaThemeExtras.colors.onSuccessContainer
                    )
                }
            }
        }

        // Delete All Data
        item(key = "settings_delete_all") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("settings_delete_all_card"),
                onClick = { showDeleteAllDialog = true },
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_delete_all),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = stringResource(R.string.settings_delete_all_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "settings_replay_onboarding") {
            UdayaButton(
                text = stringResource(R.string.onboarding_replay),
                onClick = onReplayOnboarding,
                variant = UdayaButtonVariant.OUTLINED,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            )
        }

        item(key = "settings_version") {
            Text(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Confirm Backup Import
    pendingImportPayload?.let { payload ->
        val exportedDate = Instant.ofEpochMilli(payload.exportedAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(dateFormatter)
        AlertDialog(
            onDismissRequest = { pendingImportPayload = null },
            title = { Text(stringResource(R.string.backup_import_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.backup_import_confirm_body,
                        payload.schemaVersion,
                        exportedDate
                    )
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingImportPayload = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImportPayload = null
                        onConfirmImportBackup(payload) { ok ->
                            onShowMessage(
                                context.getString(
                                    if (ok) R.string.backup_import_success else R.string.backup_import_invalid
                                )
                            )
                        }
                    }
                ) {
                    Text(stringResource(R.string.backup_import_confirm_action))
                }
            }
        )
    }

    // Confirm Delete All Data
    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text(stringResource(R.string.delete_all_confirm_title)) },
            text = { Text(stringResource(R.string.delete_all_confirm_body)) },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        onDeleteAllData {
                            onShowMessage(context.getString(R.string.delete_all_done_snackbar))
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.delete_all_confirm_action))
                }
            }
        )
    }
}
