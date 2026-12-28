# Design Pass — Playback

Run by `/design-pass 26f11` — register row `26f11`, *Playback*.

**Status:** 🔄 in progress

**Target.** Production, under `src/main/java/songscribe/`:

- `ui/playback/PlaybackController.java`
- `ui/playback/PlaybackState.java`
- `ui/playback/PlayStopAction.java`
- `ui/playback/RewindAction.java`
- `ui/playback/PlaybackActions.java`
- `message/notification/PlaybackStateDidChangeNotification.java`

Tests, under `src/test/java/songscribe/`:

- `e2e/PlaybackTest.java`
- `e2e/PlaybackDriver.java`
- `e2e/LyricEditorTest.java`: only the two cases and the playback helpers that *Findings claimed* names

No unit test of these types exists. The other files of `ui/playback` belong to completed passes.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only, so step 3 gets `findings-3.md` |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | 🔄 | n/a | — | Result of the review: 14 findings, all fixed, none declined, no question for the user, no decision of the advisor. A sequence and its repeat are one type, `SequencePlayer.Script`, which cannot repeat a part of no length, so with Loop on, music with no note or rest ends at once. A replaced sequence keeps its position. `PlaybackCourse.of` holds the rule for Loop. No workaround. The new tests in `SequencePlayerTest`, `PlaybackCourseTest` and `MidiSequenceBuilderTest`, and the changed `PlaybackTest`, `PlaybackDriver` and `LyricEditorTest`, have not run |
| 8a Suite gate | ⏳ | n/a | — | `PlaybackTest.testWithLoopOnPlayFromASingleSelectedNoteThenRepeatsTheSongFromItsBeginning` is new and has not run |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed. Where an item also names
other passes, that file keeps it for them, without the tag of this pass.

- `e2e/PlaybackTest` was added by pass 27, and its driver `e2e/PlaybackDriver` changed
  by it. Both are untriaged: their subject is playback on the score, through `PlaybackController`. Pass 26f10
  added `PlaybackTest.testPlayWithANoteSelectedStartsAtThatNote`, and narrowed four methods to one behavior each:
  `testPlayWithANoteSelectedStopsAtTheEndOfTheSong`, `testTheSongPlaysOnWhenAnotherTempoIsChosenInThePreferences`,
  `testAfterPlaybackACommandThatTheSelectionRefusesIsDisabledAndOneThatItAcceptsIsEnabled` and
  `testTheSelectedRestIsStillSelectedAfterPlaybackStops`. No e2e test reads the sequencer, because no production
  code gives it out: what only a listener can judge is in `src/test/manual/songscribe/ui/dialog/Preferences.md`.
- The player and the preview exist only while the instruments are loaded.
  `MidiController.InstrumentState.Loaded` carries the `SequencePlayer` and the `NotePreview`, so
  `PlaybackController.play` gets the player from its pattern match, and
  no static accessor gives out the devices. A start returns the `SequencePlayer.Run` that its caller holds,
  stops, gives a new sequence and clears in `useDidEnd`. So a
  stop never asks whether MIDI is open. `SequencePlayerTest` covers what the player promises over several calls.
  `MidiAvailabilityDidChangeNotification` makes the four playback actions evaluate themselves when MIDI opens
  after the window. No test covers that, because an e2e run starts the app one time, with MIDI open.
- `PlaybackController` posts on the message bus through the static sender (see the **→ Pass 28e** entry of
  `carry-forward.md` on the bus as an object).
- Pass 28a made the property of a preference the only report of its
  change, so no notification on the bus names a preference. `MidiController` follows the volume, and
  `PlaybackController` follows the computed value `CHOSEN_SETTINGS` while a song plays. The body of
  `CHOSEN_SETTINGS` reads property objects and never `Prefs.get`, because a computed value cannot see such a
  read.
- `PlaybackTest.testTogglingPlayWithRepeatsOnASongWithUnbalancedRepeatsDisablesAndEnablesPlay`, which pass 28a
  added, is untriaged.
- `LineHighlights.Playing(line, noteIndex)` (`ui/renderer/LineHighlights.java:56`) is
  kept across paints, so the index can be stale: keep the `hasIndex` tests (`:66`, `:179`). `Playing.linesReached`
  (`:102`) is the one statement of the lines to repaint in playback (`ScoreView.setPlayingNote`), and must grow
  with the color rule.
- Pass 19c added `testTheHyphenThatEntersALineLightsWithTheSyllableOnTheLineAbove` and
  `testTheSyllableStaysLitWhileATiedNoteOnTheNextLinePlaysAndItsFirstNoteDoesNot` to `e2e/LyricEditorTest`, and
  changed the playback helpers of that class. The two cases and the helpers are untriaged: their subject is what
  stays lit during playback.
- The color of a mark comes from one set of facts. `LineHighlights.decorationFacts`
  collects them, a caller can add its own, and `LineHighlights.colorFor` applies the order of `ColorPriority`: playing,
  selected, insertion preview, lint. Return no color on the first fact. By a decision of the user (*Settled promises*,
  *Attachments and playback*), the playing color wins over the selection color for each mark that lights up with a note.
- Pass 19h added `e2e/PlaybackTest.testASelectedMarkIsDrawnInThePlayingColorWhileItsNotePlays`,
  and moved the helper `readWhilePlaying` from `e2e/LyricEditorTest` to `e2e/PlaybackDriver`. Both are untriaged.
- `PlaybackTest.testTheModeButtonAndItsShortcutAreOffDuringPlayback`, which pass 22 added, is untriaged.
- `PlaybackTest.testThePlayButtonShowsTheStopSignWhileTheSongPlays`, which pass 26f4 added, is untriaged.
- Pass 23g added `e2e/PlaybackTest.testADoubleClickOnTheTitleDuringPlaybackOpensNoDialog`, which is
  untriaged: its subject is the refusal of `SongSettingsOpenAction.openAt`.
- An action is off when it is built, and the code that builds it calls
  `updateEnabledState` after the constructor of its class returns, as
  the constructor of `PlaybackActions` does for the four actions that it builds.
  Do not evaluate an action in a constructor, because the rule of a subclass then runs
  before its fields are set. No e2e test sees the enabled state at launch, because the app starts one time in a run.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

`PlaybackController.togglePlayStop()`

  Proposing: with Loop on, the playback repeats until it is stopped, except from a selection of a
  single element, which plays to the end of the song once.

  Today: exactly that (`passesFor`), so the proposal is a description.

  Also defensible: Loop repeats every playback, so a single selected note repeats from that note to
  the end of the song. The rule is read from the method body, not from the domain.

  Not settled: no line in *Settled promises*, no Javadoc, guide or test description at the start
  commit states it, and `git log -S'canLoop'` and `-S'void setLoopSequence'` find only the legacy
  code base and a pass 27 fix that carried the rule over.

  **Answer of the user: corrected.** Asked what playback must do at the end of the song when Loop is on and
  exactly one note or rest is selected, the user said: "repeat from the beginning". So the first pass goes
  from the selected element to the end of the song, and each later pass plays the whole song from its
  beginning, until the user stops it. *Settled promises* (*Attachments and playback*) holds it. The other
  cases of Loop stay as they are.

  **Any single element, by a decision of the main session.** The question to the user named only a note or a
  rest, and said that Loop repeats in every other case. So a single selected element of any other type, such
  as a bar line, follows the same rule, with no test of the element type. The report of step 9 tells the user.
