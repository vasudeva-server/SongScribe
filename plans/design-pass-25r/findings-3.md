# Findings — step 3, unrepresentable states and placement — pass 25r, the preview element

Paths with no directory are in `src/main/java/songscribe/ui/component/score/`. Line numbers are those of the tree that
step 2 left, not yet committed.

**Yield.** Guards retired: the element tests at `PreviewElementManager.java:325`, `:382`, `:412`, `:520`
(confirmation 1), the lazy construction at `PreviewCursorHider.java:91` with its `@Nullable` (confirmation 4), the flag
`hasLastMouseScreenPoint` (confirmation 5) and the unreachable refusal at `PreviewElementInserter.java:171`
(confirmation 6). Types introduced to carry an invariant: one, the preview state of confirmation 1.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. A preview has a place only while it has an element

**Decision:** the sealed `Preview` and its one field as below, with `Placed(StaffElement element, PreviewHover hover, boolean shown)` (see the first entry of 9). A private `allowsPreview(LineComponent)` holds the `Mode.EDIT` and not-playing tests; `shouldHandlePreviewElement(lc)` is `preview != null && allowsPreview(lc)`, for `mouseEnteredLine` and `placeUnderPointer`; the placement method reads `preview`, answers `NONE` when it is null or `!allowsPreview(lc)`, and takes the element from that local. One private method turns `Placed` into `Unplaced` and answers the line the preview was on, or null; the three sites that write `hover = null` (`:231`, `:352`, `:649`) use it. The test at `:664` becomes `!(preview instanceof Placed)`.

A private sealed interface `Preview` of `PreviewElementManager`, which answers `element()`, with two records:
`Unplaced(StaffElement element)` and `Placed(StaffElement element, PreviewHover hover)`. One field,
`@Nullable Preview preview`, null when no element is set, replaces `previewElement` (`PreviewElementManager.java:99`)
and `hover` (`:106`). `getPreviewElement()`, `hover()` and `getCurrentInsertionLine()` answer from it. `shownPreviewOn`,
`getHoveredElementLocation` and `resolveClick` take the element and the hover from one `instanceof Placed` pattern.
`placeAtMouse` takes the element from the local value that it tests in place of `shouldHandlePreviewElement`, so the
`requireNonNull` at `:412` goes. `replaceElement` keeps a placed preview placed, with the new element, as
`renewPreviewElement` needs.

Evidence: `:141` takes the hover down when the element is cleared, and nothing else clears the element
(`replaceElement`, `:166-174`, is the one writer). No type says so, so `:325`, `:382` and `:520` test both.

Ruled out:

- *Two fields, as now.* The three tests of an element beside a hover stay, and no caller can make them fail.
- *`PreviewHover` carries the element, in one nullable field.* An element with no place is a real state
  (`setPreviewElement` with the pointer on no line, `:143`, `:625`), so a second field would still hold the element.

### 2. The manager alone asks whether a line refuses a preview at a point

**Decision:** as below, in this order inside the placement method: a refusal answers `takeDown()`, then the test of `preview` and `allowsPreview(lc)` of confirmation 1 answers `NONE`. `placeUnderPointer` keeps its own gates ahead of the call. The merged `refusesPreviewAt` tests the mode and the header first, and hit-tests only for the lyric test.

`placeAtMouse` becomes a method that places at a line and a point, and it begins with `lc.refusesPreviewAt(point)`,
answering `takeDown()`. `LineComponent.mouseMoved` loses its test (`LineComponent.java:353-356`) and calls
`trackMouse` alone, and `placeUnderPointer` loses its own (`PreviewElementManager.java:640-642`). `refusesPreview`
(`LineComponent.java:366-384`) merges into `refusesPreviewAt`, which then has one caller. The question stays on
`LineComponent`, which owns the header column and the hit test of its lyrics. `placeUnderPointer` drops the hover
before it places, so it repaints the old preview line whenever there was one, also when that is `lc` (`:651`).
Without that, a take-down for a refused point leaves the replacement highlight painted.

Evidence: `ide_find_references` on `LineComponent#refusesPreviewAt` answers one call, `:640`; the other asker is
`mouseMoved`. The record's rule requires a new condition in both.

