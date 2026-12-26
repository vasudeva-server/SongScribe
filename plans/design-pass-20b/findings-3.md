# Findings — Pass 20b, Step 3: Unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/`.

**Guards retired: 10** (four index checks, confirmation 2; the boundary-tie check, 3; the silent return
of `addTie`, 4; two checks of `TrillAction`, 6; the glissando upper bound, 9; the nullable
`Tuplet.Site`, 10). **Types introduced to carry an invariant: 2** (`TieToggle`, 3; `TrillToggle`, 6).

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 1. A last insertion names the element that was placed, not its index (defect)

**Decision:** `EditModeManager.Insertion` becomes `record Insertion(StaffElement element)`, with the methods
`Line line()` (the parent line of the element) and `int elementIndex()`
(`line().getElementIndex(element)`). `elementWasPlaced` arms the placed element, and `armInsertion` takes
the element. `songDidChange` promotes the pending insertion only when its element has a parent line, and
otherwise leaves no last insertion. `setLastInsertion(Line, int)` (one caller,
`ui/component/ScoreViewController.java:235`) becomes `setLastInsertion(Insertion)`, and the caller passes
the insertion that it already holds. The record holds no line, because a line beside the element could be
the line of another element.

`EditModeManager.Insertion` becomes `record Insertion(Line line, StaffElement element)` with a method
`int elementIndex()` that asks the line. `songDidChange` promotes the pending insertion only when the
line still holds the element, and otherwise leaves no last insertion. So a non-null last insertion has
an index of its line.

