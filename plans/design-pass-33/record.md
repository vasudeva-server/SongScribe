# Design Pass — Load

Run by `/design-pass 33` — register row `33`, *Load*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production, all under `src/main/java/songscribe/dom/`: `SongLoad.java`,
`ElementInLine.java`, `MarkEnds.java`, `PendingMarks.java`, `PendingBeam.java`,
`PendingTie.java`, `PendingTrill.java`, `TerminalLoadPass.java`, `LyricLoadPass.java`, `LineJudgedPendingSpan.java`,
`StrandedKeyChangeException.java`, `UserOffset.java`, `AttachmentLoadPass.java`,
`RefusedSongException.java`, `SpeedOutOfRangeException.java`. Tests, all under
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

A *host* is the note after a paired grace note, which is the note that the grace note slides into. A
*carrier* is the lyric with no text that a note holds when a word or a melisma runs over it. "The
start commit" is `a5d01627`, the commit that this pass started from.

### `LyricLoadPass`

`LyricLoadPass.repair(Song)`: the notes inside a word

  Proposing: after a load, each note and each grace note that can bear a syllable, and that stands
  between two syllables of one word, holds the word's carrier. This holds also when the load removed
  a glissando there.

  Today: the code does this. At the start commit it did not in one case. Two grace notes stand inside
  a word, and a damaged file gives the first one a glissando to the second. The load passed over the
  second grace note as a host, and then removed the glissando, because a glissando must lead to a
  pitched note. The second grace note then stood inside the word with no carrier. The load now removes
  such a glissando first.

  Also defensible: a grace note inside a word breaks the word, or stays empty, because the file gave
  it no syllable and it is an ornament. The proposal treats it as any other note inside a word, so
  the hyphen runs over it.

  Not settled: the Javadoc of `LyricChain` at the start commit settles the general rule, "Every note
  between two syllables of one word holds a carrier of the word's kind". It does not name a grace
  note, and this pass changed how the app acts in the case above. No line in *Settled promises*
  covers it, and `git log -S'glissando in front of it is removed'` finds only this pass. The case came
  from a check of the order of the load stages, not from a question about music.

`LyricLoadPass.repair(Song)`: a syllable on both notes of a pair

  Proposing: when a paired grace note and its host both hold a syllable, the load keeps the grace
  note's and deletes the host's. A word that the grace note's syllable continued ends on the grace
  note. The hyphens and the melisma that the deleted syllable started go with it. The change report
  names each line that lost a syllable, and each line on which a word was ended. It does not name a
  line that lost only hyphens or a part of the melisma.

  Today: the code does this. At the start commit the load deleted the host's syllable and reported
  nothing. The word of the grace note stayed open, so it ran on into the next word or past the end of
  the song, and the notes after the deleted syllable kept the carriers of its word and of its melisma.

  Also defensible: the word of the grace note continues to the next syllable after the host, because
  the file says that it continues. The proposal ends it, because the next syllable of that word was
  the deleted one, and the syllable after it can belong to another word. A second reading keeps the
  host's syllable, because the host is the longer note. A third joins the two texts on the grace note,
  so that no text is lost.

  Not settled, except for which syllable stays: `GracePairLyricsTest` at the start commit states that a
  load "keeps the grace note's syllable when both hold one". It says nothing about the word, the
  hyphens, the melisma or the report. No line in *Settled promises* and no Javadoc at the start commit covers them,
  and `git log -S'carriers of its melisma'` finds no commit.

`LyricLoadPass.repair(Song)`: a melisma that a host's syllable cuts off

  Proposing: a melisma can run from an earlier syllable over a paired grace note into a syllable on
  the host, which cuts it off. The load ends that melisma on the last lyric before the grace note, and
  the host's syllable moves to the grace note. When that last lyric is the syllable that started the
  melisma, no melisma is left. The change report names the line as one with a shortened melisma.

  Today: the code does this. At the start commit the host kept its syllable, the grace note kept the
  carrier of the earlier melisma, and nothing was reported.

  Also defensible: the earlier melisma stays over the grace note, and the new syllable starts on the
  host, as the file states it. A singer would then slide into the new syllable on the old one. The
  proposal follows the rule that a grace note and its host are sung on one syllable, which stands on
  the grace note.

  Not settled: the Javadoc of `LyricRun.endMelismasBeforePairedGraceNotes` at the start commit, and
  commit `1b860d06`, settle only a melisma that stops on the grace note. No line in *Settled promises*
  and no test at the start commit covers one that runs on into a syllable on the host, and
  `git log -S'cut off there'` finds no commit about lyrics. The promise came from a check of the
  invariant that a host holds no syllable, which was false in this case.

### `LyricRun`

`LyricRun.normalizeGracePair(int)`

  Proposing: a syllable that moves from a host to its grace note keeps its melisma. The melisma starts
  on the grace note, runs over the host, and ends on the note that it ended on before. This applies
  when the user joins a grace note to a note, and when a file that holds such a pair is opened.

  Today: the code does this. When no later note carries the melisma on, it ends on the host. At the
  start commit the melisma was cut to end on the host, and the later notes kept carriers that no
  syllable started.

  Also defensible: the melisma ends on the host and the carriers after it are removed, because the
  grace note and its host are one sung unit. The proposal keeps the length, because a grace note in
  front of a syllable does not change how long the syllable is held.

  Not settled: at the start commit the Javadoc of `normalizeGracePair` states only that the element is
  a paired grace note, and that of `repairGraceHostMelismas` states the move of the syllable and the
  melisma over the host, not where a longer melisma ends. No line in *Settled promises* and no test at
  the start commit covers it, and `git log -S'note that it ended on before'` finds no commit.
