package cl.peugeotmedia

import android.app.Activity
import android.app.DownloadManager
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.os.Build
import android.provider.Settings
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Environment
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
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
    private var updateAction: TextView? = null
    private var downloadedId: Long = -1L
    private var currentVersion = "0.0.0"
    private val updateJsonUrl = "https://raw.githubusercontent.com/memobikers1-ship-it/peugeot-media/main/latest.json"
    private val apkUrl = "https://github.com/memobikers1-ship-it/peugeot-media/releases/latest/download/app-release.apk"
    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) == downloadedId) {
                val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                val query = DownloadManager.Query().setFilterById(downloadedId)
                manager.query(query).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val column = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val result = if (column >= 0) cursor.getInt(column) else -1
                        if (result == DownloadManager.STATUS_SUCCESSFUL) installDownloadedApk()
                        else runOnUiThread { Toast.makeText(this@MainActivity, "La descarga falló. Intenta nuevamente.", Toast.LENGTH_LONG).show() }
                    }
                }
            }
        }
    }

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
        currentVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "0.0.0"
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
        updateAction = label("↻  BUSCAR ACTUALIZACIONES", 15f, Color.WHITE, true).apply {
            gravity = Gravity.START
            setPadding(16, 16, 16, 16)
            setBackgroundColor(panel)
            isClickable = true
            isFocusable = true
            setOnClickListener { checkForUpdate(true) }
        }
        root.addView(updateAction, params(8))
        root.addView(label("VERSIÓN $currentVersion", 10f, muted, false).apply { setPadding(0, 20, 0, 0) })

        setContentView(ScrollView(this).apply { setBackgroundColor(bg); addView(root) })
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED)
        else registerReceiver(downloadReceiver, filter)
        checkForUpdate(false)
    }

    private fun checkForUpdate(showUpToDate: Boolean) {
        updateAction?.text = "↻  BUSCANDO ACTUALIZACIONES…"
        Thread {
            try {
                val manifestUrl = "$updateJsonUrl?cache_bust=${System.currentTimeMillis()}"
                val connection = URL(manifestUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.setRequestProperty("Cache-Control", "no-cache, no-store")
                connection.setRequestProperty("Pragma", "no-cache")
                val data = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val latest = JSONObject(data).getString("version").trim()
                val newer = compareVersions(latest, currentVersion) > 0
                runOnUiThread {
                    updateAction?.text = if (newer) "↻  NUEVA ACTUALIZACIÓN DISPONIBLE · $latest" else "↻  BUSCAR ACTUALIZACIONES"
                    if (newer) AlertDialog.Builder(this)
                        .setTitle("Nueva actualización disponible")
                        .setMessage("ON THE ROAD MEDIA $latest está disponible. ¿Quieres descargarla e instalarla?")
                        .setNegativeButton("Más tarde", null)
                        .setPositiveButton("Actualizar ahora") { _, _ -> downloadUpdate(latest) }
                        .show()
                    else if (showUpToDate) Toast.makeText(this, "Ya tienes la última versión", Toast.LENGTH_LONG).show()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    updateAction?.text = "↻  BUSCAR ACTUALIZACIONES"
                    if (showUpToDate) Toast.makeText(this, "No se pudo comprobar la actualización. Revisa tu conexión.", Toast.LENGTH_LONG).show()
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
                    .setMessage("Activa 'Permitir instalar aplicaciones' para ON THE ROAD MEDIA y vuelve a tocar Actualizar.")
                    .setPositiveButton("Abrir ajustes") { _, _ ->
                        startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                    }
                    .setNegativeButton("Cancelar", null).show()
                return
            }
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("ON THE ROAD MEDIA $version")
                .setDescription("Descargando actualización")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "on-the-road-media-$version.apk")
            downloadedId = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            getSharedPreferences("updater", MODE_PRIVATE).edit().putLong("download_id", downloadedId).apply()
            updateAction?.text = "DESCARGANDO ACTUALIZACIÓN…"
            Toast.makeText(this, "Descargando actualización. Al terminar se abrirá el instalador.", Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(this, "No se pudo iniciar la descarga", Toast.LENGTH_LONG).show()
        }
    }

    private fun installDownloadedApk() {
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val uri = manager.getUriForDownloadedFile(downloadedId) ?: run {
            Toast.makeText(this, "La descarga no se completó correctamente", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
            updateAction?.text = "INSTALADOR DE ANDROID ABIERTO"
        } catch (_: Exception) {
            Toast.makeText(this, "Android no pudo abrir el instalador. Revisa el permiso de instalar apps.", Toast.LENGTH_LONG).show()
        }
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
        try { unregisterReceiver(downloadReceiver) } catch (_: Exception) { }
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