# Findings — Pass 26f11, Step 2: Class Design

Paths are under `src/main/java/songscribe/` unless they start with `src/` or `plans/`.
This document covers step 2 only: items D2 and C2 create or dissolve a type, so step 3
gets its own document.

## Decisions

### D1. Is `PlaybackController` an object, and who builds it?

**Decision:** Structure A, with the observation of `CHOSEN_SETTINGS` opened per playback and not by the instance. The constructor only stores `score` and calls nothing on it, because `ScoreView` is still in its own constructor; it registers nothing. `play()` opens `onNotify(CHOSEN_SETTINGS, this::applyPrefsDuringPlayback)` in a `Bindings` that belongs to that playback, after `start` succeeds, and `endPlayback` disposes that `Bindings`. The priming read `CHOSEN_SETTINGS.get()` (`PlaybackController.java:156`) goes, because `buildSequenceForSelection` reads the value before the observation opens. Step 3 moves this `Bindings` into the type that holds one playback, with `scoreRun`, `activeSelection` and `highlightedLines`. `MainFrame.java:237-238` loses the `register` call. `PreviewElementManager.playbackStateDidChange` reads `message.getState()`, because it shows no score in reach there; the other parts of the score view reach the view.

`ui/playback/PlaybackController.java` is a static class that holds the state of one playback
of one score: `registeredScore` (`:94`), `state` (`:96`), `scoreRun` (`:97`),
`highlightedLines` (`:98`) and `activeSelection` (`:101`). `MainFrame` hands it the score
after the fact, with `register` (`ui/component/MainFrame.java:238`, `PlaybackController.java:159`).
The record's *Findings claimed* asks for this decision, for the bus object of pass 28e
(`plans/design-pass-register/carry-forward.md:167-186`).

The callers that every structure must serve:

- the actions: `PlayStopAction.java:107`, `:115`, `:133`, `RewindAction.java:61`,
  `ui/action/UIAction.java:546`. Each reaches the frame and the score view
  (`UIAction.java:345-351`);
- the parts of the score view: `ui/component/ScoreView.java:485`, `:601`,
  `ui/component/ScoreViewController.java:180`, `:451`,
  `ui/component/score/LineComponent.java:423`, `:630`,
  `ui/component/score/LineSelectionHandler.java:376`,
  `ui/component/score/PreviewElementManager.java:227`, `:704`;
- `ui/dialog/PreferencesDialog.java:593`, which has the frame (`:120`);
- the tests: `src/test/java/songscribe/e2e/PlaybackDriver.java:104`, `:113`, `:133`.

`ScoreView.setDocument` must stop the playback while the old document is in place
(`ScoreView.java:599-601`), so the score view must hold the controller in every structure
that makes it an object. `ScoreView` is built before anything that needs the frame
(`MainFrame.java:232-238`), and also with no frame at all
(`src/test/java/songscribe/rendering/SongRenderer.java:157`).

**Structure A — the score view builds its playback.** `PlaybackController` gets a public
constructor `PlaybackController(ScoreView score)` and a final field `score`. `ScoreView`
holds `private final PlaybackController playback`, built in its constructor with `this`, and
gives it out with `playback()`. `state`, `scoreRun`, `highlightedLines`, `activeSelection`
and `SCORE_USE` become instance fields, and `isPlaying`, `togglePlayStop`, `stop` and
`rewindToBeginning` become instance methods. `register`, `registeredScore`, and the four
tests for a null score (`:170`, `:232`, `:256`, `:314`) are deleted. The parts of the score
view call `score.playback()`, the actions call `getScoreView().playback()`,
`PreferencesDialog` calls `getMainFrame().getScoreView().playback()`, and `PlaybackDriver`
reaches it through the score view of the frame. The instance observes `CHOSEN_SETTINGS`
with a `Bindings` of its own. When pass 28e makes the bus an object, `ScoreView` hands the
`MessageCenter` to this constructor.

- Pro: no playback exists without its score, so `registeredScore` cannot be null, and the
  four silent returns go.
- Pro: every caller already reaches a `ScoreView`, so no new route to the frame is needed.
- Pro: a `ScoreView` with no frame (`SongRenderer.java:157`) stops its own playback in
  `setDocument`, and not the static one of another view.
