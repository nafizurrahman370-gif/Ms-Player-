package com.example.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.example.data.local.MediaItemEntity
import com.example.data.model.MediaType
import com.example.ui.components.AdBanner
import com.example.ui.components.FormatBadge
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.theme.MonoTimecodeStyle
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel
import com.example.viewmodel.MainTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTabScreen(
    viewModel: MSPlayerViewModel,
    onRequestAllPermissions: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val audios by viewModel.audios.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val videoUiState by viewModel.videoUiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.homeSearchQuery.collectAsStateWithLifecycle()
    val hasVideoPerm by viewModel.hasVideoPermission.collectAsStateWithLifecycle()
    val hasAudioPerm by viewModel.hasAudioPermission.collectAsStateWithLifecycle()

    val visibleVideos = remember(videos, prefs.excludedFolders) {
        videos.filterNot { it.folderName in prefs.excludedFolders }
    }
    val visibleAudios = remember(audios, prefs.excludedFolders) {
        audios.filterNot { it.folderName in prefs.excludedFolders }
    }

    val continueWatching = remember(visibleVideos) {
        visibleVideos
            .filter { it.lastPositionMs > 2_000L && (it.durationMs <= 0L || it.lastPositionMs < it.durationMs - 3_000L) }
            .sortedByDescending { it.lastPlayedAtMs }
            .take(10)
    }

    val recentlyPlayedVideos = remember(visibleVideos) {
        visibleVideos
            .filter { it.lastPlayedAtMs > 0L }
            .sortedByDescending { it.lastPlayedAtMs }
            .take(10)
    }

    val recentlyAddedVideos = remember(visibleVideos) {
        visibleVideos.sortedByDescending { it.dateAddedMs }.take(10)
    }

    val mostPlayedVideos = remember(visibleVideos) {
        visibleVideos
            .filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .take(10)
    }

    val favoriteMedia = remember(visibleVideos, visibleAudios) {
        (visibleVideos + visibleAudios).filter { it.isFavorite }.take(12)
    }

    // Genuine local-history recommendations: prioritize videos from folders the user watches most
    val localRecommendations = remember(visibleVideos) {
        val watchedFolders = visibleVideos
            .filter { it.lastPlayedAtMs > 0L || it.isFavorite }
            .groupBy { it.folderName }
            .entries
            .sortedByDescending { it.value.sumOf { item -> item.playCount + 1 } }
            .map { it.key }
        if (watchedFolders.isEmpty()) {
            emptyList()
        } else {
            visibleVideos
                .filter { it.folderName in watchedFolders && it.lastPositionMs < 2_000L }
                .sortedWith(compareBy<MediaItemEntity> { watchedFolders.indexOf(it.folderName) }.thenByDescending { it.dateAddedMs })
                .take(8)
        }
    }

    val recentlyPlayedAudio = remember(visibleAudios) {
        visibleAudios
            .filter { it.lastPlayedAtMs > 0L }
            .sortedByDescending { it.lastPlayedAtMs }
            .take(10)
    }

    val searchResults = remember(searchQuery, visibleVideos, visibleAudios) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else (visibleVideos + visibleAudios).filter {
            it.title.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }.take(25)
    }

    PullToRefreshBox(
        isRefreshing = videoUiState.isScanning,
        onRefresh = { viewModel.scanDeviceLibrary(silent = false) },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_tab_list")
        ) {
            // Top Brand Bar
            item(key = "home_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                            contentDescription = "MS Player Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "MS Player",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(6.dp))
                                FormatBadge(text = "2.0")
                            }
                            Text(
                                text = "${visibleVideos.size} videos • ${visibleAudios.size} songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { viewModel.scanDeviceLibrary(silent = false) },
                            modifier = Modifier.testTag("home_refresh_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Scan device media")
                        }
                        IconButton(
                            onClick = { viewModel.openPrivateVault() },
                            modifier = Modifier.testTag("home_vault_button")
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = "Open Private Vault",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Global Search Bar
            item(key = "home_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = viewModel::setHomeSearchQuery,
                    placeholder = { Text("Search videos, songs, folders, artists...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setHomeSearchQuery("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_search_input")
                )
            }

            // Compliant non-intrusive AdMob banner (never during playback)
            item(key = "home_ad_banner") {
                AdBanner(
                    consentAccepted = prefs.adConsentAccepted,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Permission banner if media access not yet granted
            if (!hasVideoPerm || !hasAudioPerm) {
                item(key = "home_permission_banner") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Discover Your Media",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Allow media access to automatically index device videos and music.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onRequestAllPermissions,
                                modifier = Modifier.testTag("home_grant_permissions_button")
                            ) {
                                Text("Allow")
                            }
                        }
                    }
                }
            }

            // Live Global Search Results Mode
            if (searchQuery.isNotBlank()) {
                item(key = "home_search_header") {
                    Text(
                        text = "Search Results (${searchResults.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                if (searchResults.isEmpty()) {
                    item(key = "home_search_empty") {
                        Text(
                            text = "No matching videos or songs found for \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(searchResults, key = { "search_${it.id}" }) { item ->
                        HomeCompactMediaRow(
                            item = item,
                            showThumbnails = prefs.showThumbnails,
                            onClick = {
                                if (item.mediaType == MediaType.AUDIO) viewModel.playAudio(item)
                                else viewModel.playVideo(item)
                            }
                        )
                    }
                }
            } else {
                // Quick Access Chips
                item(key = "home_quick_access") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        QuickAccessTile(
                            label = "Videos",
                            count = visibleVideos.size.toString(),
                            icon = Icons.Filled.VideoLibrary,
                            modifier = Modifier.weight(1f).testTag("quick_videos"),
                            onClick = { viewModel.selectTab(MainTab.VIDEOS) }
                        )
                        QuickAccessTile(
                            label = "Music",
                            count = visibleAudios.size.toString(),
                            icon = Icons.Filled.MusicNote,
                            modifier = Modifier.weight(1f).testTag("quick_music"),
                            onClick = { viewModel.selectTab(MainTab.MUSIC) }
                        )
                        QuickAccessTile(
                            label = "Folders",
                            count = visibleVideos.map { it.folderName }.distinct().size.toString(),
                            icon = Icons.Filled.Folder,
                            modifier = Modifier.weight(1f).testTag("quick_folders"),
                            onClick = {
                                viewModel.toggleFolderView(true)
                                viewModel.selectTab(MainTab.VIDEOS)
                            }
                        )
                        QuickAccessTile(
                            label = "Vault",
                            count = "AES",
                            icon = Icons.Filled.Lock,
                            modifier = Modifier.weight(1f).testTag("quick_vault"),
                            onClick = { viewModel.openPrivateVault() }
                        )
                    }
                }

                // Continue Watching Section
                if (continueWatching.isNotEmpty()) {
                    item(key = "sec_continue") {
                        HomeSectionHeader(
                            title = "Continue Watching",
                            icon = Icons.Filled.PlayArrow,
                            actionLabel = "All Videos",
                            onAction = { viewModel.selectTab(MainTab.VIDEOS) }
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(continueWatching, key = { "cw_${it.id}" }) { item ->
                                HomeVideoCard(
                                    item = item,
                                    showThumbnails = prefs.showThumbnails,
                                    showProgress = true,
                                    onClick = { viewModel.playVideo(item) }
                                )
                            }
                        }
                    }
                }

                // Recently Played Videos
                if (recentlyPlayedVideos.isNotEmpty()) {
                    item(key = "sec_recent_videos") {
                        HomeSectionHeader(
                            title = "Recently Played",
                            icon = Icons.Filled.History
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentlyPlayedVideos, key = { "rp_${it.id}" }) { item ->
                                HomeVideoCard(
                                    item = item,
                                    showThumbnails = prefs.showThumbnails,
                                    showProgress = item.lastPositionMs > 2000L,
                                    onClick = { viewModel.playVideo(item) }
                                )
                            }
                        }
                    }
                }

                // Recently Added Videos
                if (recentlyAddedVideos.isNotEmpty()) {
                    item(key = "sec_recent_added") {
                        HomeSectionHeader(
                            title = "Recently Added",
                            icon = Icons.Filled.VideoLibrary,
                            actionLabel = "Browse",
                            onAction = { viewModel.selectTab(MainTab.VIDEOS) }
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentlyAddedVideos, key = { "ra_${it.id}" }) { item ->
                                HomeVideoCard(
                                    item = item,
                                    showThumbnails = prefs.showThumbnails,
                                    showProgress = false,
                                    onClick = { viewModel.playVideo(item) }
                                )
                            }
                        }
                    }
                }

                // Most Played
                if (mostPlayedVideos.isNotEmpty()) {
                    item(key = "sec_most_played") {
                        HomeSectionHeader(
                            title = "Most Played",
                            icon = Icons.Filled.TrendingUp
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(mostPlayedVideos, key = { "mp_${it.id}" }) { item ->
                                HomeVideoCard(
                                    item = item,
                                    showThumbnails = prefs.showThumbnails,
                                    showProgress = false,
                                    badgeOverride = "${item.playCount}x",
                                    onClick = { viewModel.playVideo(item) }
                                )
                            }
                        }
                    }
                }

                // Local History Recommendations
                if (localRecommendations.isNotEmpty()) {
                    item(key = "sec_local_recs") {
                        HomeSectionHeader(
                            title = "Up Next From Your Folders",
                            icon = Icons.Filled.Folder
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(localRecommendations, key = { "rec_${it.id}" }) { item ->
                                HomeVideoCard(
                                    item = item,
                                    showThumbnails = prefs.showThumbnails,
                                    showProgress = false,
                                    onClick = { viewModel.playVideo(item) }
                                )
                            }
                        }
                    }
                }

                // Favorites
                if (favoriteMedia.isNotEmpty()) {
                    item(key = "sec_favorites") {
                        HomeSectionHeader(
                            title = "Favorites",
                            icon = Icons.Filled.Favorite
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(favoriteMedia, key = { "fav_${it.id}" }) { item ->
                                if (item.mediaType == MediaType.AUDIO) {
                                    HomeAudioSquareCard(
                                        item = item,
                                        onClick = { viewModel.playAudio(item, visibleAudios) }
                                    )
                                } else {
                                    HomeVideoCard(
                                        item = item,
                                        showThumbnails = prefs.showThumbnails,
                                        showProgress = item.lastPositionMs > 2000L,
                                        onClick = { viewModel.playVideo(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Recently Played Audio
                if (recentlyPlayedAudio.isNotEmpty() || visibleAudios.isNotEmpty()) {
                    val audioStrip = recentlyPlayedAudio.ifEmpty { visibleAudios.take(10) }
                    item(key = "sec_recent_audio") {
                        HomeSectionHeader(
                            title = if (recentlyPlayedAudio.isNotEmpty()) "Recently Played Music" else "Your Music Library",
                            icon = Icons.Filled.MusicNote,
                            actionLabel = "Music Studio",
                            onAction = { viewModel.selectTab(MainTab.MUSIC) }
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(audioStrip, key = { "aud_${it.id}" }) { track ->
                                HomeAudioSquareCard(
                                    item = track,
                                    onClick = { viewModel.playAudio(track, audioStrip) }
                                )
                            }
                        }
                    }
                }

                // Clean empty state when library has no local media yet
                if (visibleVideos.isEmpty() && visibleAudios.isEmpty()) {
                    item(key = "home_empty_library") {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_cinema_banner_1796408702664),
                                    contentDescription = "MS Player cinema showcase",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "Ready for 4K & Hi-Res Media",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Videos and songs on your device appear here automatically, or stream HLS/MP4 URLs from the Files tab.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = { viewModel.scanDeviceLibrary(silent = false) }) {
                                        Text("Scan Device")
                                    }
                                    LiquidGlassPill(
                                        onClick = { viewModel.selectTab(MainTab.FILES) }
                                    ) {
                                        Text(
                                            text = "Stream URL",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent stream history shortcut if user played streams
                if (history.any { it.mediaType == MediaType.STREAM }) {
                    val streamHistory = history.filter { it.mediaType == MediaType.STREAM }.take(5)
                    item(key = "sec_recent_streams") {
                        HomeSectionHeader(title = "Recent Network Streams", icon = Icons.Filled.History)
                        Spacer(Modifier.height(6.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            streamHistory.forEach { entry ->
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.playFromHistory(entry) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Resume at ${FormatUtils.formatDuration(entry.positionMs)}",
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
            }
        }
    }
}

@Composable
private fun QuickAccessTile(
    label: String,
    count: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = count,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    icon: ImageVector,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun HomeVideoCard(
    item: MediaItemEntity,
    showThumbnails: Boolean,
    showProgress: Boolean,
    badgeOverride: String? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val videoImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
    }
    val progress = if (item.durationMs > 0L) {
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .width(196.dp)
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (showThumbnails) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(item.uri)
                            .videoFrameMillis(1500)
                            .crossfade(true)
                            .build(),
                        imageLoader = videoImageLoader,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                FormatBadge(
                    text = badgeOverride ?: FormatUtils.resolutionLabel(item.width, item.height),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = FormatUtils.formatDuration(item.durationMs),
                        style = MonoTimecodeStyle,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (showProgress) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.folderName} • ${FormatUtils.formatFileSize(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeAudioSquareCard(
    item: MediaItemEntity,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_music_artwork_1796408705084),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                FormatBadge(
                    text = item.formatExtension,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeCompactMediaRow(
    item: MediaItemEntity,
    showThumbnails: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val videoImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
    }
    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (item.mediaType == MediaType.VIDEO && showThumbnails) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(item.uri)
                            .videoFrameMillis(1000)
                            .crossfade(true)
                            .build(),
                        imageLoader = videoImageLoader,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.mediaType == MediaType.AUDIO) Icons.Filled.MusicNote else Icons.Filled.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (item.mediaType == MediaType.AUDIO) item.artist else item.folderName} • ${FormatUtils.formatDuration(item.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FormatBadge(text = item.formatExtension)
        }
    }
}
