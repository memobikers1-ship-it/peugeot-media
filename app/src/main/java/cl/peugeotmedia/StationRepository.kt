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
        if (cached != null) {
            // Use what we have right now; refresh in the background when it is old.
            if (!fresh) refreshAsync(context.applicationContext, station)
            return merge(station, parse(cached))
        }
        // Stations with a built-in address can start right away; the lookup warms the cache for next time.
        if (station.knownUrls.isNotEmpty()) {
            refreshAsync(context.applicationContext, station)
            return merge(station, emptyList())
        }
        return merge(station, refresh(context, station))
    }

    private val inFlight = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun refresh(context: Context, station: Station): List<String> {
        val prefs = context.getSharedPreferences("radio_cache", Context.MODE_PRIVATE)
        val found = fetch(station)
        if (found.urls.isNotEmpty()) {
            prefs.edit()
                .putString(station.id, JSONArray(found.urls).toString())
                .putString(station.id + "_icon", found.icons.firstOrNull() ?: "")
                .putString(station.id + "_icons", JSONArray(found.icons).toString())
                .putLong(station.id + "_ts", System.currentTimeMillis())
                .apply()
        }
        return found.urls
    }

    /** Logo address of a station, when the radio directory has one. */
    fun icons(context: Context, station: Station): List<String> {
        val json = context.getSharedPreferences("radio_cache", Context.MODE_PRIVATE).getString(station.id + "_icons", null)
        val cached = if (json == null) emptyList() else parse(json).filter { it.startsWith("http") }
        val d = Stations.DOMAINS[station.id]
        val extra = if (d == null) emptyList() else listOf(
            "https://t3.gstatic.com/faviconV2?client=SOCIAL&type=FAVICON&fallback_opts=TYPE,SIZE,URL&url=https://" + d + "&size=256",
            "https://www." + d + "/apple-touch-icon.png",
            "https://" + d + "/apple-touch-icon.png",
            "https://www.google.com/s2/favicons?sz=256&domain=" + d,
            "https://icons.duckduckgo.com/ip3/" + d + ".ico"
        )
        return (cached + extra).distinct()
    }

    private class Found(val urls: List<String>, val icons: List<String>)

    private fun refreshAsync(context: Context, station: Station) {
        if (!inFlight.add(station.id)) return
        Thread {
            try { refresh(context, station) } finally { inFlight.remove(station.id) }
        }.start()
    }

    /** Looks up every station that has no fresh cache, four at a time, so the first tap on a radio starts instantly. */
    fun prefetch(context: Context) {
        val prefs = context.getSharedPreferences("radio_cache", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val pending = Stations.all.filter { now - prefs.getLong(it.id + "_ts", 0L) >= TTL_MS || !prefs.contains(it.id + "_icons") }
        if (pending.isEmpty()) return
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
        pending.forEach { station -> pool.execute { try { refresh(context, station) } catch (_: Exception) { } } }
        pool.shutdown()
        pool.awaitTermination(60, java.util.concurrent.TimeUnit.SECONDS)
    }

    private fun merge(station: Station, dynamic: List<String>): List<String> =
        (station.knownUrls + dynamic).distinct()

    private fun parse(json: String): List<String> {
        val array = JSONArray(json)
        return (0 until array.length()).map { array.getString(it) }
    }

    private fun fetch(station: Station): Found {
        for (q in station.queries) {
            val found = query(q)
            if (found.urls.isNotEmpty()) return found
        }
        return Found(emptyList(), emptyList())
    }

    private fun query(name: String): Found {
        val path = "/json/stations/search?name=" + URLEncoder.encode(name, "UTF-8") +
            "&countrycode=CL&hidebroken=true&order=votes&reverse=true&limit=10"
        val wanted = normalize(name)
        for (host in hosts) {
            try {
                val connection = URL(host + path).openConnection() as HttpURLConnection
                connection.connectTimeout = 3000
                connection.readTimeout = 5000
                connection.setRequestProperty("User-Agent", "OnTheRoadMedia/0.7")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val array = JSONArray(body)
                val out = ArrayList<String>()
                val icons = ArrayList<String>()
                val fallbacks = ArrayList<String>()
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    if (!normalize(item.optString("name")).contains(wanted)) continue
                    if (item.optInt("lastcheckok", 1) != 1) continue
                    val url = item.optString("url_resolved").ifEmpty { item.optString("url") }
                    if (url.isNotEmpty()) out.add(url)
                    val favicon = item.optString("favicon")
                    if (favicon.startsWith("http")) icons.add(favicon)
                    val home = item.optString("homepage")
                    val domain = try { java.net.URI(home).host } catch (_: Exception) { null }
                    if (!domain.isNullOrEmpty()) fallbacks.add("https://www.google.com/s2/favicons?sz=128&domain=" + domain)
                    if (out.size >= 4) break
                }
                return Found(out, (icons + fallbacks).distinct().take(6))
            } catch (_: Exception) {
            }
        }
        return Found(emptyList(), emptyList())
    }
}
