# Plan: Lyric `<end-line>` Support (#761)

**Created:** 2026-08-10  <br>
**Branch:** `761`  <br>
**Status:** Completed

---

## Domain rules (every phase depends on these)

- **The two starts.** Each line of the lyrics has a **musical start** and a **lyric start**, one for
  every `Script`. The musical start is the note, grace note or rest where the line begins for the
  performer. It owns the mark in the lyric row, the bar in front of the line and the triangles on that
  bar. It is the only one that is stored, as a `LinePlace` on `DottableElement`. The lyric start is the
  first note or grace note at or after the musical start. It owns the rules about words and syllables,
  and is computed, never stored. For a line that begins on a note, both are that note.
- **The opening of the song.** The first note, grace note or rest of the song always is a musical start,
  also when the song has no lyrics. The song adds no barline for it, and no barline behind it is
  protected. When another element becomes the first of the song, the old one keeps its line start if it
  stays on a later place that is first on its `Line` or behind a bar.
- **A rest as a later musical start.** A rest can be one only while nothing but rests and at most one
  breath mark stand between it and its lyric start. A rest that a word or a melisma passes through, or
  ends on, starts no line and does not stand between a musical start and its lyric start: the toggle is
  refused there, the load drops a line start that the file states there, and the default passes it.
- **Word start.** A lyric start that holds a lyric must hold a syllable that begins a word in at least
  one script, and no carrier and no later syllable of a word in any script. `/` and the default mark
  only a line whose lyric start is such a note. A lyric start with no lyric occurs only at the opening,
  or because a line start moved to it when it was entered.
- **The line-start barline.** A later musical start is the first element on its `Line`, or stands behind
  a bar: any barline or repeat directly before it, or a key change that itself stands behind one. The
  song adds a single barline where the bar is missing. When the line start is lost or stopped, the song
  removes a `SINGLE_BARLINE` without an annotation directly before the musical start; any other bar
  stays, an annotated barline also when the note behind it is deleted. When a line start moves within
  its own opening, so that its lyric start is still the lyric start of a line, the barline stays.
- **A deletion** takes the unannotated single barline in front of a line start only when it takes
  everything from the musical start through the lyric start.
- **Endings.** An ending that starts on a deleted single barline moves to the first note or rest left of
  its first bracket. One that ends on it moves to the last note or rest left of its second bracket. The
  ending goes, and is reported, when no such element exists or the moved ending is not well formed.
- **No line starts inside a beam, a tuplet or a glissando.** A line cannot start where it lacks its bar
  and a single barline would break a span or a glissando. A load drops a stated line start there and
  keeps the music.
- **Entries directly before or behind a line start:**

  | Edit | Result |
  | --- | --- |
  | A note or rest is entered between the bar and the line start | The line begins at the first entry that can be a musical start, and whose lyric start holds no lyric or begins a word. `\| n` with a rest entered gives `\| rest n`, with no added barline. |
  | A note is entered between the starting rest and the syllable | The rest stays the musical start. The new note is the lyric start. |
  | A bar, a key change or a second breath mark is entered there | The line begins at the first note or rest behind it. The bar in front of the old start stays. |
  | The starting rest, or a rest between it and the syllable, gets the carrier of a word or a melisma | The line begins at the first note or rest behind that rest. The bar in front of the old start stays. |

  When no entry qualifies, the line start stays on its own element, which gets a barline in front of it.
- **Changes to a line start:**

  | Edit | Result |
  | --- | --- |
  | The starting rest is deleted, and its lyric start stays | The line begins at the next rest, or at the lyric start, behind the same bar. |
  | The starting rest becomes a note | The line begins at that note. |
  | In a later line, the lyric start is deleted, becomes a rest, loses its last syllable, or is joined to the word or the melisma before it in any script | The line start is lost, also when the next note begins a word, and also while another script still begins a word there. |
  | The opening element is deleted | The next note or rest of the song opens the first line. |
  | The opening note loses its syllable or becomes a rest | It stays the musical start. |

  A note whose lyric is erased in one script keeps its line start while it holds a syllable that begins
  a word in another.
- **The message about a deleted line start** shows after the edit, from one listener. A line start is
  lost when the settlement stops it, or when its lyric start left the song. It is not lost when it
  moves, when the user stops it with the toggle, or when it is the opening of the song. An undo, a redo
  and a load show no message.
- **Neighbors.** `/` does not start a line when, in some script, the text between the lyric start and the
  line start before it or after it would hold only one syllable, or would hold none in every script. A
  start that the toggle moves does not count.
- **The toggle.** `/`, the menu command and the open lyric editor act on a note, a grace note or a rest,
  by the same check. For the host of a grace note, it acts on the grace note.
  - On the opening of the song, and on every element up to and with its lyric start, it is refused.
  - On another musical start, the line stops.
  - On a note or grace note that is no musical start, the line starts there, when the note begins a
    word, the note is first on its `Line`, stands behind a bar or can take a barline that breaks nothing,
    and the neighbors allow it.
  - On a rest, the line starts there under the same conditions, where its lyric start begins the word
    and only rests and at most one breath mark stand between the two.
  - On an element between the musical start and the lyric start of a later line, the lyric start
    included, the start moves there: with `*` for the musical start, `| *R N=c` becomes `| R | *N=c`.
    The old barline stays. A second toggle stops the line.
  - On every other element it is refused.

  Where it is refused, it beeps one time and changes nothing. With any other selection, the command does
  nothing and does not beep. The app never asks where the line starts.
- **The marks.** Each musical start shows a mark in the lyric row: left of the syllable of a note, and
  centered under a rest. The syllable behind a starting rest has no mark. The barline or repeat that the
  musical start stands behind shows a triangle above the staff and one below it. A line start that is
  first on its `Line` has no bar, so it shows no triangle.
- A file that does not state line starts gets the default at load: on each `Line`, a line starts at the
  first note that can start one. When only rests and at most one breath mark stand between that note and
  the start of the `Line`, or the bar that opens the `Line`, the line begins at the first of those rests.
  The `Line` that holds the opening of the song gets no second start. The default can mark neighbors.
