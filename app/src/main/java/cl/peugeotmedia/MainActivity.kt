package cl.peugeotmedia

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Switch
import android.widget.Toast
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executor

class MainActivity : Activity() {
    private val cBg = Color.parseColor("#0B0D10")
    private val cSurface = Color.parseColor("#14171C")
    private val cSurface2 = Color.parseColor("#1B1F26")
    private val cLine = Color.parseColor("#262B33")
    private val cText = Color.parseColor("#F2F3F5")
    private val cMuted = Color.parseColor("#9AA1AD")
    private val cAccent = Color.parseColor("#FFB020")
    private val cOnAccent = Color.parseColor("#1A1305")
    private val cGreen = Color.parseColor("#1DB954")
    private val badgeColors = intArrayOf(
        Color.parseColor("#1F5A99"), Color.parseColor("#8A2B2B"), Color.parseColor("#23694A"),
        Color.parseColor("#55389A"), Color.parseColor("#8A5A12"), Color.parseColor("#1E6466"),
        Color.parseColor("#9A3E6B"), Color.parseColor("#3D4A8A")
    )

    private lateinit var spotify: SpotifyClient
    private var spotifyAppRemote: SpotifyAppRemote? = null
    private var pendingRemoteUri: String? = null
    private var remoteConnecting = false
    @Volatile private var remotePlayedAt = 0L
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    private lateinit var body: FrameLayout
    private lateinit var tabViews: List<TextView>
    private lateinit var miniBar: LinearLayout
    private lateinit var miniBadge: TextView
    private lateinit var miniLogo: ImageView
    private lateinit var miniTitle: TextView
    private lateinit var miniSub: TextView
    private lateinit var miniButton: PlayPauseView

    private var tab = 1
    private var source = ""
    private var currentRadioId = ""
    private var currentRadioName = ""
    private var roadMusicCurrentTrack: RoadMusicTrack? = null
    private var spotifyTitle = ""
    private var spotifyPlaying = false
    private var spotifyArtist = ""
    private var spotifyImageUrl: String? = null
    private var spotifyTrackUri = ""
    private var spotifyArtistId = ""
    private var spotifyArtistMain = ""
    private var spotifyAlbumId = ""
    private var spotifyAlbumName = ""
    private var spotifyTrackSaved = false
    private var npHeart: GlyphView? = null
    private var spotifyProgress = 0
    private var spotifyDuration = 0
    private var spotifyShuffle = false
    private var spotifyRepeat = "off"
    private val playerHandler = Handler(Looper.getMainLooper())
    private val npHandler = Handler(Looper.getMainLooper())
    private var headerView: View? = null
    private var tabsView: View? = null
    private var npOpen = false
    private var rpOpen = false
    private var rmPlayerOpen = false
    private var rmPlayerCover: ImageView? = null
    private var rmPlayerTitle: TextView? = null
    private var rmPlayerArtist: TextView? = null
    private var rmPlayerHeart: GlyphView? = null
    private var rmPlayerSeek: SeekBar? = null
    private var rmPlayerElapsed: TextView? = null
    private var rmPlayerTotal: TextView? = null
    private var rmPlayerPlay: PlayPauseView? = null
    private var rmPlayerShuffle: GlyphView? = null
    private var rmPlayerRepeat: GlyphView? = null
    private var rmPlayerSeeking = false
    private var rmPlayerShuffleEnabled = false
    private var rmPlayerRepeatOne = false
    private val rmPlayerHandler = Handler(Looper.getMainLooper())
    private var rmQueue: List<RoadMusicTrack> = emptyList()
    private var rmQueueIndex = -1
    private var radioFromFavs = false
    private var showFavsOnly = false
    private var radioTabChosen = false
    private var rpPlay: PlayPauseView? = null
    private var rpFav: TextView? = null
    private var npSeeking = false
    private var npCover: ImageView? = null
    private var npTitle: TextView? = null
    private var npArtist: TextView? = null
    private var npContext: TextView? = null
    private var npContextName: TextView? = null
    private var npSeek: SeekBar? = null
    private var npElapsed: TextView? = null
    private var npTotal: TextView? = null
    private var npPlay: PlayPauseView? = null
    private var npShuffle: GlyphView? = null
    private var npRepeat: GlyphView? = null
    private var npRoot: LinearLayout? = null
    private var npColorUrl: String? = null
    private var spotifyProgressAt = 0L
    private var spotifyContextType = ""
    private var spotifyContextUri = ""
    private val SPOTIFY_DJ_ID = "37i9dQZF1EYkqdzj48dyYq"
    private var detailPlayBtn: PlayPauseView? = null
    private var detailShuffleBtn: GlyphView? = null
    private var detailUri = ""
    private var spotifyContextName = ""
    private var playerPolling = false
    private var query = ""
    private var stationList: LinearLayout? = null

    private var playlists: List<Playlist>? = null
    private var playlistsError: String? = null
    private var playlistsLoading = false
    private var spotifySearchResults: List<SpotifySearchItem>? = null
    private var spotifySearchError: String? = null
    private var recentTracks: List<SpotifySearchItem>? = null
    private var recentMedia: List<SpotifySearchItem>? = null
    private var recentMediaError: String? = null
    private var recentMediaLoading = false
    private var recentError: String? = null
    private var spotifySearchQuery = ""
    private var spotifySearchFilter = "track"
    private var spotifySearchLoading = false
    private var spotifyDetail: SpotifySearchItem? = null
    private var moodTitle: String? = null
    private var moodColor: Int = 0
    private var moodPlaylists: List<SpotifySearchItem>? = null
    private var moodTracks: List<SpotifySearchItem>? = null
    private var moodError: String? = null
    private var spotifyDetailLoading = false
    private var spotifyDetailError: String? = null
    private var spotifyDetailTracks: List<SpotifySearchItem> = emptyList()
    private var spotifyDetailAlbums: List<SpotifySearchItem> = emptyList()
    private var spotifyArtistBio = ""
    private var spotifyArtistTop: List<SpotifySearchItem> = emptyList()
    private val spotifyDetailStack = ArrayList<SpotifySearchItem>()   // para volver del álbum al artista
    private var spotifyArtistLatest: List<Pair<SpotifySearchItem, String>> = emptyList()
    private var recentLoading = false
    private val images = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val imagePool = java.util.concurrent.Executors.newFixedThreadPool(4)

