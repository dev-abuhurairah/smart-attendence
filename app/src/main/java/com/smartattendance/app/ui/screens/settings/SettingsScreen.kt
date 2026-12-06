package com.smartattendance.app.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartattendance.app.core.DateUtils
import com.smartattendance.app.domain.model.LeaveRule
import com.smartattendance.app.domain.model.ThemeMode
import com.smartattendance.app.ui.components.AnimatedFeedbackBanner
import com.smartattendance.app.ui.components.AppTopBar
import com.smartattendance.app.ui.theme.AppTheme
import com.smartattendance.app.ui.theme.BluePrimary
import com.smartattendance.app.ui.theme.StatusAbsent

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCopySemester: () -> Unit,
    onOpenManageCatalog: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    val colors = AppTheme.colors

    var instituteInput by remember(settings.instituteName) { mutableStateOf(settings.instituteName) }
    var thresholdInput by remember(settings.attendanceThreshold) { mutableStateOf(settings.attendanceThreshold.toString()) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showBackupWarning by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.saveLogoFromUri(uri)
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.createBackupToUri(uri)
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Important: Because Smart Attendance is 100% offline, a forgotten PIN cannot be recovered. If forgotten, unlock with fingerprint (if enabled) or clear app data and restore from a backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAbsent
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                        label = { Text("4–6 Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setPin(pin)
                        showPinDialog = false
                    },
                    enabled = pin.length in 4..6,
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                ) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBackupWarning) {
        AlertDialog(
            onDismissRequest = { showBackupWarning = false },
            title = { Text("Private Data Notice") },
            text = { Text("Backup .zip files contain private student names, roll numbers, and attendance records. Store them securely.") },
            confirmButton = {
                Button(
                    onClick = {
                        showBackupWarning = false
                        createBackupLauncher.launch("smart_attendance_backup_${DateUtils.todayIso()}.zip")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                ) { Text("Create Backup") }
            },
            dismissButton = {
                TextButton(onClick = { showBackupWarning = false }) { Text("Cancel") }
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Restore Backup?") },
            text = {
                Text("Restoring replaces ALL current programs, students, and attendance data. An automatic local safety backup will be created first in case anything fails.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreUri = null
                        viewModel.restoreBackupFromUri(uri)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent)
                ) { Text("Restore Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Settings",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedFeedbackBanner(
                message = state.errorMessage,
                isError = true,
                onDismiss = { viewModel.clearMessages() }
            )
            AnimatedFeedbackBanner(
                message = state.statusMessage,
                isError = false,
                onDismiss = { viewModel.clearMessages() }
            )
            if (state.isBusy) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            // Institute Profile
            SettingsSectionLabel("INSTITUTE")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = instituteInput,
                            onValueChange = { instituteInput = it },
                            label = { Text("Institute Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { viewModel.updateInstituteName(instituteInput) },
                            modifier = Modifier.height(42.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                        ) { Text("Save") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { logoPicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text(if (settings.logoPath == null) "Set Logo" else "Change Logo", style = MaterialTheme.typography.labelMedium)
                        }
                        if (settings.logoPath != null) {
                            OutlinedButton(
                                onClick = { viewModel.clearLogo() },
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Text("Remove Logo", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Appearance & Attendance Rules
            SettingsSectionLabel("APPEARANCE & RULES")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.updateThemeMode(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = thresholdInput,
                            onValueChange = { thresholdInput = it.filter(Char::isDigit) },
                            label = { Text("Low Attendance %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { thresholdInput.toIntOrNull()?.let { viewModel.updateThreshold(it) } },
                            modifier = Modifier.height(42.dp)
                        ) { Text("Set") }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    Text("Leave Formula", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = settings.leaveRule == LeaveRule.INCLUDE_LEAVE,
                            onClick = { viewModel.updateLeaveRule(LeaveRule.INCLUDE_LEAVE) },
                            label = { Text("P / (P+A+L)", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = settings.leaveRule == LeaveRule.EXCLUDE_LEAVE,
                            onClick = { viewModel.updateLeaveRule(LeaveRule.EXCLUDE_LEAVE) },
                            label = { Text("P / (P+A)", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Suggest Next Lecture #", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Pre-fills next lecture number when taking attendance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.autoNextLecture,
                            onCheckedChange = { viewModel.updateAutoNextLecture(it) }
                        )
                    }
                }
            }

            // App Lock
            SettingsSectionLabel("SECURITY")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PIN Lock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                if (settings.appLockEnabled) "Enabled (PBKDF2 salted hash)" else "Disabled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (settings.appLockEnabled) {
                            OutlinedButton(
                                onClick = { viewModel.disablePin() },
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) { Text("Disable", style = MaterialTheme.typography.labelMedium) }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text(if (settings.appLockEnabled) "Change" else "Set PIN", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    AnimatedVisibility(
                        visible = settings.appLockEnabled,
                        enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(150)) + fadeOut(tween(150))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("Fingerprint Unlock", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = settings.biometricEnabled,
                                    onCheckedChange = { viewModel.setBiometricEnabled(it) }
                                )
                            }
                        }
                    }
                }
            }

            // Backup & Restore + Data Tools
            SettingsSectionLabel("DATA & BACKUPS")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val lastBackup = if (settings.lastBackupTimestamp == 0L) "Never" else DateUtils.formatDateTime(settings.lastBackupTimestamp)
                    Text("Last Backup: $lastBackup", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Text("Backup Reminder", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7 to "7d", 14 to "14d", 30 to "30d", 0 to "Off").forEach { (days, lbl) ->
                            FilterChip(
                                selected = settings.backupReminderDays == days,
                                onClick = { viewModel.updateBackupReminderDays(days) },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showBackupWarning = true },
                            modifier = Modifier.weight(1f).height(40.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                        ) { Text("Backup (.zip)", style = MaterialTheme.typography.labelMedium) }
                        OutlinedButton(
                            onClick = { openRestoreLauncher.launch(arrayOf("application/zip")) },
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) { Text("Restore", style = MaterialTheme.typography.labelMedium) }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onOpenManageCatalog,
                            modifier = Modifier.weight(1f).height(40.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) { Text("Edit / Manage Data", style = MaterialTheme.typography.labelMedium) }
                        OutlinedButton(
                            onClick = onOpenCopySemester,
                            modifier = Modifier.weight(1f).height(40.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) { Text("Copy Semester", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
    )
}
