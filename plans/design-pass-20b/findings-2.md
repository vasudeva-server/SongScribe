# Findings — Pass 20b, Step 2: Class design

Paths are relative to `src/main/java/songscribe/`. This document covers step 2 only: decision 1
offers structures that dissolve or create a type, so step 3 runs on the tree that this step leaves.

## Decisions

### 1. Which type holds the edits at the last insertion, and the slide edits

**Decision:** Structure A, in this form. `SlideOperations` dissolves into `MusicEditOperations`, which
holds every edit with both of its entries, and `SlideOperations.java` is deleted.
`MusicEditOperations` gets private statics `toggleGlissandoInRange(ElementRangeInLine, LyricMeasurement)`
and `toggleFallInRange(ElementRangeInLine, LyricMeasurement)`, both returning `EditResult`, with the
bodies of `SlideOperations.toggleGlissando(range, …)` and `toggleFall(range, …)`, as parallels of
`toggleTieInRange`. The instance `toggleGlissando` and `toggleFall` call them with
`requireSelectedRange()`. `toggleGlissandoWithPredecessor` and `toggleFallOnLastInsertion` become
statics of `MusicEditOperations`, beside `toggleBeamWithPredecessor` and `toggleTieWithPredecessor`,
and each is the index check (until step 3 settles confirmation 7), then the `…InRange` body with
`ElementRangeInLine.single(line, elementIndex)`; neither carries a copy of that body. `applySlides`
and `lineFullMessage` become private statics of `MusicEditOperations`. `ScoreViewController` and its
import, and the two Javadoc sentences of `ui/action/ToggleNotationAction.java`, name
`MusicEditOperations`. The class Javadoc of `MusicEditOperations` states both entries: an instance
edit acts on the selected range, a static one on a line and element index of the last insertion.

An edit has two entries. The selection entry takes its range from the `SelectionCoordinator`. The
last-insertion entry takes a line and an element index from `EditModeManager.Insertion`
(`ui/component/ScoreViewController.java:216-240`) and derives the range from them. Today the
entries are spread over two types by no rule:

- `ui/MusicEditOperations.java` is an instance bound to a selection (`:61-65`), and it also holds
  two statics that read no field: `toggleBeamWithPredecessor` (`:97`) and
  `toggleTieWithPredecessor` (`:184`).
- `ui/SlideOperations.java` is a static class. It holds the range edits of the slides
  (`toggleGlissando` `:44`, `toggleFall` `:76`), whose only caller is `MusicEditOperations`
  (`:209`, `:219`), and the last-insertion edits of the slides (`toggleGlissandoWithPredecessor`
  `:60`, `toggleFallOnLastInsertion` `:80`), whose only caller is `ScoreViewController`
  (`:267`, `:275`).
- `ScoreViewController` therefore calls `MusicEditOperations` for two last-insertion edits
  (`:246`, `:253`) and `SlideOperations` for the other two.

The two entries of one edit share its body: `toggleTieInRange` (`MusicEditOperations.java:152`) for
the tie, `applySlides` (`SlideOperations.java:97`) for the slides, and `RangeQueries.beamToggle` for
the beam (`MusicEditOperations.java:84`, `:111`).

**Structure A — dissolve `SlideOperations` into `MusicEditOperations`.**
`MusicEditOperations.toggleGlissando` and `toggleFall` take the bodies of
`SlideOperations.toggleGlissando(range, …)` and `toggleFall(range, …)`.
`toggleGlissandoWithPredecessor` and `toggleFallOnLastInsertion` become statics of
`MusicEditOperations`, beside `toggleBeamWithPredecessor` and `toggleTieWithPredecessor`.
`applySlides` and `lineFullMessage` become private statics of it. `SlideOperations.java` is
deleted. `ScoreViewController.java:267` and `:275` call `MusicEditOperations`, and the two Javadoc
sentences of `ui/action/ToggleNotationAction.java` that name `SlideOperations` (above
`createGlissandoAction` and `createFallAction`) name `MusicEditOperations`.

- Pro: each edit and both of its entries are in one type, so the shared bodies (`toggleTieInRange`,
  `applySlides`) are private.
- Pro: the four last-insertion edits are in one place, which `ScoreViewController` calls.
- No real downside. Every instance edit takes only its range from the instance
  (`requireSelectedRange()`, `:67-69`) and runs a body that is a function of that range, so the
  last-insertion statics are the same edits with the other range source.
- `SlideOperations.toggleGlissandoWithPredecessor` (`:67-73`) repeats the body of
  `toggleGlissando(range, …)` (`:47-53`) over `ElementRangeInLine.single(line, elementIndex)`, and
  `toggleFallOnLastInsertion` (`:87-89`) repeats that of `toggleFall` (`:77`). The move removes both
  copies.

