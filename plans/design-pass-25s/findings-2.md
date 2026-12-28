# Findings of step 2 — class design of the line component

Paths are under `src/main/java/songscribe/ui/component/score/` unless they name another directory.

Both decisions offer a structure that creates a type, so this document holds step 2 alone, and step 3 runs on the
tree that step 2 leaves.

## Decisions

### 1. What is under the pointer on a line has no type of its own

**Decision:** Structure A, except for `LintMarkHit` and `hitOn`. `LinePointer` is a package-private final class, one for each `LineComponent`, which holds the line component. It takes `PointerMark` and its field, `lookUpPointer`, `pointerMarkAt`, `lintMarkAtPointer` and `targetAt`. `LintMarkHit` is a top-level package-private record in this package, not a nested type of `LinePointer`, with the static factory `LintMarkHit.of(LintMark, LayoutResult)`, which replaces both `hitOn` and `LineSelectionHandler.lintMarkHit`. `LineComponent.revealLintMark` calls `LintMarkHit.of(mark, requireLayoutResult())`, and `LinePointer` has no `hitOn(LintMark)`. The surface of `LinePointer` is `lookUp(Point)`, which stores and posts; `targetAt(Point)`, which never posts; `lintMarkAt(Point)`, as `lintMarkAtPointer` does now; and `forget()`. `lintMarkOf`, `markableElementOf` and `isHoveredAt` are private statics of `LinePointer`. `hitTestViewPoint` stays where it is until step 3 places it.

The concept is one lookup of the pointer: the `HitTarget` under a point, the lint mark that the target shows, and the
rule for how long a stored lookup answers. Its parts are in two classes today.

- `LineComponent` holds the state and the rule: the record `PointerMark` (`LineComponent.java:129`), the field
  `pointerMark` (`:141`), `lookUpPointer` (`:723`), `pointerMarkAt` (`:741`), `lintMarkAtPointer` (`:757`) and
  `targetAt` (`:374`). `exited` clears the field (`:700`).
- `LineSelectionHandler` holds the stateless half, which reads no field of the handler but `lc`: `lintMarkAt`
  (`LineSelectionHandler.java:134`), `lintMarkHit` (`:144`), `hitOn` (`:148`), `lintMarkOf` (`:155`),
  `markableElementOf` (`:174`), `isHoveredAt` (`:183`) and the record `LintMarkHit` (`:192`). None of it selects
  anything. `ide_find_references` on `LineSelectionHandler.LintMarkHit` answers 7 uses, in `LineSelectionHandler` and
  `LineComponent` only; on `lintMarkHit`, one caller, `LineComponent.revealLintMark` (`LineComponent.java:771`); on
  `lintMarkAt`, one caller, `LineComponent.lookUpPointer` (`:727`).

**Structure A — a type `LinePointer`.** A package-private final class in this package, one for each `LineComponent`,
which holds the line component as `LineSelectionHandler` and `LineRenderer` do.

- It takes `PointerMark` and its field, `lookUpPointer`, `pointerMarkAt`, `lintMarkAtPointer` and `targetAt` from
  `LineComponent`, and `lintMarkAt`, `lintMarkHit`, `hitOn`, `lintMarkOf`, `markableElementOf`, `isHoveredAt` and
  `LintMarkHit` from `LineSelectionHandler`. `LintMarkHit` becomes `LinePointer.LintMarkHit`, still package-private.
- Its surface for `LineComponent`: `lookUp(Point)`, which stores the lookup and posts
  `LintMarkWasHoveredNotification` as `lookUpPointer` does now; `targetAt(Point)`, which never posts;
  `lintMarkAt(Point)`; `hitOn(LintMark)` for `revealLintMark`; and `forget()` for `exited`.
- `LineComponent` keeps the two tooltip overrides of Swing, `revealLintMark`, `placeLintToolTip`, `toBoundsViewPx` and
  `lintToolTipText`, because they scroll and measure the component. It keeps the constructor comment on the order of
  the listeners (`LineComponent.java:159`).
