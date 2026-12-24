# Split screen with live cadence

Status: built. Uses the system font, not Space Grotesk. Accuracy: the owner reported that the numbers matched; not confirmed from the phone, where activity access showed as not granted.

## Intent

The app plays a click but cannot tell whether the runner is on it. The new main screen puts
the beat and the runner's real cadence one above the other, with the simplest way to change
the beat. Reading of "why" (correct if wrong): help the runner actually hit their cadence.

Chosen look: design 10, "Split", on the design canvas
(https://claude.ai/artifact/LgXLrSga9qcPrvwQstL23g).

## Goals

- Change the beat with large − and + buttons, always on screen.
- Show live cadence from the runner's own steps.
- Keep what works today: accurate click, plays over music, lock-screen controls.

## Not in this version

Click that fades out when on pace, "find my cadence", run history, a watch app.

## Screen

| Area | Content |
|---|---|
| Top half, lime `#d9f24f` | "The beat", target number, − and + (hold to repeat) |
| Bottom half, near-black `#17180f` | "Your feet", live cadence, run time |
| Control bar | Start run; while running: Stop and Pause; while paused: Stop and Resume |

Text on the dark half and main button: `#f5f6ee`. Font: Space Grotesk.

Choices made here that the mockup did not show:

- **Tap the target number** to open a panel with the presets (150, 160, 170, 175, 180, 190),
  tap tempo, and sound, accent and volume. A small "More" hint under the number shows it opens.
- The target number pulses on each beat (replaces the beat dots).
- The pace label, step counts and galaxy backdrop are removed.
- Halves and numbers shrink to fit small screens; the control bar always stays visible.

## Live cadence

- Source: the phone's step detector (`Sensor.TYPE_STEP_DETECTOR`).
- Value: steps per minute over the last 10 seconds, from the times between steps.
- Shows "—" until 6 steps have arrived, and again after 3 seconds with no step.
- Listens only while a run is playing and the app is on screen.
- Permission: "Physical activity" (`ACTIVITY_RECOGNITION`), asked on the first Start run.
- Refused: the click works as normal; the bottom half offers "Allow step counting", which
  opens the app's settings if Android will no longer ask.
- No step sensor: the bottom half shows the run time and says cadence is not available.
- The calculation is a plain Kotlin class with unit tests, like `TapTempo`.

## Health Connect

Removed: its cadence is an average over late-arriving data. This also removes "today's
steps", its permission, banner and dependency. `PRIVACY.md` and `README.md` are updated.

## Approaches

| Approach | Trade-off |
|---|---|
| **Step detector (chosen, builder's pick)** | Updates live, little code and battery; accuracy varies by phone |
| Raw accelerometer with own step counting | More control; much more work and testing |
| Health Connect, as today | Nothing new to build; too late to be live |

## First step: accuracy test

Before the screen is built, a throwaway build shows the detector's cadence on the real phone.
Pass: within 3 steps a minute of a hand count, carried the way the runner carries it.
If it fails, come back to this design before going on.

## Left to the builder

Exact sizes and spacing, code structure, how the panel is laid out.
Space Grotesk has to be downloaded into the app (open licence); ask before downloading.
