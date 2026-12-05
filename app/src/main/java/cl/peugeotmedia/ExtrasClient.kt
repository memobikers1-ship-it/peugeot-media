package cl.peugeotmedia

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Una canción por nombre (sin URI de Spotify todavía). */
data class SongRef(val title: String, val artist: String)

/**
 * Datos extra del reproductor, de servicios gratis y sin clave:
 * - LRCLIB (lrclib.net): letras sincronizadas.
 * - Deezer (api.deezer.com): canciones parecidas. Spotify ya no da recomendaciones a apps nuevas,
 *   así que Deezer solo dice QUÉ canciones se parecen; suenan igual por Spotify.
 * Todas las funciones bloquean: llamarlas desde un hilo.
 */
object ExtrasClient {

    private const val USER_AGENT = "OnTheRoadMedia/0.9 (Android)"

    /** Letra sincronizada (LRC) o, si no hay, la letra simple como líneas sin tiempo. Null si no se encontró. */
    fun lyrics(title: String, artist: String, durationMs: Int): Pair<List<LyricLine>, List<String>>? {
        val t = enc(title)
        val a = enc(artist)
        val exact = runCatching {
            val seconds = durationMs / 1000
            val url = "https://lrclib.net/api/get?track_name=$t&artist_name=$a" + if (seconds > 0) "&duration=$seconds" else ""
            get(url)?.let { JSONObject(it) }
        }.getOrNull()
        val best = exact?.takeIf { hasLyrics(it) } ?: runCatching {
            val arr = JSONArray(get("https://lrclib.net/api/search?track_name=$t&artist_name=$a") ?: "[]")
            val all = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            all.firstOrNull { it.optString("syncedLyrics").isNotBlank() } ?: all.firstOrNull { hasLyrics(it) }
        }.getOrNull() ?: return null
        val synced = Lyrics.parseLrc(best.optString("syncedLyrics"))
        val plain = best.optString("plainLyrics").lines().map { it.trim() }
        if (synced.isEmpty() && plain.all { it.isEmpty() }) return null
        return synced to plain
    }

    private fun hasLyrics(o: JSONObject) =
        !o.isNull("syncedLyrics") && o.optString("syncedLyrics").isNotBlank() ||
            !o.isNull("plainLyrics") && o.optString("plainLyrics").isNotBlank()

    /** Canciones parecidas a [title] de [artist], de otros artistas también ("radio" del artista en Deezer). */
    fun similar(title: String, artist: String, limit: Int = 25): List<SongRef> {
        val artistId = runCatching {
            val q = enc("artist:\"$artist\" track:\"$title\"")
            JSONObject(get("https://api.deezer.com/search?q=$q&limit=1") ?: "{}")
                .optJSONArray("data")?.optJSONObject(0)?.optJSONObject("artist")?.optLong("id")?.takeIf { it > 0 }
        }.getOrNull() ?: runCatching {
            JSONObject(get("https://api.deezer.com/search/artist?q=${enc(artist)}&limit=1") ?: "{}")
                .optJSONArray("data")?.optJSONObject(0)?.optLong("id")?.takeIf { it > 0 }
        }.getOrNull() ?: return emptyList()

        val radio = runCatching {
            val arr = JSONObject(get("https://api.deezer.com/artist/$artistId/radio?limit=$limit") ?: "{}").optJSONArray("data")
            if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("title_short").ifBlank { o.optString("title") }
                val by = o.optJSONObject("artist")?.optString("name").orEmpty()
                if (name.isBlank() || by.isBlank()) null else SongRef(name, by)
            }
        }.getOrDefault(emptyList())
        val currentBase = Versions.baseTitle(title)
        return radio
            .filterNot { Versions.baseTitle(it.title) == currentBase && it.artist.equals(artist, ignoreCase = true) }
            .distinctBy { Versions.baseTitle(it.title) + "|" + it.artist.lowercase() }
    }

    private fun enc(s: String) = URLEncoder.encode(s.trim(), "UTF-8")

    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8000
            c.readTimeout = 10000
            c.setRequestProperty("User-Agent", USER_AGENT)
            if (c.responseCode in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            c.disconnect()
        }
    }
}
