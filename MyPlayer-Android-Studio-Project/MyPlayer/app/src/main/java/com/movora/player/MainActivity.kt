package com.movora.player

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

private val Bg = Color(0xFF101114)
private val Surface = Color(0xFF191C22)
private val Card = Color(0xFF252A33)
private val Accent = Color(0xFF00C896)
private val MainText = Color(0xFFF5F5F5)
private val Muted = Color(0xFFA5AAB4)

data class VideoItem(val uri: Uri, val name: String, val duration: Long, val size: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MyPlayerAppContextHolder.context = applicationContext
        window.statusBarColor = android.graphics.Color.rgb(16,17,20)
        window.navigationBarColor = android.graphics.Color.rgb(16,17,20)
        setContent { MyPlayerApp() }
    }
}

@Composable
fun MyPlayerApp() {
    val context = LocalContext.current
    var videos by remember { mutableStateOf(emptyList<VideoItem>()) }
    var selected by remember { mutableStateOf<VideoItem?>(null) }
    var permissionGranted by remember {
        mutableStateOf(hasVideoPermission(context))
    }
    val permission = if (Build.VERSION.SDK_INT >= 33)
        Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) videos = loadVideos()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg, surface = Surface, primary = Accent,
            onBackground = MainText, onSurface = MainText
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
            if (selected != null) {
                PlayerScreen(video = selected!!, onBack = { selected = null })
            } else {
                Column(Modifier.fillMaxSize().background(Bg)) {
                    Row(
                        Modifier.fillMaxWidth().background(Surface).padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).background(Accent, RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = Bg, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("My Player", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MainText)
                            Text("Every Frame. Every Moment.", fontSize = 11.sp, color = Muted)
                        }
                        IconButton(onClick = { if (permissionGranted) videos = loadVideos() else permissionLauncher.launch(permission) }) {
                            Icon(Icons.Default.Refresh, "Refresh library", tint = Muted)
                        }
                    }
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Your library", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = MainText)
                            Text(if (permissionGranted) "${videos.size} videos found" else "Allow access to scan local videos", color = Muted, fontSize = 13.sp)
                        }
                        Icon(Icons.Default.VideoLibrary, null, tint = Accent, modifier = Modifier.size(28.dp))
                    }
                    when {
                        !permissionGranted -> Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.FolderOpen, null, tint = Accent, modifier = Modifier.size(52.dp))
                                Spacer(Modifier.height(14.dp))
                                Text("Find videos on your device", color = MainText, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(8.dp))
                                Text("My Player only reads local video files after you grant media access.", color = Muted)
                                Spacer(Modifier.height(18.dp))
                                Button(onClick = { permissionLauncher.launch(permission) }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                                    Text("Grant access", color = Bg)
                                }
                            }
                        }
                        videos.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Movie, null, tint = Muted, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(12.dp))
                                Text("No videos found", color = MainText, fontWeight = FontWeight.SemiBold)
                                Text("Add videos to your device and refresh.", color = Muted, fontSize = 13.sp)
                            }
                        }
                        else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            items(videos, key = { it.uri.toString() }) { video ->
                                VideoRow(video = video, onClick = { selected = video })
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) videos = loadVideos()
    }
}

@Composable
private fun VideoRow(video: VideoItem, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(15.dp))
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(54.dp, 48.dp).background(Surface, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayCircle, null, tint = Accent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(video.name, color = MainText, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text("${formatTime(video.duration)}  •  ${formatSize(video.size)}", color = Muted, fontSize = 12.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Muted)
    }
}

@Composable
private fun PlayerScreen(video: VideoItem, onBack: () -> Unit) {
    val context = LocalContext.current
    val player = remember(video.uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    var isPlaying by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(1f) }

    Column(Modifier.fillMaxSize().background(Bg)) {
        Row(Modifier.fillMaxWidth().background(Surface).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = MainText) }
            Text(video.name, color = MainText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                } },
                update = { it.player = player },
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }) {
                Icon(Icons.Default.Replay10, "Rewind 10 seconds", tint = MainText)
            }
            IconButton(onClick = {
                if (player.isPlaying) player.pause() else player.play()
                isPlaying = player.isPlaying
            }) {
                Icon(if (isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle, "Play or pause", tint = Accent, modifier = Modifier.size(42.dp))
            }
            IconButton(onClick = { player.seekTo(player.currentPosition + 10_000) }) {
                Icon(Icons.Default.Forward10, "Forward 10 seconds", tint = MainText)
            }
            Spacer(Modifier.weight(1f))
            var expanded by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { expanded = true }) { Text("${speed}x", color = Accent) }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                        DropdownMenuItem(text = { Text("${value}x") }, onClick = {
                            speed = value
                            player.setPlaybackSpeed(value)
                            expanded = false
                        })
                    }
                }
            }
        }
    }
}

private fun hasVideoPermission(context: android.content.Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun loadVideos(): List<VideoItem> {
    val resolver = MyPlayerAppContextHolder.context?.contentResolver ?: return emptyList()
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE
    )
    val result = mutableListOf<VideoItem>()
    val sort = "${MediaStore.Video.Media.DATE_ADDED} DESC"
    resolver.query(collection, projection, null, null, sort)?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            result += VideoItem(
                ContentUris.withAppendedId(collection, id),
                cursor.getString(nameCol) ?: "Video",
                cursor.getLong(durationCol),
                cursor.getLong(sizeCol)
            )
        }
    }
    return result
}

private object MyPlayerAppContextHolder {
    var context: android.content.Context? = null
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60)
}
private fun formatSize(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format(Locale.getDefault(), "%.1f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format(Locale.getDefault(), "%.0f MB", bytes / 1_048_576.0)
    else -> String.format(Locale.getDefault(), "%.0f KB", bytes / 1024.0)
}
