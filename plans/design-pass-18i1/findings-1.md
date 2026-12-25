# Findings, step 1: the map of row 18i

Paths are relative to `src/main/java/songscribe/`. The items that rows 18i2 to 18i5 act on are in the
register, *Carry-forward findings*.

## Decisions

### D1. Where to cut the row

**Decision:** one system for each mark, in this order: 18i1 tie curve, 18i2 hairpin, 18i3 trill,
18i4 tuplet, 18i5 ending.

No mark reads another. The one shared type is `SpanEnd` (`HairpinEndpoints.java:118`,
`layout/stacking/StructuralStacker.java:331,357`). The four forms in which the marks take their columns
come from what each mark needs: a hairpin reads its neighbors (`HairpinEndpoints.java:159,181`), and an
ending reads its split column and its end bar (`EndingBracketGeometry.java:100`).

## Confirmations

**Decision:** confirmed as written.

### C1. The tie curve is one system, and it is first

- Production: the new tie geometry type, `shape/BezierBow`, the tie computation and the `TIE_*` constants
  of `layout/LayoutEngine`, the Bezier evaluation of `layout/stacking/NoteAttachedStacker`, and
  `LayoutResult.TieLayout`.
- Tests: the tie cases of `layout/LayoutEngineTest`.
- It takes no type from the other four systems.
