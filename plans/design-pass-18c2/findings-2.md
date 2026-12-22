# Design pass 18c2, step 2 — class design findings

Paths are under `src/main/java/songscribe/` unless they start with another root.

## Decisions

### D1. Which type holds a note's note-local horizontal extent

**Decision:** Structure C. The advisor agrees. One effect of the shared left edge: a grace accidental
reserves only the width that is drawn.

The extent is the notehead, its accidental and its dots (claimed finding 3). Two places compute it
today:

- `layout/NoteColumnGeometry.glissandoAttachExtentSs` (`NoteColumnGeometry.java:39-60`): left is the
  lesser of the notehead box's left (`:46`) and `AccidentalGeometry.getAccidentalStartXSs` (`:51-57`);
  right is `DotGeometry.dotsRightExtentSs` over `noteType.getElementWidthSs()` (`:48-49`). Its one
  caller is `layout/SlideGeometry.java:88`.
- `layout/ElementColumnBuilder.calculateLeftExtentSs` (`ElementColumnBuilder.java:184-194`): left is
  0 less the accidental's width and `ACCIDENTAL_PADDING_SS`; and `calculateRightExtentInternal`
  (`:228-238`) passes the same `getElementWidthSs()` base to `DotGeometry.dotsRightExtentSs`, then adds
  the flag and the fall.

The two left edges already differ: the head's left is `bbox.leftSs()` in one and `0` in the other, and
the grace padding differs (recorded for step 3). Confirmation C4 deletes
`NoteColumnGeometry.extentSs`, so the stem is no part of this decision.

**Structure A — a record built once.** A top-level record in `layout`, for example
`NoteInkExtent(leftSs, headRightSs, dotsRightSs)`, with one factory from `(NoteElement, Beaming)`.
`NoteColumnGeometry` and `ColumnExtent` dissolve into it. `ElementColumnBuilder` reads `leftSs`,
and `headRightSs` or `dotsRightSs`, and adds the flag and the fall; `SlideGeometry.noteContextAt` reads
`leftSs` and `dotsRightSs`.

- Pro: the left edge and the head-right base are each written once.
- Con: the factory needs a `Beaming` (the dots clear an unbeamed flag, `DotGeometry.java:29-35`), and
  a caller of the left edge has none: `ui/edit/GraceModeManager.java:177` calls
  `ElementColumnBuilder.calculateLeftExtentSs(previewElement)` with a note alone, so it would pass a
  `Beaming` that the answer does not depend on.

**Structure B — no shared holder; each mark's type gives its own edge.** `NoteColumnGeometry` stays as
the slide's combiner. `ElementColumnBuilder.calculateLeftExtentSs` calls
`AccidentalGeometry.getAccidentalStartXSs` in place of its own arithmetic.

- Pro: nothing is built to read one edge.
- Con: "the left edge is the lesser of the head's left and the accidental's start" stays written in
  `ElementColumnBuilder.java:184-194` and in `NoteColumnGeometry.java:46-57`, and the two can differ
  again, as `:46` (`bbox.leftSs()`) and `ElementColumnBuilder.java:186` (`0.0`) do today.

**Structure C — the parts are functions on the note geometry types; no record.** `NoteGeometry` gets
the left edge of a note's ink (head and accidental) as a function of the note alone.
`DotGeometry.dotsRightExtentSs` loses its `baseRightSs` parameter and answers over the head's right
edge itself, since both callers pass `noteType.getElementWidthSs()` (`NoteColumnGeometry.java:49`,
`ElementColumnBuilder.java:238`). `ElementColumnBuilder.calculateLeftExtentSs` and
`SlideGeometry.noteContextAt` both read those two functions. `NoteColumnGeometry` and `ColumnExtent`
are deleted: with `extentSs` gone (C4), what is left of the class is one pairing of two parts for one
caller. `NoteGeometry.LedgerExtentSs` is then the only note-local X interval in the system.
`guides/subsystems/line-layout.md:15` loses its `NoteColumnGeometry` line.

- Pro: each part is written once, and a caller asks for a part with exactly what it depends on (the
  left edge with a note, the dots with a note and a `Beaming`).
