package com.movora.player

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    var videos by mutableStateOf<List<VideoItem>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var settings by mutableStateOf(prefs.loadSettings()); private set
    var favorites by mutableStateOf(prefs.loadIds("fav")); private set
    var hidden by mutableStateOf(prefs.loadIds("hidden")); private set
    var history by mutableStateOf(prefs.loadHistory()); private set

    var query by mutableStateOf("")
    var searching by mutableStateOf(false)
    var openFolder by mutableStateOf<String?>(null)

    var nowPlaying by mutableStateOf<VideoItem?>(null); private set
    private var queue: List<VideoItem> = emptyList()
    private var queueIndex = -1

    // ---- derived lists ----
    val library: List<VideoItem> by derivedStateOf { sorted(videos.filter { it.id !in hidden }) }
    val hiddenVideos: List<VideoItem> by derivedStateOf { videos.filter { it.id in hidden } }
    val favoriteVideos: List<VideoItem> by derivedStateOf { library.filter { it.id in favorites } }
    val recentlyAdded: List<VideoItem> by derivedStateOf { library.sortedByDescending { it.dateAdded }.take(12) }
    val historyVideos: List<Pair<VideoItem, HistoryEntry>> by derivedStateOf {
        val byId = library.associateBy { it.id }
        history.mapNotNull { e -> byId[e.id]?.let { it to e } }
    }
    val continueWatching: List<Pair<VideoItem, HistoryEntry>> by derivedStateOf {
        historyVideos.filter { (_, e) -> e.position > 5000 && e.duration > 0 && e.position < e.duration * 0.95 }.take(15)
    }
    val folders: List<FolderItem> by derivedStateOf {
        library.groupBy { it.folderPath }
            .map { (p, l) -> FolderItem(p, l.first().folderName, l.size, l.first()) }
            .sortedBy { it.name.lowercase() }
    }
    val searchResults: List<VideoItem> by derivedStateOf {
        if (query.isBlank()) emptyList()
        else library.filter { it.name.contains(query, true) || it.folderName.contains(query, true) }
    }

    private fun sorted(list: List<VideoItem>): List<VideoItem> {
        val cmp: Comparator<VideoItem> = when (settings.sortKey) {
            1 -> Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
            2 -> Comparator { a, b -> a.size.compareTo(b.size) }
            3 -> Comparator { a, b -> a.duration.compareTo(b.duration) }
            else -> Comparator { a, b -> a.dateAdded.compareTo(b.dateAdded) }
        }
        return if (settings.sortAsc) list.sortedWith(cmp) else list.sortedWith(cmp.reversed())
    }

    // ---- library ----
    fun refresh() {
        if (loading) return
        viewModelScope.launch {
            loading = true
            val result = withContext(Dispatchers.IO) {
                try {
                    VideoRepository.load(getApplication())
                } catch (e: Exception) {
                    emptyList()
                }
            }
            videos = result
            loading = false
        }
    }

    // ---- settings ----
    fun update(block: (AppSettings) -> AppSettings) {
        settings = block(settings)
        prefs.saveSettings(settings)
    }

    // ---- favorites / hidden / history ----
    fun toggleFavorite(v: VideoItem) {
        favorites = if (v.id in favorites) favorites - v.id else favorites + v.id
        prefs.saveIds("fav", favorites)
    }

    fun hide(v: VideoItem) {
        hidden = hidden + v.id
        prefs.saveIds("hidden", hidden)
    }

    fun unhide(id: Long) {
        hidden = hidden - id
        prefs.saveIds("hidden", hidden)
    }

    fun forget(v: VideoItem) {
        favorites = favorites - v.id
        hidden = hidden - v.id
        history = history.filter { it.id != v.id }
        prefs.saveIds("fav", favorites)
        prefs.saveIds("hidden", hidden)
        prefs.saveHistory(history)
    }

    fun clearHistory() {
        history = emptyList()
        prefs.saveHistory(history)
    }

    fun saveProgress(v: VideoItem, position: Long, duration: Long) {
        if (duration <= 0L) return
        if (position < 2000L && history.none { it.id == v.id }) return
        val list = listOf(HistoryEntry(v.id, position, duration, System.currentTimeMillis())) +
            history.filter { it.id != v.id }
        history = list.take(200)
        prefs.saveHistory(history)
    }

    fun resumePosition(v: VideoItem): Long {
        if (!settings.resume) return 0L
        val e = history.firstOrNull { it.id == v.id } ?: return 0L
        return if (e.position > 5000 && e.duration > 0 && e.position < e.duration * 0.95) e.position else 0L
    }

    // ---- playback queue ----
    fun play(v: VideoItem, list: List<VideoItem>) {
        queue = list
        queueIndex = list.indexOfFirst { it.id == v.id }
        nowPlaying = v
    }

    fun playExternal(uri: Uri, name: String) {
        val v = VideoItem(uri.toString().hashCode().toLong(), uri, name, 0, 0, 0, 0, 0, "")
        queue = listOf(v)
        queueIndex = 0
        nowPlaying = v
    }

    fun hasNext() = queueIndex in 0 until queue.size - 1
    fun hasPrev() = queueIndex > 0

    fun next() {
        if (hasNext()) {
            queueIndex++
            nowPlaying = queue[queueIndex]
        }
    }

    fun prev() {
        if (hasPrev()) {
            queueIndex--
            nowPlaying = queue[queueIndex]
        }
    }

    fun closePlayer() {
        nowPlaying = null
    }
}
