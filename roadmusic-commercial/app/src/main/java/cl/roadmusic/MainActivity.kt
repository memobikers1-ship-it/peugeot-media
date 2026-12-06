package cl.roadmusic

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Small commercial-app shell used to exercise the DJ engine before player integration. */
class MainActivity : Activity() {
    private lateinit var dj: RoadMusicDjController
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dj = RoadMusicDjController(this, RoadMusicDjPreferences(this))
        status = TextView(this).apply {
            text = "DJ listo · voz de radio · modo personalizado"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(0xFFF4F1FA.toInt())
        }
        val test = Button(this).apply {
            text = "Probar locución"
            setOnClickListener {
                dj.speakAtSafeBoundary(
                    "Bienvenido a RoadMusic. Ya tenemos preparada una selección para acompañar tu camino."
                ) { status.text = "Locución terminada · listo para continuar" }
                status.text = "RoadMusic DJ está hablando…"
            }
        }
        val toggle = Button(this).apply {
            text = "Activar / silenciar DJ"
            setOnClickListener {
                val enabled = !dj.preferences.enabled
                dj.preferences.enabled = enabled
                text = if (enabled) "Silenciar DJ" else "Activar DJ"
                status.text = if (enabled) "DJ activado" else "DJ silenciado"
            }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
            setBackgroundColor(0xFF0B0B10.toInt())
            addView(status)
            addView(test)
            addView(toggle)
        }
        setContentView(root)
    }

    override fun onDestroy() {
        if (::dj.isInitialized) dj.release()
        super.onDestroy()
    }
}
