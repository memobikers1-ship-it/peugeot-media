package cl.roadmusic

/** Applies the personalized cadence and selects one original line at a safe queue boundary. */
class RoadMusicDjSession(
    private val controller: RoadMusicDjController,
    private val preferences: RoadMusicDjPreferences,
    private val scripts: RoadMusicDjScriptGenerator = RoadMusicDjScriptGenerator()
) {
    fun onTrackBoundary(context: DjListeningContext, resumeQueue: () -> Unit): Boolean {
        if (!controller.canSpeakNow() || !preferences.enabled) return false

        val now = System.currentTimeMillis()
        val minGapMs = preferences.minimumMinutesBetweenComments * 60_000L
        if (preferences.lastSpokenAt > 0L && now - preferences.lastSpokenAt < minGapMs) {
            return false
        }

        val script = scripts.next(context)
        if (preferences.wasRecentlyUsed(script.id)) return false

        val accepted = controller.speakAtSafeBoundary(script.text, resumeQueue)
        if (accepted) preferences.markUsed(script.id, now)
        return accepted
    }
}
