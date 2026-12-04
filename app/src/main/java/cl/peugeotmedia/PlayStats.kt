package cl.peugeotmedia

import android.content.Context
import org.json.JSONObject

/** Counts how many times each radio or RoadMusic song was started, for the "most listened" lists. */
object PlayStats {
    private const val PREFS = "play_stats"
    private const val KEY = "counts"

    @Synchronized
    fun hit(context: Context, key: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val json = read(prefs.getString(KEY, null))
        json.put(key, json.optInt(key, 0) + 1)
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    /** Keys that start with [prefix] (without it), most played first. */
    fun top(context: Context, prefix: String, limit: Int): List<String> {
        val json = read(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
        val out = ArrayList<Pair<String, Int>>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k.startsWith(prefix)) out.add(k.removePrefix(prefix) to json.optInt(k, 0))
        }
        return out.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    private fun read(text: String?): JSONObject = try { JSONObject(text ?: "{}") } catch (_: Exception) { JSONObject() }
}