- Pro: the rule of `PointerMark` (`:121`) and every read and write of the stored lookup are in one class, and
  `LineSelectionHandler` holds selection alone, as *Membership* in `guides/subsystems/selection.md` states for it.
- Con: the order of the listeners in the constructor of `LineComponent` (`:159`–`:167`) protects a field that is then
  in another class, so the comment names a member that the reader does not see beside it.

**Structure B — no new type; the stateless half moves into `LineComponent`.** `lintMarkAt`, `lintMarkHit`, `hitOn`,
`lintMarkOf`, `markableElementOf`, `isHoveredAt` and `LintMarkHit` go beside `PointerMark` in `LineComponent`.

- Pro: the concept is in one class, beside the tooltip methods and the listener order that depend on it.
- Con: `LineComponent` stays the owner of four things that change for different reasons — the committed and the
  displaced layout (`:99`–`:151`), the dispatch of the mouse (`:338`–`:703`), the editors of a double-click
  (`:521`–`:605`) and the pointer lookup — so `targetAt`, which must not post (`:377`), stays one private call away
  from `lookUpPointer`, which does, with nothing but the comment between them.

**Structure C — as it is.** Con: the lint lookup is in a class whose subject is the selection, and a change to the
kinds of `LintMark` edits `LineSelectionHandler.isHoveredAt` (`LineSelectionHandler.java:183`).

Leaning to A, because the stored lookup has its own state, its own rule of validity, and two readers with opposite
needs (one may post, one must not), which is what a type boundary states and a comment does not.

### 2. What a press leaves for its click is three fields in two classes

**Decision:** Structure A, with `Ordinary` as a nested sealed type, so the four owners stay four.

- `PressOwner` becomes the public sealed interface `Press` in this package, which permits `GraceNote`, `Host`, `Placement` and `Ordinary`. `Press.Ordinary` is itself a sealed interface, which permits `Plain`, `Extension(StaffElement target)` and `NoteDrag(NoteElement note)`.
- `LineComponent` holds one field, `Press press`, initially `Plain`. `pressed` assigns it at one place, from a private method that returns a `Press` on every path: playing → `Plain`; the answer of the grace entry; placement pending → `Placement`; an edit-mode lyric press → `Plain`; the drag handler took the press → `NoteDrag` with the note of `pressHit`; selection active → the answer of `handlePress`; otherwise `Plain`.
- `clicked` switches over it: `GraceNote` does nothing, `Host` and `Placement` go as now, and `case Press.Ordinary ordinary` goes to `clickedOrdinarily(e, ordinary)` after the same in-progress test.
- `editLyricOnDoubleClickedElement` takes the note from `ordinary instanceof NoteDrag`, and keeps the `line.contains` test.
- `LineSelectionHandler.handlePress` returns `Press.Ordinary` (`Extension` or `Plain`), and `handleClick(MouseEvent, Press.Ordinary)` extends only for `Extension`.
- `GraceEntry.mousePressed` returns `@Nullable Press` (`GraceNote` or `Host`).
- `pressHitNote`, `extensionTarget`, `NoteDragHandler.getDragNote` and the capture order in `released` are deleted. `beginPress` only ends the band.

- `LineComponent.pressOwner` (`LineComponent.java:114`), written at four places of `pressed` (`:615`, `:626`, `:636`,
  `:640`) and read by `clicked` (`:420`).
- `LineComponent.pressHitNote` (`:112`), written at the release from `NoteDragHandler.getDragNote()` before
  `NoteDragHandler.end()` (`:684`, `:690`), and read by `editLyricOnDoubleClickedElement` (`:527`). The note is known
  at the press: `NoteDragHandler.handlePress` opens a drag only on the note of the `pressHit` that `pressed` gives it
  (`NoteDragHandler.java:154`, `:181`; `LineComponent.java:667`). `ide_find_references` on
  `NoteDragHandler#getDragNote` answers one caller, `LineComponent.released`.