**Structure B — split by entry.** `MusicEditOperations` holds the selection entry only. A new final
class `ui/LastInsertionOperations` holds the four statics `toggleBeamWithPredecessor`,
`toggleTieWithPredecessor`, `toggleGlissandoWithPredecessor` and `toggleFallOnLastInsertion`.
`SlideOperations` keeps only `toggleGlissando(range, …)`, `toggleFall(range, …)` and `applySlides`,
which both entries call.

- Pro: each type is one entry, and `MusicEditOperations` holds no static.
- Con: `toggleTieInRange` (`MusicEditOperations.java:152`) is called by both entries, so it stops
  being private: it becomes package-visible on `MusicEditOperations`, or it moves to a third type
  with `toggleBoundaryTie` and `toggleTieBetween`. It applies no eligibility rule and leads to
  `Line.addTie`, whose gating the record's *The silent return of `addTie`* must prove for every
  route.

**Structure C — keep both types, and move only the two statics.** `toggleBeamWithPredecessor` and
`toggleTieWithPredecessor` stay where they are, and `SlideOperations` stays as it is.

- Pro: `SlideOperations` is the one place that names an undo step by what the edit did
  (`:113`, `:123`) and that reports a full line (`:116-120`).
- Con: `ScoreViewController.java:246-275` goes on calling two types for the four last-insertion
  edits, and no rule states which type a fifth one goes into.
- Con: `SlideOperations.toggleGlissando(range, …)` and `toggleFall(range, …)` stay public for one
  caller, `MusicEditOperations.java:209` and `:219`, which adds nothing to them.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 1. A last-insertion edit answers `EditResult`, never a boolean

**Decision:** `toggleBeamWithPredecessor` and `toggleTieWithPredecessor` return `EditResult`, and
`ScoreViewController` passes them to `editLastInsertion` without `EditResult.of`. The beam switch
yields `MODIFIED` or `REFUSED` directly. The tie entry answers `REFUSED` for a null candidate, and
otherwise `EditResult.of(toggleTieInRange(range))`.

`SlideOperations.toggleGlissandoWithPredecessor` and `toggleFallOnLastInsertion` return
`EditResult`. `MusicEditOperations.toggleBeamWithPredecessor` (`:97`) and
`toggleTieWithPredecessor` (`:184`) return a boolean, which their one caller turns into an
`EditResult` with `EditResult.of` (`ui/component/ScoreViewController.java:245`, `:252`). So the
result of a last-insertion edit has two types, and the caller states the result of an edit that it
did not make.

Structure: `toggleBeamWithPredecessor` and `toggleTieWithPredecessor` return `EditResult`, in the
type that decision 1 puts them in. `ScoreViewController.toggleBeamWithPrevious` and
`toggleTieWithPrevious` pass them to `editLastInsertion` as the slide edits are passed (`:267`,
`:275`). `EditResult.of` stays, for the edit's own boolean (`toggleTieInRange`,
`MusicEditOperations.java:171`).

Evidence: `ide_find_references` on `songscribe.ui.EditResult`, outside `EditResult.java` and
`SlideOperations.java`, answers `ScoreViewController.java:216`, `:245` and `:252` and no other
code.

The other structure, in which the two stay boolean, is ruled out by this: with decision 1, four
sibling entries passed to one `Function<Insertion, EditResult>` (`ScoreViewController.java:214-217`)
would have two result types, and the caller would state the result of an edit that it did not make.

### 2. `RangeQueries` stays a static class of questions about a run

Its questions do not move onto `dom/ElementRangeInLine`. They hold the rules of the commands, not
of the run: how many selected elements a tie takes (`ui/selection/RangeQueries.java:52-56`,
`:158-165`), that one selected element is the target of a glissando and not its source
(`:239-245`), and that the hairpin answer carries the name of a menu item (`:377-389`). On
`ElementRangeInLine` these would put the reading of a selection into `dom`, which
`SelectionCoordinator.getRangeInLine` and `getSelectedElementRange` keep out of it today. Pass 20a
placed `canChangeTempo` and `canChangeBeat` here for the same reason (the record, *Findings
claimed*, *The two selection queries*).

### 3. `TupletToggleInfo` and `RangeQueries.TupletOverlap` stay two types

They are two concepts. `TupletOverlap` (`RangeQueries.java:292-300`) states how a site lies against
the tuplets of its line, and the edit branches on it (`MusicEditOperations.java:238-246`).
`TupletToggleInfo` states what the tuplet menu shows: which grades it enables
(`ui/action/TupletAction.java:118`, `ui/component/TupletPopupButton.java:94`) and which one it
checks (`TupletAction.java:113`, `:123`, `ui/menu/TupletMenuItems.java:75`). It holds the answer of
`Tuplet.spanning` for every grade (`RangeQueries.java:355-365`), which `TupletOverlap` does not
hold, and `ScoreViewController` caches it (`ui/component/ScoreViewController.java:134`).

