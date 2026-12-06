# RoadMusic Comercial — RoadMusic DJ (alpha)

This is a separate Android application project under `roadmusic-commercial/`. It does not change the existing `app/` project or the stable `main` branch.

## DJ profile selected
- Deep male-radio style: Spanish (Chile), slower delivery, lower pitch, prefer a provider voice labelled male when available.
- Personalized cadence: do not narrate every track. The local preference default is at least 12 minutes between comments.
- Original Spanish scripts, not copied from Spotify DJ.
- Local preferences; no mandatory account.

## Current implementation
- Standalone Android application shell (`applicationId = cl.roadmusic`).
- `RoadMusicDjController`: Android TextToSpeech initialization, voice selection fallback, speech callbacks, safe-boundary API, mute/enable support.
- `RoadMusicDjPreferences`: local enable state, cadence setting and last-spoken metadata.
- `RoadMusicDjScriptGenerator`: original comment templates based only on supplied listening context.
- `RoadMusicDjPlaybackCoordinator`: adapter contract to pause/resume the commercial app's existing queue at track boundaries.
- `RoadMusicDjSession`: enforces cadence, avoids repeating the previous line, pauses before speech and resumes after the utterance callback (including speech error completion).
- Demo button to verify that device TTS can speak.

## Player integration contract
1. Implement `RoadMusicDjPlaybackPort` using the commercial app's existing player controller.
2. Build a `DjListeningContext` from actual local library/history data; never fabricate listening statistics.
3. Call `RoadMusicDjPlaybackCoordinator.onTrackEnded(context)` after the current track ends and before the next item starts.
4. The coordinator pauses the existing queue, speaks once, then resumes it. Do not create a second music player.
5. For Android Auto, keep transport/session ownership in the existing MediaSession service and route pause/resume through that same owner.

## Current limitations
The adapter is now defined, but no production player is present in this standalone alpha yet, so it is not wired to real playback. Spotify history access, artist recommendation intelligence, Android Auto UI approval, and a tested APK remain unverified. Device voice availability and voice gender depend on the installed Android TTS engine.

## Build
Open this folder in Android Studio with Android Gradle Plugin 8.7.3 and Kotlin 2.0.21. The Android SDK 35 and JDK 17 are required.
