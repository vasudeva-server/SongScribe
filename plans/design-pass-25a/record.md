# Design Pass — Text and numeric inputs

Run by `/design-pass 25a` — register row `25a + 25b + 25c`, *Text and numeric inputs*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/BaseTextField.java`
- `src/main/java/songscribe/ui/component/BaseTextArea.java`
- `src/main/java/songscribe/ui/component/SelectionHidingCaret.java`
- `src/main/java/songscribe/ui/component/TextEditingFocusListener.java`
- `src/main/java/songscribe/ui/component/Rows.java`
- `src/main/java/songscribe/ui/component/Columns.java`
- `src/main/java/songscribe/ui/component/NonBlankGuard.java`
- `src/main/java/songscribe/ui/component/NonBlankTextField.java`
- `src/main/java/songscribe/ui/component/NonBlankTextArea.java`
- `src/main/java/songscribe/ui/component/NumericRange.java`
- `src/main/java/songscribe/ui/component/NumericRangeVerifier.java`
- `src/main/java/songscribe/ui/component/NumericSpinner.java`
- `src/main/java/songscribe/ui/component/NumericTextField.java`
- `src/main/java/songscribe/ui/component/EditFilter.java`
- `src/main/java/songscribe/ui/component/DigitsFilter.java`
- `src/main/java/songscribe/ui/component/MaxLinesFilter.java`
- `src/main/java/songscribe/message/notification/TextEditingDidChangeNotification.java`

Tests:

- `src/test/java/songscribe/ui/component/MaxLinesFilterTest.java`
- `src/test/java/songscribe/ui/component/NonBlankTextTest.java`
- `src/test/java/songscribe/ui/component/NumericTextFieldTest.java`
- `src/test/java/songscribe/ui/component/NumericRangeTest.java`
- `src/test/java/songscribe/e2e/NumericSpinnerRangeTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: items C5, C6 and C7 change a type, so step 3 runs on its own. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | No promise about music, so *Domain promises decided* is empty. |
| 5 Tests and test-only surface | ✅ | n/a | — | No test-only surface in the target. |
| 6 Coverage and mutation | ✅ | n/a | — | Mutation is opportunistic and was not run. |
| 7 Review | ✅ | n/a | — | Result: 27 findings and one found defect fixed, no workaround, nothing open. Font dialog: the search reads the text after the key, the family and the style cannot be deselected, the preview derives from the chosen font. The title filter keeps the caret after a corrected paste. The lyric filter extends `EditFilter`. New tests, not run yet: `SongSettingsDialogTest.testTheFontSearchSelectsTheFirstFamilyThatContainsTheTypedText`, and cases in `MaxLinesFilterTest`, `NonBlankTextTest`, `NumericTextFieldTest`, `ControlsTest`.<br>Declined by the advisor: Cut and Delete differ in the title (false, they take one path); the base filter beeps (when to beep differs by filter); no test of the blank title alert (it exists); a record of the two label keys (it can be swapped as easily). |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. New e2e tests: `AttachmentDialogTest.testEnterInAOneLineAnnotationAcceptsTheDialog`; `SongSettingsDialogTest`: `testTabAndShiftTabMoveTheFocusOutOfATextAreaAndBack`, `testChoosingASizeInTheFontDialogResizesThePreview`, `testTheFontSearchSelectsTheFirstFamilyThatContainsTheTypedText`. |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- **→ Step 5.** `ui/component/MaxLinesFilterTest` was added by pass 29, for the two-line filter of the title
  field (`ui/component/MaxLinesFilter.java`), and is untriaged. The pass also changed `e2e/AppDriver` (the
  simulated click releases the mouse button) and `e2e/ScoreDriver` (it reads the selection).

## Findings raised

- **→ Step 3.** The form of the invariant that `findings-2.md` C8 gives to the non-blank components:
  each of the four `rememberCurrentText()` calls follows a property write to the same control, and
  every program write reaches the control's `setText` override.
- **→ Step 3.** `NumericRange.Bounds(int min, int max)` has two adjacent `int` components and no
  check that `min` is not above `max` (`findings-2.md` C12).
- **→ Step 3.** `NumericRange.containsValue` parses the text and drops the integer
  (`ui/component/NumericRange.java:68-76`), and the callers convert the text again, as
  `SongSettingsTitleTab.getSongNumber` does with `SongNumber.from`. The range bounds are also set
  twice on the spinner: on `RangeFormatter` and on the verifier (`NumericSpinner.java:73-76, 128-129`).
- **→ Step 3.** `DigitsFilter.NO_MAX_CHARS` is `Integer.MAX_VALUE` used as "no limit". One caller passes
  a real limit: `SongSettingsDateInputRow.java:100`, with `MAX_YEAR_CHARS`.
- **→ Step 3.** `TextEditingDidChangeNotification(boolean editing)` takes a `boolean` that states a
  state, at five call sites: two in `BaseTextField`, two in `TextFocusDelegate` and one in `LyricEditor`.
  `UIAction.textEditingDidChange` does not read it.
- **→ Step 3.** `SelectionHidingCaret.isSelectionActive` guards `getComponent() != null`
  (`ui/component/SelectionHidingCaret.java:47`), and its constructor passes the literal 500 to
  `setBlinkRate`.
- **→ Step 3.** `NonBlankGuard` is `public` with a public constructor, and its Javadoc tells a caller
  to install it directly. Only `NonBlankTextField` and `NonBlankTextArea` construct it.
- **→ Step 3.** `ui/component/TextFocusDelegate` is `public`, and its only user is `BaseTextArea` in
  the same package.

## Domain promises decided