- `LineSelectionHandler.extensionTarget` (`LineSelectionHandler.java:75`), cleared by `beginPress` (`:206`), written
  by `handlePress` (`:230`) and read by `handleClick` (`:345`).

A drag is refused with Shift down (`NoteDragHandler.java:150`) and an extension needs Shift (`LineSelectionHandler.java:223`),
and both happen only in a press that `pressed` marks `ORDINARY`. So the three fields hold one of six cases, and the
other combinations are kept away by the order of statements.

`PressOwner` has four values. `GraceEntry.mousePressed` (`ui/edit/GraceEntry.java:271`–`:297`) answers only
`GRACE_NOTE`, `HOST` or null. `InsertionPointMode` names `PLACEMENT` in a Javadoc only (`ui/edit/InsertionPointMode.java:220`).

**Structure A — one sealed value.** `PressOwner` becomes a sealed interface `Press` in this package, with the records
`GraceNote`, `Host`, `Placement`, `Ordinary`, `Extension(StaffElement target)` and `NoteDrag(NoteElement note)`.

- `LineComponent` holds one field of it. `pressed` assigns it once on each path, and `clicked` switches over it.
- `GraceEntry.mousePressed` answers a `@Nullable Press` (`GraceNote` or `Host`).
  `LineSelectionHandler.handlePress` answers `Extension` or `Ordinary`, and `handleClick` takes the press.
  `pressed` makes `NoteDrag` from `pressHit` when `NoteDragHandler.handlePress` answers true.
- `pressHitNote`, `extensionTarget` and `NoteDragHandler.getDragNote` are deleted, and `released` has no order to
  keep. `beginPress` only ends the band.
- Con: when something other than the release ends the drag — `NoteDragHandler.endIfReleaseWasLost`
  (`NoteDragHandler.java:203`) or `ScoreView.finishPendingEntry` — the release now finds no drag, so
  `pressHitNote` is null and a double-click falls back to the target under the click (`LineComponent.java:527`–`:531`).
  With A the click still names the pressed note.
- Con: the extension is decided and used by `LineSelectionHandler` alone today (`:230`, `:345`). With A its target
  leaves the handler and comes back as an argument of `handleClick`.

**Structure B — keep the fields, and take the note at the press.** `pressOwner` and `extensionTarget` stay.
`pressed` sets `pressHitNote` from `pressHit` when the drag handler takes the press, and clears it at its head.
`getDragNote` and the order in `released` are deleted.

- Con: the same first con as A.
- Con: the six cases stay three fields with five places that reset them (`LineComponent.java:615`, `:626`, `:636`,
  `:640`; `LineSelectionHandler.java:206`), and a new early return in `pressed` must still come after `beginPress`.

**Structure C — as it is.** Con: `released` is correct only while `getDragNote()` is read before `end()`
(`LineComponent.java:682`–`:690`), and nothing but the comment keeps that order.

Leaning to A. The first con is a difference only for a click whose drag was ended by a lost release or by
`finishPendingEntry`, and there the pressed note is the better answer than a second hit test, by the reason that the
comment at `LineComponent.java:522` gives for the field.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 1. No member of the three types is dead

`ide_find_references` answers at least one production caller for each member that is not private:

- `LineComponent`: `getSelectionHandler` 2 (`NoteDragHandler.java:121`, `:162`); `getLayoutResult` 3
  (`LineSelectionHandler.java:453`, `PreviewElementManager.java:341`, `ui/edit/GraceEntry.java:109`);
  `getLyricMeasurement` 1 (`PreviewElementInserter.java:260`); `buildInvariants` 2 (`PreviewElementOverlay.java:148`,
  `GraceGlissandoPreviewOverlay.java:65`); `getStaffTopYSs` 1 and `getStaffBottomYSs` 1 (`LineRenderer.java:309`,
  `:310`); `getPlayingNote` 1 (`LineRenderer.java:105`); `getSelectionBand` 1 (`LineRenderer.java:278`);
  `isPreviewPlacedHere` 1 (`LineSelectionHandler.java:297`); `getLineIndex` 3; `requireHitRegistry` 1
  (`LineSelectionHandler.java:106`); `getMiddleLine` 7; `revealLintMark` 1 (`LintCallout.java:65`);
  `isPendingCancelElement`, `isPendingConnectElement`, `hasPendingConnect` 1 each (`LineRenderer.java:184`, `:208`,
  `:201`); `drawnLayoutResult` 1 (`LineRenderer.java:111`); `refusesPreviewAt` 1 (`PreviewElementManager.java:446`);
  `setPlayingNote` 1 (`ui/component/ScoreView.java:598`); `setEnteringLyricMark` 1 (`StaffPanel.java:114`).
