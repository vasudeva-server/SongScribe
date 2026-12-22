# Lint

Read `LintRule` first.

## Membership

- `songscribe.lint`
- `LintInputsDidChangeNotification`
- `AnnotationSquiggle`
- `LintCallout`
- `LintCalloutController`
- `LintMarkSelectionDidChangeNotification`
- `LintMarkWasHoveredNotification`
- `LintCalloutWasDismissedNotification`
- `LintToolTipPlacement`
- `Output`

## Rules

- Keep the lint report out of layout. The room for a "?" comes from the lyrics of the song, through
  the query that the linter also asks, so the layout and the linter cannot disagree on which notes
  have one.
- Let a `LintCheck` read only state that an edit of the song changes, and the active script it is
  given, because the `Linter` lints again only when one of the two changes.
- Announce each such change with a `LintInputsDidChangeNotification`, because what shows or obeys a
  finding asks for the report again only then.
- Keep `EditWasRefusedNotification` outside `LintInputsDidChangeNotification`, because the song
  is as it was, and `LintCalloutController` hides an open callout for every message of that root.
- Keep the play-with-repeats setting unchangeable while playback runs, because a
  finding never stops a running playback.
