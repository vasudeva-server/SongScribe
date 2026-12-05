# Promote Manual Checks to E2E Tests

Abbreviations: MP `component/MessagesPanel.md`, KC `dialog/KeyChange.md`, SS
`dialog/SongSettings.md`, Pref `dialog/Preferences.md`, all under
`src/test/manual/songscribe/ui/`.

## Rules for every test

- Extend `E2ETest` in `src/test/java/songscribe/e2e/`. Write one test per path, never one per
  check.
- Build preconditions with real clicks or `loadFixture`. Load a fixture through `Fixtures` only.
- Call `performLayout(line)` after each mutation and before reading layout or coordinates.
- Open a modal dialog with `awaitDialog(trigger, dialogClass)`, or wait for one that a robot click
  opens with `awaitDialog(dialogClass)`. Do the same for an alert with `awaitAlert(trigger)` or
  `awaitAlert()`. Answer either with `pressButton`.
- Give each dialog control that the test drives a component name, in the same change as the test,
  as `guides/conventions/dialogs.md` states.
- Assert a color or an icon with `capture` and `containsColor` or `samePixels`, against the
  production color or icon. Capture `scoreView()` for anything an overlay paints, such as the
  insertion marker or a preview element.
- A duration selection does not survive a completed or aborted grace entry; select it again
  before each grace gesture.
- Run only the classes that cover the change, by name: `./scripts/test.sh e2e <Class>`.
- In the same change as the test, delete each promoted check from its checklist and leave its
  number unused. Delete a checklist that becomes empty.
- Record no result of a run in this plan.

## Phase 4: Findings

1. Propose unit tests for `KeyChangeDialogController`, `SongSettingsController` and the logic in
   `PreferencesDialog` in one table, and write them after approval.
2. Move the row logic out of `ReportPanel` into a new package, `songscribe.report`:
   - Add the record `ReportRows`, which holds `List<ReportRow>`. Its only factory is
     `ReportRows.of(Song song, ChangeReport changes)`.
   - Move the private sealed `Row` and its records `ChangeRow` and `LintRow` there as the public
     sealed `ReportRow`. A `LintRow` keeps its `LintMark`.
   - Move `CHANGE_ORDER`, the order that puts change rows before lint rows, and `changeRow`,
     `lintRow` and `lineLocation` into `ReportRows`. A row keeps its location as the display
     string from `Strings.get`.
   - State the order in the contract of `ReportRows.of`: changes with no place first, then by
     first line, changes at one line in report order, and every change row before every lint
     row.
   - Change `ReportStatus.of` to take `ReportRows`: `FINDINGS` when a `LintRow` is present, else
     `CHANGES` when a `ChangeRow` is present, else `EMPTY`. `ReportPanel.showRows` gets the rows
     and the status from one `ReportRows`. Rewrite `ReportStatusTest` for the new signature.
   - Keep in `ReportPanel`: the list model, the restore of a selected change row, the renderer
     and its badges, the selected-mark notification, and the show or hide on load.
   - Propose the unit tests of `ReportRows.of` from its contract, and write them after approval.
   - Delete MP 27 and its row in `remaining-manual-checks.md`.
