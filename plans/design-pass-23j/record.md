# Design Pass — `ui/dialog`: `PlatformFileDialog`, `FileDialogStateStore`

Run by `/design-pass 23j` — register row `23j`, *File chooser*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/ui/dialog/PlatformFileDialog.java`,
`src/main/java/songscribe/ui/dialog/FileDialogStateStore.java`. Tests: none exists for either type.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 alone: it renames a type, so step 3 has its own document. D1 needs `PlatformFileDialog.newChooser`: FlatLaf reads the store off the event thread, which `Prefs` does not allow. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | The user approved the file type labels of the Open and Save As windows as built. |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

None. `plans/design-pass-register/carry-forward.md` holds no item for this row.

## Findings raised

- **→ Step 3.** Confirmation C1 of `findings-2.md` names `PlatformFileDialog` as the owner of the title and the
  filters of the Open window. The move is this step's: `MainFrame.openFilters` and the argument
  `Strings.DIALOG_OPEN_TITLE` at `MainFrame.showOpenDialog`, and the precondition "at least one" on the
  `filters` of `PlatformFileDialog.showOpenDialog`, which `filters[0]` does not check.
- **→ Step 3.** The label of the filter of a format is decided in two places: the `switch` in
  `MainFrame.openFilters`, and the literal `Strings.FILTER_MUSICXML` in `PlatformFileDialog.showSaveDialog`,
  which stands beside `SongFormat.savedExtension()`. The two agree only while the format that is saved is
  `MUSICXML`, which `SongFormat.SAVE_FORMAT` decides and keeps private.
- **→ Step 3.** `FileDialogStateStore.get` declares `String def` and a `String` result in a `@NullMarked`
  package. FlatLaf calls it with a null `def` and takes a null result to mean that nothing is stored
  (`SystemFileChooser.getCurrentDirectory`).
- **→ Step 3.** The form of `PrefsKey.FILE_DIALOG_STATE`, which D1 of `findings-2.md` leaves to this
  step. The tree holds a map of text to text, because `SystemFileChooser.StateStore` is one. With no `stateStoreID` set, FlatLaf
  uses one key of it, `StateStore.KEY_CURRENT_DIRECTORY`, and stores null there to remove the entry
  (`SystemFileChooser.showDialogImpl`).
- **→ Step 3.** (`findings-3.md`, C5.) No type carries the rule of `guides/subsystems/song-files.md` that a native file dialog is
  shown only inside `OpenRequests.holdWhile`: `PlatformFileDialog.showOpenDialog` and `showSaveDialog` are
  public and static, and each of the two calls in `MainFrame` wraps itself. The rule spans this row and
  `OpenRequests`, which row 25z holds.

## Domain promises decided
