# Design pass 32, *Report* — step 2, class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

## Decisions

### D1. Which type owns the rule that turns the rows into a `ReportStatus`

**Decision:** A. `ReportStatus.of` maps each row to its status with an exhaustive `switch` over the
sealed `ReportRow`, and answers the most urgent, or `EMPTY` for no row; the type stays in
`ui/component`. The form of the urgency order is step 3's. C is not taken because it still needs
A's `switch` and adds nothing: urgency serves only the toolbar icon
(`ui/action/ToggleMessagesAction.java:70-71`) and the hide on load (`ui/component/ReportPanel.java:206-207`),
both UI. (An exhaustive `switch` in `ui` from status to icon would be the same layering as
`ReportPanel.java:430`, so C's stated con does not hold.)

`ReportStatus.of` (`ui/component/ReportStatus.java:53-65`) asks the row list twice with
`Class::isInstance` (`:56`, `:60`) and answers `EMPTY` when neither matches. `ReportRow` is sealed
(`report/ReportRow.java:29`), but nothing here is exhaustive: a third variant compiles, and a report
that holds only rows of that variant gets `EMPTY` and the icon of an empty panel, and
`ReportPanel.documentDidLoad` (`ui/component/ReportPanel.java:206-207`) hides the panel on it.
`ReportStatus` also holds the icon of each status (`:34-39`, `icon(int)` at `:67`), read by
`ToggleMessagesAction.setStatus` (`ui/action/ToggleMessagesAction.java:70`).

**Structure A — `ReportStatus` owns the rule, and states it for each variant.** `ReportStatus.of`
maps each row to its status with a `switch` over the sealed `ReportRow`, and answers the most
urgent one, or `EMPTY` for no row. The type stays in `ui/component`. It is the form
`ReportPanel.CellRenderer` already uses for the badge of a row (`ui/component/ReportPanel.java:430-433`).

- Pro: a new variant of `ReportRow` does not compile until `ReportStatus` gives it a status. The
  rule and the icons stay in one type.
- Con: "most urgent" then needs an order of the constants. If it is their declaration order
  (`EMPTY`, `CHANGES`, `FINDINGS` at `:34-39`), a reorder of the constants changes the answer and
  still compiles. Step 3 decides the form of the order.

**Structure B — `ReportRows` answers which kinds of row it holds, and `ReportStatus.of` ranks the
answers.** `ReportRows.of` builds the change rows and the lint rows from two separate lists
(`report/ReportRows.java:70`, `:72-74`), so it can answer without a type test.

- Pro: no type test on a row in `ReportStatus`. `ReportRows` can hold the two kinds as two typed
  lists, which makes "every change row comes before every lint row" (`report/ReportRows.java:56`)
  a fact of the structure.
- Con: the failure above stays. A third variant compiles, `ReportRows` gets a third query, and
  `ReportStatus.of` still answers `EMPTY` for it until someone remembers to rank it.

**Structure C — the status moves to `report`, as `ReportRows.status()`, and the icons stay in the
UI.**

- Pro: the rule sits with the rows, and `ReportRows` needs no consumer to classify it.
- Con: the icon of a status then needs a second type or a `switch` in `ui`, read by
  `ToggleMessagesAction.setStatus` (`ui/action/ToggleMessagesAction.java:70`), so the status and
  its icon are one concept in two places. The other form of C, moving `icon(int)` too, puts
  `javax.swing.Icon` and `GraphicUtils` into `report`, which imports no Swing type today
  (`report/ReportRows.java:22-34`, `report/ReportRow.java:22-24`). C by itself also does not make
  the rule exhaustive: it needs the `switch` of A inside `report`.

I lean to A: it is the only structure that removes the one failure the code shows, and mapping a
row to a status is the same kind of rule as mapping a row to a badge, which the UI owns at
`ui/component/ReportPanel.java:430-433`. The app acts the same under all three.

### D2. Whether a row holds the texts, or the change or finding it shows

**Decision:** B. `ChangeRow` holds its `ReportedChange`; `LintRow` holds its `LintFinding` and the
location text taken when the row is built. `heading()`, `description()`, `LintRow.mark()` and
`ChangeRow.location()` derive from the source. Step 3 decides the form that stops a caller from
supplying a lint location that is not its finding's (the advisor's direction: the row builds it from
the finding alone). The selection restore is unchanged: `ReportedChange` has value equality
throughout (`dom/ReportedChange.java`).

