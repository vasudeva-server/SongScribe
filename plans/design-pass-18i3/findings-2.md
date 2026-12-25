# Findings — Step 2, Class design — Span mark geometry (18i3)

## Decisions

### D1. The slope and the clearance of a tuplet bracket: one operation, or two with `BracketLine` between them

**Decision:** Structure A. One operation in `songscribe.layout`, on the extent of C1, takes the
obstacle list of C2 and returns a `Chord`: `xStartSs` is the anchor X, `xEndSs` the anchor X plus the
floored width, `yStartSs` the clearance Y of the left end, and `yEndSs` that Y plus the rise. The
slope and the clearance are private to it, each a method with its own name.
`StructuralStacker.BracketLine` is deleted. The stacker takes the X and the width of `Sloped` from the
extent, and the rise from the chord.

Today the stacker calls two operations in sequence, once each, and builds a record between them:

- `computeTupletSlopeDySs(nonRestColumns, widthSs, obstacleTopSs)`
  (`layout/stacking/StructuralStacker.java:305`) returns `dySs`;
- `new BracketLine(anchorXSs, widthSs, dySs, leftArmXSs, rightArmXSs)` (`:144`, declared `:218`);
- `computeTupletClearanceLeftYSs(nonRestColumns, bracketLine, obstacleTopSs, scriptObstacles)`
  (`:171`) returns the Y of the line's left end.

`ide_find_references` on `StructuralStacker#computeTupletSlopeDySs` answers one usage (`:125`), and on
`StructuralStacker#computeTupletClearanceLeftYSs` one usage (`:145`). No test calls either.

Both structures below are in `songscribe.layout`, on the types of C1 and C2. The move to `layout` is
settled (record, *Findings claimed*, 18i4).

**Structure A — one operation, and `BracketLine` dissolves.** One operation on the extent of C1 takes
the obstacles of C2 and returns the line that the bracket must stay above, as a `Chord`
(`layout/Chord.java`): from the anchor X to the end X of the run, with the clearance Y at the left end
and that Y plus the rise at the right end. The slope and the clearance are its private parts. The
stacker moves the chord outward by the margin and the height, reserves it
(`StructuralStacker.java:151-152` already builds a `Chord` from the same four numbers), and writes
`Sloped` from it. `BracketLine` is deleted, and with it the claimed finding of five adjacent `double`s.

- Pro: the rise and the clearance cannot disagree. No call site can hand the clearance a rise that
  was computed over another width or from other obstacles.
- Pro: `widthSs` is stated once. Today it goes to the slope at `:125` and again to `BracketLine` at
  `:144`, and the two must be the same value.
- Con: none found. No caller reads the rise without the clearance, or the clearance without the rise
  (the two queries above).

**Structure B — two operations, and `BracketLine` stays.** `BracketLine` moves to `layout` and becomes
`(BracketExtent extent, double dySs)`. The slope is an operation on the extent, and the clearance is
an operation on the `BracketLine`.

- Pro: each of the two algorithms has a name of its own in the API.
- Con: the canonical constructor of `BracketLine` accepts any `dySs` with any extent. The one
  production site (`StructuralStacker.java:144`) must pass the value that the slope returned for the
  same extent and the same obstacles, and the type does not hold that.
- Con: the two operations take the same obstacle list, and the call site must pass it twice
  (`:125` and `:146` today).

The lean is to A, because B keeps an invariant (the rise belongs to this extent and these obstacles)
as a convention of the one call site, and A has no con.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. A new type: the horizontal extent of a tuplet bracket

**Structure.** A record nested in `TupletGeometry`, `TupletGeometry.BracketExtent`, holds the
horizontal geometry of one tuplet's bracket on its line: the run that the slope is expressed over
(the anchor X, and the width floored at `MIN_SPAN_WIDTH_SS`), and the X of the two arm edges. One
producer builds it from the tuplet, the run and the columns of the two ends. Step 3 decides the form
of its components and places the producer.

- The stacker builds one extent in `stackTuplets`, in place of the locals `anchorXSs`, `widthSs`,
  `endXSs`, `leftArmXSs` and `rightArmXSs` (`StructuralStacker.java:121-122,131-133`).
