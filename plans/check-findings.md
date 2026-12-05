# Check Findings — branch `design-pass-9` against `develop`

Scope: the 10 commits on `design-pass-9` since `develop`. The lyric design pass is most
of it: lyric words and melismas now cross line breaks, illegal lyric states are
unrepresentable, and lyric operations live on `LyricChain`, `LyricPosition` and
`LyricRun`.

Four reviewers read the change: Design, Contract & API, Correctness & Efficiency, and
Test Conformance. I checked each finding below against the code. Findings that I could
not confirm say so, with the confidence.

The reviewers found the core model sound. `Lyric` as a closed pair of `Syllable` and
`Carrier`, `SyllableText` that cannot be blank, the derived `Syllabic`, `SyllableEnd`
as one closed enum, and `LyricPosition` that names an element and not an index all fit
the intent. Nobody found test-only production surface. The review did find two lyric states that
the model allows and the domain forbids: a note inside a word that holds nothing (Finding 40), and a
replaced element that keeps lyrics it cannot hold (Finding 39).
---

## Production bugs

### Finding 1 — A pitch shift deletes a grace note without the lyric and glissando repairs (fixed)

**Where.** `ui/component/score/PitchShifter.java`, in `commitPitchShift`. There are two
places: the branch where the shifted note is a grace note, and the branch where a host
note moves onto the pitch of its grace note.

**What the code does now.** When a pitch shift puts a grace note on the same pitch as the
note after it, the program shows a warning and removes the grace note with
`entryLine.removeElement(index)`. `removeElement` is the bare structural removal. It
calls `removeRange` and repairs nothing.

**What is wrong.** Every other deletion of an element goes through
`EditableRun.deleteRange`. That method closes up the lyric words and melismas around the
gap, and it removes the glissando into the deleted range. The pitch shift does neither.
The user can see three results:

1. The grace note held the middle syllable of a hyphenated word. The syllable before the
   gap still continues its word, and the hyphen now joins it to the wrong syllable.
2. The grace note held the start of a melisma. Its host keeps a melisma carrier with no
   syllable at the start of the melisma.
3. A glissando from the note before the grace note now points at an element that is not
   there.

The lyrics guide says that a deleted paired grace note leaves its host with no lyric and
closes the word around the gap. A pitch shift breaks that rule. No test covers the
removal of a grace note by a pitch shift.

**What to do.** Make both branches delete through `deleteRange`, with the range from
`effectiveRange`, as the other deletions do. Then nothing outside the load passes and the
terminal-barline repair needs the bare `removeElement`, so make it non-public to edit code.
An edit can then not remove an element without the repairs.

**Fixed.** `SamePitchRule` deletes a grace note on its follower's pitch through
`deleteRange`, after every edit, and reports it in the change report. `PitchShifter` deletes
nothing. `Line.removeElement` is package-private. `SamePitchRuleTest` covers both branches.

### Finding 2 — A line can keep a stale entering hyphen after an edit on another line

**Where.** `layout/LayoutEngine.java`, in `enteringMark`. Also
`ui/component/score/StaffPanel.java`, in `layOutLines`, and
`ui/component/ScoreViewController.java`, in `songDidChange`.

**What the code does now.** A line draws a mark in front of its first syllable when a
chain enters it from an earlier line. There are two kinds of mark, and they come from two
different places:

- **An entering melisma line (extender).** The layout of the line before produces a flag,
  `hasTrailingLyricContinuation`. `StaffPanel.layOutLines` passes it to the next line,
  and the next line lays out again when the flag changes.
- **An entering hyphen.** `enteringMark` reads it from the model during layout. It calls
  `LyricChain.wordContinuesInto`, which walks back across the earlier lines to the last
  syllable. Nothing passes this fact from line to line, and nothing lays out the next line
  again when it changes.

After an edit, `songDidChange` lays out again only the lines that a mutation wrote, plus
the lines that a tie or a key move reaches. Syllabic is derived and not stored, so when the
user adds or removes a hyphen on the last syllable of a line, no mutation writes the next
line.

**What is wrong.** Take a line that ends with "glo", and a next line whose first note has
no syllable. The user types "-" after "glo". Only the first line is written and laid out
again. The second line keeps its old layout and draws no entering hyphen. The opposite
edit leaves a hyphen that should go. The same happens when a word passes through a line
with no syllables. The picture becomes correct only when the second line lays out again
for another reason, for example an edit on it, a resize or a zoom.

The same lookup also costs time. Every line that is laid out walks back through the song to
the last syllable. In a script with few or no lyrics, that walk crosses every earlier
element, for every line. `PlaybackController.linesReached` does the same walk once per
played note, and `LineInvariants.leadingContinuationColor` does it when it paints.

**What to do.** This is a design flaw: one fact about the neighbor line is read from the
model during layout, while the extender form of the same fact goes down the layout chain.
Give the hyphen the same route:

- Replace the boolean `hasLeadingLyricContinuation` with the `EnteringMark` value
  (extender, hyphen or none). `LyricLayoutBuilder.Result` of the line before produces it.
- `StaffPanel.layOutLines` passes it down, and `LineComponent` lays the line out again
  when it changes, as it does for the flag today.
- `enteringMark` and its model read go away. The walk back through the song goes away
  from layout.

The change touches `LayoutEngine`, `LyricLayoutBuilder`, `StaffPanel`, `LineComponent` and
the `LineLayoutProvider` route between them. A cache or a second flag next to the boolean
does not fix it, because the hyphen state must cascade from line to line as the extender
does.

**Decided:** a defect, so it is fixed.

