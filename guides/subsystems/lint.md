# Lint

Read `LintRule` first.

## Membership

- `LintRule`
- `LintCheck`
- `Violation`
- `LintHeading`
- `LintFinding`
- `LintMark`
- `LintReport`
- `Linter`
- `LintInputsDidChangeNotification`
- `ReportRows`
- `ReportRow`
- `ReportPanel`
- `LintCallout`
- `LintCalloutController`
- `LintMarkSelectionDidChangeNotification`
- `LintMarkWasHoveredNotification`
- `LintCalloutWasDismissedNotification`
- `LintToolTipPlacement`

## Rules

- Keep the lint report out of layout, because whether an edit fits must never depend on a
  finding.
- Let a `LintCheck` read only state that an edit of the song changes, and the active script it is
  given, because the `Linter` lints again only when one of the two changes.
- Announce each such change with a `LintInputsDidChangeNotification`, because what shows or obeys a
  finding asks for the report again only then.
- Keep the play-with-repeats setting unchangeable while playback runs, because
  `LintRule.Flag.BLOCKS_PLAYBACK` never stops a running playback.
