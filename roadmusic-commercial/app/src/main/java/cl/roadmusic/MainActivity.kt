package cl.roadmusic

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * First playable RoadMusic commercial build.
 * Audio is selected by the user through Android's document picker; no broad storage permission
 * or account is required. The queue is persisted as content URIs when the provider allows it.
 */
class MainActivity : Activity() {
    private lateinit var player: ExoPlayer
    private lateinit var currentTrack: TextView
    private lateinit var queueSummary: TextView
    private lateinit var queueContainer: LinearLayout
    private lateinit var dj: RoadMusicDjController
    private lateinit var djStatus: TextView
    private val tracks = mutableListOf<Uri>()
    private val prefs by lazy { getSharedPreferences("roadmusic_library", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        dj = RoadMusicDjController(this, RoadMusicDjPreferences(this))
        restoreQueue()
        buildInterface()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                refreshNowPlaying()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                refreshPlaybackButton()
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                currentTrack.text = "No se pudo reproducir este archivo. Prueba con otro formato."
            }
        })
        if (tracks.isNotEmpty()) loadQueue(autoplay = false)
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF0B0B10.toInt())
        }
        val scroll = ScrollView(this).apply { addView(page) }
        val brand = TextView(this).apply {
            text = "ROADMUSIC"
            textSize = 27f
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
            setTextColor(0xFFF5F1FA.toInt())
        }
        val subtitle = TextView(this).apply {
            text = "Tu música. Tu camino."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFB7A6D8.toInt())
        }
        currentTrack = TextView(this).apply {
            text = "Elige música de tu teléfono"
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 32, 8, 20)
        }
        queueSummary = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFB9B4C3.toInt())
            setPadding(0, 10, 0, 10)
        }
        val add = actionButton("＋  Agregar canciones") { openAudioPicker() }
        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        controls.addView(actionButton("Anterior") { if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() })
        val playPause = actionButton("Reproducir") { togglePlayback() }
        playPause.tag = "playback"
        controls.addView(playPause)
        controls.addView(actionButton("Siguiente") { if (player.hasNextMediaItem()) player.seekToNextMediaItem() })
        val heading = TextView(this).apply {
            text = "MI BIBLIOTECA"
            textSize = 13f
            letterSpacing = 0.12f
            setTextColor(0xFFB7A6D8.toInt())
            setPadding(0, 26, 0, 8)
        }
        queueContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        djStatus = TextView(this).apply {
            text = "RoadMusic DJ · locución de prueba"
            textSize = 13f
            setTextColor(0xFFB9B4C3.toInt())
            setPadding(0, 26, 0, 8)
        }
        page.addView(brand)
        page.addView(subtitle)
        page.addView(currentTrack)
        page.addView(queueSummary)
        page.addView(add)
        page.addView(controls)
        page.addView(heading)
        page.addView(queueContainer)
        page.addView(djStatus)
        page.addView(actionButton("Probar locución DJ") {
            dj.speakAtSafeBoundary("Bienvenido a RoadMusic. Tu música te acompaña en el camino.") {
                djStatus.text = "Locución terminada"
            }
            djStatus.text = "RoadMusic DJ está hablando…"
        })
        page.addView(actionButton("Activar / silenciar DJ") {
            dj.preferences.enabled = !dj.preferences.enabled
            djStatus.text = if (dj.preferences.enabled) "RoadMusic DJ activado" else "RoadMusic DJ silenciado"
        })
        setContentView(scroll)
        refreshQueueList()
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(0xFFF5F1FA.toInt())
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF56358A.toInt()))
            setPadding(12, 8, 12, 8)
            setOnClickListener { action() }
        }

    private fun openAudioPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_AUDIO)
    }

    @Deprecated("Deprecated by Android; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_AUDIO || resultCode != RESULT_OK || data == null) return
        val selected = linkedSetOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) selected.add(clip.getItemAt(i).uri)
        }
        data.data?.let { selected.add(it) }
        selected.forEach { uri ->
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some document providers do not offer persistable grants; playback can still start now.
            }
            if (!tracks.contains(uri)) tracks.add(uri)
        }
        persistQueue()
        loadQueue(autoplay = true)
        refreshQueueList()
    }

    private fun restoreQueue() {
        prefs.getStringSet(KEY_TRACKS, emptySet()).orEmpty().forEach { value ->
            runCatching { tracks.add(Uri.parse(value)) }
        }
    }

    private fun persistQueue() {
        prefs.edit().putStringSet(KEY_TRACKS, tracks.map { it.toString() }.toSet()).apply()
    }

    private fun loadQueue(autoplay: Boolean) {
        player.setMediaItems(tracks.map { uri -> MediaItem.fromUri(uri) })
        player.prepare()
        if (autoplay && tracks.isNotEmpty()) player.play()
        refreshNowPlaying()
        refreshPlaybackButton()
    }

    private fun togglePlayback() {
        if (tracks.isEmpty()) {
            openAudioPicker()
            return
        }
        if (player.isPlaying) player.pause() else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
        refreshPlaybackButton()
    }

    private fun refreshPlaybackButton() {
        val button = findPlaybackButton() ?: return
        button.text = if (player.isPlaying) "Pausar" else "Reproducir"
    }

    private fun findPlaybackButton(): Button? {
        fun search(view: View): Button? {
            if (view is Button && view.tag == "playback") return view
            if (view is android.view.ViewGroup) {
                for (i in 0 until view.childCount) search(view.getChildAt(i))?.let { return it }
            }
            return null
        }
        return search(window.decorView)
    }

    private fun refreshNowPlaying() {
        val item = player.currentMediaItem
        currentTrack.text = item?.mediaMetadata?.title?.toString()
            ?: item?.localConfiguration?.uri?.lastPathSegment
            ?: if (tracks.isEmpty()) "Elige música de tu teléfono" else "RoadMusic listo para reproducir"
    }

    private fun refreshQueueList() {
        queueContainer.removeAllViews()
        queueSummary.text = if (tracks.isEmpty()) "Todavía no agregas canciones" else "${tracks.size} canciones en tu biblioteca"
        tracks.forEachIndexed { index, uri ->
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Pista ${index + 1}"
            val row = TextView(this).apply {
                text = "${index + 1}.  ${name}"
                textSize = 14f
                setTextColor(0xFFE8E3EF.toInt())
                setPadding(8, 12, 8, 12)
                setOnClickListener {
                    player.seekTo(index, 0L)
                    player.play()
                    refreshNowPlaying()
                }
            }
            queueContainer.addView(row)
        }
    }

    override fun onDestroy() {
        if (::dj.isInitialized) dj.release()
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_AUDIO = 4102
        private const val KEY_TRACKS = "saved_audio_uris"
    }
}
