# Promote Manual Checks to E2E Tests

Abbreviations: LE `component/LyricEditor.md`, MP `component/MessagesPanel.md`, Ann
`dialog/Annotation.md`, BC `dialog/BeatChange.md`, TC `dialog/TempoChange.md`, KC
`dialog/KeyChange.md`, SS `dialog/SongSettings.md`, Pref `dialog/Preferences.md`, all under
`src/test/manual/songscribe/ui/`.

## Rules for every test

- Extend `E2ETest` in `src/test/java/songscribe/e2e/`. Write one test per path, never one per
  check.
- Build preconditions with real clicks or `loadFixture`. Load a fixture through `Fixtures` only.
- Call `performLayout(line)` after each mutation and before reading layout or coordinates.
- Open a modal dialog with `awaitDialog(trigger, title)`. Wait for one that a robot click opens
  with `awaitDialog(title)`. Answer it with `pressButton`.
- Assert a color or an icon with `capture` and `containsColor` or `samePixels`, against the
  production color or icon. Capture `scoreView()` for anything an overlay paints, such as the
  insertion marker or a preview element.
- A duration selection does not survive a completed or aborted grace entry; select it again
  before each grace gesture.
- Run each new class by name: `./scripts/test.sh e2e <Class>`. Run each class alone once, then
  with `KeyMoveStrandsKeyChangeTest`, `GraceEntryTest` and `SaveBlockedByLintTest`, to catch
  state that leaks between classes.
- In the same change as the test, delete each promoted check from its checklist and leave its
  number unused. Delete a checklist that becomes empty.
- Record no result of a run in this plan.

## Phase 1: Lyric editor tests

Read `guides/subsystems/lyrics.md` and `guides/concepts/lyrics.md` first. Drive the editor as
`LyricEditorAcrossLineBreakTest` does: Edit Lyric through `clickAction`, keys by `KeyEvent`s
dispatched on `scoreView().getActiveLyricEditor()`. Put the editor helpers in the abstract
`LyricEditorE2ETest`, which each lyric editor class extends.

| Test | Promotes | Observe |
|---|---|---|
| A hyphen on a line's last note reaches the line end, one hyphen cell stands in front of the next line's first syllable, and the score scrolls to show the next line with the editor open on its first note | LE 1, LE 3 | `LayoutResult.getLyricConnectors()` on both lines (`kind`, `sourceElementIndex`, `endXSs`) against `Song.getLineWidthSs()`; `LineComponent.getVisibleRect()` against its size; `getActiveLyricEditor().getActiveElement()` |
| A long syllable on a line's last note closes the line up so a hyphen shows inside the staff | LE 2 fit clause | the connector's `endXSs` against the staff width and `overflowsStaffWidth()`; load the fixture `long-last-syllable`, made by hand in SongScribe |
| A syllable the line cannot hold shows the alert and leaves the editor open | LE 2 alert clause | the alert titled `Strings.ALERT_TITLE_LINE_TOO_FULL` |
| `-`, `_` and `=` on the last note before a repeat, and `_` in an empty editor on the first note after one, each beep once and change nothing | LE 5 | `LyricNotes.notation(song)` before and after; `UIUtils.beep` counted by a static mock opened on the event thread |
| A melisma across a line break starts on the next line where the continued tie starts, and while either of its notes plays, both lines highlight that note | LE 4 | the leading connector's `startXSs` against the tie's `startXSs`; `LineComponent.getPlaying()` on both lines during real playback |

Delete `LyricEditor.md` when the LE 2 fit test lands.

## Phase 2: Messages panel tests

Find the report list and the shown tooltip by type with the robot's finder. Change rows and lint
rows cannot be told apart through public API; assert row counts and the selected index only.

| Test | Promotes | Observe |
|---|---|---|
| Selecting a lint row shows its tooltip and scrolls the whole line into view; one row is selected at a time; Down and Up move the tooltip | MP 1–7, 32 except the position clauses | the shown `JToolTip` and its text; the view rect against the line component's bounds; `getSelectedIndices()` |
| Zoom, a focus loss, hiding the panel, the pointer leaving the list, Undo and selecting a change row each clear the selection and hide the tooltip | MP 8, 9, 10, 11, 12, 13, 33 | selection empty; no `JToolTip` showing |
| A hover tooltip on a mark shows the selection tooltip's text; zoom or Delete hides it | MP 18 text clause, 21, 22 | `LineComponent.getToolTipText(MouseEvent)`; no `JToolTip` showing |
| "No" on Save, Save As and window close writes nothing and keeps the panel's rows and selection | MP 23, 24, 25 | extend `SaveBlockedByLintTest` |
| The toolbar button, the Window menu item and Shift-Command-M toggle the panel, and the other two follow | MP 34, 35, 36 | `MainFrame.isMessagesPanelVisible()`; button `isSelected()` and `getToolTipText()`; menu item `isSelected()` |
| The status icon follows the report status, with the panel shown or hidden, and the theme | MP 37–41 | `capture(button icon)` against `ReportStatus.X.icon(size)` painted the same way |
| The "?" takes no space; a double-click opens the editor; unbalanced repeats disable Play with its reason; a file with findings opens the panel; a barline left first in the song is removed and one Undo restores it | MP 16, 17, 26, 28, 31 model clause | element x in `getLayoutResult()`; `getActiveLyricEditor()`; `PlayStopAction` enabled state and `SHORT_DESCRIPTION` equal to `ACTION_PLAY_BLOCKED_TOOLTIP`; `isMessagesPanelVisible()` |
| The repeat bar is drawn in the lint color, and in the selection or hover color while selected or hovered | MP 14 repeat-bar clause, 15 select and hover clauses | `containsColor(capture(scoreView()), barBounds, ScoreView.getLintColor())` |

