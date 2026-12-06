package cl.roadmusic

/**
 * Small adapter boundary between the DJ engine and the commercial app's existing player.
 * Implement this port with the current queue controller (Media3 or Spotify Remote); do not
 * instantiate another player for DJ speech.
 */
interface RoadMusicDjPlaybackPort {
    fun pauseQueue()
    fun resumeQueue()
}

/** Call on the gap after a track ends and before the next track is started. */
class RoadMusicDjPlaybackCoordinator(
    private val playback: RoadMusicDjPlaybackPort,
    private val session: RoadMusicDjSession
) {
    fun onTrackEnded(context: DjListeningContext): Boolean =
        session.onTrackBoundary(
            context = context,
            pauseQueue = { playback.pauseQueue() },
            resumeQueue = { playback.resumeQueue() }
        )
}
