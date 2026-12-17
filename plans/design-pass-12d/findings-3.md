# Design pass 12d — Song-wide invariants: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree at `d5488226`.

Items 11, 12b and 12c keep the numbers of the step 3 findings of row 12 before the row was split. Items 19 to 24 are new. "Item 4 of row 12e" and "item 7 of row 12e" name `plans/design-pass-12e/findings-3.md`. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| `@Nullable`s retired | 4 | Items 11 (`SongStart.removedEntry`'s `movedKey`, and the result of `leadingBar`), 12b (`OpenSection.opener`, field and constructor parameter) |
| Guards retired | 4 | Items 20 (`KeyChangeSite.boundKeyChange` stops the application), 21 (the identity test and the null `rekeyedLine` of `ProjectedSong`), 24 (`KeyInheritance.settleFirstLine`, no lines), 25 (`Line.isSongStartAt`, a line in no song) |
| Mode checks retired | 4 | Item 19: three switches on `Binding`, and the flag `deletesBoundKeyChange` |
| Types deleted | 2 | `SongStart` (item 11), `KeyChangeSite.Binding` (item 20) |
| Types introduced | 2 | `KeyEdit.Write` with four private members (item 19), `RepeatSections.Opener` with two private members (item 12b). `KeyChangeSite` becomes sealed, with three members (item 20) |

## Decisions

None.

## Confirmations

**Decision:** Confirmed as written, except items 19, 20 and 22, which the advisor corrected, and item 25, which its check added. Each of these states its structure in its own line.

### 11. `SongStart` dissolves into the types that own its operations

| Operation | Owner | Why |
|---|---|---|
| `isSongStartSlot(Line, int)` | `Line.isSongStartAt`, its one caller (`dom/Line.java:925`) | It is a function of the line and an index of it. |
| `removeLeadingBars(Song)` | `SongStartRule` | That type owns the rule that no barline stands first. `LeadingBarLoadPass` calls it there. |
| `removedEntry(Line, @Nullable Key)` | `RecordedChange`, as `leadingBarsRemoved(Line, LeadingBars)` | It owns which reason goes with which heading. Both callers hold the `LeadingBars`, which states whether a key moved, so no null selects the reason. |
| `leadingBar(Song)` | None | Only `SongStartTest` calls it. It goes with its test. Two Javadoc invariants name it, and step 4 writes them without it. |

The rule that the class Javadoc of `SongStart` states goes to `SongStartRule`.

### 19. A key edit holds what it writes, not a site and flags

`KeyEdit` (`dom/KeyEdit.java`) holds a site, a key, a list of inserted elements that is empty for two of the three bindings, and the flag `deletesBoundKeyChange`, which has a meaning for one binding. It computes the flag twice (`changing` and the constructor). `projectEditedLine`, `walk` and `apply` each switch on the binding, and each tests the flag inside one case.

**Decision:** a private sealed interface `Write` inside `KeyEdit`, with four records. No component can be derived from another, except the index of `Removal`, which is the end of its range:

- `LineKey(Line line, Key key)`
- `Rewrite(KeyChangeElement keyChange, Key key)`, whose line and index come from the element
- `Removal(Line line, EffectiveRange restating)`, for a key change that is given the key in front of it. The range is computed once.
- `Insertion(Line line, int index, Key key, List<StaffElement> inserted)`

Each one answers `stranding()`, `project(ProjectedLine swept)`, `chainEdit()` and `commit()`. `KeyEdit.of` selects the record, and is the one place that asks the kind of the site. `KeyEdit` holds the `Write`, its stranding and its projected lines. `Removal.commit()` does nothing, because the sweep of its stranding removes the key change.

Subclasses of `KeyEdit` are ruled out: the constructor of `KeyEdit` projects the lines, so it would call a method of a subclass whose fields are not set.

The four operations on the members of `KeyChangeSite` are ruled out: a site has no key, and the same `ExistingKeyChange` gives a `Rewrite` or a `Removal`, by the key.

### 20. A key change site is one of three types

`KeyChangeSite` (`dom/KeyChangeSite.java:37`) is a record of a line, an index and a `Binding`. The index has no meaning for `LINE_KEY`, and holds the sentinel `LINE_OWN_KEY_INDEX`. The canonical constructor is public and accepts each combination. For `EXISTING_KEY_CHANGE` the index can name an element that is no key change, so `boundKeyChange` stops the application.

**Decision:** a sealed interface `KeyChangeSite` with `line()`, `keyInEffect()` and `wouldChangeAnything(Key)`, and three records:

- `LineKey(Line line)`
- `ExistingKeyChange(KeyChangeElement keyChange)`, whose line is the line the element is on
- `NewPosition(Line line, int index)`

`Binding`, `LINE_OWN_KEY_INDEX`, the three static factories and `boundKeyChange` are deleted. The one production producer of an existing site, `KeyChangeDialogController.editKeyChange` (`ui/dialog/KeyChangeDialogController.java:77`), already receives the `KeyChangeElement`, and converts it to an index. It loses its `line` parameter, and the precondition that the two agree. The two switches of `KeyChangeDialogController` (`:122`, `:141`) match on the three types. `KeyChangeSiteTest.testCasesCoverEveryBinding` goes, or pins the table to the permitted types: step 5 decides.

An index in `ExistingKeyChange` in place of the element is ruled out: it keeps the stop of `boundKeyChange`. A `line` component beside the element is ruled out: the two can disagree.

`KeyChangeSite` is in the register's *Reviewed* list. It is in this pass because `KeyEdit` is its main consumer.

### 21. A projected line knows whether the key it starts in is its own

`ProjectedSong` (`dom/ProjectedSong.java:43`) takes a list of projected lines and a nullable `rekeyedLine`, "the line that the edit gives the key it starts in as its own". `ownKey` compares lines by identity to find it. Nothing makes the line one of the projected lines. `ProjectedLine.startingIn(Key)` has two meanings: in `ProjectedEdit.movingLineKeyTo` and for a `LINE_KEY` site, the key becomes the line's own; in `KeyEdit.projectLines`, the line inherits it.

The correct structure:

- `ProjectedLine` holds whether its start key is its own. `asItStands` takes that from `Line.getKey()`.
- `startingIn` becomes two operations: `rekeyedTo(Key)`, for an own key, and `inheriting(Key)`.
- `ProjectedLine.ownKey()` answers the own key, or null when the line inherits.
- `ProjectedSong` takes the projected lines alone. Its `ownKey` asks the projected line, or the live line when the edit does not project it. It still answers null for a key that restates the key before it.

One input differs: `ProjectedEdit.projectedSong` passes no `rekeyedLine` when the new key equals the running key. The result is the same. On a line after the first, such a key restates the key before it, or the line's own key has the same value. On the first line, its own key has the same value.

### 12b. Who opened a repeat section

In `RepeatSections.OpenSection` (`dom/RepeatSections.java:148`), a null `opener` means "the song start". The correct structure: a private sealed interface `Opener`, with `SongStart` and `Bar(ElementLocation location)`.

`nested` is deleted, and not moved to `Bar`. A section is nested exactly when it is not the outermost open section, because `openAt` computes the flag as "a section is open below this one", and only the innermost section closes before `endAll`. So `endAll` looks at the outermost section alone: when a bar opened it, that bar is never closed.

`OpenSection.start` stays nullable. It is null until the walk reaches the element after the opener, and an opener that ends the song has no such element.

### 12c. A terminal type makes its own element

`TerminalMaintainer.newTerminalElement` and `terminalElementReplacing` (`dom/TerminalMaintainer.java:48`, `:52`) are functions of a `TerminalType`. They move onto it as `newElement()` and `elementReplacing(StaffElement)`. The forward `Song.newTerminalElement` is deleted.

### 22. One owner for the key that dropped leading bars move

`SongStart.removeLeadingBars` and `ScoreViewController.landFragment` (`ui/component/ScoreViewController.java:1186`) each write the same pair: report the entry for the `LeadingBars`, and give the line the moved key when there is one. One that forgets the key leaves the rest of the line in the wrong key, with no error.

**Decision:** `Line` owns the pair, in two operations that share one private step:

- `Line.removeLeadingBars()`, package-private, for `SongStartRule`. It reads the line's own `leadingBars()`, gives the line the moved key, reports the entry and deletes the ranges. It answers how many barlines it removed. It takes no parameter, so the rule cannot pass the bars of another run or forget the deletion.
- `Line.adoptDroppedLeadingBars(LeadingBars)`, public, for `landFragment`, whose bars were dropped from a fragment and are on no line.

`RecordedChange.leadingBarsRemoved` of item 11 is then package-private, because no class outside `dom` calls it.

### 23. `InheritanceChain.Stop.ownKey` is deleted

No production code reads it: `ide_find_references` on the component answers no use, and the only reader of `stop()` is `KeyInheritance.propagateInheritedKeys` (`dom/KeyInheritance.java:271`), which reads the line and the inherited key. `InheritanceChainTest` builds it to compare. `Stop` then has the two components of `Inheritance`, but it stays a type: an `Inheritance` promises that its line has no key of its own.

### 24. `KeyInheritance.settleFirstLine` with no lines

The guard `lines.isEmpty()` (`dom/KeyInheritance.java:221`) is deleted. `maintainInvariant` calls the method after a line insertion, which leaves a line, and after a line deletion. `Song.removeLine` inserts a fresh line before it deletes the sole one. A replay repeats the recorded batch, which has that insertion. The production callers of `removeLine` are `Song.deleteLine` and `MutationReplayer`. The production callers of `withoutMutationTracking` are the constructor of `Song` and `ProvisionalInsertion`, and neither deletes a line.

Only `SongFactory.buildSong` in the test tree deletes the sole line under a suspension. It builds its song with `Song.newInLoad` instead, which starts with no lines, and calls `openForEditing` at the end. The Javadoc of `Song.removeLine` no longer says that a suspension can leave the song with no line.

### 25. `Line.isSongStartAt` for a line that is in no song

`SongStart.isSongStartSlot` answers false for such a line (`dom/SongStart.java:54`).

**Decision:** the guard is deleted when item 11 moves the operation, and the operation asks `Line.index()`, which refuses such a line. The production callers are `StaffElementRun.canReplaceElementAt` and `canInsertRunAt` (from `PreviewElementManager` and `PreviewElementInserter`), `Line.takesMetronomeMarkAt` (from `SelectionCoordinator`), `ScoreViewController.preparePaste`, and `ProjectedLine`, which is built from a line of a song. Each has a line that the score shows. No reader asks a `LineDraft`.

### What stays

- **`KeyInheritance.settleFirstLine`, `!song.repairsItself()`** (`dom/KeyInheritance.java:230`). It is a mode check of the kind that item 4 of row 12e retires, because it separates an edit from a replay and a load. The two edits of that item then give the first line its key. It waits for that row, because the edits do not exist until then.
- **`TerminalMaintainer.maintenance`.** It separates the changes that the class makes from those of every other caller of the `Line` primitives. `Line` gives both the same primitives, so no type can tell them apart.
- **`TerminalMaintainer.isTerminal`, with no line in the song or no element on the line** (`dom/TerminalMaintainer.java:121`). `LineDraft.append` asks it through `Line.effectiveElementCount` before a reader places the first line. Item 7 of row 12e replaces the method, and its index makes the second half of the guard unnecessary.
- **The three policy checks of `TerminalMaintainer`.** They keep the invariant of the song against each `Line` primitive. Item 7 of row 12e changes the parameters of `TerminalMaintainer.isTerminal`.
- **`TerminalMaintainer.currentTerminalType`, with no terminal** (`dom/TerminalMaintainer.java:172`). It is an impossible state, and it stops the application. The load calls `installAfterParsing`, and NullAway demands a check on `terminalTypeAtEndOf`.
- **`TerminalMaintainer.replaceTerminal`, with the type the terminal has** (`:186`). `ElementTypeAction.replaceTerminalIfSelected` (`ui/action/ElementTypeAction.java:321`) calls it without a question when the user chooses the bar that the terminal already is.
- **`TerminalMaintainer.maintainOnLastLineChange` and its helpers.** The null that means "no terminal moves" goes with item 4 of row 12e, which divides the method.
- **`KeyInheritance.propagateInheritedKeys`, with no key on the first line** (`dom/KeyInheritance.java:251`). A reader can give a later line a key before the first line has one.
- **`KeyInheritance.departingLineKeyMove`, with no line at the origin.** `ScoreViewController.keyMoveReach` asks about each mutation of a batch after the edit, so a later deletion in the batch can shorten the song.
- **`KeyInheritance.lineStartKeyMove` and `midLineKeyMove`, for a line that is not in the song.** The same batch can delete a line after it changes it.
- **`@Nullable`s that are honestly partial:** `ElementType.terminalType`, `TerminalMaintainer.terminalTypeAtEndOf`, `KeyInheritance.inheritedKeyOf`, `keyMoveOf` and its helpers, `InheritanceChain.stop`, `RepeatSections.sectionStart`, `ProjectedLine.Slot.lineIndex` (an inserted element has no place on the line), `ProjectedLine.beamJoining`, `ProjectedSong.ownKey` and `findProjectedLine`. The parameter of `KeyInheritance.propagateInheritedKeys` is the result of `keyMoveOf`, and one check serves both callers.
- **The precondition of `ProjectedSong`: consecutive lines, not empty.** `ProjectedEdit` passes one line, and `KeyEdit.lines` always holds the edited line. A type for such a list has no second user, and the constructor is package-private.
- **`RedundantKeyRule`.** It holds one fact, when the keys are judged, and the operation is on `KeyInheritance`, which owns the keys.
- **`SamePitchRule`.** It holds no guard and no `@Nullable`.