Ruled out: *`LineComponent` decides and passes the answer to the manager.* The synthetic placement starts in the
manager, so it would still ask on its own.

### 3. A placement under a resting pointer makes no `MouseEvent`

**Decision:** `trackMouse(lc, e)` calls `cursorHider.cursorDidMove(e.getLocationOnScreen())` for every event, then makes the Alt test, then places at `e.getPoint()`. `placeUnderPointer`, after its own gates and before placing, calls the hider with the converted screen point, then calls the placement method with the point. `cursorDidMove` takes a `Point`, as confirmation 5 needs.

The method of confirmation 2 takes a `Point`, in place of the synthetic event (`PreviewElementManager.java:655-660`).

**A defect, with this fix.** The hider is told only after the refusal, Alt and `shouldHandlePreviewElement` gates
(`:404-414`), so a move through a refused or gated point is not recorded. When the pointer rests at P on a preview,
moves to the header, and returns to exactly P, the return reads as no move (`PreviewCursorHider.java:80`), the dwell is
not armed, and the pointer stays visible at rest over the preview, against the class Javadoc
(`PreviewCursorHider.java:32-34`). Telling the hider of every event arms the dwell. In select mode or during playback
the dwell then fires and does nothing (`hideCursorOverPreview`, `:108`), and `setHidesCursor(false)` is a no-op when
the pointer is not hidden.

Evidence: the synthetic event carries `modifiers` 0, so its Alt test is never true, and `placeAtMouse` reads only its
position.

Ruled out:

- *The synthetic event stays.* Placement then takes a value with an ID, a time, modifiers and a click count that no
  caller means, and confirmation 2 needs the point alone.
- *The placement method takes both points and calls the hider after the gates.* It keeps the defect, and puts two
  adjacent `Point` parameters on one method.

### 4. The dwell of the cursor hider is a final field

`cursorHideDwell` is built in the constructor of `PreviewCursorHider`, and the `@Nullable` (`PreviewCursorHider.java:53`)
and the test (`:89-98`) go.

Evidence: `Debounce.polling` constructs a `javax.swing.Timer` and starts nothing until `trigger()`
(`util/Debounce.java`, `PollingDebounce`), so a headless conversion arms nothing.

### 5. The last pointer position of the cursor hider is one value

`@Nullable Point lastPointerOnScreen` replaces `lastMouseScreenXViewPx`, `lastMouseScreenYViewPx` and
`hasLastMouseScreenPoint` (`PreviewCursorHider.java:61-65`). Null means that no position was seen.

Evidence: the three are read and written together, at `:80-86` alone. The flag beside two ints allows a position that
is read while it was never set.

### 6. Dead: the refusal of a grace note's slot in the inserter

`PreviewElementInserter.acceptGraceNote` loses its `canInsertElementAt` test (`PreviewElementInserter.java:171-173`),
and its `@return` names the room refusal alone.

Evidence: `ide_find_references` leads from it through `PreviewElementManager.acceptGraceNote` to one caller,
`ui/edit/GraceEntry.enterGraceNote`, whose one caller `pressToPlaceGraceNote` returns before the call when
`line.canInsertElementAt` refuses the same index of the same hover (`GraceEntry.java`, `pressToPlaceGraceNote`).

Ruled out: *delete the test of `GraceEntry` and keep this one.* A refused press would then run `resetState`, which
posts `GraceEntryDidChangeNotification` and places the preview again for an entry that never started.

### 7. The manager keeps the taking of the entry gesture

**Decision:** a private `@Nullable Placed placedOn(LineComponent lc)` answers the placed preview when `allowsPreview(lc)` holds and its hover's line is `lc`. `isPreviewClickTarget(lc)` is `placedOn(lc) != null`. `resolveClick` takes that `Placed`, and answers null only for `BLOCKED_ON_FINAL_BAR` (decision 2(b) of step 2). `handleClick` asks `placedOn` once, returns on null, calls `EntryGesture.take()`, resolves, and passes a non-null click to the inserter. `acceptGraceNote` asks `placedOn`, resolves, and keeps `takingGesture`, as does `acceptHost`.

