package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalUserPrefs
import com.example.data.remote.BackendErrorKind
import com.example.data.remote.BackendHealthState
import com.example.data.remote.DriveFolderItem
import com.example.model.AudioQuality
import com.example.model.CatalogSongDto
import com.example.model.StorageStats
import com.example.model.SyncStatusDto
import com.example.model.ThemeMode
import com.example.model.UserProfileDto
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LegalDocumentDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.ZingBrandLogo
import com.example.ui.components.ZingLegalCopy
import com.example.ui.components.formatBytes
import com.example.ui.theme.ZingEmerald
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingGoldBright
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    prefs: LocalUserPrefs,
    userProfile: UserProfileDto?,
    storageStats: StorageStats,
    backendHealth: BackendHealthState,
    isAdmin: Boolean,
    isConnectingDrive: Boolean,
    isSyncingDrive: Boolean,
    driveFolders: List<DriveFolderItem>,
    isLoadingDriveFolders: Boolean,
    onBack: () -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateQuality: (AudioQuality) -> Unit,
    onUpdateGapless: (Boolean) -> Unit,
    onUpdateStreamWifi: (Boolean) -> Unit,
    onUpdateDownloadWifi: (Boolean) -> Unit,
    onRefreshBackend: () -> Unit,
    onConnectDrive: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onLoadDriveFolders: (String?) -> Unit,
    onSelectDriveFolder: (String) -> Unit,
    onTriggerSync: () -> Unit,
    onClearCache: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenDownloadManager: () -> Unit,
    onOpenAdminCatalog: () -> Unit,
    onSignOut: () -> Unit
) {
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDisconnectDrive by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().testTag("settings_screen")) {
        SimpleTopBar(title = "Settings", onBack = onBack)

        LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
            item {
                SectionHeader(title = "Account")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable(onClick = onOpenProfile),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AccountCircle, null, modifier = Modifier.size(40.dp), tint = ZingGold)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(userProfile?.displayName?.ifBlank { "Zing Listener" } ?: "Zing Listener", style = MaterialTheme.typography.titleMedium)
                            Text(userProfile?.email?.ifBlank { "Google Account" } ?: "Signed in", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                SectionHeader(title = "Appearance")
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onUpdateTheme(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "Audio Quality")
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AudioQuality.entries.forEach { q ->
                        val selected = prefs.audioQuality == q
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateQuality(q) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                0.75.dp,
                                if (selected) ZingGold else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(q.label, style = MaterialTheme.typography.bodyLarge)
                                Text(q.bitrateLabel, style = MaterialTheme.typography.labelSmall, color = ZingGoldBright)
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Playback & Downloads")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        SettingsSwitchRow(
                            title = "Gapless playback",
                            subtitle = "Seamless transitions between consecutive album tracks",
                            checked = prefs.gaplessPlayback,
                            onCheckedChange = onUpdateGapless
                        )
                        HorizontalDivider()
                        SettingsSwitchRow(
                            title = "Stream on Wi-Fi only",
                            subtitle = "Pause cloud streaming on cellular data",
                            checked = prefs.streamOnWifiOnly,
                            onCheckedChange = onUpdateStreamWifi
                        )
                        HorizontalDivider()
                        SettingsSwitchRow(
                            title = "Download on Wi-Fi only",
                            subtitle = "Save mobile data when saving songs offline",
                            checked = prefs.downloadOnWifiOnly,
                            onCheckedChange = onUpdateDownloadWifi
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "Storage & Cache")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storage, null, tint = ZingGold)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Offline downloads: ${formatBytes(storageStats.downloadedBytes)}", style = MaterialTheme.typography.titleSmall)
                                Text("Cache: ${formatBytes(storageStats.cacheBytes)} • Free space: ${formatBytes(storageStats.freeDeviceBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onOpenDownloadManager, modifier = Modifier.weight(1f)) {
                                Text("Manage Offline")
                            }
                            OutlinedButton(onClick = onClearCache, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.CleaningServices, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear Cache")
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Google Drive Music Cloud")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val (statusLabel, statusDetail, statusColor) = when (backendHealth) {
                            is BackendHealthState.NotConfigured -> Triple(
                                "Not Connected",
                                "Cloud streaming is not linked on this build yet. Your offline downloads and device music work anytime.",
                                MaterialTheme.colorScheme.error
                            )
                            is BackendHealthState.Checking -> Triple(
                                "Checking...",
                                "Checking cloud music and Google Drive library status.",
                                ZingGold
                            )
                            is BackendHealthState.Connected -> {
                                val syncStamp = backendHealth.lastSyncedAt?.let { " • Updated recently" } ?: ""
                                when {
                                    backendHealth.needsReconnect -> Triple(
                                        "Reconnect Required",
                                        "Google Drive permission for ${backendHealth.driveConnectedEmail.ifBlank { "your account" }} expired or was revoked. Tap Reconnect Google Drive below.",
                                        MaterialTheme.colorScheme.error
                                    )
                                    !backendHealth.driveCredentialsConfigured && backendHealth.oauthClientConfigured -> Triple(
                                        "Ready to Link",
                                        "Sign in with your Google account once to grant read-only access to your Google Drive music folder.",
                                        ZingGold
                                    )
                                    !backendHealth.driveCredentialsConfigured -> Triple(
                                        "Setup Needed",
                                        "Music Cloud is online, waiting for Google Drive access configuration.",
                                        MaterialTheme.colorScheme.error
                                    )
                                    !backendHealth.driveFolderConfigured -> Triple(
                                        "Choose Music Folder",
                                        "Connected as ${backendHealth.driveConnectedEmail.ifBlank { "your Google account" }}. Pick the Google Drive folder that holds your music.",
                                        ZingGold
                                    )
                                    else -> {
                                        val folderText = backendHealth.driveFolderName.ifBlank { "Google Drive Folder" }
                                        val acctText = backendHealth.driveConnectedEmail.ifBlank { "Google Account" }
                                        Triple(
                                            "Connected",
                                            "Account: $acctText\nFolder: $folderText • ${backendHealth.totalTracks} songs$syncStamp",
                                            ZingEmerald
                                        )
                                    }
                                }
                            }
                            is BackendHealthState.Error -> {
                                val label = when (backendHealth.errorKind) {
                                    BackendErrorKind.NO_INTERNET -> "Offline"
                                    BackendErrorKind.AUTHENTICATION_FAILED -> "Session Needed"
                                    BackendErrorKind.DRIVE_AUTHORIZATION_REQUIRED -> "Connect Drive"
                                    BackendErrorKind.SYNCHRONIZATION_ERROR -> "Sync Paused"
                                    BackendErrorKind.SERVER_UNAVAILABLE -> "Unavailable"
                                }
                                Triple(label, backendHealth.message, MaterialTheme.colorScheme.error)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Cloud Library", style = MaterialTheme.typography.titleSmall)
                            Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = statusColor, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (backendHealth is BackendHealthState.Connected) {
                            if (backendHealth.needsReconnect || (!backendHealth.driveCredentialsConfigured && backendHealth.oauthClientConfigured)) {
                                Button(
                                    onClick = onConnectDrive,
                                    enabled = !isConnectingDrive,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_connect_drive_button")
                                ) {
                                    if (isConnectingDrive) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                    } else {
                                        Icon(Icons.Rounded.Link, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(if (backendHealth.needsReconnect) "Reconnect Google Drive" else "Connect Google Drive")
                                }
                            } else if (backendHealth.driveCredentialsConfigured) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { showFolderPicker = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_choose_folder_button")
                                    ) {
                                        Icon(Icons.Rounded.Folder, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (backendHealth.driveFolderConfigured) "Change Folder" else "Choose Folder")
                                    }
                                    if (isAdmin && backendHealth.driveFolderConfigured) {
                                        Button(
                                            onClick = onTriggerSync,
                                            enabled = !isSyncingDrive,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("settings_sync_drive_button")
                                        ) {
                                            if (isSyncingDrive) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Sync Now")
                                            }
                                        }
                                    }
                                }
                                if (backendHealth.driveAuthMode == "oauth2") {
                                    OutlinedButton(
                                        onClick = { confirmDisconnectDrive = true },
                                        enabled = !isConnectingDrive,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("settings_disconnect_drive_button")
                                    ) {
                                        Icon(Icons.Rounded.LinkOff, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Disconnect Google Drive")
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onRefreshBackend,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_test_backend_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check Connection")
                        }
                    }
                }
            }

            if (isAdmin) {
                item {
                    SectionHeader(title = "Library Management")
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clickable(onClick = onOpenAdminCatalog),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(0.75.dp, ZingGold)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, null, tint = ZingGoldBright)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Cloud Library Manager", style = MaterialTheme.typography.titleSmall)
                                Text("Sync Google Drive songs and edit track details", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = ZingGoldBright)
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Legal & App Info")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPrivacy = true }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PrivacyTip, null, tint = ZingGold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Privacy Policy", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTerms = true }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Gavel, null, tint = ZingGold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Terms & Conditions", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(20.dp))
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Button(
                        onClick = { confirmSignOut = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_logout_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZingBrandLogo(size = 20.dp, cornerRadius = 5.dp, withGoldBorder = false)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Zing Music • Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (confirmSignOut) {
        SignOutConfirmDialog(
            onDismiss = { confirmSignOut = false },
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            }
        )
    }
    if (confirmDisconnectDrive) {
        AlertDialog(
            onDismissRequest = { confirmDisconnectDrive = false },
            title = { Text("Disconnect Google Drive?") },
            text = { Text("This revokes Zing Music's Drive access token. Existing offline downloads on your device will stay playable.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDisconnectDrive = false
                        onDisconnectDrive()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Disconnect") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnectDrive = false }) { Text("Cancel") }
            }
        )
    }
    if (showFolderPicker) {
        val currentFolderId = (backendHealth as? BackendHealthState.Connected)?.driveFolderId.orEmpty()
        DriveFolderPickerDialog(
            folders = driveFolders,
            isLoading = isLoadingDriveFolders,
            selectedFolderId = currentFolderId,
            onDismiss = { showFolderPicker = false },
            onLoadFolders = onLoadDriveFolders,
            onSelectFolder = { folderId ->
                showFolderPicker = false
                onSelectDriveFolder(folderId)
            }
        )
    }
    if (showPrivacy) {
        LegalDocumentDialog("Privacy Policy", ZingLegalCopy.privacyPolicy) { showPrivacy = false }
    }
    if (showTerms) {
        LegalDocumentDialog("Terms & Conditions", ZingLegalCopy.termsAndConditions) { showTerms = false }
    }
}

@Composable
fun DriveFolderPickerDialog(
    folders: List<DriveFolderItem>,
    isLoading: Boolean,
    selectedFolderId: String,
    onDismiss: () -> Unit,
    onLoadFolders: (String?) -> Unit,
    onSelectFolder: (String) -> Unit
) {
    var searchText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onLoadFolders(null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Google Drive Music Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    label = { Text("Search folders") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { onLoadFolders(searchText) }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search folders")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (isLoading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = ZingGold)
                        Spacer(Modifier.width(10.dp))
                        Text("Loading Drive folders...", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (folders.isEmpty()) {
                    Text(
                        text = "No folders found. Create a music folder in Google Drive and tap Search again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(folders, key = { it.id }) { folder ->
                            val isSelected = folder.id == selectedFolderId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectFolder(folder.id) }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (isSelected) ZingGoldBright else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = ZingEmerald, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun UserProfileScreen(
    userProfile: UserProfileDto?,
    emailFallback: String,
    photoFallback: String,
    accountCreatedMs: Long,
    providerLabel: String,
    likedCount: Int,
    playlistCount: Int,
    downloadedCount: Int,
    onBack: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var draftName by remember(userProfile?.displayName) {
        mutableStateOf(userProfile?.displayName ?: "Zing Listener")
    }
    val memberSinceText = remember(accountCreatedMs) {
        if (accountCreatedMs > 0L) {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(accountCreatedMs))
        } else {
            "Active member"
        }
    }

    Column(modifier = Modifier.fillMaxSize().testTag("user_profile_screen")) {
        SimpleTopBar(title = "User Profile", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val photoUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() } ?: photoFallback
            if (photoUrl.isNotBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "Profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(96.dp).clip(CircleShape)
                )
            } else {
                Icon(
                    Icons.Rounded.AccountCircle,
                    contentDescription = "Profile avatar",
                    modifier = Modifier.size(96.dp),
                    tint = ZingGold
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = userProfile?.displayName?.ifBlank { "Zing Listener" } ?: "Zing Listener",
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = { editingName = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit display name", modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = userProfile?.email?.ifBlank { emailFallback } ?: emailFallback,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(0.75.dp, ZingGold.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.VerifiedUser, null, tint = ZingGoldBright, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "$providerLabel • Member since $memberSinceText",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZingGoldBright
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStatBox("Liked", likedCount.toString(), Modifier.weight(1f))
                ProfileStatBox("Playlists", playlistCount.toString(), Modifier.weight(1f))
                ProfileStatBox("Offline", downloadedCount.toString(), Modifier.weight(1f))
            }

            Spacer(Modifier.height(28.dp))
            OutlinedButton(
                onClick = { confirmSignOut = true },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_signout_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }

    if (editingName) {
        AlertDialog(
            onDismissRequest = { editingName = false },
            title = { Text("Update Display Name") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { if (it.length <= 80) draftName = it },
                    label = { Text("Display name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (draftName.isNotBlank()) onUpdateDisplayName(draftName.trim())
                    editingName = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingName = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmSignOut) {
        SignOutConfirmDialog(
            onDismiss = { confirmSignOut = false },
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            }
        )
    }
}

@Composable
private fun SignOutConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign Out of Zing Music?") },
        text = { Text("Your playlists, liked songs, and offline downloads remain safely stored.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_signout_button")
            ) {
                Text("Sign Out")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ProfileStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = ZingGoldBright)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DownloadManagementScreen(
    downloads: List<DownloadedSongEntity>,
    storageStats: StorageStats,
    onBack: () -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearCache: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().testTag("download_management_screen")) {
        SimpleTopBar(title = "Download Management", onBack = onBack)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Storage Usage", style = MaterialTheme.typography.titleMedium)
                Text("Offline tracks: ${storageStats.downloadedCount} (${formatBytes(storageStats.downloadedBytes)})", style = MaterialTheme.typography.bodyMedium)
                Text("App cache: ${formatBytes(storageStats.cacheBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Available device space: ${formatBytes(storageStats.freeDeviceBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onClearCache) {
                    Text("Clear Temporary Cache")
                }
            }
        }

        if (downloads.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.DownloadForOffline,
                title = "No downloads in queue",
                subtitle = "Completed and active offline downloads appear here."
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                items(downloads, key = { it.songId }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (item.status == "COMPLETED") Icons.Rounded.CloudDone else Icons.Rounded.DownloadForOffline,
                                    contentDescription = null,
                                    tint = if (item.status == "COMPLETED") ZingEmerald else ZingGold
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${item.artist} • ${item.status} • ${formatBytes(item.fileSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (item.status == "FAILED") {
                                    IconButton(
                                        onClick = { onRetryDownload(item.songId) },
                                        modifier = Modifier.testTag("retry_download_${item.songId}")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Retry download", tint = ZingGold)
                                    }
                                }
                                if (item.status == "DOWNLOADING") {
                                    IconButton(
                                        onClick = { onCancelDownload(item.songId) },
                                        modifier = Modifier.testTag("cancel_download_${item.songId}")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Cancel download", tint = MaterialTheme.colorScheme.error)
                                    }
                                } else {
                                    IconButton(
                                        onClick = { onRemoveDownload(item.songId) },
                                        modifier = Modifier.testTag("remove_download_${item.songId}")
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove download")
                                    }
                                }
                            }
                            if (item.status == "DOWNLOADING") {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (item.progressPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (item.status == "FAILED" && item.errorMessage.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(item.errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCatalogScreen(
    catalog: List<CatalogSongDto>,
    syncStatus: SyncStatusDto?,
    backendHealth: BackendHealthState,
    isSyncing: Boolean,
    isConnectingDrive: Boolean,
    driveFolders: List<DriveFolderItem>,
    isLoadingDriveFolders: Boolean,
    onBack: () -> Unit,
    onConnectDrive: () -> Unit,
    onLoadDriveFolders: (String?) -> Unit,
    onSelectDriveFolder: (String) -> Unit,
    onTriggerSync: (Boolean) -> Unit,
    onUpdateSong: (String, String, String, String, String, String, String) -> Unit
) {
    var editingSong by remember { mutableStateOf<CatalogSongDto?>(null) }
    var showFolderPicker by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().testTag("admin_catalog_screen")) {
        SimpleTopBar(title = "Cloud Library Manager", onBack = onBack)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Google Drive Music Cloud", style = MaterialTheme.typography.titleMedium)
                val connectedHealth = backendHealth as? BackendHealthState.Connected
                val folderLine = connectedHealth?.driveFolderName?.takeIf { it.isNotBlank() }?.let { " • Folder: $it" } ?: ""
                val displayStatus = when (syncStatus?.status) {
                    "syncing" -> "Syncing..."
                    "error" -> "Needs Attention"
                    else -> "Ready"
                }
                Text(
                    text = "$displayStatus • ${syncStatus?.totalTracks ?: catalog.size} songs$folderLine",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (syncStatus?.status == "syncing" && (syncStatus.lastProcessedCount > 0L)) {
                    Text(
                        text = "Processed ${syncStatus.lastProcessedCount} files...",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZingGoldBright
                    )
                }
                if (connectedHealth != null && (connectedHealth.needsReconnect || (!connectedHealth.driveCredentialsConfigured && connectedHealth.oauthClientConfigured))) {
                    Button(onClick = onConnectDrive, enabled = !isConnectingDrive) {
                        Icon(Icons.Rounded.Link, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (connectedHealth.needsReconnect) "Reconnect Google Drive" else "Connect Google Drive")
                    }
                }
                if (!syncStatus?.lastError.isNullOrBlank()) {
                    Text(
                        text = syncStatus.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onTriggerSync(false) }, enabled = !isSyncing) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync")
                        }
                    }
                    OutlinedButton(onClick = { onTriggerSync(true) }, enabled = !isSyncing) {
                        Text("Full Rescan")
                    }
                    if (connectedHealth?.driveCredentialsConfigured == true) {
                        OutlinedButton(onClick = { showFolderPicker = true }) {
                            Icon(Icons.Rounded.Folder, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Folder")
                        }
                    }
                }
            }
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 128.dp)) {
            items(catalog, key = { it.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingSong = item }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val hiddenSuffix = if (item.availabilityStatus != "available") " • Hidden" else ""
                        Text(
                            "${item.artist} • ${item.language}$hiddenSuffix",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { editingSong = item }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit song details")
                    }
                }
            }
        }
    }

    editingSong?.let { target ->
        var title by remember { mutableStateOf(target.title) }
        var artist by remember { mutableStateOf(target.artist) }
        var album by remember { mutableStateOf(target.album) }
        var genre by remember { mutableStateOf(target.genre) }
        var language by remember { mutableStateOf(target.language) }
        var availability by remember { mutableStateOf(target.availabilityStatus) }

        AlertDialog(
            onDismissRequest = { editingSong = null },
            title = { Text("Edit Catalog Metadata") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true)
                    OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album") }, singleLine = true)
                    OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true)
                    OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("available", "unavailable").forEach { st ->
                            FilterChip(
                                selected = availability == st,
                                onClick = { availability = st },
                                label = { Text(st) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val valid = title.isNotBlank() && artist.isNotBlank() && album.isNotBlank() && genre.isNotBlank() && language.isNotBlank()
                Button(
                    enabled = valid,
                    onClick = {
                        onUpdateSong(target.id, title, artist, album, genre, language, availability)
                        editingSong = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingSong = null }) { Text("Cancel") }
            }
        )
    }

    if (showFolderPicker) {
        val currentFolderId = (backendHealth as? BackendHealthState.Connected)?.driveFolderId.orEmpty()
        DriveFolderPickerDialog(
            folders = driveFolders,
            isLoading = isLoadingDriveFolders,
            selectedFolderId = currentFolderId,
            onDismiss = { showFolderPicker = false },
            onLoadFolders = onLoadDriveFolders,
            onSelectFolder = { folderId ->
                showFolderPicker = false
                onSelectDriveFolder(folderId)
            }
        )
    }
}
