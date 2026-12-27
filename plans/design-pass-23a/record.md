# Design Pass — Dialog window

Run by `/design-pass 23a` — register row `23a`, *Dialog window*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:
`src/main/java/songscribe/ui/dialog/BaseDialog.java`,
`src/main/java/songscribe/ui/component/OpenRequests.java`,
`src/main/java/songscribe/ui/dialog/DialogGeometry.java`,
`src/main/java/songscribe/ui/dialog/DialogGeometryStore.java`,
`src/main/java/songscribe/message/notification/DialogVisibilityDidChangeNotification.java`,
`src/main/java/songscribe/ui/dialog/VisibleDialogs.java`,
`src/main/java/songscribe/ui/dialog/TabbedContent.java`,
`src/main/java/songscribe/ui/dialog/LabeledField.java`,
`src/main/java/songscribe/ui/dialog/Gap.java`,
`src/main/java/songscribe/ui/dialog/TitledSection.java`,
`src/main/java/songscribe/ui/dialog/StandardTitledBorder.java`.
Tests: `src/test/java/songscribe/ui/dialog/VisibleDialogsTest.java`,
`src/test/java/songscribe/ui/component/OpenRequestsTest.java`. The other tests that name one
of these types are
`src/test/java/songscribe/prefs/PrefsStoreTest.java` (the stored form of `DialogGeometry`),
`src/test/java/songscribe/e2e/DialogDriver.java` and
`src/test/java/songscribe/e2e/SongSettingsDialogTest.java` (`BaseDialog.TAB_LIST`).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | `/check --pass 23a`: 22 fixes, none declined, no decision of the advisor, no workaround. The user decided that Settings is modal, so `Modality` is deleted, and that a song opened from the Finder under a dialog waits (`ui/component/OpenRequests`). A dialog holds a membership in `VisibleDialogs`, so a second close does not lower the count. A song that launches the app is no longer replaced by the startup action: nobody asked the user about this. Each labeled field has a spoken name. Only compiled: no test of the review has run. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | no drawing package reached, no comparison. `PreviewTest.testThePreviewStandsUnderThePointerAfterADialogCloses` failed once with no preview after its correction, then passed twice; `SongSettingsDialogTest.testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing` failed once because the dialog was not on the screen, then passed. Neither cause is known |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- `ui/dialog/ResolutionDialog.form` is orphaned: no
  `ResolutionDialog` exists in Java anywhere in `src`, and the 9KB GUI-designer
  file was last touched by `6c849acd`, the pre-2.0 legacy import. Dead through
  the entire rewrite.
- This row owns a static sender on the message bus: `BaseDialog`'s visible-dialog counter. Decide
  whether the class is an object; if so, hand it its collaborators through its constructor, the
  `MessageCenter` among them. The **→ Pass 28e** entry on the bus as an object, in
  `plans/design-pass-register/carry-forward.md`, states the target for the bus, and names the counter
  as one of the senders that it waits for.
- `DialogGeometry` is a public record in `ui/dialog`, and the value of
  `PrefsKey.DIALOG_GEOMETRY`. `prefs/PrefsKey.DialogGeometriesKind` (`prefs/PrefsKey.java:298`) converts it, so
  `DialogGeometryStore` holds no state and no JSON name. The preference is keyed by the simple name of the
  dialog class.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 8.** `SongSettingsDialogTest.testOneClickOnCancelClosesTheDialogWhenLeavingTheYearResizesIt`
  is compiled and has never run.
- **→ Step 3.** `BaseDialog` can be built and not yet used: the field `dialog` is assigned in
  `setVisible(true)` (under `NullAway.Init`), and `isShowing()`, `toFront()` and
  `repackToContent()` each guard against a dialog with no window. `BaseDialog` owns the invariant
  that the window exists only during the one opening.
- **→ Step 3.** `BaseDialog.setVisible(boolean)` selects between two bodies that share nothing, and
  `StandardDialog.setVisible` overrides it for the show alone. Every caller passes a literal.
- **→ Step 3.** `showTab` hands its two arguments to `setVisible(true)` through the nullable fields
  `requestedTab` and `requestedFocus`, and `consumeShowRequest`, `TabbedContent.showSelected` and
  `TabbedContent.initialFocus` guard the index that results.
- **→ Step 3.** `DialogGeometry.size` is `@Nullable` for a dialog that is not resizable, and
  `BaseDialog.applyGeometry` asks `isResizable()` again.
  `DialogGeometryStore` keys an entry by `Class.getSimpleName()`, a `String`.
- **→ Step 3.** `DialogVisibilityDidChangeNotification` carries a `boolean`, and
  `UIAction.dialogVisibilityDidChange` does not read it.
- **→ Step 3.** The `LabelPosition` parameter of `LabeledField.of` selects between two bodies, and
  `LEFT` only calls the other overload.
- **→ Step 3.** `PreferencesDialog` casts `section.getBorder()` to `StandardTitledBorder` to call
  `setInsets`: `TitledSection` does not give its border by type.
- **→ Step 3.** `BaseDialog.tabbedContent` is `@Nullable`, and `createTabbedContent` assigns it
  after the constructor, so a second call replaces it.
- **→ Pass 23b.** The validity conditions of a dialog (`requireValid`, `valid`,
  `validityConditions`) are on `BaseDialog`, and only a
  `StandardDialog` uses them: `valid` has one reader, in `StandardDialog`, and each caller of
  `requireValid` is under `StandardDialog` (`OtherValueDialog`, `AnnotationDialog`,
  `SongSettingsTitleTab`). `PreferencesDialog` states none.
  `BaseDialog.Tab.requireValid` is the reason that they are not on `StandardDialog` today.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