- `LineSelectionHandler`: `selectElementAtIndex` 2, `selectAndPlayElement(int)` 2, `playSelectionFeedback` 3,
  `layoutXSs` 3, `hitTestViewPoint` 4, `isWithinHeaderX` 1, `lintMarkHit` 1, `isDragging` 1, `isSelectionActive` 4.
  `beginPress`, `handlePress`, `handleEditModePress`, `handleDrag`, `handleClick`, `endBand`, `lintMarkAt` and
  `getSelectionBand` are called in `LineComponent.java` (`:609`, `:672`, `:660`, `:405`, `:488`, `:678`, `:727`,
  `:902`).
- `LineRenderer`: `render`, `renderSelectionBand` and `buildInvariants` are called in `LineComponent.java` (`:297`,
  `:302`, `:890`).

### 2. `LineRenderer` stays a type of its own, with no interface

It is the paint of one line, it holds no state but the component (`LineRenderer.java:71`), and it writes none. Nothing
varies: one class paints every line. The other structure, to dissolve it into `LineComponent`, is ruled out because
`buildInvariants` (`LineRenderer.java:95`) is the one place that joins the highlights, the middle line and the drawn
layout for a paint, and two overlays outside a paint of the line read it (`PreviewElementOverlay.java:148`,
`GraceGlissandoPreviewOverlay.java:65`); inside `LineComponent` it would sit beside `requireLayoutResult`, the layout
that a paint must not read in place of `drawnLayoutResult` (`LineComponent.java:836`).

### 3. `CommittedLayout`, `DisplacedLayout` and `PointerMark` get no common type

Each is a value that answers only for the inputs it was made from. A generic stored-answer type is ruled out, because
the three compare different things in different ways: `CommittedLayout` is dropped by assignment of null (`:212`,
`:246`), `DisplacedLayout` compares the committed layout by identity and the displacement by `equals` (`:850`–`:852`),
and `PointerMark` compares a point by `equals` and three instances by identity (`:745`–`:749`). A common type would
need a predicate for each, which is the code that is there now.

### 4. `BandState` stays a private sealed interface of `LineSelectionHandler`

`None`, `Armed` and `Dragging` (`LineSelectionHandler.java:59`–`:67`) are the three states of the rubber band, and no
field beside it repeats one. `LineRenderer` reads the band through `SweepRange.Band`, not the state.

### 5. `LineSelectionHandler` stays one type for the press and the band

**Decision:** `LineSelectionHandler` stays one type. A split into a type for the band and one for the press on a target
is ruled out: the band is already one sealed value, `BandState`, and its transitions end in the same writes to
`SelectionCoordinator` and the same `selectionChanged()` as the press (`selectSweptColumns`, `endBand`). A band type
would be a second writer of the selection for the same line and the same gesture, with no state of its own beyond that
field. `guides/subsystems/selection.md` lists the handler as the one member for it.

### 6. `SelectionDragTracker` and `PressOwner` are not of this target, and are read as they are

**Decision:** `SelectionDragTracker` is read as it is, and `PressOwner` is replaced by `Press`, by decision 2.

`SelectionDragTracker` belongs to *Selection* (`guides/subsystems/selection.md`). It calls only `endBand`
(`SelectionDragTracker.java:49`).