Finding 40 does not make this route unnecessary. With word carriers, an entering word puts hyphen
carriers on the next line's notes before its first syllable, so that line is written and lays out
again. But when the next line's first note holds the word's next syllable, no carrier is on that line,
and `EnteringMark.HYPHEN` still draws one hyphen cell in front of that syllable. Only the line before
knows that case, so the mark must come down the layout chain.

Confidence: medium. I confirmed the two routes and the invalidation rule in the code. I did
not reproduce the stale drawing in the app.

### Finding 3 — A legacy import can leave a word with a hyphen to nothing, or to the wrong syllable

**Where.** `io/LegacyLyricsImporter.java`, in `LyricWriter.place` and `importLine`. Also
`dom/PlacedLoad.java`, in `repair`, and `layout/LyricLayoutBuilder.java`, in
`danglingHyphen`.

**What the code does now.**

- `place` drops a syllable that has no text after cleaning, or that falls on an element
  that cannot bear a syllable. It reports the drop and returns. It does not end the word of
  the syllable it stored before.
- A token at the end of a lyric block that ends with "-" is stored as a syllable that
  continues its word. No syllable comes after it.
- The load repairs in `PlacedLoad.repair` handle paired grace notes and repeats. None of
  them ends a word that no later syllable continues. `endDanglingChains` runs only on
  clipboard fragments.
- `LyricLayoutBuilder.danglingHyphen` draws a hyphen to the right edge of the staff when a
  continued word has no next syllable on its line. That is correct for a word that goes on
  to the next line. It is also what the user sees for a word that goes on to nothing.

**What is wrong.** If "glo-" comes before a syllable that is dropped, "glo" keeps its
hyphen and joins the next syllable that was stored. The score shows a hyphen into an
unrelated word. If the lyric block ends with "-", the last syllable of the song draws a
hyphen to the edge of the staff. The MusicXML writer then writes a `begin` with no `end`,
and the file reads back the same way, so the error stays in the file.

**What to do.** Make `place` end the word of the syllable before when it drops a syllable,
and end the open word at the end of the import. `LyricChain.endDanglingWord` already does
that repair. Report each repair through the change report, as the other load repairs do.

**Decided:** a defect, so it is fixed. The import ends such a word and reports it. It does not copy what the pre-2.0
program drew.

Confidence: medium. The code path is clear. I did not find a legacy file that has this
input.

### Finding 39 — A type change or a click replacement keeps the lyrics and repairs no chain

**Where.** `dom/Line.java`, `replace`. Its two edit callers: `ui/action/UIAction.java`,
`ElementReplaceable.plan` (used by `ElementTypeAction`), and
`ui/component/score/PreviewElementInserter.java`, `modifyExistingElement`.
`StaffElement.convertedFrom` builds the new element.

**What the code does now.** An edit can replace an element in place with an element of
another type:

- `ElementTypeAction` turns a selected barline into a repeat or another barline, and a note
  into a note of another duration.
- A click with a preview element over an existing element replaces it with the preview type:
  a note, a rest, a barline or a repeat. `canReplaceElementAt` refuses only a grace note, a key
  change and its barline, and a barline at the song start.

`convertedFrom` copies every lyric of the old element onto the new one, whatever the new type
is. `Line.replace` then swaps the elements and repairs the spans. It does no lyric repair, and
no modification rule handles lyrics.

**What is wrong.** Three results that the model must not hold:

1. **A chain runs across a repeat.** A word or a melisma passes over a barline. The user turns
   that barline into a repeat. The chain now crosses the repeat, which the load and every other
   edit forbid. This is the path Finding 6 asks about.
2. **A rest, barline or repeat holds a syllable.** The user clicks a rest preview over a note
   that holds "glo-". The rest keeps the syllable. Only a note or a grace note can bear one.
3. **A word or melisma loses a note without a repair.** The note that held a syllable or a
   carrier is now an element that cannot hold one, and the chain around it is not closed up.

`modifyExistingElement` already knows half of this. Its comment says that `line.replace`
carried the old host's lyrics onto the replacement, and it deletes the paired grace note so that
the deletion removes the carrier. That handles only the paired-grace case.

**What to do.** Give a replacement the same lyric repair as a deletion and an insertion. The
lyric owner, `LyricRun`, settles the chains at each replaced element: a replacement by an element
that cannot bear a syllable drops its lyrics and closes the chains around it, and a replacement by
an element that interrupts a chain (a repeat) ends the chains at it. `convertedFrom` then copies
lyrics only onto a type that can bear them. The paired-grace special case in
`modifyExistingElement` stays only for the grace note itself.

**Decided:** a defect, so it is fixed. Finding 6 depends on this fix.

Confidence: high that the lyrics are copied and that no repair runs. I did not reproduce it in the
app.

---

## Design findings

### Finding 40 — A note inside a hyphenated word holds nothing, so "covered" and "empty" are the same state

**The domain rule (stated by you).** A note always holds one of four things: a syllable, a
hyphen, a compound join, or a melisma. A note that holds none of them is truly empty, and the
lint reports it as a missing lyric.

**What the model does now.**

- A melisma follows the rule. Each note after the melisma syllable holds a `Lyric.Carrier`
  (`CONTINUES`, and `STOPS` on the last note).
- A word does not. The hyphen or compound join is stored only as the end of the syllable before
  the gap (`SyllableEnd.CONTINUES` or `CONTINUES_COMPOUND`). A note between two syllables of one
  word holds no lyric. `Lyric.Carrier.End` has no hyphen or compound kind.
- `LyricChain.lyricSpanEnd` treats an element with no lyric (`case null`) as covered by the
  syllable before it. `MissingLyricCheck` skips every covered element.

For "glo - ri - a" over four notes, note 2 stores nothing. It is in the word only because note 1
ends with a hyphen.

