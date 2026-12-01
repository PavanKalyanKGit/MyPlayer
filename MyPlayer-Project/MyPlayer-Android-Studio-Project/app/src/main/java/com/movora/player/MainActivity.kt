package com.movora.player

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        addOnPictureInPictureModeChangedListener { PipState.active = it.isInPictureInPictureMode }
        if (savedInstanceState == null) handleIntent(intent)
        setContent { AppRoot(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        val uri = i?.data
        if (i?.action == Intent.ACTION_VIEW && uri != null) {
            vm.playExternal(uri, queryDisplayName(this, uri) ?: uri.lastPathSegment ?: "Video")
        }
    }
}

private class NavTab(val label: String, val icon: ImageVector)

private fun hasPermission(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun shareVideo(context: Context, v: VideoItem) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "video/*"
        putExtra(Intent.EXTRA_STREAM, v.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share video"))
}

@Composable
fun AppRoot(vm: AppViewModel) {
    val context = LocalContext.current
    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .memoryCache { MemoryCache.Builder(context).maxSizePercent(0.20).build() }
            .diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("thumbs")).maxSizePercent(0.02).build() }
            .crossfade(true)
            .build()
    }
    MyPlayerTheme(vm.settings) {
        CompositionLocalProvider(LocalImageLoader provides imageLoader) {
            MainContent(vm)
        }
    }
}

@Composable
private fun MainContent(vm: AppViewModel) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
    else Manifest.permission.READ_EXTERNAL_STORAGE

    var granted by remember { mutableStateOf(hasPermission(context, permission)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        if (it) vm.refresh()
    }
    LaunchedEffect(Unit) { if (!granted) permLauncher.launch(permission) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = hasPermission(context, permission)
        if (granted) vm.refresh()
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }
    var confirmDelete by remember { mutableStateOf<VideoItem?>(null) }
    var pendingDelete by remember { mutableStateOf<VideoItem?>(null) }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            pendingDelete?.let { vm.forget(it) }
            vm.refresh()
            Toast.makeText(context, "Video deleted", Toast.LENGTH_SHORT).show()
        }
        pendingDelete = null
    }

    fun startDelete(v: VideoItem) {
        pendingDelete = v
        val resolver = context.contentResolver
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val pi = MediaStore.createDeleteRequest(resolver, listOf(v.uri))
                deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            } else {
                val n = resolver.delete(v.uri, null, null)
                if (n > 0) {
                    vm.forget(v); vm.refresh()
                    Toast.makeText(context, "Video deleted", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException) {
                deleteLauncher.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
            } else {
                Toast.makeText(context, "Can't delete this file", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Can't delete this file", Toast.LENGTH_LONG).show()
        }
    }

    val actions = remember(vm) {
        VideoActions(
            toggleFav = { vm.toggleFavorite(it) },
            info = { infoVideo = it },
            share = { shareVideo(context, it) },
            hide = {
                vm.hide(it)
                Toast.makeText(context, "Hidden. Manage in Settings > Library.", Toast.LENGTH_SHORT).show()
            },
            delete = { confirmDelete = it },
            isFav = { it.id in vm.favorites }
        )
    }
    val onPlay: (VideoItem, List<VideoItem>) -> Unit = { v, list -> vm.play(v, list) }

    val tabs = remember {
        listOf(
            NavTab("Home", Icons.Default.Home), NavTab("Folders", Icons.Default.Folder),
            NavTab("History", Icons.Default.History), NavTab("Favorites", Icons.Default.Favorite),
            NavTab("Settings", Icons.Default.Settings)
        )
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    BackHandler(tab != 0) { tab = 0 }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            bottomBar = {
                if (!wide) {
                    NavigationBar {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Icon(t.icon, null) }, label = { Text(t.label) }
                            )
                        }
                    }
                }
            }
        ) { inner ->
            Row(Modifier.fillMaxSize().padding(inner)) {
                if (wide) {
                    NavigationRail(windowInsets = WindowInsets(0, 0, 0, 0)) {
                        Spacer(Modifier.weight(1f))
                        tabs.forEachIndexed { i, t ->
                            NavigationRailItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Icon(t.icon, null) }, label = { Text(t.label) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(targetState = tab, animationSpec = tween(200)) { t ->
                        if (!granted && t != 4) {
                            PermissionScreen(
                                onGrant = { permLauncher.launch(permission) },
                                onOpenSettings = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    )
                                }
                            )
                        } else when (t) {
                            0 -> HomeScreen(vm, actions, onPlay, onOpenSettings = { tab = 4 })
                            1 -> FoldersScreen(vm, actions, onPlay)
                            2 -> HistoryScreen(vm, actions, onPlay)
                            3 -> FavoritesScreen(vm, actions, onPlay)
                            else -> SettingsScreen(vm)
                        }
                    }
                }
            }
        }

        // Player overlays the library so scroll position and tab are preserved.
        val playing = vm.nowPlaying
        if (playing != null) {
            BackHandler { vm.closePlayer() }
            key(playing.id) {
                PlayerScreen(
                    video = playing, vm = vm,
                    hasPrev = vm.hasPrev(), hasNext = vm.hasNext(),
                    onPrev = { vm.prev() }, onNext = { vm.next() },
                    onClose = { vm.closePlayer() }
                )
            }
        }
    }

    infoVideo?.let { VideoInfoDialog(it) { infoVideo = null } }
    confirmDelete?.let { v ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete video?") },
            text = { Text("\"${v.title}\" will be permanently deleted from your device.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = null; startDelete(v) }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
        )
    }
}
