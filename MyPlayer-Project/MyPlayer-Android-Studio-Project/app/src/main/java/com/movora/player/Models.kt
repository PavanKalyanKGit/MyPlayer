package com.movora.player

import android.net.Uri

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val duration: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val dateAdded: Long,
    val path: String
) {
    val title: String get() = name.substringBeforeLast('.', name)
    val folderPath: String get() = path.substringBeforeLast('/', "")
    val folderName: String get() = folderPath.substringAfterLast('/').ifEmpty { "Videos" }
    val resolution: String get() = if (width > 0 && height > 0) "${width}×${height}" else ""
    val quality: String
        get() {
            val s = minOf(width, height)
            return when {
                s >= 2160 -> "4K"
                s >= 1440 -> "2K"
                s >= 1080 -> "FHD"
                s >= 720 -> "HD"
                else -> ""
            }
        }
}

data class FolderItem(val path: String, val name: String, val count: Int, val cover: VideoItem)

data class HistoryEntry(val id: Long, val position: Long, val duration: Long, val lastPlayed: Long)

val SORT_LABELS = listOf("Date added", "Name", "Size", "Duration")

data class AppSettings(
    val themeMode: Int = 0,          // 0 system, 1 light, 2 dark
    val accent: Int = 0,
    val grid: Boolean = false,
    val sortKey: Int = 0,
    val sortAsc: Boolean = false,
    val resume: Boolean = true,
    val defaultSpeed: Float = 1f,
    val autoHideSec: Int = 4,
    val gDoubleTap: Boolean = true,
    val gSeek: Boolean = true,
    val gBrightness: Boolean = true,
    val gVolume: Boolean = true,
    val gPinch: Boolean = true,
    val gLongPress: Boolean = true,
    val subtitleScale: Float = 1f,
    val subtitleColor: Int = 0,
    val subtitleBottom: Float = 0.08f,
    val palette: Int = 0,            // 0 Graphite, 1 Slate, 2 Stone, 3 Charcoal
    val amoled: Boolean = false,
    val dynamicColor: Boolean = false,
    val customAccent: Int = 0xFF00C896.toInt()
)

val SUBTITLE_COLORS = listOf(
    "White" to 0xFFFFFFFF.toInt(),
    "Yellow" to 0xFFFFEB3B.toInt(),
    "Green" to 0xFF69F0AE.toInt(),
    "Cyan" to 0xFF18FFFF.toInt()
)
