# Running Metronome

A cadence metronome for runners. Set your steps per minute, hit **Start run**, lock your phone and go. It keeps ticking in your pocket and plays on top of your music without pausing it.

<p>
  <img src="docs/screenshot-app.png" width="300" alt="App screen">
  &nbsp;
  <img src="docs/screenshot-lockscreen.png" width="420" alt="Lock-screen controls">
</p>

## Features

- **Steady timing.** Clicks are mixed straight into the audio stream, so the tempo doesn't drift, even with the screen off.
- **Plays over your music.** It never takes audio focus, so Spotify or YouTube Music keep playing underneath.
- **Media controls like a music app.** Lock screen, notification shade and headset buttons: play/pause, −5 / +5 steps per minute, and stop.
- **Pause and resume** a run without losing your time and step count.
- **Lots of ways to set the tempo (60–240 SPM):** drag the dial, hold − / +, use presets (150 to 190), or tap along.
- **Pace label** for the current cadence (Easy jog, Steady, Tempo, Sprint…), orbital cadence arc, and live beat dots below the dial.
- **Sound & beat sheet** with 4 generated sounds (Click, Beep, Wood, Bell), optional accent every 2, 3 or 4 steps, and volume control.
- **Health Connect (optional)** to track actual steps (today and per-run) and live **Actual SPM** cadence.
- **Black Galaxy OLED theme** with a deep-space nebula backdrop. Settings are remembered between launches.

## Install

Download the latest `RunningMetronome-*.apk` from [Releases](../../releases) and open it on your phone. You may need to allow installing apps from your browser or file manager. Requires Android 11 or newer.

## Build from source

Open the project in Android Studio, or:

```bash
./gradlew assembleDebug
```

To sign release builds, create a `keystore.properties` file (it's gitignored) in the project root:

```properties
storeFile=/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

then run `./gradlew assembleRelease`. If that file is missing, release builds are signed with the debug key.

## How it works

| File | Role |
| --- | --- |
| `audio/ClickEngine.kt` | Streams PCM through `AudioTrack` and places each click at an exact sample position |
| `audio/ClickSounds.kt` | Generates the click sounds |
| `MetronomeService.kt` | Foreground media-playback service with a `MediaSession` and media-style notification |
| `Metronome.kt` | Shared state: settings, play state, session time and steps |
| `HealthConnectSteps.kt` | Reads actual step counts from Health Connect and computes live Actual SPM cadence |
| `ui/MetronomeScreen.kt` | Jetpack Compose UI (Black Galaxy theme & Sound & beat sheet) |

## Privacy

The app collects no data. See [PRIVACY.md](PRIVACY.md).

## License

MIT. See [LICENSE](LICENSE).