The pre-2.0 program followed your rule. In `SongScribe-old/.../ui/MusicSheet.java` (about line
1351), an underscore inside a word gives the next note an underscore syllable with the `DASH`
relation. So the note between two syllables of a word held an explicit hyphen marker.

**What is wrong.** "Sung on the syllable before" and "the user forgot a syllable" are one stored
state, an element with no lyric. The model tells them apart only by what comes before. So:

1. The lint cannot report a truly empty note inside a word. If the user deletes "ri" from
   "glo - ri - a", note 3 is now empty, and the lint says nothing, because the hyphen on "glo"
   now covers notes 2 and 3.
2. The two chain kinds need two sets of rules. Every melisma repair writes and removes carriers;
   every word repair works on the syllable ends only. The repairs in `LyricChain` and the walks in
   `lyricSpanEnd`, `opensLyricSpan` and `SyllabicSequence` each carry the difference.
3. `opensLyricSpan` exists to answer, for a word, what a carrier answers for a melisma. Finding
   10 is a symptom of this.

**Corrected design.** Give a word the same shape as a melisma: every note between two syllables of
a word holds a carrier that says so.

- **Decided (approved):** one `Lyric.Carrier` type with one kind enum of four values: `HYPHEN`,
  `COMPOUND`, `MELISMA` and `MELISMA_END`. The kind replaces `Carrier.End`, so no combination of
  kind and end can be illegal.
- An element with no lyric in a script is then empty, always. `MissingLyricCheck` reports every
  empty slot, with no span walk. `lyricSpanEnd` and `opensLyricSpan` go away, or become a walk over
  carriers that matches the melisma walk.
- The chain repairs treat a word gap like a melisma: a deletion or insertion inside a word writes or
  removes hyphen carriers, and a broken word removes them.
- The MusicXML reader writes a hyphen or compound carrier on each note between a `begin` or `middle`
  syllable and the next syllable. The writer writes no `<lyric>` for such a note, as it does today.
  So the file format does not change, and files saved today read into the new model.
- The legacy importer writes a hyphen carrier on each empty slot after a "glo-" token, as it writes a
  melisma carrier after "glo_".

**What the change touches.** `Lyric`, `LyricChain` (the repairs and the span walk), `LyricPosition`
(`nextSyllableSlot`, `previousSyllableSlot`), `SyllabicSequence`, `MissingLyricCheck`,
`PlaybackController`, `LineInvariants`, `LyricLayoutBuilder` (the hyphen drawing), the MusicXML
lyric reader and `LegacyLyricsImporter`. The tests of words in `LyricChainTest`, `LyricRunTest`,
`MissingLyricCheckTest` and `MusicXmlLyricChainTest` change their expected notation, because a word's
gap notes then hold a carrier.

**Decided (approved).** The model then follows the rule you stated, the lint can find every empty
note, and the word and melisma repairs become one set of rules. This finding replaces Finding 10.

Confidence: high on the current model. The corrected design follows your rule.

### Finding 4 — The melisma of a paired grace note is stored, and every slide removal must re-sync it by hand

**Where.** `dom/LyricRun.java`, `syncGraceHostMelisma`. Its callers:
`ui/SlideOperations.java` (about line 140), `ui/component/ScoreViewController.java`
(about line 890), `ui/edit/GraceModeManager.java` (about line 595), and
`LyricChain.write` and `LyricChain.breakChainAt`. The test
`GracePairLyricsTest.java` (about line 173) writes the same sequence.

**What the code does now.** A grace note is "paired" when a glissando slide joins it to its
host. The syllable of a paired grace note implies a melisma over the host, and the model
stores that melisma: the grace syllable becomes a melisma start, and the host gets a
melisma carrier.

The pairing is a fact about the slide. The melisma is a fact about the lyrics. Nothing makes
the two change together. Every code path that removes a slide must do three steps in order:

1. Read `isPairedGraceNote` before the removal, because the removal destroys the answer.
2. Remove the slide.
3. Call `syncGraceHostMelisma`.

`SlideOperations` and `ScoreViewController` each hold a copy of this block, with nearly the
same comments. The test holds a third copy. `PitchShifter.removeSamePitchGlissando` and
`EditableRun.removeGlissandoInto` also remove slides and do not run the sync. Today that is
harmless only because of the elements they are called on.

**What is wrong.** One fact has two stored forms, and a rule that no type states keeps them
equal. The next feature that removes a slide must find this rule by itself. If it does not,
the song holds a melisma start on the grace note and a stale carrier on the host. That is the
same bad state that the load pass `normalizeGracePair` repairs after the fact. `LyricChain`
also calls back into `LyricRun.syncGraceHostMelisma` for this one rule, so the chain and the
run depend on each other.

**Corrected design.** Give slide removal one owner on the run, for example
`EditableRun.removeSlide(index)`. It reads the pairing, removes the slide through
`modifyElement`, and applies the lyric result itself. Then:

- `SlideOperations`, `ScoreViewController` and the test call that one operation, and the two
  copied blocks go away.
- `removeGlissandoInto` and the pitch-shift glissando removal call it too.
- `syncGraceHostMelisma` becomes private to the run.

A further option is to store no host carrier at all, and derive it where it is read: in
layout, in the MusicXML export and in `GracePairLyrics.pairMelisma`, which already derives
the same fact from the same two lyrics. That removes the sync completely, and it also changes
`LyricLayoutBuilder`, `HorizontalSpacingCalculator`, `LyricBuilder` and the load pass.

**What the change touches.** For the single owner: `EditableRun`, `LyricRun`,
`SlideOperations`, `ScoreViewController`, `PitchShifter` and `GracePairLyricsTest`. Two copied
production blocks and one test copy go away.

**Decided (approved):** the single-owner slide operation.

