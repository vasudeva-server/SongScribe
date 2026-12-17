# Design pass 32, *Report* — step 3, unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

**Counts.** Guards the proposal retires, `@Nullable` among them: **0**. Types it introduces to
carry an invariant the code now checks at runtime: **0**. The target holds no runtime check: the
one invariant it leaves to convention (a lint row's location is its finding's, step 2 D2) is
closed by C1 without a check, by removing the constructor that could break it. Every guard and
every `@Nullable` of the target is in C4 to C6.

## Decisions

None. Each item below has one sound form.

## Confirmations

**Decision:** confirmed as written, except C1 and C6, which carry their own lines.

### C1. `LintRow` becomes a final class with a private constructor and a factory `LintRow.of(LintFinding)` that takes the location from the finding — the form step 2 D2 deferred

**Decision:** confirmed, with `LintRow.of` package-private, not public: `StaffElement.location()`
throws for an element not in a line, so a public `of` is a precondition any caller can break, and
the only caller is `ReportRows.of` in the same package. A member of a class nested in an interface
can be package-private; a record's canonical constructor cannot, so the final class stays the form.

`LintRow` is `record LintRow(LintFinding finding, String location)` (`report/ReportRow.java:82`).
A record nested in an interface is public, and so is its canonical constructor, so
`new LintRow(finding, anyText)` compiles and shows a finding with a place that is not its own. The
only production caller is `ReportRows.lintRow` (`report/ReportRows.java:89`); `ide_find_references`
on `ReportRow.LintRow` finds no other `new`, and no test builds one.

Fix: `LintRow` is a `final class` of `ReportRow`'s `permits` list, with a private constructor taking
the finding and the `ElementLocation` of its element, and a public `static LintRow of(LintFinding)`
that calls `finding.element().location()` (`dom/ElementLocation`). The row holds the
`ElementLocation`, not the text, and `location()` formats it with
`Strings.REPORT_LOCATION_ELEMENT`, one-based, as `ReportRows.lintRow` does now
(`report/ReportRows.java:82-89`). The place is taken when the row is built, so a later edit that
removes the element does not break `location()`: `StaffElement.location()` throws unless the element
is in a line of its song (`dom/StaffElement.java`, `location()`).

- Lazy form ruled out: a record of the finding alone, with `location()` calling
  `finding.element().location()`. After an edit that removes the element, the panel still lists the
  old rows until `ReportPanel.showRows` replaces them (`ui/component/ReportPanel.java:223-230`), and
  a repaint in between calls `location()` from `getListCellRendererComponent` (`:424`), where
  `requireParentLine` throws.
- Record with a compact-constructor check ruled out: it would be a guard that a caller can
  trigger, the thing step 3 removes by construction.
- The class loses record equality. Nothing reads it: `ide_find_references` on `LintRow` shows the
  panel using a `LintRow` only for `mark()` (`ui/component/ReportPanel.java:219`) and a `switch`
  (`:431`), `ReportStatus` in a `switch` (`ui/component/ReportStatus.java:59`), and tests using
  `mark()` and `isInstance` (`src/test/java/songscribe/report/ReportRowsTest.java:111,128,163`;
  `src/test/java/songscribe/e2e/MessagesPanelDriver.java:183,193-194`). The selection restore
  compares only `ChangeRow`s (`ui/component/ReportPanel.java:234`).
- `ReportRows.lintRow` is deleted, and with it the import of `Strings` in `ReportRows`; `of` calls
  `LintRow.of(finding)`.

### C2. The place text of a lint row, moved from `ReportRows.lintRow` onto `LintRow`

The text is a function of the finding's element alone (`report/ReportRows.java:83-88`), so it is
statable without naming `ReportRows`. It moves into `LintRow.location()` with C1, as `ChangeRow`
already owns the text of its own place (`report/ReportRow.java:64-73`). No new type, so no item
for the move to wait on. If C1 is refused, the formatting stays in `ReportRows.lintRow`, and
`LintRow` stays a record.

### C3. `ChangeRow` stays a public record of one `ReportedChange`; its place text stays on `ChangeRow`

