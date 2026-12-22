# Findings 2: Class design of row 18d, Hit vocabulary

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### The registry answers a point with a target, and `HitRegion` stays inside it

**Decision:** `hitTest` is the one point query. The search of `hitRegion` moves into it. `HitRegion`
and `Builder` stay: the registry needs the pair of shape and target, and without `Builder`,
`HitRegionBuilder` would construct `HitRegion`.

**Structure.** `HitRegistry` has one public point query, `hitTest`, which returns the
`@Nullable HitTarget`. `hitRegion` becomes private. `LineSelectionHandler.hitRegionAtViewPoint`
goes, `hitTestViewPoint` calls `hitTest`, `lintMarkAt` takes a `@Nullable HitTarget`, and
`LineComponent.PointerHit` holds a `@Nullable HitTarget`.

**Evidence.**

- `HitRegistry.hitTest` (`HitRegistry.java:55`) has no caller. `ide_find_references` on
  `songscribe.hit.HitRegistry#hitTest`, scope `project_files`, answered one usage: the `{@link}`
  in the Javadoc of `hitRegion` (`HitRegistry.java:66`).
- `hitRegion` has one caller outside the class, `LineSelectionHandler.java:130`
  (`ide_find_references` on `HitRegistry#hitRegion`: that site and `HitRegistry.java:56`).
- Every production reader of the returned region reads only its target. `ide_find_references` on
  `HitRegion#target` answered `LineSelectionHandler.java:124,196`, `LineComponent.java:466` and
  `HitRegistry.java:62`. `ide_find_references` on `HitRegion#shapeSs` answered
  `HitRegistry.java:74` and the e2e `HitRegionDriver.java:94`, and on `HitRegion#priority`
  answered `HitRegistry.java:99,100`.

**Con that rules out the other structure.** *Delete `hitTest` and keep `hitRegion` public.*
`LineSelectionHandler.java:124,196` and `LineComponent.java:466` each unwrap `.target()`, and
`LineComponent.PointerHit` (`LineComponent.java:828`) holds a shape that no production code reads.

### `Builder.build` has a branch no caller reaches

**Structure.** `HitRegistry.Builder.build` returns `new HitRegistry(List.copyOf(regions))`. The
`regions.isEmpty()` branch (`HitRegistry.java:119-121`) goes.

**Evidence.** `ide_find_references` on `HitRegistry#builder` answered one site,
`HitRegionBuilder.java:69`. `HitRegionBuilder.build` calls `addStaffLine` on every path, and
`addStaffLine` adds a region with no condition (`HitRegionBuilder.java:268`). Nothing compares a
registry with `EMPTY`: `ide_find_references` on `HitRegistry` answered `LayoutResult.java:113`
as the only code that names `EMPTY`.

**What stays.** `HitRegistry.EMPTY` stays until 18m, because `LayoutResult.java:113` reads it.

### `HitTarget` owns which kind a note's slide is

**Decision:** a static factory on `HitTarget` takes the note and returns its slide target. Every
producer calls it, the test producers `HitRegionDriver.java:59` and `HitTargetLivenessTest.java:170`
included. Both records name their component `note`. Step 3 closes `new HitTarget.Slide(graceNote)`.

**Structure.** `Slide` and `GraceGlissando` stay two kinds. The invariant that the note of a
`Slide` is not a grace note, and that the note of a `GraceGlissando` is one, has no owner today.
Its owner is `HitTarget`: the choice between the two kinds is made in `hit`, and every producer
of a slide target gets it there. `HitRegionBuilder.slideTarget` (`HitRegionBuilder.java:438-444`)
goes, and `SlideRenderer.determineSlideColor` asks for the target of its note in the same way.
Both records name their component `note`, as `Articulation` does.

**Evidence.**

- The choice is in the layout builder: `HitRegionBuilder.java:439` tests
  `note.getType().isGraceNote()`.
- `SlideRenderer.java:147` builds `new HitTarget.Slide(note)` for every note with a slide, a grace
  note included, so a `Slide` exists that the registry never holds.
- `SelectionCoordinator.select` takes any `Selectable` (`SelectionCoordinator.java:182`), and
  `ScoreViewController.deleteSelectedTarget` removes the slide of any `Slide`
  (`ScoreViewController.java:700-711`). The user is told that a grace note's glissando cannot be
  selected (`LineSelectionHandler.java:346-353`, `strings.properties:692`).

**Con that rules out the other structure.** *One kind, `Slide`, with the refusal as a test in
`handlePress`.* `Selection.Target` could then hold a grace note's glissando, and
`ScoreViewController.java:700` would delete it. `Selectable` excludes it today, as
`Selection.java:51-54` states.

### A place-named target asks the line whether it holds the element

**Structure.** The four place-named kinds test `line.contains(element)` in `isLiveOn`.

**Evidence.** `HitTarget.java:77,90,156,177` each write `x.getParentLine() == line`.
`Line.contains` is that expression (`Line.contains`: `return element.getParentLine() == this`),
and `SelectionCoordinator.isSelected` already asks it (`range.line().contains(element)`).

### `Selectable` and its liveness are one concept with the click target

