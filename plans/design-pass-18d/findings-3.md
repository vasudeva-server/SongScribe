# Findings 3: Unrepresentable states and placement in row 18d, Hit vocabulary

**Guards retired: 0.** The one guard of the system, the throw in `HitTarget.Attachment.requireAttachment`,
stays (*A live target's occupant is required in one place per kind*), and the hand-written throw at
`ScoreViewController.java:704` is consolidated into a second one beside it. `@Nullable` retired: 0.
Neither of the system's two `@Nullable` sites has a total form (*What stays*).

**Types introduced to carry an invariant the code now checks at runtime: 0.** *Slide and
GraceGlissando* reshapes two existing types, and checks nothing at runtime today. Decision *The
registry's point* adds one type under one of its three structures.

## Decisions

### What closes `new HitTarget.Slide(graceNote)` and `new HitTarget.GraceGlissando(ordinaryNote)`

**Decision:** structure B for `Slide`. `GraceGlissando` is a record with no component, because
nothing reads its note, so it cannot hold a note of the wrong kind. The two cons of B do not hold: no element class overrides `equals`, so a
written `equals` compares the note as the record does, and `case HitTarget.Slide slideTarget` still
compiles.

**Question.** `HitTarget.ofSlide` (`HitTarget.java:82`) is the only producer in production and test
(`ide_find_references` on `HitTarget#ofSlide`: `HitRegionBuilder.java:138`,
`SlideRenderer.java:147`, `HitRegionDriver.java:60`, `HitTargetLivenessTest.java:170`). The two
records have public canonical constructors, so `new HitTarget.Slide(graceNote)` compiles. A
`Slide` of a grace note is a target `Selection.Target` can hold, and
`ScoreViewController.deleteSelectedTarget` would then delete a glissando that the user is told
cannot be selected (`LineSelectionHandler.java:346-353`).

**Structure A: a compact constructor that throws.** `Slide` throws when
`note.getType().isGraceNote()`, `GraceGlissando` throws when it is not.

- Pro: both stay records, so the deconstruction patterns (`ScoreViewController.java:700`,
  `DecorationDeleteUndoTest.java:116`) and the generated `equals` that
  `SelectionCoordinator.isSelectedTarget` (`SelectionCoordinator.java:319-320`) relies on stay.
- Con: it is a guard that no caller can reach: `ofSlide` is the only producer, so the throw rejects
  nothing that any code produces, which `design.md` (*Guards*) says must not go in when the producer
  can be prevented. B prevents it. It also leaves `new HitTarget.Slide(graceNote)` compiling, so
  the first producer to build one fails at run time, on the click of a grace note.

**Structure B: two final classes with a private constructor.** `Slide` and `GraceGlissando`
become `public static final class`es of `HitTarget`, each with a private constructor and the
accessor `note()`. `ofSlide` is the only code that can build either (the interface's static method
is a nest-mate of its nested classes). Each class writes `equals` and `hashCode` on `note`.

- Pro: no instance of the wrong kind can exist, so no guard and no test of one is written, and
  `Slide.isLiveOn` can rely on the kind (see *`Slide.isLiveOn` needs no grace-note test*).
- Con: a record's generated `equals` and `hashCode` are lost, and `isSelectedTarget`
  (`SelectionCoordinator.java:319-320`) and the record `Selection.Target` compare targets with them,
  so the two hand-written pairs decide whether a selected slide is shown selected. The deconstruction
  pattern `case HitTarget.Slide(var slideElement)` (`ScoreViewController.java:700`) no longer compiles.

**Structure C: one component type per kind.** Not available: a grace note is a `NoteElement`
whose `ElementType` is a grace type (`NoteElement.newGraceQuaver`, `NoteElement.java:66`). No dom
type separates the two, and a new one is a design of `dom`, outside this row.

**Rejected before the question.** *One kind with the refusal as a test in `handlePress`*: ruled out
in `findings-2.md`.

### The registry's point

**Decision:** `hitTest(Point2D.Double pointSs)`. A `java.awt.Point` is not a `Point2D.Double`, so a
point in view pixels does not compile, and `Shape` and `Rectangle2D` both take the point as it is.
One private method of `LineSelectionHandler` builds it for both of its hit tests.

**Question.** `HitRegistry.hitTest(double xSs, double layoutYSs)` (`HitRegistry.java:55`) takes two
adjacent `double`s, which a call site can transpose, and `java.md` (*Signature Rules for
Contracts*) requires a parameter object for that. The one caller
(`LineSelectionHandler.java:118`) passes `layoutXSs(viewPoint), layoutYSs(viewPoint)`, and
`LineSelectionHandler.java:149` builds the same pair into a `Point2D.Double` for the "?" test.
`ide_find_references` on `HitRegistry#hitTest` answered only `LineSelectionHandler.java:118`.

**Structure P: `java.awt.geom.Point2D`.** `hitTest(Point2D pointSs)`, which calls
`shape.contains(pointSs)`. `LineSelectionHandler` gets one method that builds the layout point from
a view point, and `hitTestViewPoint` and `hitTestMissingLyricViewPoint` both call it.

- Pro: no new type. The "?" test already passes a `Point2D` to `Rectangle2D.contains`
  (`LineSelectionHandler.java:157`), so the pair at `:149` is deleted instead of repeated.
- Con: the parameter `viewPoint` of `hitTestViewPoint(Point viewPoint)` is a `java.awt.Point`, which
  is a `Point2D`. `registry.hitTest(viewPoint)` compiles and tests view pixels against staff-space
  shapes, and finds the wrong target or none.

**Structure R: a record `LayoutPoint(double xSs, double layoutYSs)` in `hit`.** The one producer
in `LineSelectionHandler` builds it from a view point.

- Pro: a view `Point` cannot be passed, and the two components name the space (X in line-local
  staff spaces, Y relative to the midline) that `HitRegistry`'s Javadoc states in prose.
- Con: the "?" test calls `Rectangle2D.contains(Point2D)`, so `hitTestMissingLyricViewPoint` must
  unwrap (`contains(point.xSs(), point.layoutYSs())`, `LineSelectionHandler.java:157`) or build a
  `Point2D` from it, which re-creates the pair. The single construction site still takes two
  adjacent `double`s, so transposition there is not closed either.

**Structure K: keep the two `double`s.** Ruled out: `java.md` requires a record parameter object for
two adjacent parameters of one type that a call site can transpose, and `LineSelectionHandler.java:118`
is that call site.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### The type of an element is final

**Decision:** `StaffElement.type` becomes `final`, and `copyStateFrom` does not write it. Its
precondition becomes "a source of this element's own type".

**Evidence.** Each source of `copyStateFrom` has the type of its target: a `clone()` builds its copy
with the element's own type, and a replay passes a clone of the same element
(`MutationReplayer.java:112`). The three test callers do the same.

**Con that rules out the other structure.** *Leave the write.* An ordinary note could then become a
grace note in place, and a `HitTarget.Slide` that holds it would be of the wrong kind.

### `Slide.isLiveOn` needs no grace-note test

**Structure.** `Slide.isLiveOn` stays `line.contains(note) && note.getSlide() != null`
(`HitTarget.java:99-101`). A replayed modification cannot turn the note of a selected `Slide` into
a grace note, so `isLiveOn` has no grace-note case to answer.

**Evidence.**

- `StaffElement.type` is written in two places: the constructor (`StaffElement.java:62`) and
  `copyStateFrom` (`StaffElement.java:141`). Source text search `type = ` over `songscribe/dom`
  answered those two for this field.
- `copyStateFrom` has one production caller that takes a source of another element:
  `MutationReplayer.restoreElementState` (`MutationReplayer.java:112`), whose source is
  `modification.afterElement()`. The other five production callers are `clone()` of the five
  element classes, whose copy is built with `new NoteElement(getType())` and the like
  (`NoteElement.java:416-417`). `ide_find_references` on `StaffElement#copyStateFrom` answered
  those six and test callers. `NoteElement.clone` builds its copy with `new NoteElement(getType())`,
  so the type is the element's own.
- `afterElement` is a clone of the element it modifies, taken by `ElementModification.begin` and
  `Pending.finish` (`ElementModification.java`, class Javadoc), and the writes between them are the
  `ElementWrite` subclasses, none of which writes the type (`SetSlide`, `RemoveSlide`, `SetStem`,
  `SetStaffPosition`, `Choose`, `Adopt`, `PutArticulation`, `RemoveArticulation`,
  `ClearArticulations`, `CopyArticulations`, `SetDots`, `SetKey`, `SetUserXOffset`,
  `PutAttachment`, `RemoveAttachment`, `PutLyric`, `RemoveLyric`: `jet_brains_find_symbol` on
  `ElementWrite`, depth 1). `ElementField` has no member for the type.
- A change of type builds a new element (`StaffElement.convertedFrom`, `StaffElement.java:96-100`)
  and is recorded as an `ElementReplacement` (`MutationReplayer.java:~107`). The old note is then in
  no line, so `line.contains(note)` answers false; an undo puts back that same old note, with its
  old type.

**Con that rules out the other structure.** *A grace-note test in `Slide.isLiveOn`.* It is a branch
that no replay reaches, and which structure of the first decision is chosen does not change that.

### `HitTarget.Tie` asks the tie whether it is stored, and the line whether it draws it

Two moves, each its own entry.

#### `dom.Tie` answers whether its anchor stores it

**Structure.** `dom.Tie` gets `isTied()`: `equals(anchor.tie())`, with the contract that the anchor
is tied and its tie ends on this end. `HitTarget.Tie.isLiveOn` calls `tie.isTied()`.

**Owner.** `dom.Tie`: the operation is a function of the tie's value and its anchor, which the tie
holds, and `Tie`'s Javadoc says that a pair of notes is a `Tie` "whether or not the note is tied",
so the answer is a property of the value that the type has no name for.

**Evidence.** `tie.equals(tie.anchor().tie())` (`HitTarget.java:217`) reads `dom` only. Source text
search `anchor().tie()` answered that line and a Javadoc (`NoteElement.java:228`): no other reader.

**Con that rules out the other structure.** *Leave the expression in `hit`.* A second reader of
"is this tie still stored" would have to copy a rule about `NoteElement.tie()` and `Tie.equals`
that `dom` owns.

#### `Line` answers whether it draws a tie

**Structure.** `Line` gets `draws(Tie)`: whether the line holds the anchor or the end of the tie.
`Line.placementOf` becomes `draws(tie) ? placement(tie) : null`.
`HitTarget.Tie.isDrawnOn` is deleted. `HitTarget.Tie.isLiveOn` ends in `line.draws(tie)`, and
`SelectionCoordinator.isSelected` (`SelectionCoordinator.java:279`) calls `line.draws(tieTarget.tie())`.

**Owner.** `Line`: it owns `contains` and the rule of which line draws which part of a tie
(`Line.placementOf`, `Line.java:856-858`).

**Evidence.** `ide_find_references` on `HitTarget.Tie#isDrawnOn` answered two sites:
`HitTarget.java:217` and `SelectionCoordinator.java:279`. The condition
`contains(tie.anchor()) || contains(tie.end())` is written once, in `Line.placementOf`
(`ide_search_text` `contains(tie.anchor())`). `HitTarget.Tie.isDrawnOn` builds a `TiePlacement`
(`Line.java:placement`: two `getElementIndex` lookups and an `ElementRange`) to answer a boolean,
and `SelectionCoordinator.isSelected` is the question a tie renderer asks (`TieRenderer.java:113`).

**Con that rules out each other structure.**

- *`Tie.isHeldBy(Line)`.* `Line.placementOf` (`Line.java:856`) would have to call it, so the one rule
  of where a tie is drawn would be split between `Tie`, which holds the predicate, and `Line`, which
  holds the placement built from it.
- *Keep `isDrawnOn` and its `placementOf` call.* It allocates a placement and looks up two indices on
  each selection query of a tie, for a boolean that `Line` answers from two `contains`.

### A live target's occupant is required in one place per kind

**Structure.** `HitTarget.Slide` gets `requireSlide()`, returning the `songscribe.dom.Slide` of its
note and throwing `RuntimeError.exit` when there is none, as `Attachment.requireAttachment` does.
`ScoreViewController.deleteSelectedTarget` calls it, and the hand-written throw at
`ScoreViewController.java:704-706` goes. `Attachment.requireAttachment` stays. `Articulation` and
`Lyric` get no such method.

**Evidence.**

- Both throws state the same precondition, that the target is live. `deleteSelectedTarget` states it
  (`ScoreViewController.java:696`, `@param target live on {@code line}`) and `delete` reaches it
  through `getSelectedTarget`, which `SelectionCoordinator.repairSelection` keeps live
  (`SelectionCoordinator.java:369`). No caller reaches either throw. `ide_find_references` on
  `requireAttachment` answered `ScoreViewController.java:765` and `AttachmentDialogController.java:127`,
  each documented to take a live target (`AttachmentDialogController.java:119`).
- The throw stays because the type of the occupant is `@Nullable`
  (`NoteElement.getSlide`, `StaffElement.findAttachment`) and `null-handling.md` says to throw
  `RuntimeError.exit` on an impossible state, so the compiler needs the one throw per kind.
- The articulation arm (`ScoreViewController.java:739-745`) needs no occupant: it names the
  articulation by `type`. The lyric arm is `handleDelete`'s own branch (`ScoreViewController.java:625-637`)
  and reaches no throw.

**Con that rules out the other structures.**

- *Leave the hand-written throw.* It words the precondition a second time (`"A selected slide's
  element has no slide"` against `"a live attachment target names no attachment: " + this`), and the
  consumer carries the `RuntimeError` import for a rule that `hit` states.
- *Delete both throws.* NullAway rejects passing the `@Nullable` result of `getSlide` to
  `OpNames.removeSlideName(Slide)` (`ScoreViewController.java:709`) and of `findAttachment` to
  `removeAttachmentName` (`:769`).

### `hit` keeps its import of `RuntimeError`

**Structure.** `HitTarget` keeps `import songscribe.error.RuntimeError` (`HitTarget.java:30`) for
`requireAttachment` and `requireSlide`.

**Evidence.** `RuntimeError.exit` is the throw `null-handling.md` names for an impossible state,
and a throw there stays on the same rule as the one at `HitTarget.java:200`.

**Con that rules out the other structure.** *Move both throws to the consumers.* The two kinds'
preconditions would be written in `ScoreViewController` and `AttachmentDialogController` and nowhere
in `hit`, which is the duplication that the entry above removes. `hit/package-info.java:5` ("depends
only on `songscribe.dom`") is wrong by this import; step 4 corrects the sentence.

### What stays

- **`@Nullable` on `HitRegistry.hitTest`.** A point can lie on no region, and `handlePress` has
  `case null`. It is honestly partial (`design.md`, *`@Nullable` is a design flag*).
- **`HitRegistry.hitTest` has no other `@Nullable`.** The local `best` is not annotated.
- **`HitTarget.Attachment.requireAttachment`'s throw**, for the reason above.
- **`StaffLine.isLiveOn` returns `true`.** It is an answer, not a guard: a staff line has no
  occupant that can leave it.
- **The `line.contains(x) && x.getY() != null` of `Lyric`, `Slide`, `Articulation` and `Attachment`.**
  Each is liveness over state that changes between edits, which no type can carry.
- **`HitPriority(int rank)`.** The enum is closed; the int is an order and three constants share one
  value (`findings-2.md`, *`HitPriority` stays a type*).
- **`HitRegistry.EMPTY`**: stays until 18m, as `findings-2.md` records.
- **No `*Utils` or `*Helper` in `hit`.** The package holds `HitPriority`, `HitRegion`, `HitRegistry`
  and `HitTarget`, and `package-info`.
