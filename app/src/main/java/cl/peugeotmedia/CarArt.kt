package cl.peugeotmedia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import java.io.ByteArrayOutputStream

/** Small icons drawn in code for the Android Auto tabs and folders, so none shows the warning triangle. */
object CarArt {
    const val STAR = "star"
    const val RADIO = "radio"
    const val NOTE = "note"
    const val SPOTIFY = "spotify"
    const val CLOCK = "clock"
    const val HEART = "heart"
    const val LIST = "list"

    private const val S = 256
    private val cache = HashMap<String, ByteArray>()

    /** [tile] false: white glyph on transparent (tab icon). true: coloured rounded tile (folder cover). */
    @Synchronized
    fun png(kind: String, tile: Boolean, color: Int): ByteArray = cache.getOrPut("$kind/$tile/$color") {
        val bitmap = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFFFFFFFF.toInt(); style = Paint.Style.FILL }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 18f; strokeCap = Paint.Cap.ROUND
        }
        if (tile) {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            canvas.drawRoundRect(RectF(0f, 0f, S.toFloat(), S.toFloat()), 44f, 44f, bg)
        }
        when (kind) {
            STAR -> {
                val path = Path()
                val cx = 128f; val cy = 132f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 88f else 38f
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val x = (cx + r * Math.cos(a)).toFloat(); val y = (cy + r * Math.sin(a)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, fill)
            }
            RADIO -> {
                canvas.drawCircle(128f, 128f, 20f, fill)
                for (r in floatArrayOf(52f, 86f)) {
                    val box = RectF(128f - r, 128f - r, 128f + r, 128f + r)
                    canvas.drawArc(box, -40f, 80f, false, line)
                    canvas.drawArc(box, 140f, 80f, false, line)
                }
            }
            NOTE -> {
                canvas.drawOval(RectF(52f, 160f, 104f, 200f), fill)
                canvas.drawOval(RectF(130f, 140f, 182f, 180f), fill)
                canvas.drawRect(96f, 62f, 110f, 180f, fill)
                canvas.drawRect(174f, 44f, 188f, 160f, fill)
                val beam = Path().apply { moveTo(96f, 62f); lineTo(188f, 44f); lineTo(188f, 76f); lineTo(96f, 94f); close() }
                canvas.drawPath(beam, fill)
            }
            SPOTIFY -> {
                canvas.drawCircle(128f, 128f, 96f, fill)
                val cut = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                }
                if (tile) cut.xfermode = null
                if (tile) cut.color = color
                var w = 20f
                for (dy in floatArrayOf(-34f, 0f, 32f)) {
                    cut.strokeWidth = w
                    val p = Path().apply { moveTo(78f, 112f + dy); quadTo(128f, 92f + dy, 178f, 118f + dy) }
                    canvas.drawPath(p, cut)
                    w -= 3f
                }
            }
            CLOCK -> {
                canvas.drawCircle(128f, 128f, 84f, line)
                canvas.drawLine(128f, 128f, 128f, 78f, line)
                canvas.drawLine(128f, 128f, 166f, 148f, line)
            }
            HEART -> {
                val path = Path().apply {
                    moveTo(128f, 208f)
                    cubicTo(20f, 130f, 50f, 40f, 128f, 92f)
                    cubicTo(206f, 40f, 236f, 130f, 128f, 208f)
                    close()
                }
                canvas.drawPath(path, fill)
            }
            else -> {
                for (i in 0 until 3) {
                    val y = 78f + i * 50f
                    canvas.drawCircle(70f, y, 11f, fill)
                    canvas.drawLine(104f, y, 196f, y, line)
                }
            }
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }
}
