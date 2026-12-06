package cl.roadmusic

import android.content.Context

/** User-owned DJ settings, stored locally; no account or cloud profile is required. */
class RoadMusicDjPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("roadmusic_dj", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }

    var minimumMinutesBetweenComments: Int
        get() = prefs.getInt("minimum_gap_minutes", 12).coerceIn(5, 45)
        set(value) { prefs.edit().putInt("minimum_gap_minutes", value.coerceIn(5, 45)).apply() }

    var lastSpokenAt: Long
        get() = prefs.getLong("last_spoken_at", 0L)
        set(value) { prefs.edit().putLong("last_spoken_at", value).apply() }

    fun wasRecentlyUsed(scriptId: String): Boolean =
        prefs.getString("last_script_id", null) == scriptId

    fun markUsed(scriptId: String, at: Long = System.currentTimeMillis()) {
        prefs.edit().putString("last_script_id", scriptId).putLong("last_spoken_at", at).apply()
    }
}
