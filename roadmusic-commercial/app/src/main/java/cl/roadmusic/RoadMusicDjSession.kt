package cl.roadmusic

/** Applies personalized cadence and speaks only while the player is between tracks. */
class RoadMusicDjSession(
    private val controller: RoadMusicDjController,
    private val preferences: RoadMusicDjPreferences,
    private val scripts: RoadMusicDjScriptGenerator = RoadMusicDjScriptGenerator()
) {
    fun onTrackBoundary(
        context: DjListeningContext,
        pauseQueue: () -> Unit,
        resumeQueue: () -> Unit
    ): Boolean {
        if (!controller.canSpeakNow() || !preferences.enabled) return false

        val now = System.currentTimeMillis()
        val minGapMs = preferences.minimumMinutesBetweenComments * 60_000L
        if (preferences.lastSpokenAt > 0L && now - preferences.lastSpokenAt < minGapMs) {
            return false
        }

        // Avoid repeating the same line: select another eligible script instead of
        // silently skipping the entire DJ segment.
        val script = scripts.next(context, preferences.lastScriptId)
        pauseQueue()
        val accepted = controller.speakAtSafeBoundary(script.text, resumeQueue)
        if (accepted) {
            preferences.markUsed(script.id, now)
        } else {
            // Never leave playback paused if speech could not be queued.
            resumeQueue()
        }
        return accepted
    }
}
