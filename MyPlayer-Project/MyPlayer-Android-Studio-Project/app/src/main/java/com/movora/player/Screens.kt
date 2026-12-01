@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.movora.player

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// ------------------------------------------------------------------ HOME
@Composable
fun HomeScreen(
    vm: AppViewModel, actions: VideoActions,
    onPlay: (VideoItem, List<VideoItem>) -> Unit, onOpenSettings: () -> Unit
) {
    val s = vm.settings
    var sortMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "My Player", subtitle = "Every Frame. Every Moment.") {
            IconButton(onClick = { vm.searching = !vm.searching; if (!vm.searching) vm.query = "" }) {
                Icon(if (vm.searching) Icons.Default.Close else Icons.Default.Search,
                    if (vm.searching) "Close search" else "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { vm.refresh() }) {
                Icon(Icons.Default.Refresh, "Refresh library", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AnimatedVisibility(vm.searching) {
            OutlinedTextField(
                value = vm.query, onValueChange = { vm.query = it },
                placeholder = { Text("Search videos and folders") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        if (vm.loading && vm.videos.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())

        if (vm.searching && vm.query.isNotBlank()) {
            VideoGrid(vm.searchResults, vm, actions, onPlay, emptyTitle = "No matches", emptyIcon = Icons.Default.SearchOff)
        } else {
            val cw = vm.continueWatching
            val recent = vm.recentlyAdded
            VideoGrid(
                vm.library, vm, actions, onPlay,
                emptyTitle = "No videos found",
                emptySubtitle = "Add videos to your device, then tap refresh.",
                leading = {
                    if (cw.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Continue watching") }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(cw, key = { it.first.id }) { (v, e) ->
                                    ContinueCard(v, e, actions.isFav(v)) { onPlay(v, cw.map { it.first }) }
                                }
                            }
                        }
                    }
                    if (recent.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Recently added") }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(recent, key = { it.id }) { v ->
                                    VideoCard(v, null, true, actions, { onPlay(v, recent) }, Modifier.width(168.dp))
                                }
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionTitle("All videos  •  ${vm.library.size}") {
                            IconButton(onClick = { vm.update { it.copy(grid = !it.grid) } }) {
                                Icon(
                                    if (s.grid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                    if (s.grid) "Switch to list view" else "Switch to grid view",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box {
                                TextButton(onClick = { sortMenu = true }) {
                                    Icon(Icons.Default.Sort, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(SORT_LABELS[s.sortKey])
                                }
                                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                    SORT_LABELS.forEachIndexed { i, label ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            leadingIcon = { if (s.sortKey == i) Icon(Icons.Default.Check, null) },
                                            onClick = { vm.update { it.copy(sortKey = i, sortAsc = (i == 1)) }; sortMenu = false }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(if (s.sortAsc) "Ascending" else "Descending") },
                                        leadingIcon = { Icon(Icons.Default.SwapVert, null) },
                                        onClick = { vm.update { it.copy(sortAsc = !it.sortAsc) }; sortMenu = false }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

// ------------------------------------------------------------------ FOLDERS
@Composable
fun FoldersScreen(vm: AppViewModel, actions: VideoActions, onPlay: (VideoItem, List<VideoItem>) -> Unit) {
    val open = vm.openFolder
    BackHandler(open != null) { vm.openFolder = null }
    Column(Modifier.fillMaxSize()) {
        if (open == null) {
            ScreenHeader("Folders", "${vm.folders.size} folders")
            if (vm.folders.isEmpty()) {
                EmptyState(Icons.Default.FolderOff, "No folders yet", "Folders appear when videos are found.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(320.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItems(vm.folders, key = { it.path }) { f ->
                        FolderCard(f, onClick = { vm.openFolder = f.path })
                    }
                }
            }
        } else {
            val list = vm.library.filter { it.folderPath == open }
            ScreenHeader(open.substringAfterLast('/').ifEmpty { "Videos" }, "${list.size} videos", onBack = { vm.openFolder = null })
            VideoGrid(list, vm, actions, onPlay, emptyTitle = "Folder is empty")
        }
    }
}

// ------------------------------------------------------------------ HISTORY
@Composable
fun HistoryScreen(vm: AppViewModel, actions: VideoActions, onPlay: (VideoItem, List<VideoItem>) -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val items = vm.historyVideos.map { it.first }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("History", "${items.size} recently played") {
            if (items.isNotEmpty()) {
                IconButton(onClick = { confirm = true }) {
                    Icon(Icons.Default.DeleteSweep, "Clear history", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        VideoGrid(items, vm, actions, onPlay, emptyTitle = "Nothing played yet",
            emptySubtitle = "Videos you watch will show up here.", emptyIcon = Icons.Default.History)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear watch history?") },
            text = { Text("Resume positions will be removed too.") },
            confirmButton = { TextButton(onClick = { vm.clearHistory(); confirm = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

// ------------------------------------------------------------------ FAVORITES
@Composable
fun FavoritesScreen(vm: AppViewModel, actions: VideoActions, onPlay: (VideoItem, List<VideoItem>) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Favorites", "${vm.favoriteVideos.size} videos")
        VideoGrid(vm.favoriteVideos, vm, actions, onPlay, emptyTitle = "No favorites yet",
            emptySubtitle = "Use the ⋮ menu on a video to add it here.", emptyIcon = Icons.Default.FavoriteBorder)
    }
}

// ------------------------------------------------------------------ PERMISSION
@Composable
fun PermissionScreen(onGrant: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        BrandMark(72.dp)
        Spacer(Modifier.height(20.dp))
        Text("Find videos on your device", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "My Player only reads video files on this device after you allow media access. Nothing is uploaded, and there are no ads.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onGrant) { Text("Allow access") }
        TextButton(onClick = onOpenSettings) { Text("Open app settings") }
    }
}

// ------------------------------------------------------------------ SETTINGS
@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp)
    )
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 8.dp),
        content = content
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RowLabel(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp))
}

@Composable
private fun <T> ChipRow(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (label, v) ->
            FilterChip(selected = v == selected, onClick = { onSelect(v) }, label = { Text(label) })
        }
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s = vm.settings
    val context = LocalContext.current
    val loader = LocalImageLoader.current
    var showHidden by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var confirmHistory by remember { mutableStateOf(false) }
    val version = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0" } catch (e: Exception) { "1.0" }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { ScreenHeader("Settings", "Everything stays on your device") }

            item {
                SettingsSection("Appearance") {
                    val dynamicOn = s.dynamicColor && Build.VERSION.SDK_INT >= 31
                    RowLabel("Theme")
                    ChipRow(listOf("System" to 0, "Light" to 1, "Dark" to 2), s.themeMode) { v -> vm.update { it.copy(themeMode = v) } }
                    SwitchRow("AMOLED black", "Pure black background in dark mode", s.amoled) { v -> vm.update { it.copy(amoled = v) } }
                    if (Build.VERSION.SDK_INT >= 31) {
                        SwitchRow("Dynamic colour", "Use colours from your wallpaper", s.dynamicColor) { v -> vm.update { it.copy(dynamicColor = v) } }
                    }
                    if (!dynamicOn) {
                        RowLabel("Grey palette")
                        ChipRow(PALETTE_NAMES.mapIndexed { i, n -> n to i }, s.palette) { v -> vm.update { it.copy(palette = v) } }
                        RowLabel("Accent colour")
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AccentColor.values().forEachIndexed { i, a ->
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(a.dark)
                                        .then(if (s.accent == i) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                        .clickable(onClickLabel = "Use ${a.label} accent") { vm.update { it.copy(accent = i) } },
                                    contentAlignment = Alignment.Center
                                ) { if (s.accent == i) Icon(Icons.Default.Check, a.label, tint = Color.Black) }
                            }
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(Color(s.customAccent))
                                    .then(if (s.accent == CUSTOM_ACCENT) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable(onClickLabel = "Pick a custom accent colour") { showPicker = true },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.Palette, "Custom colour", tint = Color.Black) }
                        }
                    } else {
                        Text(
                            "Palette and accent follow your wallpaper while dynamic colour is on.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    RowLabel("Library layout")
                    ChipRow(listOf("List" to false, "Grid" to true), s.grid) { v -> vm.update { it.copy(grid = v) } }
                }
            }

            item {
                SettingsSection("Player") {
                    SwitchRow("Resume playback", "Continue from where you stopped", s.resume) { v -> vm.update { it.copy(resume = v) } }
                    RowLabel("Default playback speed")
                    ChipRow(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).map { formatSpeed(it) to it }, s.defaultSpeed) { v -> vm.update { it.copy(defaultSpeed = v) } }
                    RowLabel("Auto-hide controls")
                    ChipRow(listOf("3 s" to 3, "4 s" to 4, "6 s" to 6, "10 s" to 10), s.autoHideSec) { v -> vm.update { it.copy(autoHideSec = v) } }
                }
            }

            item {
                SettingsSection("Gestures") {
                    SwitchRow("Double tap to skip 10 s", null, s.gDoubleTap) { v -> vm.update { it.copy(gDoubleTap = v) } }
                    SwitchRow("Swipe to seek", null, s.gSeek) { v -> vm.update { it.copy(gSeek = v) } }
                    SwitchRow("Brightness (swipe left side)", null, s.gBrightness) { v -> vm.update { it.copy(gBrightness = v) } }
                    SwitchRow("Volume (swipe right side)", null, s.gVolume) { v -> vm.update { it.copy(gVolume = v) } }
                    SwitchRow("Pinch to zoom", null, s.gPinch) { v -> vm.update { it.copy(gPinch = v) } }
                    SwitchRow("Long press for 2× speed", null, s.gLongPress) { v -> vm.update { it.copy(gLongPress = v) } }
                }
            }

            item {
                SettingsSection("Subtitles") {
                    RowLabel("Size  •  ${(s.subtitleScale * 100).toInt()}%")
                    Slider(
                        value = s.subtitleScale, onValueChange = { v -> vm.update { it.copy(subtitleScale = v) } },
                        valueRange = 0.6f..1.8f, modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    RowLabel("Position from bottom")
                    Slider(
                        value = s.subtitleBottom, onValueChange = { v -> vm.update { it.copy(subtitleBottom = v) } },
                        valueRange = 0.02f..0.35f, modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    RowLabel("Colour")
                    ChipRow(SUBTITLE_COLORS.mapIndexed { i, p -> p.first to i }, s.subtitleColor) { v -> vm.update { it.copy(subtitleColor = v) } }
                }
            }

            item {
                SettingsSection("Library") {
                    ActionRow("Refresh library", "Scan for new videos") { vm.refresh() }
                    ActionRow("Hidden videos", "${vm.hiddenVideos.size} hidden  •  tap to manage") { showHidden = true }
                    ActionRow("Clear thumbnail cache") {
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                    }
                }
            }

            item {
                SettingsSection("Privacy") {
                    ActionRow("Clear watch history", "Removes history and resume positions") { confirmHistory = true }
                    Text(
                        "Hiding a video only removes it from this app's lists. It is not an encrypted vault.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            item {
                SettingsSection("About") {
                    ActionRow("My Player", "Version $version  •  Every Frame. Every Moment.") {}
                    ActionRow("100% ad-free", "No ads, no trackers, no internet permission. Videos never leave your device.") {}
                    ActionRow("Open-source licences", "AndroidX Jetpack Compose, Media3 ExoPlayer, Coil — Apache License 2.0") {}
                }
            }
        }
    }

    if (showHidden) {
        AlertDialog(
            onDismissRequest = { showHidden = false },
            title = { Text("Hidden videos") },
            text = {
                if (vm.hiddenVideos.isEmpty()) Text("No hidden videos.")
                else LazyColumn {
                    items(vm.hiddenVideos, key = { it.id }) { v ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(v.title, modifier = Modifier.weight(1f), maxLines = 2)
                            TextButton(onClick = { vm.unhide(v.id) }) { Text("Unhide") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHidden = false }) { Text("Done") } }
        )
    }
    if (showPicker) {
        ColorPickerDialog(
            initial = s.customAccent,
            onDismiss = { showPicker = false },
            onPick = { c -> vm.update { it.copy(customAccent = c, accent = CUSTOM_ACCENT) }; showPicker = false }
        )
    }
    if (confirmHistory) {
        AlertDialog(
            onDismissRequest = { confirmHistory = false },
            title = { Text("Clear watch history?") },
            confirmButton = { TextButton(onClick = { vm.clearHistory(); confirmHistory = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmHistory = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ColorPickerDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1].coerceIn(0.2f, 1f)) }
    var bri by remember { mutableFloatStateOf(hsv[2].coerceIn(0.4f, 1f)) }
    val colorInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, bri))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom accent") },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(colorInt)))
                Spacer(Modifier.height(8.dp))
                Text("Hue", style = MaterialTheme.typography.labelMedium)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text("Saturation", style = MaterialTheme.typography.labelMedium)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0.2f..1f)
                Text("Brightness", style = MaterialTheme.typography.labelMedium)
                Slider(value = bri, onValueChange = { bri = it }, valueRange = 0.4f..1f)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(colorInt) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