## Phase 3: Dialog tests

Do Phase 5 item 3 first, so these tests find controls by name.

| Test | Promotes | Observe |
|---|---|---|
| Annotation, Beat Change, Tempo Change: open, populate and commit twice; an unchanged OK or a changed-and-reverted OK adds no undo step and no `•` title mark; a change adds exactly one; Add on a bare element always writes; one test parameterized over the three | Ann, BC, TC 1–8; KC 7–10 | `UndoController.canUndo()`, `undoLabel()`; `MainFrame.getTitle()` |
| Cancel or a changed-and-reverted OK on Beat Change and Tempo Change loses no tuplet and shows no "Changes Made" window | BC 9, TC 9 | tuplet count; no dialog with that title |
| A hand-placed annotation keeps its offset through an edit, Undo, Redo and Undo | Ann 9 | the annotation's y offset |
| Key Change: the combo lists fifteen keys and shows the key in effect; the popup fits the screen and opens scrolled to that key; a mid-line key change is edited in place, with the next line's inherited key; OK on an inherited header adds *Add Key Change* | KC 1–5, 11–13 | combo model; popup bounds against the screen bounds less `Toolkit.getScreenInsets`; `getFirstVisibleIndex`/`getLastVisibleIndex`; `undoLabel()` |
| Key Change: edits through the dialog strand and remove a key change, with Undo and Redo | KC 14–17 | add to `KeyMoveStrandsKeyChangeTest`, same fixture |
| Song Settings: title tab, attribution dates, commit, cancel, reopen values and bounds, double-click on a title | SS 1–23 | field text; `isEnabled()`; `getWindow().getBounds()`; `JTabbedPane.getSelectedIndex()`; focus owner; `capture` for the two previews |
| Preferences: radios select on one click and keep their value on reopen; one window only; page size re-lays out the score; an outside change moves the radio; sliders change only at stops; the stored instrument is selected and visible | Pref 1, 3, 6, 7, 7a, 8a, 9, 10, 15 | radio and slider state; `Prefs` values; the list's visible rect |

## Phase 4: Gate for the tests

1. Run `./scripts/compile.sh --test`.
2. Run every new and changed e2e class by name, alone and together.
3. Make `remaining-manual-checks.md` list only checks that are still in a checklist.

## Phase 5: Findings

1. Propose unit tests for `KeyChangeDialogController`, `SongSettingsController` and the logic in
   `PreferencesDialog` in one table, and write them after approval.
2. Move the row order of `ReportPanel` (change rows before lint rows) onto a public Swing-free
   model of the report rows, with a unit test of the order, and delete MP 27 and its row in
   `remaining-manual-checks.md`.
3. Give every dialog control that a test drives a component name.

## To decide

1. **MP 9, focus loss.** The robot cannot switch to another application. A test can post
   `WINDOW_LOST_FOCUS` to the main frame, which reaches the real listener but is not a real
   switch. Promote it that way, or keep it manual.
2. **MP 18, 21, 22, hover tooltips.** Swing shows a hover tooltip after `ToolTipManager`'s
   initial delay, which is process-global. The test either sets the delay to zero and restores
   it in `@AfterAll`, or waits the real delay. Choose one, or keep the three checks manual.
3. **MP 25, window close.** The test sends `WINDOW_CLOSING` to the main frame and answers "No".
   A "Yes" answer quits the test JVM, so only "No" is tested. Accept that, or keep it manual.
4. **MP 28, a file with findings opens the panel.** `loadFixture` calls `ScoreView.setSong`, not
   the File > Open path, and the native file chooser cannot be driven. Name the call that opens
   a file the way File > Open does, if one exists, or keep the check manual.
5. **Theme switching (MP 39, 41; Pref 7).** `E2ETest` boots with `UIUtils.initMinimalTheme()`. A
   test that switches the appearance changes the look and feel for every later class in the same
   JVM. Decide how the theme is put back: by switching back through the application at the end
   of the class, or by running these tests in a class of their own as the last one.
6. **Preferences storage.** A Preferences test writes through `Prefs`. Confirm that e2e runs set
   `songscribe.prefsDir` to a temporary directory; if they do not, decide where the e2e prefs
   file lives before any Preferences test runs.
7. **Fixtures you make in the app.** These need a fixture that is easier to make by hand in
   SongScribe than to write as XML:
   - a song whose tuplets load leniently (BC 9, TC 9);
   - an annotation placed by hand, with a non-zero `relative-y` (Ann 9).
8. **Names for dialog controls (Phase 5 item 3).** Choose the scheme, for example
   `<dialog>.<control>` as in `key-change.key-combo`, to match the toolbar's `duration-quarter`
   style or to differ from it.
9. **The report-row model (Phase 5 item 2).** It moves a responsibility out of `ReportPanel`, so
   it needs a short design review: the type's name, its package, and what else of the panel's
   row logic moves with the order.
