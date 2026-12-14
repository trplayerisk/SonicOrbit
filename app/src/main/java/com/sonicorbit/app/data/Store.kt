package com.sonicorbit.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.sonicorbit.app.audio.Profile
import org.json.JSONArray
import org.json.JSONObject

data class Track(val uri: String, val title: String)

/** Parçaları ve kullanıcı profillerini SharedPreferences içinde saklar. */
class Store(private val context: Context) {
    private val prefs = context.getSharedPreferences("sonicorbit", Context.MODE_PRIVATE)

    fun loadTracks(): List<Track> = try {
        val arr = JSONArray(prefs.getString("tracks", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Track(o.getString("uri"), o.getString("title"))
        }
    } catch (_: Exception) { emptyList() }

    fun saveTracks(tracks: List<Track>) {
        val arr = JSONArray()
        tracks.forEach { arr.put(JSONObject().put("uri", it.uri).put("title", it.title)) }
        prefs.edit().putString("tracks", arr.toString()).apply()
    }

    fun loadProfiles(): List<Profile> = try {
        val arr = JSONArray(prefs.getString("profiles", "[]"))
        (0 until arr.length()).map { Profile.fromJson(arr.getJSONObject(it)) }
    } catch (_: Exception) { emptyList() }

    fun saveProfiles(list: List<Profile>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }

    var lastProfileId: String
        get() = prefs.getString("lastProfile", "3d") ?: "3d"
        set(v) { prefs.edit().putString("lastProfile", v).apply() }

    fun displayName(uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) return c.getString(i).substringBeforeLast('.')
                }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment ?: "Bilinmeyen parça"
    }
}
