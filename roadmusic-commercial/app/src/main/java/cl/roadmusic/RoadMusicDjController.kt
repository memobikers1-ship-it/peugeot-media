package cl.roadmusic

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * Speech layer for RoadMusic DJ.
 * Call speakAtSafeBoundary only when the music queue is between tracks. The caller owns
 * queue pause/resume so Spotify Remote and local Media3 playback can each integrate safely.
 */
class RoadMusicDjController(
    context: Context,
    val preferences: RoadMusicDjPreferences,
    private val onReady: ((Boolean) -> Unit)? = null
) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var initialized = false
    private var speaking = false
    private var pending: Pair<String, (() -> Unit)?>? = null

    init { tts = TextToSpeech(appContext, this) }

    override fun onInit(status: Int) {
        initialized = status == TextToSpeech.SUCCESS
        val engine = tts
        if (initialized && engine != null) {
            val languageResult = engine.setLanguage(Locale("es", "CL"))
            engine.setSpeechRate(0.91f)
            engine.setPitch(0.82f)
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            val maleVoice = engine.voices
                ?.filter { it.locale.language == "es" }
                ?.firstOrNull { it.name.contains("male", ignoreCase = true) ||
                    it.name.contains("mascul", ignoreCase = true) }
            if (maleVoice != null) engine.voice = maleVoice
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { speaking = true }
                override fun onDone(utteranceId: String?) = finishPending()
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finishPending()
            })
            if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                languageResult == TextToSpeech.LANG_NOT_SUPPORTED) initialized = false
        } else initialized = false

        onReady?.invoke(initialized)
        if (initialized) pending?.let { speakNow(it.first, it.second) }
    }

    fun speakAtSafeBoundary(text: String, onFinished: (() -> Unit)? = null): Boolean {
        if (!preferences.enabled || text.isBlank() || speaking) return false
        pending = text to onFinished
        if (initialized) speakNow(text, onFinished)
        return true
    }

    fun canSpeakNow(): Boolean = preferences.enabled && initialized && !speaking

    private fun speakNow(text: String, onFinished: (() -> Unit)?) {
        val engine = tts ?: return
        val id = "roadmusic-dj-" + UUID.randomUUID().toString()
        pending = text to onFinished
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
        if (result == TextToSpeech.ERROR) finishPending()
    }

    private fun finishPending() {
        main.post {
            speaking = false
            val callback = pending?.second
            pending = null
            preferences.lastSpokenAt = System.currentTimeMillis()
            callback?.invoke()
        }
    }

    fun release() {
        pending = null
        speaking = false
        tts?.stop()
        tts?.shutdown()
        tts = null
        initialized = false
    }
}
