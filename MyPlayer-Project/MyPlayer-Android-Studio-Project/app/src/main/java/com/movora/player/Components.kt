@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.movora.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis

val LocalImageLoader = staticCompositionLocalOf<ImageLoader> { error("ImageLoader not provided") }

class VideoActions(
    val toggleFav: (VideoItem) -> Unit,
    val info: (VideoItem) -> Unit,
    val share: (VideoItem) -> Unit,
    val hide: (VideoItem) -> Unit,
    val delete: (VideoItem) -> Unit,
    val isFav: (VideoItem) -> Boolean
)

@Composable
fun BrandMark(size: Dp) {
    val p = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(listOf(p, p.copy(alpha = 0.65f)))),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(size * 0.65f))
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        } else {
            BrandMark(40.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
    }
}

@Composable
fun SectionTitle(text: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String = "") {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun VideoThumb(video: VideoItem, entry: HistoryEntry?, fav: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Box(
        modifier.aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Icon(
            Icons.Default.PlayArrow, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.align(Alignment.Center).size(32.dp)
        )
        AsyncImage(
            model = ImageRequest.Builder(ctx).data(video.uri).videoFrameMillis(1000).crossfade(true).build(),
            imageLoader = LocalImageLoader.current,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (video.duration > 0) {
            Text(
                formatDuration(video.duration), color = Color.White, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                    .background(Color(0xB3000000), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        if (video.quality.isNotEmpty()) {
            Text(
                video.quality, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    .background(Color(0xB3000000), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        if (fav) {
            Icon(
                Icons.Default.Favorite, "Favorite", tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp)
            )
        }
        if (entry != null && entry.duration > 0 && entry.position < entry.duration * 0.95) {
            LinearProgressIndicator(
                progress = { (entry.position.toFloat() / entry.duration).coerceIn(0f, 1f) },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color(0x66000000)
            )
        }
    }
}

@Composable
private fun MoreMenu(
    video: VideoItem, actions: VideoActions,
    expanded: Boolean, onExpand: (Boolean) -> Unit, onPlay: () -> Unit
) {
    Box {
        IconButton(onClick = { onExpand(true) }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Default.MoreVert, "More options for ${video.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpand(false) }) {
            val fav = actions.isFav(video)
            DropdownMenuItem(text = { Text("Play") }, leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                onClick = { onExpand(false); onPlay() })
            DropdownMenuItem(
                text = { Text(if (fav) "Remove from favorites" else "Add to favorites") },
                leadingIcon = { Icon(if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null) },
                onClick = { onExpand(false); actions.toggleFav(video) })
            DropdownMenuItem(text = { Text("Video info") }, leadingIcon = { Icon(Icons.Default.Info, null) },
                onClick = { onExpand(false); actions.info(video) })
            DropdownMenuItem(text = { Text("Share") }, leadingIcon = { Icon(Icons.Default.Share, null) },
                onClick = { onExpand(false); actions.share(video) })
            DropdownMenuItem(text = { Text("Hide") }, leadingIcon = { Icon(Icons.Default.VisibilityOff, null) },
                onClick = { onExpand(false); actions.hide(video) })
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onExpand(false); actions.delete(video) })
        }
    }
}

@Composable
fun VideoCard(
    video: VideoItem, entry: HistoryEntry?, grid: Boolean,
    actions: VideoActions, onClick: () -> Unit, modifier: Modifier = Modifier
) {
    var menu by remember { mutableStateOf(false) }
    val fav = actions.isFav(video)
    val meta = listOf(video.resolution, formatSize(video.size)).filter { it.isNotEmpty() }.joinToString("  •  ")
    val shape = RoundedCornerShape(14.dp)
    if (grid) {
        Column(modifier.clip(shape).combinedClickable(onClick = onClick, onLongClick = { menu = true })) {
            VideoThumb(video, entry, fav, Modifier.fillMaxWidth())
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(video.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                MoreMenu(video, actions, menu, { menu = it }, onClick)
            }
        }
    } else {
        Row(
            modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .combinedClickable(onClick = onClick, onLongClick = { menu = true }).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoThumb(video, entry, fav, Modifier.width(128.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val date = formatDate(video.dateAdded)
                if (date.isNotEmpty()) Text(date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MoreMenu(video, actions, menu, { menu = it }, onClick)
        }
    }
}

@Composable
fun ContinueCard(video: VideoItem, entry: HistoryEntry, fav: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(240.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        VideoThumb(video, entry, fav, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text(video.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
        Text("Resume at ${formatDuration(entry.position)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
fun FolderCard(folder: FolderItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoThumb(folder.cover, null, false, Modifier.width(112.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(folder.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${folder.count} ${if (folder.count == 1) "video" else "videos"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
fun VideoGrid(
    videos: List<VideoItem>,
    vm: AppViewModel,
    actions: VideoActions,
    onPlay: (VideoItem, List<VideoItem>) -> Unit,
    modifier: Modifier = Modifier,
    emptyTitle: String = "",
    emptySubtitle: String = "",
    emptyIcon: ImageVector = Icons.Default.Movie,
    leading: LazyGridScope.() -> Unit = {}
) {
    val grid = vm.settings.grid
    val progress = remember(vm.history) { vm.history.associateBy { it.id } }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (grid) 168.dp else 340.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (grid) 14.dp else 10.dp)
    ) {
        leading()
        if (videos.isEmpty() && emptyTitle.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { EmptyState(emptyIcon, emptyTitle, emptySubtitle) }
        }
        items(videos, key = { it.id }) { v ->
            VideoCard(v, progress[v.id], grid, actions, onClick = { onPlay(v, videos) })
        }
    }
}

@Composable
fun ChoiceDialog(
    title: String, options: List<String>, selected: Int,
    onSelect: (Int) -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn {
                itemsIndexed(options) { i, label ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(i) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = i == selected, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun VideoInfoDialog(video: VideoItem, onDismiss: () -> Unit) {
    val rows = listOf(
        "Name" to video.name,
        "Folder" to video.folderPath.ifEmpty { "Unknown" },
        "Resolution" to video.resolution.ifEmpty { "Unknown" },
        "Duration" to if (video.duration > 0) formatDuration(video.duration) else "Unknown",
        "Size" to formatSize(video.size).ifEmpty { "Unknown" },
        "Added" to formatDate(video.dateAdded).ifEmpty { "Unknown" }
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Video information") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { (k, v) ->
                    Column {
                        Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
