package cl.peugeotmedia

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 9, 12)
    private val panel = Color.rgb(25, 27, 33)
    private val muted = Color.rgb(165, 172, 184)
    private val red = Color.rgb(235, 25, 48)
    private val green = Color.rgb(29, 185, 84)
    private var player: MediaPlayer? = null
    private var status: TextView? = null

    private data class Station(val name: String, val frequency: String, val area: String, val url: String?, val website: String)
    private val stations = listOf(
        Station("UFRO Radio", "89.3 FM", "Temuco", null, "https://www.ufromedios.cl/ufroradio/"),
        Station("Radio Bío-Bío", "88.1 FM", "Temuco", "https://unlimited5-us.dps.live/biobiosantiago/aac/icecast.audio", "https://www.biobiochile.cl/"),
        Station("Radio Araucana", "95.9 FM", "Temuco", null, "https://radioaraucana.cl/"),
        Station("Radio Futuro", "104.7 FM", "Temuco", "https://playerservices.streamtheworld.com/api/livestream-redirect/FUTURO_SC.mp3", "https://envivo.futuro.cl/"),
        Station("Rock & Pop", "93.5 FM", "Temuco", null, "https://www.rockandpop.cl/"),
        Station("Radio Pudahuel", "90.3 FM", "Temuco", null, "https://www.pudahuel.cl/"),
        Station("Cooperativa", "103.1 FM", "Temuco", null, "https://www.cooperativa.cl/"),
        Station("La Retro 80s Chile", "Online", "Chile", "https://s2.radio.co:80/s9ecef4f68/listen", "https://s2.radio.co:80/s9ecef4f68/listen")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 22, 18, 24)
            setBackgroundColor(bg)
        }
        root.addView(label("ON THE ROAD", 27f, Color.WHITE, true))
        root.addView(label("MEDIA  •  YOUR MEDIA. YOUR ROAD.", 11f, muted, false).apply { setPadding(0, 3, 0, 20) })

        val spotify = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)
            setBackgroundColor(Color.rgb(13, 34, 23))
            isClickable = true
            isFocusable = true
            setOnClickListener { openSpotify() }
        }
        spotify.addView(label("●  SPOTIFY", 22f, green, true))
        spotify.addView(label("Tu música, playlists, álbumes y artistas", 14f, Color.WHITE, false).apply { setPadding(0, 8, 0, 0) })
        spotify.addView(label("ABRIR SPOTIFY  ›", 13f, green, true).apply { setPadding(0, 14, 0, 0) })
        root.addView(spotify, params(14))

        root.addView(label("RADIOS DE CHILE", 19f, Color.WHITE, true).apply { gravity = Gravity.START; setPadding(0, 8, 0, 4) })
        root.addView(label("Temuco y La Araucanía · emisoras nacionales", 12f, muted, false).apply { gravity = Gravity.START; setPadding(0, 0, 0, 12) })

        status = label("Selecciona una emisora", 13f, muted, false).apply {
            setPadding(12, 12, 12, 12)
            setBackgroundColor(panel)
        }
        root.addView(status, params(10))

        stations.forEach { station -> root.addView(stationCard(station)) }

        val stop = label("■  DETENER RADIO", 13f, Color.WHITE, true).apply {
            setPadding(16, 14, 16, 14)
            setBackgroundColor(Color.rgb(48, 50, 58))
            setOnClickListener { stopRadio("Radio detenida") }
        }
        root.addView(stop, params(18))

        root.addView(label("TUS ACCESOS", 17f, Color.WHITE, true).apply { gravity = Gravity.START; setPadding(0, 8, 0, 10) })
        root.addView(section("☆  FAVORITOS", "Tus emisoras y accesos guardados · próximamente"))
        root.addView(section("♫  ECUALIZADOR", "Ajustes de sonido · próximamente"))
        root.addView(section("↻  ACTUALIZACIONES", "Actualización dentro de la aplicación · en desarrollo"))
        root.addView(label("VERSIÓN 0.4.0 · INTERFAZ EN DESARROLLO", 10f, muted, false).apply { setPadding(0, 20, 0, 0) })

        setContentView(ScrollView(this).apply { setBackgroundColor(bg); addView(root) })
    }

    private fun openSpotify() {
        try {
            val launch = packageManager.getLaunchIntentForPackage("com.spotify.music")
            if (launch != null) startActivity(launch)
            else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.spotify.music")))
        } catch (_: Exception) {
            Toast.makeText(this, "No se pudo abrir Spotify", Toast.LENGTH_LONG).show()
        }
    }

    private fun stationCard(s: Station): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 14, 16, 14)
            setBackgroundColor(panel)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (s.url != null) playRadio(s) else openStationWebsite(s)
            }
        }
        card.addView(label(s.name, 16f, Color.WHITE, true).apply { gravity = Gravity.START })
        val action = if (s.url != null) "TOCAR PARA ESCUCHAR" else "ABRIR SEÑAL OFICIAL"
        card.addView(label("${s.frequency}  ·  ${s.area}  ·  $action", 11f, muted, false).apply { gravity = Gravity.START; setPadding(0, 5, 0, 0) })
        return card.apply { layoutParams = params(8) }
    }

    private fun openStationWebsite(s: Station) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.website)))
        } catch (_: Exception) {
            Toast.makeText(this, "No se pudo abrir la señal", Toast.LENGTH_LONG).show()
        }
    }

    private fun playRadio(s: Station) {
        stopRadio("Conectando con ${s.name}…")
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(s.url)
                setOnPreparedListener { it.start(); status?.text = "EN VIVO  •  ${s.name}" }
                setOnErrorListener { _, _, _ ->
                    stopRadio("No se pudo reproducir ${s.name}")
                    Toast.makeText(this@MainActivity, "Señal no disponible en este momento", Toast.LENGTH_LONG).show()
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            stopRadio("Error al conectar con la emisora")
        }
    }

    private fun stopRadio(message: String) {
        try { player?.stop() } catch (_: Exception) { }
        player?.release()
        player = null
        status?.text = message
    }

    override fun onDestroy() {
        stopRadio("Radio detenida")
        super.onDestroy()
    }

    private fun label(t: String, z: Float, c: Int, bold: Boolean) = TextView(this).apply {
        text = t
        textSize = z
        setTextColor(c)
        gravity = Gravity.CENTER
        if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
    }

    private fun section(title: String, detail: String): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16, 14, 16, 14); setBackgroundColor(panel) }
        box.addView(label(title, 15f, Color.WHITE, true).apply { gravity = Gravity.START })
        box.addView(label(detail, 11f, muted, false).apply { gravity = Gravity.START; setPadding(0, 5, 0, 0) })
        return box.apply { layoutParams = params(8) }
    }

    private fun params(bottom: Int) = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = bottom }
}