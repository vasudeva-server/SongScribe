# Preferences

Exercises: `PreferencesDialog`, `PreferencesOpenAction`, `Prefs`, `PrefsKey`, `PrefsValue`, `LengthUnit`, `StartupAction`, `Appearance`, `AppearanceManager`, `PageModel`, `PlaybackVolume`, `PlaybackTempo`, `PlaybackNoteDuration`, `TickSlider`, `SliderStep`, `Controls`, `Bindings`, `MidiController`

## Units

2. The chosen units survive a restart of the application.

## Opening and lifetime

5. The dialog appears without a perceptible delay on the second and later openings.

## General tab

8. The chosen startup action is what the application does on its next launch with no file argument.

## Play tab

11. The volume slider's stops play at the volumes they are labelled with — a note at Softer is audibly quieter than the same note at Full.

## Instruments tab

12. Selecting an instrument previews a note on that instrument.
13. Clicking an instrument that is already selected previews it again.
14. Selecting a different instrument while the scale is playing restarts the scale on the newly chosen one.
