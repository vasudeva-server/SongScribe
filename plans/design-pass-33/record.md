# Design Pass — Load

Run by `/design-pass 33` — register row `33`, *Load*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production, all under `src/main/java/songscribe/dom/`: `SongLoad.java`,
`ElementInLine.java`, `MarkEnds.java`, `PendingMarks.java`, `PendingBeam.java`,
`PendingTie.java`, `PendingTrill.java`, `TerminalLoadPass.java`, `LyricLoadPass.java`, `LineJudgedPendingSpan.java`,
`StrandedKeyChangeException.java`, `UserOffset.java`, `AttachmentLoadPass.java`,
`RefusedSongException.java`, `SpeedOutOfRangeException.java`,
`ConflictingHostSyllableException.java`. Tests, all under
`src/test/java/songscribe/dom/`: `SongLoadTest.java`, `TerminalLoadPassTest.java`,
`LeadingBarLoadTest.java`, `AttachmentLoadPassTest.java` and, for `LyricLoadPass`,
`LyricLoadPassTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the load: the stages, the marks they place, the passes they run and the refusals they throw. No question. |
| 2 Class design | ✅ | ✅ | — | Design agent: `acb84a82f49aac80f`. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | Findings agent: `ab0879346158842ab`. |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
| 8 Adversarial review | ✅ | n/a | — | |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- **→ Step 5.** `AttachmentLoadPassTest`, `LeadingBarLoadTest`, `SongLoadTest` and
  `TerminalLoadPassTest` were added or changed by pass 12b and are untriaged: their subject is the
  load. Pass 12d also changed the last one, for a song that a file ends in `:|:`. Triaged in step 5:
  each is kept, because each case derives from a stated order reason, refusal or stage effect.
  The four lyric load classes are one class, `LyricLoadPassTest`, with one case table that asserts
  the lyrics and the report of each case.
  `SongFactory.buildSong` stays a separate route, by experiment: with `buildSong` running
  `SongLoad.run` and `PendingMarks.NONE`, the unit suite had 268 failures of 3557 tests in 30
  classes. They are one kind: the load stages repair the state that the test's fixture is the input
  of. A load appends the song's terminal, so a fixture's indices and lyric notation change
  (`EndingTest`, `LyricChainTest`, `MidiRepeatTest`, `TieTest`); it removes leading bars
  (`SongStartRuleTest`, `AccidentalChainTest.java:346`), ends chains at repeats and the song's end
  (`LyricChainTest`, `LyricRunTest`) and fills word gaps. The tests of the edit-time rule on that
  state cannot start from a loaded song, so the factory is restored.
- **Settled in step 3.** The Javadoc of `PlacedLoad.repair` gave a reason with no test: the gaps in
  words are filled before the other stages. The order was a defect. A fill in front of the glissando
  stage left a grace note inside a word with no carrier. `LyricLoadPass.repair` now fills the gaps
  first in the lyric stage, and `SongLoadTest` holds the case.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.


## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

None is open. The user answered each one in step 8, and *Settled promises* of
`plans/design-pass-register.md` holds the answers. Two of them changed the code: a file in which the
syllable of a host conflicts with the lyric of its paired grace note is refused, as
`ConflictingHostSyllableException`. The promise about the notes inside a word was settled before this
pass, by the Javadoc of `LyricChain`.
