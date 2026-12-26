package com.example.linkpad.ui.settings

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linkpad.audio.SaveSoundPlayer
import com.example.linkpad.data.backup.BackupManager
import com.example.linkpad.data.preferences.AppSettings
import com.example.linkpad.data.preferences.SaveSoundPreset
import com.example.linkpad.data.preferences.VaultPreferences
import com.example.linkpad.notification.LinkNotificationManager
import com.example.linkpad.ui.theme.VaultAccent
import com.example.linkpad.ui.vault.PinSetupDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: VaultPreferences,
    backupManager: BackupManager,
    soundPlayer: SaveSoundPlayer,
    notificationManager: LinkNotificationManager,
    onOpenTrash: () -> Unit,
    onBack: () -> Unit
) {
    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingIncludeHiddenExport by remember { mutableStateOf(false) }

    val quickCapturePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                preferences.setQuickCaptureNotification(true)
                notificationManager.showQuickCaptureBar()
            }
        } else {
            scope.launch { snackbarHostState.showSnackbar("Notification permission required") }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = backupManager.exportToUri(uri, includeHidden = pendingIncludeHiddenExport)
                snackbarHostState.showSnackbar(result.message)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = backupManager.importFromUri(uri)
                snackbarHostState.showSnackbar(result.message)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Settings", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsSectionHeader("Appearance")
            SettingsToggleCard(
                icon = Icons.Rounded.Palette,
                title = "Dynamic Color",
                subtitle = "Use wallpaper colors on Android 12+ (falls back to dark OLED theme)",
                checked = settings.dynamicColorEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { preferences.setDynamicColor(enabled) }
                }
            )

            SettingsSectionHeader("Notifications & Privacy")
            SettingsToggleCard(
                icon = Icons.Rounded.Security,
                title = "Hide content on lockscreen",
                subtitle = "Mask titles, thumbnails, and URLs behind \"LinkPad • Protected item\"",
                checked = settings.hideContentOnLockscreen,
                onCheckedChange = { enabled ->
                    scope.launch { preferences.setHideContentOnLockscreen(enabled) }
                }
            )
            SettingsToggleCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "Quick-Capture Notification Bar",
                subtitle = "Keep a silent ongoing bar with Save Copied Link & New Quick Note",
                checked = settings.quickCaptureNotificationEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !notificationManager.hasNotificationPermission()
                        ) {
                            quickCapturePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            scope.launch {
                                preferences.setQuickCaptureNotification(true)
                                notificationManager.showQuickCaptureBar()
                            }
                        }
                    } else {
                        scope.launch {
                            preferences.setQuickCaptureNotification(false)
                            notificationManager.hideQuickCaptureBar()
                        }
                    }
                }
            )

            SettingsSectionHeader("Save Sound Effect")
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Synthesized Sound Preset", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Tap a preset to preview. Respects device mute/vibrate mode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SaveSoundPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.soundPreset == preset,
                                onClick = {
                                    scope.launch {
                                        preferences.setSaveSoundPreset(preset)
                                        soundPlayer.play(preset)
                                    }
                                },
                                label = { Text(preset.label) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
            }

            SettingsSectionHeader("Hidden Vault & Data")
            SettingsToggleCard(
                icon = Icons.Rounded.VisibilityOff,
                title = "Stealth Mode",
                subtitle = "Hide the lock icon from the top bar. Long-press \"LinkPad\" title to open the Vault.",
                checked = settings.stealthModeEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { preferences.setStealthMode(enabled) }
                }
            )
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = VaultAccent, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.hasPinConfigured) "Vault PIN Configured" else "Set Vault PIN",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Salted SHA-256 hash stored locally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { showPinSetupDialog = true }, shape = RoundedCornerShape(12.dp)) {
                        Text(if (settings.hasPinConfigured) "Change" else "Set PIN")
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                onClick = onOpenTrash
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Recycle Bin", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Restore or permanently delete trashed items.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            SettingsSectionHeader("Backup & Restore")
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Export your links, notes, checklists, and collections as JSON, or restore from a previous backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { showExportDialog = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import")
                        }
                    }
                }
            }

            SettingsSectionHeader("Share Sheet Diagnostics")
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).setType("text/plain")
                    val handlers = context.packageManager.queryIntentActivities(sendIntent, 0)
                    val isRegistered = handlers.any {
                        it.activityInfo.packageName == context.packageName &&
                            it.activityInfo.name.contains("ShareReceiverActivity")
                    }
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (isRegistered) {
                                "OK: LinkPad is registered as a Share Sheet target (${handlers.size} apps found)"
                            } else {
                                "Warning: Share target not detected by PackageManager"
                            }
                        )
                    }
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Test Share Sheet Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tap to verify Android recognizes LinkPad. On Instagram, swipe the bottom share row right and tap \"Share to…\", then long-press LinkPad to pin it at the top.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showPinSetupDialog) {
        PinSetupDialog(
            onDismiss = { showPinSetupDialog = false },
            onPinConfirmed = { newPin ->
                showPinSetupDialog = false
                scope.launch {
                    preferences.savePin(newPin)
                    snackbarHostState.showSnackbar("Vault PIN saved")
                }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Export Backup") },
            text = { Text("Export only main items or include Hidden Vault (requires biometric verification).") },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExportDialog = false
                        pendingIncludeHiddenExport = false
                        exportLauncher.launch("linkpad_backup.json")
                    }
                ) { Text("Main Only") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportDialog = false
                        val activity = context.findFragmentActivity()
                        if (activity != null && canUseBiometric(context)) {
                            promptBiometric(
                                activity = activity,
                                title = "Verify to export Hidden Vault",
                                onSuccess = {
                                    pendingIncludeHiddenExport = true
                                    exportLauncher.launch("linkpad_full_backup.json")
                                },
                                onFailure = {
                                    scope.launch { snackbarHostState.showSnackbar("Authentication required for hidden items") }
                                }
                            )
                        } else {
                            scope.launch { snackbarHostState.showSnackbar("Biometrics unavailable; exporting main items only") }
                            pendingIncludeHiddenExport = false
                            exportLauncher.launch("linkpad_backup.json")
                        }
                    }
                ) { Text("Include Vault") }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun SettingsToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

internal fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}

internal fun canUseBiometric(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    val result = manager.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

internal fun promptBiometric(
    activity: FragmentActivity,
    title: String,
    subtitle: String = "Confirm your identity",
    onSuccess: () -> Unit,
    onFailure: () -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onFailure()
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButtonText("Use PIN")
        .build()
    prompt.authenticate(info)
}
