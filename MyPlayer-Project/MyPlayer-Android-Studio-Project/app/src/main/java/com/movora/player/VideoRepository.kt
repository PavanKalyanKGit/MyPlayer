package com.movora.player

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore

object VideoRepository {
    @Suppress("DEPRECATION")
    fun load(context: Context): List<VideoItem> {
        val collection = if (Build.VERSION.SDK_INT >= 29)
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATA
        )
        val result = ArrayList<VideoItem>()
        context.contentResolver.query(
            collection, projection,
            "${MediaStore.Video.Media.SIZE} > 0", null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { c ->
            val idC = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameC = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durC = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeC = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val wC = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val hC = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val dC = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val pC = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
            while (c.moveToNext()) {
                val id = c.getLong(idC)
                result += VideoItem(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    name = c.getString(nameC) ?: "Video",
                    duration = c.getLong(durC),
                    size = c.getLong(sizeC),
                    width = c.getInt(wC),
                    height = c.getInt(hC),
                    dateAdded = c.getLong(dC),
                    path = c.getString(pC) ?: ""
                )
            }
        }
        return result
    }
}
