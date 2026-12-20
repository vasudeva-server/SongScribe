# Design Pass 16d2 — Step 2 build

The decisions are the **Decision:** lines of `findings-2.md`. This plan holds only what is left to do.

| Phase | Work | Status |
|---|---|---|
| 1 | D2: delete `ReadAnnotation`, `MovedMark` and the three-argument `attachUnique`; `DocumentValidation` keeps the refusal only and gains the annotation conversion; each caller writes by its branch | ✅ |
| 2 | C5: delete the `MusicXmlUnits` parse wrappers and the token `trim()`s; read the lyric-number write first | ✅ |
| 3 | D1: the glissando is a note property; delete `resolveSlides`, `OpenSlide`, `markedNote`, `slideType` | ✅ |
| 4 | C4: the open line is one value | ✅ |
| 5 | C1, C2, C3: split `MeasureMapper` into the walk (sealed `WalkedChild`), `DirectionMarks`, `SpanPairing` (one loop) and `DroppedMarks`; keep the order of the passes | ✅ |
| 6 | Compile, optimize imports, run the target's tests | ✅ |

Snapshot at the end of each phase.