`ChangeRow(String heading, @Nullable String location, String description)` and
`LintRow(String heading, String location, String description, LintMark mark)`
(`report/ReportRow.java:43`, `:50`) are records nested in a public interface, so both constructors
are public. Each takes three adjacent `String`s that a call site can transpose, and `LintRow`
takes a mark that need not be the mark of the finding its texts came from. Production builds a row
in two places only, `ReportRows.changeRow` (`report/ReportRows.java:87`) and `ReportRows.lintRow`
(`:101`): `ide_find_references` on `ReportRow.ChangeRow` and on `ReportRow.LintRow`, scope `src/**`,
gives those two `new` expressions and one in a test
(`src/test/java/songscribe/e2e/AttachmentNotHeldReportTest.java:92`). Every component but the
location of a lint row is a function of the source: `change.heading().text()`,
`change.reason().text()`, the lines of `change.where()` (`report/ReportRows.java:84-87`),
`finding.heading().text()`, `finding.description()`, `finding.mark()` (`:94`, `:101`).

**Structure A — a row holds the texts (today).**

- Pro: a row is a plain value of what the user reads, and a test states an expected row as three
  texts (`src/test/java/songscribe/e2e/AttachmentNotHeldReportTest.java:86-88`).
- Con: nothing ties the heading, the description and the mark of a row to one change or one
  finding, and nothing stops the three `String`s from being passed in another order. The row type
  owns neither invariant; `ReportRows` keeps both by convention.

**Structure B — a row holds its source.** `ChangeRow` holds its `ReportedChange`, and `LintRow`
holds its `LintFinding` and the location text taken when the row was built. `heading()`,
`description()` and `LintRow.mark()` are derived from the source, and so is `ChangeRow.location()`.
The location of a lint row stays stored, because `StaffElement.location()` needs the element to be
in a line of its song (`dom/StaffElement.java`, Javadoc of `location()`), and a finding may name an
element that a later edit removed.

- Pro: a row cannot show the heading of one finding with the mark or the description of another,
  and no constructor takes two `String`s. The row type owns the invariant.
- Con: `LintRow` still accepts a location text that is not the location of its finding; step 3
  decides the form that closes it. `LintRow.mark()` then answers a new record on each call
  (`LintFinding.mark()` builds one), so a consumer compares marks with `equals`; the one
  production reader, `ReportPanel.showSelectedMark` (`ui/component/ReportPanel.java:219`), only
  posts the mark.

I lean to B, because A's con is a state the type permits and B's are a narrower form of the same
con and a rule `lint` already imposes. I am not certain that a row as a snapshot of texts has no
reader that needs it: the selection restore of `ReportPanel.showRows`
(`ui/component/ReportPanel.java:234-239`) compares a `ChangeRow` of the previous report with the
rows of the new one by record equality, which under B is the equality of `ReportedChange` (a
record of `heading`, `reason`, `where`) and gives the same answer. The app acts the same under
both.

## Confirmations

**Decision:** confirmed as written, except C3, which carries its own line.

### C1. `ReportRows.of` and `ReportRows.lintRow` take a `Song` that nothing reads — delete the parameter

`ReportRows.of(Song song, LintReport lintReport, ChangeReport changes)`
(`report/ReportRows.java:66`) passes `song` only to `lintRow` (`:73`), and the body of `lintRow`
(`:93-102`) never reads it: in the file, `song` occurs as code at `:66`, `:73` and `:93` only, and
otherwise in Javadoc (`:52-53`, `:91`). The parameter states a precondition and carries nothing: each finding's
element must be in a line of its song, because `lintRow` calls `mark.element().location()` (`:95`).
The one production caller meets it: `ReportPanel.showRows` (`ui/component/ReportPanel.java:226`)
takes the report from `ScoreView.getLintReport()`, and `Linter.getReport` lints again when the
song's revision or the script changed (`lint/Linter.java`, `getReport`).

