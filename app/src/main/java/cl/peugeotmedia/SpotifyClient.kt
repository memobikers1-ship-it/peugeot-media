package cl.peugeotmedia

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

data class SpotifySearchItem(val id: String, val name: String, val subtitle: String, val uri: String, val type: String, val imageUrl: String?)

data class Playlist(val id: String, val name: String, val owner: String, val imageUrl: String?) {
    val uri: String get() = "spotify:playlist:$id"
}

class SpotifyClient(context: Context) {
    private val prefs = context.getSharedPreferences("spotify", Context.MODE_PRIVATE)

    var clientId: String
        get() = prefs.getString("client_id", "") ?: ""
        set(value) {
            prefs.edit().putString("client_id", value.trim()).apply()
        }

    /** "Reproducir automáticamente": al tocar una canción suelta, se agregan parecidas a la cola. */
    var autoplay: Boolean
        get() = prefs.getBoolean("autoplay", true)
        set(value) {
            prefs.edit().putBoolean("autoplay", value).apply()
        }

    val isConnected: Boolean get() = !prefs.getString("refresh_token", null).isNullOrEmpty()

    fun buildAuthUri(): Uri {
        val random = SecureRandom()
        val verifierBytes = ByteArray(48)
        random.nextBytes(verifierBytes)
        val verifier = Base64.encodeToString(verifierBytes, B64)
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(digest, B64)
        val stateBytes = ByteArray(12)
        random.nextBytes(stateBytes)
        val state = Base64.encodeToString(stateBytes, B64)
        prefs.edit().putString("verifier", verifier).putString("state", state).apply()
        return Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", SCOPES)
            .build()
    }

    /** Blocking. Returns an error message, or null when the login worked. */
    fun handleRedirect(uri: Uri): String? {
        val error = uri.getQueryParameter("error")
        if (error != null) return "Spotify respondió: $error"
        val code = uri.getQueryParameter("code") ?: return "Spotify no devolvió el código de acceso"
        if (uri.getQueryParameter("state") != prefs.getString("state", null)) {
            return "La respuesta de Spotify no coincide con tu solicitud"
        }
        val verifier = prefs.getString("verifier", null) ?: return "Falta el verificador de seguridad"
        val (status, body) = request(
            "POST", TOKEN_URL, null,
            form(
                "grant_type" to "authorization_code",
                "code" to code,
                "redirect_uri" to REDIRECT,
                "client_id" to clientId,
                "code_verifier" to verifier
            ),
            "application/x-www-form-urlencoded"
        )
        if (status !in 200..299) return "Spotify rechazó el inicio de sesión (código $status)"
        saveTokens(JSONObject(body))
        return null
    }

