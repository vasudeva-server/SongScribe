# Lint

Read `LintRule` first.

## Membership

- `songscribe.lint`
- `LintInputsDidChangeNotification`
- `LintMarkGeometry`
- `LintMarkHit`
- `AnnotationSquiggle`
- `LintCallout`
- `LintCalloutController`
- `LintMarkSelectionDidChangeNotification`
- `LintMarkWasHoveredNotification`
- `LintCalloutWasDismissedNotification`
- `LintToolTipPlacement`
- `Output`

## Rules

- Keep the lint report out of layout, because the layout and the linter ask the song the same
  question about a missing lyric, and so cannot disagree on which notes show a "?".
- Let a `LintCheck` read only state that an edit of the song changes, and the active script it is
  given, because the `Linter` lints again only when one of the two changes.
- Announce each such change with a `LintInputsDidChangeNotification`, because what shows or obeys a
  finding asks for the report again only then.
- Keep `EditWasRefusedNotification` outside `LintInputsDidChangeNotification`, because the song
  is as it was, and `LintCalloutController` hides an open callout for every message of that root.
- Keep the play-with-repeats setting unchangeable while playback runs, because a
  finding never stops a running playback.