- Con: `ScoreView` has no `dispose` (a text search for `void dispose` in
  `ui/component/ScoreView.java` gives no line), so the observation of `CHOSEN_SETTINGS` by the
  instance is never ended. In production the view lives as long as the process. Each view
  that `SongRenderer.renderAll` builds and drops stays reachable from the static computed
  value.

**Structure B — the frame builds the playback, and the score is an argument.**
`PlaybackController` has a constructor with no score. `MainFrame` builds it before the
score view, and `ScoreView` takes it as a second constructor argument and gives it out with
`playback()`. `togglePlayStop(ScoreView)` and `rewindToBeginning(ScoreView)` take the score,
and the playback that is in progress holds the score that it plays, for the highlight
(`:167-193`) and for the new sequence at a change of a preference (`:310-327`).

- Pro: the controller is complete when it is built, with no reference back to an object
  that is still in its constructor.
- Con: `PlayStopAction.performAction` then passes `getScoreView()` to an object that it got
  from `getScoreView()`, and a call can name another score than the one that holds the
  controller. Nothing rejects that.
- Con: `SongRenderer.java:157` must build a controller for a view that never plays.
- Con: the same observation that is never ended, as in A.

**Structure C — the class stays static.**

- Con: `registeredScore` is null until `register` runs, and the four tests for it return
  with no report. No production caller produces that state (`MainFrame.java:237-238`), so
  they are guards that nothing reaches.
- Con: `SongRenderer.java:157` builds a second `ScoreView`, whose `setDocument` calls the
  static `stop()` (`ScoreView.java:601`) and posts `PlaybackStateDidChangeNotification` for
  a playback that belongs to no view of its own.
- Con: pass 28e cannot hand a `MessageCenter` to a class with no constructor.