Dissolving `TupletToggleInfo` into `TupletOverlap` is ruled out by this: `toggleTuplet`
(`MusicEditOperations.java:238`) would then compute the valid grades of every `TupletGrade` to
place one, and the three menu readers would each repeat the mapping of
`RangeQueries.java:348-352`.

### 4. `HairpinResolution` keeps the keys of its name and its tooltip

`RangeQueries.HairpinResolution.nameKey()` and `tooltipKey()` (`RangeQueries.java:377-389`,
`:406-420`) stay on the answer. The case of the answer selects the key, and two readers need the
same key for the same case: `ui/action/HairpinAction.java:89-90` for the menu item, and
`MusicEditOperations.java:276` for the name of the undo step. A mapping in `HairpinAction` is ruled
out by this: `MusicEditOperations.java:276` would need a second mapping from the case to the key,
and the two could then name one edit differently. The type that the key has is a question of step 3
(the record, *Findings claimed*, *Undo names*).

### 5. The three sealed answers get no common type

`RangeQueries.BeamToggle` (`:112-120`), `TupletOverlap` (`:292-300`) and `HairpinResolution`
(`:372-426`) are not put under one interface, and no type is made for "a toggle" with a question and
an edit. What varies between them is the set of cases itself: `Add`, `Remove`, `Ineligible`; then
`NoTuplet`, `Covers`, `PartlyInside`; then `Add`, `Extend`, `Ineligible`, `Blocked`. A common type
would hold only what they share, which is nothing that a caller reads:
`MusicEditOperations.java:84-88`, `:111-133`, `:238-246` and `:269` each switch on the cases of one
of them, and `ui/action/ToggleNotationAction.java:144-149` already pairs a question with an edit
where an action needs the pair.

### 6. `MusicEditOperations` owns "an edit runs only for a range that its question accepts"

No type carries it. The class Javadoc states it as the caller's duty
(`MusicEditOperations.java:56-57`), and the edits check it again where they run: `:87`, `:235`,
`:245`, `:253`, `:270` and `:326`. `toggleTie` (`:147`) is the one edit that does not. The owner is
`MusicEditOperations`, which holds each question and each edit. Step 3 decides the form.

### 7. `EditModeManager.Insertion` owns "the index of a last insertion is in its line"

`ui/edit/EditModeManager.Insertion` is `record Insertion(Line line, int elementIndex)`. The four
last-insertion edits take its two components apart (`ScoreViewController.java:246`, `:253`,
`:267-269`, `:275-277`), and each one checks the index again: `MusicEditOperations.java:98`,
`SlideOperations.java:63` and `:83`, and `RangeQueries.java:190`. The owner is `Insertion`. Step 3
decides the form, and whether a caller can reach those four checks.

### 8. `Tuplet.Site` owns the precondition of `RangeQueries.tupletOverlap`

`tupletOverlap(Line line, ElementRange range)` (`RangeQueries.java:315-316`) requires a range whose
first and last elements are not grace notes. Both callers hold a `Tuplet.Site` and pass its line and
its range (`MusicEditOperations.java:238`, `RangeQueries.java:348`), and `tupletSite` (`:308-313`)
makes a `Site` only from such a range. The owner is `Tuplet.Site`. Step 3 decides the form.

### 9. The target has no dead member

- `ide_find_references` on `songscribe.ui.selection.RangeQueries`, in production and outside its
  own file and `MusicEditOperations.java`, answers `SlideOperations.java:47`, `:67`, `:77`, `:89`,
  `ui/action/TrillAction.java:72` and `:117`, and the import of `HairpinResolution` in
  `ui/action/HairpinAction.java:29`. Every other public member of `RangeQueries` has a call in
  `MusicEditOperations.java`: `:73`, `:84`, `:144`, `:185`, `:192`, `:205`, `:215`, `:224`, `:232`,
  `:238`, `:269`, `:319`, `:340`, `:461`, `:466`.
- `ide_find_references` on `songscribe.ui.MusicEditOperations`, in production and outside its own
  file, answers `ui/action/ToggleNotationAction.java` (`:60`, `:82`, `:107`, `:131`),
  `ui/action/StemDirectionAction.java` (`:44`, `:55`) and `ScoreViewController.java` (`:246`,
  `:253`). On each of `canChangeTempo`, `canChangeBeat`, `canMakeFirstSecondEnding`,
  `canModifyStemDirection`, `resolveHairpinAction` and `addHairpinToSelection` it answers one
  production caller: `TempoChangeAction.java:50`, `BeatChangeAction.java:48`,
  `FirstSecondEndingAction.java:47`, `StemDirectionAction.java:80`, `HairpinAction.java:80` and
  `:94`.
- `ide_find_references` on `songscribe.ui.SlideOperations` answers `ScoreViewController.java:267`
  and `:275`, and `MusicEditOperations.java:209` and `:219`.
- `ide_find_references` on the two components of `TupletToggleInfo` answers the five readers that
  confirmation 3 names.
