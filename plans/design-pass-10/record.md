# Design Pass — `dom` attachments

Run by `/design-pass 10` — register row `10`, *Attachments*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/dom/` — `Attachment`, `AttachmentKind`,
`Attachments`, `Annotation`, `AnnotationAttachment`, `BeatChangeAttachment`, `DynamicAttachment`,
`FermataAttachment`, `MetronomeAttachment`, `TempoChangeAttachment`. Tests:
`src/test/java/songscribe/dom/` — `AnnotationTest`, `AttachmentCase`, `AttachmentCopyTest`,
`FermataDurationTest`, `StaffElementAttachmentsTest`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [plan-2.md](./plan-2.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | the target's four unit test classes pass 68 tests; step 7 compares |
| 7a Suite gate | ✅ | n/a | — | unit 2,344 pass; every e2e class passes |
| 7b Visual gate | 🔄 | n/a | — | checklist given to the user; waiting on the user |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's findings document: ⏳ not written · 📖 open for
review · ✅ resolved · n/a the step has no findings document. A gated step whose
*Gate* is not ✅ has made no code change, so a resume that finds one 📖 reads the
marked-up document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds: a count a later gate compares against, or where a step with no
plan stands. It never records a decision, because the step's findings document
holds the decision and the tree holds the result. It never records progress
through a plan, because the plan's dashboard holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

The register held no item tagged for pass 10. Step 7a took this item from it, because the e2e
suite failed on the defect it describes (the instrument list was cached empty when the
Preferences dialog opened before MIDI did):

- **→ Pass 26, then Pass 23.** `PreferencesDialog`'s instrument cache
  (`ensureInstrumentsLoaded`, `getInstrumentStrings`, `getInstrumentPrograms`,
  `resetInstrumentsForTesting`) is the open synthesizer's state, living on a
  dialog instead of on `MidiController` — move it there as `getInstruments():
  List<Instrument>` over `record Instrument(String name, int program)`,
  populated when the synthesizer opens and cleared when it closes;
  `PreferencesDialog` becomes the caller. `programToIndex`'s `0` fallback for
  an unrecognized program is an arbitrary default that is also a legitimate
  index — a guard, not a value — worth fixing in the same move.
  `MidiController.failForTesting` and the `openMidi()` branch reading it are
  deleted; `MidiController.synthesizer` (`public static volatile`) is over-visible
  on the same class — written only inside `MidiController` and read by
  `PreferencesDialog.ensureInstrumentsLoaded`, which this pass retires anyway.
  `PreferencesDialog.resetInstrumentsForTesting` is deleted, but the cache it
  reset is untouched and still lives on the dialog.

Step 7a moved the list to `MidiController.instruments()`, made `synthesizer` private, and made the
Instruments tab show "Loading…" until MIDI has opened. The list is not cleared when MIDI closes,
because MIDI closes only when the process ends.

## Findings raised

- **→ Pass 18.** `HairpinEndpoints.dynamicInkSs` (`layout/HairpinEndpoints.java`) is the one
  accessor for a dynamic's glyph box, and `StructuralStacker.resolveDynamicPlacement` reads it to
  seat a dynamic, which is not a hairpin concern. Dynamic geometry has no owner of its own in
  `layout`.
- **→ Register (row 5).** `ArticulationType.intrinsicWidthSs` is a measurement of its glyph,
  held in `dom`. Its one reader is `Articulation.intrinsicWidthSs`, and the readers of that are
  `NoteAttachedStacker` (`layout/stacking/NoteAttachedStacker.java:445`, `:473`). `Trill.intrinsicWidthSs`
  is the same shape, read by `TrillGeometry` (`layout/TrillGeometry.java:56`). Pass 10 moved the
  same kind of measurement of a dynamic and a fermata to `layout`, because only `layout` reads it.
- **→ Register.** Step 7a fixed three defects outside the target, each found by the e2e suite:
  `BaseDialog` repacked between a mouse press and its release, so a commit on focus loss moved
  Cancel or OK off the press and lost the click (`RepackHold` now holds the repack until the
  release); `PreferencesDialog` cached an empty instrument list when it opened before MIDI did
  (the list is now `MidiController.instruments()`); and `E2ETest.awaitDialog(trigger, …)` could
  answer a dialog that was already showing. Tell the passes that own `ui/dialog` and
  `ui/playback`.
- **→ Register.** `TickSlider`'s change listener (`ui/component/TickSlider.java`) reports a value
  only when `stopSet` holds it. The slider snaps to its ticks, so no user drag stops between two
  stops (the user confirmed this), and the `stopSet.contains` test has no producer in the UI. Step 7a
  deleted the e2e case that set a value between two stops by hand.
- **→ Register.** The carry-forward item for pass 24 says `NoteOnlyAction.applyToElement` takes a
  bare `boolean selected`. `FermataAction` and `DynamicMarkingAction` now take a `Toggle`. Check
  the item against the code at step 9.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

### `Annotation` (constructor)

  Proposing: an annotation placed above the staff keeps only the first of its lines; the
  lines after it are discarded, not rejected.

  Today: the compact constructor does exactly that (`dom/Annotation.java`), as the class
  Javadoc already said ("exactly one line"), and `c8ce22fd` added multi-line for below-staff only.

  Also defensible: reject multi-line text above the staff, or stack several lines upward. I
  took the existing behavior; the reading came from the code and that commit, not from the user.

### `FermataAttachment.heldDuration(int)`

  Proposing: a fermata plays the note for half again its written length, rounded down to a whole
  tick.

  Today: `ticks * 3 / 2` in integer arithmetic, so the proposal describes the code.

  Also defensible: twice the written length, or an open-ended hold set by the user. I took the
  code's 3/2; the reading came from the body and `findings-1-2.md`, not from the domain.

### `DynamicAttachment.DynamicType.getVelocityFraction()`

  Proposing: each dynamic sounds at a fixed share of the song's master velocity: pp 0.25,
  p 0.40, mp 0.53, mf 0.63, f 0.78, ff 1.00 (the Javadoc states the meaning, not the values).

  Today: `VelocityMap.build` multiplies the master velocity by the fraction, and mezzo-forte is
  the default before any dynamic. So the proposal describes the code.

  Also defensible: fractions of the full MIDI range of 127 rather than of the master
  velocity. I read the meaning from `VelocityMap`, not from the domain.
