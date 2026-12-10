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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalUserPrefs
import com.example.data.remote.BackendHealthState
import com.example.model.AudioQuality
import com.example.model.CatalogSongDto
import com.example.model.StorageStats
import com.example.model.SyncStatusDto
import com.example.model.ThemeMode
import com.example.model.UserProfileDto
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatBytes
import com.example.ui.theme.ZingEmerald

@Composable
fun SettingsScreen(
    prefs: LocalUserPrefs,
    userProfile: UserProfileDto?,
    storageStats: StorageStats,
    backendHealth: BackendHealthState,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateQuality: (AudioQuality) -> Unit,
    onUpdateStreamWifi: (Boolean) -> Unit,
    onUpdateDownloadWifi: (Boolean) -> Unit,
    onRefreshBackend: () -> Unit,
    onClearCache: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenDownloadManager: () -> Unit,
    onOpenAdminCatalog: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().testTag("settings_screen")) {
        SimpleTopBar(title = "Settings", onBack = onBack)

        LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
            item {
                SectionHeader(title = "Account")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable(onClick = onOpenProfile),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AccountCircle, null, modifier = Modifier.size(38.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(userProfile?.displayName?.ifBlank { "Zing Listener" } ?: "Zing Listener", style = MaterialTheme.typography.titleMedium)
                            Text(userProfile?.email?.ifBlank { "Google Account" } ?: "Signed in", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Theme")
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
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateQuality(q) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (prefs.audioQuality == q) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                0.75.dp,
                                if (prefs.audioQuality == q) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(q.label, style = MaterialTheme.typography.bodyLarge)
                                Text(q.bitrateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Streaming & Downloads")
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Stream on Wi-Fi only", style = MaterialTheme.typography.titleSmall)
                            Text("Pause cloud streaming on cellular data", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.streamOnWifiOnly, onCheckedChange = onUpdateStreamWifi)
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Download on Wi-Fi only", style = MaterialTheme.typography.titleSmall)
                            Text("Save mobile data when saving songs offline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.downloadOnWifiOnly, onCheckedChange = onUpdateDownloadWifi)
                    }
                }
            }

            item {
                SectionHeader(title = "Storage & Cache")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storage, null, tint = MaterialTheme.colorScheme.primary)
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
                SectionHeader(title = "Cloud Streaming Service")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val (statusLabel, statusDetail, statusColor) = when (backendHealth) {
                            is BackendHealthState.NotConfigured -> Triple(
                                "Setup Required",
                                "Deploy the Node.js backend, set ZING_BACKEND_URL in Google AI Studio Secrets, and rebuild. Local Music works offline in the meantime.",
                                MaterialTheme.colorScheme.error
                            )
                            is BackendHealthState.Checking -> Triple(
                                "Checking Service...",
                                "Verifying GET /health on your Zing Music server.",
                                MaterialTheme.colorScheme.primary
                            )
                            is BackendHealthState.Connected -> {
                                val driveNote = if (backendHealth.driveFolderConfigured && backendHealth.driveCredentialsConfigured) {
                                    "Google Drive folder & Service Account configured (${backendHealth.deliveryMode} mode)."
                                } else {
                                    "Server reachable, but Drive folder or Service Account env variables are still missing on the backend."
                                }
                                Triple(
                                    "Connected",
                                    driveNote,
                                    if (backendHealth.driveFolderConfigured && backendHealth.driveCredentialsConfigured) ZingEmerald else MaterialTheme.colorScheme.primary
                                )
                            }
                            is BackendHealthState.Error -> Triple(
                                "Unavailable",
                                backendHealth.message,
                                MaterialTheme.colorScheme.error
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Backend Status", style = MaterialTheme.typography.titleSmall)
                            Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = statusColor)
                        }
                        Text(
                            text = statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onRefreshBackend,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Backend Connection")
                        }
                    }
                }
            }

            if (isAdmin) {
                item {
                    SectionHeader(title = "Studio Administration")
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clickable(onClick = onOpenAdminCatalog),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Catalog & Drive Studio", style = MaterialTheme.typography.titleSmall)
                                Text("Synchronize Google Drive and manage track metadata", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(20.dp))
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Button(
                        onClick = onSignOut,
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

@Composable
fun UserProfileScreen(
    userProfile: UserProfileDto?,
    emailFallback: String,
    photoFallback: String,
    likedCount: Int,
    playlistCount: Int,
    downloadedCount: Int,
    onBack: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    var draftName by remember(userProfile?.displayName) {
        mutableStateOf(userProfile?.displayName ?: "Zing Listener")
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
                    modifier = Modifier.size(92.dp).clip(CircleShape)
                )
            } else {
                Icon(
                    Icons.Rounded.AccountCircle,
                    contentDescription = "Profile avatar",
                    modifier = Modifier.size(92.dp),
                    tint = MaterialTheme.colorScheme.primary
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

            Spacer(Modifier.height(24.dp))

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
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(50.dp),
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
}

@Composable
private fun ProfileStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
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
            shape = RoundedCornerShape(14.dp),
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
            LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                items(downloads, key = { it.songId }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (item.status == "COMPLETED") Icons.Rounded.CloudDone else Icons.Rounded.DownloadForOffline,
                                    contentDescription = null,
                                    tint = if (item.status == "COMPLETED") ZingEmerald else MaterialTheme.colorScheme.primary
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
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Retry download", tint = MaterialTheme.colorScheme.primary)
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
    isSyncing: Boolean,
    onBack: () -> Unit,
    onTriggerSync: (Boolean) -> Unit,
    onUpdateSong: (String, String, String, String, String, String, String) -> Unit
) {
    var editingSong by remember { mutableStateOf<CatalogSongDto?>(null) }

    Column(modifier = Modifier.fillMaxSize().testTag("admin_catalog_screen")) {
        SimpleTopBar(title = "Catalog & Drive Studio", onBack = onBack)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Company Google Drive Sync", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Status: ${syncStatus?.status ?: "idle"} • Tracks: ${syncStatus?.totalTracks ?: catalog.size}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!syncStatus?.lastError.isNullOrBlank()) {
                    Text(
                        text = "Last error: ${syncStatus.lastError}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { onTriggerSync(false) }, enabled = !isSyncing) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Incremental Sync")
                        }
                    }
                    OutlinedButton(onClick = { onTriggerSync(true) }, enabled = !isSyncing) {
                        Text("Full Rescan")
                    }
                }
            }
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
            items(catalog, key = { it.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingSong = item }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${item.artist} • ${item.language} • ${item.availabilityStatus} (${item.metadataStatus})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editingSong = item }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit metadata")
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
}
