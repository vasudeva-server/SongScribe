# Design Pass — Stacking footprint

Run by `/design-pass 18c1` — register row `18c1`, *Stacking footprint*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/Footprint.java`,
`src/main/java/songscribe/layout/CollisionRegion.java`,
`src/main/java/songscribe/layout/ElementAtColumn.java`,
`src/main/java/songscribe/layout/MarkRegions.java` (added at step 2). Tests: none.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 18c split into 18c1, 18c2 and 18c3; the map is `findings-1.md`. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- `ElementAtColumn` stays in this target until Stacking (18n) moves it, with
  `NoteGeometry.centeredOverNotehead`, to `NoteAttachedStacker`'s package
  (`findings-1.md`, decision 2; the register holds the item for 18n). This pass
  does not move it.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 4.** `MarkRegions` (with `ofBox`, `topAligned`, `heightSs` and
  `Aligned`), the whole-ending
  `EndingBracketGeometry.computeCollisionRegions(BracketRange.Pair)`,
  `Footprint.spanning`, `rightXSs`, `expandedBy`, and
  `CollisionRegion.footprintAt`, `bottomYSs` are new or rewritten contracts of
  steps 2 and 3.
- **→ Step 4.** `Footprint`'s Javadoc does not say that `xSs` is absolute on the
  line. `CollisionRegion`'s states only the Y frame, not that X is from the
  mark's left edge.
- **→ Step 4.** `CollisionRegion.java` has no license header; the other files of
  the target have one.
- **→ Step 5.** `MetronomeContentTest.java:109`
  (`testHighestRegionStartsAtTheTopEdge`) tests the invariant that
  `findings-2.md`, confirmation 1, moves into a type.
- **→ Step 4.** The Javadoc of `CollisionRegion.footprintAt` (step 3) states that it
  returns an absolute X.
- **→ Step 5.** `MetronomeContentTest.java:109` tests the highest-at-0 invariant;
  decision 1 of `findings-3.md` settles whether it goes. Once confirmation 4 of
  `findings-3.md` is built, `HairpinEndpointsTest.java:248,261` is the only caller
  of `HairpinEndpoints.Endpoints.widthSs()`.
- **→ Pass 18i.** Once confirmation 4 of `findings-3.md` is built,
  `TrillGeometry.InkExtent.widthSs()` has no caller and
  `HairpinEndpoints.Endpoints.widthSs()` has tests only.
- **→ Pass 18l.** `StaffExtents.yGet` returns `0.0` for "nothing reserved", a
  sentinel that its own Javadoc admits.
- **→ Pass 18i.** `TrillGeometry.InkExtent(leftXSs, rightXSs)` and
  `HairpinEndpoints.Endpoints` are converted to `Footprint` by hand
  (`NoteAttachedStacker.java:599`, `StructuralStacker.java:485`). `InkExtent`
  can be the same concept as `Footprint`.
- **→ Pass 18n.** `guides/subsystems/line-layout.md:25` lists `ElementAtColumn`;
  the line goes when the type moves.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
