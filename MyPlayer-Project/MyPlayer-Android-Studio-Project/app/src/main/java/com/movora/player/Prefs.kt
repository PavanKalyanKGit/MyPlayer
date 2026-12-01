package com.movora.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small local key-value store. Everything stays on the device. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("my_player_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = sp.getInt("theme", d.themeMode),
            accent = sp.getInt("accent", d.accent),
            grid = sp.getBoolean("grid", d.grid),
            sortKey = sp.getInt("sortKey", d.sortKey),
            sortAsc = sp.getBoolean("sortAsc", d.sortAsc),
            resume = sp.getBoolean("resume", d.resume),
            defaultSpeed = sp.getFloat("speed", d.defaultSpeed),
            autoHideSec = sp.getInt("autoHide", d.autoHideSec),
            gDoubleTap = sp.getBoolean("gDouble", d.gDoubleTap),
            gSeek = sp.getBoolean("gSeek", d.gSeek),
            gBrightness = sp.getBoolean("gBright", d.gBrightness),
            gVolume = sp.getBoolean("gVol", d.gVolume),
            gPinch = sp.getBoolean("gPinch", d.gPinch),
            gLongPress = sp.getBoolean("gLong", d.gLongPress),
            subtitleScale = sp.getFloat("subScale", d.subtitleScale),
            subtitleColor = sp.getInt("subColor", d.subtitleColor),
            subtitleBottom = sp.getFloat("subBottom", d.subtitleBottom),
            palette = sp.getInt("palette", d.palette),
            amoled = sp.getBoolean("amoled", d.amoled),
            dynamicColor = sp.getBoolean("dynamic", d.dynamicColor),
            customAccent = sp.getInt("customAccent", d.customAccent)
        )
    }

    fun saveSettings(s: AppSettings) {
        sp.edit()
            .putInt("theme", s.themeMode)
            .putInt("accent", s.accent)
            .putBoolean("grid", s.grid)
            .putInt("sortKey", s.sortKey)
            .putBoolean("sortAsc", s.sortAsc)
            .putBoolean("resume", s.resume)
            .putFloat("speed", s.defaultSpeed)
            .putInt("autoHide", s.autoHideSec)
            .putBoolean("gDouble", s.gDoubleTap)
            .putBoolean("gSeek", s.gSeek)
            .putBoolean("gBright", s.gBrightness)
            .putBoolean("gVol", s.gVolume)
            .putBoolean("gPinch", s.gPinch)
            .putBoolean("gLong", s.gLongPress)
            .putFloat("subScale", s.subtitleScale)
            .putInt("subColor", s.subtitleColor)
            .putFloat("subBottom", s.subtitleBottom)
            .putInt("palette", s.palette)
            .putBoolean("amoled", s.amoled)
            .putBoolean("dynamic", s.dynamicColor)
            .putInt("customAccent", s.customAccent)
            .apply()
    }

    fun loadIds(key: String): Set<Long> =
        (sp.getStringSet(key, emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    fun saveIds(key: String, ids: Set<Long>) {
        sp.edit().putStringSet(key, ids.map { it.toString() }.toSet()).apply()
    }

    fun loadHistory(): List<HistoryEntry> {
        val raw = sp.getString("history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                HistoryEntry(o.getLong("id"), o.getLong("pos"), o.getLong("dur"), o.getLong("t"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveHistory(list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("pos", it.position).put("dur", it.duration).put("t", it.lastPlayed))
        }
        sp.edit().putString("history", arr.toString()).apply()
    }
}
