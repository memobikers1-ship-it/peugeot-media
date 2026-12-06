package cl.peugeotmedia

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.json.JSONObject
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
    private lateinit var auryxDj: AuryxDj
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private val fallbacks = ConcurrentHashMap<String, ConcurrentLinkedQueue<String>>()

    override fun onCreate() {
        super.onCreate()
        auryxDj = AuryxDj(this)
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

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) remotePlayer?.onTrackEnded()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // Spotify items are a silent "fake" track: no audio focus (Spotify keeps it), no sound.
                val spotify = isSpotifyId(mediaItem?.mediaId)
                exo.setAudioAttributes(radioAttributes, !spotify)
                exo.repeatMode = if (spotify) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                exo.volume = if (spotify) 0f else 1f
                if (spotify) startPolling()
                val id = mediaItem?.mediaId
                if (id != null && Stations.byId(id) != null) PlayStats.hit(this@RadioService, "radio:$id")
                if (id != null && id.startsWith(RM_TRACK_PREFIX)) {
                    PlayStats.hit(this@RadioService, "rm:" + id.removePrefix(RM_TRACK_PREFIX))
                    val metadata = mediaItem?.mediaMetadata
                    auryxDj.onTrackChanged(id, metadata?.title?.toString().orEmpty(), metadata?.artist?.toString().orEmpty(), exo.playWhenReady,
                        pauseMusic = { remotePlayer?.pause() },
                        resumeMusic = { if (!closed) remotePlayer?.play() })
                }
                if (id != null && (spotify || Stations.byId(id) != null)) {
                    getSharedPreferences("last_play", MODE_PRIVATE).edit().putString("id", id).apply()
                }
            }
        })
        val player = RemotePlayer(exo)
        remotePlayer = player
        executor.execute { try { StationRepository.prefetch(this); Logos.prefetchAll(this) } catch (_: Exception) { } }
        librarySession = MediaLibrarySession.Builder(this, player, LibraryCallback()).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = librarySession

    override fun onDestroy() {
        closed = true
        mainHandler.removeCallbacksAndMessages(null)
        if (::auryxDj.isInitialized) auryxDj.release()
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
        id != null && (id.startsWith(SP_PREFIX) || id.startsWith(TRACK_PREFIX) ||
            id.startsWith(PC_PREFIX) || id.startsWith(PU_PREFIX))

    private val mainHandler = Handler(Looper.getMainLooper())
    private var remotePlayer: RemotePlayer? = null
    private var polling = false
    private var closed = false

    /** While a Spotify item is current, ask Spotify every few seconds what it is really playing. */
    private fun startPolling() {
        if (polling) return
        polling = true
        val tick = object : Runnable {
            override fun run() {
                val remote = remotePlayer
                if (closed || remote == null || !remote.isOnSpotify()) { polling = false; return }
                executor.execute {
                    val state = try { SpotifyClient(this@RadioService).currentPlayback() } catch (_: Exception) { null }
                    mainHandler.post { if (!closed) remotePlayer?.applyState(state) }
                }
                mainHandler.postDelayed(this, 3000)
            }
        }
        mainHandler.postDelayed(tick, 1500)
    }

    /** The silent stand-in the player "plays" while the real music is in the Spotify app. */
    private fun spotifyPlaceholder(id: String): MediaItem {
        val found: MediaMetadata? = if (!id.startsWith(SP_PREFIX)) {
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
        private var spDuration = C.TIME_UNSET
        private var spPosition = 0L
        private var spPositionAt = 0L
        private var spPlaying = false
        private var lastCommandAt = 0L

        fun isOnSpotify(): Boolean = onSpotify()
        private fun onSpotify() = isSpotifyId(exo.currentMediaItem?.mediaId)

        private fun spotifyPosition(): Long {
            val now = if (spPlaying) SystemClock.elapsedRealtime() - spPositionAt else 0L
            val pos = spPosition + now
            return if (spDuration > 0) pos.coerceAtMost(spDuration) else pos
        }

        override fun getDuration(): Long = if (onSpotify() && spDuration > 0) spDuration else super.getDuration()
        override fun getContentDuration(): Long = if (onSpotify() && spDuration > 0) spDuration else super.getContentDuration()
        override fun getCurrentPosition(): Long = if (onSpotify()) spotifyPosition() else super.getCurrentPosition()
        override fun getContentPosition(): Long = if (onSpotify()) spotifyPosition() else super.getContentPosition()
        override fun getBufferedPosition(): Long = if (onSpotify()) spotifyPosition() else super.getBufferedPosition()

        /** Called on the main thread with Spotify's real player state. */
        fun applyState(state: JSONObject?) {
            if (state == null || !onSpotify()) return
            val item = state.optJSONObject("item")
            if (item != null) {
                val trackKey = item.optString("uri").ifBlank { item.optString("id") }
                val trackTitle = item.optString("name")
                val artistArray = item.optJSONArray("artists")
                val trackArtist = if (artistArray == null) "" else
                    (0 until artistArray.length()).mapNotNull { artistArray.optJSONObject(it)?.optString("name") }.joinToString(", ")
                auryxDj.onTrackChanged(trackKey, trackTitle, trackArtist, state.optBoolean("is_playing", false),
                    pauseMusic = { pause() }, resumeMusic = { if (!closed) play() })
                val duration = item.optLong("duration_ms", -1L)
                spDuration = if (duration > 0) duration else C.TIME_UNSET
                val name = item.optString("name")
                val artists = item.optJSONArray("artists")
                val artistNames = if (artists == null) "" else
                    (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
                val images = item.optJSONObject("album")?.optJSONArray("images")
                val image = if (images != null && images.length() > 0) images.optJSONObject(images.length() / 2)?.optString("url") else null
                val current = exo.currentMediaItem
                if (current != null && name.isNotEmpty() && current.mediaMetadata.title?.toString() != name) {
                    val meta = MediaMetadata.Builder()
                        .setTitle(name)
                        .setArtist(artistNames)
                        .setSubtitle(artistNames)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .apply { if (!image.isNullOrEmpty()) setArtworkUri(Uri.parse(image)) }
                        .build()
                    exo.replaceMediaItem(exo.currentMediaItemIndex, current.buildUpon().setMediaMetadata(meta).build())
                }
            }
            spPosition = state.optLong("progress_ms", 0L)
            spPositionAt = SystemClock.elapsedRealtime()
            spPlaying = state.optBoolean("is_playing", false)
            if (SystemClock.elapsedRealtime() - lastCommandAt > 5000) {
                if (!spPlaying && exo.playWhenReady) exo.pause()
                if (spPlaying && !exo.playWhenReady) exo.play()
            }
        }

        /** A new Spotify song or playlist was requested. */
        fun resetSpotify() {
            spDuration = C.TIME_UNSET
            spPosition = 0L
            spPositionAt = SystemClock.elapsedRealtime()
            spPlaying = true
            lastCommandAt = SystemClock.elapsedRealtime()
        }

        private fun spotifyCall(block: (SpotifyClient) -> Unit) {
            executor.execute { try { block(SpotifyClient(this@RadioService)) } catch (_: Exception) { } }
        }

        private fun currentRmId(): String? =
            exo.currentMediaItem?.mediaId?.takeIf { it.startsWith(RM_TRACK_PREFIX) }?.removePrefix(RM_TRACK_PREFIX)

        private fun rmStepAvailable(): Boolean {
            val id = currentRmId() ?: return false
            return rmContext.size > 1 && rmContext.contains(id)
        }

        /** Next or previous RoadMusic song of the folder it was started from. */
        private fun stepRm(delta: Int) {
            val ids = rmContext
            val index = ids.indexOf(currentRmId())
            if (index < 0 || ids.size < 2) return
            val targetId = ids[(index + delta + ids.size) % ids.size]
            executor.execute {
                try {
                    val library = RoadMusicLibrary(this@RadioService)
                    val track = library.track(targetId) ?: return@execute
                    val playable = track.copy(streamUrl = YoutubeSearchSource().resolveAudioUrl(track.id))
                    library.addRecent(playable)
                    val item = playable.toMediaItem()
                    mainHandler.post {
                        exo.setMediaItem(item)
                        exo.prepare()
                        exo.play()
                    }
                } catch (_: Exception) { }
            }
        }

        /** A RoadMusic song finished: go on with the next one automatically. */
        fun onTrackEnded() {
            if (rmStepAvailable()) stepRm(1)
        }

        private fun radioStepAvailable(): Boolean = !onSpotify() && radioContext.size > 1 &&
            radioContext.contains(exo.currentMediaItem?.mediaId)

        /** Skips to the next or previous station of the list the radio was started from. */
        private fun stepRadio(delta: Int) {
            val ids = radioContext
            val index = ids.indexOf(exo.currentMediaItem?.mediaId)
            if (index < 0 || ids.size < 2) return
            val station = Stations.byId(ids[(index + delta + ids.size) % ids.size]) ?: return
            executor.execute {
                try {
                    val item = resolve(station.toBrowseItem())
                    mainHandler.post {
                        exo.setMediaItem(item)
                        exo.prepare()
                        exo.play()
                    }
                } catch (_: Exception) { }
            }
        }

        override fun getAvailableCommands(): Player.Commands {
            val base = super.getAvailableCommands()
            if (radioStepAvailable() || rmStepAvailable()) {
                return base.buildUpon()
                    .addAll(
                        Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                    )
                    .build()
            }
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
            if (onSpotify()) {
                lastCommandAt = SystemClock.elapsedRealtime()
                spPosition = spotifyPosition(); spPositionAt = lastCommandAt; spPlaying = true
                spotifyCall { it.resume() }
            }
            super.play()
        }

        override fun pause() {
            if (onSpotify()) {
                lastCommandAt = SystemClock.elapsedRealtime()
                spPosition = spotifyPosition(); spPositionAt = lastCommandAt; spPlaying = false
                spotifyCall { it.pause() }
            }
            super.pause()
        }

        override fun seekToNext() {
            if (onSpotify()) { lastCommandAt = SystemClock.elapsedRealtime(); spotifyCall { it.next() } } else if (rmStepAvailable()) stepRm(1) else if (radioStepAvailable()) stepRadio(1) else super.seekToNext()
        }

        override fun seekToNextMediaItem() {
            if (onSpotify()) { lastCommandAt = SystemClock.elapsedRealtime(); spotifyCall { it.next() } } else if (rmStepAvailable()) stepRm(1) else if (radioStepAvailable()) stepRadio(1) else super.seekToNextMediaItem()
        }

        override fun seekToPrevious() {
            if (onSpotify()) { lastCommandAt = SystemClock.elapsedRealtime(); spotifyCall { it.previous() } } else if (rmStepAvailable()) stepRm(-1) else if (radioStepAvailable()) stepRadio(-1) else super.seekToPrevious()
        }

        override fun seekToPreviousMediaItem() {
            if (onSpotify()) { lastCommandAt = SystemClock.elapsedRealtime(); spotifyCall { it.previous() } } else if (rmStepAvailable()) stepRm(-1) else if (radioStepAvailable()) stepRadio(-1) else super.seekToPreviousMediaItem()
        }
    }

    private val artCache = ConcurrentHashMap<String, ByteArray>()

    /** Square badge with the station initials, so the grid in Android Auto has a picture per radio. */
    private fun stationArt(station: Station): ByteArray = Logos.cached(this, station) ?: artCache.getOrPut(station.id) {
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
        putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 2)
        putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 2)
    }

    /** Android Auto list hints: render browsable entries as compact rows, not large tiles. */
    private fun listExtras(): Bundle = Bundle().apply {
        putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 1)
        putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 1)
    }

    private fun rootParams(): LibraryParams = LibraryParams.Builder()
        .setExtras(Bundle().apply {
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 4)
            putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 1)
        })
        .build()

    private fun folder(id: String, title: String, type: Int, extras: Bundle? = if (id == ROOT_ID) null else gridExtras()): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(type)
                .setExtras(extras)
                .apply { folderArt(id)?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
                .build()
        )
        .build()

    /** Tab icons (white glyph) for the root tabs, coloured covers for the folders inside them. */
    private fun folderArt(id: String): ByteArray? = when (id) {
        ROOT_ID -> null
        FAVS_ID -> CarArt.png(CarArt.STAR, false, 0)
        ALL_RADIOS_ID, RADIOS_ID -> CarArt.png(CarArt.RADIO, false, 0)
        RM_ID -> CarArt.png(CarArt.NOTE, false, 0)
        SPOTIFY_ID -> CarArt.png(CarArt.SPOTIFY, false, 0)
        RECENT_ID, SONGS_ID, RM_RECENTS_ID -> CarArt.png(CarArt.CLOCK, true, 0xFF2E6BE6.toInt())
        RM_PLAYLISTS_ID -> CarArt.png(CarArt.LIST, true, 0xFF8066FF.toInt())
        RM_FAVS_ID -> CarArt.png(CarArt.HEART, true, 0xFFE0405A.toInt())
        else -> CarArt.png(CarArt.LIST, true, 0xFF8066FF.toInt())
    }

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
                    putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 2)
                    putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 2)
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

    /** Tells the phone's Spotify to play a playlist/album, a song of it, or a single song. Blocking. */
    private fun spLog(msg: String) {
        getSharedPreferences("sp_debug", MODE_PRIVATE).edit()
            .putString("last", java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date()) + " " + msg).apply()
    }

    /** Pokes Spotify with a "play" media key so Android lets it wake up even with the phone locked. */
    private fun nudgeSpotify() {
        try {
            for (action in intArrayOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) {
                sendBroadcast(
                    Intent(Intent.ACTION_MEDIA_BUTTON).setPackage("com.spotify.music")
                        .putExtra(Intent.EXTRA_KEY_EVENT, android.view.KeyEvent(action, android.view.KeyEvent.KEYCODE_MEDIA_PLAY))
                )
            }
        } catch (_: Exception) { }
    }

    /** Tells the phone's Spotify to play a playlist/album, a song of it, or a single song. Blocking. */
    private fun playOnSpotify(contextUri: String, offsetTrack: String? = null, trackOnly: Boolean = false) {
        val spotify = SpotifyClient(this)
        if (!spotify.isConnected) { spLog("Spotify no conectado"); return }
        fun send(device: String?): Int =
            if (trackOnly) spotify.playItem(contextUri, "track", device)
            else spotify.playContext(contextUri, offsetTrack, device)
        var code = send(null)
        if (code != 404) { spLog("play directo: $code"); return }
        var device = spotify.devices().firstOrNull()
        if (device == null) {
            nudgeSpotify()
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(contextUri))
                        .setPackage("com.spotify.music")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) { spLog("no pude abrir Spotify: " + e.javaClass.simpleName) }
            for (i in 0 until 15) {
                try { Thread.sleep(1000) } catch (_: InterruptedException) { }
                device = spotify.devices().firstOrNull()
                if (device != null) break
            }
        }
        if (device == null) { spLog("sin dispositivo Spotify (404) tras esperar"); return }
        // Playing with a device id wakes it up directly; transfer only if Spotify refuses.
        code = send(device)
        if (code == 404) {
            spotify.transfer(device)
            try { Thread.sleep(700) } catch (_: InterruptedException) { }
            code = send(device)
            if (code == 404) {
                try { Thread.sleep(1500) } catch (_: InterruptedException) { }
                code = send(device)
            }
        }
        spLog("play con dispositivo: $code")
    }

    private fun mediaItemFor(prefix: String, item: SpotifySearchItem): MediaItem = MediaItem.Builder()
        .setMediaId(prefix + item.uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(item.name)
                .setSubtitle(item.subtitle)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(
                    when (item.type) {
                        "album" -> MediaMetadata.MEDIA_TYPE_ALBUM
                        "playlist" -> MediaMetadata.MEDIA_TYPE_PLAYLIST
                        else -> MediaMetadata.MEDIA_TYPE_MUSIC
                    }
                )
                .apply { item.imageUrl?.let { setArtworkUri(Uri.parse(it)) } }
                .build()
        )
        .build()

    /** Station list that next/previous walks: favourites when the station is one of them, else all. */
    private fun contextFor(stationId: String): List<String> {
        val favorites = Favorites.all(this)
        val favList = Stations.all.filter { it.id in favorites }.map { it.id }
        return if (stationId in favList && favList.size > 1) favList else Stations.all.map { it.id }
    }

    @Volatile private var radioContext: List<String> = emptyList()
    /** RoadMusic songs of the folder last browsed, and of the queue now playing (ids without the prefix). */
    @Volatile private var rmBrowse: List<String> = emptyList()
    @Volatile private var rmContext: List<String> = emptyList()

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
                        folder(ALL_RADIOS_ID, "Radios", MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS, listExtras()),
                        folder(RM_ID, "RoadMusic", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                        folder(SPOTIFY_ID, "Spotify", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    )
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                }
                RADIOS_ID -> {
                    // Show saved stations directly as playable rows (no folder tile),
                    // and keep the complete station catalogue inside one Radios folder.
                    val favoriteIds = Favorites.all(this@RadioService)
                    val favoriteRows = Stations.all.filter { it.id in favoriteIds }.map { station ->
                        val item = stationItem(station)
                        item.buildUpon().setMediaMetadata(
                            item.mediaMetadata.buildUpon()
                                .setTitle("★ " + (item.mediaMetadata.title ?: station.name))
                                .build()
                        ).build()
                    }
                    val items = favoriteRows + folder(
                        ALL_RADIOS_ID,
                        "Radios",
                        MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS,
                        listExtras()
                    )
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                }
                ALL_RADIOS_ID -> {
                    // Favourites first (next/previous stay inside them), then the rest of the stations.
                    val favoriteIds = Favorites.all(this@RadioService)
                    val favoriteRows = Stations.all.filter { it.id in favoriteIds }.map { station ->
                        val item = stationItem(station)
                        item.buildUpon()
                            .setMediaId(FAV_PREFIX + station.id)
                            .setMediaMetadata(item.mediaMetadata.buildUpon().setTitle("★ " + station.name).build())
                            .build()
                    }
                    val otherRows = Stations.all.filter { it.id !in favoriteIds }.map { stationItem(it) }
                    val items = favoriteRows + otherRows
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                }
                RM_ID, RM_RECENTS_ID, RM_FAVS_ID -> {
                    val library = RoadMusicLibrary(this@RadioService)
                    val tracks = if (parentId == RM_FAVS_ID) library.favorites() else library.recents()
                    rmBrowse = tracks.map { it.id }
                    val items = tracks.map { track ->
                        library.rememberTrack(track)
                        track.toMediaItem()
                    }.ifEmpty { listOf(noticeItem(if (parentId != RM_FAVS_ID) "Todavía no hay canciones recientes" else "Guarda canciones con ♥ en RoadMusic")) }
                    val withPlaylists = if (parentId == RM_ID)
                        listOf(folder(RM_PLAYLISTS_ID, "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)) + items
                    else items
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(withPlaylists), params))
                }
                RM_PLAYLISTS_ID -> {
                    val library = RoadMusicLibrary(this@RadioService)
                    val items = library.playlistNames().map { name ->
                        folder(RM_PL_PREFIX + playlistKey(name), name, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    }.ifEmpty { listOf(noticeItem("Crea playlists en RoadMusic desde el teléfono")) }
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
                                // Recent music goes first, straight in this tab; the playlists follow.
                                val recents: List<MediaItem> = try {
                                    spotify.recentlyPlayedMedia().map { mediaItemFor(PC_PREFIX, it) }
                                } catch (_: Exception) { emptyList() }
                                recents.forEach { itemCache[it.mediaId] = it }
                                val lists = try { spotify.playlists() } catch (_: Exception) { emptyList() }
                                val all = recents + lists.map { playlistItem(it).also { item -> itemCache[item.mediaId] = item } }
                                if (all.isEmpty()) listOf(noticeItem("No hay música ni playlists en tu cuenta")) else all
                            }
                        } catch (e: Exception) {
                            listOf(noticeItem("No se pudieron cargar las playlists"))
                        }
                        future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                    }
                    return future
                }
                FAVS_ID -> {
                    val favorites = Favorites.all(this@RadioService)
                    val items = Stations.all.filter { it.id in favorites }.map {
                        val item = stationItem(it)
                        item.buildUpon().setMediaId(FAV_PREFIX + it.id).build()
                    }
                        .ifEmpty { listOf(noticeItem("Marca radios con ★ en la app del teléfono")) }
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                }
                RECENT_ID, SONGS_ID -> {
                    val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                    executor.execute {
                        val items: List<MediaItem> = try {
                            val spotify = SpotifyClient(this@RadioService)
                            val list = if (parentId == RECENT_ID) spotify.recentlyPlayedMedia().map { mediaItemFor(PC_PREFIX, it) }
                                       else spotify.recentlyPlayed().map { mediaItemFor(PU_PREFIX, it) }
                            list.forEach { itemCache[it.mediaId] = it }
                            if (list.isEmpty()) listOf(noticeItem("Todavía no hay nada reciente")) else list
                        } catch (e: Exception) {
                            listOf(noticeItem("No se pudo cargar lo reciente"))
                        }
                        future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                    }
                    return future
                }
                else -> {
                    if (parentId.startsWith(RM_PL_PREFIX)) {
                        val library = RoadMusicLibrary(this@RadioService)
                        val name = playlistName(parentId.removePrefix(RM_PL_PREFIX))
                            ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                        val playlistTracks = library.playlistTracks(name)
                        rmBrowse = playlistTracks.map { it.id }
                        val items = playlistTracks.map { track ->
                            library.rememberTrack(track)
                            track.toMediaItem()
                        }.ifEmpty { listOf(noticeItem("Esta playlist está vacía")) }
                        return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                    }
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

        /** Android Auto asked to "just play": continue with what was playing last, radio or Spotify. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            val id = getSharedPreferences("last_play", MODE_PRIVATE).getString("id", null)
            if (id == null) {
                future.setException(UnsupportedOperationException("Nada que reanudar"))
                return future
            }
            if (isSpotifyId(id)) {
                mainHandler.post { remotePlayer?.resetSpotify() }
                future.set(MediaSession.MediaItemsWithStartPosition(listOf(spotifyPlaceholder(id)), 0, 0L))
                return future
            }
            val station = Stations.byId(id)
            if (station == null) {
                future.setException(UnsupportedOperationException("Radio desconocida"))
                return future
            }
            executor.execute {
                try {
                    radioContext = contextFor(station.id)
                    future.set(MediaSession.MediaItemsWithStartPosition(listOf(resolve(station.toBrowseItem())), 0, 0L))
                } catch (e: Exception) {
                    future.setException(e)
                }
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            if (mediaId == ROOT_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(rootItem(), null))
            }
            if (mediaId == FAVS_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(folder(FAVS_ID, "Radios favoritas", MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS, listExtras()), null))
            }
            if (mediaId == RADIOS_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(folder(RADIOS_ID, "Radios de Chile", MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS), null))
            }
            if (mediaId == ALL_RADIOS_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(folder(ALL_RADIOS_ID, "Radios", MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS, listExtras()), null))
            }
            if (mediaId == RECENT_ID || mediaId == SONGS_ID || mediaId.startsWith(PL_PREFIX) || isSpotifyId(mediaId)) {
                return Futures.immediateFuture(LibraryResult.ofItem(noticeItem("Spotify"), null))
            }
            if (mediaId == RM_ID) {
                return Futures.immediateFuture(LibraryResult.ofItem(folder(RM_ID, "RoadMusic", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS), null))
            }
            if (mediaId == RM_RECENTS_ID || mediaId == RM_FAVS_ID || mediaId == RM_PLAYLISTS_ID ||
                mediaId.startsWith(RM_PL_PREFIX) || mediaId.startsWith(RM_TRACK_PREFIX)) {
                val library = RoadMusicLibrary(this@RadioService)
                val item = when {
                    mediaId == RM_RECENTS_ID -> folder(RM_RECENTS_ID, "Reproducidas recientemente", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    mediaId == RM_FAVS_ID -> folder(RM_FAVS_ID, "♥ Favoritos", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    mediaId == RM_PLAYLISTS_ID -> folder(RM_PLAYLISTS_ID, "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    mediaId.startsWith(RM_PL_PREFIX) -> {
                        val name = playlistName(mediaId.removePrefix(RM_PL_PREFIX))
                            ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                        folder(mediaId, name, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    }
                    else -> {
                        val id = mediaId.removePrefix(RM_TRACK_PREFIX)
                        val track = library.track(id)
                            ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                        track.toMediaItem()
                    }
                }
                return Futures.immediateFuture(LibraryResult.ofItem(item, null))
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
            // Voice: "pon Radio Carolina" arrives as an item with no id and a search text.
            val voiceItem = mediaItems.firstOrNull { it.mediaId.isEmpty() && it.requestMetadata.searchQuery != null }
            if (voiceItem != null) {
                val query = voiceItem.requestMetadata.searchQuery.orEmpty()
                executor.execute {
                    try {
                        var found: Station? = matchStation(query)
                        if (found == null && query.isBlank()) {
                            val last = getSharedPreferences("last_play", MODE_PRIVATE).getString("id", null)
                            if (last != null) found = Stations.byId(last)
                        }
                        val station = found ?: throw IllegalArgumentException("No encontré una radio llamada \"$query\".")
                        radioContext = contextFor(station.id)
                        future.set(mutableListOf(resolve(station.toBrowseItem())))
                    } catch (e: Exception) {
                        future.setException(e)
                    }
                }
                return future
            }
            val spotifyItem = mediaItems.firstOrNull { isSpotifyId(it.mediaId) }
            if (spotifyItem != null) {
                // The audio plays in the Spotify app; this service only sends the command.
                executor.execute {
                    try {
                        val id = spotifyItem.mediaId
                        when {
                            id.startsWith(TRACK_PREFIX) -> {
                                val parts = id.removePrefix(TRACK_PREFIX).split("|", limit = 2)
                                playOnSpotify("spotify:playlist:" + parts[0], parts.getOrNull(1))
                            }
                            id.startsWith(PC_PREFIX) -> playOnSpotify(id.removePrefix(PC_PREFIX))
                            id.startsWith(PU_PREFIX) -> playOnSpotify(id.removePrefix(PU_PREFIX), trackOnly = true)
                            else -> playOnSpotify("spotify:playlist:" + id.removePrefix(SP_PREFIX))
                        }
                    } catch (_: Exception) { }
                }
                mainHandler.post { remotePlayer?.resetSpotify() }
                future.set(mutableListOf(spotifyPlaceholder(spotifyItem.mediaId)))
                return future
            }
            val roadMusicItems = mediaItems.filter { it.mediaId.startsWith(RM_TRACK_PREFIX) }
            if (roadMusicItems.isNotEmpty()) {
                if (roadMusicItems.size != mediaItems.size) {
                    future.setException(IllegalArgumentException("No se pueden mezclar fuentes en RoadMusic."))
                    return future
                }
                val tappedId = mediaItems.first().mediaId.removePrefix(RM_TRACK_PREFIX)
                rmContext = if (rmBrowse.contains(tappedId)) rmBrowse else listOf(tappedId)
                executor.execute {
                    try {
                        val library = RoadMusicLibrary(this@RadioService)
                        val resolved = mediaItems.map { item ->
                            val id = item.mediaId.removePrefix(RM_TRACK_PREFIX)
                            val track = library.track(id)
                                ?: throw IllegalArgumentException("No se encontró esta canción en la biblioteca.")
                            val audioUrl = YoutubeSearchSource().resolveAudioUrl(track.id)
                            val playable = track.copy(streamUrl = audioUrl)
                            library.addRecent(playable)
                            playable.toMediaItem()
                        }
                        future.set(resolved.toMutableList())
                    } catch (e: Exception) {
                        future.setException(e)
                    }
                }
                return future
            }
            executor.execute {
                try {
                    val first = mediaItems.firstOrNull()?.mediaId.orEmpty()
                    radioContext = if (first.startsWith(FAV_PREFIX)) {
                        val favorites = Favorites.all(this@RadioService)
                        Stations.all.filter { it.id in favorites }.map { it.id }
                    } else Stations.all.map { it.id }
                    future.set(mediaItems.map { item ->
                        val id = item.mediaId
                        resolve(if (id.startsWith(FAV_PREFIX)) item.buildUpon().setMediaId(id.removePrefix(FAV_PREFIX)).build() else item)
                    }.toMutableList())
                } catch (e: Exception) {
                    future.setException(e)
                }
            }
            return future
        }
    }

    private fun plain(text: String): String =
        java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")

    /** Finds the radio the person asked for: "radio carolina", "pon la carolina", "sintoniza bio bio"... */
    private fun matchStation(spoken: String): Station? {
        val noise = setOf("radio", "la", "el", "pon", "poner", "ponme", "sintoniza", "sintonizar", "escuchar", "reproduce", "reproducir", "en", "on", "the", "road", "media", "fm", "de", "quiero", "abre")
        val words = plain(spoken).split(" ").filter { it.isNotBlank() && it !in noise }
        if (words.isEmpty()) return null
        val query = words.joinToString(" ")
        var best: Station? = null
        var bestScore = 0
        for (station in Stations.all) {
            val names = (listOf(station.name) + station.queries).map { n ->
                plain(n).split(" ").filter { it.isNotBlank() && it != "radio" && it != "fm" }.joinToString(" ")
            }.filter { it.isNotEmpty() }
            for (name in names) {
                val score = when {
                    name == query -> 100 + name.length
                    name.contains(query) || query.contains(name) -> 50 + minOf(name.length, query.length)
                    else -> {
                        val shared = words.count { w -> name.split(" ").contains(w) }
                        if (shared > 0) shared * 10 else 0
                    }
                }
                if (score > bestScore) { bestScore = score; best = station }
            }
        }
        return best
    }

    private fun playlistKey(name: String): String =
        android.util.Base64.encodeToString(name.toByteArray(Charsets.UTF_8), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)

    private fun playlistName(key: String): String? = try {
        String(android.util.Base64.decode(key, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING), Charsets.UTF_8)
    } catch (_: Exception) { null }

    private companion object {
        const val ROOT_ID = "root"
        const val RADIOS_ID = "radios"
        const val FAVS_ID = "favs"
        const val ALL_RADIOS_ID = "radios:all"
        const val FAV_PREFIX = "fav:"
        const val RM_ID = "roadmusic"
        const val RM_RECENTS_ID = "roadmusic:recents"
        const val RM_FAVS_ID = "roadmusic:favorites"
        const val RM_PLAYLISTS_ID = "roadmusic:playlists"
        const val RM_PL_PREFIX = "roadmusic:playlist:"
        const val RM_TRACK_PREFIX = "roadmusic:track:"
        const val SPOTIFY_ID = "spotify"
        const val RECENT_ID = "sprecent"
        const val SONGS_ID = "spsongs"
        const val PC_PREFIX = "spc:"
        const val PU_PREFIX = "spu:"
        const val SP_PREFIX = "sp:"
        const val PL_PREFIX = "spl:"
        const val TRACK_PREFIX = "spt:"
    }
}
