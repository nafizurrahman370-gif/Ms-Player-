package com.example.ui.video

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.AudioBitrate
import com.example.data.model.FeaturedStreamsCatalog
import com.example.data.model.MediaType
import com.example.data.model.SortDirection
import com.example.data.model.SortField
import com.example.ui.components.AdBanner
import com.example.ui.components.FormatBadge
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.springPressEffect
import com.example.ui.theme.MonoTimecodeStyle
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel
import com.example.viewmodel.VideoFilterChip

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun VideoTabScreen(
    viewModel: MSPlayerViewModel,
    onRequestAllPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val uiState by viewModel.videoUiState.collectAsStateWithLifecycle()
    val hasVideoPermission by viewModel.hasVideoPermission.collectAsStateWithLifecycle()

    var showSearchBar by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCleanerSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    // Coil ImageLoader with VideoFrameDecoder for crisp, cached 120fps thumbnail scrolling
    val videoImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }

    // Filter + Sort computation
    val filteredVideos = remember(videos, uiState) {
        videos.asSequence()
            .filter { item ->
                if (uiState.selectedFolder != null && item.folderName != uiState.selectedFolder) {
                    return@filter false
                }
                if (uiState.searchQuery.isNotBlank() &&
                    !item.title.contains(uiState.searchQuery, ignoreCase = true) &&
                    !item.folderName.contains(uiState.searchQuery, ignoreCase = true)
                ) {
                    return@filter false
                }
                when (uiState.activeChip) {
                    VideoFilterChip.ALL -> true
                    VideoFilterChip.HD_4K -> maxOf(item.width, item.height) >= 1200
                    VideoFilterChip.RECENT -> item.lastPlayedAtMs > 0L
                    VideoFilterChip.FAVORITES -> item.isFavorite
                    VideoFilterChip.DOWNLOADS -> item.isDownloaded
                }
            }
            .let { seq ->
                val sorted = when (uiState.sortField) {
                    SortField.NAME -> seq.sortedBy { it.title.lowercase() }
                    SortField.DATE -> seq.sortedBy { it.dateAddedMs }
                    SortField.SIZE -> seq.sortedBy { it.sizeBytes }
                    SortField.DURATION -> seq.sortedBy { it.durationMs }
                }
                if (uiState.sortDirection == SortDirection.DESC) sorted.toList().reversed() else sorted.toList()
            }
    }

    val folders = remember(videos) {
        videos.groupBy { it.folderName }
            .entries
            .map { (name, list) -> FolderSummary(name, list.size, list.sumOf { it.sizeBytes }) }
            .sortedByDescending { it.count }
    }

    val latestResume = remember(history) {
        history.firstOrNull { it.mediaType != MediaType.AUDIO }
    }

    val isSelectionMode = uiState.selectedIds.isNotEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        // Non-intrusive 320x50 Banner Ad at top of Video tab
        AdBanner(placementTag = "video_top")

        // Top Header or Batch Selection Action Bar
        if (isSelectionMode) {
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    IconButton(onClick = { viewModel.clearSelection() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                    }
                    Text(
                        text = "${uiState.selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val selected = videos.filter { it.id in uiState.selectedIds }
                            viewModel.hideItemsToVault(selected)
                        },
                        modifier = Modifier.testTag("batch_vault_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Move to Private Vault")
                    }
                    IconButton(
                        onClick = {
                            val first = videos.firstOrNull { it.id in uiState.selectedIds }
                            if (first != null) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = first.mimeType
                                    putExtra(Intent.EXTRA_STREAM, viewModel.mediaRepository.getShareableUri(first))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Video"))
                            }
                        },
                        modifier = Modifier.testTag("batch_share_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share selected")
                    }
                    IconButton(
                        onClick = { viewModel.deleteSelectedVideos() },
                        modifier = Modifier.testTag("batch_delete_button")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete selected")
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                if (uiState.selectedFolder != null) {
                    IconButton(onClick = { viewModel.selectFolder(null) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to folders")
                    }
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.ic_ms_custom_logo),
                        contentDescription = "MS Player Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.selectedFolder ?: "MS Player",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${videos.size} videos • ${folders.size} folders",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        if (hasVideoPermission) viewModel.scanDeviceLibrary(silent = false)
                        else onRequestAllPermissions()
                    },
                    modifier = Modifier.testTag("video_auto_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh device videos")
                }
                IconButton(
                    onClick = { showSearchBar = !showSearchBar },
                    modifier = Modifier.testTag("video_search_toggle")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Search videos")
                }
                IconButton(
                    onClick = { viewModel.toggleFolderView(!uiState.isFolderView) },
                    modifier = Modifier.testTag("video_view_mode_toggle")
                ) {
                    Icon(
                        imageVector = if (uiState.isFolderView) Icons.Filled.ViewList else Icons.Filled.Folder,
                        contentDescription = if (uiState.isFolderView) "Switch to All Videos" else "Switch to Folders"
                    )
                }
                IconButton(
                    onClick = { showSortSheet = true },
                    modifier = Modifier.testTag("video_sort_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort videos")
                }
                IconButton(
                    onClick = { viewModel.openPrivateVault() },
                    modifier = Modifier.testTag("video_vault_shortcut")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Open Private Vault",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // Collapsible Search Input
        AnimatedVisibility(
            visible = showSearchBar,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::setVideoSearchQuery,
                placeholder = { Text("Search videos or folders...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setVideoSearchQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("video_search_input")
            )
        }

        if (uiState.isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Quick Filter Chips & Storage Cleaner
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(VideoFilterChip.entries) { chip ->
                FilterChip(
                    selected = uiState.activeChip == chip,
                    onClick = { viewModel.selectVideoChip(chip) },
                    label = { Text(chip.label) },
                    modifier = Modifier.testTag("video_chip_${chip.name.lowercase()}")
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { showCleanerSheet = true },
                    leadingIcon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Cleaner") },
                    modifier = Modifier.testTag("video_cleaner_chip")
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Permission Request Card when Media Permissions are not yet granted
            if (!hasVideoPermission) {
                item(key = "permission_prompt_card") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.PermMedia,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Enable Auto Media Discovery",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Allow Video, Audio & Notification permissions so all files on your device load automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onRequestAllPermissions,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_media_permissions_button")
                            ) {
                                Text("Allow All Media Permissions")
                            }
                        }
                    }
                }
            }

            // Resume Watching Liquid Glass Banner
            if (latestResume != null && uiState.selectedFolder == null) {
                item(key = "resume_banner") {
                    val interaction = remember { MutableInteractionSource() }
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .springPressEffect(interaction)
                            .clickable(interactionSource = interaction, indication = null) {
                                viewModel.playFromHistory(latestResume)
                            }
                            .animateItem()
                            .testTag("resume_watching_banner")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_cinema_banner_1796408702664),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alpha = 0.28f,
                                modifier = Modifier.matchParentSize()
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "Resume",
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "RESUME WATCHING",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = latestResume.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${FormatUtils.formatDuration(latestResume.positionMs)} / ${FormatUtils.formatDuration(latestResume.durationMs)}",
                                        style = MonoTimecodeStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Folder View OR Video List View
            if (uiState.isFolderView && uiState.selectedFolder == null && folders.isNotEmpty()) {
                items(folders, key = { it.name }) { folder ->
                    LiquidGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clickable { viewModel.selectFolder(folder.name) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${folder.count} videos • ${FormatUtils.formatFileSize(folder.totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (filteredVideos.isEmpty()) {
                // Cinema Hero Empty State with instant Playable Open-Source HLS/MP4 Streams
                item(key = "empty_videos_hero") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(168.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_cinema_banner_1796408702664),
                                    contentDescription = "MS Player cinema showcase",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f))
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(16.dp)
                                ) {
                                    FormatBadge(
                                        text = "AUTO-SCAN 4K • 120FPS ENGINE",
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (hasVideoPermission) "No Local Videos Found Yet" else "Auto-Scan Ready",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = if (hasVideoPermission) {
                                        "Any MKV, MP4, MOV, AVI, or WebM files stored on your phone will appear here automatically. You can also test playback instantly with an HD stream:"
                                    } else {
                                        "Grant media permission above so MS Player automatically indexes all videos on your device, or test playback now with an HD stream:"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                val featured = FeaturedStreamsCatalog.items.first()
                                Button(
                                    onClick = { viewModel.playStreamUrl(featured.url, featured.title) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quick_play_hls_demo")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Play Instant HLS Stream • Big Buck Bunny")
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredVideos, key = { it.id }) { video ->
                    val selected = video.id in uiState.selectedIds
                    VideoItemRow(
                        item = video,
                        imageLoader = videoImageLoader,
                        isSelected = selected,
                        modifier = Modifier.animateItem(),
                        onClick = {
                            if (isSelectionMode) viewModel.toggleSelection(video.id)
                            else viewModel.playVideo(video)
                        },
                        onLongClick = { viewModel.toggleSelection(video.id) },
                        onToggleFavorite = { viewModel.toggleFavorite(video) },
                        onRename = {
                            renameTarget = video
                            renameDraft = video.title
                        },
                        onExtractAudio = { viewModel.startVideoToAudioConversion(video, AudioBitrate.KBPS_192) },
                        onHideToVault = { viewModel.hideItemsToVault(listOf(video)) },
                        onDelete = { viewModel.deleteSingleMedia(video) }
                    )
                }
            }
        }
    }

    // Rename Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Video") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameMedia(target.id, renameDraft)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Sort Sheet
    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Sort Videos", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                SortField.entries.forEach { field ->
                    val active = uiState.sortField == field
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val nextDir = if (active && uiState.sortDirection == SortDirection.DESC) {
                                    SortDirection.ASC
                                } else SortDirection.DESC
                                viewModel.setSort(field, nextDir)
                                showSortSheet = false
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        Text(
                            text = field.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (active) {
                            Text(
                                text = if (uiState.sortDirection == SortDirection.DESC) "Descending" else "Ascending",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Large & Duplicate File Cleaner Sheet
    if (showCleanerSheet) {
        val largeFiles = remember(videos) { videos.filter { it.sizeBytes >= 50L * 1024L * 1024L }.sortedByDescending { it.sizeBytes } }
        val duplicates = remember(videos) {
            videos.groupBy { "${it.sizeBytes}_${it.durationMs}" }
                .values
                .filter { it.size > 1 && it.first().sizeBytes > 0L }
                .flatten()
        }
        ModalBottomSheet(onDismissRequest = { showCleanerSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Smart Storage Cleaner", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Total library footprint: ${FormatUtils.formatFileSize(videos.sumOf { it.sizeBytes })}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Text("Potential Duplicates (${duplicates.size})", style = MaterialTheme.typography.titleSmall)
                if (duplicates.isEmpty()) {
                    Text(
                        "No duplicate video files detected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    duplicates.take(4).forEach { dup ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Text(dup.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(FormatUtils.formatFileSize(dup.sizeBytes), style = MonoTimecodeStyle)
                            IconButton(onClick = { viewModel.deleteSingleMedia(dup) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove duplicate")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Large Videos (>50 MB) • ${largeFiles.size}", style = MaterialTheme.typography.titleSmall)
                if (largeFiles.isEmpty()) {
                    Text(
                        "No large files above 50 MB.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    largeFiles.take(5).forEach { big ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Text(big.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(FormatUtils.formatFileSize(big.sizeBytes), style = MonoTimecodeStyle)
                            IconButton(onClick = { viewModel.deleteSingleMedia(big) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove large file")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private data class FolderSummary(val name: String, val count: Int, val totalBytes: Long)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoItemRow(
    item: MediaItemEntity,
    imageLoader: ImageLoader,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onExtractAudio: () -> Unit,
    onHideToVault: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        borderWidth = if (isSelected) 1.5.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("video_item_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(122.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(item.uri)
                        .videoFrameMillis(1500L)
                        .build(),
                    imageLoader = imageLoader,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.img_cinema_banner_1796408702664),
                    error = painterResource(id = R.drawable.img_cinema_banner_1796408702664),
                    modifier = Modifier.fillMaxSize()
                )

                if (item.durationMs > 0L) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(item.durationMs),
                            style = MonoTimecodeStyle,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }

                if (item.lastPositionMs > 0L && item.durationMs > 0L) {
                    val progress = (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Black.copy(alpha = 0.4f)
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(22.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FormatBadge(text = item.formatExtension)
                    FormatUtils.resolutionBadge(item.width, item.height)?.let { res ->
                        FormatBadge(
                            text = res,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${item.folderName} • ${FormatUtils.formatFileSize(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (item.isFavorite) "Remove Favorite" else "Add to Favorites") },
                        leadingIcon = {
                            Icon(
                                if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleFavorite()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Extract Audio (M4A/MP3)") },
                        leadingIcon = { Icon(Icons.Filled.MusicNote, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onExtractAudio()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Hide in Private Vault") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onHideToVault()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Remove") },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
