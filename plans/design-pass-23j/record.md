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
| 4 Contracts | ✅ | n/a | — | `PlatformFileDialog.showSaveDialog` promises that the user agreed to replace a file at the path that it returns; its approve callback keeps that for a name that the app completes (*Findings raised*, last item). FlatLaf 3.7.1 calls the callback on the thread that runs a native window, and on the event thread for its Swing chooser. Read from FlatLaf, not run. |
| 5 Tests and test-only surface | ✅ | n/a | — | No test class, and no promise that needs one: the replace promise is one check inside a native window, none of the three kinds of the testing floor. No test-only surface. |
| 6 Coverage and mutation | ✅ | n/a | — | No test class, and no promise that needs one. |
| 7 Review | 🔄 | n/a | — | The review is complete. Two findings, both fixed: `guides/subsystems/song-files.md` lists `PlatformFileDialog` and `FileDialogStateStore`, and `PrefsStoreTest` covers `PrefsKey.FILE_DIALOG_STATE` with a row and a test, which nobody ran yet. No decision of the advisor, no declined finding, no workaround. |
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

- **→ Steps 4 to 6.** The user decided: when the name chosen in Save As lacks the saved extension, and the file
  that `SongFormat.withSavedExtension` gives for it exists, the app asks while the save window stays open:
  "“Song.musicxml” already exists. Do you want to replace it?", with the buttons Replace and Cancel. Cancel
  returns to the window. The user approved these words. The means in FlatLaf 3.7.1 is
  `SystemFileChooser.setApproveCallback`, whose `ApproveContext.showMessageDialog` shows an alert over the open
  window. A name that has the extension already gets no second prompt, because the window made that check, so
  macOS, where the window adds the extension, never shows it. The Swing chooser that FlatLaf falls back to,
  where no native window is available, adds no extension on any platform, so it shows the alert.

## Domain promises decided
