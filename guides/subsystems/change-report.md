# The Change Report

Read `ChangeReport` first.

## Membership

- `ChangeReport`
- `ChangeReport.Builder`
- `RecordedChange`
- `ChangePlace`
- `ChangeLines`
- `ReportedChange`
- `ChangeHeading`
- `ChangeReason`
- `ReportedPlace`
- `LineRange`
- `ReaderChanges`
- `songscribe.report`
- `ReportPanel`
- `MessagesSplit`
- `ReportStatus`
- `ToggleMessagesAction`

## Rules

- Tell the user about a change the song makes on its own only through the report of the edit or
  load that made it, never through a confirmation or an alert of its own, because the Messages
  panel is the one place the user learns what the song changed.
- Tell the user about a deleted line start of the lyrics through `LineStartPrompt`, the one exception,
  because the user must mark a new one.
- Tell the user about margins that a file states incompletely or in contradiction through an alert as
  well as the report, the second exception, because the whole page setup of the song is lost.
- Give a reason that is true in every situation that gives it, and give a `MarkDamage` reason only
  from code that loads a file, because an edit and a load often share the code that picks the reason.
- Report no removal that loses no information, such as a stranded key change an edit removes or
  a span merged into a neighbor of the same kind.
