# Song Files

Read `SongFileLoader` first.

## Membership

- `SongFileLoader`
- `SongLoadResult`
- `SongFileWriter`
- `SongFormat`
- `OpenRequests`
- `PlatformFileDialog`
- `FileDialogStateStore`

## Rules

- Decide the format of a file only through `SongFormat`, and read the format of an opened song from the
  `format` of `SongLoadResult.Success`, never from a second test of the extension, because two tests that
  differ would make a save write MusicXML over a legacy file.
- Show a native file dialog only through `PlatformFileDialog`, because a file that the system asks for waits
  only while `OpenRequests` knows that a window is up, and a song that opens under a window replaces the song
  that the window is about.
- Show the alert for a file that does not open only from `ScoreView`.
- Give each refusal that `SongFileLoader` makes its own record of `SongLoadResult` when it shows its own
  alert, and one shared record when two refusals show the same alert, because the compiler then checks
  the list of alerts.
