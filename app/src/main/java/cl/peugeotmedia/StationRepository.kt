package cl.peugeotmedia

import android.content.Context
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object StationRepository {
    private val hosts = listOf(
        "https://de1.api.radio-browser.info",
        "https://de2.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info"
    )
    private const val TTL_MS = 12L * 60 * 60 * 1000

    fun candidates(context: Context, station: Station): List<String> {
        val prefs = context.getSharedPreferences("radio_cache", Context.MODE_PRIVATE)
        val cached = prefs.getString(station.id, null)
        val savedAt = prefs.getLong(station.id + "_ts", 0L)
        val fresh = cached != null && System.currentTimeMillis() - savedAt < TTL_MS
        if (fresh && cached != null) return merge(station, parse(cached))

        val found = fetch(station)
        if (found.isNotEmpty()) {
            prefs.edit()
                .putString(station.id, JSONArray(found).toString())
                .putLong(station.id + "_ts", System.currentTimeMillis())
                .apply()
            return merge(station, found)
        }
        return merge(station, if (cached != null) parse(cached) else emptyList())
    }

    private fun merge(station: Station, dynamic: List<String>): List<String> =
        (station.knownUrls + dynamic).distinct()

    private fun parse(json: String): List<String> {
        val array = JSONArray(json)
        return (0 until array.length()).map { array.getString(it) }
    }

    private fun fetch(station: Station): List<String> {
        for (q in station.queries) {
            val urls = query(q)
            if (urls.isNotEmpty()) return urls
        }
        return emptyList()
    }

    private fun query(name: String): List<String> {
        val path = "/json/stations/search?name=" + URLEncoder.encode(name, "UTF-8") +
            "&countrycode=CL&hidebroken=true&order=votes&reverse=true&limit=10"
        val wanted = normalize(name)
        for (host in hosts) {
            try {
                val connection = URL(host + path).openConnection() as HttpURLConnection
                connection.connectTimeout = 6000
                connection.readTimeout = 8000
                connection.setRequestProperty("User-Agent", "OnTheRoadMedia/0.7")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val array = JSONArray(body)
                val out = ArrayList<String>()
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    if (!normalize(item.optString("name")).contains(wanted)) continue
                    if (item.optInt("lastcheckok", 1) != 1) continue
                    val url = item.optString("url_resolved").ifEmpty { item.optString("url") }
                    if (url.isNotEmpty()) out.add(url)
                    if (out.size >= 4) break
                }
                return out
            } catch (_: Exception) {
            }
        }
        return emptyList()
    }
}
