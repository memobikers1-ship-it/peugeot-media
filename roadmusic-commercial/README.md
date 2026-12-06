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
- Demo button to verify that device TTS can speak.

## Player integration contract
The player must call `speakAtSafeBoundary(text) { resumeQueue() }` only after a track has ended and before starting the next item. Keep the queue paused while the utterance is spoken. For Spotify App Remote, issue pause/next/resume through the existing remote controller; for local Media3, coordinate the queue from the MediaSession service. Do not create a second music player.

The current alpha deliberately does not claim Spotify history access, artist recommendation intelligence, Android Auto UI approval, or a tested APK. Those require connecting the commercial app's own library/history and validating real playback on a device.

## Build
Open this folder in Android Studio with Android Gradle Plugin 8.7.3 and Kotlin 2.0.21. The Android SDK 35 and JDK 17 are required.