Any `ReportedChange` is a valid row, so the canonical constructor carries no invariant to protect
(`dom/ReportedChange.java:33`), and `ReportRows.of` (`report/ReportRows.java:69`) and the e2e test
(`src/test/java/songscribe/e2e/AttachmentNotHeldReportTest.java:98`) build it from one. The formatting of a
`LineRange` with `REPORT_LOCATION_LINE` and `REPORT_LOCATION_LINE_RANGE` is a rule of the Messages
panel's wording, not of `LineRange`: moving it to `dom/LineRange` would put panel strings in the
document model. It stays in `ChangeRow.lineLocation` (`report/ReportRow.java:64`). No `*Utils` or
`*Helper` exists in the target.

### C4. `ReportRow.location()` and `ChangeRow.location()` stay `@Nullable`

Answer of the three in `design.md`: honestly partial. A change may have no place:
`ReportedChange.where()` is `@Nullable` (`dom/ReportedChange.java:33`), and `CHANGE_ORDER` sorts
those first (`report/ReportRows.java:41-42`). A total form has to be a sentinel (`""`), which the
renderer could not tell from a place, or an `Optional`, which `design.md` rules out; a third form,
a separate variant for a change with no place, would reintroduce the second mode that
step 2 C2 refused. `LintRow.location()` stays non-null and states it by overriding with a non-null
return. The one reader tests it: `ReportPanel.getListCellRendererComponent` hides the place
(`ui/component/ReportPanel.java:424-427`).

### C5. The other `@Nullable` and guards in reach stay

- `WrappingText.setText(@Nullable String)` (`ui/component/ReportPanel.java:272`) overrides
  `JTextComponent.setText`, which accepts `null`; the signature is the JDK's, and C4's `location`
  is what passes `null` to it.
- `ReportPanel.showSelectedMark` passes `null` to `LintMarkSelectionDidChangeNotification` for a
  selection that is not a lint row (`ui/component/ReportPanel.java:219`). "No mark is selected" is
  honestly partial, and the notification is outside the target.
- The guard `index >= 0` of `ReportPanel.showRows` (`:237`) stays: `model.indexOf` answers `-1` for
  a change row that the new report no longer holds, and the edit that produced the new report
  can remove any change. A caller produces it.
- `ReportRows` (`report/ReportRows.java`), `ReportStatus` and `ToggleMessagesAction` hold no other
  `@Nullable`, guard, `throw` or `requireNonNull`: `ide_search_text` for `Nullable` over
  `report/**`, `ReportPanel`, `ReportStatus` and `ToggleMessagesAction` answers the lines above and
  the imports only.

### C6. The urgency order of `ReportStatus` stays the declaration order; `of` takes the maximum

**Decision:** confirmed. The con that rules out a rank field is that it is a second order that can
disagree with the ordinal, not that it is a magic number. The declaration-order constraint is
stated on the type at step 4.

`ReportStatus.of` loops over the rows and compares with `compareTo`, under the comment "the
constants are declared from the least urgent to the most"
(`ui/component/ReportStatus.java:54-66`). The order is the enum's own ordinal, the one total order
an enum already carries.

Fix: a private `static ReportStatus of(ReportRow)` holds the exhaustive `switch`, and the public
`of(ReportRows)` is `rows.rows().stream().map(ReportStatus::of).max(Comparator.naturalOrder())
.orElse(EMPTY)`. The comment on the loop moves to the Javadoc of the type, step 4's.

- Explicit rank field ruled out: a number on each constant is a magic number and is as easy to
  reorder wrongly as the declaration, and it adds a field that nothing else reads.
- A `set.contains(FINDINGS)` ladder ruled out: a new constant would need an edit in two places
  (the `switch` and the ladder) and the compiler checks only the first.
- Reordering the constants still compiles and changes the answer. That is the cost of any ordering
  an enum holds, and the pinning belongs to the test of step 5 (`src/test/java/songscribe/ui/component/ReportStatusTest.java`).
  The `EMPTY` that a row set answers when it is empty is the least constant by the same order, so
  `orElse(EMPTY)` names what the maximum of nothing is.

### C7. `ReportRows` has no operation to move

`ReportRows.of` holds the order of the rows, a rule of the list, and that is its owner
(step 2 C3). `rows()` is a total query. After C1 its body is the sort of the changes and the lint
rows.
