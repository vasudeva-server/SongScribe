# Song Tempo

Read `Tempo` first.

## Membership

- `Tempo`
- `BeatsPerMinute`
- `QuarterNotesPerMinute`
- `TempoMarking`
- `BeatChange`
- `BeatUnit`
- `TempoMap`
- `MetronomeMarks`
- `SpeedOutOfRangeException`
- `StartingMark`
- `StartingMarkPrompt`
- `MetronomeAttachment`
- `MetronomeContent`
- `MetronomePrint`
- `TempoIO`
- `BeatUnitMapping`
- `PlaybackTempo`
- `TempoChangeAction`
- `BeatChangeAction`
- `SongTempoController`
- `MetronomeDialogController`
- `TempoDialog`
- `BeatChangeDialog`
- `TempoSection`
- `DurationListCellRenderer`
- `SongTempoMarkRenderer`
- `MetronomeRenderer`

## Rules

- Make the commands that add a tempo change or a beat change on the song's first element
  unavailable, because the song's own tempo applies there.
- Ask `Line.takesTempoChangeAt` before a command offers a tempo change, and `Line.takesBeatChangeAt`
  before one offers a beat change, because the document model does not refuse one inside a tuplet.
- Before an edit that can leave a mark on the song's first element, ask the user through
  `StartingMarkPrompt`, because the edit changes the tempo that the song starts with.
- Add no other first-element guard to the document model, because `MetronomeMarks` removes any
  mark that is left there.
- Ask `TempoMap` whether a mark is redundant, and never compare a mark with the mark before it,
  because a beat change is relative to the speed before it.