- A clipboard fragment holds no line start.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Line Start Model](#-phase-1-line-start-model) | ✅ Complete | — |
| 2 | [Bars Of A Line Start](#-phase-2-bars-of-a-line-start) | ✅ Complete | — |
| 3 | [Settlement And Load](#-phase-3-settlement-and-load) | ✅ Complete | — |
| 4 | [MusicXML](#-phase-4-musicxml) | ✅ Complete | — |
| 5 | [Layout And Rendering](#-phase-5-layout-and-rendering) | ✅ Complete | — |
| 6 | [Commands And Alerts](#-phase-6-commands-and-alerts) | ✅ Complete | — |
| 7 | [Unit Tests And Gate](#-phase-7-unit-tests-and-gate) | ✅ Complete | — |
| 8 | [End-To-End Tests](#-phase-8-end-to-end-tests) | ✅ Complete | — |
| 9 | [Guides](#-phase-9-guides) | ✅ Complete | — |
| 10 | [End-To-End Run](#-phase-10-end-to-end-run) | ✅ Complete | — |

Phases 1 to 6 do not compile and run no test. Phase 7 is the gate.

---

## ✅ Phase 1: Line Start Model

**Status:** Complete  <br>
**BlockedBy:** —  <br>
**Files:** src/main/java/songscribe/dom/LinePlace.java, src/main/java/songscribe/dom/DottableElement.java, src/main/java/songscribe/dom/RestElement.java, src/main/java/songscribe/dom/NoteElement.java, src/main/java/songscribe/dom/ElementWrite.java, src/main/java/songscribe/message/mutation/ElementField.java, src/main/java/songscribe/dom/StaffElementRun.java, src/main/java/songscribe/dom/ProjectedLine.java, src/main/java/songscribe/dom/LyricRun.java, src/main/java/songscribe/dom/LyricChain.java, src/main/java/songscribe/dom/DetachedRun.java, src/main/java/songscribe/dom/Fragment.java  <br>
**Recommended model/effort:** Opus, high effort — a new recorded field of a note or rest, read the same on a line and on a projection

Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Read
`.claude/rules/contracts.md`, `guides/subsystems/lyrics.md`, `guides/concepts/lyrics.md`,
`guides/subsystems/undo.md` and `guides/subsystems/clipboard.md` first. Do not compile.

### Tasks

1. **The state is on the note or rest.** Create the enum `songscribe.dom.LinePlace` with `IN_LINE` and
   `LINE_START`: whether a line of the lyrics begins for the performer at an element. Hold it in
   `DottableElement`, the type of notes, grace notes and rests, so no bar, breath mark or key change can
   start a line, by type. Read it with `getLinePlace()`, and make `LinePlace.of(StaffElement)` public.
   Copy it in `copySubtypeStateFrom`, and in `applySubtypeConversionFrom` when the source is a
   `DottableElement`, so an element that becomes another kind of note or rest keeps it. `Lyric`,
   `LyricEdit` and `LyricWrite` do not change.

2. **The write.** Add `ElementWrite.SetLinePlace(LinePlace place)` for a `DottableElement`, with the
   new field `ElementField.LINE_PLACE`, which affects no duration and enters no accidental chain.
   Every change of a line start is this write through `Line.write`, so undo and redo restore it.
   Classify the field in each switch over `ElementField`.

3. **One reading for a line and a projection.** Add to `StaffElementRun` `linePlaceAt(int index)`,
   `default boolean startsLineAt(int index)` defined on it, which answers for the musical start, the
   indexes of the line starts, which every scan uses, and `lyricStartOf(int lineStartIndex)`.
   `ProjectedLine` must answer what the edit leaves and must not replace the element by a copy: hold the
   place in `ProjectedLine.Slot` beside the lyrics, and override only `linePlaceAt`. Add to `LyricRun`
   `default void writeLinePlace(DottableElement element, LinePlace place)`. On a `ProjectedLine`, a
   write of a line start or of a lyric, through `write` too, goes to the state that the preview keeps
   beside the element, and every other write to the copy.

4. **Word start.** Add to `LyricChain` a query for what an element holds in its script: nothing, a
   syllable that begins a word, or a carrier or a later syllable of a word. Use `wordRunningInto` to
   tell the two syllables apart, and return a nested enum. Add to `LyricRun`
   `default boolean holdsWordStart(int index)`: in at least one script the element holds a syllable
   that begins a word, and in no script it holds a carrier or a later syllable of a word.

5. **A fragment holds no line start.** Add to `DetachedRun` a `clearLineStarts()` that writes
   `LinePlace.IN_LINE` with `ElementWrite.writeDetached`, and call it in `Fragment.capture` beside
   `clones.endDanglingChains()`. It clears rests too. Add an `@invariant` clause to `Fragment.capture`:
   no copied element starts a line.

---

## ✅ Phase 2: Bars Of A Line Start

**Status:** Complete  <br>
**BlockedBy:** 1  <br>
**Files:** src/main/java/songscribe/dom/StaffElementRun.java, src/main/java/songscribe/dom/Line.java, src/main/java/songscribe/dom/ProjectedLine.java, src/main/java/songscribe/dom/DetachedRun.java, src/main/java/songscribe/dom/ElementSubstitution.java, src/main/java/songscribe/dom/LyricRun.java, src/main/java/songscribe/dom/RecordedChange.java, src/main/java/songscribe/dom/ChangeReason.java, src/main/java/songscribe/dom/Span.java, src/main/java/songscribe/dom/LineSpans.java, src/main/java/songscribe/dom/Ending.java, src/main/java/songscribe/dom/Beam.java, src/main/java/songscribe/dom/Tuplet.java, src/main/resources/songscribe/strings.properties  <br>
**Recommended model/effort:** Opus, high effort — the ranges that every deletion, replacement and selection reads

Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Read
`.claude/rules/contracts.md`, `guides/subsystems/key-changes.md`, `guides/subsystems/selection.md`,
`guides/subsystems/span-invalidation.md`, `guides/subsystems/change-report.md` and
`guides/conventions/strings.md` first. Do not compile.

Phase 1 added `StaffElementRun.startsLineAt(int index)`, which answers for a line and for a
projection.

### Tasks

1. **Behind a bar.** In `StaffElementRun`, beside `isKeyChangeBehindBarline`, add:
   - `default boolean isBehindBar(int index)` — the element at `index - 1` is a barline or a repeat,
     or a key change behind one;
   - `default boolean owesLineStartBarline(int index)` — `index` is above 0, `startsLineAt(index)`,
     `isBehindBar(index)` is false, and the element is not the opening of the song.

   Name the predicate of a `SINGLE_BARLINE` with no annotation `isUnannotatedSingleBarlineAt`, not
   private: it is the only bar that the song adds, for a key change or for a line start.

2. **The barline goes with the line start.** `StaffElementRun.effectiveRange`, which knows both ends
   of a range, takes the bar in front of a line start when the range holds everything from the musical
   start through the lyric start and `isUnannotatedSingleBarlineAt` is true of the bar. The pair of a
   grace note and its host counts from the grace note, which holds the line start of the pair. An
   annotated barline, a double barline, a repeat, and the barline of a key change stay. The rule does
   not look at endings (task 8). `Selection.Range.showsAsSelected` then shows the barline selected with
   the element. State the rule in the Javadoc of `effectiveRange`. `Fragment.capture` keeps
   `beginIncludingKeyChangeBarline`.

3. **A key change leaves the bar of a line start.** A line start can stand behind `| key`. Make
   `effectiveRange` not take the bar in front of a key change at its beginning when the element
   directly behind the range starts a line, and make `restatingKeyChangeRange` answer only the key
   change in that case. State it in both Javadocs: the bar then belongs to the line start too.

4. **The bar is not deleted or replaced alone.**
   - Add `default boolean leavesLineStartWithoutBar(EffectiveRange range)`: the element directly
     behind the range starts a line, and without the range it would be neither first on its line nor
     behind a bar. It is false for a range that begins at index 0, and for the opening of the song.
     Phase 6 asks it before a deletion and refuses the gesture.
   - Make `canReplaceElementAt` refuse a bar that stands directly before a line start
     (`isBarDirectlyBeforeLineStartAt`), unless `incoming` is a bar. Add the case to its Javadoc.

5. **A barline that would break something.** Add
   `boolean breaksSpanWithBarlineAt(int index)` to `StaffElementRun`: a single barline inserted at
   `index` would end a span or a glissando. It has no special case for a replaced element.
   - Each kind of span states its rules for an insertion, a deletion and a replacement one time, over
     a list of elements and the positions of the two ends of the span. `Span.outcomeFor` and the
     projection both use that statement.
   - A `ProjectedLine` starts with the spans of its line, and adds the spans of a paste. Each step of
     the edit applies to them the outcome that the real line applies: a span that ends by the step
     goes, and one that is reshaped moves.
   - `DetachedRun`: it has no spans, so only the glissando counts.

6. **A replaced host takes the barline of its grace note.** `ElementSubstitution.delete` removes the
   grace note through `effectiveRange`, which can include the barline, so
   `ElementSubstitution.takenRange` must include it too: when the replaced element takes its grace
   note along, the range holds the barline that a deletion of the pair takes. In the constructor, take
   the grace note from `index - 1`, not from the start of the range. `begin` then stays the index of
   the new element on the projected line, for `joinedRepeatIndex` and for the joined range.

7. **A glissando that an edit removes is reported.** An edit that puts something else after the first
   note of a glissando, or deletes its second note, removes the glissando with no entry in the Messages
   panel, although the same edit reports a beam or a tuplet that it breaks. Both removals are in
   `src/main/java/songscribe/dom/LyricRun.java`: `settleGlissandoOutOf` (an insertion, a replacement,
   the commit of a grace note entry) and `removeGlissandoInto` (a deletion).
   - Add the constant `GLISSANDO_NO_SECOND_NOTE` to `ChangeReason.General`, with the string
     `report.reason.glissando.no.second.note = The note it led to no longer stands directly after it.`
     It is true of each of these edits.
   - Add `RecordedChange.glissandoRemoved(Line line)` with `ChangeHeading.GLISSANDOS_REMOVED` and that
     reason.
   - Add to `LyricRun` `default void reportGlissandoRemoved()`, which does nothing, because a projection
     and a detached run have no report. `Line` overrides it with `song.report`. Call it in the two
     methods, directly after each removal.
   - `removeSlide` itself reports nothing: the user's own removal of a glissando, and
     `SamePitchRule.removeSamePitchGlissandos`, whose contract says why it is not reported, call it.
   - Add the report to the `@effects` of `Line.deleteRange` and `Line.insertRun`, and to the Javadoc of
     `Line.replace`. Name it also in the contract of `ElementSubstitution.make`: the change report has
     an entry when the replacement removes the glissando into the replaced element.

8. **An ending moves off a deleted single barline.** `Ending.outcomeFor` moves the ending as the Domain
   rules state, judges the moved ending with `illFormedReason`, and removes it exactly when it is then
   not well formed. State that promise in its Javadoc. `SpanOutcome.Reshape` holds any span.
   `LineSpans.sweep` keeps the merge of neighbors for hairpins, and replaces a moved ending by a copy
   with new ends (`Span.copy`), recorded as a removal and an addition. A moved ending is not reported.
   The same rule serves a deletion by the user, by a paste and by the settlement. The deletion of a note
   that an ending starts on, or of another kind of bar that it ends on, removes the ending. When
   `ElementSubstitution` replaces the host of a grace note by a rest, the ending is judged on the line
   with the rest in place.

---

## ✅ Phase 3: Settlement And Load

**Status:** Complete  <br>
**BlockedBy:** 1, 2  <br>
**Files:** src/main/java/songscribe/dom/LineStarts.java, src/main/java/songscribe/dom/LineStartToggle.java, src/main/java/songscribe/dom/SettledSong.java, src/main/java/songscribe/dom/DeliveredEdit.java, src/main/java/songscribe/message/notification/SongWasEditedNotification.java, src/main/java/songscribe/dom/EditableRun.java, src/main/java/songscribe/dom/Line.java, src/main/java/songscribe/dom/ProjectedLine.java, src/main/java/songscribe/dom/ProjectedSong.java, src/main/java/songscribe/dom/ProjectedEdit.java, src/main/java/songscribe/dom/FragmentPaste.java, src/main/java/songscribe/dom/ElementSubstitution.java, src/main/java/songscribe/dom/EditSession.java, src/main/java/songscribe/dom/PendingMarks.java, src/main/java/songscribe/dom/SongLoad.java, src/main/java/songscribe/dom/SplitWords.java, src/main/java/songscribe/io/LineIO.java, src/main/java/songscribe/io/musicxml/SpanPairing.java, src/main/java/songscribe/layout/LyricFitCalculator.java, src/main/java/songscribe/layout/InsertionPlacement.java, src/main/java/songscribe/dom/ProvisionalInsertion.java, src/main/java/songscribe/ui/MusicEditOperations.java, src/main/java/songscribe/ui/action/SelectionActionApplier.java, src/main/java/songscribe/ui/component/ScoreViewController.java, src/main/java/songscribe/ui/component/score/PreviewElementInserter.java  <br>
**Recommended model/effort:** Opus, high effort — one settlement of the whole song, run on the song and on every projection

Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Read
`.claude/rules/contracts.md`, `guides/subsystems/undo.md`, `guides/subsystems/load.md`,
`guides/subsystems/change-report.md`, `guides/subsystems/horizontal-spacing.md` and
`guides/subsystems/accidentals.md` first. Do not compile.

Phase 1 added `LinePlace`, `StaffElementRun.startsLineAt(int)`, `StaffElementRun.lyricStartOf`,
`LyricRun.writeLinePlace` and `LyricRun.holdsWordStart(int)`. Phase 2 added `isBehindBar`,
`owesLineStartBarline`, `isUnannotatedSingleBarlineAt` and `breaksSpanWithBarlineAt` to
`StaffElementRun`.

### Tasks

1. **The type.** Create `src/main/java/songscribe/dom/LineStarts.java`, a public final class that owns
   the rules of line starts across the song. `toggleAt` and `Toggle` are public, because
   `songscribe.ui` calls them. The Domain rules section of this plan states them; write
   them into its class Javadoc, with the terms musical start and lyric start, as invariants that hold
   when a load settles and when an edit's bracket closes. State there why it judges the whole song and
   not one line: the opening of the song and the start of a word can depend on another line.

   `static boolean canStart(LyricRun<?> run, int index)`: the lyric start of a line at `index` begins a
   word (`holdsWordStart`), the element is first on its line, or stands behind a bar, or a barline there
   breaks nothing (`breaksSpanWithBarlineAt`), and for a rest only rests and at most one breath mark
   stand between it and its lyric start.

2. **The state before the edit.** Add the nested type `LineStarts.Before`, with
   `static Before of(Song song)` and the constant `Before.NONE`, which means a load. By identity, it
   holds for each line start its musical start, its lyric start, whether the lyric start held a
   syllable, and the element directly before the musical start.

3. **The settlement.**
   `static <R extends LyricRun<R> & EditableRun> Settled settle(List<R> runs, Before before)`.
   Add to `EditableRun` an `insertRun(int index, List<? extends StaffElement> run)`, which `Line` and
   `ProjectedLine` already have. The steps, in this order:
   1. *Move.* Move each line start of `before` as the two tables of the Domain rules state. It moves
      onto an entry only when the lyric start of that entry holds no lyric or begins a word
      (`holdsWordStart`), and the entry stands first, stands behind the bar, or has no
      `breaksSpanWithBarlineAt`, so it never moves into a pasted tuplet or beam. When no entry
      qualifies, it stays, and step 5 adds its barline.
   2. *Stop.* A later line start is lost when its lyric start became a rest, holds a lyric and
      `holdsWordStart` is false, or held a syllable in `before` and holds none in any script now. A
      rest that no longer can be a musical start stops too.
   3. *Opening.* The first note, grace note or rest of the song is a musical start, whatever it holds.
      The one that was first keeps its line start when it stays on a later place that is first on its
      line or behind a bar.
   4. *Remove.* Delete, with `deleteRange`, each barline that stood directly before a musical start of
      `before` whose line start is lost or stopped, when `isUnannotatedSingleBarlineAt` is true of it
      and the element now behind it does not start a line.
   5. *Add.* From the last index of each run to the first, insert
      `ElementType.SINGLE_BARLINE.newInstance()` where `owesLineStartBarline` is true.

   With `Before.NONE`, steps 1 and 4 do nothing, so a load only stops, starts and adds. The result
   `Settled` holds a `ChainEdit` for each barline that steps 4 and 5 deleted or inserted, and whether
   the edit lost a line start, as the Domain rules define it. No step reports to the change report: the
   message of Phase 6 tells a lost line start. The settlement writes a line start when the first note of
   a song is entered, and the Undo menu still names the entry of the note.

4. **On the song.** In `EditSession`, take `Before.of(song)` when the outermost bracket opens
   (`OpenEdit`), under the same condition that runs the settlement. In `endModification`, call
   `LineStarts.settle(song.getLines(), edit.before)` after `rules.apply` and before
   `MetronomeMarks.settle`, so it sees what the rules deleted, and nothing deletes an element after
   the metronome marks are settled. It writes into the open bracket, so one undo reverses it. Say in
   the Javadoc of `endModification` why it stands there.

5. **On a projection.** A fit check must measure the barline that the settlement adds or removes, so
   each projection of an edit holds the settled song. The entry or the paste of a rest before a line
   start then measures the barline that it causes.

   A settlement runs exactly one time, because a second one compares a settled song with
   `Before.of(song)` and loses what the first one recorded. `ProjectedEdit.movingLineKeyTo` and
   `ProjectedEdit.withoutRestatedKeyChanges` change an edit after a factory built it, so the type must
   separate the two states:
   - Add the public nested class `ProjectedEdit.Draft`: an edit that is not settled. Every factory of
     `ProjectedEdit` (`inserting`, `pairing`, `substituted`, `substituting`, `replacing`) answers a
     `Draft`. `movingLineKeyTo`, `withoutRestatedKeyChanges` and their helper `adjusted` move to it, and
     each still answers a new `Draft` over a copy. A `Draft` gives no access to its projected song.
   - `ProjectedEdit settled()` of `Draft` is the only way to a `ProjectedEdit`, whose constructor stays
     private. It settles a copy of the projected song with `Before.of(song)`, because the song is not
     changed yet, so the `Draft` stays unsettled and a second call gives the same answer.
   - End every use of a factory with `settled()`: `FragmentPaste.projectedEdit` after its adjustments,
     both uses in the constructor of `ElementSubstitution`,
     `ProvisionalInsertion.soundsPitchOfHostToInsert` and `projectedPairing`, `InsertionPlacement.of`,
     `MusicEditOperations.applySlides`, `SelectionActionApplier.apply`, `PreviewElementInserter`, and
     `ScoreViewController.deleteSelectedRange`. A missing call does not compile.
   - `ProjectedSong.afterLyricEdit` settles its new song after the commit of the edit.
   - `ProjectedSong.settled()` answers a `SettledSong`, which keeps the `Settled` result, alone offers
     `walk()` and `settledPlaceOf()`, and has no `settled()`. `ProjectedEdit` holds a `SettledSong`.
     `EditFitGate` accepts the preview of a key edit, which is not settled, and that of a settled edit.

   A barline ends the accidentals in force, so `ProjectedEdit.walk()` also decides the notes that those
   barlines reach, each note one time. `ProjectedEdit.settledIndex()`, a place in the settled preview,
   and the edited range of the walk are in the coordinates of the settled projection, while
   `landingIndex()` is a place on the real line. `LyricFitCalculator.judge` measures with the restamps of
   those barlines in place, through `ProvisionalStamps`, as `EditFitGate.judge` does.

   The element directly behind an inserted one can now be a barline that is in no layout. In
   `InsertionPlacement.measure`, take the shift from the next column whose element is on the line, and
   add the natural lengths of the springs up to it, so the elements behind the preview of a rest move as
   far as the committed layout moves them.

   Correct the contracts that say what a projection is: `FragmentPaste.projectedEdit` ("before the
   edit closes") and `ElementSubstitution.make` ("the line is as `projectedEdit` states"). Both now
   state the line as it is when the edit closes, for its line starts and their barlines.

6. **What an edit takes away.** The fact that the edit lost a line start leaves with the finished
   edit: `DeliveredEdit`, and from there `SongWasEditedNotification`. An undo, a redo and a load never
   carry it.

7. **The toggle.** Add to `LineStarts`
   `static Toggle toggleAt(Line line, int index)`, with the nested enum `Toggle`, which answers for
   each element what the toggle rule of the Domain rules states: the line starts, stops, moves there,
   or is refused. A neighbor stretch holds its first element and not its last, and crosses line breaks
   and repeats. Walk with `LyricPosition.step` and `AtRepeat.CROSS`. Give it a full contract, which
   speaks of a request to change the line start and names no key.

   Create `LineStartToggle` in `dom`, in the form of `ElementSubstitution`. It answers what the toggle
   does, gives the settled preview of the real change (the element marked, a start that moves cleared),
   and makes the change. `LineStarts` keeps the rule.

8. **The load.** Add to `PendingMarks` a component `LineStartMarks lineStartMarks`, a nested enum with
   `STATED` and `NOT_STATED`. `PendingMarks.NONE` and `LineIO.LineReader.pendingMarks` pass
   `NOT_STATED`: a legacy file never states a line start. Change `SpanPairing.pendingMarks()` to take
   the value as its parameter; Phase 4 passes it.

   Add to `LineStarts` `static void markDefaults(Song song)`, which gives the default of the Domain
   rules: on each line, a line starts at the first note for which `canStart` is true, or at the first of
   the rests that open the line in front of it. A load also drops a stated line start where a barline
   would break a span or a glissando, and one on a rest that cannot hold one. The record `SongLoad.PlacedLoad` holds only the song, so add to it
   the component `PendingMarks.LineStartMarks lineStartMarks`, which `SongLoad.StampedLoad.place()`
   passes from `marks.lineStartMarks()`. In `SongLoad.PlacedLoad.repair()`, directly after
   `SongStartRule.removeLeadingBars(song)`, call `markDefaults` for `NOT_STATED`, and then, always,
   `LineStarts.settle(song.getLines(), Before.NONE)`. Add the reason to the ordered list in the
   Javadoc of `repair()`: it reads the syllables that the lyric stage leaves, follows every stage that
   removes an element, and precedes the stages that judge what stands behind a bar. Add an
   `@invariant` clause to `SongLoad.run`.

---

## ✅ Phase 4: MusicXML

**Status:** Complete  <br>
**BlockedBy:** 1, 3  <br>
**Files:** src/main/java/songscribe/io/musicxml/SupportedFeature.java, src/main/java/songscribe/io/musicxml/MusicXmlTags.java, src/main/java/songscribe/io/musicxml/LyricBuilder.java, src/main/java/songscribe/io/musicxml/MeasureBuilder.java, src/main/java/songscribe/io/musicxml/NoteBuilder.java, src/main/java/songscribe/io/musicxml/NoteMapper.java, src/main/java/songscribe/io/musicxml/MeasureMapper.java  <br>
**Recommended model/effort:** Sonnet, medium effort — one notation read and written, and one standard element derived from it

Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Read
`guides/subsystems/musicxml.md` first. Do not compile.

Phase 1 added `LinePlace` and `ElementWrite.SetLinePlace` for a `DottableElement`. Phase 3 gave
`PendingMarks` a `LineStartMarks` component (`STATED`, `NOT_STATED`), and made
`SpanPairing.pendingMarks` take that value as its parameter.

`<end-line/>` says that a line of text ends on a lyric. It cannot name a musical start that has no
syllable, so the document also states each line start on the `<note>` of its note or rest.

### Tasks

1. **The feature.** Add `END_LINE(MusicXmlTags.END_LINE, null)` to `SupportedFeature`, with the
   name `end-line` as a new constant of `MusicXmlTags`. Its Javadoc: a document that declares this
   states every line start of its lyrics. `HeaderBuilder.buildEncoding` writes every constant, and
   `SupportedFeature.declaredIn` reads them, so neither `HeaderBuilder` nor `HeaderMapper` changes.

2. **The statement on the note.** In `NoteBuilder.buildNotations`, a line-starting note, grace note or
   rest adds an `<other-notation type="single" print-object="no">` with the text `lyric-line-start` through
   `addNotation`, with a rank of its own in `notationOrder`. In `NoteMapper`, read it as
   `ElementWrite.SetLinePlace(LINE_START)`, and refuse an `<other-notation>` with another text as a
   damaged document. `NoteMapper` reads it on a rest as on a note. The text is one constant that both
   use, in `MusicXmlTags`.

3. **The standard element.** `LyricBuilder` is a static class that `MeasureBuilder` hands a
   `SyllabicSequence` for the whole song. Make it an instance that serves one song and owns that
   `SyllabicSequence` together with the `<lyric>` it wrote last in each `Script`. `MeasureBuilder`
   holds it in place of its `syllabics` field. When it is given a musical start, note or rest, with or
   without lyrics, it first sets `setEndLine(new Empty())` on the last `<lyric>` of each script that
   has one. It records each `<lyric>` that it adds to a note as the last of its script; a carrier that
   writes no `<lyric>` (`SyllabicMapping.forCarrierKind` answers `null`) is not recorded. `setEndLine`
   is a typed property of the generated `Lyric`, so JAXB places the element after `<text>` and
   `<extend>`.

   The class Javadoc of `LyricBuilder` says that the last lyric that each script wrote before a line
   start holds `<end-line/>`, also when it is the end of a melisma. It says nothing about the reader:
   the MusicXML guide states that rule (Phase 9).

4. **Old documents.** `MeasureMapper.map` passes `LineStartMarks.STATED` to `SpanPairing.pendingMarks`
   when its `features` hold `END_LINE`, and `NOT_STATED` otherwise, so `SongLoad` applies the default
   only to a document that predates the feature.

---

## ✅ Phase 5: Layout And Rendering

**Status:** Complete  <br>
**BlockedBy:** 1  <br>
**Files:** src/main/java/songscribe/layout/LineStartMarkLayout.java, src/main/java/songscribe/layout/LyricLayoutBuilder.java, src/main/java/songscribe/layout/LayoutResult.java, src/main/java/songscribe/ui/renderer/LyricTextRenderer.java, src/main/java/songscribe/ui/renderer/ScoreColors.java, src/main/java/songscribe/ui/component/LyricEditor.java, src/main/resources/songscribe/FlatLaf.properties, src/main/java/songscribe/dom/StaffElementRun.java, src/main/java/songscribe/layout/LyricLineBarIcon.java, src/main/java/songscribe/ui/renderer/LyricLineBarIconRenderer.java, src/main/java/songscribe/ui/component/score/LineRenderer.java  <br>
**Recommended model/effort:** Sonnet, medium effort — one measured mark from layout to renderer and editor

Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Read
`guides/subsystems/line-layout.md`, `guides/conventions/spatial-units.md`,
`guides/conventions/flatlaf-props.md` and `guides/conventions/comments.md` first. Do not compile.

Phase 1 added `StaffElementRun.startsLineAt(int index)`. A musical start is a note, a grace note or a
rest, whatever script is shown, and a note that starts a line can hold no syllable in the script shown.

### Tasks

1. **Layout measures the mark.** Create
   `src/main/java/songscribe/layout/LineStartMarkLayout.java`, a record of the mark of one
   musical start: its center X, its top Y and its bottom Y, in staff spaces, each Y from the
   top of the painted line. It holds public constants: the thickness, 0.375 staff spaces, the distance
   from the left edge of what stands there to the center of the mark (`CENTER_LEFT_OF_CONTENT_SS`),
   which is half the thickness plus a gap of 0.125 staff spaces, and how far the mark of a note reaches
   left of the lyric. The left padding of the lyric editor is defined from the last one (task 4).

   - `LyricLayoutBuilder` records only the center X, for each column whose element starts a line, in a
     new map of `LyricLayoutBuilder.Result` by element. For a note, the left edge is that of the
     syllable; with no syllable, that of the "?" placeholder; with neither, as on a note that a tie
     reaches, that of the notehead. For a rest, the center of the mark is the center of the glyph of the
     rest. The syllable behind a starting rest has no mark. The builder has no vertical measurement.
   - The mark asks for no room of its own. Every rest does, also one that starts no line: `LyricPlace`
     keeps the text of a lyric, a syllable or a "?", at least `LyricWidths.wordGapSs` away from the note
     column of a rest directly beside it, on both sides and with the dots of the rest. A syllable that
     continues its word keeps the larger of that gap and its own gap. Two elements with no text ask for
     nothing, and a rest asks for no room at the staff header or at the end of the staff. A nudge by hand
     is not limited.
   - `LyricPlace` also says where the hyphen of an unfinished word ends: at the note that waits for the
     next syllable, or, when a rest in front of that note starts a line, `LyricWidths.wordGapSs` left of
     the rest, but never less than the width of one hyphen behind the syllable. `LyricConnectorRenderer`
     takes the end from there too while the lyric editor is open on that note. A hyphen and a melisma
     line pass under every other rest.
   - The top and the bottom are the same for every mark of a line. `LayoutResult` takes them from
     `lyricAreaBaseYSs()` and from that Y plus `lyricRowGeometry().lyricBoxHeightSs()`: the ink row
     of the lyric, not the whole band.
   - Add `@Nullable LineStartMarkLayout getLineStartMark(StaffElement element)` to `LayoutResult`,
     beside `getLyricBox`. It joins the two. Its Javadoc promises: the mark is as tall as the ink row of
     the lyrics; for a note, its center is `CENTER_LEFT_OF_CONTENT_SS` left of the syllable, else of
     the "?" of a missing syllable, else of the notehead; for a rest, its center is the center of the
     rest; it asks for no room of its own; it is `null` for an element that is no musical start.

   `LyricBoxLayout` does not change. The line place is not part of the measured size of an element:
   `ElementColumnBuilder` passes it to the constructor of `ElementColumn` as an argument of its own.

2. **The color.** Add to `src/main/resources/songscribe/FlatLaf.properties`, with the other
   colors of the score page:

   ```properties
   SongScribe.lyric.line.start.color = #ffae00
   ```

   It has no `[dark]` override, because the score page is light in dark mode too. Add
   `ScoreColors.getLineStartMarkColor()` beside `getLintColor()`, which reads the constant
   `LYRIC_LINE_START_COLOR`.

3. **The renderer draws it.** In `LyricTextRenderer.render`, draw the mark of
   `layoutResult.getLineStartMark(element)` with `RoundStrokes.drawRoundedLine` in staff-space
   coordinates, before the block that strips the staff-space transform for the text, also for an
   element with no box. Keep the early return for the element whose lyric is being edited. The
   renderer measures nothing.

4. **The open editor draws it on its own element.** `LyricEditor` is opaque, and its left padding
   (`EDITOR_HORIZONTAL_PADDING_SS`, 0.5 staff spaces, defined from the reach of the mark of a note)
   covers the place of the mark. Paint the mark in that padding while the edited element is a musical
   start. The mark of a rest never stands in the editor, and stays visible while the editor of the
   syllable behind it is open. Paint it centered left of the origin of the field's own
   text by the distance constant of `LineStartMarkLayout`, with its thickness constant, converted
   through the view scale, over the height of the text, in `ScoreColors.getLineStartMarkColor()`.
   Measure from the field's own text and not from the layout, because typed text can be wider than the
   committed text.

5. **The triangles at the bar.** The barline or repeat of a line start shows two glyphs of
   `MusescoreIconFont` in `ScoreColors.getLineStartMarkColor()`: U+EF12, which points down, above the
   staff, and U+EF10, which points up, below it.
   - Add to `StaffElementRun` `default boolean isBarOfLineStartAt(int index)`: the element is the bar
     that a musical start stands behind, also when a key change stands between the two.
   - Add to `LayoutResult` `@Nullable Double lyricLineBarIconCenterXSs(int index)`, the X that both
     glyphs are centered on: the leading edge of `REPEAT_LEFT`, the trailing edge of `REPEAT_RIGHT`, and
     the center of `REPEAT_LEFT_RIGHT` and of every barline. It answers `null` for an element that is
     not the bar of a line start.
   - Create `src/main/java/songscribe/layout/LyricLineBarIcon.java`, which measures the two glyphs: a
     font size of 3 staff spaces, and a gap of 0.15 staff spaces between the ink and the staff. An icon
     reserves no room and moves no other mark. At this size, the upper one ends below the bracket of an
     ending. The lower one can enter the top of the lyric row on a line whose lowest note reaches only a
     little below the staff. State both in the Javadoc of the size.
   - Create `src/main/java/songscribe/ui/renderer/LyricLineBarIconRenderer.java`, which draws them and
     measures nothing. `LineRenderer.renderAttachmentsOf` calls it for each element.

---

## ✅ Phase 6: Commands And Alerts

**Status:** Complete  <br>
**BlockedBy:** 1, 2, 3, 5  <br>
**Files:** src/main/java/songscribe/ui/action/LineStartAction.java, src/main/java/songscribe/ui/action/Actions.java, src/main/java/songscribe/ui/action/SelectionActionApplier.java, src/main/java/songscribe/ui/menu/NotationMenu.java, src/main/java/songscribe/ui/component/DeferredAlerts.java, src/main/java/songscribe/ui/component/ScoreView.java, src/main/java/songscribe/ui/component/ScoreViewRefresh.java, src/main/java/songscribe/ui/MusicEditOperations.java, src/main/java/songscribe/ui/component/LyricEditor.java, src/main/java/songscribe/ui/component/LineStartPrompt.java, src/main/java/songscribe/ui/component/ScoreViewController.java, src/main/java/songscribe/ui/component/score/PreviewElementInserter.java, src/main/resources/songscribe/strings.properties  <br>
**Recommended model/effort:** Opus, high effort — two entry paths to one edit, a fit gate, and alerts that must not re-enter the lyric editor

Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Read
`guides/subsystems/lyrics.md`, `guides/subsystems/undo.md`, `guides/subsystems/clipboard.md`,
`guides/subsystems/horizontal-spacing.md`, `guides/conventions/strings.md` and
`guides/conventions/option-dialogs.md` first. Do not compile.

Phase 1 added `ElementWrite.SetLinePlace` and `StaffElementRun.startsLineAt(int)`. Phase 2 added
`StaffElementRun.isBehindBar(int)` and `StaffElementRun.leavesLineStartWithoutBar(EffectiveRange)`.
Phase 3 added `LineStarts.toggleAt(Line, int)` and `LineStartToggle`, makes every edit settle the line
starts and their barlines when its bracket closes, and gives `SongWasEditedNotification` the fact that
the edit lost a line start. The factories of `ProjectedEdit` now answer a `ProjectedEdit.Draft`, and its
`settled()` gives the `ProjectedEdit`. Phase 5 made `LyricEditor` paint the mark of its element.

### Tasks

1. Add to `src/main/resources/songscribe/strings.properties`, each in alphabetized position in its
   group:

   ```properties
   action.edit.op.toggle.line.start = Toggle Line Start
   action.toggle.line.start = Toggle Line Start
   action.toggle.line.start.tooltip = Start a line of the lyrics with the selected syllable, note or rest, or stop starting one
   alert.line.start = One or more lyrics that started a line were deleted. Be sure to mark the correct line start.
   alert.line.start.barline = The barline before a line start may not be deleted. Toggle the line start on the next note or rest instead.
   alert.title.line.start = Line Start
   ```

2. **One edit, two entries.** Add to `MusicEditOperations`
   `public static EditResult toggleLineStart(LyricPosition<Line> position, LyricMeasurement lyricMeasurement)`,
   which both entries call. `LyricEditor` is in `songscribe.ui.component` and `LineStartAction` in
   `songscribe.ui.action`:
   1. Ask `LineStartToggle`. Answer `REFUSED` when it refuses.
   2. For a start and a move of a line, not for a stop, judge the settled preview of the real change
      with `EditFitGate.judge`, and tell a refusal through `FitRefusals.fitsOrTellsUser` with a `null`
      parent and `FitRefusals.elementDoesNotFitAlert(ElementType.SINGLE_BARLINE.kind())`. Answer
      `REPORTED` when it does not fit.
   3. Open the bracket with the name `Strings.ACTION_EDIT_OP_TOGGLE_LINE_START`, make the change, and
      answer `MODIFIED`. The settlement adds or removes the barline when the bracket closes.

   The method does not beep. Each entry beeps with `UIUtils.beep()` on `REFUSED` and on nothing
   else.

3. **One owner of the alerts of the lyric editor.** A modal alert takes the focus from the editor,
   `editingFocusLost` then calls `finish()`, and a press on the alert's button reaches
   `outsideClickListener`. Rename `LyricEditor.showingLyricFitAlert` to `showingAlert`, and show
   every alert of the open editor through one private method that sets it for the time of the
   alert through `runWithAlerts`. While it is set, `editingFocusLost` and `outsideClickListener` do
   nothing. An alert that waits for the press of the mouse goes to `DeferredAlerts` (task 6), so
   `endOnPress` opens no alert before the release.

4. **The editor entry.** In `LyricEditor.attachListeners`, add an arm to the `keyTyped` switch
   beside `HYPHEN_KEY` and `UNDERSCORE_KEY`, for the key constant of `LineStartAction`. It consumes
   the event and calls `MusicEditOperations.toggleLineStart` for the editor's position, inside the
   method of task 3 that sets `showingAlert`. The editor stays open and its text is untouched. A
   syllable that is typed and not committed yet does not count, so the start of a line is refused
   there.

   After `MODIFIED`, call `recomputeBounds()` and repaint, because the barline that came or went
   moved the note. Correct the class Javadoc of `LyricEditor`: it says that a command that changes
   the song must be disabled or must end the edit; this key is the one change made with the editor
   open.

5. **The command entry.** Create `src/main/java/songscribe/ui/action/LineStartAction.java`, a
   `UIAction` modeled on `EditLyricAction`, with its accelerator from one public key constant for `'/'`.
   Its class Javadoc promises: the command acts on one selected note, rest or lyric, and is off for
   every other selection; for the host of a grace note, it acts on the grace note; it beeps one time
   when no line can start or stop there, and does not beep when an alert has explained the refusal. Its
   rules are `AvailabilityRules.DEFAULT` with `onSelectedLine(LineRule.DISABLES)` and the three flags
   of `EditLyricAction`, which disable it while a text is edited, so the editor owns `/` then. Do not
   require `SelectionRequirement.SINGLE`: a selected lyric is a `Selection.Target`, for which the
   range size is 0. The action acts on the element of a selected `HitTarget.Lyric`, and otherwise on
   the one selected note or rest, which for the host of a grace note is the grace note.
   `enableFromOwnRule` is true when there is such an element, so the command is off for a barline,
   several elements and a whole line. The action calls `MusicEditOperations.toggleLineStart`
   for that element. Register it in `Actions`
   as `EditLyricAction` is registered, and add it to `NotationMenu` directly after
   `actions.editLyricAction`. Add no toolbar button, and no raw key binding to `ScoreInputHandler`.

6. **The message.** Create `src/main/java/songscribe/ui/component/LineStartPrompt.java` beside
   `SplitWordPrompt`, public, which shows `OptionDialogs.showWarningMessage` with
   `Strings.ALERT_TITLE_LINE_START` and `Strings.ALERT_LINE_START`. It is a message, not a question:
   nothing is cancelled. It has one caller: `ScoreViewRefresh` listens for
   `SongWasEditedNotification` and shows the message, after the edit, when the edit lost a line start.
   No gesture predicts the loss.

   Create `DeferredAlerts`, held by `ScoreView`, as the one owner of alerts that wait, because a modal
   alert must not open inside the delivery of the notification, during the press of the mouse, or over
   an editor that would take the loss of the focus for its end:
   - it shows an alert after the current event;
   - while a press that ended a lyric edit is held, it waits for the release;
   - it shows waiting alerts one after another, never one on top of the other;
   - when a lyric editor is open, the alert shows through the guard of that editor (`runWithAlerts`),
     so the editor stays open.

   A grace note that the song itself removes, because it reaches the pitch of its host, is told by its
   entry in the Messages panel.

7. **The refusal.** Add `static boolean refuseBarlineDeletion(Line line, EffectiveRange range)` to
   `LineStartPrompt`: when `line.leavesLineStartWithoutBar(range)`, it shows
   `Strings.ALERT_LINE_START_BARLINE` with `Strings.ALERT_TITLE_LINE_START` as a warning message and
   answers true. Two gestures delete a range that the user selected. Each asks it first, directly
   after it computes the effective range, and returns when it answers true, so nothing changes and
   no other question is asked:
   - `ScoreViewController.deleteSelectedRange`, with `bounds`;
   - `ScoreViewController.paste`, with `effective`.

---

## ✅ Phase 7: Unit Tests And Gate

**Status:** Complete  <br>
**BlockedBy:** 1, 2, 3, 4, 5, 6  <br>
**Files:** src/test/java/songscribe/dom/PendingMarksFactory.java, src/test/java/songscribe/dom/SongFactory.java, src/test/java/songscribe/dom/SongLoadTest.java, src/test/java/songscribe/dom/TupletContentLoadPassTest.java, src/test/java/songscribe/dom/LineStartsTest.java, src/test/java/songscribe/dom/StaffElementRunTest.java, src/test/java/songscribe/dom/ElementSubstitutionTest.java, src/test/java/songscribe/dom/LineTest.java, src/test/java/songscribe/dom/ProjectedEditTest.java, src/test/java/songscribe/dom/FragmentTest.java, src/test/java/songscribe/io/musicxml/MusicXmlLyricChainTest.java, src/test/java/songscribe/io/musicxml/MusicXmlSchemaTest.java, src/test/java/songscribe/layout/LayoutResultTest.java, src/test/java/songscribe/layout/LyricFitCalculatorTest.java, src/test/java/songscribe/layout/InsertionPlacementTest.java, src/test/java/songscribe/layout/EditFitGateTest.java, src/test/java/songscribe/layout/MeasuredLineTest.java, src/test/java/songscribe/ui/MusicEditOperationsTest.java, src/test/java/songscribe/ui/action/LineStartActionTest.java, src/test/java/songscribe/ui/component/RecordedBeep.java, src/test/java/songscribe/io/LegacyLineStartsTest.java, src/test/java/songscribe/dom/LineStartNotation.java, src/test/java/songscribe/dom/EndingTest.java, src/test/java/songscribe/ui/component/ReportPanelStatusTest.java  <br>
**Recommended model/effort:** Opus, high effort — the first compile of six phases, and tests derived from the contracts those phases wrote

Read `.claude/rules/ide.md`, `guides/conventions/testing-common.md` and
`guides/conventions/testing-unit.md` first.

### Tasks

1. **The test songs state their line starts.** `PendingMarks.NONE` is `NOT_STATED`, so a test song
   that loads with it would get a line start on each line. Add to `PendingMarksFactory` a `none()`
   with `LineStartMarks.STATED`, and make its other methods pass `STATED`. Use it in `SongFactory`
   (`loadSong`, `loadCompactSong`, `loadSongWithRecordedChanges`) and in `SongLoadTest.loadSlowSong`,
   and pass `STATED` in every other `PendingMarks` that a test builds. Only a test of the default
   passes `NOT_STATED`.

   The first note or rest of every song starts a line, also with no syllable, and gets no barline. A
   test that states its expected line states that start.

2. Run `./scripts/compile.sh --test` and correct every error in both trees. A test that takes a
   `ProjectedEdit` from a factory ends the call with `settled()`. Run
   `ide_optimize_imports` on every Java file that differs from `HEAD`.

3. New `LineStartsTest`, a table for each contract of `LineStarts`, with `*` for a musical start on a
   note or a rest in the notation of `LineStartNotation`:
   - `toggleAt`: one row for each case of the toggle rule: starts on a word start and on a rest; stops,
     also a line start with no syllable (`*N=a N=b | ^*N N=c`); moves from a rest to its syllable;
     refused on the opening (`^*N | *N=a N=b`), on "a" in `*N N=a N=b`, on a carrier, on a later
     syllable of a word, on an element that is a word start in one script and inside a word in the
     other, inside a beam, inside a tuplet and behind a glissando; refused by a neighbor before and
     after, across a line break, across a repeat, and by a neighbor that only one script has.
   - One row for each result of the two tables of the Domain rules: `| *N=c` with a rest entered gives
     `| *R N=c`; a pasted triplet that begins with a rest gives `| *R N N N=c` and keeps its bracket; a
     triplet of a rest, "hel-" and "lo-", then a note with "ing", pasted into `| *N=c`, begins the line
     at the rest, and no line start is lost; an entry before the bar moves nothing.
   - A lost line start takes its unannotated single barline. It stays when its lyric is erased in one
     script only, and when the note becomes another kind of note. It goes when one script joins the note
     to the word or the melisma before it, although the other script still begins a word there. The bars
     that stay are each of `StaffElementFactory.barTypes()` without the single and the final barline,
     the barline of a key change and an annotated barline, each with a row of its own for the last two.
   - A line start that is set gets a barline, but not behind a repeat, behind the key change of a bar, or
     first on its line.
   - The opening: the first note or rest of a song starts a line with no barline, also with no lyrics;
     with "a" written on the second note, `N N` gives `*N N=a`; in `*N | N=a` the barline can be
     deleted.
   - The default: `R N=a` loads as `*R N=a`, `R N N=a` gives `*R N N=a`, a word that began on the line
     before and a beam are passed; it marks neighbors. One row each for a stated line start that the
     load drops: inside a beam, inside a tuplet and behind a glissando.
     `LegacyLineStartsTest` — each staff line of a short legacy song starts one line of the lyrics at
     its first word, and one that opens with a rest begins at that rest.
   - An ending that starts on, and one that ends on, the barline of a line start, for a line start that
     is stopped, an erased lyric, a deleted note, and a note that becomes a rest.
   - The recorded loss: none when the line start stays, moves to a new element, moves because its rest
     is deleted, is stopped with the toggle, or is lost at the opening; one when it is deleted, its
     lyric is erased, or the syllable behind a starting rest is deleted. An undo and a redo carry no
     loss. `ReportPanelStatusTest` builds the notification with its new argument.
   - One undo restores the line after a toggle that added a barline.

4. `StaffElementRunTest` — two tests over one table of `effectiveRange` and
   `leavesLineStartWithoutBar`, one for how far a deletion widens and one for whether it leaves a line
   start with no bar: the note takes its single barline and not one of the bars that stay; an annotated
   barline stays; the host of a line-starting grace note takes it too; the deletion of a starting rest
   leaves the bar, and the deletion of the rest and the syllable takes it; a key change before a line
   start leaves its bar; a range from the start of the line up to the bar is allowed, and one that
   begins later is not. `EndingTest` — the deletion of the barline at the start and at the end of an
   ending moves it, with one undo that restores it on its barline; it goes when the deletion also takes
   the only note of the bracket, and when the barline at the start stands directly behind a repeat.
   `ElementSubstitutionTest` — the host of a line-starting
   grace note behind a barline, last on its line, replaced by a rest: the projected edit names the
   barline, the grace note and the host as removed.

   `LineTest` — a glissando that loses its second note to an insertion, to a replacement and to
   `deleteRange` gives one `GLISSANDOS_REMOVED` entry with `GLISSANDO_NO_SECOND_NOTE`, and none when a
   pitched note takes the place. Where another test of `dom` expects a report with no such entry for one
   of these edits, add the entry.

5. `ProjectedEditTest` — the preview holds the line starts, the barlines, the spans and the
   accidentals that the edit leaves. Name the test for that promise, and each row for what it shows:
   - a line start that moves from a rest to its syllable, where an accidental in the same measure is in
     force for the note: the barline that is added brings the accidental back;
   - an entry through `FragmentPaste.projectedEdit` and `FragmentPaste.land` (`FragmentPasteFactory`),
     which fails when the adjustments of a paste lose the result of the settlement;
   - each compared with the finished edit: a pasted triplet and a pasted ending that begin with a rest,
     in front of a line start; the second note of a beam replaced by another note that can be beamed;
     the third note of a triplet replaced by a note of another length.

   `LyricFitCalculatorTest` and `InsertionPlacementTest` — a barline that an edit adds is measured, with
   the accidental that a note behind it needs again, and the shift of a line start is that of the
   committed layout. No barline stands in front of the opening or behind a starting rest.

6. `FragmentTest` — a captured fragment holds no line start, also on a rest, and the source line keeps
   its own.

7. MusicXML:
   - `MusicXmlLyricChainTest` — a round trip keeps every line start, among them one on a note
     with no syllable that a barline separates from the next syllable, one on a grace note, one on a
     rest, and one on a note that has a syllable in one script only; the document has
     `<end-line/>` on the lyric before each line start in each script, also on a carrier; a document
     that does not declare `end-line` gets the default, and one that declares it keeps a line with no
     line start as it is. A file with an unknown text in the line-start statement is refused
     (`testAFileWithAnUnknownTextInTheLineStartStatementIsRefused`).
   - `MusicXmlSchemaTest` — a line-starting note with a lyric before it, a line-starting rest, and
     `end-line` and `other-notation` in `OPTIONAL_CONSTRUCTS`, so the test fails when the document holds
     neither.

8. `LayoutResultTest` — the mark stands left of the left edge of the syllable, and of the "?" when
   there is none, and its top and bottom are those of the ink row; the mark of a starting rest is
   centered under the rest, and the syllable behind it has none; another element has no mark. Only the
   bar of a line start has triangles, also in front of a key change and of a rest. For each kind of bar,
   each icon is centered where Phase 5 task 5 states, and one stands above the staff and one below, in
   any order.

9. `MusicEditOperationsTest` — `toggleLineStart` accepted, refused on a line that has no room, and a
   start and a move that are refused because the barline that they add does not fit.

   `LineStartActionTest` — a selected note, rest and lyric are toggled with no beep; one refused case
   for each kind of selection, with one beep and no change (`RecordedBeep`); a note on a line with no
   room for a barline (`LineLayouts.narrowestSongToFit`), with no beep and no change; the host of a
   grace note toggles the grace note; the command is off for nothing, a barline, two notes and a whole
   line. The reasons for a refusal belong to `LineStartsTest`.

10. Run `./scripts/test.sh unit`: the change of `SongFactory` reaches most of the unit suite. All must
    pass.

---

## ✅ Phase 8: End-To-End Tests

**Status:** Complete  <br>
**BlockedBy:** 7  <br>
**Files:** src/test/java/songscribe/e2e/LineStartPromptTest.java, src/test/java/songscribe/e2e/LyricEditorTest.java, src/test/java/songscribe/e2e/ScoreMarkSelectionTest.java, src/test/java/songscribe/e2e/SongFixture.java, src/test/java/songscribe/e2e/SplitWordPromptTest.java, src/test/resources/fixtures/lyric-line-start-at-rest.musicxml  <br>
**Recommended model/effort:** Opus, medium effort — tests of focus, alerts and drawing in the running app

Read `.claude/rules/ide.md`, `guides/conventions/testing-common.md` and
`guides/conventions/testing-e2e.md` first. Write and compile the tests with
`./scripts/compile.sh --test`. Do not run them: Phase 10 does.

### Tasks

1. New `LineStartPromptTest`, modeled on `SplitWordPromptTest` and `StartingMarkPromptTest`: Delete on
   the barline before a line start, and a paste over it, each show the alert and change nothing;
   Delete of a line-starting lyric, of a range and of a line each show the message one time, after the
   edit, so the song has changed while the alert is open.

2. `LyricEditorTest`:
   - `/` in the editor on a line-starting syllable that is not the first of the song stops the line
     start and removes the barline; the text stays, the editor stays open and stands over its note;
     `/` again brings the line start back, and the mark is drawn in the open editor in
     `ScoreColors.getLineStartMarkColor()` (`PixelCapture.containsColor`);
   - Enter in the editor on a line-starting syllable whose text is cleared erases the lyric and then
     shows one message;
   - a click on another note in the same state selects that note and then shows one message;
   - a "-" that joins the next syllable shows the message one time, and the editor that opened next
     stays open;
   - "/" on a syllable next to one that starts a line asks for one beep (`RecordedBeep`, opened and
     typed on the event thread), and the text and the song do not change. The two tests of a key that
     changes nothing at a repeat count one beep also;
   - on the fixture `lyric-line-start-at-rest.musicxml` (an opening line and a later line behind a
     single barline, each beginning with a rest), the editor on the syllable of the later line shows no
     mark; "/" moves the start to the syllable, and the editor shows the mark; "/" again stops the line,
     and the mark goes.

3. `ScoreMarkSelectionTest` — `/` with a lyric selected starts a line, and the mark is drawn in its
   color; Undo restores the line. `/` with a note selected, and with a lyric selected in note input,
   starts a line, and a second `/` stops it. On `lyric-line-start-at-rest.musicxml`, select the rest
   that starts the later line, press `/` twice, and check the notation and the mark under the rest.

4. `SongFixture` — the places and Javadocs of `MELISMA_ACROSS_LINE_BREAK`,
   `REPEAT_BETWEEN_NOTE_PAIRS` and `WORD_ACROSS_LINE_BREAK` state a load that adds no barline in front
   of the opening. In `SplitWordPromptTest`, the split word starts no line, so no message about a line
   start is dismissed.

---

## ✅ Phase 9: Guides

**Status:** Complete  <br>
**BlockedBy:** 7  <br>
**Files:** guides/subsystems/lyrics.md, guides/subsystems/lyric-layout.md, guides/concepts/lyrics.md, guides/subsystems/undo.md, guides/subsystems/musicxml.md, guides/subsystems/change-report.md, guides/subsystems/score-view.md, src/test/manual/songscribe/ui/component/LyricEditor.md  <br>
**Recommended model/effort:** Sonnet, medium effort — each guide has rules for what it may hold

Read `.claude/rules/ide.md` and follow it for all Java exploration. Read
`guides/conventions/guides.md` and `guides/conventions/testing-manual.md` first.

### Tasks

1. `guides/concepts/lyrics.md` — add the term **Line start**: where a line of the lyrics begins, for
   every script. It names the musical start, a note, grace note or rest, modeled by `LinePlace`, and the
   lyric start, the first note or grace note at or after it, modeled by `StaffElementRun`.

2. `guides/subsystems/lyric-layout.md` — a guide of its own for the lyric row on the page, split from
   `guides/subsystems/lyrics.md`, which links to it. It takes the layout and drawing types and their
   rules, and also lists `LineStartMarkLayout`, `LyricLineBarIcon` and `LyricLineBarIconRenderer`. Its
   rules include: the mark belongs to the musical start, because the rest and not the syllable is where
   the line begins.

   `guides/subsystems/lyrics.md` — add `LinePlace`, `LineStarts`, `LineStartToggle`, `LineStartPrompt`
   and `LineStartAction` to the membership, and these rules:
   - Read a line start from the run of the note or rest and never from a lyric, because it belongs to
     every script and can stand on an element that has no syllable.
   - Move, stop and start a line start for an edit, and add or remove its barline, only in
     `LineStarts.settle`, because it runs on the song and on every projection alike, and a write inside
     a chain walk cannot move the elements under the walk.

3. `guides/subsystems/undo.md` — in the rule that names `ModificationRule` and `MetronomeMarks` as the
   places for state that no single change can judge, name `LineStarts` for a line start and its
   barline.

4. There is no manual check file for the lyric editor: delete
   `src/test/manual/songscribe/ui/component/LyricEditor.md`. End-to-end tests of `LyricEditorTest`
   count its beeps (Phase 8).

5. `guides/subsystems/musicxml.md` — add one rule: a file states a line start twice, and the reader
   takes it only from the statement on the note or rest, and only in a file that declares the feature
   `end-line`.

6. `guides/subsystems/change-report.md` — the app tells about its own changes through the report,
   with one exception: a deleted line start shows an alert, because the user must mark a new one.

7. `guides/subsystems/score-view.md` — add `DeferredAlerts` to the membership, and one rule: an alert
   that a handler of a notification or a press of the mouse causes shows through it. It is not in the
   guide for the lyrics, because it also shows alerts that are not about lyrics.

---

## ✅ Phase 10: End-To-End Run

**Status:** Complete  <br>
**BlockedBy:** 8  <br>
**Files:** —  <br>
**Recommended model/effort:** Opus, medium effort — run the named tests and correct what fails

The main session runs this phase itself and gives it to no subagent, because
`.claude/rules/development.md` forbids an e2e run in a subagent. Follow its rules for e2e targets.

### Tasks

1. Run the new and changed methods of `LineStartPromptTest`, `LyricEditorTest`,
   `ScoreMarkSelectionTest` and `SplitWordPromptTest` with `./scripts/test.sh e2e`, by method name. All must pass.

2. Then run `PreviewTest.testABreathMarkClickedBetweenTwoNotesOfAGlissandoEntersItAndRemovesTheGlissando`:
   its click now also puts an entry into the Messages panel.
