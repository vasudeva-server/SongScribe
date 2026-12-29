# Load

Read `SongLoad` first.

## Membership

- `SongLoad`
- `LoadSession`
- `PendingMarks`
- `NoteOffsetLimits`
- `ElementInLine`
- `AttachmentLoadPass`
- `GlissandoLoadPass`
- `TupletContentLoadPass`
- `TerminalLoadPass`
- `BreathMarkLoadPass`
- `RefusedSongException`
- `SamePitchGracePairException`

## Rules

- Run a load-time fix-up that needs the built song in a stage of `SongLoad`, never in a reader or
  in the UI, because both readers load through it.
- Run a fix-up in the stage of the first phase whose state it needs.
