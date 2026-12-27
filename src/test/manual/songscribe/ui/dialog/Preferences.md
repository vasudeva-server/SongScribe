# Preferences

Exercises: `PreferencesDialog`, `PreferencesOpenAction`, `Prefs`, `PrefsKey`, `PrefsValue`, `LengthUnit`, `StartupAction`, `Appearance`, `AppearanceManager`, `PageModel`, `PlaybackVolume`, `PlaybackTempo`, `PlaybackNoteDuration`, `TickSlider`, `SliderStep`, `Controls`, `Bindings`, `MidiController`, `ScalePlayer`, `PlaybackController`

## Units

2. The chosen units survive a restart of the application.

## Opening and lifetime

5. The dialog appears without a perceptible delay on the second and later openings.

## General tab

8. The chosen startup action is what the application does on its next launch with no file argument.
19. The chosen appearance, Light or Dark and the opposite of the system's, is what the application shows after a restart.

## Play tab

11. The volume slider's stops play at the volumes they are labelled with — a note at Softer is audibly quieter than the same note at Full.
16. With "play inserted notes" off, an inserted note is silent after a restart of the application.
17. Moving the volume slider while the song plays changes the loudness of the sounding note and makes no gap in it.

## Instruments tab

12. Selecting an instrument previews a note on that instrument.
13. Clicking an instrument that is already selected while no scale is playing previews it again, also after the arrow keys selected it, and also with Command held.
14. Selecting a different instrument while the scale is playing restarts the scale on the newly chosen one.
18. Clicking the instrument that is already selected while the scale is playing lets the scale continue without a restart.
20. The scale button during score playback silences the score and plays the scale.
21. Play in the main window during the scale silences the scale and plays the score, and nothing plays after the score ends.
