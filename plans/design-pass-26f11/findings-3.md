# Findings — Pass 26f11, Step 3: Unrepresentable States and Placement

**Guards retired: 12, of them 4 `@Nullable`** (C1: `scoreRun`, `playbackBindings`,
`activeSelection` and the tests of `run`, `run`, `bindings` and `isPlaying()` in `useDidEnd`; C2:
`highlightedLines` and the two tests of `previous`; C3: the test of `lineComponent`; C5: the
`isPlaying()` test of a rewind). C1 adds one `@Nullable` field and its one test.

**Types introduced to carry an invariant: 1** (C1).

Paths are under `src/main/java/songscribe/`. `PlaybackController.java`, `PlayStopAction.java`,
`RewindAction.java` and `PlaybackActions.java` are in `ui/playback/`.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. One playback is one object

**Decision:** one inner class `Playback` holds one playback, and `Playback.useDidEnd` is the one
teardown path; `stop()` only stops the run.

**The structure.** A private inner class `Playback` of `PlaybackController` implements
`SequencePlayer.Use`. Its fields are all final and non-null: the `ElementLocation start`, the
`SequencePlayer.Passes passes`, the `SequencePlayer.Run run` and the `Bindings` that observes
`CHOSEN_SETTINGS`. `start` and `passes` are computed once from the selection at Play. The
constructor builds the sequence, starts the run with `this` as the use, then opens the
observation, and throws `InvalidMidiDataException`. The controller has one field,
`private @Nullable Playback playback`, which replaces `state`, `scoreRun`, `activeSelection`,
`highlightedLines` (C2) and `playbackBindings`; `isPlaying()` is `playback != null`.
`metaMessageDidArrive` and `applyPrefsDuringPlayback` move into `Playback`, and `scoreUse`
goes. `PlaybackController.stop()` reads `playback`, returns when it is null, and otherwise only
calls `playback.run.stop()`. `Playback.useDidEnd()` does the whole teardown, with no test: it
sets the controller's `playback` to null, disposes the `Bindings`, calls
`score.setPlaying(null)` and posts `PlaybackStateDidChangeNotification(STOPPED)`. The catch in
`Playback.applyPrefsDuringPlayback` calls `stop()`; the run is still current there, so the
teardown runs. Every end (Stop, end of track, the start of another run, a refused sequence)
takes this one path.

**The evidence.**

- The five fields change together (`PlaybackController.java:105-112`, `:217-224`,
  `:233-248`), so the tests at `:237`, `:244` and `:256` reject only "no playback".
- No start calls the new use before `start` returns: a start calls the earlier use only
  (`SequencePlayer.java:159-177`), and a message is delivered by `invokeLater` (`:137`).
- `SequencePlayer` promises exactly one end report for each run that started, also when the use
  stops the run itself (`SequencePlayer.java:42-44`). `Run.stop` calls `use.useDidEnd()`
  synchronously (`:92-101`), and a run stops being current only there.
- `PreviewElementManager.playbackStateDidChange`
  (`ui/component/score/PreviewElementManager.java:226-231`) and
  `ScoreViewController.playbackStateDidChange` (`ui/component/ScoreViewController.java:421-430`)
  also hear the `STOPPED` post, which a stop with no playback does not make.
- `start` and `passes` cannot change during a playback. Lines are inserted and removed only by
  commands that are off during playback (`Flag.DISABLE_WHEN_PLAYING`), a new document stops
  the playback first (`ui/component/ScoreView.java:609`), and `LOOP_PLAYBACK` is written only
  by the toggle that `PlaybackActions.TOGGLE_RULES` turns off during playback
  (a regex search for `PrefsKey\.LOOP_PLAYBACK` in `src/main/java` gives `PrefsUpgrade`,
  `PlaybackActions.java:68` and the read at `PlaybackController.java:274`).
- The stop of a playback that is not there does nothing that a caller needs. Its two callers
  that can make it are `ScoreView.setDocument`, which then posts
  `DocumentDidLoadNotification`, itself a `CommandAvailabilityDidChangeNotification`, and the
  `tabWillShow` of `PreferencesDialog` (`ui/dialog/PreferencesDialog.java:591-593`), which
  changes nothing else.

**The other structures, and their cons.** A record of the run, the observation and the
selection, with the `Use` left in the controller: `useDidEnd` then cannot tell which playback
ended, and relies on the order of statements in `stop()` (`:93-99`). Keeping the
`ElementRangeInLine` in place of `start` and `passes`: it stays `@Nullable`, and a change of a
preference reads `LOOP_PLAYBACK` again beside the observed value (`:271-276`).

### C2. The controller keeps no record of the highlighted lines; `ScoreView` shows the playing note

**Decision:** `ScoreView.setPlaying` visits every line panel of the view (C3), and the controller
keeps no record of the highlighted lines.