    private var updateRow: TextView? = null
    private var downloadedId: Long = -1L
    private var inForeground = false
    private var currentVersion = "0.0.0"
    private val updateJsonUrl = "https://api.github.com/repos/memobikers1-ship-it/peugeot-media/releases/latest"
    private val apkUrl = "https://github.com/memobikers1-ship-it/peugeot-media/releases/latest/download/app-release.apk"
    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) == downloadedId) {
                val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                val q = DownloadManager.Query().setFilterById(downloadedId)
                manager.query(q).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val column = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val result = if (column >= 0) cursor.getInt(column) else -1
                        if (result == DownloadManager.STATUS_SUCCESSFUL) {
                            getSharedPreferences("updater", MODE_PRIVATE).edit().putBoolean("ready", true).apply()
                            if (inForeground) runOnUiThread { promptInstall() }
                        } else runOnUiThread { toast("La descarga falló. Intenta nuevamente.") }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
    }

    override fun onStop() {
        spotifyAppRemote?.let { SpotifyAppRemote.disconnect(it) }
        spotifyAppRemote = null
        remoteConnecting = false
        super.onStop()
    }

    private fun playOnRemote(appRemote: SpotifyAppRemote, uri: String) {
        appRemote.playerApi.play(uri)
            .setResultCallback { remotePlayedAt = android.os.SystemClock.elapsedRealtime(); runOnUiThread { spotifyPlaying = true; updateMini(); startSpotifyPolling() } }
            .setErrorCallback { runOnUiThread { spotifyPlaying = false; updateMini() } }
    }

    private fun remotePlayedRecently() = remotePlayedAt != 0L && android.os.SystemClock.elapsedRealtime() - remotePlayedAt < 20000

    private fun connectSpotifyRemote() {
        if (!::spotify.isInitialized || spotify.clientId.isBlank() || spotifyAppRemote != null || remoteConnecting) return
        remoteConnecting = true
        val params = ConnectionParams.Builder(spotify.clientId)
            .setRedirectUri(SpotifyClient.REDIRECT)
            .showAuthView(true)
            .build()
        SpotifyAppRemote.connect(this, params, object : Connector.ConnectionListener {
            override fun onConnected(appRemote: SpotifyAppRemote) {
                spotifyAppRemote = appRemote
                remoteConnecting = false
                val uri = pendingRemoteUri
                pendingRemoteUri = null
                if (uri != null) playOnRemote(appRemote, uri)
            }
            override fun onFailure(throwable: Throwable) {
                remoteConnecting = false
                // App Remote is optional: playback works through the Web API when it is unavailable.
            }
        })
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        spotify = SpotifyClient(this)
        currentVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "0.0.0"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cBg)
        }
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(
                insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom
            )
            insets
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(6))
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo_header)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "On The Road Media"
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(56), dp(56)))
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        titles.addView(label("On The Road", 20f, cText, true))
        titles.addView(label("MEDIA", 11f, cAccent, true).apply { letterSpacing = 0.25f })
        header.addView(titles)
        root.addView(header)
        headerView = header

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val names = listOf("Inicio", "Radios", "Spotify", "RoadMusic", "Ajustes")
        tabViews = names.mapIndexed { index, name ->
            label(name, 12f, cMuted, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener { selectTab(index) }
            }
        }
        tabViews.forEach { tabs.addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(4), 0, dp(4), 0) }) }
        tabViews[0].visibility = View.GONE   // pestaña "Inicio" oculta
        root.addView(tabs)
        tabsView = tabs

        body = FrameLayout(this)
        root.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        miniBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(cSurface2, 20, cLine)
            visibility = View.GONE
        }
        miniBadge = label("", 14f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        miniLogo = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }
            visibility = View.GONE
        }
        val miniBadgeBox = FrameLayout(this)
        miniBadgeBox.addView(miniBadge, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        miniBadgeBox.addView(miniLogo, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        miniBar.addView(miniBadgeBox, LinearLayout.LayoutParams(dp(44), dp(44)))
        val miniText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        miniTitle = label("", 15f, cText, true).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
        miniSub = label("", 12f, cMuted)
        miniText.addView(miniTitle)
        miniText.addView(miniSub)
        miniBar.addView(miniText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        miniBar.setOnClickListener { if (source == "spotify") openSpotifyPlayer() else if (source == "radio") openRadioPlayer() else if (source == "roadmusic") openRoadMusicPlayer() }
        miniButton = PlayPauseView(this)
        miniButton.setOnClickListener { togglePlay() }
        miniBar.addView(miniButton, LinearLayout.LayoutParams(dp(44), dp(44)))
        root.addView(miniBar, lp(l = 12, t = 4, r = 12, b = 12))

        setContentView(root)

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED)
        else registerReceiver(downloadReceiver, filter)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)

        connectController()
        Thread {
            try {
                // Primero los logos que salen del sitio web de cada radio (no dependen del directorio).
                Logos.prefetchAll(applicationContext)
                runOnUiThread { refreshRadioList(); if (source.isNotEmpty()) updateMini() }
                StationRepository.prefetch(applicationContext)
                Logos.prefetchAll(applicationContext)
                runOnUiThread { refreshRadioList(); if (source.isNotEmpty()) updateMini() }
            } catch (_: Exception) { }
        }.start()
        selectTab(1)
        handleIntent(intent)
        checkForUpdate(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        playerHandler.removeCallbacksAndMessages(null)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        try { unregisterReceiver(downloadReceiver) } catch (_: Exception) { }
        super.onDestroy()
    }

    // ---------- Player (shared with Android Auto through RadioService) ----------

    private fun connectController() {
        val token = SessionToken(this, ComponentName(this, RadioService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        updateMini()
                        refreshRadioList()
                        if (rmPlayerOpen) rmPlayerUpdate()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        updateMini()
                        if (rmPlayerOpen) rmPlayerUpdate()
                    }

                    override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                        updateMini()
                        if (rmPlayerOpen) rmPlayerUpdate()
                    }
                })
            } catch (_: Exception) {
            }
        }, Executor { command -> runOnUiThread(command) })
    }

    private fun playStation(s: Station, fromFavs: Boolean = false) {
        radioFromFavs = fromFavs
        val c = controller
        if (c == null) {
            toast("Conectando el reproductor. Intenta de nuevo en un momento.")
            return
        }
        pauseSpotifyQuietly()
        source = "radio"
        currentRadioId = s.id
        currentRadioName = s.name
        c.setMediaItem(if (fromFavs) s.toBrowseItem().buildUpon().setMediaId("fav:" + s.id).build() else s.toBrowseItem())
        c.prepare()
        c.play()
        updateMini()
        refreshRadioList()
    }

    /** Starts a RoadMusic item through the shared Media3 session, independently of Spotify. */
    private fun playRoadMusicTrack(track: RoadMusicTrack) {
        val c = controller
        if (c == null) {
            toast("Conectando el reproductor. Intenta de nuevo en un momento.")
            return
        }
        try {
            pauseSpotifyQuietly()
            roadMusicCurrentTrack = track
            source = "roadmusic"
            c.setMediaItem(track.toMediaItem())
            c.prepare()
            c.play()
            updateMini()
        } catch (e: Exception) {
            toast(e.message ?: "No se pudo iniciar esta canción.")
        }
    }

    private fun togglePlay() {
        if (source == "radio") {
            val c = controller ?: return
            if (c.isPlaying) c.pause() else {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
            }
        } else if (source == "roadmusic") {
            val c = controller ?: return
            if (c.isPlaying) c.pause() else {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
            }
        } else if (source == "spotify") {
            Thread {
                try {
                    val state = spotify.currentPlayback()
                    if (state == null || !state.has("device") || state.isNull("device")) {
                        // Spotify is asleep: wake it quietly and resume instead of just complaining.
                        var device = spotify.devices().firstOrNull()
                        if (device == null) {
                            runOnUiThread { wakeSpotifyQuietly(spotifyTrackUri.ifBlank { null }) }
                            for (i in 0 until 5) {
                                if (remotePlayedRecently()) break
                                try { Thread.sleep(1500) } catch (_: InterruptedException) { }
                                device = spotify.devices().firstOrNull()
                                if (device != null) break
                            }
                        }
                        var code = 404
                        if (remotePlayedRecently()) code = 200
                        else if (device != null) {
                            spotify.transfer(device)
                            try { Thread.sleep(700) } catch (_: InterruptedException) { }
                            code = spotify.resume()
                            if (code !in 200..299 && spotifyTrackUri.isNotBlank()) code = spotify.playItem(spotifyTrackUri, "track", device)
                        }
                        runOnUiThread {
                            if (code in 200..299) {
                                spotifyPlaying = true
                                updateMini()
                                startSpotifyPolling()
                            } else {
                                spotifyPlaying = false
                                updateMini()
                                showSpotifyProblem("No pude despertar Spotify desde aquí. Toca una canción o playlist para activarlo; si sigue igual, abre Spotify un segundo y vuelve.")
                            }
                        }
                        return@Thread
                    }
                    val want = !state.optBoolean("is_playing", false)
                    val code = if (want) spotify.resume() else spotify.pause()
                    runOnUiThread {
                        if (code in 200..299) {
                            spotifyProgress = currentSpotifyProgress()
                            spotifyProgressAt = android.os.SystemClock.elapsedRealtime()
                            spotifyPlaying = want
                            updateMini()
                            npUpdate()
                        } else {
                            spotifyPlaying = state.optBoolean("is_playing", false)
                            updateMini()
                            toast(when (code) {
                                401 -> "Tu sesión de Spotify venció. Vuelve a conectar la cuenta."
                                403 -> "Spotify no autorizó el control. Comprueba tu cuenta Premium."
                                404 -> "Spotify no tiene un dispositivo activo. Abre Spotify y selecciona Este teléfono."
                                else -> "Spotify no pudo ejecutar el control (código $code)."
                            })
                        }
                    }
                } catch (_: Exception) {
                    runOnUiThread { toast("No se pudo consultar Spotify. Comprueba tu conexión e inténtalo de nuevo.") }
                }
            }.start()
        }
    }

    private fun pauseSpotifyQuietly() {
        if (spotifyPlaying) {
            spotifyPlaying = false
            Thread { spotify.pause() }.start()
        }
    }

    private fun updateMini() {
        updateDetailControls()
        updateRmDetailControls()
        miniBar.visibility = if (source.isEmpty() || npOpen || rpOpen || rmPlayerOpen) View.GONE else View.VISIBLE
        if (source == "radio") {
            val c = controller
            val buffering = c != null && c.playWhenReady && c.playbackState == Player.STATE_BUFFERING
            val playing = c != null && c.isPlaying
            miniTitle.text = currentRadioName
            miniSub.text = when {
                c?.playerError != null -> "Sin señal"
                buffering -> "Conectando…"
                playing -> "En vivo"
                else -> "En pausa"
            }
            miniBadge.text = Stations.byId(currentRadioId)?.initials ?: ""
            miniBadge.background = rounded(badgeColor(currentRadioId), 12)
            val radioStation = Stations.byId(currentRadioId)
            if (radioStation != null) loadLogo(radioStation, miniLogo) else miniLogo.visibility = View.GONE
            miniButton.playing = playing || buffering
        } else if (source == "roadmusic") {
            val c = controller
            val metadata = c?.currentMediaItem?.mediaMetadata
            miniTitle.text = metadata?.title?.toString()?.takeIf { it.isNotBlank() }
                ?: roadMusicCurrentTrack?.title ?: "RoadMusic"
            miniSub.text = metadata?.artist?.toString()?.takeIf { it.isNotBlank() }
                ?: roadMusicCurrentTrack?.artist ?: "Reproduciendo"
            miniBadge.text = "♪"
            miniBadge.setTextColor(rmAccent)
            miniBadge.background = rounded(cSurface, 12)
            val artwork = metadata?.artworkUri?.toString()?.takeIf { it.isNotBlank() }
                ?: roadMusicCurrentTrack?.artworkUrl
            if (artwork.isNullOrBlank()) {
                miniLogo.visibility = View.GONE
            } else {
                miniLogo.visibility = View.VISIBLE
                loadImage(artwork, miniLogo)
            }
            miniButton.setColors(rmAccent, Color.WHITE)
            miniButton.playing = c?.isPlaying == true ||
                (c?.playWhenReady == true && c.playbackState == Player.STATE_BUFFERING)
        } else if (source == "spotify") {
            miniButton.setColors(cAccent, cOnAccent)
            miniTitle.text = spotifyTitle
            miniSub.text = if (spotifyArtist.isNotBlank()) spotifyArtist else "Spotify"
            miniBadge.text = "♪"
            miniBadge.setTextColor(cGreen)
            miniBadge.background = rounded(Color.parseColor("#14301F"), 12)
            val cover = spotifyImageUrl
            if (cover.isNullOrEmpty()) miniLogo.visibility = View.GONE
            else { miniLogo.visibility = View.VISIBLE; loadImage(cover, miniLogo) }
            miniButton.playing = spotifyPlaying
        }
    }

    // ---------- Tabs ----------

    private fun selectTab(index: Int) {
        tab = index
        tabViews.forEachIndexed { i, view ->
            val on = i == index
            val activeColor = if (index == 2) cGreen else cAccent
            view.setTextColor(if (on) (if (index == 2) Color.WHITE else cOnAccent) else cMuted)
            view.background = rounded(if (on) activeColor else cSurface, 14, if (on) null else cLine)
        }
        renderTab()
    }

    private fun renderTab() {
        body.removeAllViews()
        stationList = null
        updateRow = null
        when (tab) {
            0 -> body.addView(homeView())
            1 -> body.addView(radiosView())
            2 -> body.addView(spotifyView())
            3 -> body.addView(roadMusicView())
            else -> body.addView(settingsView())
        }
        if (!rmPlayerOpen && !npOpen && !rpOpen) {
            val full = rmPlaylistFullscreen() || (tab == 2 && (spotifyDetail != null || moodTitle != null))
            headerView?.visibility = if (full) View.GONE else View.VISIBLE
            tabsView?.visibility = if (full) View.GONE else View.VISIBLE
        }
    }


    // ---------- Home: most listened ----------

    private var homeSpotify: List<SpotifySearchItem>? = null
    private var homeSpotifyError: String? = null
    private var homeSpotifyLoading = false

    private fun homeView(): View {
        val col = column()
        col.addView(label("Inicio", 27f, cText, true))
        col.addView(label("Lo que más escuchas", 12f, cMuted).apply { setPadding(0, dp(3), 0, dp(6)) })

        col.addView(rmSectionTitle("Radios más escuchadas"))
        val radios = PlayStats.top(this, "radio:", 5).mapNotNull { Stations.byId(it) }
        if (radios.isEmpty()) col.addView(label("Escucha algunas radios y aparecerán aquí.", 12f, cMuted))
        radios.forEach { col.addView(stationRow(it), lp(b = 8)) }

        col.addView(rmSectionTitle("RoadMusic más escuchado"))
        val tracks = PlayStats.top(this, "rm:", 6).mapNotNull { rmLibrary.track(it) }
        if (tracks.isEmpty()) col.addView(label("Reproduce canciones en RoadMusic y aparecerán aquí.", 12f, cMuted))
        tracks.forEach { col.addView(rmTrackRow(it, tracks), lp(b = 8)) }

        col.addView(rmSectionTitle("Spotify más escuchado"))
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(box)
        fillHomeSpotify(box)
        if (spotify.isConnected && homeSpotify == null && !homeSpotifyLoading) {
            homeSpotifyLoading = true
            Thread {
                try {
                    val items = spotify.topTracks()
                    homeSpotify = items
                    homeSpotifyError = null
                } catch (e: Exception) {
                    homeSpotifyError = e.message ?: "No se pudo cargar Spotify."
                }
                homeSpotifyLoading = false
                runOnUiThread { if (tab == 0) fillHomeSpotify(box) }
            }.start()
        }
        return scroll(col)
    }

    private fun fillHomeSpotify(box: LinearLayout) {
        box.removeAllViews()
        when {
            !spotify.isConnected -> box.addView(label("Conecta Spotify en Ajustes para ver tus canciones más escuchadas.", 12f, cMuted))
            homeSpotifyError != null -> box.addView(label(homeSpotifyError ?: "", 12f, cMuted))
            homeSpotify == null -> box.addView(label("Cargando tus canciones…", 12f, cMuted))
            homeSpotify.isNullOrEmpty() -> box.addView(label("Todavía no hay canciones para mostrar.", 12f, cMuted))
            else -> homeSpotify?.forEach { box.addView(spotifyResultRow(it), lp(b = 8)) }
        }
    }

    // ---------- Radios ----------

    private fun radiosView(): View {
        val col = column()
        col.addView(label("Radios de Chile", 20f, cText, true))
        col.addView(label("Temuco, La Araucanía y emisoras nacionales", 13f, cMuted).apply { setPadding(0, dp(2), 0, dp(12)) })
        val search = EditText(this).apply {
            hint = "Buscar radio"
            setHintTextColor(cMuted)
            setTextColor(cText)
            textSize = 15f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            background = rounded(cSurface, 14, cLine)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setText(query)
        }
        col.addView(search, lp(b = 12))
        if (!radioTabChosen) {
            radioTabChosen = true
            showFavsOnly = Favorites.all(this).isNotEmpty()
        }
        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val tabFavs = label("★  Favoritas", 15f, cText, true).apply { gravity = Gravity.CENTER; setPadding(dp(8), dp(12), dp(8), dp(12)); isClickable = true; isFocusable = true }
        val tabAll = label("📡  Radios", 15f, cText, true).apply { gravity = Gravity.CENTER; setPadding(dp(8), dp(12), dp(8), dp(12)); isClickable = true; isFocusable = true }
        fun paintTabs() {
            tabFavs.background = if (showFavsOnly) rounded(Color.parseColor("#2A2110"), 24, cAccent) else rounded(cSurface, 24, cLine)
            tabAll.background = if (!showFavsOnly) rounded(Color.parseColor("#2A2110"), 24, cAccent) else rounded(cSurface, 24, cLine)
            tabFavs.setTextColor(if (showFavsOnly) cAccent else cText)
            tabAll.setTextColor(if (!showFavsOnly) cAccent else cText)
        }
        paintTabs()
        tabFavs.setOnClickListener { showFavsOnly = true; paintTabs(); refreshRadioList() }
        tabAll.setOnClickListener { showFavsOnly = false; paintTabs(); refreshRadioList() }
        tabRow.addView(tabFavs, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        tabRow.addView(tabAll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(6) })
        col.addView(tabRow, lp(b = 12))
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cSurface, 18, cLine)
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        stationList = box
        col.addView(box)
        fillStations(box)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString().orEmpty()
                fillStations(box)
            }
        })
        return scroll(col)
    }

    private fun refreshRadioList() {
        stationList?.let { fillStations(it) }
    }

    private fun fillStations(box: LinearLayout) {
        box.removeAllViews()
        val q = normalize(query)
        val favorites = Favorites.all(this)
        val list = Stations.all.filter {
            (q.isEmpty() || normalize(it.name).contains(q) || normalize(it.detail).contains(q)) &&
                (!showFavsOnly || it.id in favorites)
        }
        if (list.isEmpty()) {
            box.addView(label(if (showFavsOnly) "Aún no tienes favoritos. Toca la ☆ de una radio para agregarla." else "No hay radios con ese nombre.", 14f, cMuted).apply { setPadding(0, dp(16), 0, 0) })
            return
        }
        list.forEachIndexed { index, station ->
            if (index > 0) box.addView(View(this).apply { setBackgroundColor(cLine) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { setMargins(dp(70), 0, dp(8), 0) })
            box.addView(stationRow(station, showFavsOnly))
        }
    }

    /** Shows the saved logo of a station in [view]; stays hidden when there is none yet. */
    private fun loadLogo(station: Station, view: ImageView) {
        val key = "logo:" + station.id
        view.tag = key
        val cached = images.get(key)
        if (cached != null) {
            view.setImageBitmap(cached)
            view.visibility = View.VISIBLE
            return
        }
        view.visibility = View.GONE
        imagePool.execute {
            val bytes = Logos.cached(applicationContext, station) ?: return@execute
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@execute
            images.put(key, bitmap)
            runOnUiThread {
                if (view.tag == key) {
                    view.setImageBitmap(bitmap)
                    view.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun stationRow(s: Station, fromFavs: Boolean = false): View {
        val selected = source == "radio" && currentRadioId == s.id
        val live = selected && controller?.isPlaying == true
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = ripple(rounded(if (selected) cSurface2 else Color.TRANSPARENT, 14))
            isClickable = true
            isFocusable = true
            setOnClickListener { playStation(s, fromFavs) }
        }
        val badge = label(s.initials, 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(badgeColor(s.id), 12)
        }
        val logo = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }
            visibility = View.GONE
        }
        val badgeBox = FrameLayout(this)
        badgeBox.addView(badge, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        badgeBox.addView(logo, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        row.addView(badgeBox, LinearLayout.LayoutParams(dp(56), dp(56)))
        loadLogo(s, logo)
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        info.addView(label(s.name, 18f, cText, true).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
        info.addView(label(s.detail, 12f, cMuted))
        row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (live) row.addView(label("● EN VIVO", 11f, cAccent, true), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val favorite = Favorites.isFavorite(this, s.id)
        val star = label(if (favorite) "★" else "☆", 28f, if (favorite) cAccent else cMuted, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(4), dp(6))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                Favorites.toggle(this@MainActivity, s.id)
                refreshRadioList()
            }
        }
        row.addView(star, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return row
    }

    // ---------- RoadMusic (NewPipe) ----------

    private val rmLibrary by lazy { RoadMusicLibrary(this) }
    private val rmAccent = Color.parseColor("#8066FF")
    private var rmSection = 0          // 0 Inicio, 1 Buscar, 2 Biblioteca
    private var rmGenre: String? = null
    private var rmQuery = ""
    private var rmSearchType = 0 // Canciones, Álbumes, Artistas, Playlists
    private var rmLibTab = 0           // 0 Recientes, 1 Me gusta, 2 Playlists
    private var rmPlaylist: String? = null
    private var rmRemotePlaylist: YoutubePlaylistResult? = null
    private var rmRemotePlaylistDetails: YoutubePlaylistDetails? = null
    private var rmRemotePlaylistLoading = false
    private var rmSpotifyRecent: List<RoadMusicTrack>? = null
    private var rmSpotifyRecentLoading = false
    private var rmSpotifyRecentError: String? = null
    private var rmSpotifyCollections: List<SpotifySearchItem>? = null
    private var rmSpotifyCollectionsLoading = false

    private fun rmRefresh() { if (tab == 3) renderTab() }

    private fun roadMusicView(): View {
        val col = column()
        val title = when (rmSection) {
            1 -> "Buscar"
            2 -> "Tu biblioteca"
            else -> "RoadMusic"
        }
        if (rmPlaylistFullscreen()) {
            col.setPadding(dp(16), 0, dp(16), dp(16)); col.clipToPadding = false
        } else if (rmSection != 0) {
            col.addView(label("‹  Inicio", 14f, rmAccent, true).apply {
                setPadding(0, dp(4), dp(16), dp(10))
                isClickable = true
                setOnClickListener { rmSection = 0; rmPlaylist = null; rmRefresh() }
            })
            col.addView(label(title, 27f, cText, true).apply { setPadding(0, 0, 0, dp(14)) })
        }
        when (rmSection) {
            1 -> rmSearchSection(col)
            2 -> rmLibrarySection(col)
            4 -> rmSpotifyCollectionSection(col)
            else -> rmHomeSection(col)
        }
        return scroll(col)
    }

    private fun rmSectionTitle(t: String) = label(t, 19f, cText, true).apply { setPadding(0, dp(16), 0, dp(9)) }

    private fun rmChip(text: String, selected: Boolean, onClick: () -> Unit): TextView =
        label(text, 12f, if (selected) Color.WHITE else cText, true).apply {
            background = ripple(rounded(if (selected) rmAccent else cSurface, 18, if (selected) null else cLine))
            setPadding(dp(14), dp(9), dp(14), dp(9))
            isClickable = true
            setOnClickListener { onClick() }
        }

    private var rmSpotifyTop: List<RoadMusicTrack>? = null
    private var rmSpotifyTopLoading = false

    private fun rmMapSpotify(items: List<SpotifySearchItem>): List<RoadMusicTrack> {
        val source = YoutubeSearchSource()
        return items.mapNotNull { item ->
            try {
                val match = source.search((item.name + " " + item.subtitle).trim(), 5).firstOrNull() ?: return@mapNotNull null
                RoadMusicTrack(id = match.url, title = item.name, artist = item.subtitle,
                    artworkUrl = item.imageUrl ?: match.thumbnailUrl, streamUrl = match.url)
            } catch (_: Exception) { null }
        }.distinctBy { it.id }
    }

    private fun rmLoadSpotifyTopForHome() {
        if (!::spotify.isInitialized || !spotify.isConnected || rmSpotifyTop != null || rmSpotifyTopLoading) return
        rmSpotifyTopLoading = true
        Thread {
            try {
                rmSpotifyTop = rmMapSpotify(spotify.topTracks().take(10))
            } catch (_: Exception) {
                rmSpotifyTop = emptyList()
            } finally {
                rmSpotifyTopLoading = false
                runOnUiThread { if (tab == 3 && rmSection == 0) renderTab() }
            }
        }.start()
    }

    private fun rmHomeSection(col: LinearLayout) {
        rmLoadSpotifyRecentForHome()
        rmLoadSpotifyTopForHome()
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when { hour < 6 -> "Buenas noches"; hour < 13 -> "Buenos días"; hour < 20 -> "Buenas tardes"; else -> "Buenas noches" }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(label(greeting, 28f, cText, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(label("Actualizar", 13f, rmAccent, true).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8))
            isClickable = true
            setOnClickListener { rmSpotifyRecent = null; rmSpotifyTop = null; rmSpotifyCollections = null; rmRefresh() }
        })
        col.addView(head, lp(b = 12))

        val moodScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val moodLine = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        listOf(
            Triple("🔥  Éxitos", intArrayOf(Color.parseColor("#F97316"), Color.parseColor("#DC2626")), "éxitos del momento"),
            Triple("🤘  Metal", intArrayOf(Color.parseColor("#111827"), Color.parseColor("#7F1D1D")), "heavy metal"),
            Triple("💃  Latino", intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#FACC15")), "latino hits"),
            Triple("☕  Chill", intArrayOf(Color.parseColor("#14B8A6"), Color.parseColor("#6366F1")), "chill lofi"),
            Triple("🎧  Electrónica", intArrayOf(Color.parseColor("#8B5CF6"), Color.parseColor("#06B6D4")), "electronic dance"),
            Triple("🛣  Ruta larga", intArrayOf(Color.parseColor("#64748B"), Color.parseColor("#0F766E")), "road trip classics")
        ).forEach { (title, colors, query) ->
            val chip = TextView(this).apply {
                text = title
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(13), dp(18), dp(13))
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors).apply { cornerRadius = dp(26).toFloat() }
                isClickable = true
                setOnClickListener { rmSearchType = 0; rmQuery = query; rmSection = 1; rmRefresh() }
            }
            moodLine.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(10) })
        }
        moodScroll.addView(moodLine)
        col.addView(moodScroll, lp(b = 16))

        val searchCard = card()
        searchCard.addView(label("Buscar música", 17f, cText, true))
        searchCard.addView(label("Canciones, álbumes, artistas y playlists", 12f, cMuted).apply { setPadding(0, dp(3), 0, dp(10)) })
        val searchLine = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val searchInput = EditText(this).apply {
            hint = "¿Qué quieres escuchar?"
            setHintTextColor(cMuted)
            setTextColor(cText)
            textSize = 14f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            background = rounded(cBg, 12, cLine)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        }
        fun goSearch() {
            val q = searchInput.text.toString().trim()
            if (q.isNotEmpty()) { rmSearchType = 0; rmQuery = q; rmRemotePlaylist = null; rmRemotePlaylistDetails = null; rmSection = 1; rmRefresh() }
        }
        searchInput.setOnEditorActionListener { _, _, _ -> goSearch(); true }
        searchLine.addView(searchInput, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        searchLine.addView(button("Buscar") { goSearch() }.apply { setPadding(dp(14), dp(11), dp(14), dp(11)) },
            lp(w = ViewGroup.LayoutParams.WRAP_CONTENT, l = 8))
        searchCard.addView(searchLine)
        col.addView(searchCard, lp(b = 14))

        val spotifyOn = ::spotify.isInitialized && spotify.isConnected
        val recent = (rmLibrary.recents() + (rmSpotifyRecent ?: emptyList())).distinctBy { it.id }
        rmLoadSpotifyCollections()
        val collections = (rmLibrary.recentCollections() + (rmSpotifyCollections ?: emptyList()).map { rmCollectionFromSpotify(it) })
            .distinctBy { it.key }
        col.addView(label("PARA TI", 11f, rmAccent, true).apply { letterSpacing = 0.14f; setPadding(0, dp(6), 0, 0) })
        col.addView(label("Continúa escuchando", 24f, cText, true).apply { setPadding(0, 0, 0, dp(12)) })
        if (collections.isNotEmpty()) {
            val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            collections.take(12).forEach { c ->
                line.addView(rmCoverCard(c.title, c.subtitle, c.imageUrl, rmCollectionBadge(c)) { rmOpenCollection(c) },
                    LinearLayout.LayoutParams(dp(190), dp(190)).apply { rightMargin = dp(12) })
            }
            hs.addView(line)
            col.addView(hs, lp(b = 20))
        } else {
            col.addView(label(
                if (spotifyOn && rmSpotifyCollectionsLoading) "Cargando tus playlists y discos…"
                else "Cuando escuches una playlist o un disco, aparecerá aquí.",
                13f, cMuted).apply { setPadding(0, 0, 0, dp(14)) })
        }

        if (recent.isNotEmpty()) {
            col.addView(label("Canciones recientes", 19f, cText, true).apply { setPadding(0, 0, 0, dp(10)) })
            val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            recent.take(10).forEach { t ->
                line.addView(rmCoverCard(t.title, t.artist, t.artworkUrl, null) { rmPlay(t, recent) },
                    LinearLayout.LayoutParams(dp(140), dp(140)).apply { rightMargin = dp(10) })
            }
            hs.addView(line)
            col.addView(hs, lp(b = 20))
        } else if (spotifyOn && rmSpotifyRecentLoading) {
            col.addView(label("Importando lo que escuchas en Spotify…", 13f, cMuted).apply { setPadding(0, 0, 0, dp(14)) })
        } else if (!spotifyOn) {
            col.addView(label("Conecta Spotify en su pestaña para ver aquí lo que escuchas.", 13f, cMuted).apply { setPadding(0, 0, 0, dp(14)) })
        }

        val quick = (rmSpotifyTop ?: emptyList()).ifEmpty { rmSpotifyRecent ?: emptyList() }
        if (quick.isNotEmpty()) {
            val qh = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val qt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            qt.addView(label("BASADO EN LO QUE MÁS ESCUCHAS", 11f, rmAccent, true).apply { letterSpacing = 0.1f })
            qt.addView(label("Selección rápida", 24f, cText, true))
            qh.addView(qt, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            qh.addView(label("▶", 20f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = rounded(rmAccent, 32)
                isClickable = true
                setOnClickListener { quick.firstOrNull()?.let { rmPlay(it, quick) } }
            }, LinearLayout.LayoutParams(dp(56), dp(56)))
            col.addView(qh, lp(b = 12))
            quick.take(8).chunked(2).forEach { pair ->
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                pair.forEachIndexed { index, t ->
                    val tile = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = ripple(rounded(Color.parseColor("#1B1F26"), 18))
                        clipToOutline = true
                        isClickable = true
                        isFocusable = true
                        setOnClickListener { rmPlay(t, quick) }
                    }
                    val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(cSurface2) }
                    tile.addView(cover, LinearLayout.LayoutParams(dp(76), dp(76)))
                    t.artworkUrl?.let { loadImage(it, cover) }
                    val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0) }
                    info.addView(label(t.title, 14f, cText, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    info.addView(label(t.artist, 12f, cMuted).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    tile.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    line.addView(tile, LinearLayout.LayoutParams(0, dp(76), 1f).apply {
                        if (index == 0) rightMargin = dp(6) else leftMargin = dp(6)
                    })
                }
                if (pair.size == 1) line.addView(View(this), LinearLayout.LayoutParams(0, dp(76), 1f).apply { leftMargin = dp(6) })
                col.addView(line, lp(b = 10))
            }
        } else if (spotifyOn && (rmSpotifyTopLoading || rmSpotifyRecentLoading)) {
            col.addView(label("Cargando tu selección rápida…", 13f, cMuted).apply { setPadding(0, 0, 0, dp(10)) })
        }

        col.addView(label("TU BIBLIOTECA", 11f, rmAccent, true).apply { letterSpacing = 0.12f; setPadding(0, dp(10), 0, dp(12)) })
        val access = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val favoriteTracks = rmLibrary.favorites()
        val playlistNames = rmLibrary.playlistNames()
        fun accessCard(title: String, detail: String, coverUrl: String?, symbol: String, click: () -> Unit): View {
            val frame = FrameLayout(this).apply {
                background = ripple(rounded(cSurface2, 16, rmAccent))
                isClickable = true
                isFocusable = true
                setOnClickListener { click() }
            }
            val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(Color.parseColor("#292344"), 16) }
            frame.addView(cover, FrameLayout.LayoutParams(-1, -1))
            if (!coverUrl.isNullOrBlank()) loadImage(coverUrl, cover)
            frame.addView(View(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#22000000"), Color.parseColor("#E8000000")))
            }, FrameLayout.LayoutParams(-1, -1))
            val text = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM; setPadding(dp(12), dp(8), dp(8), dp(10)) }
            text.addView(label(symbol, 22f, Color.WHITE, true))
            text.addView(label(title, 15f, Color.WHITE, true).apply { setPadding(0, dp(3), 0, 0) })
            text.addView(label(detail, 10f, Color.WHITE).apply { alpha = 0.85f; maxLines = 1 })
            frame.addView(text, FrameLayout.LayoutParams(-1, -1))
            return frame
        }
        access.addView(accessCard("Favoritos", favoriteTracks.size.toString() + " canciones", favoriteTracks.firstOrNull()?.artworkUrl, "♥") {
            rmSection = 2; rmPlaylist = null; rmLibTab = 1; rmRefresh()
        }, LinearLayout.LayoutParams(0, dp(126), 1f).apply { rightMargin = dp(6) })
        val playlistCover = playlistNames.firstOrNull()?.let { rmLibrary.playlistCover(it) } ?: favoriteTracks.firstOrNull()?.artworkUrl
        access.addView(accessCard("Mis playlists", playlistNames.size.toString() + " listas", playlistCover, "♫") {
            rmSection = 2; rmPlaylist = null; rmLibTab = 2; rmRefresh()
        }, LinearLayout.LayoutParams(0, dp(126), 1f).apply { leftMargin = dp(6) })
        col.addView(access, lp(b = 14))
    }

    private fun rmCoverCard(title: String, subtitle: String, imageUrl: String?, badge: String?, onClick: () -> Unit): View {
        val box = FrameLayout(this).apply {
            background = rounded(cSurface2, 22)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, dp(22).toFloat()) }
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.parseColor("#292344")) }
        box.addView(cover, FrameLayout.LayoutParams(-1, -1))
        imageUrl?.let { loadImage(it, cover) }
        box.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, Color.parseColor("#CC000000")))
        }, FrameLayout.LayoutParams(-1, dp(110), Gravity.BOTTOM))
        if (badge != null) {
            box.addView(label(badge, 10f, Color.WHITE, true).apply {
                letterSpacing = 0.08f
                background = rounded(Color.parseColor("#99000000"), 10)
                setPadding(dp(8), dp(4), dp(8), dp(4))
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                leftMargin = dp(10); topMargin = dp(10)
            })
        }
        val txt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(14), dp(12)) }
        txt.addView(label(title, 16f, Color.WHITE, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        if (subtitle.isNotBlank()) txt.addView(label(subtitle, 12f, Color.parseColor("#D0D3D9")).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        box.addView(txt, FrameLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        return box
    }

    private fun rmCollectionBadge(c: RoadMusicCollection) = when (c.kind) {
        RoadMusicCollection.SPOTIFY_ALBUM -> "ÁLBUM"
        RoadMusicCollection.LOCAL -> "MI PLAYLIST"
        else -> "PLAYLIST"
    }

    private fun rmCollectionFromSpotify(item: SpotifySearchItem) = RoadMusicCollection(
        kind = if (item.type == "album") RoadMusicCollection.SPOTIFY_ALBUM else RoadMusicCollection.SPOTIFY_PLAYLIST,
        ref = item.id, title = item.name, subtitle = item.subtitle, imageUrl = item.imageUrl
    )

    private fun rmLoadSpotifyCollections() {
        if (!::spotify.isInitialized || !spotify.isConnected || rmSpotifyCollections != null || rmSpotifyCollectionsLoading) return
        rmSpotifyCollectionsLoading = true
        Thread {
            try { rmSpotifyCollections = spotify.recentlyPlayedCollections() }
            catch (_: Exception) { rmSpotifyCollections = emptyList() }
            finally {
                rmSpotifyCollectionsLoading = false
                runOnUiThread { if (tab == 3 && rmSection == 0) renderTab() }
            }
        }.start()
    }

    private var rmCollectionLoading = false
    private var rmSpCollection: RoadMusicCollection? = null
    private var rmSpTracks: List<RoadMusicTrack>? = null
    private var rmSpError: String? = null

    private fun rmLoadSpotifyCollectionTracks(c: RoadMusicCollection) {
        if (!::spotify.isInitialized || !spotify.isConnected) { rmSpError = "Conecta Spotify para abrir esta lista."; rmSpTracks = emptyList(); return }
        rmSpError = null
        Thread {
            try {
                val items = if (c.kind == RoadMusicCollection.SPOTIFY_ALBUM) spotify.albumTracks(c.ref) else spotify.playlistTracks(c.ref)
                val tracks = items.map { item ->
                    RoadMusicTrack(id = "q:" + (item.name + " " + item.subtitle).trim(), title = item.name, artist = item.subtitle,
                        album = if (c.kind == RoadMusicCollection.SPOTIFY_ALBUM) c.title else "",
                        artworkUrl = item.imageUrl ?: c.imageUrl, streamUrl = "q:" + (item.name + " " + item.subtitle).trim())
                }.distinctBy { it.id }
                runOnUiThread { if (rmSpCollection?.key == c.key) { rmSpTracks = tracks; rmLibrary.addRecentCollection(c); rmRefresh() } }
            } catch (e: Exception) {
                runOnUiThread { if (rmSpCollection?.key == c.key) { rmSpError = e.message ?: "No se pudo abrir la lista."; rmSpTracks = emptyList(); rmRefresh() } }
            }
        }.start()
    }

    private fun rmSpotifyCollectionSection(col: LinearLayout) {
        val c = rmSpCollection ?: run { rmSection = 0; rmHomeSection(col); return }
        col.addView(rmPlaylistHero(c.imageUrl))
        col.addView(label(rmCollectionBadge(c), 10f, rmAccent, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4)) })
        col.addView(label(c.title, 25f, cText, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
        if (c.subtitle.isNotBlank()) col.addView(label(c.subtitle, 14f, cMuted).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(0, dp(6), 0, 0) })
        col.addView(View(this), lp(b = 14))
        val tracks = rmSpTracks
        when {
            tracks == null -> col.addView(label("Cargando canciones…", 13f, cMuted).apply { gravity = Gravity.CENTER })
            tracks.isEmpty() -> col.addView(label(rmSpError ?: "No encontré canciones en esta lista.", 13f, cMuted).apply { gravity = Gravity.CENTER })
            else -> {
                col.addView(rmListControls(c.key, tracks, tracks.size), lp(b = 16))
                tracks.forEach { col.addView(rmTrackRow(it, tracks), lp(b = 8)) }
            }
        }
    }

    private fun rmOpenCollection(c: RoadMusicCollection) {
        when (c.kind) {
            RoadMusicCollection.YT -> {
                rmRemotePlaylist = YoutubePlaylistResult(c.ref, c.title, c.subtitle, c.imageUrl, 0)
                rmRemotePlaylistDetails = null; rmRemotePlaylistLoading = false
                rmSection = 1; rmRefresh()
            }
            RoadMusicCollection.LOCAL -> { rmSection = 2; rmPlaylist = c.ref; rmRefresh() }
            else -> {
                rmSpCollection = c; rmSpTracks = null; rmSection = 4; rmRefresh()
                rmLoadSpotifyCollectionTracks(c)
            }
        }
    }

    /** Toma las canciones del álbum/playlist de Spotify, las busca en YouTube y las reproduce en RoadMusic. */
    private fun rmPlaySpotifyCollection(c: RoadMusicCollection) {
        if (!::spotify.isInitialized || !spotify.isConnected) { toast("Conecta Spotify para abrir esta lista."); return }
        if (rmCollectionLoading) { toast("Ya estoy preparando una lista…"); return }
        rmCollectionLoading = true
        toast("Preparando \"${c.title}\"…")
        Thread {
            try {
                val items = if (c.kind == RoadMusicCollection.SPOTIFY_ALBUM) spotify.albumTracks(c.ref) else spotify.playlistTracks(c.ref)
                val wanted = items.take(25)
                val pool = java.util.concurrent.Executors.newFixedThreadPool(5)
                val futures = wanted.map { item ->
                    pool.submit<RoadMusicTrack?> {
                        try {
                            val match = YoutubeSearchSource().search((item.name + " " + item.subtitle).trim(), 5).firstOrNull()
                            match?.let {
                                RoadMusicTrack(id = it.url, title = item.name, artist = item.subtitle,
                                    album = if (c.kind == RoadMusicCollection.SPOTIFY_ALBUM) c.title else "",
                                    artworkUrl = item.imageUrl ?: c.imageUrl ?: it.thumbnailUrl, streamUrl = it.url)
                            }
                        } catch (_: Exception) { null }
                    }
                }
                val tracks = futures.mapNotNull { try { it.get() } catch (_: Exception) { null } }.distinctBy { it.id }
                pool.shutdown()
                runOnUiThread {
                    rmCollectionLoading = false
                    if (tracks.isEmpty()) toast("No encontré las canciones de esta lista.")
                    else {
                        rmLibrary.addRecentCollection(c)
                        rmPlay(tracks.first(), tracks)
                        rmRefresh()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { rmCollectionLoading = false; toast(e.message?.take(140) ?: "No se pudo abrir la lista.") }
            }
        }.start()
    }

    private fun rmLoadSpotifyRecentForHome() {
        if (!::spotify.isInitialized || !spotify.isConnected || rmSpotifyRecent != null || rmSpotifyRecentLoading) return
        rmSpotifyRecentLoading = true
        Thread {
            try {
                val recentItems = spotify.recentlyPlayed()
                val searchSource = YoutubeSearchSource()
                val mapped = recentItems.mapNotNull { item ->
                    try {
                        val searchText = (item.name + " " + item.subtitle).trim()
                        val match = searchSource.search(searchText, 5).firstOrNull() ?: return@mapNotNull null
                        RoadMusicTrack(
                            id = match.url,
                            title = item.name,
                            artist = item.subtitle,
                            artworkUrl = item.imageUrl ?: match.thumbnailUrl,
                            streamUrl = match.url
                        )
                    } catch (_: Exception) { null }
                }.distinctBy { it.id }
                rmSpotifyRecent = mapped
                rmSpotifyRecentError = if (mapped.isEmpty()) "No se encontraron equivalentes para el historial de Spotify." else null
            } catch (e: Exception) {
                rmSpotifyRecent = emptyList()
                rmSpotifyRecentError = e.message ?: "No se pudo leer el historial de Spotify."
            } finally {
                rmSpotifyRecentLoading = false
                runOnUiThread { if (tab == 3 && rmSection == 0) renderTab() }
            }
        }.start()
    }

    private fun rmSpotifyRecentSection(col: LinearLayout) {
        if (!::spotify.isInitialized || !spotify.isConnected) return
        col.addView(rmSectionTitle("Tus escuchados de Spotify"))
        col.addView(label("Tus canciones recientes, listas para reproducir en RoadMusic", 11f, cMuted).apply {
            setPadding(0, 0, 0, dp(8))
        })
        val list = column()
        col.addView(list)
        val cached = rmSpotifyRecent
        if (cached != null) {
            if (cached.isEmpty()) list.addView(label(rmSpotifyRecentError ?: "No encontramos canciones recientes.", 12f, cMuted))
            else cached.forEach { list.addView(rmTrackRow(it, cached), lp(b = 8)) }
            return
        }
        val status = label(if (rmSpotifyRecentLoading) "Importando tus escuchados…" else "Cargando tu historial de Spotify…", 12f, cMuted)
        list.addView(status)
        if (rmSpotifyRecentLoading) return
        rmSpotifyRecentLoading = true
        Thread {
            try {
                val recent = spotify.recentlyPlayed()
                val source = YoutubeSearchSource()
                val mapped = recent.mapNotNull { item ->
                    try {
                        val query = (item.name + " " + item.subtitle).trim()
                        val match = source.search(query, 5).firstOrNull() ?: return@mapNotNull null
                        RoadMusicTrack(
                            id = match.url,
                            title = item.name,
                            artist = item.subtitle,
                            artworkUrl = item.imageUrl ?: match.thumbnailUrl,
                            streamUrl = match.url
                        )
                    } catch (_: Exception) { null }
                }.distinctBy { it.id }
                rmSpotifyRecent = mapped
                rmSpotifyRecentError = if (mapped.isEmpty()) "No se pudieron encontrar equivalentes en YouTube." else null
            } catch (e: Exception) {
                rmSpotifyRecent = emptyList()
                rmSpotifyRecentError = e.message ?: "No se pudo leer el historial de Spotify."
            } finally {
                rmSpotifyRecentLoading = false
                runOnUiThread { if (tab == 3 && rmSection == 0) renderTab() }
            }
        }.start()
    }

    private fun rmSearchSection(col: LinearLayout) {
        val remote = rmRemotePlaylist
        if (remote != null) {
            val details = rmRemotePlaylistDetails
            if (details == null) {
                col.addView(rmPlaylistHero(remote.thumbnailUrl))
                col.addView(label("PLAYLIST", 10f, rmAccent, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4)) })
                col.addView(label(remote.title, 25f, cText, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
                col.addView(label(remote.uploader, 14f, cMuted).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(14)) })
                col.addView(label(if (rmRemotePlaylistLoading) "Cargando canciones…" else "Preparando contenido de la playlist…", 12f, cMuted))
                if (!rmRemotePlaylistLoading) rmLoadRemotePlaylist(remote)
                return
            }
            col.addView(rmPlaylistHero(details.playlist.thumbnailUrl))
            col.addView(label("PLAYLIST", 10f, rmAccent, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4)) })
            col.addView(label(details.playlist.title, 25f, cText, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
            col.addView(label("Lista de reproducción  ·  ${details.playlist.uploader}  ·  ${details.tracks.size} canciones  ·  ${rmPlaylistDuration(details.tracks)}", 13f, cMuted).apply {
                gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(dp(12), dp(8), dp(12), dp(16))
            })
            val remoteTracks = details.tracks.map { rmTrackFromYoutube(it) }
            col.addView(rmListControls("yt:" + details.playlist.url, remoteTracks, 0), lp(b = 12))
            col.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER
                addView(rmChip("＋  Guardar en mi biblioteca", false) {
                    try {
                        remoteTracks.forEach { rmLibrary.rememberTrack(it) }
                        rmLibrary.savePlaylist(details.playlist.title, remoteTracks.map { it.id })
                        rmLibrary.setPlaylistCover(details.playlist.title, details.playlist.thumbnailUrl ?: remoteTracks.firstOrNull()?.artworkUrl)
                        toast("Playlist guardada en tu biblioteca")
                    } catch (e: Exception) {
                        toast(e.message ?: "No se pudo guardar la playlist.")
                    }
                })
            }, lp(b = 16))
            remoteTracks.forEach { track -> col.addView(rmTrackRow(track, remoteTracks), lp(b = 8)) }
            return
        }

        val search = EditText(this).apply {
            hint = "¿Qué quieres escuchar?"
            setHintTextColor(cMuted); setTextColor(cText); textSize = 16f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            background = ripple(rounded(Color.parseColor("#20202A"), 28, cLine))
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setText(rmQuery)
        }
        col.addView(search, lp(b = 14))
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) }
        listOf("Canciones", "Álbumes", "Artistas", "Playlists").forEachIndexed { i, n ->
            chips.addView(rmChip(n, rmSearchType == i) {
                rmSearchType = i; rmRemotePlaylist = null; rmRemotePlaylistDetails = null; rmRefresh()
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) })
        }
        col.addView(hs, lp(b = 18))

        val list = column()
        val status = label("", 12f, cMuted)
        col.addView(status, lp(b = 6)); col.addView(list)
        search.setOnEditorActionListener { _, _, _ ->
            rmQuery = search.text.toString().trim(); rmRemotePlaylist = null; rmRemotePlaylistDetails = null; rmRefresh(); true
        }
        val q = rmQuery
        if (q.isNotBlank()) {
            status.text = if (rmSearchType == 3) "Buscando playlists en YouTube…" else "Buscando en YouTube con NewPipe…"
            if (rmSearchType == 3) rmLoadRemotePlaylists(status, list, q)
            else {
                val typedQuery = when (rmSearchType) {
                    1 -> "full album $q"
                    2 -> "${q} official artist music"
                    else -> q
                }
                rmLoad(status, list) { rmNewPipeSearch(typedQuery) }
            }
        } else status.text = "Busca canciones, álbumes o artistas."
    }

    private fun rmLoadRemotePlaylists(status: TextView, list: LinearLayout, query: String) {
        Thread {
            try {
                val found = YoutubeSearchSource().searchPlaylists(query, 24)
                runOnUiThread {
                    if (rmSection != 1 || rmQuery != query || rmSearchType != 3 || rmRemotePlaylist != null) return@runOnUiThread
                    status.text = if (found.isEmpty()) "No encontramos playlists." else ""
                    found.forEach { playlist ->
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = ripple(rounded(cSurface, 14, cLine)); setPadding(dp(8), dp(8), dp(12), dp(8))
                            isClickable = true
                            setOnClickListener { rmRemotePlaylist = playlist; rmRemotePlaylistDetails = null; rmRemotePlaylistLoading = false; rmRefresh() }
                        }
                        val image = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(cSurface2, 10) }
                        row.addView(image, LinearLayout.LayoutParams(dp(66), dp(66)))
                        playlist.thumbnailUrl?.let { loadImage(it, image) }
                        val textCol = column().apply { setPadding(dp(12), 0, 0, 0) }
                        textCol.addView(label(playlist.title, 15f, cText, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
                        textCol.addView(label("${playlist.uploader}  ·  ${playlist.streamCount} canciones", 12f, cMuted))
                        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                        row.addView(label("›", 25f, cMuted))
                        list.addView(row, lp(b = 8))
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = e.message?.take(150) ?: "No se pudieron cargar las playlists." }
            }
        }.start()
    }

    private fun rmLoadRemotePlaylist(playlist: YoutubePlaylistResult) {
        rmRemotePlaylistLoading = true
        Thread {
            try {
                val details = YoutubeSearchSource().loadPlaylist(playlist)
                runOnUiThread {
                    if (rmRemotePlaylist?.url == playlist.url) { rmRemotePlaylistDetails = details; rmRemotePlaylistLoading = false; rmRefresh() }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    rmRemotePlaylistLoading = false
                    toast(e.message?.take(140) ?: "No se pudo abrir la playlist.")
                    rmRefresh()
                }
            }
        }.start()
    }

    /** Playlist de RoadMusic abierta: se muestra a pantalla completa, sin encabezado ni pestañas. */
    private fun rmPlaylistFullscreen() = tab == 3 &&
        ((rmSection == 1 && rmRemotePlaylist != null) || (rmSection == 2 && rmPlaylist != null) || (rmSection == 4 && rmSpCollection != null))

    /** Portada cuadrada de borde a borde con botón volver encima. */
    private fun rmPlaylistHero(imageUrl: String?): View {
        val side = resources.displayMetrics.widthPixels
        val box = FrameLayout(this)
        val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(cSurface2) }
        box.addView(cover, FrameLayout.LayoutParams(-1, -1))
        imageUrl?.let { loadImage(it, cover) }
        box.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#66000000"), Color.TRANSPARENT))
        }, FrameLayout.LayoutParams(-1, dp(110), Gravity.TOP))
        box.addView(label("‹", 30f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(4))
            background = ripple(rounded(Color.parseColor("#88000000"), 24))
            isClickable = true
            contentDescription = "Volver"
            setOnClickListener { onBackPressed() }
        }, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.START).apply { leftMargin = dp(14); topMargin = dp(14) })
        return box.apply {
            layoutParams = LinearLayout.LayoutParams(side, side).apply { leftMargin = -dp(16); rightMargin = -dp(16) }
        }
    }

    private fun rmTrackFromYoutube(item: YoutubeSearchResult) = RoadMusicTrack(
        id = item.url, title = item.title, artist = item.uploader,
        artworkUrl = item.thumbnailUrl, streamUrl = item.url
    )

    private fun rmPlaylistDuration(items: List<YoutubeSearchResult>): String {
        val seconds = items.sumOf { it.durationSeconds.coerceAtLeast(0) }
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    private fun rmLibrarySection(col: LinearLayout) {
        val pl = rmPlaylist
        if (pl != null) {
            val items = rmLibrary.playlistTracks(pl)
            col.addView(rmPlaylistHero(rmLibrary.playlistCover(pl)))
            col.addView(label("MI PLAYLIST", 10f, rmAccent, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4)) })
            col.addView(label(pl, 25f, cText, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
            col.addView(label("${items.size} canciones", 13f, cMuted).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(16)) })
            rmPlayingCollection = RoadMusicCollection(RoadMusicCollection.LOCAL, pl, pl,
                "${items.size} canciones", rmLibrary.playlistCover(pl))
            rmLibrary.addRecentCollection(rmPlayingCollection!!)   // con solo abrirla ya queda en "Para ti"
            col.removeViewAt(col.childCount - 1)   // el contador va dentro de los controles
            col.addView(View(this), lp(b = 12))
            if (items.isNotEmpty()) col.addView(rmListControls("local:$pl", items, items.size), lp(b = 16))
            if (items.isEmpty()) col.addView(label("Playlist vacía. Mantén presionada una canción para agregarla.", 12f, cMuted))
            items.forEach { col.addView(rmTrackRow(it, items), lp(b = 8)) }
            return
        }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Recientes", "Me gusta", "Playlists").forEachIndexed { i, n ->
            chips.addView(rmChip(n, rmLibTab == i) { rmLibTab = i; rmRefresh() },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) })
        }
        col.addView(chips, lp(b = 12))
        when (rmLibTab) {
            2 -> {
                col.addView(rmChip("+  Nueva playlist", true) { rmNewPlaylist() }, lp(b = 12))
                val names = rmLibrary.playlistNames()
                if (names.isEmpty()) col.addView(label("Aún no tienes playlists.", 12f, cMuted))
                names.forEach { n ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = ripple(rounded(cSurface, 14, cLine))
                        setPadding(dp(10), dp(10), dp(14), dp(10))
                        isClickable = true
                        setOnClickListener { rmPlaylist = n; rmRefresh() }
                    }
                    val cover = ImageView(this).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        background = rounded(Color.parseColor("#292344"), 10)
                        clipToOutline = true
                    }
                    row.addView(cover, LinearLayout.LayoutParams(dp(64), dp(64)))
                    rmLibrary.playlistCover(n)?.let { loadImage(it, cover) }
                    val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
                    info.addView(label(n, 15f, cText, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
                    info.addView(label("Playlist · ${rmLibrary.playlistTrackIds(n).size} canciones", 12f, cMuted).apply { setPadding(0, dp(4), 0, 0) })
                    row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    col.addView(row, lp(b = 8))
                }
            }
            else -> {
                val items = if (rmLibTab == 0) rmLibrary.recents() else rmLibrary.favorites()
                if (items.isEmpty()) col.addView(label(if (rmLibTab == 0) "Todavía no has escuchado nada." else "Toca el corazón en una canción para guardarla aquí.", 12f, cMuted))
                items.forEach { col.addView(rmTrackRow(it, items), lp(b = 8)) }
            }
        }
    }

    private fun rmNewPlaylist() {
        val input = EditText(this).apply { hint = "Nombre"; isSingleLine = true }
        AlertDialog.Builder(this).setTitle("Nueva playlist").setView(input)
            .setPositiveButton("Crear") { _, _ ->
                val n = input.text.toString().trim()
                if (n.isNotEmpty()) { rmLibrary.savePlaylist(n, emptyList()); rmRefresh() }
            }.setNegativeButton("Cancelar", null).show()
    }

    private var rmQueueKey = ""
    private var rmDetailKey = ""
    private var rmDetailPlay: PlayPauseView? = null
    private var rmDetailShuffle: GlyphView? = null
    private var rmDetailRepeat: GlyphView? = null

    /** Controles centrados para una playlist o disco de RoadMusic. */
    private fun rmListControls(key: String, tracks: List<RoadMusicTrack>, count: Int): View {
        val c = mediaControls(count, rmAccent, Color.WHITE,
            onShuffle = {
                rmPlayerShuffleEnabled = !rmPlayerShuffleEnabled
                controller?.shuffleModeEnabled = rmPlayerShuffleEnabled
                updateRmDetailControls()
                toast(if (rmPlayerShuffleEnabled) "Aleatorio activado" else "Aleatorio desactivado")
            },
            onPrev = { if (source == "roadmusic") rmStepTrack(-1) else toast("Primero dale play.") },
            onPlay = {
                if (source == "roadmusic" && rmQueueKey == key) togglePlay()
                else if (tracks.isNotEmpty()) {
                    val first = if (rmPlayerShuffleEnabled) tracks.random() else tracks.first()
                    rmPlay(first, tracks)
                    rmQueueKey = key
                }
                rmDetailPlay?.playing = true
            },
            onNext = { if (source == "roadmusic") rmStepTrack(1) else toast("Primero dale play.") },
            onRepeat = {
                rmPlayerRepeatOne = !rmPlayerRepeatOne
                controller?.repeatMode = if (rmPlayerRepeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                updateRmDetailControls()
                toast(if (rmPlayerRepeatOne) "Repetir canción" else "Repetir desactivado")
            })
        rmDetailPlay = c.play; rmDetailShuffle = c.shuffle; rmDetailRepeat = c.repeat; rmDetailKey = key
        updateRmDetailControls()
        return c.view
    }

    private fun updateRmDetailControls() {
        rmDetailShuffle?.tint = if (rmPlayerShuffleEnabled) rmAccent else cText
        rmDetailRepeat?.tint = if (rmPlayerRepeatOne) rmAccent else cText
        rmDetailRepeat?.badge = if (rmPlayerRepeatOne) "1" else null
        rmDetailPlay?.playing = source == "roadmusic" && rmQueueKey == rmDetailKey && rmDetailKey.isNotEmpty() && controller?.isPlaying == true
    }

    /** Playlist abierta en pantalla; si se reproduce desde ella, queda en "Para ti". */
    private var rmPlayingCollection: RoadMusicCollection? = null

    private fun rmPlay(t: RoadMusicTrack, queue: List<RoadMusicTrack> = listOf(t)) {
        val open = rmPlayingCollection
        val fromOpenList = tab == 3 && open != null && queue.size > 1 && (
            (open.kind == RoadMusicCollection.YT && rmSection == 1 && rmRemotePlaylistDetails?.playlist?.url == open.ref) ||
            (open.kind == RoadMusicCollection.LOCAL && rmSection == 2 && rmPlaylist == open.ref))
        if (fromOpenList) rmLibrary.addRecentCollection(open!!)
        rmQueueKey = if (tab == 3 && rmDetailKey.isNotEmpty() && rmPlaylistFullscreen()) rmDetailKey else ""
        rmQueue = queue.distinctBy { it.id }.ifEmpty { listOf(t) }
        rmQueueIndex = rmQueue.indexOfFirst { it.id == t.id }.takeIf { it >= 0 } ?: 0
        rmStartTrack(t)
    }

    private fun rmStartTrack(t: RoadMusicTrack) {
        rmLibrary.addRecent(t)
        roadMusicCurrentTrack = t
        toast("Preparando audio…")
        Thread {
            try {
                val audioUrl = YoutubeSearchSource().resolveAudioUrl(t.id)
                runOnUiThread {
                    playRoadMusicTrack(t.copy(streamUrl = audioUrl))
                    if (rmPlayerOpen) rmPlayerUpdate()
                }
            } catch (e: Exception) {
                runOnUiThread { toast(e.message?.take(140) ?: "No se pudo obtener el audio.") }
            }
        }.start()
    }

    private fun rmStepTrack(delta: Int) {
        val c = controller ?: return
        if (delta < 0 && c.currentPosition > 3500L) {
            c.seekTo(0L)
            return
        }
        if (rmQueue.isEmpty() || rmQueueIndex !in rmQueue.indices) {
            if (delta < 0) c.seekTo(0L) else toast("No hay otra canción en la lista.")
            return
        }
        val nextIndex = if (rmPlayerShuffleEnabled && rmQueue.size > 1) {
            (rmQueue.indices.filter { it != rmQueueIndex }).random()
        } else rmQueueIndex + delta
        if (nextIndex !in rmQueue.indices) {
            if (delta < 0) c.seekTo(0L) else toast("Llegaste al final de la lista.")
            return
        }
        rmQueueIndex = nextIndex
        rmStartTrack(rmQueue[nextIndex])
    }

    private fun rmNewPipeSearch(query: String): List<RoadMusicTrack> =
        YoutubeSearchSource().search(query, 24).map { item ->
            RoadMusicTrack(id = item.url, title = item.title, artist = item.uploader, artworkUrl = item.thumbnailUrl, streamUrl = item.url)
        }

    private fun rmLoad(status: TextView, list: LinearLayout, fetch: () -> List<RoadMusicTrack>) {
        Thread {
            try {
                val found = fetch()
                runOnUiThread {
                    list.removeAllViews()
                    status.text = if (found.isEmpty()) "No se encontraron canciones." else ""
                    status.visibility = if (found.isEmpty()) View.VISIBLE else View.GONE
                    found.forEach { list.addView(rmTrackRow(it, found), lp(b = 8)) }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.visibility = View.VISIBLE
                    status.text = "No se pudo cargar la música. Revisa tu conexión."
                }
            }
        }.start()
    }

    private fun rmTrackRow(t: RoadMusicTrack, context: List<RoadMusicTrack>): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ripple(rounded(cSurface, 14, cLine))
            setPadding(dp(10), dp(9), dp(10), dp(9))
            isClickable = true
            setOnClickListener { rmPlay(t, context) }
            setOnLongClickListener { rmAddToPlaylistDialog(t); true }
        }
        val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(cSurface2, 10) }
        row.addView(cover, LinearLayout.LayoutParams(dp(56), dp(56)))
        t.artworkUrl?.let { loadImage(it, cover) }
        val textCol = column()
        textCol.addView(label(t.title, 13f, cText, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        textCol.addView(label(t.artist, 11f, cMuted).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, dp(3), 0, 0) })
        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(12) })
        val heart = label(if (rmLibrary.isFavorite(t.id)) "♥" else "♡", 22f, if (rmLibrary.isFavorite(t.id)) rmAccent else cMuted).apply {
            setPadding(dp(10), dp(4), dp(6), dp(4))
            isClickable = true
        }
        heart.setOnClickListener {
            val now = !rmLibrary.isFavorite(t.id)
            rmLibrary.rememberTrack(t)
            rmLibrary.setFavorite(t.id, now)
            heart.text = if (now) "♥" else "♡"
            heart.setTextColor(if (now) rmAccent else cMuted)
        }
        row.addView(heart)
        return row
    }

    private fun rmAddToPlaylistDialog(t: RoadMusicTrack) {
        val names = rmLibrary.playlistNames()
        val options = listOf("+  Crear nueva playlist") + names
        AlertDialog.Builder(this).setTitle("Agregar a playlist")
            .setItems(options.toTypedArray()) { _, index ->
                if (index == 0) {
                    rmCreatePlaylistAndAddTrack(t)
                } else {
                    val selected = names[index - 1]
                    rmLibrary.addToPlaylist(selected, t)
                    toast("Agregada a $selected")
                }
            }.show()
    }

    private fun rmCreatePlaylistAndAddTrack(t: RoadMusicTrack) {
        val input = EditText(this).apply {
            hint = "Nombre de la playlist"
            isSingleLine = true
            setTextColor(cText)
            setHintTextColor(cMuted)
        }
        AlertDialog.Builder(this)
            .setTitle("Nueva playlist")
            .setMessage("Crea una playlist y agrega esta canción.")
            .setView(input)
            .setPositiveButton("Crear y agregar") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isBlank()) {
                    toast("Escribe un nombre para la playlist.")
                } else if (rmLibrary.playlistNames().any { it.equals(name, ignoreCase = true) }) {
                    toast("Ya existe una playlist con ese nombre.")
                } else {
                    rmLibrary.savePlaylist(name, emptyList())
                    rmLibrary.addToPlaylist(name, t)
                    toast("Playlist creada y canción agregada")
                    rmRefresh()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ---------- Spotify ----------

    private fun spotifyView(): View {
        if (spotifyDetail != null) return spotifyDetailView()
        if (moodTitle != null && spotify.isConnected) return moodView()
        val col = column()
        if (!spotify.isConnected) {
            col.addView(label("Conecta tu Spotify", 20f, cText, true))
            col.addView(label("Tus playlists aparecerán aquí y sonarán con tu cuenta Premium.", 14f, cMuted).apply { setPadding(0, dp(4), 0, dp(14)) })
            val steps = card()
            steps.addView(label("Antes de conectar, una sola vez:", 14f, cText, true))
            steps.addView(label("1. Entra a developer.spotify.com/dashboard y crea una app.", 13f, cMuted).apply { setPadding(0, dp(8), 0, 0) })
            steps.addView(label("2. En \"Redirect URIs\" agrega exactamente esto:", 13f, cMuted).apply { setPadding(0, dp(6), 0, 0) })
            steps.addView(label(SpotifyClient.REDIRECT, 14f, cAccent, true).apply {
                setTextIsSelectable(true)
                setPadding(0, dp(4), 0, 0)
            })
            steps.addView(label("3. Marca \"Web API\" y guarda. Copia el Client ID y pégalo abajo.", 13f, cMuted).apply { setPadding(0, dp(6), 0, 0) })
            col.addView(steps, lp(b = 14))
            val input = EditText(this).apply {
                hint = "Client ID"
                setHintTextColor(cMuted)
                setTextColor(cText)
                textSize = 15f
                isSingleLine = true
                inputType = InputType.TYPE_CLASS_TEXT
                background = rounded(cSurface, 14, cLine)
                setPadding(dp(16), dp(12), dp(16), dp(12))
                setText(spotify.clientId)
            }
            col.addView(input, lp(b = 12))
            col.addView(button("Conectar con Spotify") {
                val id = input.text.toString().trim()
                if (id.length < 16) {
                    toast("Pega el Client ID completo de tu app de Spotify.")
                } else {
                    spotify.clientId = id
                    openUri(spotify.buildAuthUri())
                }
            })
            return scroll(col)
        }

        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when { hour < 6 -> "Buenas noches"; hour < 13 -> "Buenos días"; hour < 20 -> "Buenas tardes"; else -> "Buenas noches" }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(label(greeting, 28f, cText, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(label("Actualizar", 13f, cGreen, true).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8))
            isClickable = true
            setOnClickListener {
                playlists = null
                playlistsError = null
                recentMedia = null
                recentTracks = null
                renderTab()
            }
        })
        col.addView(head, lp(b = 8))
        getSharedPreferences("sp_debug", MODE_PRIVATE).getString("last", null)?.let {
            col.addView(label("Último intento desde el auto: $it", 11f, cMuted).apply { setPadding(0, 0, 0, dp(10)) })
        }

        col.addView(spotifyDjCard(), lp(b = 16))

        val moodScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val moodLine = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        listOf(
            Triple("🕰  Nostalgia", intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#EA4C89")), "nostalgia 80s 90s"),
            Triple("⚡  Rock", intArrayOf(Color.parseColor("#6B7280"), Color.parseColor("#E11D48")), "rock clásico"),
            Triple("🚗  Para el auto", intArrayOf(Color.parseColor("#0EA5E9"), Color.parseColor("#2563EB")), "road trip"),
            Triple("🌙  Para dormir", intArrayOf(Color.parseColor("#1E3A8A"), Color.parseColor("#7C3AED")), "música para dormir"),
            Triple("🎉  Pop", intArrayOf(Color.parseColor("#EC4899"), Color.parseColor("#A855F7")), "pop hits")
        ).forEach { (title, colors, query) ->
            val chip = TextView(this).apply {
                text = title
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(13), dp(18), dp(13))
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors).apply { cornerRadius = dp(26).toFloat() }
                isClickable = true
                setOnClickListener { openMood(title.substringAfter("  "), colors[0], query) }
            }
            moodLine.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(10) })
        }
        moodScroll.addView(moodLine)
        col.addView(moodScroll, lp(b = 16))

        val searchCard = card()
        searchCard.addView(label("Buscar música", 17f, cText, true))
        searchCard.addView(label("Canciones, artistas, álbumes y playlists", 12f, cMuted).apply {
            setPadding(0, dp(3), 0, dp(10))
        })
        val searchLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val searchInput = EditText(this).apply {
            hint = "¿Qué quieres escuchar?"
            setHintTextColor(cMuted)
            setTextColor(cText)
            textSize = 14f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            background = rounded(cBg, 12, cLine)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            setText(spotifySearchQuery)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                    spotifySearchQuery = text.toString()
                    runSpotifySearch()
                    true
                } else false
            }
        }
        searchLine.addView(searchInput, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        searchLine.addView(button("Buscar") {
            spotifySearchQuery = searchInput.text.toString().trim()
            runSpotifySearch()
        }.apply { setPadding(dp(14), dp(11), dp(14), dp(11)) }, lp(w = ViewGroup.LayoutParams.WRAP_CONTENT, l = 8))
        searchCard.addView(searchLine)
        col.addView(searchCard, lp(b = 10))

        val filterScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            visibility = if (spotifySearchQuery.isBlank()) View.GONE else View.VISIBLE
        }
        val filterLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val filters = listOf("Álbumes" to "album", "Artistas" to "artist", "Playlists" to "playlist", "Canciones" to "track")
        filters.forEach { (title, value) ->
            val selected = spotifySearchFilter == value
            val chip = TextView(this).apply {
                text = title
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (selected) Color.WHITE else cText)
                gravity = Gravity.CENTER
                setPadding(dp(17), dp(10), dp(17), dp(10))
                background = rounded(if (selected) cGreen else cSurface, 24, if (selected) cGreen else cLine)
                isClickable = true
                setOnClickListener {
                    if (spotifySearchFilter != value) {
                        spotifySearchFilter = value
                        if (spotifySearchQuery.isNotBlank()) runSpotifySearch() else renderTab()
                    }
                }
            }
            filterLine.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = dp(8)
            })
        }
        filterScroll.addView(filterLine)
        col.addView(filterScroll, lp(b = 14))

        val searchResultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val found = spotifySearchResults
        if (spotifySearchLoading) searchResultsBox.addView(label("Buscando en Spotify…", 13f, cMuted).apply { setPadding(0, 0, 0, dp(10)) })
        else if (found != null) {
            searchResultsBox.addView(label("RESULTADOS", 11f, cGreen, true).apply { setPadding(0, 0, 0, dp(8)) })
            if (found.isEmpty()) searchResultsBox.addView(label("No encontramos resultados.", 13f, cMuted))
            found.forEach { searchResultsBox.addView(spotifyResultRow(it), lp(b = 7)) }
        } else if (spotifySearchError != null) {
            searchResultsBox.addView(label(spotifySearchError!!, 13f, cMuted).apply { setPadding(0, 0, 0, dp(10)) })
        }
        searchResultsBox.visibility = if (spotifySearchQuery.isBlank()) View.GONE else View.VISIBLE
        col.addView(searchResultsBox)

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                spotifySearchQuery = s?.toString().orEmpty()
                val hasQuery = spotifySearchQuery.isNotBlank()
                filterScroll.visibility = if (hasQuery) View.VISIBLE else View.GONE
                if (!hasQuery) {
                    spotifySearchResults = null
                    spotifySearchError = null
                    spotifySearchLoading = false
                    searchResultsBox.removeAllViews()
                    searchResultsBox.visibility = View.GONE
                } else {
                    searchResultsBox.visibility = View.VISIBLE
                }
            }
        })

        if (recentMedia == null && !recentMediaLoading && recentMediaError == null) loadRecentlyPlayedMedia()
        col.addView(label("PARA TI", 11f, cAccent, true).apply { letterSpacing = 0.14f; setPadding(0, dp(6), 0, 0) })
        col.addView(label("Continúa escuchando", 24f, cText, true).apply { setPadding(0, 0, 0, dp(12)) })
        when {
            recentMediaLoading -> col.addView(label("Cargando tus discos y playlists…", 13f, cMuted).apply { setPadding(0, 0, 0, dp(12)) })
            recentMediaError != null -> col.addView(label("No se pudieron cargar tus discos recientes. ${recentMediaError}", 12f, cMuted).apply { setPadding(0, 0, 0, dp(12)) })
            recentMedia.isNullOrEmpty() -> col.addView(label("Cuando escuches álbumes o playlists en Spotify, aparecerán aquí.", 13f, cMuted).apply { setPadding(0, 0, 0, dp(12)) })
            else -> {
                val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                recentMedia!!.take(10).forEach { item ->
                    line.addView(bigCoverCard(item), LinearLayout.LayoutParams(dp(190), dp(190)).apply { rightMargin = dp(12) })
                }
                hs.addView(line)
                col.addView(hs, lp(b = 20))
            }
        }

        if (source == "spotify") {
            val controls = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            controls.addView(ghostButton("⏮") { skipSpotify(false) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) })
            controls.addView(button(if (spotifyPlaying) "Ⅱ  Pausar" else "▶  Reanudar") { togglePlay() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f).apply { leftMargin = dp(5); rightMargin = dp(5) })
            controls.addView(ghostButton("⏭") { skipSpotify(true) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(5) })
            col.addView(controls, lp(b = 14))
        }

        if (recentTracks == null && !recentLoading && recentError == null) loadRecentlyPlayed()
        if (recentTracks != null && recentTracks!!.isNotEmpty()) {
            val qh = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val qt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            qt.addView(label("BASADO EN LO QUE MÁS ESCUCHAS", 11f, cAccent, true).apply { letterSpacing = 0.1f })
            qt.addView(label("Selección rápida", 24f, cText, true))
            qh.addView(qt, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            qh.addView(label("▶", 20f, cOnAccent, true).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.parseColor("#FDBA95"), 32)
                isClickable = true
                setOnClickListener { recentTracks!!.firstOrNull()?.let { playSpotifyItem(it) } }
            }, LinearLayout.LayoutParams(dp(56), dp(56)))
            col.addView(qh, lp(b = 12))
            recentTracks!!.take(8).chunked(2).forEach { pair ->
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                pair.forEachIndexed { index, item ->
                    line.addView(quickTrackTile(item), LinearLayout.LayoutParams(0, dp(76), 1f).apply {
                        if (index == 0) rightMargin = dp(6) else leftMargin = dp(6)
                    })
                }
                if (pair.size == 1) line.addView(View(this), LinearLayout.LayoutParams(0, dp(76), 1f).apply { leftMargin = dp(6) })
                col.addView(line, lp(b = 10))
            }
        } else if (recentLoading) {
            col.addView(label("Cargando lo que escuchaste recientemente…", 13f, cMuted).apply { setPadding(0, 0, 0, dp(10)) })
        } else if (recentError != null) {
            col.addView(label("Para ver tu historial, vuelve a conectar Spotify y acepta el permiso de actividad reciente.", 12f, cMuted).apply {
                setPadding(0, 0, 0, dp(10))
            })
        }

        val list = playlists
        val error = playlistsError
        when {
            list != null -> {
                if (list.isEmpty()) col.addView(label("No encontramos playlists en tu cuenta.", 14f, cMuted))
                else {
                    col.addView(label("TU BIBLIOTECA", 11f, cGreen, true).apply {
                        letterSpacing = 0.12f
                        setPadding(0, dp(4), 0, dp(12))
                    })
                    val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    list.chunked(2).forEach { pair ->
                        val line = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.TOP
                        }
                        pair.forEachIndexed { index, playlist ->
                            line.addView(playlistTile(playlist), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                if (index == 0) rightMargin = dp(7) else leftMargin = dp(7)
                            })
                        }
                        if (pair.size == 1) line.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { leftMargin = dp(7) })
                        grid.addView(line, lp(b = 14))
                    }
                    col.addView(grid)
                }
            }
            error != null -> col.addView(label(error, 14f, cMuted))
            else -> {
                col.addView(label("Cargando tus playlists…", 14f, cMuted))
                if (!playlistsLoading) loadPlaylists()
            }
        }
        return scroll(col)
    }

    private fun runSpotifySearch() {
        val q = spotifySearchQuery.trim()
        if (q.isEmpty()) {
            spotifySearchResults = null
            spotifySearchError = null
            renderTab()
            return
        }
        spotifySearchLoading = true
        spotifySearchError = null
        renderTab()
        Thread {
            try {
                spotifySearchResults = spotify.search(q, spotifySearchFilter)
                spotifySearchError = null
            } catch (e: Exception) {
                spotifySearchResults = null
                spotifySearchError = e.message ?: "No se pudo buscar en Spotify."
            }
            spotifySearchLoading = false
            runOnUiThread { if (tab == 2) renderTab() }
        }.start()
    }

    private fun loadRecentlyPlayedMedia() {
        recentMediaLoading = true
        Thread {
            try {
                recentMedia = spotify.recentlyPlayedMedia()
                recentMediaError = null
            } catch (e: Exception) {
                recentMedia = emptyList()
                recentMediaError = e.message ?: "Error al consultar Spotify"
            }
            recentMediaLoading = false
            runOnUiThread { if (tab == 2) renderTab() }
        }.start()
    }

    private fun openMood(title: String, color: Int, query: String) {
        moodTitle = title
        moodColor = color
        moodPlaylists = null
        moodTracks = null
        moodError = null
        renderTab()
        Thread {
            try {
                moodPlaylists = spotify.search(query, "playlist").take(10)
                moodTracks = spotify.search(query, "track").take(15)
            } catch (e: Exception) {
                moodError = e.message ?: "No se pudo buscar en Spotify."
            }
            runOnUiThread { if (tab == 2 && moodTitle == title) renderTab() }
        }.start()
    }

    /** Mood screen: coloured bar with back arrow, a playlist carousel and a song list. */
    private fun moodView(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(moodColor)
            setPadding(dp(16), dp(18), dp(16), dp(18))
        }
        bar.addView(label("←", 28f, Color.WHITE, true).apply {
            setPadding(0, 0, dp(18), 0)
            isClickable = true
            setOnClickListener { moodTitle = null; renderTab() }
        })
        bar.addView(label(moodTitle.orEmpty(), 30f, Color.WHITE, true))
        root.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val col = column()
        val err = moodError
        val pls = moodPlaylists
        val trs = moodTracks
        if (err != null) col.addView(label(err, 14f, cMuted))
        else if (pls == null || trs == null) col.addView(label("Buscando en Spotify…", 14f, cMuted))
        else {
            col.addView(label("Playlists", 26f, cText, true).apply { setPadding(0, dp(8), 0, dp(12)) })
            val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pls.forEach { p ->
                val item = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    isClickable = true
                    setOnClickListener { openSpotifyItem(p) }
                }
                val cover = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded(cSurface2, 22)
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, dp(22).toFloat()) }
                    }
                }
                item.addView(cover, LinearLayout.LayoutParams(dp(170), dp(170)))
                p.imageUrl?.let { loadImage(it, cover) }
                item.addView(label(p.name, 15f, cText, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, dp(8), 0, 0) })
                if (p.subtitle.isNotBlank()) item.addView(label(p.subtitle, 12f, cMuted).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                line.addView(item, LinearLayout.LayoutParams(dp(170), ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(14) })
            }
            hs.addView(line)
            col.addView(hs, lp(b = 24))

            col.addView(label("Canciones", 26f, cText, true).apply { setPadding(0, 0, 0, dp(10)) })
            trs.forEach { t ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(6), 0, dp(6))
                    isClickable = true
                    setOnClickListener { playSpotifyItem(t) }
                }
                val cv = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded(cSurface2, 10)
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat()) }
                    }
                }
                row.addView(cv, LinearLayout.LayoutParams(dp(58), dp(58)))
                t.imageUrl?.let { loadImage(it, cv) }
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0) }
                info.addView(label(t.name, 16f, cText).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                info.addView(label(t.subtitle, 13f, cMuted).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(label("•••", 14f, cMuted, true))
                col.addView(row)
            }
        }
        root.addView(col)
        return scroll(root)
    }

    /** Big cover card with the title over the picture, for the "Continúa escuchando" carousel. */
    private fun bigCoverCard(item: SpotifySearchItem): View {
        val box = FrameLayout(this).apply {
            background = rounded(cSurface2, 22)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) { outline.setRoundRect(0, 0, view.width, view.height, dp(22).toFloat()) }
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { openSpotifyItem(item) }
        }
        val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        box.addView(cover, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        item.imageUrl?.let { loadImage(it, cover) }
        val shade = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, Color.parseColor("#CC000000")))
        }
        box.addView(shade, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110), Gravity.BOTTOM))
        val txt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(14), dp(12)) }
        txt.addView(label(item.name, 17f, Color.WHITE, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        if (item.subtitle.isNotBlank()) txt.addView(label(item.subtitle, 13f, Color.parseColor("#D0D3D9")).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        box.addView(txt, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        return box
    }

    /** Compact track tile (cover + title + artist) for the "Selección rápida" grid. */
    private fun quickTrackTile(item: SpotifySearchItem): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ripple(rounded(Color.parseColor("#1B1F26"), 18))
            clipToOutline = true
            isClickable = true
            isFocusable = true
            setOnClickListener { playSpotifyItem(item) }
        }
        val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(cSurface2) }
        tile.addView(cover, LinearLayout.LayoutParams(dp(76), dp(76)))
        item.imageUrl?.let { loadImage(it, cover) }
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0) }
        info.addView(label(item.name, 14f, cText, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        info.addView(label(item.subtitle, 12f, cMuted).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        tile.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return tile
    }

    private fun recentMediaTile(item: SpotifySearchItem): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(7), dp(8), dp(7))
            background = ripple(rounded(Color.parseColor("#25282D"), 8))
            isClickable = true
            isFocusable = true
            setOnClickListener { openSpotifyItem(item) }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(cSurface2)
        }
        tile.addView(cover, LinearLayout.LayoutParams(dp(60), dp(60)))
        item.imageUrl?.let { loadImage(it, cover) }
        tile.addView(label(item.name, 12f, cText, true).apply {
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(8), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return tile
    }

    private fun loadRecentlyPlayed() {
        recentLoading = true
        Thread {
            try {
                recentTracks = spotify.recentlyPlayed()
                recentError = null
            } catch (e: Exception) {
                recentTracks = emptyList()
                recentError = e.message ?: "No se pudo cargar el historial."
            }
            recentLoading = false
            runOnUiThread { if (tab == 2) renderTab() }
        }.start()
    }

    private fun spotifyResultRow(item: SpotifySearchItem): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(12), dp(8))
            background = ripple(rounded(cSurface, 14, cLine))
            isClickable = true
            isFocusable = true
            setOnClickListener { openSpotifyItem(item) }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(cSurface2)
        }
        row.addView(cover, LinearLayout.LayoutParams(dp(52), dp(52)))
        item.imageUrl?.let { loadImage(it, cover) }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        info.addView(label(item.name, 14f, cText, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        val typeLabel = when (item.type) {
            "track" -> "Canción"
            "artist" -> "Artista"
            "album" -> "Álbum"
            else -> "Playlist"
        }
        info.addView(label(listOf(typeLabel, item.subtitle).filter { it.isNotBlank() }.joinToString(" · "), 12f, cMuted).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(label("▶", 16f, cGreen, true))
        return row
    }

    private fun openArtist(item: SpotifySearchItem) {
        spotifyDetail = item; spotifyDetailLoading = true; spotifyDetailError = null
        spotifyDetailTracks = emptyList(); spotifyDetailAlbums = emptyList(); spotifyArtistBio = ""
        spotifyArtistTop = emptyList(); spotifyArtistLatest = emptyList(); renderTab()
        Thread {
            try {
                val profile = spotify.artistProfile(item.id)
                spotifyArtistBio = profile.optJSONArray("genres")?.let { a -> (0 until a.length()).map { a.optString(it) }.joinToString(" · ") }.orEmpty().ifBlank { "Perfil del artista en Spotify" }
                val image = profile.optJSONArray("images")?.optJSONObject(0)?.optString("url")
                spotifyDetail = item.copy(imageUrl = image ?: item.imageUrl)
                spotifyArtistTop = spotify.artistTopTracks(item.id)
                spotifyArtistLatest = spotify.artistLatestReleases(item.id)
                runOnUiThread { if (tab == 2 && spotifyDetail?.id == item.id) renderTab() }
                spotifyDetailAlbums = spotify.artistAlbums(item.id)
            } catch (e: Exception) { spotifyDetailError = e.message ?: "No se pudo cargar el artista." }
            spotifyDetailLoading = false
            runOnUiThread { if (tab == 2) renderTab() }
        }.start()
    }

    private fun openAlbum(item: SpotifySearchItem) {
        spotifyDetail?.let { if (it.type == "artist" && it.id != item.id) spotifyDetailStack.add(it) }
        spotifyDetail = item; spotifyDetailLoading = true; spotifyDetailError = null; spotifyDetailTracks = emptyList(); renderTab()
        Thread {
            try { spotifyDetailTracks = spotify.albumTracks(item.id) }
            catch (e: Exception) { spotifyDetailError = e.message ?: "No se pudo cargar el álbum." }
            spotifyDetailLoading = false
            runOnUiThread { if (tab == 2) renderTab() }
        }.start()
    }

    private fun openSpotifyPlaylist(item: SpotifySearchItem) {
        spotifyDetail = item; spotifyDetailLoading = true; spotifyDetailError = null; spotifyDetailTracks = emptyList(); renderTab()
        Thread {
            try { spotifyDetailTracks = spotify.playlistTracks(item.id) }
            catch (e: Exception) { spotifyDetailError = e.message ?: "No se pudo cargar la playlist." }
            spotifyDetailLoading = false
            runOnUiThread { if (tab == 2) renderTab() }
        }.start()
    }

    /** Abre la pantalla del álbum, playlist o artista; una canción suena directo. */
    private fun openSpotifyItem(item: SpotifySearchItem) {
        if (spotifyDetail == null) spotifyDetailStack.clear()
        when (item.type) {
            "artist" -> openArtist(item)
            "album" -> openAlbum(item)
            "playlist" -> openSpotifyPlaylist(item)
            else -> playSpotifyItem(item)
        }
    }

    /** Toca una canción dentro de una playlist: sigue sonando la playlist desde esa canción. */
    private fun playTrackInContext(context: SpotifySearchItem, track: SpotifySearchItem) {
        Thread {
            val code = try { spotify.playContext(context.uri, track.uri) } catch (_: Exception) { 0 }
            runOnUiThread {
                if (code in 200..299) {
                    controller?.pause()
                    source = "spotify"; spotifyTitle = track.name; spotifyArtist = track.subtitle
                    spotifyImageUrl = track.imageUrl ?: context.imageUrl; spotifyPlaying = true
                    spotifyContextUri = context.uri; spotifyTrackUri = track.uri; spotifyProgress = 0
                    spotifyProgressAt = android.os.SystemClock.elapsedRealtime(); updateMini(); updateDetailControls()
                } else {
                    // Spotify dormido: se despierta con el álbum/playlist y luego salta a la canción elegida.
                    playSpotifyItem(context)
                    spotifyTitle = track.name; spotifyArtist = track.subtitle; spotifyTrackUri = track.uri; updateMini()
                    Thread {
                        for (i in 0 until 6) {
                            try { Thread.sleep(2000) } catch (_: InterruptedException) { }
                            val ok = try { spotify.playContext(context.uri, track.uri) in 200..299 } catch (_: Exception) { false }
                            if (ok) break
                        }
                    }.start()
                }
            }
        }.start()
    }

    private class MediaControls(val view: View, val shuffle: GlyphView, val play: PlayPauseView, val repeat: GlyphView)

    /** Bloque centrado: "N canciones" y debajo aleatorio · anterior · play/pausa · siguiente · repetir. */
    private fun mediaControls(count: Int, accent: Int, glyph: Int,
                              onShuffle: () -> Unit, onPrev: () -> Unit, onPlay: () -> Unit,
                              onNext: () -> Unit, onRepeat: () -> Unit): MediaControls {
        val block = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        if (count > 0) block.addView(label("$count canciones", 14f, cMuted).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(10)) })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun glyphBtn(kind: Int, desc: String, click: () -> Unit) = GlyphView(this, kind).apply {
            tint = cText; isClickable = true; isFocusable = true
            contentDescription = desc
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { click() }
        }
        val shuffle = glyphBtn(KIND_SHUFFLE, "Aleatorio", onShuffle)
        val prev = glyphBtn(KIND_PREV, "Canción anterior", onPrev)
        val play = PlayPauseView(this).apply {
            setColors(accent, glyph)
            isClickable = true; isFocusable = true
            contentDescription = "Reproducir o pausar"
            setOnClickListener { onPlay() }
        }
        val next = glyphBtn(KIND_NEXT, "Canción siguiente", onNext)
        val repeat = glyphBtn(KIND_REPEAT, "Repetir", onRepeat)
        row.addView(shuffle, LinearLayout.LayoutParams(dp(50), dp(50)))
        row.addView(prev, LinearLayout.LayoutParams(dp(50), dp(50)).apply { leftMargin = dp(14); rightMargin = dp(14) })
        row.addView(play, LinearLayout.LayoutParams(dp(72), dp(72)))
        row.addView(next, LinearLayout.LayoutParams(dp(50), dp(50)).apply { leftMargin = dp(14); rightMargin = dp(14) })
        row.addView(repeat, LinearLayout.LayoutParams(dp(50), dp(50)))
        block.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return MediaControls(block, shuffle, play, repeat)
    }

    private var detailRepeatBtn: GlyphView? = null

    /** Controles de Spotify para el álbum o playlist abierto. */
    private fun spotifyDetailControls(item: SpotifySearchItem): View {
        val c = mediaControls(spotifyDetailTracks.size, cGreen, Color.BLACK,
            onShuffle = {
                spotifyShuffle = !spotifyShuffle
                updateDetailControls()
                toast(if (spotifyShuffle) "Aleatorio activado" else "Aleatorio desactivado")
                Thread { try { spotify.setShuffle(spotifyShuffle) } catch (_: Exception) { } }.start()
            },
            onPrev = { spotifyStepInList(item, -1) },
            onPlay = {
                val isThis = source == "spotify" && spotifyContextUri == item.uri
                if (isThis) togglePlay()
                else {
                    val wantShuffle = spotifyShuffle
                    playSpotifyItem(item)
                    Thread { try { Thread.sleep(2500); spotify.setShuffle(wantShuffle) } catch (_: Exception) { } }.start()
                }
                spotifyPlaying = if (isThis) !spotifyPlaying else true
                updateDetailControls()
            },
            onNext = { spotifyStepInList(item, 1) },
            onRepeat = {
                val nextMode = when (spotifyRepeat) { "off" -> "context"; "context" -> "track"; else -> "off" }
                spotifyRepeat = nextMode
                updateDetailControls()
                toast(when (nextMode) { "context" -> "Repetir todo"; "track" -> "Repetir canción"; else -> "Repetir desactivado" })
                Thread { try { spotify.setRepeat(nextMode) } catch (_: Exception) { } }.start()
            })
        detailPlayBtn = c.play
        detailShuffleBtn = c.shuffle
        detailRepeatBtn = c.repeat
        detailUri = item.uri
        updateDetailControls()
        return c.view
    }

    /**
     * Anterior/siguiente dentro del álbum o playlist abierto: elige la canción de esta lista
     * y la toca con el álbum/playlist como contexto, así nunca salta a canciones de la cola o "radio".
     */
    /** Tarjeta del DJ de Spotify (playlist especial de Spotify; se inicia como contexto). */
    private fun spotifyDjCard(): View {
        val dj = SpotifySearchItem(SPOTIFY_DJ_ID, "DJ", "Tu DJ personal de Spotify", "spotify:playlist:$SPOTIFY_DJ_ID", "playlist", null)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ripple(rounded(Color.parseColor("#2A2A2A"), 16))
            setPadding(0, 0, dp(16), 0)
            clipToOutline = true
            isClickable = true; isFocusable = true
            contentDescription = "Iniciar DJ de Spotify"
            setOnClickListener {
                toast("Iniciando DJ…")
                playSpotifyItem(dj)
            }
        }
        val art = FrameLayout(this).apply { background = rounded(Color.parseColor("#1C5FD4"), 14) }
        art.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(7), Color.parseColor("#1ED760"))
            }
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER))
        art.addView(label("BETA", 8f, Color.WHITE, true).apply {
            background = rounded(Color.parseColor("#3B82F6"), 4); setPadding(dp(4), dp(1), dp(4), dp(1))
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply { topMargin = dp(6); rightMargin = dp(6) })
        art.addView(label("DJ", 10f, Color.WHITE, true), FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { leftMargin = dp(8); bottomMargin = dp(6) })
        card.addView(art, LinearLayout.LayoutParams(dp(84), dp(84)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(8), 0) }
        info.addView(label("DJ", 24f, cText, true))
        info.addView(label("Tu DJ personal de Spotify", 13f, cMuted))
        card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(label("▶", 22f, cGreen, true))
        return card
    }

    private fun spotifyStepInList(item: SpotifySearchItem, delta: Int) {
        val list = spotifyDetailTracks.filter { it.uri.startsWith("spotify:track:") }
        if (list.isEmpty()) { if (source == "spotify") skipSpotify(delta > 0) else toast("Primero dale play."); return }
        val idx = if (source == "spotify") list.indexOfFirst { it.uri == spotifyTrackUri } else -1
        val target = when {
            idx < 0 -> 0
            delta < 0 && currentSpotifyProgress() > 3500 -> idx            // como Spotify: primero vuelve al inicio
            spotifyShuffle && list.size > 1 -> list.indices.filter { it != idx }.random()
            idx + delta in list.indices -> idx + delta
            spotifyRepeat == "context" -> (idx + delta + list.size) % list.size
            delta > 0 -> { toast("Llegaste al final de la lista."); return }
            else -> 0
        }
        playTrackInContext(item, list[target])
    }

    private fun updateDetailControls() {
        detailShuffleBtn?.tint = if (spotifyShuffle) cGreen else cText
        detailRepeatBtn?.tint = if (spotifyRepeat != "off") cGreen else cText
        detailRepeatBtn?.badge = if (spotifyRepeat == "track") "1" else null
        detailPlayBtn?.playing = source == "spotify" && spotifyPlaying && spotifyContextUri == detailUri && detailUri.isNotEmpty()
    }

    private fun spotifyReleaseDate(date: String): String {
        val months = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
        val parts = date.split("-")
        return try {
            when (parts.size) {
                3 -> "${parts[2].trimStart('0')} ${months[parts[1].toInt() - 1]} ${parts[0]}"
                2 -> "${months[parts[1].toInt() - 1]} ${parts[0]}"
                else -> date
            }
        } catch (_: Exception) { date }
    }

    private fun spotifyIsNew(date: String): Boolean = try {
        val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(date)
        d != null && System.currentTimeMillis() - d.time < 60L * 24 * 3600 * 1000
    } catch (_: Exception) { false }

    private fun spotifyDetailView(): View {
        val item = spotifyDetail ?: return spotifyView()
        val col = column()
        col.setPadding(dp(16), 0, dp(16), dp(16)); col.clipToPadding = false
        col.addView(rmPlaylistHero(item.imageUrl))
        col.addView(label(when (item.type) { "artist" -> "ARTISTA"; "playlist" -> "PLAYLIST"; else -> "ÁLBUM" }, 10f, cGreen, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4)) })
        col.addView(label(item.name, 25f, cText, true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
        if (item.type != "artist" && item.subtitle.isNotBlank())
            col.addView(label(item.subtitle, 14f, cMuted).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(0, dp(6), 0, 0) })
        col.addView(View(this), lp(b = 14))
        if (item.type == "artist") {
            if (spotifyArtistBio.isNotBlank()) col.addView(label(spotifyArtistBio, 13f, cMuted).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; setPadding(0, 0, 0, dp(14)) })
            col.addView(button("▶  Reproducir artista") { playSpotifyItem(item) }, lp(b = 16))
            if (spotifyArtistTop.isNotEmpty()) {
                col.addView(label("Populares", 19f, cText, true).apply { setPadding(0, 0, 0, dp(8)) })
                spotifyArtistTop.take(5).forEachIndexed { index, track ->
                    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(8)); background = ripple(rounded(cSurface, 12)); isClickable = true; setOnClickListener { playSpotifyItem(track) } }
                    row.addView(label("${index + 1}", 13f, cMuted), LinearLayout.LayoutParams(dp(24), ViewGroup.LayoutParams.WRAP_CONTENT))
                    val cv = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(cSurface2) }
                    row.addView(cv, LinearLayout.LayoutParams(dp(44), dp(44)))
                    track.imageUrl?.let { loadImage(it, cv) }
                    row.addView(label(track.name, 14f, cText, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(dp(12), 0, dp(8), 0) },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    row.addView(label("▶", 14f, cGreen, true)); col.addView(row, lp(b = 5))
                }
                col.addView(View(this), lp(b = 12))
            }
            if (spotifyArtistLatest.isNotEmpty()) {
                col.addView(label("Últimos lanzamientos", 19f, cText, true).apply { setPadding(0, 0, 0, dp(10)) })
                val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                spotifyArtistLatest.forEach { (rel, date) ->
                    val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; isClickable = true; setOnClickListener { openAlbum(rel) } }
                    val frame = FrameLayout(this)
                    val cv = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(cSurface2, 14); clipToOutline = true }
                    frame.addView(cv, FrameLayout.LayoutParams(-1, -1))
                    rel.imageUrl?.let { loadImage(it, cv) }
                    if (spotifyIsNew(date)) frame.addView(label("NUEVO", 10f, Color.BLACK, true).apply {
                        background = rounded(cGreen, 8); setPadding(dp(7), dp(3), dp(7), dp(3))
                    }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { leftMargin = dp(8); topMargin = dp(8) })
                    cell.addView(frame, LinearLayout.LayoutParams(dp(140), dp(140)))
                    cell.addView(label(rel.name, 14f, cText, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, dp(8), 0, 0) })
                    cell.addView(label("${rel.subtitle} · ${spotifyReleaseDate(date)}", 12f, cMuted).apply { maxLines = 1 })
                    line.addView(cell, LinearLayout.LayoutParams(dp(140), ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(12) })
                }
                hs.addView(line)
                col.addView(hs, lp(b = 18))
            }
            col.addView(label("Discografía", 19f, cText, true).apply { setPadding(0, 0, 0, dp(8)) })
            spotifyDetailAlbums.forEach { col.addView(spotifyResultRow(it), lp(b = 7)) }
        } else {
            val isPlaylist = item.type == "playlist"
            col.addView(spotifyDetailControls(item), lp(b = 12))
            col.addView(label("Canciones", 19f, cText, true).apply { setPadding(0, 0, 0, dp(8)) })
            spotifyDetailTracks.forEachIndexed { index, track ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(10), dp(10), dp(10)); background = ripple(rounded(cSurface, 12)); isClickable = true
                    setOnClickListener { playTrackInContext(item, track) } }
                row.addView(label("${index + 1}", 12f, cMuted), LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT))
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                info.addView(label(track.name, 14f, cText, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                if (isPlaylist && track.subtitle.isNotBlank()) info.addView(label(track.subtitle, 12f, cMuted).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(label("▶", 14f, cGreen, true)); col.addView(row, lp(b = 5))
            }
        }
        if (spotifyDetailLoading) col.addView(label("Cargando información de Spotify…", 13f, cMuted))
        spotifyDetailError?.let { col.addView(label(it, 13f, cMuted)) }
        return scroll(col)
    }

    private fun currentSpotifyProgress(): Int {
        if (!spotifyPlaying) return spotifyProgress
        val elapsed = (android.os.SystemClock.elapsedRealtime() - spotifyProgressAt).toInt()
        val value = spotifyProgress + elapsed
        return if (spotifyDuration > 0) value.coerceAtMost(spotifyDuration) else value
    }


    // ---------- Radio player (full screen) ----------

    private fun openRadioPlayer() {
        val station = Stations.byId(currentRadioId) ?: return
        rpOpen = true
        headerView?.visibility = View.GONE
        tabsView?.visibility = View.GONE
        miniBar.visibility = View.GONE
        body.removeAllViews()
        body.addView(buildRadioPlayer(station))
        startRpTicker()
    }

    private fun closeRadioPlayer() {
        rpOpen = false
        npHandler.removeCallbacksAndMessages(null)
        rpPlay = null
        rpFav = null
        headerView?.visibility = View.VISIBLE
        tabsView?.visibility = View.VISIBLE
        updateMini()
        renderTab()
    }

    private fun startRpTicker() {
        npHandler.removeCallbacksAndMessages(null)
        val tick = object : Runnable {
            override fun run() {
                if (!rpOpen) return
                val c = controller
                rpPlay?.playing = c != null && (c.isPlaying || (c.playWhenReady && c.playbackState == Player.STATE_BUFFERING))
                npHandler.postDelayed(this, 500)
            }
        }
        npHandler.post(tick)
    }

    private fun stepStation(delta: Int) {
        val favorites = Favorites.all(this)
        val favList = Stations.all.filter { it.id in favorites }
        val list = if (radioFromFavs && favList.size > 1) favList else Stations.all
        val index = list.indexOfFirst { it.id == currentRadioId }
        if (index < 0) return
        val next = list[(index + delta + list.size) % list.size]
        playStation(next, radioFromFavs)
        body.removeAllViews()
        body.addView(buildRadioPlayer(next))
        miniBar.visibility = View.GONE
        startRpTicker()
    }

    private fun buildRadioPlayer(station: Station): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), dp(16))
            setBackgroundColor(cBg)
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(GlyphView(this, KIND_DOWN).apply {
            tint = cText; isClickable = true; isFocusable = true
            setOnClickListener { closeRadioPlayer() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        top.addView(label("Radio en vivo", 14f, cText, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(View(this), LinearLayout.LayoutParams(dp(44), dp(44)))
        root.addView(top, lp(b = 12))

        root.addView(label(station.name, 24f, cText, true).apply {
            gravity = Gravity.CENTER; maxLines = 2; setPadding(0, dp(4), 0, dp(16))
        })

        val size = resources.displayMetrics.widthPixels - dp(48)
        val logoBox = FrameLayout(this)
        val badge = label(station.initials, 56f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(badgeColor(station.id), 20)
        }
        val logo = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(20).toFloat())
                }
            }
            visibility = View.GONE
        }
        logoBox.addView(badge, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        logoBox.addView(logo, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        loadLogo(station, logo)
        root.addView(logoBox, LinearLayout.LayoutParams(size, size).apply { gravity = Gravity.CENTER_HORIZONTAL })

        val chip = label(station.detail, 13f, cText, true).apply {
            gravity = Gravity.CENTER
            background = rounded(cSurface2, 18)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        root.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(16)
        })

        val audio = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val volume = SeekBar(this).apply {
            max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
            progress = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            progressTintList = ColorStateList.valueOf(cText)
            thumbTintList = ColorStateList.valueOf(cText)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, value, 0)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        val volRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        volRow.addView(label("🔈", 18f, cMuted), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        volRow.addView(volume, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(8), 0, dp(8), 0) })
        volRow.addView(label("🔊", 18f, cMuted), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(volRow, lp(t = 20))

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val prev = GlyphView(this, KIND_PREV).apply {
            tint = cText; isClickable = true; isFocusable = true
            setOnClickListener { stepStation(-1) }
        }
        val play = PlayPauseView(this).apply {
            isClickable = true; isFocusable = true
            setOnClickListener { togglePlay() }
        }
        rpPlay = play
        val next = GlyphView(this, KIND_NEXT).apply {
            tint = cText; isClickable = true; isFocusable = true
            setOnClickListener { stepStation(1) }
        }
        controls.addView(prev, LinearLayout.LayoutParams(0, dp(56), 1f))
        controls.addView(play, LinearLayout.LayoutParams(dp(84), dp(84)).apply { setMargins(dp(8), 0, dp(8), 0) })
        controls.addView(next, LinearLayout.LayoutParams(0, dp(56), 1f))
        root.addView(controls, lp(t = 20))

        val fav = label("", 16f, cAccent, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(12), dp(28), dp(12))
            isClickable = true; isFocusable = true
        }
        fun paintFav() {
            val on = Favorites.isFavorite(this, station.id)
            fav.text = if (on) "★  Favorito" else "☆  Agregar a favoritos"
            fav.background = rounded(if (on) Color.parseColor("#2A2110") else cBg, 28, cAccent)
        }
        paintFav()
        fav.setOnClickListener { Favorites.toggle(this, station.id); paintFav() }
        rpFav = fav
        root.addView(fav, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(24)
        })
        return scroll(root)
    }

    // ---------- RoadMusic player (full screen) ----------

    private fun openRoadMusicPlayer() {
        if (source != "roadmusic") return
        rmPlayerOpen = true
        headerView?.visibility = View.GONE
        tabsView?.visibility = View.GONE
        miniBar.visibility = View.GONE
        body.removeAllViews()
        body.addView(buildRoadMusicPlayer())
        rmPlayerUpdate()
        startRmPlayerTicker()
    }

    private fun closeRoadMusicPlayer() {
        rmPlayerOpen = false
        rmPlayerHandler.removeCallbacksAndMessages(null)
        headerView?.visibility = View.VISIBLE
        tabsView?.visibility = View.VISIBLE
        rmPlayerCover = null
        rmPlayerTitle = null
        rmPlayerArtist = null
        rmPlayerHeart = null
        rmPlayerSeek = null
        rmPlayerElapsed = null
        rmPlayerTotal = null
        rmPlayerPlay = null
        rmPlayerShuffle = null
        rmPlayerRepeat = null
        updateMini()
        renderTab()
    }

    private fun startRmPlayerTicker() {
        rmPlayerHandler.removeCallbacksAndMessages(null)
        val tick = object : Runnable {
            override fun run() {
                if (!rmPlayerOpen) return
                rmPlayerUpdateProgress()
                rmPlayerHandler.postDelayed(this, 500)
            }
        }
        rmPlayerHandler.post(tick)
    }

    private fun buildRoadMusicPlayer(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#38234F"), Color.parseColor("#24172F"), cBg)
            )
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(GlyphView(this, KIND_DOWN).apply {
            tint = cText
            isClickable = true
            isFocusable = true
            contentDescription = "Cerrar reproductor"
            setOnClickListener { closeRoadMusicPlayer() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        val topTitle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        topTitle.addView(label("REPRODUCIENDO DESDE", 11f, cMuted, true).apply { gravity = Gravity.CENTER })
        topTitle.addView(label("RoadMusic", 15f, cText, true).apply { gravity = Gravity.CENTER })
        top.addView(topTitle, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(View(this), LinearLayout.LayoutParams(dp(44), dp(44)))
        root.addView(top, lp(b = 14))

        val coverSize = minOf(resources.displayMetrics.widthPixels - dp(44), dp(370))
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(cSurface2)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }
        }
        rmPlayerCover = cover
        root.addView(cover, LinearLayout.LayoutParams(coverSize, coverSize).apply { gravity = Gravity.CENTER_HORIZONTAL })

        rmPlayerTitle = label("Reproduciendo", 22f, cText, true).apply {
            setPadding(0, dp(22), 0, dp(2))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        rmPlayerArtist = label("RoadMusic", 15f, cMuted).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        root.addView(rmPlayerTitle)
        root.addView(rmPlayerArtist)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(2))
        }
        val heart = GlyphView(this, KIND_HEART).apply {
            tint = cText
            isClickable = true
            isFocusable = true
            contentDescription = "Guardar en favoritos"
            setOnClickListener {
                val track = roadMusicCurrentTrack ?: return@setOnClickListener
                rmLibrary.rememberTrack(track)
                val save = !rmLibrary.isFavorite(track.id)
                rmLibrary.setFavorite(track.id, save)
                rmPlayerHeart?.filled = save
                rmPlayerHeart?.tint = if (save) rmAccent else cText
                rmRefresh()
            }
        }
        rmPlayerHeart = heart
        val add = label("⊞", 27f, cText, true).apply {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            contentDescription = "Agregar a playlist"
            setOnClickListener { roadMusicCurrentTrack?.let { rmAddToPlaylistDialog(it) } }
        }
        val shuffle = GlyphView(this, KIND_SHUFFLE).apply {
            tint = cText
            isClickable = true
            isFocusable = true
            contentDescription = "Reproducción aleatoria"
            setOnClickListener {
                rmPlayerShuffleEnabled = !rmPlayerShuffleEnabled
                controller?.shuffleModeEnabled = rmPlayerShuffleEnabled
                rmPlayerShuffle?.tint = if (rmPlayerShuffleEnabled) rmAccent else cText
            }
        }
        rmPlayerShuffle = shuffle
        val repeat = GlyphView(this, KIND_REPEAT).apply {
            tint = cText
            isClickable = true
            isFocusable = true
            contentDescription = "Repetir canción"
            setOnClickListener {
                rmPlayerRepeatOne = !rmPlayerRepeatOne
                controller?.repeatMode = if (rmPlayerRepeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                rmPlayerRepeat?.tint = if (rmPlayerRepeatOne) rmAccent else cText
            }
        }
        rmPlayerRepeat = repeat
        val queue = label("≡+", 22f, cText, true).apply {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            contentDescription = "Ver lista de reproducción"
            setOnClickListener {
                val names = rmQueue.map { it.title }.toTypedArray()
                if (names.isEmpty()) toast("No hay canciones en la lista.")
                else AlertDialog.Builder(this@MainActivity).setTitle("A continuación").setItems(names) { _, index ->
                    if (index in rmQueue.indices) {
                        rmQueueIndex = index
                        rmStartTrack(rmQueue[index])
                    }
                }.show()
            }
        }
        listOf<View>(heart, add, shuffle, repeat, queue).forEach { action ->
            actions.addView(action, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        root.addView(actions, lp(t = 4))

        val seek = SeekBar(this).apply {
            progressTintList = ColorStateList.valueOf(rmAccent)
            thumbTintList = ColorStateList.valueOf(rmAccent)
            setPadding(0, dp(8), 0, dp(2))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) rmPlayerElapsed?.text = formatTime(value)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) { rmPlayerSeeking = true }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val value = seekBar?.progress ?: 0
                    rmPlayerSeeking = false
                    controller?.seekTo(value.toLong())
                    rmPlayerElapsed?.text = formatTime(value)
                }
            })
        }
        rmPlayerSeek = seek
        root.addView(seek, lp(t = 8))
        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rmPlayerElapsed = label("0:00", 12f, cMuted)
        rmPlayerTotal = label("0:00", 12f, cMuted)
        times.addView(rmPlayerElapsed, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        times.addView(rmPlayerTotal)
        root.addView(times)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(22), 0, dp(10))
        }
        val previous = GlyphView(this, KIND_PREV).apply {
            tint = cText
            isClickable = true
            isFocusable = true
            contentDescription = "Canción anterior"
            setOnClickListener { rmStepTrack(-1) }
        }
        val play = PlayPauseView(this).apply {
            setColors(rmAccent, Color.WHITE)
            isClickable = true
            isFocusable = true
            setOnClickListener { togglePlay() }
        }
        rmPlayerPlay = play
        val next = GlyphView(this, KIND_NEXT).apply {
            tint = cText
            isClickable = true
            isFocusable = true
            contentDescription = "Canción siguiente"
            setOnClickListener { rmStepTrack(1) }
        }
        controls.addView(previous, LinearLayout.LayoutParams(0, dp(60), 1f))
        controls.addView(play, LinearLayout.LayoutParams(dp(82), dp(82)).apply { setMargins(dp(12), 0, dp(12), 0) })
        controls.addView(next, LinearLayout.LayoutParams(0, dp(60), 1f))
        root.addView(controls)
        return scroll(root)
    }

    private fun rmPlayerUpdate() {
        if (!rmPlayerOpen) return
        val c = controller
        val metadata = c?.currentMediaItem?.mediaMetadata
        val track = roadMusicCurrentTrack
        val title = metadata?.title?.toString()?.takeIf { it.isNotBlank() } ?: track?.title ?: "Reproduciendo"
        val artist = metadata?.artist?.toString()?.takeIf { it.isNotBlank() } ?: track?.artist ?: "RoadMusic"
        rmPlayerTitle?.text = title
        rmPlayerArtist?.text = artist
        val artwork = metadata?.artworkUri?.toString()?.takeIf { it.isNotBlank() } ?: track?.artworkUrl
        rmPlayerCover?.let { cover ->
            if (artwork.isNullOrBlank()) {
                cover.tag = null
                cover.setImageDrawable(null)
            } else if (cover.tag != artwork) {
                loadImage(artwork, cover)
            }
        }
        val saved = track?.let { rmLibrary.isFavorite(it.id) } == true
        rmPlayerHeart?.filled = saved
        rmPlayerHeart?.tint = if (saved) rmAccent else cText
        rmPlayerShuffle?.tint = if (rmPlayerShuffleEnabled) rmAccent else cText
        rmPlayerRepeat?.tint = if (rmPlayerRepeatOne) rmAccent else cText
        rmPlayerPlay?.playing = c?.isPlaying == true ||
            (c?.playWhenReady == true && c.playbackState == Player.STATE_BUFFERING)
        rmPlayerUpdateProgress()
    }

    private fun rmPlayerUpdateProgress() {
        val c = controller ?: return
        val seek = rmPlayerSeek ?: return
        val duration = c.duration.takeIf { it > 0L && it != androidx.media3.common.C.TIME_UNSET } ?: 0L
        val position = c.currentPosition.coerceAtLeast(0L)
        val max = duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
        if (!rmPlayerSeeking) {
            seek.max = max
            seek.progress = position.coerceAtMost(max.toLong()).toInt()
            rmPlayerElapsed?.text = formatTime(position.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        }
        rmPlayerTotal?.text = if (duration > 0L) formatTime(duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) else "0:00"
    }

    private fun openSpotifyPlayer() {
        npOpen = true
        headerView?.visibility = View.GONE
        tabsView?.visibility = View.GONE
        miniBar.visibility = View.GONE
        body.removeAllViews()
        body.addView(buildNowPlaying())
        npUpdate()
        refreshSpotifyPlayback()
        startSpotifyPolling()
        startNpTicker()
    }

    private fun closeSpotifyPlayer() {
        npOpen = false
        npHandler.removeCallbacksAndMessages(null)
        playerHandler.removeCallbacksAndMessages(null)
        playerPolling = false
        headerView?.visibility = View.VISIBLE
        tabsView?.visibility = View.VISIBLE
        npCover = null; npTitle = null; npArtist = null; npContext = null; npContextName = null
        npHeart = null; npSeek = null; npElapsed = null; npTotal = null; npPlay = null; npShuffle = null; npRepeat = null; npRoot = null
        updateMini()
        renderTab()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Retrocede paso a paso hasta el inicio (Radios); recién ahí sale de la app.
        when {
            rmPlayerOpen -> closeRoadMusicPlayer()
            npOpen -> closeSpotifyPlayer()
            rpOpen -> closeRadioPlayer()
            tab == 2 && spotifyDetail != null -> {
                val prev = spotifyDetailStack.removeLastOrNull()
                if (prev != null) openArtist(prev) else { spotifyDetail = null; renderTab() }
            }
            tab == 2 && moodTitle != null -> { moodTitle = null; renderTab() }
            tab == 2 && spotifySearchQuery.isNotBlank() -> {
                spotifySearchQuery = ""; spotifySearchResults = null; spotifySearchError = null; renderTab()
            }
            tab == 3 && rmRemotePlaylist != null -> {
                rmRemotePlaylist = null; rmRemotePlaylistDetails = null
                if (rmQuery.isBlank()) rmSection = 0
                renderTab()
            }
            tab == 3 && rmSection == 4 -> { rmSpCollection = null; rmSection = 0; renderTab() }
            tab == 3 && rmPlaylist != null -> { rmPlaylist = null; renderTab() }
            tab == 3 && rmSection != 0 -> { rmSection = 0; renderTab() }
            tab != 1 -> selectTab(1)
            else -> super.onBackPressed()
        }
    }

    private fun startNpTicker() {
        npHandler.removeCallbacksAndMessages(null)
        val tick = object : Runnable {
            override fun run() {
                if (!npOpen) return
                npUpdateProgress()
                npApplyBackground()
                npHandler.postDelayed(this, 1000)
            }
        }
        npHandler.post(tick)
    }

    private fun npUpdateProgress() {
        val seek = npSeek ?: return
        val progress = currentSpotifyProgress()
        if (!npSeeking) {
            seek.max = maxOf(spotifyDuration, 1)
            seek.progress = progress.coerceIn(0, seek.max)
            npElapsed?.text = formatTime(progress)
        }
        npTotal?.text = formatTime(spotifyDuration)
    }

    /** Tints the screen with the average colour of the cover, like Spotify does. */
    private fun npApplyBackground() {
        val url = spotifyImageUrl ?: return
        if (url == npColorUrl) return
        val bitmap = images.get(url) ?: return
        npColorUrl = url
        val pixel = Bitmap.createScaledBitmap(bitmap, 1, 1, true).getPixel(0, 0)
        val tint = Color.rgb((Color.red(pixel) * 0.55f).toInt(), (Color.green(pixel) * 0.55f).toInt(), (Color.blue(pixel) * 0.55f).toInt())
        npRoot?.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tint, cBg))
    }

    private fun npUpdate() {
        if (!npOpen) return
        npTitle?.text = spotifyTitle.ifBlank { "Reproduciendo" }
        npArtist?.text = spotifyArtist.ifBlank { "Spotify" }
        val typeName = when (spotifyContextType) {
            "album" -> "Álbum"
            "playlist" -> "Playlist"
            "artist" -> "Artista"
            else -> ""
        }
        npContext?.text = if (typeName.isNotEmpty()) "Reproduciendo desde $typeName" else "Reproduciendo"
        npContextName?.text = spotifyContextName
        npContextName?.visibility = if (spotifyContextName.isBlank()) View.GONE else View.VISIBLE
        npPlay?.playing = spotifyPlaying
        npShuffle?.tint = if (spotifyShuffle) cGreen else cText
        npRepeat?.tint = if (spotifyRepeat != "off") cGreen else cText
        npRepeat?.badge = if (spotifyRepeat == "track") "1" else null
        npHeart?.filled = spotifyTrackSaved
        npHeart?.tint = if (spotifyTrackSaved) cGreen else cText
        npCover?.let { cover -> spotifyImageUrl?.let { url -> if (cover.tag != url) loadImage(url, cover) } }
        npUpdateProgress()
    }

    private fun buildNowPlaying(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), dp(16))
        }
        // Contenedor: el reproductor se desplaza y las pestañas Siguiente/Letra/Similares quedan fijas abajo.
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cBg)
        }
        npRoot = container
        npColorUrl = null

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val back = GlyphView(this, KIND_DOWN).apply {
            tint = cText
            isClickable = true
            isFocusable = true
            setOnClickListener { closeSpotifyPlayer() }
        }
        top.addView(back, LinearLayout.LayoutParams(dp(44), dp(44)))
        val topText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        npContext = label("Reproduciendo", 12f, cMuted).apply { gravity = Gravity.CENTER }
        npContextName = label("", 14f, cText, true).apply { gravity = Gravity.CENTER; setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
        topText.addView(npContext)
        topText.addView(npContextName)
        top.addView(topText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val more = GlyphView(this, KIND_MORE).apply {
            tint = cText; isClickable = true; isFocusable = true
            contentDescription = "Más opciones"
            setOnClickListener { showNowPlayingMenu(this) }
        }
        top.addView(more, LinearLayout.LayoutParams(dp(44), dp(44)))
        root.addView(top, lp(b = 16))

        val size = resources.displayMetrics.widthPixels - dp(48)
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(cSurface2)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat())
                }
            }
        }
        npCover = cover
        root.addView(cover, LinearLayout.LayoutParams(size, size).apply { gravity = Gravity.CENTER_HORIZONTAL })

        npTitle = label("", 24f, cText, true).apply { setPadding(0, dp(26), 0, dp(2)); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
        npArtist = label("", 16f, cMuted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
        val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(npTitle)
        titleCol.addView(npArtist)
        titleRow.addView(titleCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val heart = GlyphView(this, KIND_HEART).apply {
            isClickable = true; isFocusable = true
            contentDescription = "Me gusta"
            setOnClickListener { toggleTrackSaved() }
        }
        npHeart = heart
        titleRow.addView(heart, LinearLayout.LayoutParams(dp(48), dp(48)).apply { topMargin = dp(20) })
        root.addView(titleRow)

        val seek = SeekBar(this).apply {
            progressTintList = ColorStateList.valueOf(cText)
            thumbTintList = ColorStateList.valueOf(cText)
            setPadding(0, dp(14), 0, dp(4))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) npElapsed?.text = formatTime(value)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) { npSeeking = true }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val value = seekBar?.progress ?: 0
                    npSeeking = false
                    spotifyProgress = value
                    spotifyProgressAt = android.os.SystemClock.elapsedRealtime()
                    Thread { spotify.seek(value) }.start()
                }
            })
        }
        npSeek = seek
        root.addView(seek, lp(t = 6))
        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        npElapsed = label("0:00", 12f, cMuted)
        npTotal = label("0:00", 12f, cMuted)
        times.addView(npElapsed, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        times.addView(npTotal)
        root.addView(times)

        val links = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(16), 0, 0) }
        links.addView(npLinkButton("Artista", KIND_PERSON) { goToCurrentArtist() }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { rightMargin = dp(5) })
        links.addView(npLinkButton("Álbum", KIND_DISC) { goToCurrentAlbum() }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { leftMargin = dp(5); rightMargin = dp(5) })
        links.addView(npLinkButton("Mix ✨", KIND_SHUFFLE) { startSpotifyMix() }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { leftMargin = dp(5) })
        root.addView(links)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(22), 0, dp(10))
        }
        val shuffle = GlyphView(this, KIND_SHUFFLE).apply {
            isClickable = true; isFocusable = true
            setOnClickListener {
                Thread {
                    val code = spotify.setShuffle(!spotifyShuffle)
                    runOnUiThread {
                        if (code in 200..299) { spotifyShuffle = !spotifyShuffle; npUpdate() } else toast("No se pudo cambiar aleatorio.")
                    }
                }.start()
            }
        }
        val prev = GlyphView(this, KIND_PREV).apply {
            tint = cText; isClickable = true; isFocusable = true
            setOnClickListener { skipSpotify(false) }
        }
        val play = PlayPauseView(this).apply {
            setColors(Color.WHITE, Color.BLACK)
            isClickable = true; isFocusable = true
            setOnClickListener { togglePlay() }
        }
        npPlay = play
        val next = GlyphView(this, KIND_NEXT).apply {
            tint = cText; isClickable = true; isFocusable = true
            setOnClickListener { skipSpotify(true) }
        }
        val repeat = GlyphView(this, KIND_REPEAT).apply {
            isClickable = true; isFocusable = true
            setOnClickListener {
                val nextMode = when (spotifyRepeat) { "off" -> "context"; "context" -> "track"; else -> "off" }
                Thread {
                    val code = spotify.setRepeat(nextMode)
                    runOnUiThread {
                        if (code in 200..299) { spotifyRepeat = nextMode; npUpdate() } else toast("No se pudo cambiar repetición.")
                    }
                }.start()
            }
        }
        npShuffle = shuffle
        npRepeat = repeat
        controls.addView(shuffle, LinearLayout.LayoutParams(0, dp(48), 1f))
        controls.addView(prev, LinearLayout.LayoutParams(0, dp(52), 1f))
        controls.addView(play, LinearLayout.LayoutParams(dp(76), dp(76)).apply { setMargins(dp(6), 0, dp(6), 0) })
        controls.addView(next, LinearLayout.LayoutParams(0, dp(52), 1f))
        controls.addView(repeat, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(controls)
        container.addView(scroll(root), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        container.addView(npExtrasTabs())
        return container
    }

    // ---------- Siguiente / Letra / Similares (como Nuvox) ----------

    private val npExtrasNames = listOf("SIGUIENTE", "LETRA", "SIMILARES")
    private val lyricsCache = HashMap<String, Pair<List<LyricLine>, List<String>>?>()
    private val similarCache = HashMap<String, List<SpotifySearchItem>>()
    private val playlistsCache = HashMap<String, List<SpotifySearchItem>>()
    private val versionsCache = HashMap<String, List<SpotifySearchItem>>()
    private var extrasDialog: android.app.Dialog? = null
    private val extrasHandler = Handler(Looper.getMainLooper())

    /** Barra fija al pie del reproductor: siempre visible, letra grande para el auto. */
    private fun npExtrasTabs(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(cSurface)
            setPadding(dp(8), 0, dp(8), 0)
        }
        npExtrasNames.forEachIndexed { i, name ->
            bar.addView(label(name, 15f, cText, true).apply {
                gravity = Gravity.CENTER
                letterSpacing = 0.06f
                background = ripple(GradientDrawable().apply { setColor(Color.TRANSPARENT) })
                isClickable = true; isFocusable = true
                setOnClickListener { openExtrasSheet(i) }
            }, LinearLayout.LayoutParams(0, dp(58), 1f))
        }
        return bar
    }

    /** Arma un mix con canciones parecidas a la que suena y lo reproduce en Spotify. */
    private fun startSpotifyMix() {
        val title = spotifyTitle
        val artist = spotifyArtistMain.ifBlank { spotifyArtist.substringBefore(",") }
        val seed = spotifyTrackUri
        if (title.isBlank() || artist.isBlank() || !seed.startsWith("spotify:track:")) {
            toast("Pon una canción de Spotify para armar un mix.")
            return
        }
        toast("Armando un mix con \"$title\"…")
        Thread {
            val tracks = runCatching { spotify.similarTracks(title, artist, 25) }.getOrDefault(emptyList())
            similarCache[seed] = tracks
            val code = if (tracks.isEmpty()) -1 else spotify.playUris(listOf(seed) + tracks.map { it.uri }.filter { it != seed })
            runOnUiThread {
                when {
                    tracks.isEmpty() -> toast("No encontré canciones parecidas. Prueba con otra.")
                    code in 200..299 -> { toast("Mix listo: ${tracks.size} canciones parecidas."); refreshSpotifyPlayback() }
                    code == 404 -> toast("Spotify no está activo. Pon play y vuelve a intentar.")
                    else -> toast("No se pudo iniciar el mix (código $code).")
                }
            }
        }.start()
    }

    private fun openExtrasSheet(startTab: Int) {
        extrasDialog?.dismiss()
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(cSurface)
                cornerRadii = floatArrayOf(dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), dp(22).toFloat(), 0f, 0f, 0f, 0f)
            }
            setPadding(0, dp(10), 0, 0)
        }
        // Que el final de la hoja no quede escondido detrás de la barra del celular.
        sheet.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, dp(10), 0, insets.systemWindowInsetBottom)
            insets
        }
        sheet.addView(View(this).apply { background = rounded(cMuted, 3) },
            LinearLayout.LayoutParams(dp(44), dp(5)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) })

        // Cabecera: lo que suena.
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(12))
        }
        val headCover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(cSurface2) }
        head.addView(headCover, LinearLayout.LayoutParams(dp(52), dp(52)))
        val headText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0) }
        val headTitle = label("", 17f, cText, true).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
        val headArtist = label("", 14f, cMuted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
        headText.addView(headTitle); headText.addView(headArtist)
        head.addView(headText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val headPlay = PlayPauseView(this).apply {
            setColors(cText, cSurface)
            isClickable = true; isFocusable = true
            setOnClickListener { togglePlay() }
        }
        head.addView(headPlay, LinearLayout.LayoutParams(dp(48), dp(48)))
        sheet.addView(head)

        // Pestañas.
        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val tabLabels = npExtrasNames.map { name ->
            label(name.lowercase().replaceFirstChar { it.uppercase() }, 16f, cMuted, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(12))
            }
        }
        tabLabels.forEach { tabRow.addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
        sheet.addView(tabRow)
        sheet.addView(View(this).apply { setBackgroundColor(cLine) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))

        val content = FrameLayout(this)
        sheet.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        var current = -1
        var shownUri = ""
        var lyricViews: List<TextView> = emptyList()
        var lyricLines: List<LyricLine> = emptyList()
        var lyricScroll: ScrollView? = null
        var lastLyric = -2

        fun refreshHead() {
            headTitle.text = spotifyTitle.ifBlank { "Spotify" }
            headArtist.text = spotifyArtist
            headPlay.playing = spotifyPlaying
            spotifyImageUrl?.let { if (headCover.tag != it) loadImage(it, headCover) }
        }

        fun show(index: Int) {
            current = index
            shownUri = spotifyTrackUri
            tabLabels.forEachIndexed { i, t -> t.setTextColor(if (i == index) cGreen else cMuted) }
            content.removeAllViews()
            lyricViews = emptyList(); lyricLines = emptyList(); lyricScroll = null; lastLyric = -2
            when (index) {
                0 -> content.addView(extrasQueueView())
                1 -> content.addView(extrasLyricsView { lines, views, sc -> lyricLines = lines; lyricViews = views; lyricScroll = sc })
                else -> content.addView(extrasSimilarView { dialog.dismiss() })
            }
        }
        tabLabels.forEachIndexed { i, t -> t.isClickable = true; t.setOnClickListener { show(i) } }

        // Cada medio segundo: cabecera, línea de letra actual y cambio de canción.
        val tick = object : Runnable {
            override fun run() {
                if (extrasDialog !== dialog) return
                refreshHead()
                if (spotifyTrackUri.isNotBlank() && spotifyTrackUri != shownUri) show(current)
                if (lyricLines.isNotEmpty()) {
                    val idx = Lyrics.currentIndex(lyricLines, currentSpotifyProgress().toLong())
                    if (idx != lastLyric) {
                        lyricViews.forEachIndexed { i, v ->
                            v.setTextColor(if (i == idx) cText else if (i < idx) Color.parseColor("#80F2F3F5") else cMuted)
                        }
                        lyricViews.getOrNull(idx)?.let { v ->
                            lyricScroll?.smoothScrollTo(0, (v.top - dp(140)).coerceAtLeast(0))
                        }
                        lastLyric = idx
                    }
                }
                extrasHandler.postDelayed(this, 500)
            }
        }

        dialog.setContentView(sheet)
        dialog.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, (resources.displayMetrics.heightPixels * 0.86f).toInt())
            setGravity(Gravity.BOTTOM)
            setDimAmount(0.55f)
        }
        dialog.setOnDismissListener {
            if (extrasDialog === dialog) extrasDialog = null
            extrasHandler.removeCallbacksAndMessages(null)
        }
        extrasDialog = dialog
        refreshHead()
        show(startTab)
        dialog.show()
        extrasHandler.post(tick)
    }

    private fun extrasMessage(text: String): TextView =
        label(text, 15f, cMuted).apply { gravity = Gravity.CENTER; setPadding(dp(24), dp(32), dp(24), dp(32)) }

    /** Fila de canción: tocar = reproducir; "+" = agregar a la cola. */
    private fun extrasTrackRow(item: SpotifySearchItem, highlight: Boolean = false, onPlay: (() -> Unit)? = null): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(8), dp(12), dp(8))
            if (highlight) background = rounded(Color.parseColor("#1F1DB954"), 14)
            if (onPlay != null) {
                if (!highlight) background = ripple(GradientDrawable().apply { setColor(Color.TRANSPARENT) })
                isClickable = true; isFocusable = true
                setOnClickListener { onPlay() }
            }
        }
        val cover = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(cSurface2) }
        row.addView(cover, LinearLayout.LayoutParams(dp(56), dp(56)))
        item.imageUrl?.let { loadImage(it, cover) }
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0) }
        info.addView(label(item.name, 16f, if (highlight) cGreen else cText, true).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
        info.addView(label(item.subtitle, 14f, if (highlight) cGreen else cMuted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
        row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (onPlay != null) {
            row.addView(label("+", 26f, cText, true).apply {
                gravity = Gravity.CENTER
                contentDescription = "Agregar a la cola"
                isClickable = true; isFocusable = true
                setOnClickListener {
                    Thread {
                        val code = spotify.addToQueue(item.uri)
                        runOnUiThread { toast(if (code in 200..299) "Agregada a la cola: ${item.name}" else "No se pudo agregar a la cola.") }
                    }.start()
                }
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        return row
    }

    private fun extrasPlay(item: SpotifySearchItem, close: () -> Unit) {
        close()
        playSpotifyItem(item)
    }

    // --- Siguiente ---
    private fun extrasQueueView(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, dp(24)) }
        val from = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), 0, dp(20), dp(10)) }
        from.addView(label("Reproduciendo desde", 13f, cMuted))
        val fromName = spotifyContextName.ifBlank {
            when (spotifyContextType) {
                "album" -> "Un álbum"
                "playlist" -> "Una playlist"
                "artist" -> spotifyArtistMain.ifBlank { "Un artista" }
                else -> "Tu cola"
            }
        }
        from.addView(label(fromName, 18f, cText, true))
        col.addView(from)
        val nowBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), 0, dp(8), 0) }
        col.addView(nowBox)

        // Reproducir automáticamente.
        val auto = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }
        val autoText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        autoText.addView(label("Reproducir automáticamente", 16f, cText, true))
        autoText.addView(label("Agrega canciones parecidas al tocar una canción suelta", 13f, cMuted))
        auto.addView(autoText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        auto.addView(android.widget.Switch(this).apply {
            isChecked = spotify.autoplay
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(cGreen, cLine))
            setOnCheckedChangeListener { _, on -> spotify.autoplay = on }
        })
        col.addView(auto)
        col.addView(View(this).apply { setBackgroundColor(cLine) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
        col.addView(label("A continuación", 18f, cText, true).apply { setPadding(dp(20), dp(16), dp(20), dp(6)) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        list.addView(extrasMessage("Cargando tu cola…"))
        col.addView(list)

        Thread {
            val q = runCatching { spotify.queue() }.getOrNull()
            runOnUiThread {
                list.removeAllViews()
                if (q == null) { list.addView(extrasMessage("No se pudo leer la cola de Spotify.")); return@runOnUiThread }
                q.first?.let { nowBox.addView(extrasTrackRow(it, highlight = true)) }
                // Spotify repite la cola cuando hay repetición: se muestra cada canción una vez.
                val upcoming = q.second.distinctBy { it.uri }.take(30)
                if (upcoming.isEmpty()) list.addView(extrasMessage("No hay más canciones en la cola."))
                upcoming.forEach { list.addView(extrasTrackRow(it)) }
            }
        }.start()
        return scroll(col)
    }

    // --- Letra ---
    private fun extrasLyricsView(onReady: (List<LyricLine>, List<TextView>, ScrollView) -> Unit): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(20), dp(24), dp(160)) }
        val sc = scroll(col)
        val uri = spotifyTrackUri
        val title = spotifyTitle
        val artist = spotifyArtistMain.ifBlank { spotifyArtist.substringBefore(",") }
        col.addView(extrasMessage("Buscando la letra…"))

        fun render(found: Pair<List<LyricLine>, List<String>>?) {
            col.removeAllViews()
            if (found == null) {
                col.addView(extrasMessage("No encontramos la letra de esta canción."))
                return
            }
            val (synced, plain) = found
            if (synced.isNotEmpty()) {
                val views = synced.map { line ->
                    label(line.text, 22f, cMuted, true).apply {
                        setPadding(0, dp(8), 0, dp(8))
                        setLineSpacing(0f, 1.1f)
                    }
                }
                views.forEach { col.addView(it) }
                onReady(synced, views, sc)
            } else {
                col.addView(label(plain.joinToString("\n"), 19f, cText).apply { setLineSpacing(0f, 1.3f) })
            }
            col.addView(label("Letras: LRCLIB", 12f, cMuted).apply { setPadding(0, dp(24), 0, 0) })
        }

        if (lyricsCache.containsKey(uri)) {
            render(lyricsCache[uri])
        } else if (title.isBlank() || artist.isBlank()) {
            render(null)
        } else {
            Thread {
                val found = runCatching { ExtrasClient.lyrics(title, artist, spotifyDuration) }.getOrNull()
                runOnUiThread {
                    lyricsCache[uri] = found
                    if (spotifyTrackUri == uri) render(found)
                }
            }.start()
        }
        return sc
    }

    // --- Similares ---
    private fun extrasSimilarView(close: () -> Unit): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(24)) }
        val uri = spotifyTrackUri
        val title = spotifyTitle
        val artist = spotifyArtistMain.ifBlank { spotifyArtist.substringBefore(",") }
        if (title.isBlank() || artist.isBlank()) {
            col.addView(extrasMessage("Pon una canción de Spotify para ver similares."))
            return scroll(col)
        }

        fun section(name: String): LinearLayout {
            col.addView(label(name, 20f, cText, true).apply { setPadding(dp(20), dp(18), dp(20), dp(8)) })
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            box.addView(extrasMessage("Cargando…"))
            col.addView(box)
            return box
        }
        val similarBox = section("Esto también te va a gustar")
        val playlistBox = section("Playlists para ti")
        val versionsBox = section("Otras versiones")

        fun fillTracks(box: LinearLayout, items: List<SpotifySearchItem>, empty: String) {
            box.removeAllViews()
            if (items.isEmpty()) box.addView(extrasMessage(empty))
            items.forEach { item -> box.addView(extrasTrackRow(item) { extrasPlay(item, close) }) }
        }
        fun fillPlaylists(items: List<SpotifySearchItem>) {
            playlistBox.removeAllViews()
            if (items.isEmpty()) { playlistBox.addView(extrasMessage("No encontramos playlists.")); return }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(16), 0, dp(16), 0) }
            items.forEach { p ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(4), 0, dp(4), 0)
                    isClickable = true; isFocusable = true
                    setOnClickListener { extrasPlay(p, close) }
                }
                val img = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(cSurface2) }
                card.addView(img, LinearLayout.LayoutParams(dp(150), dp(150)))
                p.imageUrl?.let { loadImage(it, img) }
                card.addView(label(p.name, 15f, cText, true).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, dp(8), 0, 0) })
                card.addView(label(p.subtitle, 13f, cMuted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
                row.addView(card, LinearLayout.LayoutParams(dp(158), ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            playlistBox.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) })
        }

        similarCache[uri]?.let { fillTracks(similarBox, it.take(12), "") }
        playlistsCache[uri]?.let { fillPlaylists(it) }
        versionsCache[uri]?.let { fillTracks(versionsBox, it, "No hay otras versiones.") }

        Thread {
            if (!similarCache.containsKey(uri)) {
                val sim = runCatching { spotify.similarTracks(title, artist, 15) }.getOrDefault(emptyList())
                runOnUiThread { similarCache[uri] = sim; fillTracks(similarBox, sim.take(12), "No encontramos canciones parecidas.") }
            }
            if (!playlistsCache.containsKey(uri)) {
                val pl = runCatching { spotify.search("$artist mix", "playlist") }.getOrDefault(emptyList()).take(8)
                runOnUiThread { playlistsCache[uri] = pl; fillPlaylists(pl) }
            }
            if (!versionsCache.containsKey(uri)) {
                val found = runCatching { spotify.search(Versions.baseTitle(title), "track") }.getOrDefault(emptyList())
                val versions = Versions.otherVersions(uri, title, found, { it.uri }, { it.name }, { it.subtitle }).take(8)
                runOnUiThread { versionsCache[uri] = versions; fillTracks(versionsBox, versions, "No hay otras versiones.") }
            }
        }.start()
        return scroll(col)
    }

    private fun npLinkButton(text: String, icon: Int, onClick: () -> Unit): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = ripple(rounded(Color.parseColor("#1AFFFFFF"), 25, Color.parseColor("#80FFFFFF")))
            isClickable = true; isFocusable = true
            setOnClickListener { onClick() }
        }
        box.addView(GlyphView(this, icon).apply { tint = cText }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(8) })
        box.addView(label(text, 15f, cText, true).apply { setSingleLine() })
        return box
    }

    private fun goToCurrentArtist() {
        if (spotifyArtistId.isBlank()) { toast("Espera un momento, cargando la canción…"); return }
        val item = SpotifySearchItem(spotifyArtistId, spotifyArtistMain.ifBlank { spotifyArtist }, "", "spotify:artist:$spotifyArtistId", "artist", null)
        closeSpotifyPlayer(); moodTitle = null; selectTab(2); openArtist(item)
    }

    private fun goToCurrentAlbum() {
        if (spotifyAlbumId.isBlank()) { toast("Espera un momento, cargando la canción…"); return }
        val item = SpotifySearchItem(spotifyAlbumId, spotifyAlbumName, spotifyArtistMain.ifBlank { spotifyArtist }, "spotify:album:$spotifyAlbumId", "album", spotifyImageUrl)
        closeSpotifyPlayer(); moodTitle = null; selectTab(2); openAlbum(item)
    }

    private fun showNowPlayingMenu(anchor: View) {
        val menu = android.widget.PopupMenu(android.view.ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault), anchor)
        menu.menu.add(0, 1, 0, "Ir al artista")
        menu.menu.add(0, 2, 1, "Ir al álbum")
        menu.menu.add(0, 3, 2, if (spotifyTrackSaved) "Quitar de Me gusta" else "Guardar en Me gusta")
        menu.menu.add(0, 4, 3, "Abrir en Spotify")
        menu.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> goToCurrentArtist()
                2 -> goToCurrentAlbum()
                3 -> toggleTrackSaved()
                4 -> if (spotifyTrackUri.isNotBlank()) openSpotifyUri(spotifyTrackUri) else toast("Espera un momento, cargando la canción…")
            }
            true
        }
        menu.show()
    }

    private fun checkTrackSaved() {
        val uri = spotifyTrackUri
        if (uri.isBlank()) return
        Thread {
            val saved = try { spotify.isSaved(uri) } catch (_: Exception) { null }
            runOnUiThread { if (saved != null && uri == spotifyTrackUri) { spotifyTrackSaved = saved; npUpdate() } }
        }.start()
    }

    private fun toggleTrackSaved() {
        val uri = spotifyTrackUri
        if (uri.isBlank()) { toast("Espera un momento, cargando la canción…"); return }
        val target = !spotifyTrackSaved
        Thread {
            val code = try { spotify.setSaved(uri, target) } catch (_: Exception) { 0 }
            runOnUiThread {
                when {
                    code in 200..299 -> { if (uri == spotifyTrackUri) spotifyTrackSaved = target; npUpdate(); toast(if (target) "Guardada en Tus me gusta" else "Quitada de Tus me gusta") }
                    code == 401 || code == 403 -> toast("Para usar Me gusta, desconecta y vuelve a conectar Spotify en Ajustes.")
                    else -> toast("No se pudo guardar la canción.")
                }
            }
        }.start()
    }

    private fun refreshSpotifyPlayback() {
        Thread {
            try {
                val state = spotify.currentPlayback()
                runOnUiThread {
                    if (state != null) {
                        val item = state.optJSONObject("item")
                        spotifyTitle = item?.optString("name").orEmpty().ifBlank { spotifyTitle }
                        spotifyArtist = item?.optJSONArray("artists")?.let { artists ->
                            (0 until artists.length()).mapNotNull { artists.optJSONObject(it)?.optString("name") }.joinToString(", ")
                        }.orEmpty()
                        spotifyImageUrl = item?.optJSONObject("album")?.optJSONArray("images")?.optJSONObject(0)?.optString("url")
                        val firstArtist = item?.optJSONArray("artists")?.optJSONObject(0)
                        spotifyArtistId = firstArtist?.optString("id").orEmpty()
                        spotifyArtistMain = firstArtist?.optString("name").orEmpty()
                        spotifyAlbumId = item?.optJSONObject("album")?.optString("id").orEmpty()
                        spotifyAlbumName = item?.optJSONObject("album")?.optString("name").orEmpty()
                        val newUri = item?.optString("uri").orEmpty()
                        if (newUri != spotifyTrackUri) {
                            spotifyTrackUri = newUri
                            spotifyTrackSaved = false
                            checkTrackSaved()
                        }
                        spotifyProgress = state.optInt("progress_ms", 0)
                        spotifyDuration = item?.optInt("duration_ms", 0) ?: 0
                        spotifyPlaying = state.optBoolean("is_playing", false)
                        spotifyShuffle = state.optBoolean("shuffle_state", false)
                        spotifyRepeat = state.optString("repeat_state", "off")
                        spotifyProgressAt = android.os.SystemClock.elapsedRealtime()
                        val context = state.optJSONObject("context")
                        spotifyContextType = context?.optString("type").orEmpty()
                        spotifyContextUri = context?.optString("uri").orEmpty()
                        updateDetailControls()
                        spotifyContextName = when (spotifyContextType) {
                            "album" -> item?.optJSONObject("album")?.optString("name").orEmpty()
                            "playlist" -> playlists?.firstOrNull { it.uri == context?.optString("uri") }?.name.orEmpty()
                            else -> ""
                        }
                        if (source == "spotify" && !npOpen) updateMini()
                        npUpdate()
                    }
                }
            } catch (_: Exception) {}
        }.start()
    }

    private fun startSpotifyPolling() {
        playerHandler.removeCallbacksAndMessages(null)
        playerPolling = true
        val tick = object : Runnable {
            override fun run() {
                if (!playerPolling || source != "spotify") return
                refreshSpotifyPlayback()
                playerHandler.postDelayed(this, 4000)
            }
        }
        playerHandler.post(tick)
    }

    private fun formatTime(ms: Int): String {
        val seconds = ms.coerceAtLeast(0) / 1000
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    private fun skipSpotify(next: Boolean) {
        Thread {
            val code = if (next) spotify.next() else spotify.previous()
            runOnUiThread {
                if (code !in 200..299) toast("No se pudo cambiar de canción (código $code).")
                else playerHandler.postDelayed({ refreshSpotifyPlayback() }, 900)
            }
        }.start()
    }

    /** Plays through the Spotify Web API; wakes the phone's Spotify (opening it if needed). Runs in a background thread. */
    private fun playViaWebApi(uri: String, type: String) {
        Thread {
            var code = spotify.playItem(uri, type)
            if (code == 404) {
                var device = spotify.devices().firstOrNull()
                var viaRemote = false
                if (device == null) {
                    // First try to wake Spotify quietly (no screen switch).
                    runOnUiThread { wakeSpotifyQuietly(uri) }
                    for (i in 0 until 6) {
                        try { Thread.sleep(1500) } catch (_: InterruptedException) { }
                        if (remotePlayedRecently()) { viaRemote = true; break }
                        device = spotify.devices().firstOrNull()
                        if (device != null) break
                    }
                }
                if (device == null && !viaRemote) {
                    runOnUiThread {
                        toast("Abriendo Spotify para activar el reproductor…")
                        openSpotifyUri(uri)
                    }
                    for (i in 0 until 7) {
                        try { Thread.sleep(2000) } catch (_: InterruptedException) { }
                        device = spotify.devices().firstOrNull()
                        if (device != null) break
                    }
                    if (device != null) runOnUiThread { bringToFront() }
                }
                if (viaRemote) code = 200
                else if (device != null) {
                    spotify.transfer(device)
                    try { Thread.sleep(700) } catch (_: InterruptedException) { }
                    code = spotify.playItem(uri, type, device)
                    if (code == 404) {
                        try { Thread.sleep(1500) } catch (_: InterruptedException) { }
                        code = spotify.playItem(uri, type, device)
                    }
                }
            }
            runOnUiThread {
                if (code in 200..299) {
                    spotifyPlaying = true
                    updateMini()
                    startSpotifyPolling()
                } else {
                    spotifyPlaying = false
                    updateMini()
                    showSpotifyProblem(
                        when (code) {
                            403 -> "Spotify no permitió reproducir. Se necesita una cuenta Premium."
                            401 -> "Tu sesión de Spotify venció. Vuelve a conectar la cuenta."
                            404 -> "Spotify no está activo. Abre la app de Spotify, pon cualquier canción un segundo y vuelve a intentar."
                            else -> "No se pudo reproducir en Spotify (código $code)."
                        }
                    )
                }
            }
        }.start()
    }

    /** Starts Spotify's background media service (the one Android Auto uses) so the app wakes up without taking the screen. Best effort. */
    private fun wakeSpotifyQuietly(uri: String? = null) {
        // Official route first: Spotify App Remote connects to Spotify's background service (and can start playback directly).
        remotePlayedAt = 0L
        pendingRemoteUri = uri
        val connected = spotifyAppRemote
        if (connected != null) { if (uri != null) { pendingRemoteUri = null; playOnRemote(connected, uri) } }
        else connectSpotifyRemote()
        try {
            val probe = Intent("android.media.browse.MediaBrowserService").setPackage("com.spotify.music")
            val info = packageManager.queryIntentServices(probe, 0).firstOrNull()?.serviceInfo ?: return
            val component = android.content.ComponentName(info.packageName, info.name)
            var browser: android.media.browse.MediaBrowser? = null
            val callback = object : android.media.browse.MediaBrowser.ConnectionCallback() {
                override fun onConnected() { playerHandler.postDelayed({ try { browser?.disconnect() } catch (_: Exception) { } }, 12000) }
                override fun onConnectionFailed() { try { browser?.disconnect() } catch (_: Exception) { } }
            }
            browser = android.media.browse.MediaBrowser(this, component, callback, null)
            browser.connect()
            playerHandler.postDelayed({ try { browser.disconnect() } catch (_: Exception) { } }, 15000)
        } catch (_: Exception) { }
    }

    private fun showSpotifyProblem(message: String) {
        if (isFinishing) return
        AlertDialog.Builder(this)
            .setTitle("Spotify")
            .setMessage(message)
            .setPositiveButton("Entendido", null)
            .show()
    }

    private fun bringToFront() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        } catch (_: Exception) { }
    }

    private fun playSpotifyItem(item: SpotifySearchItem) {
        controller?.pause()
        source = "spotify"
        spotifyTitle = item.name
        spotifyArtist = item.subtitle
        spotifyImageUrl = item.imageUrl
        spotifyPlaying = false
        if (item.type != "track") spotifyContextUri = item.uri
        updateMini()
        updateDetailControls()
        playViaWebApi(item.uri, item.type)
    }

    private fun loadPlaylists() {
        playlistsLoading = true
        Thread {
            try {
                playlists = spotify.playlists()
                playlistsError = null
            } catch (e: Exception) {
                playlistsError = e.message ?: "No se pudieron cargar tus playlists."
            }
            playlistsLoading = false
            runOnUiThread { if (tab == 2) renderTab() }
        }.start()
    }

    private fun playlistTile(p: Playlist): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(12))
            background = ripple(rounded(Color.parseColor("#181B20"), 14))
            isClickable = true
            isFocusable = true
            setOnClickListener { openSpotifyPlaylist(SpotifySearchItem(p.id, p.name, p.owner, p.uri, "playlist", p.imageUrl)) }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(cSurface2)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(8).toFloat())
                }
            }
        }
        tile.addView(cover, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(132)))
        p.imageUrl?.let { loadImage(it, cover) }
        tile.addView(label(p.name, 14f, cText, true).apply {
            setPadding(0, dp(10), 0, dp(3))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        tile.addView(label(if (p.owner.isNotEmpty()) "De ${p.owner}" else "Playlist", 12f, cMuted).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        return tile
    }

    private fun playPlaylist(p: Playlist) {
        controller?.pause()
        source = "spotify"
        spotifyTitle = p.name
        spotifyArtist = p.owner
        spotifyImageUrl = p.imageUrl
        spotifyPlaying = false
        updateMini()
        playViaWebApi(p.uri, "playlist")
    }

    private fun handleIntent(i: Intent?) {
        val data = i?.data ?: return
        if (data.scheme == "cl.peugeotmedia" && data.host == "callback") {
            setIntent(Intent(Intent.ACTION_MAIN))
            selectTab(2)
            toast("Conectando con Spotify…")
            Thread {
                val error = try { spotify.handleRedirect(data) } catch (e: Exception) { "No se pudo completar la conexión" }
                runOnUiThread {
                    if (error != null) toast(error) else toast("Spotify conectado")
                    playlists = null
                    playlistsError = null
                    if (tab == 2) renderTab()
                }
            }.start()
        }
    }

    private fun openSpotifyUri(uri: String) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                    .setPackage("com.spotify.music")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            toast("No se pudo abrir Spotify. ¿Está instalado?")
        }
    }

    private fun openUri(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            toast("No se pudo abrir el navegador.")
        }
    }

    private fun loadImage(url: String, view: ImageView) {
        view.tag = url
        val cached = images.get(url)
        if (cached != null) {
            view.setImageBitmap(cached)
            return
        }
        imagePool.execute {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 10000
                val bytes = connection.inputStream.use { it.readBytes() }
                connection.disconnect()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 360) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                if (bitmap != null) {
                    images.put(url, bitmap)
                    runOnUiThread { if (view.tag == url) view.setImageBitmap(bitmap) }
                }
            } catch (_: Exception) {
            }
        }
    }

    // ---------- Settings & updates ----------

    private fun settingsView(): View {
        val col = column()
        col.addView(label("Ajustes", 20f, cText, true), lp(b = 12))

        val about = card()
        about.addView(label("On The Road Media", 16f, cText, true))
        about.addView(label("Versión $currentVersion", 13f, cMuted).apply { setPadding(0, dp(4), 0, 0) })
        col.addView(about, lp(b = 12))

        val djPrefs = getSharedPreferences("auryx_dj", MODE_PRIVATE)
        val djCard = card()
        val djRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val djText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        djText.addView(label("AURYX DJ", 16f, cText, true))
        djText.addView(label("Locutor entre canciones · voz en español", 12f, cMuted).apply {
            setPadding(0, dp(4), 0, 0)
        })
        djRow.addView(djText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val djSwitch = Switch(this).apply {
            isChecked = djPrefs.getBoolean("enabled", true)
            setOnCheckedChangeListener { _, enabled -> djPrefs.edit().putBoolean("enabled", enabled).apply() }
        }
        djRow.addView(djSwitch)
        djCard.addView(djRow)
        col.addView(djCard, lp(b = 12))

        val update = label("Buscar actualizaciones", 15f, cText, true).apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = ripple(rounded(cSurface, 16, cLine))
            isClickable = true
            isFocusable = true
            setOnClickListener { checkForUpdate(true) }
        }
        updateRow = update
        col.addView(update, lp(b = 12))

        val auto = card()
        auto.addView(label("Android Auto", 16f, cText, true))
        auto.addView(
            label(
                "1. En la app de Android Auto, toca 10 veces en \"Versión\" para activar el modo desarrollador.\n" +
                    "2. En el menú ⋮ abre \"Ajustes de desarrollador\" y activa \"Fuentes desconocidas\".\n" +
                    "3. Conecta el celular al auto y busca On The Road Media entre las apps de música.",
                13f, cMuted
            ).apply {
                setPadding(0, dp(8), 0, 0)
                setLineSpacing(0f, 1.2f)
            }
        )
        col.addView(auto, lp(b = 12))

        if (spotify.isConnected) {
            col.addView(ghostButton("Desconectar Spotify") {
                spotify.disconnect()
                playlists = null
                playlistsError = null
                toast("Spotify desconectado")
                renderTab()
            })
        }
        return scroll(col)
    }

    private fun setUpdateText(t: String) {
        updateRow?.text = t
    }

    private fun checkForUpdate(showUpToDate: Boolean) {
        setUpdateText("Buscando actualizaciones…")
        Thread {
            try {
                val manifestUrl = "$updateJsonUrl?cache_bust=${System.currentTimeMillis()}"
                val connection = URL(manifestUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.setRequestProperty("Cache-Control", "no-cache, no-store")
                connection.setRequestProperty("Pragma", "no-cache")
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "OnTheRoadMedia")
                val data = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val latest = JSONObject(data).getString("tag_name").trim().removePrefix("v")
                val newer = compareVersions(latest, currentVersion) > 0
                runOnUiThread {
                    setUpdateText(if (newer) "Nueva actualización disponible · $latest" else "Buscar actualizaciones")
                    if (newer) AlertDialog.Builder(this)
                        .setTitle("Nueva actualización disponible")
                        .setMessage("On The Road Media $latest está disponible. ¿Quieres descargarla e instalarla?")
                        .setNegativeButton("Más tarde", null)
                        .setPositiveButton("Actualizar ahora") { _, _ -> downloadUpdate(latest) }
                        .show()
                    else if (showUpToDate) toast("Ya tienes la última versión")
                }
            } catch (_: Exception) {
                runOnUiThread {
                    setUpdateText("Buscar actualizaciones")
                    if (showUpToDate) toast("No se pudo comprobar la actualización. Revisa tu conexión.")
                }
            }
        }.start()
    }

    private fun compareVersions(a: String, b: String): Int {
        val x = a.split(".").map { it.toIntOrNull() ?: 0 }
        val y = b.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = (x.getOrElse(i) { 0 }) - (y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    private fun downloadUpdate(version: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
                AlertDialog.Builder(this)
                    .setTitle("Permitir instalación")
                    .setMessage("Activa 'Permitir instalar aplicaciones' para On The Road Media y vuelve a tocar Actualizar.")
                    .setPositiveButton("Abrir ajustes") { _, _ ->
                        startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                    }
                    .setNegativeButton("Cancelar", null).show()
                return
            }
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("On The Road Media $version")
                .setDescription("Descargando actualización")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "on-the-road-media-$version.apk")
            downloadedId = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            getSharedPreferences("updater", MODE_PRIVATE).edit()
                .putLong("download_id", downloadedId).putString("download_version", version).putBoolean("ready", false).apply()
            setUpdateText("Descargando actualización…")
            toast("Descargando actualización. Cuando termine, vuelve a esta app y toca Instalar.")
        } catch (_: Exception) {
            toast("No se pudo iniciar la descarga")
        }
    }

    private fun promptInstall() {
        if (isFinishing) return
        val prefs = getSharedPreferences("updater", MODE_PRIVATE)
        val version = prefs.getString("download_version", "") ?: ""
        if (version.isNotEmpty() && compareVersions(version, currentVersion) <= 0) {
            prefs.edit().putBoolean("ready", false).apply()
            return
        }
        downloadedId = prefs.getLong("download_id", -1L)
        AlertDialog.Builder(this)
            .setTitle("Actualización lista")
            .setMessage("On The Road Media $version ya se descargó. Toca Instalar para actualizar.")
            .setNegativeButton("Más tarde", null)
            .setPositiveButton("Instalar") { _, _ -> installDownloadedApk() }
            .show()
    }

    override fun onResume() {
        super.onResume()
        inForeground = true
        val prefs = getSharedPreferences("updater", MODE_PRIVATE)
        if (prefs.getBoolean("ready", false)) {
            // The download finished while the app was in the background.
            prefs.edit().putBoolean("ready", false).apply()
            promptInstall()
        }
    }

    override fun onPause() {
        inForeground = false
        super.onPause()
    }

    private fun installDownloadedApk() {
        if (downloadedId == -1L) downloadedId = getSharedPreferences("updater", MODE_PRIVATE).getLong("download_id", -1L)
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val uri = manager.getUriForDownloadedFile(downloadedId) ?: run {
            toast("La descarga no se completó correctamente")
            return
        }
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
            setUpdateText("Instalador de Android abierto")
        } catch (_: Exception) {
            toast("Android no pudo abrir el instalador. Revisa el permiso de instalar apps.")
        }
    }

    // ---------- UI helpers ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun badgeColor(id: String): Int = badgeColors[Math.abs(id.hashCode()) % badgeColors.size]

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun rounded(color: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun ripple(base: Drawable): Drawable =
        RippleDrawable(ColorStateList.valueOf(Color.parseColor("#33FFFFFF")), base, null)

    private fun lp(
        w: Int = ViewGroup.LayoutParams.MATCH_PARENT,
        h: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
        l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0
    ): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h).apply { setMargins(dp(l), dp(t), dp(r), dp(b)) }

    private fun column(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(8), dp(16), dp(16))
    }

    private fun scroll(content: View): ScrollView = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        addView(content)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = rounded(cSurface, 16, cLine)
    }

    private fun button(t: String, onClick: () -> Unit): TextView = label(t, 15f, cOnAccent, true).apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(14), 0, dp(14))
        background = ripple(rounded(cAccent, 14))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    private fun ghostButton(t: String, onClick: () -> Unit): TextView = label(t, 15f, cText, true).apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(14), 0, dp(14))
        background = ripple(rounded(cSurface, 14, cLine))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    private inner class PlayPauseView(context: Context) : View(context) {
        var playing: Boolean = false
            set(value) {
                field = value
                invalidate()
            }
        private val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cAccent }
        private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cOnAccent }

        fun setColors(circleColor: Int, glyphColor: Int) {
            circle.color = circleColor
            glyph.color = glyphColor
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawCircle(w / 2, h / 2, minOf(w, h) / 2, circle)
            if (playing) {
                val barW = w * 0.09f
                val gap = w * 0.08f
                val top = h * 0.32f
                val bottom = h * 0.68f
                canvas.drawRoundRect(RectF(w / 2 - gap - barW, top, w / 2 - gap, bottom), 3f, 3f, glyph)
                canvas.drawRoundRect(RectF(w / 2 + gap, top, w / 2 + gap + barW, bottom), 3f, 3f, glyph)
            } else {
                val path = Path()
                path.moveTo(w * 0.40f, h * 0.30f)
                path.lineTo(w * 0.72f, h * 0.50f)
                path.lineTo(w * 0.40f, h * 0.70f)
                path.close()
                canvas.drawPath(path, glyph)
            }
        }
    }

    /** Simple drawn icons for the full-screen player: previous, next, shuffle, repeat and a down chevron. */
    private inner class GlyphView(context: Context, private val kind: Int) : View(context) {
        var tint: Int = cText
            set(value) { field = value; paint.color = value; invalidate() }
        var badge: String? = null
            set(value) { field = value; invalidate() }
        var filled: Boolean = false
            set(value) { field = value; invalidate() }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cText
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val s = minOf(w, h)
            val cx = w / 2
            val cy = h / 2
            paint.style = Paint.Style.FILL
            when (kind) {
                KIND_PREV -> {
                    canvas.drawRoundRect(RectF(cx - s * 0.30f, cy - s * 0.26f, cx - s * 0.22f, cy + s * 0.26f), 3f, 3f, paint)
                    val path = Path()
                    path.moveTo(cx + s * 0.28f, cy - s * 0.28f)
                    path.lineTo(cx - s * 0.16f, cy)
                    path.lineTo(cx + s * 0.28f, cy + s * 0.28f)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                KIND_NEXT -> {
                    canvas.drawRoundRect(RectF(cx + s * 0.22f, cy - s * 0.26f, cx + s * 0.30f, cy + s * 0.26f), 3f, 3f, paint)
                    val path = Path()
                    path.moveTo(cx - s * 0.28f, cy - s * 0.28f)
                    path.lineTo(cx + s * 0.16f, cy)
                    path.lineTo(cx - s * 0.28f, cy + s * 0.28f)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                KIND_SHUFFLE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = s * 0.07f
                    val l = cx - s * 0.34f
                    val r = cx + s * 0.26f
                    val top = cy - s * 0.2f
                    val bottom = cy + s * 0.2f
                    val a = Path()
                    a.moveTo(l, top); a.lineTo(cx - s * 0.08f, top); a.lineTo(cx + s * 0.08f, bottom); a.lineTo(r, bottom)
                    canvas.drawPath(a, paint)
                    val b = Path()
                    b.moveTo(l, bottom)
                    b.lineTo(cx - s * 0.08f, bottom); b.lineTo(cx + s * 0.08f, top); b.lineTo(r, top)
                    canvas.drawPath(b, paint)
                    paint.style = Paint.Style.FILL
                    for (y in listOf(top, bottom)) {
                        val head = Path()
                        head.moveTo(r + s * 0.12f, y)
                        head.lineTo(r - s * 0.02f, y - s * 0.09f)
                        head.lineTo(r - s * 0.02f, y + s * 0.09f)
                        head.close()
                        canvas.drawPath(head, paint)
                    }
                }
                KIND_REPEAT -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = s * 0.07f
                    val rect = RectF(cx - s * 0.32f, cy - s * 0.18f, cx + s * 0.32f, cy + s * 0.18f)
                    canvas.drawRoundRect(rect, s * 0.12f, s * 0.12f, paint)
                    paint.style = Paint.Style.FILL
                    val top = Path()
                    top.moveTo(cx + s * 0.12f, cy - s * 0.18f - s * 0.1f)
                    top.lineTo(cx + s * 0.12f, cy - s * 0.18f + s * 0.1f)
                    top.lineTo(cx + s * 0.26f, cy - s * 0.18f)
                    top.close()
                    canvas.drawPath(top, paint)
                    val bottom = Path()
                    bottom.moveTo(cx - s * 0.12f, cy + s * 0.18f - s * 0.1f)
                    bottom.lineTo(cx - s * 0.12f, cy + s * 0.18f + s * 0.1f)
                    bottom.lineTo(cx - s * 0.26f, cy + s * 0.18f)
                    bottom.close()
                    canvas.drawPath(bottom, paint)
                    badge?.let {
                        paint.textSize = s * 0.24f
                        paint.textAlign = Paint.Align.CENTER
                        paint.typeface = Typeface.DEFAULT_BOLD
                        canvas.drawText(it, cx, cy - (paint.descent() + paint.ascent()) / 2f, paint)
                    }
                }
                KIND_HEART -> {
                    val path = Path()
                    path.moveTo(cx, cy + s * 0.28f)
                    path.cubicTo(cx - s * 0.46f, cy - s * 0.02f, cx - s * 0.30f, cy - s * 0.40f, cx, cy - s * 0.17f)
                    path.cubicTo(cx + s * 0.30f, cy - s * 0.40f, cx + s * 0.46f, cy - s * 0.02f, cx, cy + s * 0.28f)
                    path.close()
                    if (!filled) { paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.06f }
                    canvas.drawPath(path, paint)
                }
                KIND_MORE -> {
                    for (dy in listOf(-0.2f, 0f, 0.2f)) canvas.drawCircle(cx, cy + s * dy, s * 0.055f, paint)
                }
                KIND_PERSON -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = s * 0.08f
                    canvas.drawCircle(cx, cy - s * 0.17f, s * 0.15f, paint)
                    canvas.drawArc(RectF(cx - s * 0.32f, cy + s * 0.08f, cx + s * 0.32f, cy + s * 0.68f), 180f, 180f, false, paint)
                }
                KIND_DISC -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = s * 0.08f
                    canvas.drawCircle(cx, cy, s * 0.36f, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, s * 0.09f, paint)
                }
                KIND_DOWN -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = s * 0.07f
                    val path = Path()
                    path.moveTo(cx - s * 0.2f, cy - s * 0.08f)
                    path.lineTo(cx, cy + s * 0.12f)
                    path.lineTo(cx + s * 0.2f, cy - s * 0.08f)
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private companion object {
        const val KIND_PREV = 0
        const val KIND_NEXT = 1
        const val KIND_SHUFFLE = 2
        const val KIND_REPEAT = 3
        const val KIND_DOWN = 4
        const val KIND_HEART = 5
        const val KIND_MORE = 6
        const val KIND_PERSON = 7
        const val KIND_DISC = 8
    }
}
