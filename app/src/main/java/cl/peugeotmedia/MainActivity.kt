package cl.peugeotmedia

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val background = Color.rgb(10, 12, 16)
    private val panel = Color.rgb(27, 31, 40)
    private val foreground = Color.WHITE
    private val muted = Color.rgb(165, 172, 184)
    private val red = Color.rgb(235, 25, 48)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = background
        window.navigationBarColor = background

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 28, 20, 24)
            setBackgroundColor(this@MainActivity.background)
        }

        content.addView(label("ON THE ROAD", 27f, foreground, true))
        content.addView(label("MEDIA  •  YOUR MEDIA. YOUR ROAD.", 12f, muted, false).apply {
            setPadding(0, 4, 0, 22)
        })

        val player = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(20, 24, 20, 22)
            setBackgroundColor(panel)
        }
        val artwork = TextView(this).apply {
            text = "▂ ▅ ▇ ▆ ▃ ▅ ▇"
            textSize = 30f
            setTextColor(red)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(17, 19, 25))
            setPadding(12, 42, 12, 42)
        }
        player.addView(artwork, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        player.addView(label("REPRODUCTOR MUSICAL", 12f, red, true).apply {
            setPadding(0, 22, 0, 8)
        })
        player.addView(label("Tu música, en el camino", 21f, foreground, true))
        player.addView(label("Conecta Spotify o elige una radio", 14f, muted, false).apply {
            setPadding(0, 7, 0, 20)
        })

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        controls.addView(control("◀◀"))
        controls.addView(control("▶", true))
        controls.addView(control("▶▶"))
        player.addView(controls)
        content.addView(player, marginParams(bottom = 20))

        content.addView(label("EXPLORAR AUDIO", 15f, foreground, true).apply {
            setPadding(2, 0, 0, 12)
        })
        content.addView(section("SPOTIFY", "Conexión y controles oficiales: en desarrollo"))
        content.addView(section("RADIOS", "Emisoras de Chile y del mundo"))
        content.addView(section("FAVORITOS", "Guarda aquí tus emisoras preferidas"))

        content.addView(label("VERSIÓN DE PRUEBA 0.2.0", 11f, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        })

        val scroll = ScrollView(this).apply {
            setBackgroundColor(this@MainActivity.background)
            addView(content)
        }
        setContentView(scroll)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        }

    private fun control(value: String, highlighted: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = if (highlighted) 25f else 19f
            setTextColor(this@MainActivity.foreground)
            gravity = Gravity.CENTER
            setBackgroundColor(if (highlighted) red else Color.rgb(43, 48, 59))
            setPadding(22, 12, 22, 12)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(7, 0, 7, 0)
            layoutParams = params
        }

    private fun section(heading: String, detail: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 16, 18, 16)
            setBackgroundColor(panel)
        }
        card.addView(label(heading, 16f, foreground, true))
        card.addView(label(detail, 13f, muted, false).apply {
            setPadding(0, 7, 0, 0)
        })
        return card.apply { layoutParams = marginParams(bottom = 12) }
    }

    private fun marginParams(bottom: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = bottom }
}
