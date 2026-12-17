# Design Pass — Load

Run by `/design-pass 33` — register row `33`, *Load*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production, all under `src/main/java/songscribe/dom/`: `SongLoad.java`, `RawLoad.java`,
`KeyedLoad.java`, `StampedLoad.java`, `PlacedLoad.java`, `PendingMarks.java`, `PendingBeam.java`,
`PendingTie.java`, `PendingTrill.java`, `TerminalLoadPass.java`, `LyricLoadPass.java`, `LineJudgedSpan.java`,
`StrandedKeyChangeException.java`, `UserOffset.java`, `AttachmentLoadPass.java`,
`RefusedSongException.java`, `SpeedOutOfRangeException.java`. Tests, all under
`src/test/java/songscribe/dom/`: `SongLoadTest.java`, `TerminalLoadPassTest.java`,
`LeadingBarLoadTest.java`, `AttachmentLoadPassTest.java`, and for `LyricLoadPass`
`RepeatLyricLoadTest.java`, `SongEndChainLoadTest.java`, `PairedGraceMelismaLoadTest.java` and
`GraceHostMelismaLoadTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the load: the stages, the marks they place, the passes they run and the refusals they throw. No question. |
| 2 Class design | ✅ | ✅ | — | Design agent: `acb84a82f49aac80f`. |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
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
  load. Pass 12d also changed the last one, for a song that a file ends in `:|:`.
- **→ Step 3.** The Javadoc of `PlacedLoad.repair` gives nine reasons for the order of its stages.
  One has no test: the gaps in words are filled before the lyric repairs. Pass 12b read the code
  and found no valid file that loads differently in the other order, so a test could not fail. This
  pass decides whether the order is a real constraint. If it is not, the reason goes.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 3.** The phase records (`RawLoad`, `KeyedLoad`, `StampedLoad`, `PlacedLoad`) and the
  public `SongLoad.LoadedSong` have constructors that any caller can use, so a phase or a loaded song
  can exist without the transition that its type stands for.
- **→ Step 3.** `SongLoad.run` opens the song in `finally`, also when the load throws and nothing can
  reach the song. That `Song.openForEditing` runs once is prose.
- **→ Step 3.** The field `RefusedSongException.message` repeats the message of `Throwable`.
- **→ Step 3.** Six public default methods of `LyricRun` (`fillWordGaps` to
  `repairGraceHostMelismas`) are for a load only, which prose alone states. They report nothing, so
  `PlacedLoad.repairLyricsReported` finds what changed by a comparison of the song before and after.
- **→ Step 3.** `TupletLoadPass.Counts` and `Placement`, and the removed count of
  `BreathMarkLoadPass`, exist only for an `info` log that repeats the report.
- **→ Step 3.** Between `fillWordGaps` and the lyric repairs, only `TerminalLoadPass` changes the
  sequence of elements. So the claimed question is `fillWordGaps` against `TerminalLoadPass`.
- **→ Step 3.** `GlissandoLoadPass` also runs between `fillWordGaps` and the lyric repairs, and it can
  change which note takes a syllable. A grace note with a glissando in front of another grace note
  is a pair for `StaffElement.canBearSyllable`, so `fillWordGaps` skips the second one. The pass then
  removes the glissando, because `hasGlissandoWithoutSecondNote` wants a pitched note, and the second
  grace note is left inside a word with no carrier. Not checked: whether a file can hold this.
- **→ Step 4.** The Javadoc of `KeyedLoad.stamp` gives no reason for the placement of tuplets, endings
  and hairpins before the stamp.
- **→ Step 5.** `SongFactory` (`src/test/java/songscribe/dom/SongFactory.java:183-192`) builds songs
  through `Song.newInLoad`, `stampAccidentalsAfterParsing` and `openForEditing`, a second load route
  beside `SongLoad.run`.
- **→ Step 5.** `RepeatLyricLoadTest`, `SongEndChainLoadTest`, `PairedGraceMelismaLoadTest` and
  `GraceHostMelismaLoadTest` check lyric report entries that no contract states.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
