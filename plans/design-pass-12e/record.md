# Design Pass — The document

Run by `/design-pass 12e` — register row `12e`, *The document*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/Song.java`
- `src/main/java/songscribe/dom/IndexedList.java`
- `src/main/java/songscribe/dom/LineDraft.java`
- `src/main/java/songscribe/dom/Script.java`
- `src/main/java/songscribe/dom/LineRest.java` (step 3 made it)
- `src/main/java/songscribe/dom/StoredLayout.java` (step 3 made it)

Tests:

- `src/test/java/songscribe/dom/SongAccidentalWalkTest.java`

Tests of other rows that also test members of the target:

- `src/test/java/songscribe/dom/LineDeletionTest.java`
- `src/test/java/songscribe/dom/LineTest.java`
- `src/test/java/songscribe/dom/SongLoadTest.java`
- `src/test/java/songscribe/dom/TerminalMoveTest.java`
- `src/test/java/songscribe/dom/TerminalReplacementTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 12 ran steps 1 and 2 as one pass before it was split. `plans/design-pass-12/findings-1-2.md` holds the **Decision:** lines of step 2 for all five rows, and `plans/design-pass-12/step-2-build.md` is its plan. The last of rows `12a` to `12e` to close deletes `plans/design-pass-12/`. |
| 2 Class design | ✅ | ✅ | [step-2-build.md](../design-pass-12/step-2-build.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and open for review · ✅ resolved ·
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

- `Line` holds a concrete `Song` (`dom/Line.java:73`) and calls ten of its
  members: `lineCount`, `applyChange`, `modifyElement`, `getLine`, `indexOfLine`,
  `keyInheritance`, `terminal`, `isReplaying`, `report` and `firstNonEmptyLineIndex`. The three policy checks and `isTerminal` are on
  the `TerminalMaintainer` that `terminal` answers. `LineSpans` and `Span` also call
  `isReplaying`, and `Span` calls `report`. `UnitTest.minimalSongMock()` therefore mocks the whole `Song` class. Row 12
  decides the narrow interface a line needs from its song. `Line.nextRun` and `previousRun`,
  which carry lyric chains across a line break, reach the neighboring lines through
  `indexOfLine`, `lineCount` and `getLine`, so the narrow interface must give a line its
  neighbors.
- `Song` builds and exposes the one `Linter` of the song
  (`dom/Song.java:209`, `:414`), so `dom` imports `lint` while every `lint` check walks a
  `Song` (`getLines`, `elementAt`, `locationOf`, `getActiveScript`). Row 12 decides who owns
  the linter. If `Song` keeps it, row 31 is reviewed against a `Song` that depends on it.

Items 7 and 4 of step 2 settled the two items above, and they are built.

- `Song.deleteLine` sweeps the key changes that the deletion strands before it calls
  `removeLine`, so the sweep stays in the edit when item 4 of step 3 divides `removeLine`.
- `TerminalMaintainer.isTerminal` keeps two guards, because `LineDraft.append` asks it through
  `Line.effectiveElementCount` before a reader places the first line. The song can then have no
  line, and the line no element. Item 7 of step 3 replaces the method and keeps the guards that
  this needs.
- `KeyInheritance.settleFirstLine` has no check for a song with no line. Outside an edit, the
  caller must not remove the sole line, and `takeOutLine` of item 4 takes that precondition.
- `SongLoad.SongBuild.build` answers the `PendingMarks` alone, and item 17 keeps that.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 5.** `Song.removeLine` has no production caller but `Song.deleteLine`, and six test
  classes call it directly (`SongAccidentalWalkTest`, `LineDeletionTest`, `InheritedKeyPropagationTest`,
  `EndingSectionRuleTest`, `ChangeReportResolutionTest`, `DeliveredEditTest`). Each such case skips
  the stranded-key sweep and the lyric repair of `deleteLine`, which a user's deletion always runs.
- **→ Step 5.** No test states these results of step 3:
  - A damaged MusicXML number refuses the file: a width that is zero, negative or not finite, a
    line rest below the minimum or not finite, a row height adjustment that is `NaN`, and a
    position of a mark out of the range of a `double`.
  - When the line after a line that ends in `:|` is deleted, the right repeat stays the same
    element, and the batch has no `ElementReplacement` for it.
  - When the first line is deleted, the next line keeps the key that it ran in, and one undo
    restores the song.
- **→ Step 5.** `SongFactory.atLayout` and `atLineWidth` hold the layout of a test song in a
  `ThreadLocal` scope, because no production code can change the width of a song.
- **→ Step 7.** The Song Settings dialog gathers its fonts in a new way: each tab writes its
  chosen fonts into the fonts that the dialog was given. The line insertions and deletions at both
  ends of a song also changed.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

**`Song`**

`Song.insertEmptyLine(int)`

  Proposing: an empty line breaks no lyric chain, so a word or a melisma that crosses a place where
  an empty line is inserted still crosses it. A new first line starts in the key that the old first
  line ran in, and the old first line keeps its key.

  Today: both agree with the code. The chain sentence was already in the Javadoc and I kept it; the
  code only inserts the line and repairs no chain.

  Also defensible: an inserted line is a line break like any other, which ends a melisma, as a
  notator who thinks "new line, new phrase" would expect.

`Song.removeLine(int)`

  Proposing: a line that becomes first keeps the key it ran in. When the last line goes, a closing
  repeat that ends the new last line stays a closing repeat (`:|:` becomes `:|`), and any other
  ending becomes a final double barline.

  Today: agrees. The user confirmed the sole-line case (new line, the key of the sole line, final
  double barline). The longer-song terminal sentence was already in the Javadoc and the first-line
  key was in no Javadoc; both are read from the body.

  Also defensible: `:|:` ends the song with a final double barline, because `:|` at the end of a
  song has nothing to repeat to.

`Song.deleteLine(int)`

  Proposing: in each script, the words and melismas on the two sides of the gap stay apart when the
  deleted line held the end of a word in that script, and join across the gap otherwise.

  Today: agrees; read from `LyricRun.repairChainsAfterDeletion`.

  Also defensible: they always stay apart, so a deletion never makes a syllable continue into a
  syllable that it was not written next to.

`Song.replaceTerminal(TerminalType)`

  Proposing: the new final barline carries the annotation and the hand-placed offsets of the one it
  replaces.

  Today: agrees (approved at step 2, item 4); the Javadoc was already there.

  Also defensible: none found.

`Song.lyricWords(Script)`

  Proposing: each syllable is in exactly one word and a word is all its syllables across notes and
  line breaks; a melisma adds nothing to its word and ends it; a word holds a hyphen only where a
  compound joins or a syllable's text has one.

  Today: agrees with `SongLyricWordsTest` and the code. Kept from the existing Javadoc, read from
  the body.

  Also defensible: a melisma ends a word only at the melisma's last note, not at its first.

**`LineRest`**

`LineRest.MIN_SS`

  Proposing: a line rest below 1.0 staff space is refused, and the minimum is part of the contract.

  Today: agrees. The value is the clamp that a past commit applied; no source says why it is 1.0.

  Also defensible: any other floor, or none, with layout then clamping the spring; I found no
  musical reason for 1.0.