- `TupletGeometry.BracketFrame` (`TupletGeometry.java:125`) holds the extent in place of its
  components `leftEdgeXSs` and `rightEdgeXSs`, and `BracketFrame.from` builds it through the same
  producer, from the X and the width of the layout.
- The statics `getSpanWidthSs`, `bracketLeftEdgeXSs` and `bracketRightEdgeXSs`
  (`TupletGeometry.java:152,109,117`) have no caller left but the producer.

**Evidence.** The concept has no type today, and four places hold a part of it: the five locals
above; components 1, 2, 4 and 5 of `BracketLine` (`StructuralStacker.java:218-219`); components 1
and 2 of `BracketFrame`; and the pair of calls that derives the arm edges, written twice
(`StructuralStacker.java:132-133` and `TupletGeometry.java:131-134`).

**Ruled out: no type, and the four values stay separate.** The operation of D1 would then take four
adjacent `double`s and the obstacles, which the signature rule of `.claude/rules/java.md` forbids,
and the arm edges would still be derived at two sites.

**What stays.** `BracketFrame.from(Tuplet, Sloped, LayoutResult)` stays. The entry in
`plans/design-pass-register/carry-forward.md` (*→ Pass 18m, and 18n*, "The tuplet's layout entry
stores its arm edges") removes it when `Sloped` holds the edges, and the form of `Sloped` is the
decision of pass 18m. `BracketExtent` is the type that entry stores.

### C2. A new type: what one note column presents to a tuplet bracket

**Structure.** A record nested in `TupletGeometry`, `TupletGeometry.NoteObstacle`, holds the column
of one spanned element that is not a rest, the top Y that the column presents, and its script
obstacles. `ScriptObstacle` (`StructuralStacker.java:276`) moves to `layout` unchanged, nested in
`TupletGeometry`. The stacker builds the list once for each tuplet, from
`collectNonRestSpannedColumns`, `rawObstacleTopSs` and `scriptObstacles`, which stay in the stacker
(record, *Findings claimed*, 18i4: "passes the obstacles in"). The operation of D1 takes the list.
The type owns the staff-top clamp that `columnTipTopSs` (`StructuralStacker.java:227-231`) applies
today: the top that an obstacle presents is never below the staff-top ceiling of C3. Step 3 decides
the form.

**Evidence.** The slope and the clearance take the columns as `List<ElementColumn>` and reach the
stacker through two function parameters, `ToDoubleFunction<? super ElementColumn> obstacleTopSs`
and `Function<? super ElementColumn, ? extends List<ScriptObstacle>> scriptObstacles`
(`StructuralStacker.java:171-175,305-308`). The one call site passes `this::rawObstacleTopSs` to
both (`:125,146`).

**Ruled out: the two function parameters stay.** The slope and the clearance agree on the top of a
column only when the call site hands both the same function. The comment at
`StructuralStacker.java:325-326` ("so the two never drift apart") states that rule, and no type
holds it. A list of values is read by both and cannot differ between them.

### C3. The two constants of the staff-top ceiling

**Structure.** `StructuralStacker.TUPLET_STAFF_PADDING_SS` (`StructuralStacker.java:66`) moves to
`engraving/TupletMetrics` as `STAFF_PADDING_SS`. The ceiling in `layout` reads
`-Staff.STAFF_HALF_SS` for the Y of the top staff line. `StackingUtils.STAFF_TOP_Y_SS` stays where
it is, for its three readers in `StackingUtils`.

**Evidence.**

- `TupletMetrics` holds the constants of the tuplet bracket that come from LilyPond
  (`engraving/TupletMetrics.java:24`, with `BRACKET_PADDING_SS` from `TupletBracket.padding`), and
  the Javadoc at `StructuralStacker.java:62-65` gives `TupletBracket.staff-padding` as the source of
  this one.
- `ide_find_references` on `StructuralStacker#TUPLET_STAFF_PADDING_SS`, in `src/**`, answers two
  usages, both in `columnTipTopSs` (`:225,229`).
- `StackingUtils.STAFF_TOP_Y_SS` is package-private in `layout.stacking`
  (`stacking/StackingUtils.java:45`), so code in `layout` cannot read it. Its value is
  `-StaffPosition.OUTERMOST_STAFF_LINE_SP * Staff.HALF_SPACE_SS` (`:42,45`), the Y of the top staff
  line. `layout` already writes that Y as `-Staff.STAFF_HALF_SS` (`layout/OpticalSpacing.java:164`).
- `ide_find_references` on `StackingUtils#STAFF_TOP_Y_SS`, in `src/**`, answers four usages: three
  in `StackingUtils` (`:57,90,98`) and `StructuralStacker.java:229`, which goes with the move.

**Ruled out: make `StackingUtils.STAFF_TOP_Y_SS` public and read it from `layout`.** `TupletGeometry`
would then import `songscribe.layout.stacking.StackingUtils`, a class that
`plans/design-pass-register/carry-forward.md` marks for pass 18n to redistribute, for a value that
`engraving/Staff` already gives.

### C4. `BracketRange.Bracket` is renamed `BracketRange.Slot`

**Structure.** The enum `BracketRange.Bracket` (`layout/BracketRange.java:31`), with `FIRST` and
`SECOND`, becomes `BracketRange.Slot`. Nothing else of it changes.

**Evidence.** The enum names which of the two brackets a `BracketRange` is, and a `BracketRange` is
the bracket. Every variable of the enum type is named `slot`: `EndingBracketGeometry.java:188,209,243`,
`EndingRenderer.java:61,69`, `BracketRange.java:46`. `EndingRenderer.java:69` reads
`drawBracket(BracketRange bracket, BracketRange.Bracket slot)`: the parameter named `bracket` is not a
`Bracket`.

**Ruled out: the name stays.** A reader of `BracketRange.Bracket` takes it for the bracket, which is
`BracketRange` (the signature at `EndingRenderer.java:69`).

### C5. `BracketRange.Pair` owns the horizontal ink of an ending

**Structure.** The owner of the rule "the ink of an ending reaches half a stroke past the path of its
first bracket at the left, and half a stroke past the path of its second bracket at the right" is
`BracketRange.Pair`, as one `Footprint` (record, *Findings claimed*, 18i5). Step 3 places the
operation and removes `EndingBracketGeometry.inkLeftXSs`.

**Evidence.** The rule is stated at `EndingBracketGeometry.java:200-202` for the left edge and at
`LayoutResult.java:632-635` (`Volta.widthSs`) for the right edge. Both take only the `Pair`.

### C6. `EndingBracketShape.Closure` owns whether a bracket is closed

**Structure.** The owner of the fact that the right end of a bracket has a leg or has none is the
enum `EndingBracketShape.Closure` (`shape/EndingBracketShape.java`, `OPEN` and `CLOSED`). Step 3
decides the form in `BracketRange`.

**Evidence.** `BracketRange` holds the fact as `boolean hasClosingStroke`
(`layout/BracketRange.java:29`), and `EndingRenderer.java:82-84` converts it to the enum.
`layout` already imports `songscribe.shape` (`layout/TieLayout.java:36`).

### C7. `EndingBracketGeometry` stays a class of statics, and `BracketRange.Pair` stays nested

**Structure.** No type is created for the ending. `EndingBracketGeometry` keeps the producer of the
`Pair` (`computeBracketRanges`, `:100`) and the constants of the bracket and its label. `Pair` stays
`BracketRange.Pair`.

**Reason.** The two concepts of the system each have one type: one bracket is `BracketRange`, and
the two brackets of an ending are `BracketRange.Pair`, which `LayoutResult.DecorationLayout.Volta`
stores (`LayoutResult.java:617`). The producer reads an `Ending`, a `Line` and the columns, and
`Ending` is a DOM type that cannot depend on `layout` (`EndingBracketGeometry.java:40-41`), so the
producer has no value type to go on. The operations that take only a `Pair` or a slot
(`computeCollisionRegions`, `inkLeftXSs`, `labelBoundsSs`) are placed at step 3.

### C8. `BracketLine` leaves `StructuralStacker`

**Structure.** `StructuralStacker.BracketLine` (`StructuralStacker.java:218`) does not stay in
`layout.stacking` in any form: D1 deletes it or moves it to `TupletGeometry`. The stacker keeps, of
the tuplet, `stackTuplets`, `collectNonRestSpannedColumns`, `rawObstacleTopSs` and `scriptObstacles`.

**Evidence.** Record, *Findings claimed*, 18i4: the tuplet system owns the slope and the clearance,
settled at the map of row 18i.

### C9. `TrillGeometry` stays a class of statics, with no type of its own

**Structure.** No type is created for the trill.

**Reason.** The whole geometry of a trill on a line is one `Footprint`
(`TrillGeometry.inkExtentSs`, `TrillGeometry.java:46`), and its layout entry is the general
`DecorationLayout` (`TrillRenderer.java:75`). No second value travels with the footprint. What
varies is whether the trill is on one note, which `TrillGeometry.isSingleNote` (`:42`) answers from
the `Trill` alone; step 3 places it.

### C10. No abstraction over the three geometry classes

**Structure.** `TrillGeometry`, `TupletGeometry` and `EndingBracketGeometry` get no common
interface and no common supertype.

**Reason.** No operation has the same signature in two of them. The trill gives a `Footprint` from
its two columns (`TrillGeometry.java:46`). The ending gives a `BracketRange.Pair` from the ending,
the line and a column function, and a `MarkRegions` from the pair
(`EndingBracketGeometry.java:100,184`). The tuplet gives a sloped line from its extent and its
obstacles (D1). The three have three callers that do not treat them alike:
`NoteAttachedStacker.stackSingleTrill` (`NoteAttachedStacker.java:544`),
`StructuralStacker.stackEndings` (`StructuralStacker.java:467-472`) and
`StructuralStacker.stackTuplets` (`:112`).

### C11. `TupletGeometry.Style` stays as it is

**Structure.** The enum `TupletGeometry.Style` (`TupletGeometry.java:53`), `BRACKETED` and
`NUMBER_ONLY`, is the one type of what varies in a tuplet's drawing. Nothing of it changes.

**Reason.** Its three readers switch or compare on it and hold no second statement of the mode:
`StructuralStacker.java:118-120`, `TupletRenderer.java:86,98,113`. The source of the mode is
`Tuplet.isNumberOnly` (`dom/Tuplet.java`), which `Style.from` converts once
(`TupletGeometry.java:57-59`).

### C12. No dead member

**Structure.** Nothing is deleted at this step.

**Evidence.** `ide_find_references` on each of the classes `songscribe.layout.TrillGeometry`,
`songscribe.layout.TupletGeometry`, `songscribe.layout.EndingBracketGeometry` and
`songscribe.layout.BracketRange` answers a production usage outside the declaration, or a usage by a
member of the target that has one, for every member:

- `TrillGeometry`: `glyphLeftXSs` (`NoteAttachedStacker.java:521`), `isSingleNote`
  (`TrillRenderer.java:91`), `inkExtentSs` (`NoteAttachedStacker.java:544`).
- `TupletGeometry`: `Style.from`, `heightSs`, `marginSs` (`StructuralStacker.java:118-120`),
  `TUPLET_FONT` (`TupletRenderer.java:92`), `TUPLET_NUMBER_INK_HEIGHT_SS` and `numberInkWidthSs`
  (`HitRegionBuilder.java:323,329`), `bracketLineOffsetSs` (`TupletGeometry.java:63,75,148`),
  `getSpanWidthSs` and the two edge statics (`StructuralStacker.java:122,132-133`), `BracketFrame`
  and its three methods (`HitRegionBuilder.java:294-327`, `TupletRenderer.java:66,89,118,136`).
- `EndingBracketGeometry`: the three public statics (`StructuralStacker.java:467,472,476`),
  `labelBoundsSs` (`EndingBracketGeometry.java:234`), the constants (`EndingRenderer.java:52,70,88,106,107`).
- `BracketRange`: `armEndXSs` (`EndingRenderer.java:81`), `Bracket.label` (`EndingRenderer.java:89`),
  `Pair.get` (`EndingRenderer.java:62`), `Pair.shiftedBy` (`LayoutResult.java`, `Volta.shiftedBy`).
- The tuplet members of `StructuralStacker`: the two queries of D1, and
  `ide_find_references` on `StructuralStacker#collectNonRestSpannedColumns`, one usage (`:124`).
