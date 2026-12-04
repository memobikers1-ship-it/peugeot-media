package cl.peugeotmedia

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Favourite radios, saved on the phone and shared by the app and the car screen. */
object Favorites {
    private const val KEY = "ids"

    fun all(context: Context): Set<String> =
        context.getSharedPreferences("favorites", Context.MODE_PRIVATE).getStringSet(KEY, emptySet()) ?: emptySet()

    fun isFavorite(context: Context, id: String): Boolean = id in all(context)

    /** Returns true when the station is a favourite after the change. */
    fun toggle(context: Context, id: String): Boolean {
        val prefs = context.getSharedPreferences("favorites", Context.MODE_PRIVATE)
        val next = HashSet(all(context))
        val now = if (next.contains(id)) { next.remove(id); false } else { next.add(id); true }
        prefs.edit().putStringSet(KEY, next).apply()
        return now
    }
}

/** Station logos: downloaded once from the radio directory, squared and stored as small PNG files. */
object Logos {
    private const val SIZE = 256

    private fun dir(context: Context): File = File(context.filesDir, "logos").apply { mkdirs() }

    private fun file(context: Context, station: Station): File = File(dir(context), station.id + "_v2.png")

    private val bundledCache = HashMap<String, ByteArray?>()

    /** Logos shipped inside the app (assets/logos/<station id>.png) win over anything downloaded. */
    @Synchronized
    private fun bundled(context: Context, station: Station): ByteArray? = bundledCache.getOrPut(station.id) {
        try {
            val bytes = context.assets.open("logos/" + station.id + ".png").use { it.readBytes() }
            val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@getOrPut null
            val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawColor(0xFF000000.toInt())
            val side = SIZE * 0.72f
            val left = (SIZE - side) / 2
            canvas.drawBitmap(source, null, RectF(left, left, left + side, left + side), paint)
            val png = ByteArrayOutputStream()
            out.compress(Bitmap.CompressFormat.PNG, 100, png)
            png.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    fun cached(context: Context, station: Station): ByteArray? {
        bundled(context, station)?.let { return it }
        val f = file(context, station)
        return if (f.exists() && f.length() > 0) f.readBytes() else null
    }

    fun ensure(context: Context, station: Station) {
        if (bundled(context, station) != null) return
        if (file(context, station).exists()) return
        for (url in StationRepository.icons(context, station)) {
            if (download(context, station, url)) return
        }
    }

    private fun download(context: Context, station: Station, url: String): Boolean {
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 3000
            connection.readTimeout = 4000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 OnTheRoadMedia")
            connection.instanceFollowRedirects = true
            val bytes = connection.inputStream.use { it.readBytes() }
            connection.disconnect()
            if (bytes.isEmpty() || bytes.size > 3_000_000) return false
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth < 24 || bounds.outHeight < 24) return false
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= SIZE) sample *= 2
            val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return false
            val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawRoundRect(RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), 40f, 40f, paint)
            val box = SIZE * 0.56f
            val scale = minOf(box / source.width, box / source.height)
            val w = source.width * scale
            val h = source.height * scale
            val dst = RectF((SIZE - w) / 2, (SIZE - h) / 2, (SIZE + w) / 2, (SIZE + h) / 2)
            paint.isFilterBitmap = true
            canvas.drawBitmap(source, null, dst, paint)
            val png = ByteArrayOutputStream()
            out.compress(Bitmap.CompressFormat.PNG, 100, png)
            file(context, station).writeBytes(png.toByteArray())
            return true
        } catch (_: Exception) {
            return false
        }
    }

    /** Downloads every missing logo, four at a time. Blocking. */
    fun prefetchAll(context: Context) {
        val pending = Stations.all.filter { !file(context, it).exists() && StationRepository.icons(context, it).isNotEmpty() }
        if (pending.isEmpty()) return
        val pool = Executors.newFixedThreadPool(8)
        pending.forEach { station -> pool.execute { ensure(context, station) } }
        pool.shutdown()
        pool.awaitTermination(150, TimeUnit.SECONDS)
    }
}
