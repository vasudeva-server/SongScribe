# Design Pass 16d2 — Step 3 build

The decisions are the **Decision:** lines of `findings-3.md`. This plan holds only what is left to do.

| Phase | Work | Status |
|---|---|---|
| 1 | `ProxyMusicAccess`: C1, C2, C3, C4, C5, C8, the `stemValue` of C9 | ✅ |
| 2 | `NoteMapper`: C6, C7, C9 (`StemMapping`), C12 (`DynamicMapping`), C15 | ✅ |
| 3 | D2: `Annotation.from`; delete `statedAnnotation`; each reader logs its drop | ✅ |
| 4 | D1, C10, C14, C16 in the walk; C11, C13 in `DirectionMarks`; the non-null lines in `SpanPairing`, `Unbound`, `DroppedMarks` | ✅ |
| 5 | C19: `LineIO` anchors as a set; the tied-anchor return of `Line.addTie` stays (a second caller reaches it) | ✅ |
| 6 | Compile, optimize imports, run the unit suite | ✅ |

Snapshot at the end of each phase.
