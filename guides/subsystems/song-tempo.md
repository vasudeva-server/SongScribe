# Song Tempo

Read `Tempo` first.

## Membership

- `Tempo`
- `BeatsPerMinute`
- `QuarterNotesPerMinute`
- `TempoMarking`
- `BeatChange`
- `TempoMap`
- `RedundantMarks`
- `RedundantMarkRule`
- `MetronomeAttachment`
- `TempoChangeAttachment`
- `BeatChangeAttachment`
- `MetronomePrint`
- `TempoIO`
- `PlaybackTempo`
- `TempoChangeAction`
- `BeatChangeAction`
- `SongTempoController`
- `MetronomeDialogController`
- `TempoChangeController`
- `BeatChangeController`
- `TempoDialog`
- `BeatChangeDialog`
- `TempoSection`
- `SongTempoMarkRenderer`
- `TempoChangeRenderer`

## Rules

- Make the commands that add a tempo change or a beat change on the song's first element
  unavailable, and add no guard or first-element tracking to the document model, because tracking
  would need undo brackets that span a transfer between elements and would break on emptied lines
  and cross-line displacement.
- Ask `TempoMap` whether a mark is redundant, and never compare a mark with the mark before it,
  because a beat change is relative to the speed before it.