Confidence: high.

### Finding 5 — The lyric editor decides the chain edits inside the Swing class, so no unit test can reach the rules

**Where.** `ui/component/LyricEditor.java`: `commitInner`, `breakChainCommitAndAdvance`,
`handleUnderscore` and `extendChainBackward`. The tests: `LyricChainTest.editorBreakCases`.

**What the code does now.** The editor decides which `LyricChain` calls to make, in what
order, and when to refuse a key with a beep. The lyrics guide states rules about this
behavior, for example "in the lyric editor, end the word on the syllable before a cleared
hyphen". The unit tests cannot call the editor, so they call the chain pieces in the order
they expect the editor to use: `breakHyphenChain`, `breakMelismaChain`, `breakChainAt`,
`backwardStretch`, `forwardStretch`, `buildBackwardChain` and `markMelismaCarrierRun`.

**What is wrong.** The tests check the pieces, not the rules. One row already does not match
the editor (Finding 21): it calls `breakChainAt` and then `write`, but a plain overtype in the
editor calls only `write`. If the editor called the wrong sequence, the tests would stay
green. The refusal when a syllable blocks a melisma also lives only in the editor, so no unit
test checks it (Finding 30).

**Corrected design.** Give `LyricChain` one commit operation. It takes the role that the
editor opened with (hyphen placeholder, melisma placeholder or none) and the write, and does
the whole break-and-write inside itself. It returns whether the edit was refused. The editor
calls that one operation and beeps on a refusal. The editor rules then have one home that a
unit test can call, and the tests derive from its contract.

**What the change touches.** `LyricEditor` (four call sites), `LyricChain`, and
`LyricChainTest.editorBreakCases`. Findings 21 and 30 then go away; without this change, their
only fixes are more hand-built sequences in the test.

**Decided (approved):** move the commit to `LyricChain`.

Confidence: medium. I confirmed that the plain overtype calls only `write`. I did not confirm
that any editor path is wrong today.

### Finding 6 — "No chain crosses a repeat" is guarded in five places, and the tests build a state the song never holds

**Where.** The rule is made true by the load pass (`endChainsAtRepeats`), the edit repairs and
paste. It is then checked again in `LyricChain` walks (`AtRepeat`), `SyllabicSequence`,
`MissingLyricCheck` and `LayoutEngine`. The tests for those checks:
`SyllabicSequenceTest.java:102–105`, `MissingLyricCheckTest.java:152–172` and
`LayoutEngineTest.java:104–107`.

**What the code does now.** Each consumer stops its own walk at a repeat. Each test of that stop
builds a song where a word or melisma runs into a repeat, which the load and the edits never
produce.

**What is wrong.** Either the song holds the rule, and the consumer checks and their tests guard
against nothing; or some path can produce such a chain, and then the rule needs one statement in
one place that can be checked.

**What I found.** Every load goes through `SongLoad.run`, which runs `PlacedLoad.repair` and so
`endChainsAtRepeats`. Insertion, deletion, paste and line deletion settle the chains. One edit
path does not: a replacement in place (Finding 39). Turning a barline that a word passes over into
a repeat leaves the word across the repeat. So today the rule does not hold.

**Corrected design.** Fix Finding 39, so that a replacement ends the chains at a new repeat. Then
every path into the song holds the rule. State it once as an invariant of the song's lyric chains,
remove the repeat checks from `SyllabicSequence`, `MissingLyricCheck` and `LayoutEngine`, and delete
the three tests (Finding 23). `LyricChain` keeps `AtRepeat`, because its walks must stop where a
chain ends.

**Decided (approved):** state the rule once, after the fix for Finding 39.

Confidence: high that the replacement path exists. Medium that no other path exists.

### Finding 7 — A `Lyric` holds its script, which the element also holds as the map key

**Where.** `dom/Lyric.java` (`script()` on the interface and both records),
`StaffElement.putLyric`, and `dom/LyricWrite.java`.

**What the code does now.** `StaffElement` stores its lyrics in a map from script to lyric, and
each `Lyric` also stores its own script. A separate type, `LyricWrite`, means "a lyric without
its script, or an erase". `LyricChain.write` turns it into a `Lyric` by adding the chain's
script.

**What is wrong.** The key and the field cannot disagree today, because only `putLyric` writes
the map. But the same concept has two shapes, and every writer must choose one. `LyricWrite`'s
`Syllable` and `Carrier` are `Lyric`'s `Syllable` and `Carrier` without one field.

**Corrected design.** Remove `script` from `Lyric`, and show an element's lyrics as a view keyed
by script. A write is then a `Lyric`, or an erase of a script. `LyricWrite.Syllable` and
`LyricWrite.Carrier` go away. The rule that blank text erases stays in `SyllableText.of`, which
already returns null for it.

**What the change touches.** `Lyric`, `LyricWrite`, `StaffElement`, `LyricChain`, and the
production readers of `Lyric.script()` outside the model: `LyricBuilder`,
`LyricEditFitCalculator`, `scriptsWithWordEndIn` and `SyllabicSequence`.

**Decided (approved):** remove `script` from `Lyric`. The script stays the key of each note's lyric
map, so each script keeps its own syllables and chains.

Confidence: medium-low.

---

## Contract findings

### Finding 8 — The lyrics guide states about twenty promises of single methods, and no Javadoc states them

This needs your confirmation for the musical clauses before any Javadoc is written.

**Where.** `guides/subsystems/lyrics.md`, the Rules list (lines 28–60), against the methods that
keep the rules.

**What the code does now.** The guide states behavior such as:

- "Close a word up around deleted elements: one that lost its end ends on the syllable before
  the gap, one that lost its beginning begins on the syllable after it…"
