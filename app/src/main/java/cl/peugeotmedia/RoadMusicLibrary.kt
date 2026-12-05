package cl.peugeotmedia

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject

/**
 * RoadMusic's own track model and local library.
 *
 * A playable item must be an HTTPS audio URL supplied by a source that is
 * authorized to provide direct playback. Short-lived stream URLs are not saved.
 */
data class RoadMusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String? = null,
    val streamUrl: String
) {
    fun toMediaItem(): MediaItem {
        val uri = Uri.parse(streamUrl)
        require(uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()) {
            "RoadMusic necesita una URL HTTPS de audio válida."
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .apply {
                if (!artworkUrl.isNullOrBlank()) {
                    val art = Uri.parse(artworkUrl)
                    if (art.scheme.equals("https", true) && !art.host.isNullOrBlank()) {
                        setArtworkUri(art)
                    }
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId("roadmusic:track:$id")
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }
}

/** Local favorites only; expiring stream URLs are deliberately never persisted. */
class RoadMusicLibrary(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("roadmusic_library", Context.MODE_PRIVATE)

    fun favoriteIds(): Set<String> = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun isFavorite(trackId: String): Boolean = trackId in favoriteIds()

    fun setFavorite(trackId: String, favorite: Boolean) {
        val updated = favoriteIds().toMutableSet()
        if (favorite) updated.add(trackId) else updated.remove(trackId)
        prefs.edit().putStringSet(KEY_FAVORITES, updated).apply()
    }

    fun savePlaylist(name: String, trackIds: List<String>) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "La playlist necesita un nombre." }
        val playlists = readPlaylists()
        playlists.put(cleanName, JSONArray(trackIds.distinct()))
        prefs.edit().putString(KEY_PLAYLISTS, playlists.toString()).apply()
    }

    /** Guarda la foto de portada de una playlist (por ejemplo la de YouTube). */
    fun setPlaylistCover(name: String, url: String?) {
        if (url.isNullOrBlank()) return
        val covers = readCovers()
        covers.put(name.trim(), url)
        prefs.edit().putString(KEY_COVERS, covers.toString()).apply()
    }

    /** Portada guardada, o la de la primera canción que tenga foto. */
    fun playlistCover(name: String): String? =
        readCovers().optString(name).ifBlank { null }
            ?: playlistTracks(name).firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl

    private fun readCovers(): JSONObject = try {
        JSONObject(prefs.getString(KEY_COVERS, "{}") ?: "{}")
    } catch (_: Exception) { JSONObject() }

    fun playlistTrackIds(name: String): List<String> =
        readPlaylists().optJSONArray(name)?.let { array ->
            (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
        } ?: emptyList()

    fun playlistNames(): List<String> {
        val playlists = readPlaylists()
        return (0 until playlists.length()).map { playlists.names()?.optString(it).orEmpty() }
            .filter(String::isNotBlank)
    }

    private fun readPlaylists(): JSONObject = try {
        JSONObject(prefs.getString(KEY_PLAYLISTS, "{}") ?: "{}")
    } catch (_: Exception) {
        JSONObject()
    }

    // ---- Metadatos locales (sin URLs de stream; se reconstruyen desde el id) ----

    fun rememberTrack(t: RoadMusicTrack) {
        val all = readTracks()
        all.put(t.id, JSONObject().put("t", t.title).put("a", t.artist).put("g", t.album).put("i", t.artworkUrl ?: ""))
        prefs.edit().putString(KEY_TRACKS, all.toString()).apply()
    }

    fun track(id: String): RoadMusicTrack? {
        val o = readTracks().optJSONObject(id) ?: return null
        return RoadMusicTrack(
            id = id, title = o.optString("t"), artist = o.optString("a"), album = o.optString("g"),
            artworkUrl = o.optString("i").ifBlank { null }, streamUrl = id
        )
    }

    fun addRecent(t: RoadMusicTrack) {
        rememberTrack(t)
        val ids = recentIds().toMutableList()
        ids.remove(t.id)
        ids.add(0, t.id)
        prefs.edit().putString(KEY_RECENTS, JSONArray(ids.take(30)).toString()).apply()
    }

    fun recentIds(): List<String> = try {
        val a = JSONArray(prefs.getString(KEY_RECENTS, "[]"))
        (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    } catch (_: Exception) { emptyList() }

    fun recents(): List<RoadMusicTrack> = recentIds().mapNotNull { track(it) }

    fun favorites(): List<RoadMusicTrack> = favoriteIds().mapNotNull { track(it) }

    fun playlistTracks(name: String): List<RoadMusicTrack> = playlistTrackIds(name).mapNotNull { track(it) }

    fun addToPlaylist(name: String, t: RoadMusicTrack) {
        rememberTrack(t)
        savePlaylist(name, playlistTrackIds(name) + t.id)
    }

    // ---- Playlists / álbumes escuchados (para "Para ti") ----

    fun addRecentCollection(c: RoadMusicCollection) {
        val list = recentCollections().filterNot { it.key == c.key }.toMutableList()
        list.add(0, c)
        val arr = JSONArray()
        list.take(20).forEach {
            arr.put(JSONObject().put("k", it.kind).put("r", it.ref).put("t", it.title)
                .put("s", it.subtitle).put("i", it.imageUrl ?: ""))
        }
        prefs.edit().putString(KEY_COLLECTIONS, arr.toString()).apply()
    }

    fun recentCollections(): List<RoadMusicCollection> = try {
        val a = JSONArray(prefs.getString(KEY_COLLECTIONS, "[]"))
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val kind = o.optString("k"); val ref = o.optString("r")
            if (kind.isBlank() || ref.isBlank()) null
            else RoadMusicCollection(kind, ref, o.optString("t"), o.optString("s"), o.optString("i").ifBlank { null })
        }.filter { it.kind != RoadMusicCollection.LOCAL || it.ref in playlistNames() }
    } catch (_: Exception) { emptyList() }

    private fun readTracks(): JSONObject = try {
        JSONObject(prefs.getString(KEY_TRACKS, "{}") ?: "{}")
    } catch (_: Exception) { JSONObject() }

    private companion object {
        const val KEY_TRACKS = "track_meta"
        const val KEY_RECENTS = "recent_ids"
        const val KEY_FAVORITES = "favorite_track_ids"
        const val KEY_PLAYLISTS = "playlists"
        const val KEY_COLLECTIONS = "recent_collections"
        const val KEY_COVERS = "playlist_covers"
    }
}

/** Una playlist o álbum escuchado: de YouTube, local de RoadMusic o de Spotify. */
data class RoadMusicCollection(
    val kind: String,      // yt, local, spotify_album, spotify_playlist
    val ref: String,       // URL de YouTube, nombre local o id de Spotify
    val title: String,
    val subtitle: String = "",
    val imageUrl: String? = null
) {
    val key: String get() = "$kind:$ref"

    companion object {
        const val YT = "yt"
        const val LOCAL = "local"
        const val SPOTIFY_ALBUM = "spotify_album"
        const val SPOTIFY_PLAYLIST = "spotify_playlist"
    }
}
