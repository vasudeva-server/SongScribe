# Design Pass — Staff ends

Run by `/design-pass 18h` — register row `18h`, *Staff ends*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/layout/StaffHeader.java`,
`src/main/java/songscribe/layout/LineKeys.java`,
`src/main/java/songscribe/layout/CautionaryKeySignature.java`,
`src/main/java/songscribe/layout/LineCrossingLimits.java`. Tests:
`src/test/java/songscribe/layout/CautionaryKeySignatureTest.java`,
`src/test/java/songscribe/layout/LineCrossingLimitsTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, Staff ends: the three types and `CautionaryKeySignatureTest`. No order question and no ownership question. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

- The staff header's X rules move onto `StaffHeader`: `LayoutEngine.CLEF_X_POSITION_SS`
  (`LayoutEngine.java:58`), `LayoutEngine.createStaffHeader` (`:826`),
  `HorizontalSpacingCalculator.calculateKeySignatureXSs`, `calculateFirstInkXSs`,
  `calculateHeaderRightEdgeSs` and `isWithinHeaderXSs` (`HorizontalSpacingCalculator.java:77-121`). This
  ends the type cycle `HorizontalSpacingCalculator`↔`LayoutEngine` (`:88,98,111`), and the readers of
  the right edge (`HitRegionBuilder.java:261`, `SweepRange.java:97`, `SystemStacker.java:105`,
  `LayoutHitTester.java:59`) read the header, not the solver. `LayoutEngine.lineExitLimitXSs`, the
  right-end counterpart, has no owner either; step 2 places it.

## Findings raised

- **→ Step 4.** The Javadocs of `CautionaryKeySignature` (the class, `from`, `reservationSs` and `placeIn`)
  come from the form before step 3. `placeIn` names `LayoutEngine.positionTerminalFlushRight`, a mechanism
  of another class.
- **→ Step 4.** The Javadoc of `LayoutEngine.placeColumnsHorizontally` describes collaborators and the
  mechanism.
- **→ Pass 18i.** `LineCrossingLimits.forTies` reads `LayoutEngine.NOTE_HEAD_GAP_SS`. The constant moves
  with the tie geometry, and `forTies` then reads it there.
- **→ Step 5.** `LineCrossingLimits.HEADER_GAP_SS` is visible in the package only for
  `LineCrossingLimitsTest`.
- **→ Pass 18p, 18m.** `LayoutHitTester.hitTestHeaderKeyEdit` returns its own `line` argument or null.
- **→ Pass 19.** `StaffHeaderRenderer` implements `ElementRenderer<StaffHeader>` and ignores `frame`,
  though the header is no element (`StaffHeaderRenderer.java:36,49-64`).

## Domain promises decided