- "When deleted elements take a melisma's syllable, remove its carriers; when they take only
  notes under it, close it on the last note left."
- "Never stop a melisma on a paired grace note: an edit runs it on to the host, and a load ends
  a stored one on the lyric before the grace note and reports it."
- "When a grace note stops being paired, remove its melisma to the former host and end its
  syllable's word."

The methods that keep these promises say almost none of them:

- `EditableRun.deleteRange` states only the glissando result. Nothing in Javadoc says what a
  deletion does to a word or a melisma.
- `LyricChain.write`, `deleteLyric`, `breakChainAt`, `breakMelismaChain`, `breakHyphenChain`
  and `buildBackwardChain` have no Javadoc.
- `LyricRun.syncGraceHostMelisma`, `dissolvePair`, `establishPairMelisma`,
  `endMelismaBeforeGrace` and `LyricPosition.melismaStop` have none either.
  `melismaStop` keeps the rule "never stop a melisma on a paired grace note".

**What is wrong.** A caller of `deleteRange` cannot learn what happens to a hyphenated word whose
middle is deleted without the guide. Nothing links the guide to the code, so a change to a method
leaves the guide sentence wrong with no warning. The project rules say a guide states no
behavior of one member. `LyricChainTest` calls `write`, `deleteLyric` and `breakChainAt` directly,
so tests derive from methods that have no contract. Step 5's own `findings-5.md` planned full
contracts for several of these methods, and the code does not have them.

**What to do.**

1. Write full contracts for `LyricChain.write`, `deleteLyric`, `breakChainAt`,
   `breakMelismaChain`, `breakHyphenChain`, `buildBackwardChain` and `EditableRun.deleteRange`.
2. Write a domain clause for `melismaStop`, `syncGraceHostMelisma`, `repairGraceHostMelismas`
   and `dissolvePair`.
3. Delete each moved rule from the guide. The guide keeps only the rules that no single type can
   keep: one script at a time, chains cross lines but not repeats, and the repairs live on
   `LyricChain`.

I will write each clause from the guide's current words and show you the musical ones before they
go in. Finding 5 is approved, so the editor clauses go on its new commit operation, not on
`breakChainAt` and `write`. Finding 40 is approved, so the clauses describe word carriers.

Confidence: high that the promises have no Javadoc. Medium on which methods carry a full contract.

### Finding 9 — `closeMelismaAt` decides "nothing changed" by object identity

**Where.** `dom/LyricChain.java`, `closeMelismaAt`, against `Lyric.withMelismaClosed` and
`Lyric.Syllable.withEnd`.

**What the code does now.** `closeMelismaAt` asks the lyric for its closed form, and writes it
only when `closed != lyric`. That works because `withMelismaClosed` returns the same object when
nothing changes. `LyricChain.write` makes the same test with `equals`.

**What is wrong.** Nothing tells a person who edits `Lyric` that the same object must come back.
If `withMelismaClosed` built a new record every time, every melisma close would write the element,
which costs two element copies and an undo entry. The two sibling checks in one class also
disagree in form.

**What to do.** Compare with `equals` in `closeMelismaAt`, as `write` does. Records already have
`equals`, so `Lyric` then needs no promise about returning the same object.

Confidence: high.

### Finding 10 — `Lyric.opensLyricSpan` does not say which lyrics open a span

**Decided: replaced by Finding 40, which is approved.** `opensLyricSpan` goes away or becomes a walk
over carriers, so this finding has nothing left to fix. The text below records the state before
Finding 40.

**Where.** `dom/Lyric.java`, `opensLyricSpan`.

**What the code does now.** It returns true for a syllable that starts a melisma or continues its
word with a hyphen (`MELISMA`, `CONTINUES`, `CONTINUES_COMPOUND`). It returns false for a syllable
that ends a word and for every carrier. The Javadoc says only that the elements a span covers are
sung on the syllable that opened it.

**What is wrong.** `MissingLyricCheck` and `PlaybackController` depend on the answer, but a caller
cannot read it from the Javadoc. In particular, the Javadoc does not say that an empty note inside a
hyphenated word is covered by the syllable before it, so it is not a missing lyric.
`sustainsMelisma` and `script` have no Javadoc, and the `Carrier` record has no purpose sentence.

**How the two kinds of span differ in the model.**

- **Melisma.** Each note after the melisma's syllable holds a `Lyric.Carrier`: `CONTINUES`, and
  `STOPS` on the last note. The note itself shows that it belongs to the melisma.
- **Hyphenated word.** A note between two syllables of one word holds no lyric at all. Only
  `opensLyricSpan` on the syllable before it says that the note is sung on that syllable. For
  "glo - ri - a" over four notes, the note between "glo" and "ri" holds nothing, and the lint does
  not report it because the span of "glo" covers it.

**What to do.** State that a syllable opens a span when its word or its melisma goes on past it, and
that a carrier never opens one. Add one sentence each to `sustainsMelisma` and `Carrier`. You
rejected the hyphenated-word rule: a note between two syllables of a word holds a hyphen, so the
answer is Finding 40.

Confidence: medium-high.

### Finding 11 — `EditableRun.insertRun` and `deleteRange` hold clauses of the wrong kind

**Where.** `dom/EditableRun.java`, the Javadoc of `insertRun` and `deleteRange`.

**What the code does now and what is wrong.**

- `insertRun` has `@invariant index satisfies canInsertElementAt…`. That is a requirement on the
  argument, not a property that stays true. It belongs in `@param index` as a precondition.
- `insertRun` has a bold paragraph that says the method "is the whole of a multi-element
  insertion, and it exists so that no caller assembles one out of parts". Half of it is a reason
  for the design. The part a caller needs is what breaks if a caller builds an insertion from
  parts.