**Structure.** `HitTarget` stays the one name of a thing on a staff line. The registry holds it,
`Selection.Target` stores its `Selectable` part, and a renderer builds one to ask whether what
it draws is the selection (`BeamGroupRenderer.java:98`, `TieRenderer.java:113`,
`HairpinRenderer.java:94`). `isLiveOn` stays on `Selectable`.

**Evidence.** `isLiveOn` reads `dom` only (`HitTarget.java:77-247`). Its one production caller is
`SelectionCoordinator.repairSelection` (`SelectionCoordinator.java:369`; `ide_find_references` on
`HitTarget.Selectable#isLiveOn`, scope `project_files`, answered that site and three in
`HitTargetLivenessTest`). `SelectionCoordinator.isSelectedTarget` compares a built target with
the stored one by `equals`.

**Con that rules out each other structure.**

- *A second hierarchy in `ui/selection` for what is selected.* Eleven kinds would each repeat the
  components of a `HitTarget` kind, with a conversion at `LineSelectionHandler.java:355-365` and
  at every renderer query. That is two types for one concept.
- *`isLiveOn` as a switch on `Selection.Target`.* Liveness is a function of the target and a
  `dom.Line`. The precondition of `HitTarget.Attachment.requireAttachment` (`HitTarget.java:181`) is
  liveness, so it would point outside `hit`.

### The five span kinds are not abstracted

**Structure.** `Hairpin`, `Ending`, `Beam`, `Trill` and `Tuplet` stay five records that share the
private `isRegisteredOn`.

**Con that rules out each other structure.**

- *One kind `Span(Span<?>)`.* The five have five priorities (`HitTarget.java:107,120,215,229,242`),
  so `priority()` would switch on the `dom` class. `LineSelectionHandler.handlePress` (`:357-365`),
  `SelectionCoordinator.isSelected` (`:276-304`) and `ScoreViewController.deleteSelectedTarget`
  (`:698-759`) each state that a new kind must fail to compile there. A sixth `dom.Span` class
  would be selected and shown selected with no decision at the first two. The five arms of
  `deleteSelectedTarget` would remain as a switch over the `dom` classes, because
  `OpNames.removeHairpinName` takes a `Hairpin`.
- *A sealed interface over the five.* No production site handles the five and only the five
  alike: `handlePress` treats every `Selectable` alike, and `deleteSelectedTarget` names each.
  Nothing would name the interface.

### The four place-named kinds are not abstracted

**Structure.** `Lyric`, `Slide`, `Articulation` and `Attachment` stay four records with no common
supertype below `Selectable`.

**Con that rules out the other structure.** *An interface with the element and its occupant.* The
four occupants have four types and four keys (`getLyricForScript(Script)`, `getSlide()`,
`findArticulation(ArticulationType)`, `findAttachment(AttachmentKind)`), so the occupant would be
an `Object`. The one site that reads an element from two kinds,
`LineSelectionHandler.markableElementOf` (`:265-278`), takes `Element`, which is not place-named,
and only the annotation of `Attachment`.

### `HitPriority` stays a type

**Structure.** `HitPriority` stays an enum, and each kind returns its constant from `priority()`.

**Evidence.** Fifteen kinds resolve on eleven ranks: `ARTICULATION`, `ATTACHMENT` and `TRILL` share
one, `ATTRIBUTION` and `SONG_TEMPO` another, and `Slide` and `GraceGlissando` share `SLIDE`
(`HitPriority.java`, `HitTarget.java:85,99`). The order rules are stated once, against the
constants (`HitPriority.java:23-32`).

**Con that rules out the other structure.** *An `int rank()` on each kind.* The rules that relate
the ranks (`HitPriority.java:28-31`) would have no place that holds all of them. Declaration order
cannot replace `rank`, because three constants share one rank and two share another.

### What a kind does when clicked is not on `HitTarget`

**Structure.** The response to a press, a double click or Delete stays a switch at the consumer.

**Evidence.** The responses are dialogs, edits and selection calls
(`LineSelectionHandler.java:342-370`, `LineComponent.java:643-670`,
`ScoreViewController.java:698-759`), and `hit` imports only `dom` (`hit/package-info.java`).

### The registry's point is one value

**Structure.** `HitRegistry`'s point query takes two adjacent `double` parameters,
`(xSs, layoutYSs)` (`HitRegistry.java:55,69`), which a caller can transpose. The owner of the
invariant is the parameter of that query: one point in layout space. Step 3 decides its form.

**Evidence.** The one caller passes `layoutXSs(viewPoint), layoutYSs(viewPoint)`
(`LineSelectionHandler.java:130`). `LineSelectionHandler.java:161` builds
`new Point2D.Double(layoutXSs(viewPoint), layoutYSs(viewPoint))`, the same pair. No project type for a
layout point exists.

### What stays

- **`@Nullable` on the point query.** A point can lie on no region
  (`LineSelectionHandler.handlePress`, `case null`).
- **`HitTarget.Tie.isLiveOn` differs from `isRegisteredOn`.** A `dom.Tie` is a value that nothing
  registers (`Tie.java`, class Javadoc), so its target cannot answer from the span registry.
- **`HitTarget.Tie.isDrawnOn`.** `SelectionCoordinator.java:279` reads it.
- **`HitTarget.Attachment.of`.** `HitRegionBuilder.java:189` and `PlacedAttachment.java:40` call
  it.