`PreviewElementManager` stays the one type of the preview that calls `EntryGesture.take()`, because it owns the click.

Evidence: a hover can outlive the element that it was judged for: `renewPreviewElement` keeps the hover with a new
element (`:159-163`), and `setPreviewElement` leaves it when `placeUnderPointer` answers `NONE` (`:625-632`). So the
take stays tied to ownership of the click (`:535-537`), not to `resolveClick` answering non-null.

Ruled out: *the inserter takes it where it makes the edit.* A click on a slot that enters nothing would then not take
the gesture, and the second click of a double-click could enter at a neighboring slot. That changes how the app acts,
and nothing asks for it.

### 8. An accepted insertion lands at most once by contract

`AcceptedInsertion` gets no flag and no guard. Its class Javadoc keeps the clause (`AcceptedInsertion.java:35-38`).

Evidence: `ide_find_references` on `AcceptedInsertion` shows each one landed at once: `accepted::land`
(`PreviewElementInserter.java:145`), `hostInsertion::land` and `landProvisionally` (`ui/edit/GraceEntry.java`). A type
cannot forbid a second call, and a `landed` flag would be a guard that no caller reaches.

### 9. What stays

- **The visibility goes into `Placed`.**
  **Decision:** `Placed(StaffElement element, PreviewHover hover, boolean shown)`, and no `previewElementIsVisible` field. `setPreviewElementVisible` changes only a `Placed`, and posts the null notification on shown to not shown. Dropping the place of a shown `Placed` posts that notification, which replaces `:360`. `hidePreviewElement` and `mouseEnteredLine` write `shown` only on a `Placed`. `replaceElement` keeps `shown`. `isPreviewElementVisible()` answers `preview instanceof Placed placed && placed.shown()`.
  Evidence: the visibility is read at `:126`, `:177`, `:189` (called only at `:500`, after `:495` writes it) and `:329`
  (after the hover test at `:325`), so visible and unplaced means nothing; the set at `:586` with no place is
  overwritten by the next placement before anything reads it. No place is derived from the visibility.
- **The `@Nullable`s that answer a real absence:** `preview`, `currentMouseLine`, `ShownPreview shownPreviewOn`,
  `hover()`, `getCurrentInsertionLine()`, `getPreviewElement()`, `getHoveredElementLocation()`, `resolveClick`,
  `retargetMouseLine`, `mousePositionOn`, the three `accept` methods of the manager and the inserter,
  `RecordedInkOverlay.recording` (stale ink), `previewDidChange(line)` and `previewDidMove(line)` (no line hides the
  overlay), `inkSource`, and `calculateElementXSs`. `HIDDEN_CURSOR` stays, as the record's rule states.
- **`isInSelectMode()` in `shownPreviewOn` (`:329`).** `ScoreViewController.setMode` writes the mode before it posts the
  notification that takes the preview down, and an entry-state change sets an element in select mode
  (`ui/component/ScoreViewController.java:154`).
- **The guard of `retargetMouseLine` on `getLineComponent` (`:272`)**, a query that answers null.
- **The `instanceof NoteElement` tests** (`PreviewElementOverlay.java:154`, `GraceGlissandoPreviewOverlay.java:49`,
  `PreviewElementManager.java:167`, `:673`): the preview element can be any element.
- **The two tests of `PreviewCursorHider`:** the same position is no move, and an overlay taken down while the dwell ran
  hides no pointer.
- **The arm `BLOCKED_ON_FINAL_BAR, NO_INSERTION, REFUSED` of `PreviewElementInserter.handleClick`**, which the
  exhaustive switch needs.
- **`acceptGraceNote` and `acceptHost` keep their `previewNote` parameter.** It carries the `NoteElement` type that
  `GraceEntry` has proven; reading the element of the click instead would need a cast that no caller can fail.
- **No operation moves to a `dom` type.** `replacementFor` and `noteEntryWrites` serve the click alone,
  `moveToStaffPosition` serves the manager alone, and no `*Utils` or `*Helper` type is in the target.
