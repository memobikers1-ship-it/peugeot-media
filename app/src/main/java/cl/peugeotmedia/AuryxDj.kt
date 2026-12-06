package cl.peugeotmedia

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/** Voice host for AURYX; pauses the existing player and resumes it after the announcement. */
class AuryxDj(context: Context) : TextToSpeech.OnInitListener {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("auryx_dj", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var speaking = false
    private var lastTrackKey: String? = null
    private var resumeAfterSpeech: (() -> Unit)? = null

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }

    var intervalMinutes: Int
        get() = prefs.getInt("interval_minutes", 12).coerceIn(5, 45)
        set(value) { prefs.edit().putInt("interval_minutes", value.coerceIn(5, 45)).apply() }

    init { tts = TextToSpeech(app, this) }

    override fun onInit(status: Int) {
        val engine = tts
        ready = status == TextToSpeech.SUCCESS && engine != null
        if (!ready || engine == null) return
        val language = engine.setLanguage(Locale("es", "CL"))
        engine.setSpeechRate(0.91f)
        engine.setPitch(0.80f)
        engine.setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build())
        val spanishVoice = engine.voices?.filter { it.locale.language == "es" }
            ?.firstOrNull { it.name.contains("male", true) || it.name.contains("mascul", true) }
        if (spanishVoice != null) engine.voice = spanishVoice
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) ready = false
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { speaking = true }
            override fun onDone(utteranceId: String?) = finishSpeech()
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finishSpeech()
        })
    }

    fun onTrackChanged(
        trackKey: String,
        title: String,
        artist: String,
        wasPlaying: Boolean,
        pauseMusic: () -> Unit,
        resumeMusic: () -> Unit
    ) {
        val previous = lastTrackKey
        lastTrackKey = trackKey
        if (previous == null || previous == trackKey || !enabled || !ready || speaking || !wasPlaying) return
        val now = System.currentTimeMillis()
        val lastSpoken = prefs.getLong("last_spoken_at", 0L)
        if (lastSpoken > 0L && now - lastSpoken < intervalMinutes * 60_000L) return
        val song = title.ifBlank { "la canción anterior" }
        val performer = artist.ifBlank { "este artista" }
        val lines = listOf(
            "Seguimos en AURYX. Acabamos de escuchar $song, de $performer. Quédate por aquí, que la música continúa.",
            "En la ruta musical de AURYX sonó $song, de $performer. Vamos con más música para acompañarte.",
            "Buena elección para el camino. Ese fue $song, de $performer. Seguimos disfrutando la música en AURYX."
        )
        val line = lines[(now / 60_000L % lines.size).toInt()]
        val engine = tts ?: return
        pauseMusic()
        resumeAfterSpeech = resumeMusic
        val result = engine.speak(line, TextToSpeech.QUEUE_FLUSH, Bundle(), "auryx-dj-" + UUID.randomUUID())
        if (result == TextToSpeech.ERROR) finishSpeech()
        else prefs.edit().putLong("last_spoken_at", now).apply()
    }

    private fun finishSpeech() {
        main.post {
            speaking = false
            val resume = resumeAfterSpeech
            resumeAfterSpeech = null
            resume?.invoke()
        }
    }

    fun release() {
        resumeAfterSpeech = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
