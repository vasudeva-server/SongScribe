# Design Pass — `ui`: theme properties

Run by `/design-pass 26a` — register row `26a`, *Theme properties*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/resources/songscribe/FlatLaf.properties`;
`songscribe.ui.FlatLafKey`, generated into `build/generated-sources/songscribe/ui/FlatLafKey.java`
from `scripts/templates/FlatLafKey.java.template`; the generator and the check of unread keys in
`codegen/src/main/java/songscribe/codegen/` (`ConstantClass`, `FlatLafKeys`, `GenerateConstantClass`,
`CheckConstantUse`, `InvalidPropertiesException`), which also serve `Strings`;
`lookandfeel/src/main/java/songscribe/lookandfeel/AppLookAndFeel.java`; the section *Code generation*
of `build.gradle.kts`; `gradle/libs.versions.toml`. Changed with it:
`src/main/java/songscribe/ui/component/ThemeAwareMatteBorder.java` and
`src/main/java/songscribe/ui/AppearanceManager.java` (`createLaf`). Guide:
`guides/conventions/flatlaf-props.md`. Tests: none has a type of the target as its subject;
`src/test/java/songscribe/UnitTest.java` installs the defaults that `FlatLafKey` reads.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Theme properties*: `FlatLafProps`, `FlatLafKey`, `FlatLaf.properties`, the generator script, its template and its Gradle task; no order; no unclear owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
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

None: the register held no item for this pass.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 3.** `BaseDialog.StandardTitledBorder.paintBorder` has a branch for `textInset <= 0`, but the
  key `DIALOG_TITLED_BORDER_TEXT_INSET` always has a positive value.
- **→ Step 3.** `BaseDialog.getContentPaddingKey()` is `@Nullable`, and `FontDialog` returns null.
- **→ Step 3.** `UIUtils.java` and `UnitTest.java` each name the package of the properties file, in
  `registerCustomDefaultsSource("songscribe")`.
- **→ Step 3.** `FlatLafKey.get` throws on a missing value, and its cast throws on a wrong type. The
  build proves both for each look and feel of `AppLookAndFeel`: decide the form of each guard.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
