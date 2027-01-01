# Preferences

Exercises: `PreferencesDialog`, `PreferencesOpenAction`, `Prefs`, `PrefsKey`, `PrefsValue`, `LengthUnit`, `StartupAction`, `Appearance`, `AppearanceManager`, `PaperSize`, `PlaybackVolume`, `PlaybackTempo`, `PlaybackNoteDuration`, `TickSlider`, `SliderStep`, `Controls`, `Bindings`, `MidiController`, `MidiOutput`, `SequencePlayer`, `ScalePlayer`, `NotePreview`, `NoteFeedback`, `PlaybackController`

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
22. Choosing another tempo while the song plays changes the speed of the song, which plays on from the same place.
24. With "play inserted notes" and "play selected notes" on, inserting a note and selecting a note each sound it.
25. With the volume at Softer, the first note that sounds after a restart of the application, before anything has played, is at that volume.

## Instruments tab

12. Selecting an instrument previews a note on that instrument.
13. Clicking an instrument that is already selected while no scale is playing previews it again, also after the arrow keys selected it, and also with Command held.
14. Selecting a different instrument while the scale is playing starts the scale again at its first note, on the new instrument.
20. Selecting instruments faster than a preview lasts sounds one preview at a time, and the last instrument selected still sounds for its full length.
21. A right click or a middle click on the instrument that is already selected plays nothing.
23. The scale button plays the scale on the selected instrument.
