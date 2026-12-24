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
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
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

- **→ Step 3.** The constructor of `StaffHeader` accepts any `clefXSs` and `keySignatureXSs`, although
  `StaffHeader.of` derives both from constants.
- **→ Step 3.** "The line ends in a bar" is stated three times: `CautionaryKeySignature.endsAtBarLine`,
  `LineCrossingLimits.exitXSs` and `HorizontalSpacingCalculator.melismaExitFloorSs`.
- **→ Step 3.** `CautionaryKeySignature.barLineToStaffEndSs` has no meaning when `drawsBarLine` is false,
  and its one caller, `HorizontalSpacingCalculator.trailingReservationSs`, states that in a comment.
- **→ Step 3.** `CautionaryKeySignature.placeIn` (`:188`) has two `double`s that a caller can swap, and
  `extent()` (`:144-146`) builds a new value on each call.
- **→ Step 5.** The `LineKeys` constructor has no production caller outside its factories;
  `CautionaryKeySignatureTest.java:116,118,227` use it.
- **→ Pass 18p, 18m.** `LayoutHitTester.hitTestHeaderKeyEdit` (`LayoutHitTester.java:58-60`) returns its own
  `line` argument or null.
- **→ Pass 19.** `StaffHeaderRenderer` implements `ElementRenderer<StaffHeader>` and ignores `frame`,
  though the header is no element (`StaffHeaderRenderer.java:36,49-64`).
- **→ Step 4.** The Javadoc of `CautionaryKeySignature.placeIn` names
  `LayoutEngine.positionTerminalFlushRight`, a mechanism of another class.

## Domain promises decided