Evidence: `elementWasPlaced` arms the index during the bracket (`ui/edit/EditModeManager.java:273-279`),
and the modification rules run when the bracket closes. Two of them delete elements:
`dom/SamePitchRule.java:72` deletes a grace note that sounds the pitch of the note after it (the user
replaces that note with one of the grace note's pitch), and `dom/SongStartRule.java:92` removes leading
barlines. `songDidChange` (`EditModeManager.java:323-326`) promotes the old index, so B, T, F or the
glissando key then edits the element after the placed one, or meets an index past the end.

Ruled out: keeping the index and the four checks. A stale index that is still in the line passes every
check and edits the wrong element.

### 2. The four last-insertion edits take an `Insertion`, and their index checks go

**Decision:** The four static edits take `EditModeManager.Insertion` of item 1 (the two slide ones also
`LyricMeasurement`) and read `insertion.line()` and `insertion.elementIndex()`. `ScoreViewController`
passes the insertion whole. The four index checks go. The `RangeQueries` step of item 3,
`tieToggleWithPredecessor(Line line, int index)`, keeps `(Line, int)` with the precondition "`index` is
an index of `line`", as `boundaryTieAt(Line, int)` has it; `RangeQueries` does not take `Insertion`.

`toggleBeamWithPredecessor`, `toggleTieWithPredecessor`, `toggleGlissandoWithPredecessor` and
`toggleFallOnLastInsertion` take `EditModeManager.Insertion` (the two slide ones also the
`LyricMeasurement`). The `hasIndex` checks are deleted at `ui/MusicEditOperations.java:104`, `:225`,
`:258` and `ui/selection/RangeQueries.java:190`.

Evidence: with confirmation 1 no caller can give an index outside the line. `ide_find_references` on
`getLastInsertion` and the four edits leads only to `ScoreViewController.editLastInsertion`
(`ui/component/ScoreViewController.java:207-281`), and `documentDidLoad` and `modeDidChange` clear the
slot (`EditModeManager.java:328-336`).

Ruled out: `(Line, int)` with a stated precondition, which leaves a second way to call them with an
index that no type has proven.

### 3. The tie toggle gets a sealed answer, `RangeQueries.TieToggle`

**Decision:** As written below, except the predecessor query. `RangeQueries` gets one private derivation
from a held `Tie` to `Add` or `Remove` (by `tie.anchor().isTiedTo(tie.end())`), which `tieToggle` uses
for the pair and for the single element, and which `tieToggleWithPredecessor` uses too.
`tieToggleWithPredecessor` tries the two pair candidates in the order of today. Its third candidate is
`boundaryTieAt(line, index)` only when the `end()` of that tie is the element at `index`, and it answers
`Ineligible` otherwise: it does not take the `TieToggle` of the single element, because
`tieToggle(single)` also answers the tie out to the next line, which this entry refuses. `MusicEditOperations`
edits with `anchor.requireParentLine().addTie` or `removeTie`, because the anchor of a boundary tie can be
on the previous line.

`TieToggle` is `Add(NoteElement anchor)`, `Remove(NoteElement anchor)` or `Ineligible()`, and
`RangeQueries.tieToggle(ElementRangeInLine)` gives it. It holds the whole rule now in `canToggleTie`
(`:154-181`), and for one element the pair of `boundaryTieAt`. `Add` or `Remove` follows
`anchor.isTiedTo(end)`. `canToggleTie` is `!(tieToggle(range) instanceof Ineligible)`.
`tieCandidateWithPredecessor` becomes `tieToggleWithPredecessor(line, index)`, which answers the
`TieToggle` of the first candidate that is not `Ineligible`, in the order of today.

In `MusicEditOperations` one private switch makes the edit with `withModification`, as
`toggleBeaming` does. `toggleTie` throws on `Ineligible`, and the last-insertion entry answers
`REFUSED`. Deleted: `toggleTieInRange`, `toggleBoundaryTie` with its null check (`:200`),
`toggleTieBetween`, the use of `editForResult` and `EditAnswer`, and `EditResult.of`.

Evidence: `toggleTie` is the one edit that runs without asking its question (`:153-188`). A range of
one element reaches `toggleBoundaryTie` only after `boundaryTieAt` answered a tie, so `:200` is dead.
The song refuses an edit only for its speed (`Song.withModification`), which a tie does not change.

Ruled out: a check of `canToggleTie` at the head of `toggleTie`. It keeps the question and the edit as
two derivations of the two notes, and keeps the dead check.

### 4. `Line.addTie` refuses an anchor that is already tied

The early return (`dom/Line.java`, `addTie`) becomes a throw, and the Javadoc sentence "A note that is
already tied is left as it is" goes. An untied anchor is the precondition.

Evidence: `ide_find_references` on `Line#addTie` answers three production callers.
`MutationReplayer.java:94` replays an addition that was recorded on an untied note. `TieLoadPass.java:55`
gets one `PendingTie` for each note that starts a tie (the record, *The silent return of `addTie`*).
`MusicEditOperations`, by confirmation 3, calls it for `Add` only; a tie that holds has one possible
end, so a tied anchor is tied to that end and the answer is `Remove`.

### 5. `Trill` takes the selected range

`Trill.spanningContentOf(Line line, ElementRange selected)`, beside `Ending.spanningContentOf`, narrows
to the first and last pitched note and calls `spanning`; a range with no pitched note is refused.
`RangeQueries.trillOver` delegates to it, and its two loops (`:503-509`) go.

Evidence: which selected elements a span covers is a rule of the span; `RangeQueries.firstSecondEnding`
(`:489-491`) already only delegates.

### 6. The trill toggle moves into `MusicEditOperations`, with a sealed answer

**Decision:** As written below, with `toggleTrill()` editing under `withModification`, and with
`selectionHasTrill()` defined as `trillToggle(range) instanceof Remove` for a non-null `getRangeInLine()`
and false otherwise, not as a second call of `hasTrillOverlapping`.

`RangeQueries.TrillToggle` is `Add(Trill trill)`, `Remove()` or `Ineligible()`. `trillToggle(range)`
answers `Remove` when a trill overlaps the range, otherwise `Add` when `trillOver` spans, otherwise
`Ineligible`. `canToggleTrill(range)` is `!Ineligible`. `MusicEditOperations` gets `canToggleTrill()`,
`toggleTrill()` (throws on `Ineligible`) and `selectionHasTrill()` for the check mark. `TrillAction`
calls the three and imports no `RangeQueries`.

Evidence: `ui/action/TrillAction.java:105-124` is the one edit over the selection outside
`MusicEditOperations`. Its `range == null` return (`:109-111`) is unreachable, because
`enableFromSelection` (`:61-73`) and `REQUIRES_SELECTION` disable the action without a range. Its
`instanceof Spanned` test (`:117`) is unreachable as a refusal: the box becomes checked only when no
trill overlaps, and then the action was enabled because `trillOver` spans. The user sees no change.

Ruled out: `toggleTrill(boolean)` driven by the check box, which takes the add-or-remove choice from
the widget when the line holds it.

### 7. A selection slide edit that finds nothing to change throws

`toggleGlissando` and `toggleFall` (the instance entries, `ui/MusicEditOperations.java:214`, `:251`)
throw when their `…InRange` body answers `REFUSED`. The empty-batch check moves from `applySlides`
(`:279`) to `toggleFallInRange`, its one caller that can give an empty batch.

Evidence: both entries discard the result, so a refused edit returns in silence, although each is
gated by its question (`ToggleNotationAction`), as `toggleBeaming` and `toggleTuplet` are, and those
throw. `toggleGlissandoInRange` always gives `applySlides` one index (`:241`).

Ruled out: a sealed slide answer. `glissandoSourceIndex` and `fallIndices` already state ineligibility
(null, empty), so a third statement of it carries nothing more.

### 8. The notes that turn together move to `dom/StemGroup`

The private `StemGroup` of `MusicEditOperations` (`:457-493`), with `stemGroupsOf` and
`tiedGroupsTurningWith` (`:510-545`), becomes `dom/StemGroup`, with a static factory
`Set<StemGroup> groupsOf(List<? extends StaffElement> elements)`. `changedStem`, `writeStem`, the mode
enum and the bracket stay in `MusicEditOperations`.

Evidence: the rule (a beam turns whole; a tie carries the turn only between unbeamed notes) is stated
from `NoteElement`, `Beam` and ties, and names no selection or command.

Ruled out: leaving it private, which keeps a notation rule in `ui`.

### 9. The upper-bound check of `glissandoSourceIndex` goes

`ui/selection/RangeQueries.java:258-260` is deleted.

Evidence: for one element the source is `begin - 1`, so the follower is `begin`; for two the source is
`begin`, so the follower is `end`. Both are elements of the range's line.

### 10. The tuplet answer carries its site

`TupletOverlap` gets the case `NoSite()`, and `NoTuplet(Tuplet.Site)`, `Covers(Tuplet.Site, Tuplet)`;
`PartlyInside(Tuplet)` stays. `tupletOverlap(ElementRangeInLine)` is the one public query; `tupletSite`
and the two-argument overlap become private steps of it. `toggleTuplet` and `tupletToggleInfo` switch
on it, and their null checks of the site go.

Evidence: `tupletOverlap(Line, ElementRange)` requires non-grace ends (`:315`). Its two callers
(`ui/MusicEditOperations.java:343`, `ui/selection/RangeQueries.java:348`) are those of `tupletSite`,
and each tests null first.

Ruled out: a parameter of type `Tuplet.Site`. `Site.at` takes any range, so the type does not prove the
ends.

### 11. Breaking a beam moves to `Beam`

`Beam.breakBetween(ElementRange pair)` removes the beam and adds, on each side of the pair, the beam
that `Beam.spanning` accepts there. `toggleBeamWithPredecessor` calls it in its bracket
(`ui/MusicEditOperations.java:123-136`), and `addBeamOver` (`:142-146`) moves with it.

Evidence: the operation is a function of one beam and two of its indices, and names no command.

Ruled out: leaving it in the command, which keeps the order rule (remove the beam, then judge the
parts) outside the type that it is about.

### 12. What stays

- `RangeQueries`: the `NoteElement` test and the null answers of `boundaryTieAt` and `holdingTie`, the
  `begin < 0` checks of the tie candidate and of the glissando source, and the null answers of
  `glissandoSourceIndex` are lookups that can miss; callers give each value (a rest, the first element
  of a line).
- `TupletToggleInfo.existingGrade` and `placeTuplet`'s `replaced` are nullable because there can be no
  tuplet.
- The null test of `getRangeInLine` in each `can…` query and in `tupletToggleInfo` and
  `resolveHairpinAction`: a selected line or no selection gives it.
- The throws of `toggleBeaming`, `toggleTuplet`, `placeTuplet`, `addHairpinToSelection` and
  `makeFirstSecondEnding` are the checks of the precondition. The `Covers` case of the same grade does
  nothing, because the user can choose the checked grade.
- `toggleBeamWithPredecessor`'s null predecessor (the first note of a line) and the empty-batch answer
  of the fall (a last insertion that is a rest) are reachable refusals.
- `writeStem`'s equality test keeps an empty undo step out. The `existing != null` test of
  `stripInteriorPointDynamics` keeps a removal of nothing out of the undo record.
- `HairpinResolution.nameKey()` stays a `Strings` key: `HairpinAction` needs the text for its menu item,
  and `addHairpinToSelection` makes the `OpName` where the edit is named. `applySlides` already makes
  an `OpName`.

## Questions for the user

### 1. A pasted note with a dynamic that lands inside a hairpin

**Decision:** The user chose *the paste drops the dynamic*: the pasted note arrives without it, and the
Messages panel says that it was removed. Structure: a modification rule in `dom` removes each dynamic
strictly inside a hairpin and reports it; it shares the removal with `stripInteriorPointDynamics`, which
stays for the unreported removal when a hairpin is added.
**Decision:** The user chose that a load does the same: a song file that holds a dynamic strictly inside a
hairpin opens without the dynamic, and the Messages panel reports it with the same heading and reason.
Structure: a load pass applies the removal of `HairpinDynamicRule`, so that an edit and a load share one
statement of which dynamics go. The Javadoc of `DynamicGrouper` that says that an imported file can hold
such a dynamic is corrected to what is then true.
**Decision:** The user approved the text of `report.reason.dynamic.inside.hairpin`: "A dynamic cannot
stand between the ends of a hairpin."

A dynamic (such as *f*) may stand on the first or last note of a hairpin, never on a note between them.
Adding a hairpin removes the dynamics between its ends, and the dynamic buttons are disabled for a note
there. But the user can copy a note that has a dynamic and paste it between the two ends of a hairpin.
Today the hairpin widens over the pasted note, which keeps its dynamic. The dynamic buttons are then
disabled for that note, so the user cannot remove the dynamic with them. The answer is not obvious,
because the paste can either follow the rule of adding a hairpin, or keep what the user copied.

- **The paste drops the dynamic.** The pasted note arrives without it, and the Messages panel says that
  it was removed. Pro: a dynamic never stands inside a hairpin after an edit. Con: the copied note
  arrives changed. Structure: a modification rule in `dom` removes each dynamic strictly inside a
  hairpin and reports it; it shares the removal with `stripInteriorPointDynamics`, which stays for the
  unreported removal when a hairpin is added.
- **The paste keeps the dynamic.** It stays inside the hairpin, and the dynamic button that matches it is
  enabled there so that the user can remove it. Pro: nothing that was copied is lost. Con: the score can
  hold the arrangement that adding a hairpin removes. Structure: no rule; `DynamicMarkingAction`
  (`ui/action/DynamicMarkingAction.java:124-127`) allows the removal of a dynamic that is there.

Evidence: `FragmentPaste.paste` (`ui/clipboard/FragmentPaste.java`) has no step for dynamics, and
`MusicEditOperations.addHairpinToSelection` (`:381-390`) is the one remover of them.
