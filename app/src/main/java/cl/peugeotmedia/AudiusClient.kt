package cl.peugeotmedia

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Audius (https://audius.co) public API: música de artistas independientes con
 * streaming gratuito y autorizado. Solo se usan los endpoints oficiales.
 */
object AudiusClient {
    private const val BASE = "https://api.audius.co/v1"
    private const val APP = "OnTheRoadMedia"

    private val durations = HashMap<String, Int>()

    fun durationOf(id: String): Int = durations[id] ?: 0

    fun streamUrl(id: String): String = "$BASE/tracks/$id/stream?app_name=$APP"

    fun trending(genre: String?, limit: Int = 20): List<RoadMusicTrack> {
        val g = if (genre.isNullOrBlank()) "" else "&genre=" + enc(genre)
        return parse(get("$BASE/tracks/trending?app_name=$APP&limit=$limit$g").optJSONArray("data"))
    }

    fun search(query: String, limit: Int = 24): List<RoadMusicTrack> =
        parse(get("$BASE/tracks/search?app_name=$APP&limit=$limit&query=" + enc(query)).optJSONArray("data"))

    fun byId(id: String): RoadMusicTrack? =
        parse(JSONArray().put(get("$BASE/tracks/$id?app_name=$APP").optJSONObject("data"))).firstOrNull()

    private fun parse(arr: JSONArray?): List<RoadMusicTrack> {
        if (arr == null) return emptyList()
        val out = ArrayList<RoadMusicTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.has("is_streamable") && !o.optBoolean("is_streamable", true)) continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            val art = o.optJSONObject("artwork")
            val artUrl = art?.optString("480x480")?.takeIf { it.startsWith("https") }
                ?: art?.optString("150x150")?.takeIf { it.startsWith("https") }
            durations[id] = o.optInt("duration", 0)
            out.add(
                RoadMusicTrack(
                    id = id,
                    title = o.optString("title", "Sin título"),
                    artist = o.optJSONObject("user")?.optString("name").orEmpty().ifBlank { "Artista" },
                    album = o.optString("genre", ""),
                    artworkUrl = artUrl,
                    streamUrl = streamUrl(id)
                )
            )
        }
        return out
    }

    private fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 12000
        c.readTimeout = 15000
        c.setRequestProperty("Accept", "application/json")
        try {
            if (c.responseCode !in 200..299) throw java.io.IOException("Audius respondió ${c.responseCode}")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
