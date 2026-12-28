# Playback

Read `MidiSequenceBuilder` first.

## Membership

- `songscribe.midi`
- `songscribe.ui.playback`
- `PlayOrder`
- `PlaybackStateDidChangeNotification`
- `MidiAvailabilityDidChangeNotification`

## Rules

- Write every sequence through `PlaybackTrack`, because each sequence must leave the channel as the
  next sound expects it.
- Read no stored preference in `songscribe.midi`; have the caller pass each choice in.
- Take the instrument of anything that sounds from `MidiController.chosenProgram` or
  `MidiController.InstrumentState.programFor`, never from the stored program, because the sound file can lack it.
- Set the normal expression of `PlaybackChannel` before a note that no sequence holds, because the Java
  sequencer resets every controller when it stops.
