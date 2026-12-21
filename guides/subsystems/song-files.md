# Song Files

Read `SongFileLoader` first.

## Membership

- `SongFileLoader`
- `SongLoadResult`
- `SongFileWriter`
- `SongFormat`

## Rules

- Decide the format of a file only through `SongFormat`, and read the format of an opened song from the
  `format` of `SongLoadResult.Success`, never from a second test of the extension, because two tests that
  differ would make a save write MusicXML over a legacy file.
- Show the alert for a file that does not open only from `ScoreView.openFile`.
- Give each refusal that `SongFileLoader` makes its own record of `SongLoadResult` when it shows its own
  alert, and one shared record when two refusals show the same alert, because the compiler then checks
  the list of alerts.
