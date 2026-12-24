# Design Pass — `binding`, `ui/binding`

Run by `/design-pass 29` — register row `29`, *Bindings*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/binding/`: `Binding.java`, `Bindings.java`, `Computed.java`,
  `ConvertedProperty.java`, `DependencyTracker.java`, `ObservableValue.java`, `ObservableView.java`,
  `Observers.java`, `Property.java`, `StoredProperty.java`, `Subscription.java`, `TrackedValue.java`,
  `Transform.java`, `ValueProperty.java`, `ViewProperty.java`, `WritableValue.java`, `WriteGuard.java`,
  `package-info.java`
- `src/main/java/songscribe/ui/binding/`: `BoundText.java`, `Controls.java`, `RoutesTextWrites.java`,
  `Timing.java`, `Widgets.java`, `package-info.java`

Tests:

- `src/test/java/songscribe/binding/`: `BindingsTest.java`, `package-info.java`
- `src/test/java/songscribe/ui/binding/` does not exist.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Bindings*: all types of `binding` and `ui/binding`, with `BindingsTest`. Order: one system, so none. No state or operation without an owner. |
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

None. The register held no item tagged for this row.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

Each item is a claim of a findings agent, and its line numbers can be from before steps 2 and 3. The step that takes it confirms it in the tree.

- **→ Step 4.** `Transform` says that its two functions must round-trip, but the transform of
  `Prefs.choiceProperty` does not: a stored value that names no constant reads as the default, and a stored
  value in another letter case comes back in the case of the constant.
- **→ Step 5.** `Controls.selectedIndex` restores the last row when a click or a key removes the selection.
  Before step 3, a key such as Ctrl+Space in the instrument list of the Preferences dialog made the binding
  throw, by a reading of the source. No test covers this, and the fault was never seen in a run.
- **→ Step 5.** The class Javadoc of `BindingsTest` names what its tests are arranged through, and it does not
  name `ViewProperty.converted`, which the two-way tests now use.
- **→ Step 7a.** Steps 2 and 3 changed production code that these e2e classes reach, and none was run:
  `PreferencesDialogTest` (radio groups, tick sliders, instrument list), `SongTempoDialogTest` and
  `NumericSpinnerRangeTest` (`NumericSpinner.intValue`), `SongSettingsDialogTest` (`BoundText`, the title
  previews), and the tests of the annotation dialog (radio groups).
- **→ Pass 25.** `ZoomStatusBarPanel.java:87-89` writes a `bind` by hand, and `:76` wires a `JSlider`
  listener by hand.
- **→ Step 4.** `ValueProperty.set` and `WritableValue.set` say "never `null`" in their Javadoc, which
  contradicts `T extends @Nullable Object`.
- **→ Step 4.** The Javadoc of `Bindings` and `ui/binding/package-info.java:38-42` assume a dialog as the
  owner, but `ScoreView.java:167` and `ZoomStatusBarPanel.java:66` own a `Bindings` too.
- **→ Step 4.** Javadocs in both packages describe mechanism at length, for example `Bindings.computed` and
  `Bindings.dispose`.
- **→ Step 5.** `Controls` (text normalization on focus loss, `radioGroup`) and the routing of `BoundText`
  have no tests.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
