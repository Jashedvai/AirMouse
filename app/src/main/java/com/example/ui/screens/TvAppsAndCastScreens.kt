package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ConnectionStatus
import com.example.core.HidKeyCodes
import com.example.data.local.TvAppEntity
import com.example.network.DiscoveredTvApp
import com.example.ui.CastSessionState
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.theme.LocalExtendedColors

private data class TvAppTemplate(
    val appId: String,
    val title: String,
    val category: String
)

private val TV_APP_TEMPLATES = listOf(
    TvAppTemplate("youtube", "YouTube", "Video"),
    TvAppTemplate("netflix", "Netflix", "Video"),
    TvAppTemplate("prime_video", "Prime Video", "Video"),
    TvAppTemplate("disney_plus", "Disney+", "Video"),
    TvAppTemplate("spotify", "Spotify", "Music"),
    TvAppTemplate("browser", "TV Browser", "Web")
)

private data class TvAppUiItem(
    val key: String,
    val appId: String,
    val title: String,
    val category: String,
    val isFavorite: Boolean,
    val savedEntity: TvAppEntity?,
    val fromReceiver: Boolean
)

@Composable
fun TvAppsScreen(
    connectionStatus: ConnectionStatus,
    savedApps: List<TvAppEntity>,
    discoveredApps: List<DiscoveredTvApp>,
    onAddAppShortcut: (appId: String, title: String, category: String) -> Unit,
    onToggleFavorite: (TvAppEntity) -> Unit,
    onDeleteShortcut: (TvAppEntity) -> Unit,
    onLaunchApp: (appId: String, title: String) -> Unit,
    onOpenTvRemote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    var searchQuery by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val mergedApps = remember(savedApps, discoveredApps) {
        val map = LinkedHashMap<String, TvAppUiItem>()
        discoveredApps.forEach { d ->
            map[d.appId.lowercase()] = TvAppUiItem(
                key = "rx_${d.appId}",
                appId = d.appId,
                title = d.title,
                category = "Receiver",
                isFavorite = false,
                savedEntity = null,
                fromReceiver = true
            )
        }
        savedApps.forEach { s ->
            val k = s.appId.lowercase()
            val existing = map[k]
            map[k] = TvAppUiItem(
                key = "saved_${s.id}",
                appId = s.appId,
                title = s.title,
                category = s.category,
                isFavorite = s.isFavorite,
                savedEntity = s,
                fromReceiver = existing?.fromReceiver == true
            )
        }
        map.values.sortedWith(compareByDescending<TvAppUiItem> { it.isFavorite }.thenBy { it.title })
    }

    val filtered = remember(mergedApps, searchQuery, favoritesOnly) {
        val q = searchQuery.trim().lowercase()
        mergedApps.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.category.lowercase().contains(q)
            val matchesFav = !favoritesOnly || item.isFavorite
            matchesQuery && matchesFav
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_apps_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search apps") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_apps_search_input")
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterTabChip(
                        label = "All apps (${mergedApps.size})",
                        selected = !favoritesOnly,
                        onClick = { favoritesOnly = false },
                        modifier = Modifier.weight(1f)
                    )
                    FilterTabChip(
                        label = "Favorites",
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Add shortcut",
                        icon = Icons.Rounded.Add,
                        primary = true,
                        onClick = { showAddDialog = true },
                        modifier = Modifier.weight(1.2f),
                        testTag = "add_tv_app_button"
                    )
                    ConsoleButton(
                        label = "TV Remote",
                        onClick = onOpenTvRemote,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ConsoleCard(modifier = Modifier.fillMaxWidth(), recessed = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (favoritesOnly) "No favorite shortcuts" else "No TV app shortcuts yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (connectionStatus is ConnectionStatus.Connected) {
                                    "Connect a Wi-Fi receiver that shares its app list or add TV shortcuts to launch quickly."
                                } else {
                                    "Add shortcuts for apps installed on your TV or connect a Wi-Fi receiver to sync available apps."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            val favoriteItems = filtered.filter { it.isFavorite }
            if (favoriteItems.isNotEmpty() && !favoritesOnly) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Favorites", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(favoriteItems, key = { "fav_${it.key}" }) { item ->
                                Surface(
                                    modifier = Modifier
                                        .width(148.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onLaunchApp(item.appId, item.title) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.accentSoft,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = item.category,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(filtered, key = { it.key }) { item ->
                ConsoleCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onLaunchApp(item.appId, item.title) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (item.fromReceiver) {
                                    "${item.category} · Receiver app (${item.appId})"
                                } else {
                                    "${item.category} · Shortcut (${item.appId})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.savedEntity != null) {
                                IconButton(onClick = { onToggleFavorite(item.savedEntity) }) {
                                    Icon(
                                        imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Toggle favorite",
                                        tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else ext.textMuted
                                    )
                                }
                                IconButton(onClick = { onDeleteShortcut(item.savedEntity) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete shortcut"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTvAppDialog(
            onDismiss = { showAddDialog = false },
            onSave = { appId, title, category ->
                onAddAppShortcut(appId, title, category)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun FilterTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) ext.accentSoft else ext.surfaceRecessed,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else ext.border
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddTvAppDialog(
    onDismiss: () -> Unit,
    onSave: (appId: String, title: String, category: String) -> Unit
) {
    val ext = LocalExtendedColors.current
    var title by remember { mutableStateOf("") }
    var appId by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Video") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add TV app shortcut", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick presets or enter a custom receiver app ID",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TV_APP_TEMPLATES) { tmpl ->
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    title = tmpl.title
                                    appId = tmpl.appId
                                    category = tmpl.category
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = ext.surfaceRecessed,
                            border = BorderStroke(1.dp, ext.border)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(tmpl.title, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("App name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = appId,
                    onValueChange = { appId = it },
                    placeholder = { Text("App ID or package") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    placeholder = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && appId.isNotBlank(),
                onClick = { onSave(appId, title, category) }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CastScreen(
    connectionStatus: ConnectionStatus,
    castState: CastSessionState,
    onCastPhotos: (List<String>, String, Long) -> Unit,
    onStepPhoto: (Int) -> Unit,
    onToggleSlideshow: () -> Unit,
    onCastVideo: (String, Long, String) -> Unit,
    onToggleVideoPlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onSendConsumer: (Int) -> Unit,
    onUpdateBrowserUrl: (String) -> Unit,
    onBrowserAction: (String, String) -> Unit,
    onStopCast: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val names = uris.map { queryDisplayName(context, it) }
            val totalBytes = uris.sumOf { queryFileSize(context, it) }
            val mime = context.contentResolver.getType(uris.first()) ?: "image/*"
            onCastPhotos(names, mime, totalBytes)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            val size = queryFileSize(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "video/*"
            onCastVideo(name, size, mime)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("cast_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Active status & system wireless cast helper
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth(), recessed = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Media casting", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when (castState.activeType) {
                                "photo" -> {
                                    val idx = castState.currentPhotoIndex + 1
                                    val total = castState.selectedPhotos.size
                                    "Photo $idx of $total: ${castState.selectedPhotos.getOrNull(castState.currentPhotoIndex).orEmpty()}"
                                }
                                "video" -> "Video: ${castState.selectedVideoName.orEmpty()}"
                                "browser" -> "Browser: ${castState.browserUrl}"
                                else -> if (connectionStatus is ConnectionStatus.Connected) {
                                    "Ready on ${connectionStatus.hostName}"
                                } else {
                                    "Select photos, videos, or a web page to send to TV"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (castState.activeType != null) {
                        Spacer(Modifier.width(8.dp))
                        ConsoleButton(
                            label = "Stop",
                            icon = Icons.Rounded.Stop,
                            danger = true,
                            onClick = onStopCast
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                ConsoleButton(
                    label = "System Cast Settings",
                    icon = Icons.Rounded.Cast,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_CAST_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "open_system_cast_button"
                )
            }
        }

        // Cast Photo section
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Cast Photo", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Zero-permission photo picker and slideshow controls",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                ConsoleButton(
                    label = "Choose photos",
                    icon = Icons.Rounded.Image,
                    primary = true,
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cast_pick_photo_button"
                )

                if (castState.selectedPhotos.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Selected ${castState.currentPhotoIndex + 1} of ${castState.selectedPhotos.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConsoleButton(
                            label = "Prev",
                            icon = Icons.Rounded.SkipPrevious,
                            onClick = { onStepPhoto(-1) },
                            modifier = Modifier.weight(1f)
                        )
                        ConsoleButton(
                            label = if (castState.slideshowRunning) "Pause" else "Slideshow",
                            icon = if (castState.slideshowRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            onClick = onToggleSlideshow,
                            modifier = Modifier.weight(1.2f)
                        )
                        ConsoleButton(
                            label = "Next",
                            icon = Icons.Rounded.SkipNext,
                            onClick = { onStepPhoto(1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Cast Video section
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Cast Video", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Pick video and control playback and volume",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                ConsoleButton(
                    label = "Choose video",
                    icon = Icons.Rounded.VideoLibrary,
                    primary = true,
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cast_pick_video_button"
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Rew",
                        icon = Icons.Rounded.FastRewind,
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_REWIND) },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = if (castState.isMediaPlaying) "Pause" else "Play",
                        icon = if (castState.isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        onClick = onToggleVideoPlayPause,
                        modifier = Modifier.weight(1.2f)
                    )
                    ConsoleButton(
                        label = "Fwd",
                        icon = Icons.Rounded.FastForward,
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_FAST_FORWARD) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Vol -",
                        icon = Icons.Rounded.VolumeDown,
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_VOLUME_DOWN) },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = if (castState.isMuted) "Unmute" else "Mute",
                        icon = Icons.AutoMirrored.Rounded.VolumeMute,
                        onClick = onToggleMute,
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Vol +",
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_VOLUME_UP) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Browser URL Cast section
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Browser", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Open and control web pages on TV receiver",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = castState.browserUrl,
                    onValueChange = onUpdateBrowserUrl,
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cast_browser_url_input")
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Cast URL",
                        icon = Icons.Rounded.Cast,
                        primary = true,
                        onClick = { onBrowserAction(castState.browserUrl, "open") },
                        modifier = Modifier.weight(1.3f),
                        testTag = "cast_browser_go_button"
                    )
                    ConsoleButton(
                        label = "Stop",
                        icon = Icons.Rounded.Stop,
                        onClick = onStopCast,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Back",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = { onBrowserAction(castState.browserUrl, "back") },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Forward",
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = { onBrowserAction(castState.browserUrl, "forward") },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Reload",
                        icon = Icons.Rounded.Refresh,
                        onClick = { onBrowserAction(castState.browserUrl, "refresh") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = ext.surfaceRecessed,
                    border = BorderStroke(1.dp, ext.border)
                ) {
                    Text(
                        text = "Direct browser and file metadata casting requires a Wi-Fi AirMouse receiver. For Google Cast or Miracast TVs, open System Cast Settings above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return@use cursor.getString(idx)
                }
                null
            }
    }.getOrNull() ?: uri.lastPathSegment ?: "media_item"
}

private fun queryFileSize(context: Context, uri: Uri): Long {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) return@use cursor.getLong(idx)
                }
                null
            }
    }.getOrNull() ?: 0L
}
