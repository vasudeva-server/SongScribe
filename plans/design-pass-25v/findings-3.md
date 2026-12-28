# Findings — pass 25v, step 3

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`. Each reference query is
`ide_find_references` on the named symbol, over `src/**`.

Yield: **5 guards retired** (C1, C2, C3 two, C4), no `@Nullable` retired (C7 deletes two `@Nullable`
forwards), **no type introduced** to carry an invariant that is checked at run time (the type of C8 carries
one that nothing checks).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. Defect: the up and down arrows exit the app on a selected line

**Decision:** as under *Structure*, and `MusicEditOperations.shiftPitch(ElementRangeInLine, Direction)` is
`static`, because it reads no field. The class Javadoc of `MusicEditOperations` changes with it: not every
static edit acts on the last insertion, and the shift is no longer an instance edit on the selected range.
`ScoreViewController.shiftSelectionPitch(ElementRangeInLine, Direction)` keeps the playback refusal, calls
the static, and loses its Javadoc "A range of elements must be selected". The Up and Down body in
`ScoreInputHandler` tests the element range for null and passes it.

With a staff line selected, Up or Down ends the app. `KeyAction.actionPerformed`
(`ui/component/ScoreInputHandler.java:261-275`) asks `getSelectedElementRange()`, which a
`Selection.WholeLine` answers with every element but the terminal (`ui/selection/Selection.java`,
`WholeLine.elementRange`). It then calls `shiftSelectionPitch`, and `MusicEditOperations.shiftPitch` asks
`coordinator.requireRange()`, which exits on a `WholeLine` (`ui/selection/SelectionCoordinator.java`,
`requireRange`). Before `9d74473cc` the handler passed that element range to the shift, so the notes of
the selected line moved.

**Structure:** `ScoreViewController.shiftSelectionPitch(ElementRangeInLine, Direction)` and
`MusicEditOperations.shiftPitch(ElementRangeInLine, Direction)` take the elements to move, and the key
passes what `getSelectedElementRange()` answered. The refusal during playback stays in the controller. The
`requireRange` exit is retired from this path. The other nine users of `requireSelectedRange` stay: their
actions are off for a selected line (`LineRule.DISABLES`, or `getRangeSize() > 0`).

Ruled out: `shiftPitch` reads `coordinator.getSelectedElementRange()` itself. It needs a null test for a
value that its one caller has already tested.

### C2. `removeLyricEditor` takes the editor, and its throw goes

`ScoreView.removeLyricEditor(LyricEditor editor)`, called as `score.removeLyricEditor(this)`. It reads the
bounds of `editor`, so the test of the `@Nullable` field and its `IllegalStateException`
(`ui/component/ScoreView.java:965-976`) go. The one caller is `LyricEditor.close`
(`ui/component/LyricEditor.java:1086`), which `openOrDismiss` and `endEditing` call, both on an editor
that `openOn` added (`:255`). `activeLyricEditor` stays `@Nullable`: no editor is open most of the time.

### C3. `KeyAction` dissolves into one action for each key

`ScoreInputHandler` binds each keystroke to its own body, through one private helper that makes the
`Action` from a lambda: Enter; Up and Down (C1); Left and Right with a `Selection.Step`; Shift+Left and
Shift+Right with a `Selection.Step`. `KeyAction`, the `int code` and `boolean shift` that select among
them, the `KEY_CODES` array and the `default -> { }` arm (`ui/component/ScoreInputHandler.java:145-151`,
`:226-312`) go.

The Shift body tests `coordinator.getRange()` alone. Today it tests `getSelectedElementRange()` and then
`getRange()` for null (`:266`, `:282`), and the first test is redundant: a range always has elements.

The tests that stay, because each key can arrive with nothing selected: a null element range for Up and
Down, a null range for Shift, a null `extensionTarget`, and the false answer of `moveSelection`.

### C4. `delete()` has one arm for each target, and none for no selection

- `case null -> score.clearSelection()` (`ui/component/ScoreViewController.java:247`) is dead. The one
  caller of `delete` is `DeleteAction.performOn` (query: `ui/action/DeleteAction.java:66`), and that action
  is enabled only while `hasSelection()`. `SelectionCoordinator` gets `requireSelection()`, beside
  `requireRange()`, and `delete()` switches on it.
- `case HitTarget.Lyric _ -> EditOutcome.ACCEPTED` (`:360`) cannot be reached and answers an arbitrary
  value. The erasure of the syllable (`:262-272`) moves into that arm, as
  `song.edit(OpName.of(Strings.ACTION_EDIT_OP_REMOVE_LYRIC), ...)`, and the separate `Selection.Target`
  arm for a lyric in `delete()` goes. The erasure changes no speed, so the song accepts it and the
  selection is cleared as today.

### C5. `EditModeManager` takes what its view must already have

`new EditModeManager(scoreView, entryState, actionReflector, previewManager)`. Today the constructor reads
the last two through getters of a view that is still in its own constructor, and only its `@param` says
that they must be there (`ui/edit/EditModeManager.java:47-58`). The parameters carry that order. The
callers, by query: `ui/component/ScoreView.java:221` and
`src/test/java/songscribe/ui/action/MockEnvHelper.java:100`.

### C6. `setKeyBindingsEnabled(boolean)` takes `TextEditing`

The boolean selects a state, and its one caller makes it from the enum
(`ui/component/ScoreViewRefresh.java:100`). With C8, this is the method of `ScoreKeyBindings`.

Ruled out: the boolean stays. `.claude/rules/java.md` (*Boolean "type" parameters*) refuses it.

### C7. `ScoreView` loses three forwards to the selection

`getRangeSize`, `getSingleSelectedElement` and `getSelectedElementRange`
(`ui/component/ScoreView.java:558`, `:700`, `:914`) are deleted, and each caller asks
`getSelectionCoordinator()`, which owns the answer. Callers, by query: `ui/action/UIAction.java:540`,
`ui/action/RangeEditAction.java:46`, `ui/playback/PlaybackController.java:100` and `:119`,
`ui/action/FinalDoubleBarlineAction.java:71`, and the e2e tests `ScoreDriver`, `LyricEditorTest`,
`PlaybackTest` and `SpeedRangeTest`.

Ruled out: the forwards stay. `UIAction.java:540` already asks the view and its coordinator in one call.

### C8. The key bindings of the score are one value

**Decision:** no second type. The private record `KeyBindings` of `ScoreInputHandler`
(`ui/component/ScoreInputHandler.java:184-191`) becomes the package-private top-level final class
`ScoreKeyBindings` in `ui/component`, with the component and a private map that it creates itself, so no
caller hands it a map. It has `register(KeyStroke, Action)` (the body of today's `register`) and
`setEnabled(TextEditing)` (the body of today's `ScoreView.setKeyBindingsEnabled`, with
`DISABLED_KEY_BINDING`). `ScoreInputHandler.installKeyBindings(JComponent)` builds it, registers into it
and returns it. `ScoreView` holds it in a final field, and `ScoreView.setKeyBindingsEnabled(TextEditing)`
passes the value on (C6).

`ScoreInputHandler.installKeyBindings` returns a `ScoreKeyBindings`, which holds the component and the
bound keystrokes and turns them on and off. The map, `DISABLED_KEY_BINDING` and the body of
`setKeyBindingsEnabled` leave `ScoreView` (`ui/component/ScoreView.java:121`, `:171`, `:216`, `:367-375`).
`ScoreView` keeps the value and one method that passes `TextEditing` to it. The invariant that the type
owns: what is turned off and on again is exactly what was bound.

Ruled out: the map stays in `ScoreView`, which fills it from the handler and reads it nowhere else.

### C9. `ScoreView.inputHandler` becomes a local

Only the constructor reads the field (`ui/component/ScoreView.java:162`, `:187-216`).

### C10. What stays

- **Enter during playback needs no guard.** It changes the song only through a pending placement, and none
  can exist while a song plays: the two that start one, `PasteAction` and `KeyChangeAction`, are
  `DISABLE_WHEN_PLAYING`, and `PlayStopAction`, the one caller of `togglePlayStop`, lacks
  `ENABLED_DURING_PLACEMENT`. Escape needs none either: by the decision of Q1, no grace note entry exists
  during playback.
- `requireLineComponent` keeps its exit: a lookup by identity, with three callers that hold a drawn line.
- The line width test of `openFile` stays: it is the file boundary. `software` of `WrongSoftware` stays
  `@Nullable`: a file can name none.
- `reportMissingFiles` keeps its precondition. Its two callers give a non-empty list.
- `openLyricEditor` keeps its test for an open editor, and `editLyricOnSelection` its two tests: Enter
  reaches it during playback and with nothing selected.
- `startDocument` keeps the test of the mode, so that a load in edit mode posts no mode change.
- `zoomTo` keeps its test for the same percent. The `@Nullable` pointer of a zoom means no pointer.
- `setPlayingNote` keeps `@Nullable`: no note plays. `getActiveLyricEditor` likewise.
- `lyricFontMetrics` stays a stored value. `getLyricFontMetrics` is its one reader and compares the font,
  so no caller can see a stale one.
- `insertLine` keeps `LinePlacement`: an action is built with its placement, before any line is selected.
- `cut` and `copy` keep `requireRange`. Their actions are on only for a range.
- `editSelection` and `deleteSelectedRange` keep the `@Nullable OpName`, which is what `Song.edit` takes.
- The null tests of the last insertion, of each `StartingMarkPrompt` answer and of the range in `paste()`
  stay: each is reachable. A selected line pastes by placement, as Cut and Copy are off for it (issue #612
  plans the line clipboard).
- The `isEnabled` override of the last insertion keys stays.
- `ScoreInputHandler.mouseWheelMoved` keeps its own test of the modifier (*Findings claimed*).
- `ScoreViewRefresh` and `MusicSelectionDidChangeNotification` hold no guard to retire and no `@Nullable`.

## Questions for the user

### Q1. Escape during playback while a grace note waits for its host

**Decision:** The user rejected both options: playback cannot start while a placed grace note waits for its host. The grace-entry rule of `UIAction` owns this, with no new type or guard. `PlayStopAction` drops `Flag.ENABLED_DURING_GRACE_ENTRY` and its comment (`ui/playback/PlayStopAction.java:66-69`), so `enableFromGraceEntry` (`ui/action/UIAction.java:555-558`) dims Play from the press that places the grace note until the entry ends. `GraceEntryDidChangeNotification` already makes every action evaluate its state again at both ends. `PlayStopAction` is the one caller of `togglePlayStop`, and `LineComponent.handlePress` refuses a press during playback, so an entry and a playback never exist together, as for a pending placement (C10). Escape and Enter need no playback test. The Javadoc of `Flag.ENABLED_DURING_GRACE_ENTRY` (`:77-83`) adds the start of playback to its reasons. `RewindAction` keeps the flag, because it starts nothing. The guard in `LineComponent.clicked` stays, and the sentence of its comment about a click that removes a waiting grace note (`ui/component/score/LineComponent.java:362-364`) goes. The building agent confirms that each menu item and key binding for Play reads the enabled state of the action, and corrects each guide, Javadoc and test that says that playback can start during a grace note entry.

A grace note has been placed and still waits for the note that it slides into. The user presses Space, and
the song plays, with the grace note still waiting. A click on the score does nothing during playback, so
that it cannot remove the waiting grace note, and the commands that edit the song are off. Escape still
removes the grace note while the song plays, and the playback highlight on the rest of that line can then
fall one note too far to the right until playback ends. No earlier decision covers Escape here.

- **Escape removes the grace note during playback.** The user sees no change from today. Structure: the
  code stays, and the highlight is left as it is.
- **Escape beeps and the grace note stays until playback stops.** Escape behaves like the other keys that
  would edit during playback, and after the stop the grace note still waits, so Escape or a click then works
  as usual. Structure: the Escape key passes the same playback refusal as the arrow keys, ahead of
  `GraceEntry.cancel`.