    fun disconnect() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("expires_at")
            .apply()
    }

    @Throws(Exception::class)
    fun playlists(): List<Playlist> {
        val out = ArrayList<Playlist>()
        var url: String? = "https://api.spotify.com/v1/me/playlists?limit=50"
        var pages = 0
        while (url != null && pages < 4) {
            val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
            val (status, body) = request("GET", url, token)
            if (status == 401) throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
            if (status !in 200..299) throw IllegalStateException("Spotify respondió con el código $status")
            val json = JSONObject(body)
            val items = json.optJSONArray("items")
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    if (id.isEmpty()) continue
                    out.add(
                        Playlist(
                            id = id,
                            name = item.optString("name", "Sin nombre"),
                            owner = item.optJSONObject("owner")?.optString("display_name").orEmpty(),
                            imageUrl = pickImage(item)
                        )
                    )
                }
            }
            url = if (json.isNull("next")) null else json.optString("next").ifEmpty { null }
            pages++
        }
        return out
    }

    @Throws(Exception::class)
    fun search(query: String, filter: String = "all"): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val searchTypes = if (filter == "all") "track,artist,album,playlist" else filter
        val (status, body) = request("GET", "https://api.spotify.com/v1/search?q=$q&type=$searchTypes&limit=10", token)
        if (status !in 200..299) throw IllegalStateException("Spotify respondió con el código $status")
        val root = JSONObject(body)
        val out = ArrayList<SpotifySearchItem>()
        fun addItems(key: String, type: String) {
            val arr = root.optJSONObject(key)?.optJSONArray("items") ?: return
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val uri = item.optString("uri")
                if (id.isEmpty() || uri.isEmpty()) continue
                val subtitle = when (type) {
                    "track", "album" -> item.optJSONArray("artists")?.let { a ->
                        (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name") }.joinToString(", ")
                    }.orEmpty()
                    "artist" -> "Artista"
                    else -> "Playlist · " + item.optJSONObject("owner")?.optString("display_name").orEmpty()
                }
                val image = if (type == "track") pickImage(item.optJSONObject("album") ?: JSONObject()) else pickImage(item)
                out.add(SpotifySearchItem(id, item.optString("name", "Sin título"), subtitle, uri, type, image))
            }
        }
        addItems("tracks", "track")
        addItems("artists", "artist")
        addItems("albums", "album")
        addItems("playlists", "playlist")
        return out
    }

    @Throws(Exception::class)
    fun artistProfile(id: String): JSONObject {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val (status, body) = request("GET", "https://api.spotify.com/v1/artists/$id", token)
        if (status !in 200..299) throw IllegalStateException("No se pudo cargar el artista (código $status)")
        return JSONObject(body)
    }

    @Throws(Exception::class)
    fun artistAlbums(id: String): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val out = ArrayList<SpotifySearchItem>()
        val seen = HashSet<String>()
        var offset = 0
        var total = Int.MAX_VALUE
        // Spotify devuelve como máximo 10 álbumes por página en este endpoint.
        while (offset < total) {
            val url = "https://api.spotify.com/v1/artists/$id/albums?include_groups=album,single,compilation&limit=10&offset=$offset"
            val (status, body) = request("GET", url, token)
            if (status !in 200..299) {
                if (out.isEmpty()) throw IllegalStateException("No se pudo cargar la discografía (código $status)")
                break
            }
            val page = JSONObject(body)
            val arr = page.optJSONArray("items") ?: break
            total = page.optInt("total", offset + arr.length())
            for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                val albumId = a.optString("id")
                if (albumId.isBlank() || !seen.add(albumId)) continue
                out.add(SpotifySearchItem(albumId, a.optString("name"), a.optString("release_date").take(4), a.optString("uri"), "album", pickImage(a)))
            }
            if (arr.length() == 0) break
            offset += arr.length()
        }
        return out
    }

    /** Últimos álbumes y sencillos del artista, del más nuevo al más antiguo. Devuelve (item, fecha yyyy-mm-dd). */
    fun artistLatestReleases(id: String): List<Pair<SpotifySearchItem, String>> {
        val token = accessToken() ?: return emptyList()
        val found = ArrayList<Pair<SpotifySearchItem, String>>()
        val seen = HashSet<String>()
        for (group in listOf("single", "album")) {
            try {
                val (status, body) = request("GET", "https://api.spotify.com/v1/artists/$id/albums?include_groups=$group&limit=10", token)
                if (status !in 200..299) continue
                val arr = JSONObject(body).optJSONArray("items") ?: continue
                for (i in 0 until arr.length()) {
                    val a = arr.optJSONObject(i) ?: continue
                    val albumId = a.optString("id")
                    if (albumId.isBlank() || !seen.add(albumId)) continue
                    val kind = when (a.optString("album_type")) { "single" -> "Sencillo"; "compilation" -> "Recopilación"; else -> "Álbum" }
                    found.add(SpotifySearchItem(albumId, a.optString("name"), kind, a.optString("uri"), "album", pickImage(a)) to a.optString("release_date"))
                }
            } catch (_: Exception) { }
        }
        return found.sortedByDescending { it.second }.take(10)
    }

    /** Canciones más populares del artista (puede no estar disponible para algunas apps de Spotify). */
    fun artistTopTracks(id: String): List<SpotifySearchItem> {
        val token = accessToken() ?: return emptyList()
        return try {
            val (status, body) = request("GET", "https://api.spotify.com/v1/artists/$id/top-tracks?market=from_token", token)
            if (status !in 200..299) return emptyList()
            val arr = JSONObject(body).optJSONArray("tracks") ?: return emptyList()
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let { t -> trackFrom(t) } }.take(10)
        } catch (_: Exception) { emptyList() }
    }

    @Throws(Exception::class)
    /** Songs of a playlist (first 100). */
    fun playlistTracks(id: String): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        var (status, body) = request("GET", "https://api.spotify.com/v1/playlists/$id/items?limit=50", token)
        if (status !in 200..299) {
            val old = request("GET", "https://api.spotify.com/v1/playlists/$id/tracks?limit=50", token)
            status = old.first; body = old.second
        }
        if (status !in 200..299) throw IllegalStateException("No se pudieron cargar las canciones (código $status)")
        val arr = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val out = ArrayList<SpotifySearchItem>()
        for (i in 0 until arr.length()) {
            val entry = arr.optJSONObject(i) ?: continue
            val t = entry.optJSONObject("item") ?: entry.optJSONObject("track") ?: continue
            val uri = t.optString("uri")
            if (!uri.startsWith("spotify:track:")) continue
            val artists = t.optJSONArray("artists")
            val names = if (artists == null) "" else (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
            val imgs = t.optJSONObject("album")?.optJSONArray("images")
            val image = if (imgs != null && imgs.length() > 0) imgs.optJSONObject(imgs.length() / 2)?.optString("url") else null
            out.add(SpotifySearchItem(t.optString("id"), t.optString("name"), names, uri, "track", image?.ifEmpty { null }))
        }
        return out
    }

    /** Plays a playlist, optionally starting at one song of it. */
    fun playContext(contextUri: String, offsetUri: String? = null, deviceId: String? = null): Int {
        val token = accessToken() ?: return 401
        val json = JSONObject().put("context_uri", contextUri)
        if (offsetUri != null) json.put("offset", JSONObject().put("uri", offsetUri))
        val suffix = if (deviceId != null) "?device_id=" + URLEncoder.encode(deviceId, "UTF-8") else ""
        return request("PUT", "https://api.spotify.com/v1/me/player/play$suffix", token, json.toString()).first
    }

    fun albumTracks(id: String): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val (status, body) = request("GET", "https://api.spotify.com/v1/albums/$id/tracks?limit=50", token)
        if (status !in 200..299) throw IllegalStateException("No se pudieron cargar las canciones (código $status)")
        val arr = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val out = ArrayList<SpotifySearchItem>()
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val artists = t.optJSONArray("artists")
            val names = if (artists == null) "" else (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
            out.add(SpotifySearchItem(t.optString("id"), t.optString("name"), names, t.optString("uri"), "track", null))
        }
        return out
    }

    @Throws(Exception::class)
    fun recentlyPlayed(): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player/recently-played?limit=10", token)
        if (status !in 200..299) throw IllegalStateException("No se pudo cargar lo reproducido recientemente (código $status)")
        val arr = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val out = ArrayList<SpotifySearchItem>()
        for (i in 0 until arr.length()) {
            val track = arr.optJSONObject(i)?.optJSONObject("track") ?: continue
            val artists = track.optJSONArray("artists")
            val artistNames = if (artists == null) "" else (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
            out.add(SpotifySearchItem(track.optString("id"), track.optString("name"), artistNames, track.optString("uri"), "track", pickImage(track.optJSONObject("album") ?: JSONObject())))
        }
        return out
    }

    /**
     * Returns up to eight distinct albums from the listening history.
     * Android Auto's host chooses the actual number of grid columns; this keeps
     * the recent-albums folder focused on the eight cover cards requested.
     */
    private fun trackFrom(track: JSONObject): SpotifySearchItem {
        val artists = track.optJSONArray("artists")
        val names = if (artists == null) "" else (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
        return SpotifySearchItem(track.optString("id"), track.optString("name"), names, track.optString("uri"), "track", pickImage(track.optJSONObject("album") ?: JSONObject()))
    }

    /** Your most listened songs: Spotify's own top list, or the ones repeated most in your recent history. */
    @Throws(Exception::class)
    fun topTracks(): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val (topStatus, topBody) = request("GET", "https://api.spotify.com/v1/me/top/tracks?limit=8&time_range=short_term", token)
        if (topStatus in 200..299) {
            val arr = JSONObject(topBody).optJSONArray("items")
            if (arr != null && arr.length() > 0) return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { trackFrom(it) }
        }
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player/recently-played?limit=50", token)
        if (status !in 200..299) throw IllegalStateException("No se pudo cargar lo más escuchado (código $status)")
        val arr = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val counts = LinkedHashMap<String, Pair<SpotifySearchItem, Int>>()
        for (i in 0 until arr.length()) {
            val track = arr.optJSONObject(i)?.optJSONObject("track") ?: continue
            val item = trackFrom(track)
            val prev = counts[item.uri]
            counts[item.uri] = item to ((prev?.second ?: 0) + 1)
        }
        return counts.values.sortedByDescending { it.second }.take(8).map { it.first }
    }

    @Throws(Exception::class)
    fun recentlyPlayedMedia(): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player/recently-played?limit=50", token)
        if (status !in 200..299) throw IllegalStateException("No se pudo cargar tu actividad reciente (código $status)")
        val arr = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val albums = ArrayList<SpotifySearchItem>()
        val seenAlbums = HashSet<String>()
        for (i in 0 until arr.length()) {
            val entry = arr.optJSONObject(i) ?: continue
            val track = entry.optJSONObject("track") ?: continue
            val album = track.optJSONObject("album") ?: continue
            val albumId = album.optString("id")
            if (albumId.isBlank() || !seenAlbums.add(albumId)) continue
            val artists = album.optJSONArray("artists")
            val artistNames = if (artists == null) "" else
                (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
            albums.add(
                SpotifySearchItem(
                    albumId,
                    album.optString("name", "Álbum"),
                    artistNames,
                    album.optString("uri"),
                    "album",
                    pickImage(album)
                )
            )
            if (albums.size == 8) break
        }
        return albums
    }

    /** Playlists y álbumes desde los que escuchaste música recientemente (hasta 10). */
    @Throws(Exception::class)
    fun recentlyPlayedCollections(): List<SpotifySearchItem> {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció. Vuelve a conectar.")
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player/recently-played?limit=50", token)
        if (status !in 200..299) throw IllegalStateException("No se pudo cargar tu actividad reciente (código $status)")
        val arr = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val out = ArrayList<SpotifySearchItem>()
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val entry = arr.optJSONObject(i) ?: continue
            val ctx = entry.optJSONObject("context")
            val ctxType = ctx?.optString("type").orEmpty()
            val ctxUri = ctx?.optString("uri").orEmpty()
            if (ctxType == "playlist" && ctxUri.startsWith("spotify:playlist:")) {
                if (!seen.add(ctxUri)) continue
                val id = ctxUri.removePrefix("spotify:playlist:")
                try {
                    val (st, b) = request("GET", "https://api.spotify.com/v1/playlists/$id?fields=name,images,owner(display_name)", token)
                    if (st in 200..299) {
                        val o = JSONObject(b)
                        out.add(SpotifySearchItem(id, o.optString("name", "Playlist"),
                            o.optJSONObject("owner")?.optString("display_name").orEmpty(), ctxUri, "playlist", pickImage(o)))
                    }
                } catch (_: Exception) { }
            } else {
                val album = entry.optJSONObject("track")?.optJSONObject("album") ?: continue
                val uri = album.optString("uri")
                if (uri.isBlank() || !seen.add(uri)) continue
                val artists = album.optJSONArray("artists")
                val names = if (artists == null) "" else
                    (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
                out.add(SpotifySearchItem(album.optString("id"), album.optString("name", "Álbum"), names, uri, "album", pickImage(album)))
            }
            if (out.size == 10) break
        }
        return out
    }

    fun currentPlayback(): JSONObject? {
        val token = accessToken() ?: throw IllegalStateException("Tu sesión de Spotify venció.")
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player", token)
        if (status == 204 || body.isBlank()) return null
        if (status !in 200..299) throw IllegalStateException("Spotify respondió con el código $status")
        return JSONObject(body)
    }

    /** true/false if the item is in "Tus me gusta", null if Spotify did not answer (e.g. old login without library permission). */
    fun isSaved(uri: String): Boolean? {
        val token = accessToken() ?: return null
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/library/contains?uris=" + URLEncoder.encode(uri, "UTF-8"), token)
        if (status !in 200..299) return null
        return try { org.json.JSONArray(body).optBoolean(0, false) } catch (_: Exception) { null }
    }

    fun setSaved(uri: String, saved: Boolean): Int {
        val token = accessToken() ?: return 401
        return request(if (saved) "PUT" else "DELETE", "https://api.spotify.com/v1/me/library?uris=" + URLEncoder.encode(uri, "UTF-8"), token, "").first
    }

    fun seek(positionMs: Int): Int {
        val token = accessToken() ?: return 401
        return request("PUT", "https://api.spotify.com/v1/me/player/seek?position_ms=" + positionMs.coerceAtLeast(0), token, "").first
    }

    fun setShuffle(enabled: Boolean): Int {
        val token = accessToken() ?: return 401
        return request("PUT", "https://api.spotify.com/v1/me/player/shuffle?state=" + enabled, token, "").first
    }

    fun setRepeat(mode: String): Int {
        val token = accessToken() ?: return 401
        return request("PUT", "https://api.spotify.com/v1/me/player/repeat?state=" + mode, token, "").first
    }

    fun playItem(uri: String, type: String, deviceId: String? = null): Int {
        val token = accessToken() ?: return 401
        val body = if (type == "track") JSONObject().put("uris", org.json.JSONArray().put(uri)).toString()
                   else JSONObject().put("context_uri", uri).toString()
        val suffix = if (deviceId != null) "?device_id=" + URLEncoder.encode(deviceId, "UTF-8") else ""
        val code = request("PUT", "https://api.spotify.com/v1/me/player/play$suffix", token, body).first
        if (type == "track" && code in 200..299 && autoplay) {
            // The song starts first; the "radio" songs are queued behind it in the background.
            Thread {
                try {
                    Thread.sleep(1500)
                    queueRadio(token, uri, deviceId)
                } catch (_: Exception) { }
            }.start()
        }
        return code
    }

    private fun queueRadio(token: String, seedUri: String, deviceId: String?) {
        for (track in radioTracks(token, seedUri).take(12)) {
            val device = if (deviceId != null) "&device_id=" + URLEncoder.encode(deviceId, "UTF-8") else ""
            request("POST", "https://api.spotify.com/v1/me/player/queue?uri=" + URLEncoder.encode(track, "UTF-8") + device, token)
        }
    }

    /** Songs to keep playing after a single song, like a radio: similar ones, or your recent ones. */
    private fun radioTracks(token: String, seedUri: String): List<String> {
        val seedId = seedUri.substringAfterLast(':')
        try {
            val seed = trackInfo(token, seedUri)
            if (seed != null) {
                val found = similarUris(seed.title, seed.artist, max = 15).filter { it != seedUri }
                if (found.isNotEmpty()) return found
            }
        } catch (_: Exception) {
        }
        try {
            val (status, body) = request("GET", "https://api.spotify.com/v1/recommendations?limit=30&seed_tracks=$seedId", token)
            if (status in 200..299) {
                val tracks = JSONObject(body).optJSONArray("tracks")
                val found = if (tracks == null) emptyList() else
                    (0 until tracks.length()).mapNotNull { tracks.optJSONObject(it)?.optString("uri") }.filter { it.isNotEmpty() && it != seedUri }
                if (found.isNotEmpty()) return found
            }
        } catch (_: Exception) {
        }
        try {
            val (status, body) = request("GET", "https://api.spotify.com/v1/me/player/recently-played?limit=50", token)
            if (status in 200..299) {
                val items = JSONObject(body).optJSONArray("items")
                if (items != null) {
                    val uris = (0 until items.length()).mapNotNull { items.optJSONObject(it)?.optJSONObject("track")?.optString("uri") }
                        .filter { it.startsWith("spotify:track:") && it != seedUri }.distinct()
                    return uris.shuffled().take(30)
                }
            }
        } catch (_: Exception) {
        }
        return emptyList()
    }

    /** Lo que suena y la cola de Spotify ("A continuación"). Null si no se pudo leer. */
    fun queue(): Pair<SpotifySearchItem?, List<SpotifySearchItem>>? {
        val token = accessToken() ?: return null
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player/queue", token)
        if (status !in 200..299 || body.isBlank()) return null
        val root = JSONObject(body)
        val current = root.optJSONObject("currently_playing")?.takeIf { it.optString("type") == "track" }?.let { trackFrom(it) }
        val arr = root.optJSONArray("queue")
        val items = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.takeIf { it.optString("type") == "track" }?.let { trackFrom(it) }
        }
        return current to items
    }

    /** Agrega una canción al final de la cola. */
    fun addToQueue(uri: String): Int {
        val token = accessToken() ?: return 401
        return request("POST", "https://api.spotify.com/v1/me/player/queue?uri=" + URLEncoder.encode(uri, "UTF-8"), token).first
    }

    /** Reproduce una lista de canciones (un "mix") en el dispositivo activo. */
    fun playUris(uris: List<String>, deviceId: String? = null): Int {
        val token = accessToken() ?: return 401
        val arr = org.json.JSONArray()
        uris.take(50).forEach { arr.put(it) }
        val suffix = if (deviceId != null) "?device_id=" + URLEncoder.encode(deviceId, "UTF-8") else ""
        return request("PUT", "https://api.spotify.com/v1/me/player/play$suffix", token, JSONObject().put("uris", arr).toString()).first
    }

    /** La canción de Spotify que corresponde a [title] de [artist], o null. */
    fun findTrack(title: String, artist: String): SpotifySearchItem? {
        val token = accessToken() ?: return null
        val q = URLEncoder.encode("track:$title artist:$artist", "UTF-8")
        val (status, body) = request("GET", "https://api.spotify.com/v1/search?q=$q&type=track&limit=1", token)
        if (status !in 200..299) return null
        val item = JSONObject(body).optJSONObject("tracks")?.optJSONArray("items")?.optJSONObject(0) ?: return null
        return trackFrom(item)
    }

    /** Lo que suena según Spotify: título y primer artista de una canción por su URI. */
    private fun trackInfo(token: String, uri: String): SongRef? {
        val id = uri.substringAfterLast(':')
        val (status, body) = request("GET", "https://api.spotify.com/v1/tracks/$id", token)
        if (status !in 200..299) return null
        val o = JSONObject(body)
        val artist = o.optJSONArray("artists")?.optJSONObject(0)?.optString("name").orEmpty()
        val name = o.optString("name")
        return if (name.isBlank() || artist.isBlank()) null else SongRef(name, artist)
    }

    /** Canciones de Spotify parecidas (Deezer dice cuáles; aquí se buscan en Spotify, varias a la vez). */
    fun similarUris(title: String, artist: String, max: Int = 20): List<String> =
        similarTracks(title, artist, max).map { it.uri }

    fun similarTracks(title: String, artist: String, max: Int = 20): List<SpotifySearchItem> {
        val refs = ExtrasClient.similar(title, artist).take(max)
        if (refs.isEmpty()) return emptyList()
        val pool = java.util.concurrent.Executors.newFixedThreadPool(5)
        return try {
            refs.map { ref -> pool.submit<SpotifySearchItem?> { runCatching { findTrack(ref.title, ref.artist) }.getOrNull() } }
                .mapNotNull { runCatching { it.get(15, java.util.concurrent.TimeUnit.SECONDS) }.getOrNull() }
                .distinctBy { it.uri }
        } finally {
            pool.shutdownNow()
        }
    }

    /** Ids of devices Spotify can play on right now (phone first). Empty when none is awake. */
    fun devices(): List<String> {
        val token = accessToken() ?: return emptyList()
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player/devices", token)
        if (status !in 200..299) return emptyList()
        val array = try { JSONObject(body).optJSONArray("devices") } catch (_: Exception) { null } ?: return emptyList()
        val phones = ArrayList<String>()
        val others = ArrayList<String>()
        for (i in 0 until array.length()) {
            val d = array.optJSONObject(i) ?: continue
            val id = d.optString("id")
            if (id.isEmpty() || d.optBoolean("is_restricted", false)) continue
            val list = if (d.optString("type").equals("Smartphone", true)) phones else others
            if (d.optBoolean("is_active", false)) list.add(0, id) else list.add(id)
        }
        return phones + others
    }

    /** Wakes a device up so the next play call is accepted. */
    fun transfer(deviceId: String): Int {
        val token = accessToken() ?: return 401
        val body = JSONObject().put("device_ids", org.json.JSONArray().put(deviceId)).put("play", false).toString()
        return request("PUT", "https://api.spotify.com/v1/me/player", token, body).first
    }

    fun next(): Int {
        val token = accessToken() ?: return 401
        return request("POST", "https://api.spotify.com/v1/me/player/next", token, "").first
    }

    fun previous(): Int {
        val token = accessToken() ?: return 401
        return request("POST", "https://api.spotify.com/v1/me/player/previous", token, "").first
    }

    /** Returns the HTTP status code. 2xx means it worked. */
    fun play(contextUri: String): Int {
        val token = accessToken() ?: return 401
        val body = JSONObject().put("context_uri", contextUri).toString()
        return request("PUT", "https://api.spotify.com/v1/me/player/play", token, body).first
    }

    private fun activeDeviceId(token: String): Pair<Int, String?> {
        val (status, body) = request("GET", "https://api.spotify.com/v1/me/player", token)
        if (status == 204 || body.isBlank()) return status to null
        if (status !in 200..299) return status to null
        val device = JSONObject(body).optJSONObject("device") ?: return 404 to null
        val id = device.optString("id").takeIf { it.isNotBlank() && it != "null" }
        return if (id == null) 404 to null else 200 to id
    }

    fun resume(): Int {
        val token = accessToken() ?: return 401
        var (status, deviceId) = activeDeviceId(token)
        if (deviceId == null) {
            val any = devices().firstOrNull()
            if (any != null) { transfer(any); deviceId = any; status = 200 }
        }
        if (status !in 200..299 || deviceId == null) return if (status == 204) 404 else status
        val url = "https://api.spotify.com/v1/me/player/play?device_id=" + URLEncoder.encode(deviceId, "UTF-8")
        return request("PUT", url, token, "").first
    }

    fun pause(): Int {
        val token = accessToken() ?: return 401
        val (status, deviceId) = activeDeviceId(token)
        if (status !in 200..299 || deviceId == null) return if (status == 204) 404 else status
        val url = "https://api.spotify.com/v1/me/player/pause?device_id=" + URLEncoder.encode(deviceId, "UTF-8")
        return request("PUT", url, token, "").first
    }

    private fun pickImage(item: JSONObject): String? {
        val images = item.optJSONArray("images") ?: return null
        var best: String? = null
        var bestWidth = Int.MAX_VALUE
        var fallback: String? = null
        for (i in 0 until images.length()) {
            val image = images.optJSONObject(i) ?: continue
            val url = image.optString("url")
            if (url.isEmpty()) continue
            if (fallback == null) fallback = url
            val width = image.optInt("width", 0)
            if (width in 150 until bestWidth) {
                best = url
                bestWidth = width
            }
        }
        return best ?: fallback
    }

    private fun accessToken(): String? {
        val now = System.currentTimeMillis()
        val token = prefs.getString("access_token", null)
        if (token != null && now < prefs.getLong("expires_at", 0L) - 60_000L) return token
        val refresh = prefs.getString("refresh_token", null) ?: return null
        val (status, body) = request(
            "POST", TOKEN_URL, null,
            form("grant_type" to "refresh_token", "refresh_token" to refresh, "client_id" to clientId),
            "application/x-www-form-urlencoded"
        )
        if (status == 400 || status == 401) {
            disconnect()
            return null
        }
        if (status !in 200..299) return null
        saveTokens(JSONObject(body))
        return prefs.getString("access_token", null)
    }

    private fun saveTokens(json: JSONObject) {
        val editor = prefs.edit()
            .putString("access_token", json.optString("access_token"))
            .putLong("expires_at", System.currentTimeMillis() + json.optLong("expires_in", 3600L) * 1000L)
        val refresh = json.optString("refresh_token")
        if (refresh.isNotEmpty()) editor.putString("refresh_token", refresh)
        editor.apply()
    }

    private fun form(vararg pairs: Pair<String, String>): String =
        pairs.joinToString("&") { URLEncoder.encode(it.first, "UTF-8") + "=" + URLEncoder.encode(it.second, "UTF-8") }

    private fun request(
        method: String,
        url: String,
        token: String?,
        body: String? = null,
        contentType: String = "application/json"
    ): Pair<Int, String> {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val REDIRECT = "cl.peugeotmedia://callback"
        private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
        private const val B64 = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        private const val SCOPES =
            "playlist-read-private playlist-read-collaborative user-read-playback-state user-modify-playback-state user-read-recently-played user-library-read user-library-modify user-top-read"
    }
}