**The structure.** `ScoreView.setPlaying(LineHighlights.@Nullable Playing playing)` visits every
line panel of the view (C3). `updatePlayingNote`, `clearPlayingHighlight`, the controller's
`setPlaying` and `highlightedLines` are deleted; a message with a location calls
`score.setPlaying(new LineHighlights.Playing(line, noteIndex))`, and `Playback.useDidEnd` calls
`score.setPlaying(null)`.

**The evidence.** `highlightedLines` only repeats which line components hold a non-null value
(`PlaybackController.java:125-145`, `:170-180`). `LineComponent.setPlaying` repaints only on a
change (`ui/component/score/LineComponent.java:199-204`), so the same lines repaint. The
operation is a function of the view's line components, and names nothing of a playback.

**The other structure, and its con.** Keep the field, in `Playback`. It is null until the
first note, and a line component that is built again during a playback is out of step with it.

### C3. The highlight walks the line components, with no lookup

**Decision:** `ScoreView.setPlaying` iterates the view's line panels; it has no lookup by line and
no null test.

**The structure.** `ScoreView.setPlaying(LineHighlights.@Nullable Playing playing)` loops over
`mainPanel.getStaffPanel().getLinePanels()`. Each `linePanel.getLineComponent()` gets `playing`
when `playing != null && playing.linesReached().contains(linePanel.getLineIndex())`, and null
otherwise.

**The evidence.** `ScoreView` already walks its line panels this way
(`ui/component/ScoreView.java:596-598`), and `LinePanel.getLineIndex` gives the index
(`ui/component/score/LinePanel.java:55`). The operation is a function of the view's line
components (C2).

**The other structures, and their cons.** A walk over the song's lines with a lookup makes "a
line with no component" a state, which needs a null test or the throwing `requireLineComponent`,
which takes a `Line` (`ui/component/ScoreView.java:265`).

### C4. A Play with no instruments throws

**The structure.** The pattern match on `MidiController.InstrumentState.Loaded`
(`PlaybackController.java:195`) stays, because it gives the player. Its other branch throws
`IllegalStateException`.

**The evidence.** The one caller of `togglePlayStop` is `PlayStopAction.performAction`
(`PlayStopAction.java:107`). That action has `DISABLE_WHEN_MIDI_UNAVAILABLE`
(`:71`), and the state goes from `Loading` to `Loaded` or `Unavailable` once
(`MidiController.java:177-195`), so an enabled Play always finds `Loaded`.

**The other structure, and its con.** Keep the silent `return`. It is a guard that no caller
reaches, and it would make Play do nothing with no report.

### C5. A rewind stops with no test of its own

**The structure.** `rewindToBeginning()` calls `stop()` without `if (isPlaying())`.

**The evidence.** `stop()` does nothing when no song plays (C1).

### C6. The face of Play is set in one place

**The structure.** `PlayStopAction.updateEnabledState` sets the name, the icon and the tooltip
from the controller. The handler `playbackStateDidChange`, `toggleToStop` and `toggleToPlay`
are deleted.

**The evidence.** `UIAction.commandAvailabilityDidChange` calls `updateEnabledState` for every
`PlaybackStateDidChangeNotification` (`ui/action/UIAction.java:527-530`). The name and the icon
come from the message (`PlayStopAction.java:83-90`) and the tooltip from `isPlaying()`
(`:130-141`). `PlaybackActions` calls `updateEnabledState` when it builds the action
(`PlaybackActions.java:77`), and no song plays then.

**The other structure, and its con.** Keep both. The name and the tooltip then depend on two
handlers of one notification.

### C7. One constant for the glyph size of the playback commands

**The structure.** `PlaybackActions.ICON_SIZE` becomes package-private, and `PlayStopAction`
and `RewindAction` use it.

**The evidence.** `ICON_SIZE = 20` is declared at `PlayStopAction.java:48`,
`RewindAction.java:35` and `PlaybackActions.java:36`, for the buttons of one toolbar.

### C8. The two `createAction` factories go

**The structure.** `PlayStopAction` and `RewindAction` get a package-private constructor, and
`PlaybackActions` calls `new`.

**The evidence.** Each factory only calls the constructor (`PlayStopAction.java:56-58`,
`RewindAction.java:37-39`), and its one caller is `PlaybackActions.java:50-51`.

### C9. What stays

**Decision:** the entries below stay; `useDidEnd` has no `playback == this` guard (C1).

- `if (location != null)` in `metaMessageDidArrive`: `ReachedElementMarker.from` returns null
  for a message that marks no element.
- `if (score.getSelectedElementRange() != null)` in `rewindToBeginning`: `clearSelection` posts
  also when nothing is selected.
- The `@Nullable` of the selection that `play` reads and passes on: a selection that is not
  there is honestly partial.
- The `@Nullable` of the argument of `ScoreView.setPlaying`, as of `LineComponent.setPlaying`:
  null is "no note plays".
- The two `catch (InvalidMidiDataException)`: the exception is checked, and each has its own
  result (an alert at Play, a stop at a change of a preference).
- `isPlaying()` in `PlayStopAction.playbackIsAllowed`: Stop is enabled whatever the lint says.