- Con: none found. The settled text of claimed finding 3 ("the shared type gives parts, not two
  totals") is met by `NoteGeometry` and `DotGeometry` as the holders.

Lean: C, because A's con is a real call site and C has the same single definition of each part
without it. It is listed as a decision because claimed finding 3 says "the shared type", which reads
as A.

## Confirmations

**Decision:** Confirmed as written, except the entries with their own line.

### C1. `ElementSeat` dissolves into `StaffElement.seatSp()`

**Decision:** As written. The con that rules out the switch is placement: the seat is the element's own
value. The compiler already forces each new subtype into the switch.

**Structure.** `StaffElement` declares `seatSp()`, and every element answers it: `NoteElement` with
its staff position, `RestElement` and `BreathMarkElement` as they do now, `BarElement` and
`KeyChangeElement` with the middle line. `ElementSeat` is deleted. The nine callers of
`ElementSeat.seatSp` and the three of `ElementSeat.seatSs` call `element.seatSp()` and
`element.seatSp().toSs()`. `guides/subsystems/line-layout.md` loses its `ElementSeat` line. Step 3
decides where in the hierarchy the bar's and the key change's answer sits.

**Evidence.** `layout/ElementSeat.java:39-46` is a switch over the five subtypes;
`dom/RestElement.seatSp()` and `dom/BreathMarkElement.seatSp()` already return a `StaffPosition`.
`jet_brains_type_hierarchy` on `StaffElement` answers `NoteElement`, and `StructuralElement` with
`RestElement`, `BreathMarkElement`, `BarElement`, `KeyChangeElement`. `ide_find_references` on
`ElementSeat#seatSp` answers `ElementHitGeometry.java:55`, `StructuralStacker.java:347,348,483,545`,
`SystemStacker.java:152,189`, `PreviewElementManager.java:513` and `ElementSeat.java:49`; on
`#seatSs`, `ElementColumn.java:274` and `NoteAttachedStacker.java:263,292`.

**Ruled out.** Keeping the switch in `layout`: the seat is a function of the element's own value, two
subtypes already hold it, and the switch gives a second place where each new subtype is answered.

### C2. `StemGeometry.effectiveDirection` dissolves into `NoteElement.direction()`

**Structure.** `effectiveDirection` is deleted; each caller calls `note.direction()`. The Javadoc
links at `layout/ElementColumn.java:144`, `layout/ElementColumnBuilder.java:215` and `:266` name
`NoteElement#direction`.

**Evidence.** `StemGeometry.java:34-36` returns `UP` for a grace note and `note.direction()`
otherwise. `dom/NoteElement.direction()` returns `UP` for a grace note itself ("A grace note always
answers `UP`"). The two are one function. `ide_find_references` on `StemGeometry` shows the calls:
`NoteColumnGeometry.java:41,73`, `NoteGeometry.java:79`, `ElementColumn.java:151`,
`ElementColumnBuilder.java:228,278,296`, `ui/renderer/StaffElementRenderer.java:141,181,277`.
`LayoutEngine.java:470` already calls `element.direction()` for the same purpose.

### C3. `NoteGeometry.getNoteheadXOffsetSs` is deleted

**Structure.** The method is deleted and its three callers drop the term.

**Evidence.** `NoteGeometry.java:99-103` returns `0f` and reads neither parameter.
`ide_find_references` answers `NoteGeometry.java:80`, `NoteColumnGeometry.java:45` and
`ui/renderer/StaffElementRenderer.java:145`.

### C4. `NoteColumnGeometry.extentSs` is dead logic, and is deleted

**Decision:** Delete it. The guards do not "never fire": for an undotted full-size up stem,
`(1.18 - 0.12) + 0.12` exceeds 1.18 by 2.2e-16, which moves a fall by that much and nothing visible.

**Structure.** `extentSs` is deleted. `SlideGeometry.noteContextAt` (`SlideGeometry.java:89`) takes
the column's right edge from the same right edge as `glissRightXSs`, so
`SlideGeometry.NoteContext.columnRightXSs` is deleted too and `computeFallBoundsSs`
(`SlideGeometry.java:143`) reads `glissRightXSs`.

**Evidence.** `NoteColumnGeometry.java:69-71` states that its two guards (`:80-82`, `:84-86`) never
fire: a stem widens the extent only when it protrudes past the notehead's box, "which no Bravura
notehead does". For an up stem the stem's right edge is the `stemUpSE` anchor X
(`StemGeometry.java:98`), and the right edge it is compared with is at least
`getElementWidthSs()`; for a down stem the stem's left edge is the `stemDownNW` anchor X, compared
with `bbox.leftSs()`. `smufl/StemmedNotehead` has two constants, `BLACK` and `HALF`, and the font is
fixed, so no caller can supply a note for which a guard fires. The method therefore returns its
argument. `ide_find_references` on `NoteContext#columnRightXSs` answers `SlideGeometry.java:68` and
`:143` only. The anchor and box values themselves were not read: the Bravura metadata file is not in
the places this step was given.

### C5. Dead members of `NoteGeometry`

**Structure.** `getLedgerLineBaseExtentSs` (`NoteGeometry.java:90`) and `getLedgerLineExtentSs`
(`:95`) are deleted (claimed finding 2).

**Evidence.** `ide_find_references` on each, scope `project_files`, answers one usage:
`plans/design-pass-18c2/record.md:63`. No Java file calls either.

### C6. The flag's box is a `BBox`, not a `Rectangle2D`

**Structure.** `StemGeometry.flagBBoxLocalSs` returns `smufl.BBox`. Step 3 decides the operations
`BBox` needs for it.

**Evidence.** A note-local ink box is a `BBox` everywhere else in the system:
`AccidentalGeometry.getAccidentalBoundsSs` (`AccidentalGeometry.java:51`), built with
`BBox.translateXSs` (`:69`), and `NoteGeometry.LedgerLineGeometry.closestAccidentalSs`
(`NoteGeometry.java:46`). `StemGeometry.java:121` alone returns `java.awt.geom.Rectangle2D`, built
from a `BBox` (`:137-154`). Its readers take only edges: `DotGeometry.java:33` and
`ElementColumnBuilder.java:242` (`getMaxX`), `ElementColumn.java:203-204` (`getMinY`, `getMaxY`), and
`src/test/java/songscribe/layout/StemGeometryTest.java:112`.

**Ruled out.** Keeping `Rectangle2D`: one concept keeps two types, and a reader that combines the
flag's box with the accidental's has to convert.

### C7. What stays: `Beaming`, with no type that pairs a note with it

**Structure.** `Beaming` stays an enum of two values, passed beside the note. No record of
`(NoteElement, Beaming)` is added.

**Evidence.** The pair travels together through `DotGeometry` (`:26`, `:41`, `:60`),
`StemGeometry.flagBBoxLocalSs` (`:121`), `SlideGeometry.noteContextAt` (`:84`) and
`ElementColumnBuilder` (`:197-309`).

**Ruled out.** A pairing record: three callers hold a note that is in no line and state `UNBEAMED`
themselves (`LayoutHitTester.java:230`, `ElementColumnBuilder.java:176-177`,
`ui/renderer/SlideRenderer.java:206`), so its constructor must accept any `Beaming` for any note, and
a wrong pairing still compiles. The type would prevent nothing. Passing `@Nullable Beam` in place of
the enum is ruled out by the same three callers, which have no `Beam`.

### C8. What stays: the four stateless geometry classes

**Decision:** They stay. The reason is the role of the `layout` package. Only the `Beaming` functions
would force `dom` to import `layout`: `dom` already computes stem and flag bounds in `ElementType`.

**Structure.** `StemGeometry`, `AccidentalGeometry`, `DotGeometry` and `NoteGeometry` stay final
classes of static functions in `layout`, one for each mark of a note. Their operations do not move
onto `NoteElement`.

**Evidence.** `ide_search_text` for `import songscribe.layout` under `dom/**`, `engraving/**` and
`smufl/**` answers no match: the document model does not see layout.

**Ruled out.** Methods on `NoteElement`: the dot and flag functions take a `Beaming`, which is a
`layout` type, and the stem lengths are engraving rules of the layout (`StemGeometry.java:18-22`), so
the move would make `dom` import `layout`.

### C9. What stays: `NoteGeometry.centeredOverNotehead`

**Structure.** It stays in `NoteGeometry` with `Footprint` and `ElementAtColumn`, unchanged.

**Evidence.** The register row for 18c2 (`plans/design-pass-register.md:136`) and its finding for
pass 18n (`:641-649`) assign the move to 18n.

## Questions for the user

### Q1. Which glyph is a grace note's head

**Decision:** The head is the ordinary black notehead drawn at 80%. The flag is the ordinary flag at 67%,
the stem is 2.8 staff spaces, and the accidental is a copy reduced to 75%. `NotePartScales.GRACE` holds the sizes.

Today a grace note's head is the ordinary black notehead, drawn at the grace size
(`ui/renderer/StaffElementRenderer.java:148`). The font also has a notehead drawn for small notes,
`noteheadBlackSmall`. The register carried the choice as open; `git log -S'noteheadBlackSmall' --
guides plans` and `-S'NOTEHEAD_BLACK_SMALL' -- src` find no commit that decided it, and *Settled
promises* has no line on it.

- **The ordinary head, reduced (as now).** The user sees no change. The size of a grace note stays
  one number that the head, the stem, the flag and the accidental all follow. Structure: the grace
  stem anchor is the black notehead's anchor times the grace scale, and it gets one owner in `dom`
  beside `ElementType.GRACE_NOTE_SCALE`, because `dom` cannot see `layout`;
  `StemGeometry.GRACE_STEM_UP_SE` (`layout/StemGeometry.java:24-29`) is deleted and reads it, and
  `ElementType.computeGraceNoteBoundsSs` reads it in place of its own scaling.
- **The font's small head.** The user sees a grace head with the shape and size that the font's
  designer drew for small notes; its size no longer follows the grace scale, and the stem, the flag
  and the accidental, which have no small glyph, are still reduced copies sized to match it.
  Structure: `StemmedNotehead.BLACK_SMALL` and `SMuFLGlyph.NOTEHEAD_BLACK_SMALL` return, a grace
  note answers that head, the stem anchor comes from the font's own anchors for it, and both scaled
  derivations of the anchor are deleted.