I lean to A, because *Scope a global before you swap it* in `~/.claude/guides/design.md`
moves a global to "an object its callers already reach", and that object here is the
`ScoreView`. The con of A is one that step 3 can retire: the observation is needed only
while a song plays (see the record's *Findings raised*).

### D2. Where do the four playback actions live?

**Decision:** Structure A, with two corrections. `PlaybackActions` is a final class in `ui/playback` with four final fields and the four accessors. It has a public constructor `PlaybackActions(MainFrame)` and no static factory: the constructor builds the four actions and then calls `updateEnabledState` on each. `PlaybackToolbar` becomes `PlaybackToolbar(PlaybackActions)`, the code that builds it passes `playbackActions()`, and it does not look the frame up. `MainFrame` holds `private final PlaybackActions playbackActions`, assigned after `scoreView` and before `initContent()`, and gives it out with `playbackActions()`. `PlaybackController.initialize`, its four action fields and the four suppressions are deleted. The tests read `playbackActions()` from the frame.

`PlaybackController` holds `PLAY_STOP_ACTION`, `REWIND_ACTION`, `PLAY_WITH_REPEATS_ACTION`
and `LOOP_PLAYBACK_ACTION` as public static fields that are not final
(`PlaybackController.java:123-126`). `initialize(MainFrame)` fills them (`:135-144`), under
four suppressions (`:60-65`). A read before `initialize` gives null from a field whose type
says that it cannot. That is *constructible before usable* in `design.md`. The readers are
`ui/component/toolbar/PlaybackToolbar.java:30-35`, `MainFrame.java:237`, and the e2e tests
(`ide_find_references` of `songscribe.ui.playback.PlaybackController`: `PlaybackTest`,
`PlaybackDriver`, `GraceEntryTest`, `LyricEditorTest`, `PreferencesDialogTest`). The actions
need the frame (`UIAction.java:314`), so under D1.A the controller cannot build them. The
holder of the commands is a second concept in the class, and it gets a type of its own in
both structures.

**Structure A — a new type `PlaybackActions`.** A final class in `ui/playback` with four
final fields and the accessors `playStop()`, `rewind()`, `playWithRepeats()` and
`loopPlayback()`. Its constructor takes the `MainFrame`, builds the four actions, and its
static factory calls `updateEnabledState` on each after the constructor returns, as the
record's *Findings claimed* requires. `MainFrame` builds it after the score view, holds it
in a final field, and gives it out with `playbackActions()`, as it does with
`visibleDialogs()` (`MainFrame.java:135`, `:935`). `PlaybackToolbar` and the tests read it
from the frame. `PlaybackController.initialize` and the four suppressions are deleted.

- Pro: no action field can be read before it is set, and the suppressions go.
- Con: the app then has two holders of actions with different forms, until pass 24j
  settles `Actions` (`plans/design-pass-register/carry-forward.md:91-96`). A reader of
  `PlaybackToolbar` gets its actions from the frame, and a reader of any other toolbar from
  static fields.

**Structure B — the fields move to `ui/action/Actions`.** `Actions.initialize` builds the
four actions with the others, and `PlaybackToolbar` and the tests read
`Actions.PLAY_STOP_ACTION` and its siblings.

- Pro: one holder of actions, and pass 24j corrects the lifecycle for all of them in one
  place.
- Con: the four fields keep the defect: a read before `Actions.initialize` gives null. It
  is moved, and not retired.
- Con: `Actions` today imports no action from outside `ui/action` (the imports of
  `ui/action/Actions.java:34-42`), so `ui/action` would then name `PlayStopAction` and
  `RewindAction` of `ui/playback`.

I lean to A, because it retires the defect for these four in this pass, and its form is the
one that `MainFrame` already uses for `VisibleDialogs`.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `PlaybackState.REWOUND` is not a state of the playback, and it goes

**Decision:** as written; also delete the comments at `ScoreViewController.java:433-437` and `PlaybackController.java:211-213`. `score.repaint()` (`ScoreViewController.java:442`) stays for a stop.

**The structure.** `PlaybackState` keeps `PLAYING` and `STOPPED`. `rewindToBeginning()`
stops the playback when a song plays, and then calls `score.clearSelection()` when
`score.getSelectedElementRange()` is not null. It does nothing when no song plays and
nothing is selected. `PlaybackController.selectionDidChange` (`:222-226`),
`ScoreViewController.musicSelectionDidChangeCancelRewind`
(`ui/component/ScoreViewController.java:445-453`) and the `REWOUND` branch of
`ScoreViewController.playbackStateDidChange` (`:433-440`) are deleted.

**The evidence.**

- `play()` never reads `REWOUND`: it takes the start from the selection of the score
  (`PlaybackController.java:261`). The state has three effects only. It tells the score to
  clear its selection (`ScoreViewController.java:438`). It makes a second rewind do nothing
  (`PlaybackController.java:214`). `selectionDidChange` takes it away again (`:223`).
- So `REWOUND` means *no song plays, and the score has no selection*. The score already
  holds the second fact, and two handlers in another class keep the copy in step.
- The notification with `REWOUND` is a request with one handler. Pass 14c decided that
  such a request is a method call, and that no command goes through the bus
  (`plans/design-pass-register/carry-forward.md:177-178`).
- What the user sees does not change. A rewind during playback stops it and clears the
  selection. A rewind with a selection clears it, and `clearSelection` posts
  `MusicSelectionDidChangeNotification` (`ui/component/ScoreView.java:435-438`), which is a
  `CommandAvailabilityDidChangeNotification`
  (`message/notification/CommandAvailabilityDidChangeNotification.java:26-30`), so every
  action is evaluated. A rewind with nothing playing and nothing selected does nothing,
  which also takes the auto-repeat of the shortcut (the comment at
  `PlaybackController.java:211-213`).

**The other structure, and its con.** Keep `REWOUND`. The invariant *`REWOUND` means that
the score has no selection* then rests on `ScoreViewController` calling
`selectionDidChange` for every selection, and a command to the score goes through the bus,
against the decision of pass 14c.

### C2. `LoopPlaybackAction` and `PlayWithRepeatsAction` dissolve into `PreferenceToggleAction`

**The structure.** `ui/action/PreferenceToggleAction` becomes a final class with a public
constructor. The two subclasses are deleted. The holder that D2 names builds two instances,
each from a `PreferenceToggleAction.Definition`, with one shared `AvailabilityRules`
constant for the rule that both have today.

**The evidence.**

- Each subclass holds a private constructor that passes a `Definition` and the same rules,
  and a static factory, and nothing else (`ui/playback/LoopPlaybackAction.java:29-53`,
  `ui/playback/PlayWithRepeatsAction.java:29-53`). The two rule expressions are the same
  (`LoopPlaybackAction.java:47-51`, `PlayWithRepeatsAction.java:47-51`).
- What varies between them is the data of `Definition`, and that record already carries it
  (`ui/action/PreferenceToggleAction.java:37-48`).
- `PreferenceToggleAction` is abstract and has these two subclasses only (a text search for
  `extends PreferenceToggleAction` under `src/main/java` gives the two files). It has no
  abstract method (`:32-67`).
- Nothing uses either subclass as a type but the field and the factory call in
  `PlaybackController` (`ide_find_references` of each class under `src/**`: four usages,
  all in its own file and at `PlaybackController.java:125-126`, `:138-139`).

**The other structure, and its con.** Keep the subclasses. Each is then a type that names
one value of `Definition`, and a third preference toggle copies the class and the rule
again.

### C3. `PlaybackController.play` becomes private

`ide_find_references` of `songscribe.ui.playback.PlaybackController` lists no call of
`play` outside the class: the one caller is `togglePlayStop` (`:245`). The two `{@link}`s
in `PlaybackState.java:27` and `:31` name `togglePlayStop` instead.

### C4. The volume observation moves to `MidiController`

**The structure.** `MidiController.publishLoaded` (`ui/playback/MidiController.java:173-182`)
observes `Prefs.property(PrefsKey.PLAYBACK_VOLUME)` on the EDT, with a process `Bindings`
of `MidiController`, and applies the volume to the `MidiOutput` of the `Loaded` state that
it publishes. `PlaybackController.observePreferences` loses that observation (`:150-152`),
and `MidiController.applyVolumeFromPrefs` (`:231-235`) is deleted with its `instanceof`
test, because the observation exists only once the output does.

**The evidence.** The observation names nothing of the playback of the score: it reads a
preference and calls `MidiController` (`PlaybackController.java:150-152`). The volume also
governs the note preview (`MidiController.java:176-178`). `applyVolumeFromPrefs` has this
one caller (`ide_find_references` of `songscribe.ui.playback.MidiController#applyVolumeFromPrefs`).

**The other structure, and its con.** Leave it in `PlaybackController`. Under D1.A or D1.B
each controller instance would then register the observation, so a second `ScoreView`
(`SongRenderer.java:157`) applies each change of the volume twice.

### C5. What stays: the chosen settings are static

**Decision:** as written, and `PROCESS_BINDINGS` holds only the computed value: no observation of an instance is registered on it (D1).

`PROCESS_BINDINGS`, `INSTRUMENT`, `TEMPO`, `NOTE_DURATION`, `PLAY_WITH_REPEATS` and
`CHOSEN_SETTINGS` (`PlaybackController.java:104-121`) stay static in every answer to D1.
`CHOSEN_SETTINGS` is a function of four preferences and of `MidiController.instruments()`,
which are all process-wide, and it names no score. A computed value for each instance
would hold the same value once for each view. Only the call
`onNotify(CHOSEN_SETTINGS, …)` (`:154`) belongs to an instance.

### C6. What stays: `PlaybackState` is an enum, and the notification carries it

With C1, `PlaybackState` has two values. It stays an enum and does not become a `boolean`,
because the value names a mode (*Types replace tests* in `design.md`), and
`PlayStopAction.playbackStateDidChange` (`ui/playback/PlayStopAction.java:84-90`) and
`ScoreViewController.playbackStateDidChange` (`ScoreViewController.java:427-431`) read it
from the message.

### C7. What stays: `PlayStopAction` and `RewindAction` are classes of their own

Each overrides `performAction`, and `PlayStopAction` has a rule and a face of its own
(`PlayStopAction.java:92-142`, `RewindAction.java:59-62`). No interface is put over
`PlaybackController` for the parts of the score view, because it has one implementation
and nothing varies.