- `deleteRange` says the range is the one `effectiveRange` widened. That describes how another
  method makes the argument. The caller already has the range.
- `deleteRange` points at `deleteRanges` for several ranges. That is a precondition of order that
  a caller must meet, so it must say so as a precondition, or go.
- `deleteRange` does not state its lyric repair. Finding 8 covers that.

**What to do.** Move the `@invariant` into `@param index`. Cut the paragraph to the fact a caller
needs. Delete the `effectiveRange` sentence. State the order rule as a precondition.

Confidence: high on the `@invariant`. Medium on the others.

### Finding 12 — `repairNeighborsAfterInsertion` names a lyric repair that it does not do

**Where.** `dom/EditableRun.java`, `repairNeighborsAfterInsertion`, beside
`LyricRun.repairNeighborsBeforeInsertion`.

**What the code does now.** `repairNeighborsAfterInsertion` removes the glissando into the first
inserted element, and nothing else. `repairNeighborsBeforeInsertion` does only the lyric repair.

**What is wrong.** A reader sees "before insertion" and "after insertion" and expects a symmetric
pair. One repairs only lyrics and the other only glissandos. A person who adds a repair does not
know which method to extend.

**What to do.** Rename `repairNeighborsAfterInsertion` to `removeGlissandoIntoInserted`, and
`repairNeighborsBeforeInsertion` to `settleLyricChainsBeforeInsertion`. The rename tool updates the
call sites.

Confidence: high that the names mislead. The new names are a proposal.

### Finding 13 — `LyricPosition` states no precondition and no lifetime

**Where.** `dom/LyricPosition.java`, the record and `at`.

**What the code does now.** The constructor calls `run.indexOf(element)` and ignores the result, so
that an element that is not on the run throws. The class Javadoc says that edits to other elements
do not move a position.

**What is wrong.**

- Nothing states that the element must be on the run. `LyricRun.indexOf` only promises a result when
  the element is on the run, so the check in the constructor relies on behavior that `indexOf` does
  not promise.
- Nothing says what happens to a position when its own element leaves the run. `index()` then
  throws.
- `at` does not state its index range, `0 <= index < run.elementCount()`.

**What to do.** State on the record that the element is on the run, and that a position is valid
until its element leaves the run. State the range on `at`. Then delete the ignored `indexOf` call:
the project rule is that interior code does not guard a stated precondition.

Confidence: medium-high.

### Finding 14 — `SyllableText.of` does not say what it does to the text

**Where.** `dom/SyllableText.java`, `of`.

**What the code does now.** It runs the text through `StringUtils.processText(raw, ShortA.STRIP)`,
and returns null when the result is blank. The Javadoc says "cleaned, non-blank text".

**What is wrong.** `value()` can differ from the text the user typed, and the caller cannot tell
how: trimmed, inner spaces joined, a short-a mark removed. The lyric editor compares stored text with
typed text, so the difference matters.

**What to do.** State in one sentence what the cleaning changes.

Confidence: medium.

### Finding 15 — `SyllabicSequence` does not say that one instance walks one song once

**Where.** `dom/SyllabicSequence.java`, the class Javadoc.

**What the code does now.** The object remembers the end of the last syllable for each script, and
takes one element at a time. `advance` says it must be called once for every element of every line,
in order.

**What is wrong.** The class does not say that one instance is one walk through one song, and that it
cannot be reset. A caller that reuses an instance for a second song, or skips elements without
lyrics, gets wrong `begin` and `end` values, and nothing fails.

**What to do.** Add that fact to the class Javadoc.

Confidence: medium.

### Finding 16 — Three private Javadocs describe the code and not a reason

**Where.** `LyricRun.settleChainsAcross` ("Every script is settled, not only those…"),
`LyricChain.removeLyric` ("Stronger than closing a lyric's melisma…") and `LyricChain.trace` (why it
is gated).

**What is wrong.** Each describes other code or the route the method takes. A reader of the code
loses no fact without it.

**What to do.** Delete each, or cut it to the reason that stops a reader from a wrong "fix".

Confidence: medium.

---

## Correctness & Efficiency

### Finding 17 — The legacy tokenizer no longer splits on `=` or a tab

**Where.** `io/LegacyLyricsImporter.java`, `importLine`.

**What the code does now.** A token ends only at a space, a hyphen, an underscore or a line end. The
importer before this branch also treated `=` as a compound-word join and a tab as a space.

**Resolved: not a defect.** The pre-2.0 program splits a lyric line in
`SongScribe-old/.../ui/MusicSheet.java` (about line 1307). It ends a token only at a line end, a
space, a hyphen or an underscore. It does not split on `=` or a tab. The new tokenizer matches it.
No change.

### Finding 18 — "Extend the chain backward" records an undo step with no name

**Where.** `ui/component/LyricEditor.java`, `extendChainBackward`.

**What the code does now.** It runs `withModification(() -> lyricChain.buildBackwardChain(stretch))`.
Every other bracket in the lyric editor passes `commitOpName()` as the label.

**What is wrong.** When this bracket is the outermost one, the undo step has no operation name, so the
Edit menu cannot name it as it names the other lyric edits.

**What to do.** Pass `commitOpName()`, as the other brackets do.

Confidence: medium. I did not check what the Edit menu shows for an unnamed step.

### Finding 19 — Small costs that the cross-line walks add

- `StaffElement.getLyrics()` and `lyricScripts()` build a new copy of the map on each call. The load
  repairs call them once per element per line, four times per load.
- `LyricPosition.next()` and `previous()` call `Song.indexOfLine`, a linear scan of the lines, at each
  line boundary. A walk through the whole song, as in `MissingLyricCheck`, costs a number of steps
  near the square of the line count.

