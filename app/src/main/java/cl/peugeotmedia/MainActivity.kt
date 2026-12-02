package cl.peugeotmedia

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val background = Color.rgb(15, 17, 21)
    private val foreground = Color.WHITE
    private val muted = Color.rgb(170, 176, 186)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = background
        window.navigationBarColor = background

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(background)
        }

        val title = TextView(this).apply {
            text = "PEUGEOT MEDIA"
            textSize = 28f
            setTextColor(this@MainActivity.foreground)
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
        }
        val subtitle = TextView(this).apply {
            text = "TU MÚSICA. TUS RADIOS. TU CAMINO."
            textSize = 12f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 36)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(section("SPOTIFY", "Acceso y control oficial: en desarrollo"))
        root.addView(section("RADIOS", "Emisoras chilenas e internacionales: en preparación"))
        root.addView(section("FAVORITOS", "Tus emisoras favoritas aparecerán aquí"))

        val footer = TextView(this).apply {
            text = "VERSIÓN DE PRUEBA 0.1.0"
            textSize = 11f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, 36, 0, 0)
        }
        root.addView(footer)
        setContentView(root)
    }

    private fun section(heading: String, detail: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 18)
            setBackgroundColor(Color.rgb(31, 35, 43))
        }
        val title = TextView(this).apply {
            text = heading
            textSize = 16f
            setTextColor(this@MainActivity.foreground)
        }
        val description = TextView(this).apply {
            text = detail
            textSize = 13f
            setTextColor(muted)
            setPadding(0, 8, 0, 0)
        }
        card.addView(title)
        card.addView(description)
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 14
        card.layoutParams = params
        return card
    }
}
