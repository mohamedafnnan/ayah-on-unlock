package com.example.verses

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class PrayerLocationProfile(val name: String, val latitude: Double, val longitude: Double, val source: String)

internal object PrayerLocationProfiles {
    private const val FILE = "wallpaper_settings"
    private const val KEY = "prayer_location_profiles_json"
    private const val ACTIVE = "prayer_active_location_profile"

    fun all(context: Context): List<PrayerLocationProfile> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val lat = item.optDouble("lat", Double.NaN)
                val lon = item.optDouble("lon", Double.NaN)
                val name = item.optString("name").trim().take(48)
                if (name.isBlank() || lat !in -90.0..90.0 || lon !in -180.0..180.0) null
                else PrayerLocationProfile(name, lat, lon, item.optString("source", "saved coordinates"))
            }.distinctBy { it.name.lowercase() }.take(20)
        }.getOrDefault(emptyList())
    }

    fun saveCurrent(context: Context, name: String): Boolean {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(48)
        if (clean.isBlank()) return false
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val lat = prefs.getString("prayer_latitude", null)?.toDoubleOrNull() ?: return false
        val lon = prefs.getString("prayer_longitude", null)?.toDoubleOrNull() ?: return false
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
        val profiles = all(context).toMutableList()
        val profile = PrayerLocationProfile(clean, lat, lon, prefs.getString("prayer_location_source", "saved coordinates") ?: "saved coordinates")
        val existing = profiles.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
        if (existing >= 0) profiles[existing] = profile else {
            if (profiles.size >= 20) return false
            profiles.add(profile)
        }
        val array = JSONArray()
        profiles.forEach { array.put(JSONObject().put("name", it.name).put("lat", it.latitude).put("lon", it.longitude).put("source", it.source)) }
        prefs.edit().putString(KEY, array.toString()).putString(ACTIVE, clean).apply()
        return true
    }

    fun activeName(context: Context): String? = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(ACTIVE, null)

    fun switchTo(context: Context, profile: PrayerLocationProfile) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(ACTIVE, profile.name)
            .putString("prayer_latitude", profile.latitude.toString())
            .putString("prayer_longitude", profile.longitude.toString())
            .putString("prayer_location_source", profile.source)
            .apply()
    }
}