Nothing breaks. The costs are small at today's song sizes. The walk back in Finding 2 is the cost that
matters, and the fix there removes it from layout.

**What to do.** Return a read-only view from `getLyrics()` and `lyricScripts()`. Give `LyricPosition`
the line index when it crosses a line, so that it does not scan.

Confidence: high on the facts. Low on their effect.

---

## Test Conformance

### Tests that pass while the code could be broken

#### Finding 20 — The line-break insertion test samples 7 of the 19 element types

**Where.** `LyricRunTest.java:288–358`, the test that inserts an element at a line break that a word
crosses, then undoes it.

**What the test does now.** It builds its rows from two hand-written lists: three element types that
interrupt a chain and four that do not.

**What is wrong.** The rule is "an insertion at a line break acts as it does inside a line", for every
element type. The test beside it, inside a line, checks its table against `ElementType.values()`. This
one does not. If a new type is added, or `interruptsLyricChain` changes for one of the 12 types it
skips, this test stays green.

**What to do.** Reuse the rows of `elementTypeRows()`, run each at both sides of the line break, and
keep the check that ties the table to the enum.

Confidence: high.

#### Finding 21 — One editor row calls a sequence the editor does not use

**Where.** `LyricChainTest.java:349–355`, the row "typing a syllable over a carrier ends the melisma on
the carrier before it".

**What the test does now.** It calls `breakChainAt(2)` and then `write(2, syllable)`.

**What is wrong.** A plain overtype in the editor calls only `write`. The editor calls `breakChainAt`
only on the hyphen and underscore keys. If the plain overtype left the melisma open, this row would
still pass.

**Decided: follows the approved Finding 5.** The row calls the new commit operation.

Confidence: high that the sequence differs. I did not confirm a broken path.

#### Finding 22 — "A commit that changes nothing records no undo step" uses one example and can pass with no recording at all

**Where.** `LyricChainTest.java:370–383`.

**What the test does now.** It rewrites one word-final syllable with the same content, and checks that
every recorded batch is empty.

**What is wrong.** The check is "all batches are empty". It also passes if the recorder records nothing
at all, for example if it is not attached. The rule also covers an erase on an empty note and an
unchanged carrier, melisma start or hyphenated syllable, and the test has only one case.

**What to do.** Make a small table of writes that change nothing (a syllable, a carrier, an erase on an
empty note). Add one first row with a write that does change the lyric, and check that it records a
batch.

Confidence: high.

### Tests that assert nothing the contract promises

#### Finding 23 — Three tests check a chain that runs into a repeat, which the song never holds

**Where.** `SyllabicSequenceTest.java:102–105` ("a syllable after a repeat is single"),
`MissingLyricCheckTest.java:152–172` (a word and a melisma that stop at a repeat),
`LayoutEngineTest.java:104–107` (a word continued past a repeat that opens the line).

**What is wrong.** Each builds a word or melisma that runs into a repeat. The load, the edits and paste
never produce that. `SyllabicSequence`'s contract says nothing about repeats. Nothing breaks today, but
each test keeps a check alive that guards against nothing.

**Decided: follows the approved Finding 6.** Delete the three tests with the checks, after the fix
for Finding 39.

Confidence: medium.

#### Finding 24 — A spacing test copies the centering arithmetic, and its rows depend on a font

**Where.** `HorizontalSpacingCalculatorTest.java`, about line 196.

**What the test does now.** It computes the left edge of a syllable as
`anchor + noteheadWidth/2 - syllableWidth/2`.

**What is wrong.** That is the implementation's arithmetic. The contract of `calculateAnchorXSs`
promises that a first syllable stays `FIRST_SYLLABLE_CLEARANCE_SS` clear of the header, and that the
first-note gap ends at the leftmost ink. It does not promise that a syllable is centered. A legitimate
change in alignment that keeps the clearance would fail this test. Also, whether the syllable decides
the gap in each row depends on the real width of "na" in the AWT sans-serif font. Only a comment
records that.

**What to do.** Read the position of the syllable from the layout result. Choose syllable widths that
are clearly wider or narrower than the accidental, so that the font does not decide the row.

Confidence: medium.

#### Finding 25 — The legacy importer test checks the output of a load pass

**Where.** `LegacyLyricsImporterTest.java:141–163`.

**What the test does now.** It runs the importer through a full load and checks the lyrics `a_ | c ""`.

**What is wrong.** The `a_ |` comes from the grace-note load pass, not from the importer. The
importer's contract says only that it reports one dropped lyric for each syllable that lands on an
element that cannot bear one. A comment in the test says the same.

**What to do.** Check only the report entry here. The lyric result belongs in the load tests, where
`PairedGraceMelismaLoadTest` already covers it.

Confidence: medium.

#### Finding 26 — The Jatra Pathe fixture is a second copy of an example file

**Where.** `src/test/resources/fixtures/jatra-pathe.mssw`.

**What is wrong.** It is byte-for-byte the same as `examples/Jatra Pathe.mssw`, and the test Javadoc
names the example file as the corpus. The two copies can drift. The expected tokens come from the
pre-2.0 program, so the test is a valid corpus test.

**What to do.** Load the example file, or keep only the fixture and name it in the Javadoc.

Confidence: high.

#### Finding 27 — The e2e test repeats the unit cases of where each key lands

**Where.** `LyricEditorAcrossLineBreakTest.java:70–114`.

**What the test does now.** It checks where Tab, Shift-Tab, `_` and `-` land across a line break. Its own
Javadoc says each landing is unit-tested in `LyricChainTest` and `LyricPositionTest`.

