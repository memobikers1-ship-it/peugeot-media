package cl.peugeotmedia

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import java.io.ByteArrayOutputStream
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class RadioService : MediaLibraryService() {
    private var librarySession: MediaLibrarySession? = null
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private val fallbacks = ConcurrentHashMap<String, ConcurrentLinkedQueue<String>>()

    override fun onCreate() {
        super.onCreate()
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("OnTheRoadMedia/0.7")
        val radioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .setAudioAttributes(radioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val item = exo.currentMediaItem ?: return
                val next = fallbacks[item.mediaId]?.poll() ?: return
                exo.setMediaItem(item.buildUpon().setUri(next).build())
                exo.prepare()
                exo.play()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // Spotify items are a silent "fake" track: no audio focus (Spotify keeps it), no sound.
                val spotify = isSpotifyId(mediaItem?.mediaId)
                exo.setAudioAttributes(radioAttributes, !spotify)
                exo.repeatMode = if (spotify) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                exo.volume = if (spotify) 0f else 1f
            }
        })
        val player = RemotePlayer(exo)
        librarySession = MediaLibrarySession.Builder(this, player, LibraryCallback()).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = librarySession

    override fun onDestroy() {
        librarySession?.let {
            it.player.release()
            it.release()
        }
        librarySession = null
        executor.shutdown()
        super.onDestroy()
    }

    private val itemCache = ConcurrentHashMap<String, MediaItem>()

    private fun isSpotifyId(id: String?): Boolean =
        id != null && (id.startsWith(SP_PREFIX) || id.startsWith(TRACK_PREFIX))

    /** The silent stand-in the player "plays" while the real music is in the Spotify app. */
    private fun spotifyPlaceholder(id: String): MediaItem {
        val found: MediaMetadata? = if (id.startsWith(TRACK_PREFIX)) {
            itemCache[id]?.mediaMetadata
        } else {
            itemCache[PL_PREFIX + id.removePrefix(SP_PREFIX)]?.mediaMetadata
                ?.buildUpon()?.setIsBrowsable(false)?.setIsPlayable(true)?.setExtras(null)?.build()
        }
        val metadata: MediaMetadata = found ?: MediaMetadata.Builder().setTitle("Spotify").build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(RawResourceDataSource.buildRawResourceUri(R.raw.silence))
            .setMediaMetadata(metadata)
            .build()
    }

    /** Wraps the real player: for Spotify items, play/pause/next/previous are sent to the Spotify app. */
    private inner class RemotePlayer(private val exo: ExoPlayer) : ForwardingPlayer(exo) {
        private fun onSpotify() = isSpotifyId(exo.currentMediaItem?.mediaId)

        private fun spotifyCall(block: (SpotifyClient) -> Unit) {
            executor.execute { try { block(SpotifyClient(this@RadioService)) } catch (_: Exception) { } }
        }

        override fun getAvailableCommands(): Player.Commands {
            val base = super.getAvailableCommands()
            if (!onSpotify()) return base
            return base.buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                )
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)

        override fun play() {
            if (onSpotify()) spotifyCall { it.resume() }
            super.play()
        }

        override fun pause() {
            if (onSpotify()) spotifyCall { it.pause() }
            super.pause()
        }

        override fun seekToNext() {
            if (onSpotify()) spotifyCall { it.next() } else super.seekToNext()
        }

        override fun seekToNextMediaItem() {
            if (onSpotify()) spotifyCall { it.next() } else super.seekToNextMediaItem()
        }

        override fun seekToPrevious() {
            if (onSpotify()) spotifyCall { it.previous() } else super.seekToPrevious()
        }

        override fun seekToPreviousMediaItem() {
            if (onSpotify()) spotifyCall { it.previous() } else super.seekToPreviousMediaItem()
        }
    }

    private val artCache = ConcurrentHashMap<String, ByteArray>()

    /** Square badge with the station initials, so the grid in Android Auto has a picture per radio. */
    private fun stationArt(station: Station): ByteArray = artCache.getOrPut(station.id) {
        val size = 256
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val colors = intArrayOf(
            0xFFE53935.toInt(), 0xFF8E24AA.toInt(), 0xFF3949AB.toInt(), 0xFF00897B.toInt(),
            0xFFF4511E.toInt(), 0xFF1E88E5.toInt(), 0xFF43A047.toInt(), 0xFFFB8C00.toInt()
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = colors[Math.abs(station.id.hashCode()) % colors.size]
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 40f, 40f, paint)
        paint.color = Color.WHITE
        paint.textSize = 96f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(station.initials, size / 2f, size / 2f - (paint.descent() + paint.ascent()) / 2f, paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }

    private fun stationItem(station: Station): MediaItem {
        val base = station.toBrowseItem()
        return base.buildUpon()
            .setMediaMetadata(
                base.mediaMetadata.buildUpon()
                    .setArtworkData(stationArt(station), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    .build()
            )
            .build()
    }

    /** Android Auto content-style hints: show the children of a folder as a grid of big cards. */
    private fun gridExtras(): Bundle = Bundle().apply {
        putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 4)
        putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 4)
    }

    private fun rootParams(): LibraryParams = LibraryParams.Builder()
        .setExtras(Bundle().apply {
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 4)
            putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 1)
        })
        .build()

    private fun folder(id: String, title: String, type: Int): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(type)
                .setExtras(if (id == ROOT_ID) null else gridExtras())
                .build()
        )
        .build()

    private fun rootItem(): MediaItem = folder(ROOT_ID, "On The Road Media", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)

    private fun playlistItem(p: Playlist): MediaItem = MediaItem.Builder()
        .setMediaId(PL_PREFIX + p.id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(p.name)
                .setSubtitle(if (p.owner.isNotEmpty()) p.owner else "Playlist")
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                .setExtras(Bundle().apply {
                    putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 1)
                    putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 1)
                })
                .apply { p.imageUrl?.let { setArtworkUri(Uri.parse(it)) } }
                .build()
        )
        .build()

    private fun playAllItem(playlistId: String): MediaItem = MediaItem.Builder()
        .setMediaId(SP_PREFIX + playlistId)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle("▶  Reproducir playlist completa")
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                .build()
        )
        .build()

    private fun trackItem(playlistId: String, t: SpotifySearchItem): MediaItem = MediaItem.Builder()
        .setMediaId(TRACK_PREFIX + playlistId + "|" + t.uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(t.name)
                .setSubtitle(t.subtitle)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .apply { t.imageUrl?.let { setArtworkUri(Uri.parse(it)) } }
                .build()
        )
        .build()

    private fun noticeItem(text: String): MediaItem = MediaItem.Builder()
        .setMediaId("notice")
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(text)
                .setIsBrowsable(false)
                .setIsPlayable(false)
                .build()
        )
        .build()

    /** Tells the phone's Spotify to play a playlist, optionally from one song (the audio comes from the Spotify app). Blocking. */
    private fun playOnSpotify(playlistId: String, trackUri: String? = null) {
        val spotify = SpotifyClient(this)
        if (!spotify.isConnected) return
        val uri = "spotify:playlist:$playlistId"
        var code = spotify.playContext(uri, trackUri)
        if (code != 404) return
        var device = spotify.devices().firstOrNull()
        if (device == null) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                        .setPackage("com.spotify.music")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) { }
            for (i in 0 until 5) {
                try { Thread.sleep(2000) } catch (_: InterruptedException) { }
                device = spotify.devices().firstOrNull()
                if (device != null) break
            }
        }
        if (device != null) {
            spotify.transfer(device)
            try { Thread.sleep(700) } catch (_: InterruptedException) { }
            code = spotify.playContext(uri, trackUri, device)
            if (code == 404) {
                try { Thread.sleep(1500) } catch (_: InterruptedException) { }
                spotify.playContext(uri, trackUri, device)
            }
        }
    }

    private fun resolve(item: MediaItem): MediaItem {
        val station = Stations.byId(item.mediaId) ?: return item
        val urls = StationRepository.candidates(this, station)
        if (urls.isEmpty()) throw IllegalStateException("Sin señal para ${station.name}")
        fallbacks[station.id] = ConcurrentLinkedQueue(urls.drop(1))
        return stationItem(station).buildUpon().setUri(urls.first()).build()
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(rootItem(), rootParams()))

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            when (parentId) {
                ROOT_ID -> {
                    val items = listOf(
                        folder(RADIOS_ID, "Radios de Chile", MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS),
                        folder(SPOTIFY_ID, "Spotify", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    )
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                }
                RADIOS_ID -> {
                    val items = Stations.all.map { stationItem(it) }
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                }
                SPOTIFY_ID -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    executor.execute {
                        val items: List<MediaItem> = try {
                            val spotify = SpotifyClient(this@RadioService)
                            if (!spotify.isConnected) {
                                listOf(noticeItem("Conecta Spotify en la app del teléfono"))
                            } else {
                                val lists = spotify.playlists()
                                if (lists.isEmpty()) listOf(noticeItem("No hay playlists en tu cuenta"))
                                else lists.map { playlistItem(it).also { item -> itemCache[item.mediaId] = item } }
                            }
                        } catch (e: Exception) {
                            listOf(noticeItem("No se pudieron cargar las playlists"))
                        }
                        future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                    }
                    return future
                }
                else -> {
                    if (parentId.startsWith(PL_PREFIX)) {
                        val playlistId = parentId.removePrefix(PL_PREFIX)
                        val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                        executor.execute {
                            val items: List<MediaItem> = try {
                                val tracks = SpotifyClient(this@RadioService).playlistTracks(playlistId)
                                listOf(playAllItem(playlistId)) + tracks.map { t -> trackItem(playlistId, t).also { item -> itemCache[item.mediaId] = item } }
                            } catch (e: Exception) {
                                listOf(noticeItem("No se pudieron cargar las canciones"))
                            }
                            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                        }
                        return future
                    }
                    return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                }
            }
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            if (mediaId == ROOT_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(rootItem(), null))
            }
            if (mediaId == RADIOS_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(folder(RADIOS_ID, "Radios de Chile", MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS), null))
            }
            if (mediaId.startsWith(PL_PREFIX) || mediaId.startsWith(TRACK_PREFIX) || mediaId.startsWith(SP_PREFIX)) {
                return Futures.immediateFuture(LibraryResult.ofItem(noticeItem("Spotify"), null))
            }
            if (mediaId == SPOTIFY_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(folder(SPOTIFY_ID, "Spotify", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS), null))
            }
            val station = Stations.byId(mediaId)
                ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            return Futures.immediateFuture(LibraryResult.ofItem(stationItem(station), null))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val future = SettableFuture.create<MutableList<MediaItem>>()
            val spotifyItem = mediaItems.firstOrNull { it.mediaId.startsWith(SP_PREFIX) || it.mediaId.startsWith(TRACK_PREFIX) }
            if (spotifyItem != null) {
                // The audio plays in the Spotify app; this service only sends the command.
                executor.execute {
                    try {
                        val id = spotifyItem.mediaId
                        if (id.startsWith(TRACK_PREFIX)) {
                            val parts = id.removePrefix(TRACK_PREFIX).split("|", limit = 2)
                            playOnSpotify(parts[0], parts.getOrNull(1))
                        } else {
                            playOnSpotify(id.removePrefix(SP_PREFIX))
                        }
                    } catch (_: Exception) { }
                }
                future.set(mutableListOf(spotifyPlaceholder(spotifyItem.mediaId)))
                return future
            }
            executor.execute {
                try {
                    future.set(mediaItems.map { resolve(it) }.toMutableList())
                } catch (e: Exception) {
                    future.setException(e)
                }
            }
            return future
        }
    }

    private companion object {
        const val ROOT_ID = "root"
        const val RADIOS_ID = "radios"
        const val SPOTIFY_ID = "spotify"
        const val SP_PREFIX = "sp:"
        const val PL_PREFIX = "spl:"
        const val TRACK_PREFIX = "spt:"
    }
}