Fix: remove `song` from `of` and from `lintRow`, with the Javadoc of `lintRow` (`:90-92`), at the
callers `ui/component/ReportPanel.java:226`,
`src/test/java/songscribe/report/ReportRowsTest.java:106`, `:127`, `:158`, `:190`,
`src/test/java/songscribe/ui/component/ReportStatusTest.java:74` and
`src/test/java/songscribe/e2e/MessagesPanelMarksTest.java:99` (`ide_find_references` on
`songscribe.report.ReportRows`). Step 4 states the precondition on `of`.

### C2. `ReportRow` stays a sealed interface of two variants

What varies between the rows is their source, and the consumers branch on exactly that: the badge
(`ui/component/ReportPanel.java:430-433`), the mark a selected row shows (`:219`) and which
selection an update restores (`:234`). One record with a `@Nullable LintMark` was possible; its con
is that each of those three sites would branch on whether `mark` is null, a mode held in a
nullable, and the `switch` at `:430` would stop being exhaustive.

### C3. `ReportRows` stays a type, and is not dissolved into `List<ReportRow>`

**Decision:** confirmed, on the order invariant alone: a bare `List<ReportRow>` at
`ui/component/ReportPanel.java:229` or in `ReportStatus.of` carries no reading order, and the
private constructor with `of` does. "A class with only static members" names nothing that breaks.

`ReportRows` has a private constructor (`report/ReportRows.java:47`) and one factory, so every
instance is in the reading order that `of` promises (`:56-60`), and `ReportPanel.showRows` shows
`rows()` as it comes (`ui/component/ReportPanel.java:229`). Returning a `List<ReportRow>` from a
static method was possible; its con is that `ReportRows` becomes a class with only static members
and no instance, and a list at `ReportPanel.java:229` or at `ReportStatus.of` no longer says it is
a report in reading order.

### C4. No type is abstracted over `ReportedChange` and `LintFinding`

Both give a heading with `text()` and a description, and `ReportRows.changeRow` and `lintRow`
(`report/ReportRows.java:83-102`) read them in the same shape. They stay two unrelated types in
`dom` and `lint`: `ReportRow` is the type in which the two meet, and a shared supertype would be a
second one for the same concept, in a package that neither `dom` nor `lint` depends on today.

### C5. The selection restore of `ReportPanel.showRows` identifies a change row by its value — stays

`ReportPanel.showRows` selects the row of the new list that equals the `ChangeRow` selected before
(`ui/component/ReportPanel.java:234-239`). After an edit the change report is a new one
(`:186`), so an equal row there is another change with the same heading, place and reason, and it
is selected. A change has no identity beyond those three (`ReportedChange` is a record of
`heading`, `reason`, `where`), the user sees the same row, and a selected change row does nothing
but show as selected (`:219` posts no mark for it). No type is added for it.

### C6. No other dead member

Each query is `ide_find_references` with scope `project_production_files`, or the usages listed
from `ide_find_references` on the type:

- `ReportRow.heading()`, `location()`, `description()`: read at
  `ui/component/ReportPanel.java:424-428`.
- `ReportRow.LintRow.mark()`: read at `ui/component/ReportPanel.java:219`.
- `ReportRows.rows()`: read at `ui/component/ReportPanel.java:229` and
  `ui/component/ReportStatus.java:54`.
- `ReportRows.CHANGE_ORDER`: read at `report/ReportRows.java:70`.
- `ReportStatus.of`: called at `ui/component/ReportPanel.java:230`. `ReportStatus.icon(int)`:
  called at `ui/action/ToggleMessagesAction.java:71`. `EMPTY` is read at
  `ui/component/ReportPanel.java:122`, `:206` and `ui/action/ToggleMessagesAction.java:60`;
  `CHANGES` and `FINDINGS` are answered by `of` (`ui/component/ReportStatus.java:57`, `:61`).

The only dead state is the `Song` parameter of C1.
