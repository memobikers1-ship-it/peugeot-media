package cl.peugeotmedia

import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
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
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val item = player.currentMediaItem ?: return
                val next = fallbacks[item.mediaId]?.poll() ?: return
                player.setMediaItem(item.buildUpon().setUri(next).build())
                player.prepare()
                player.play()
            }
        })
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

    private fun folder(id: String, title: String, type: Int): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(type)
                .build()
        )
        .build()

    private fun rootItem(): MediaItem = folder(ROOT_ID, "On The Road Media", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)

    private fun playlistItem(p: Playlist): MediaItem = MediaItem.Builder()
        .setMediaId(SP_PREFIX + p.id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(p.name)
                .setSubtitle(if (p.owner.isNotEmpty()) p.owner else "Playlist")
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                .apply { p.imageUrl?.let { setArtworkUri(Uri.parse(it)) } }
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

    /** Tells the phone's Spotify to play a playlist (the audio comes from the Spotify app). Blocking. */
    private fun playOnSpotify(playlistId: String) {
        val spotify = SpotifyClient(this)
        if (!spotify.isConnected) return
        val uri = "spotify:playlist:$playlistId"
        var code = spotify.playItem(uri, "playlist")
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
            code = spotify.playItem(uri, "playlist", device)
            if (code == 404) {
                try { Thread.sleep(1500) } catch (_: InterruptedException) { }
                spotify.playItem(uri, "playlist", device)
            }
        }
    }

    private fun resolve(item: MediaItem): MediaItem {
        val station = Stations.byId(item.mediaId) ?: return item
        val urls = StationRepository.candidates(this, station)
        if (urls.isEmpty()) throw IllegalStateException("Sin señal para ${station.name}")
        fallbacks[station.id] = ConcurrentLinkedQueue(urls.drop(1))
        return station.toBrowseItem().buildUpon().setUri(urls.first()).build()
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(rootItem(), params))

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
                    val items = Stations.all.map { it.toBrowseItem() }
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
                                else lists.map { playlistItem(it) }
                            }
                        } catch (e: Exception) {
                            listOf(noticeItem("No se pudieron cargar las playlists"))
                        }
                        future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                    }
                    return future
                }
                else -> return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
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
            if (mediaId == SPOTIFY_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(folder(SPOTIFY_ID, "Spotify", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS), null))
            }
            val station = Stations.byId(mediaId)
                ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            return Futures.immediateFuture(LibraryResult.ofItem(station.toBrowseItem(), null))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val future = SettableFuture.create<MutableList<MediaItem>>()
            val spotifyItem = mediaItems.firstOrNull { it.mediaId.startsWith(SP_PREFIX) }
            if (spotifyItem != null) {
                // The audio plays in the Spotify app; this service only sends the command.
                executor.execute { try { playOnSpotify(spotifyItem.mediaId.removePrefix(SP_PREFIX)) } catch (_: Exception) { } }
                future.setException(IllegalStateException("Reproduciendo en Spotify"))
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
    }
}