**What is wrong.** The testing guide says an e2e test proves one wiring path, not each case. The wiring
only this test proves is the real key event, the editor opening on the right element, and the new layout
of the line. The name `testTheEditorsKeysCrossALineBreak` names no result.

**What to do.** Keep one key path that crosses a line break and checks that the editor opens on the
element in the next line. Name it for that result.

Confidence: medium.

### Promised cases with no test

#### Finding 28 — The syllabic of a syllable is sampled, not enumerated

**Where.** `SyllabicSequenceTest.java:75–120`, against `SyllableEnd.syllabicAfter(previous)`.

**What the test does now.** It checks 9 of the 4 × 5 pairs of "this syllable's end" and "the previous
syllable's end".

**What is wrong.** Missing pairs include a melisma syllable that ends a word ("hel-" then "lo_"), which
must be `end`, and a compound join in the middle of a word. If `syllabicAfter` got a word-ending melisma
wrong, the MusicXML file would hold the wrong `<syllabic>`, and `MusicXmlLyricChainTest` has no such row
either. The row name "a melisma's syllable is single" can make a reader think a melisma syllable is
always single.

**What to do.** Derive the rows from `SyllableEnd.values()` × (no previous plus `SyllableEnd.values()`),
and check the property: the syllable begins its word unless the previous one continued, and it ends or
continues by `continuesWord`.

Confidence: high.

#### Finding 29 — No unit test covers the null result of `forwardStretch` and `backwardStretch`

**Where.** `LyricChainTest`, against `LyricChain.forwardStretch` and `backwardStretch`.

**What is wrong.** Their Javadocs promise null when the end of the song or a repeat comes first. The
editor beeps on null. Every row of `LyricChainTest` starts with `assertThat(stretch).isNotNull()`, so no
row reaches the null case. Only the e2e test `LyricEditorAtRepeatTest` reaches it, through the editor's
beep, and only for a repeat.

**What to do.** Add a row for each null case: the end of the song, and a repeat.

Confidence: medium.

#### Finding 30 — The refusal when a syllable blocks a melisma has no test

**Where.** `LyricEditor`, against `LyricChainTest.java:171–180`.

**What is wrong.** The test checks only the position `reached()` returns. The decision to refuse lives in
the editor, and nothing tests it.

**Decided: follows the approved Finding 5.** The refusal is a result of the new commit operation, and a
unit test checks it.

Confidence: medium.

#### Finding 31 — `RepeatLyricLoadTest` uses one of the three repeat types

**Where.** `RepeatLyricLoadTest`.

**What is wrong.** Both rows use a right repeat. The load rule covers left, right and left-right repeats.
`LyricRunTest` enumerates all three; this test does not.

**What to do.** Drive the rows from the three repeat types.

Confidence: medium.

#### Finding 32 — `GraceGlissandoLoadPass.run` promises one report entry per line in line order, and every test has one line

**Where.** `GraceGlissandoLoadPassTest.java:76–87` and `GraceGlissandoReadTest`.

**What is wrong.** If the pass reported two lines in reverse order, no test would fail.

**What to do.** Add a row with two lines that each end with a grace note.

Confidence: high.

#### Finding 33 — The MusicXML round trip never carries a word or melisma through a rest, barline or breath mark, and the "loads clean after save" test covers one repair

**Where.** `MusicXmlLyricChainTest`, including the test at lines 131–141.

**What is wrong.** No row puts a non-syllable element inside a word or melisma, so the write-and-read of a
melisma through a rest is not checked. The "a repaired song loads clean after a save" test covers only the
melisma-on-grace repair. If the repeat repair or the glissando repair were reported again after a save,
nothing would show it.

**What to do.** Add a row with a rest inside a melisma and a barline inside a word. Make the "loads clean"
test cover each load repair.

Confidence: medium.

#### Finding 34 — `MissingLyricCheckTest` has no paired grace note without a syllable

**Where.** `MissingLyricCheckTest`.

**What is wrong.** A paired grace note takes the syllable, and its host does not. The test checks a paired
grace note with a syllable and an unpaired grace note, but not a paired grace note with no syllable. A wrong
answer there would mark the wrong note as missing a lyric.

**What to do.** Add that row.

Confidence: low to medium. I did not read `MissingLyricCheck` closely.

### Other test findings

#### Finding 35 — `LintSongs` repeats the lyric note builders in `LyricNotes`

**Where.** `src/test/java/songscribe/lint/LintSongs.java`: `pairedGraceNote`, `sung` and `carrier`.

**What is wrong.** `LyricNotes.pairedGrace`, `withLyric`, `syllable` and `carrier` build the same notes.
The only difference is that the `LintSongs` versions take a script.

**What to do.** Give the `LyricNotes` builders a script argument, and delete the `LintSongs` copies.

Confidence: high.

#### Finding 36 — `LyricNotes.lyricAt` is public and only `LyricNotes` reads it

**Where.** `src/test/java/songscribe/dom/LyricNotes.java`, `lyricAt`.

**What to do.** Make it private.

Confidence: high. I confirmed the only reference.

#### Finding 37 — `LyricChainTest` has an interface layer for one three-row table

**Where.** `LyricChainTest`: `WalkCase`, `Walk` and `assertLandsWhereExpected`.

**What is wrong.** The indirection serves only the `coveringLyricSpan` table, which has three rows. A reader
must follow three types to read three cases.

**What to do.** Write the table as direct rows of input and expected position.

Confidence: medium.

#### Finding 38 — Four test names state the setup and not the result

**Where.** `testEachTokenTakesTheNextNote`, `testEachSyllableIsGivenItsPlaceInItsWord`,
`testALyricChainIsReadBackAsWritten` and `testTheEditorsKeysCrossALineBreak`.

**What to do.** Rename each to state the condition and the promised result.

Confidence: medium.
