# Design pass register

**Type:** Register · long-lived  <br>
**Created:** 2026-08-14  <br>
**Status:** In progress

Which systems have been through the design regime in `~/.claude/guides/design.md`,
in what order the rest are taken, and what a finished pass found that a later
pass owns.

## What this file is not

**It does not name findings in advance.** A design pass is not plannable in
detail, because each decision determines whether the next item exists at all —
dissolving `KeyChange` into `Key` deleted a review target that a prescriptive
plan had listed. The predecessor of this file tried to name findings per phase;
ten of its specifics were wrong, stale or superseded within one pass, while the
only part that held up was the ordering, because ordering is a dependency fact
rather than a prediction.

It carries no file lists and no task lists. `/design-pass <row number>` owns the
procedure; what it keeps in `plans/design-pass-<pass>/` — a record and one
findings document per reviewed step, `<pass>` being the row number — owns the
detail of one system.

**A row is the only thing a pass starts on.** `/design-pass` takes the first row down
the table that *Lanes* lets start, and `/design-pass 13` takes row 13, resolving its *Where* column
into the target. Work that is not on this table gets
a row before it gets a pass, which is what keeps the ordering above true rather
than aspirational.

**Every package under `src/main/java/songscribe` is named by some row's *Where*
column or by the *Reviewed* list.** A package that neither names is a gap in the register, not a package exempt
from review; adding a package to the tree means adding a row or extending one in
the same change. `export` and `converter` carry no row because they no longer
exist — a rewritten export or converter subsystem gets a row when it lands.

## The record is working memory

**A pass's record is deleted when the pass completes.** It exists to survive a
context clear while the work is open, and nothing else. Once the pass is done,
git holds what it said, the Javadoc and `guides/` hold the design it produced,
and a record left behind is a second account of the system that drifts from the
first.

Three things must leave the record before it goes: anything a **later** pass owns,
which moves to *Carry-forward findings* below; any change to the system's
membership, entry point or cross-type rules, which goes to its file in
`guides/subsystems/` inside the pass that learned it; and each decision of the
user about how the app acts, which goes to *Settled promises* below. A finding that is none of these —
resolved, or this pass's own — leaves with the file.

## What a Notes cell holds

**A *Notes* cell holds only what the row's pass acts on**: the reason for the
row's place in the order, its scope, or where its pass resumes.

**A cell that starts with *Independent* marks a row that can start now**, on its
own branch. Rows with the mark that are in different lanes run at the same time:
see *Lanes*. A row without the mark waits for a row above it. A row whose cell
names no row after *After* waits for the row above it in its lane. When a pass
completes, its close out marks each row that waited only for it.

## Lanes

**A lane is a set of rows that run one at a time.** The *Lane* column names the
lane of each row. The rows of a lane share a package, its files and its tests, so
two of them never run at the same time. Rows of different lanes run at the same
time, each pass in its own worktree.

| Lane | Territory |
|---|---|
| Layout | `layout`, `layout/stacking`, `shape/BezierBow` |
| UI base | the leaf types of `ui`, `FlatLaf.properties` |
| Platform | `prefs`, `font`, `util`, `ui/platform/mac`, the appearance types of `ui` |
| Renderers | `ui/renderer`, `util/GraphicsState`, `util/ClipScope`, the shapes that a renderer draws |
| Clipboard | `ui/clipboard` |
| Actions | `ui/selection`, `ui/edit`, `ui/action`, `ui/menu`, the edit operations of `ui` |
| Dialogs | `ui/dialog` |
| Components | the inputs and the widgets of `ui/component` that a dialog reads, `SongDocument`, the key display of `ui` |
| Score view | `ui/component/score`, `ui/component/toolbar`, the components of `ui/component` that the main window builds |
| Playback | `ui/playback` |
| Closing | rows 28e and 30 |

**A lane takes the topmost of its rows that carry the *Independent* mark.** A row
that waits for a row of another lane does not hold back the rows below it in its
own lane.

**A row does not run while a row that its *Notes* cell names *Up the table* runs,
and that row does not run while it does.** The pass of the lower row corrects the
upper row, so the two passes change the same files.

**Rows 25v, 25z, 26f4, 28e and 30 run while no pass of another lane is open.**
The UI rows read their types throughout, as *Dependencies up the table* states,
so a change to one of those types reaches the files of every lane.

**Before step 9, bring the branch of the pass up to date with `develop`.** The user
merges the pass after its report, before the close out of another lane starts, and
the pass does not ask for the merge. Each close out changes
the same lists of this file: the *Register* table, *Reviewed* and *Carry-forward
findings*.

**A row that a split makes takes the lane of the row it replaces.** A new row
gets a lane in the change that adds it. A row whose territory is in no lane gets
a new lane, with a line in the table above.

## The order, and why

**Each system is reviewed after whatever it takes its types from, and before
whatever consumes it.** A pass changes the types its consumers use, so a consumer
reviewed first is reviewed against types that are about to move.

### Dependencies up the table

**Some rows read a type of a row below them, and no order removes that.** The UI
packages read each other in both directions: an action reads the main frame, and
the main frame holds the actions. Such a dependency is accepted. It is not a
defect of the table, and a pass does not wait for the row below.

A *Notes* cell that says *Up the table* names each such type that a read found,
with its row. The pass of the upper row reviews its system against that type as
it is. The pass of the lower row, when it changes the type, corrects the upper
row in the same pass.

The *Notes* cells do not name these types, which the UI rows read throughout:
`MainFrame` (row 25z), `ScoreView` (25v), `UIUtils` (26f4), `RuntimeError` (30), and
`Strings` and the utilities of row 28e.

Two consequences worth stating once:

- **Test rebuild is per system, as that system settles.** The unit suite was
  removed wholesale (tag `pre-test-reset`, archive worktree
  `../SongScribe-tests-archive`); tests come back only where the design cannot
  carry the promise, proposed before they are written.

  **What stays in `src/test` is the base classes and only what they need.**
  `UnitTest`, `E2ETest` and `MainFrameMockTest`, plus the four helpers they
  import — `dom/StaffElementFactory`, `error/RuntimeErrorTestHelper`,
  `message/MessageCenterTestHelper`, `ui/action/MockEnvHelper` — which cannot
  move up beside the bases because they reach package-private internals of the
  packages they sit in. Separately, `io/musicxml/MusicXmlRoundTripSupport` and
  `io/XmlFixtures` stay because `MusicXmlTempoReadTest` imports them and
  `specs/184b-page-setup.md` plans further use. Everything else — 13 per-package
  support classes, and 19 `package-info.java` files left carrying `@NullMarked`
  for packages with no code — went to the archive. Every remaining package has a
  `package-info.java`; `error`, `message` and `io/musicxml` had never had one, so
  NullAway was not enforcing non-null defaults over their helpers until now.

  **Restore by role, never by filename.** The reset in `2ea1c471` deleted every
  `*Test.java`, and all three base classes are named that way, so it took them
  along with the 486 real tests and left their dependants behind uncompilable.

  **There is no MusicXML losslessness gate, and no pass restores one.** The
  `.mssw` corpus it consumed, and the generator that built that corpus, went with
  the legacy write path. Both are reachable only from git history now. A pass that
  wants such a gate builds its songs in memory and round-trips them through
  MusicXML; it does not restore `MusicXmlCorpusLosslessnessTest`.
- **Docs are corrected inside the pass that invalidates them**, never in a
  trailing phase. A doc left wrong while the code moves is how it got wrong.

## The unit is a system, not a package

**A pass covers one system — a set of types that only make sense together — not
whatever a package directory happens to contain.** `dom` is one directory and
about ten systems; a single pass over it would be too large to hold, and its
findings would be too tangled to attribute.

The tell that a row is really several: its types have separate invariants,
separate files in `guides/`, and separate reasons to change. `Song`, `Line`,
spans and ties share a package and share nothing else.

**Systems are named from a read, not from file names.** The rows below are
decomposed only where a pass has already read the code. A row still marked
*(undecomposed)* is a directory awaiting that read — splitting it now from
directory listings would be predicting boundaries before seeing them, which is
the error this file exists to avoid.

**Step 1 of every pass is that read, and it splits the row it finds too large.**
It maps the row into its systems, for a row that names its types as for a
directory. Where the map names more than one, step 1 replaces the row with one
row per system, in the order they are taken, and the pass goes on as the first of
them. A decision of the map that a later row acts on goes to *Carry-forward
findings*, tagged with that row.

**A split suffixes; it never renumbers.** When a read decomposes row 14, it
becomes 14a, 14b, 14c, and every row below keeps the number it had. **A row
number is permanent identity.** *Carry-forward findings* are tagged with it by
passes that are finished and cannot be asked what they meant, so renumbering
would re-point every one of those tags at the wrong system. A suffixed row that
splits again suffixes again: 14b1, 14b2.

A row added after the table was written takes the next free number, wherever in
the order it belongs — so a row numbered 29 can sit between 22 and 28a. **Table
position is the order; the number is only identity.** Read the order down the
table, never up the numbers.

## Register

| #  | System | Where | Status | Lane | Notes |
|----|---|---|---|---|---|
| 17 | Legacy I/O | `io` | - | - | Skip this. |
| 18i3 | Trill geometry | `layout`: `TrillGeometry` | ⏳ | Layout | *Independent.* |
| 18i4 | Tuplet geometry | `layout`: `TupletGeometry`; `layout/stacking`: the tuplet slope and clearance of `StructuralStacker`, with `BracketLine` and `ScriptObstacle` | ⏳ | Layout | *Independent.* |
| 18i5 | Ending geometry | `layout`: `EndingBracketGeometry`, `BracketRange` | ⏳ | Layout | |
| 18j | Horizontal spacing | `layout`: `HorizontalSpacingCalculator`, `Spring`, `SpringSolveResult`, `SpringSpacer`, `OpticalSpacing`, `LyricLift` | ⏳ | Layout | |
| 18k | Lyric placement | `layout`: `LyricLayoutBuilder`, `LyricBoxLayout`, `LyricConnectorLayout` | ⏳ | Layout | |
| 18l | Skyline | `layout`: `StaffExtents`, `ShapeProfile`, `SupportPadding`, `Chord`; `layout/stacking`: `AlignedSide`, `InnerEdge`, `Outline`, `StaffAnchor` | ⏳ | Layout | |
| 18m | Layout result | `layout`: `LayoutResult`, `DecorationLayouts` | ⏳ | Layout | |
| 18n | Stacking | `layout/stacking`: `StackingLayer`, `StackingContext`, `StackingUtils`, `NoteAttachedStacker`, `StructuralStacker`, `SystemStacker`, `DynamicGrouper`, `VerticalStackingCalculator` | ⏳ | Layout | |
| 18o | Edit fit and insertion placement | `layout`: `MeasuredLine`, `InsertionSpacingCalculator`, `EditFitGate`, `KeyEditFitCalculator`, `LyricEditFitCalculator` | ⏳ | Layout | After 18m: `InsertionSpacingCalculator.calculateInsertion` takes a `LayoutResult`. |
| 18p | Hit resolution | `layout`: `HitRegionBuilder`, `LayoutHitTester`, `SweepRange`, `ElementHitGeometry` | ⏳ | Layout | After 18o, which takes the preview placement out of `LayoutHitTester`. |
| 18q | Layout engine | `layout`: `LayoutEngine` | ⏳ | Layout | It takes every system of row 18, so it is reviewed after all of them. |
| 19c | Render context | `ui/renderer`: `LineInvariants`, `ElementFrame`, `ColorPriority`, `ScoreColors`, `SelectionProvider`, `ElementRenderer`, `RenderingUtils` | ⏳ | Renderers | After 18m and 18n: `LineInvariants` holds a `LayoutResult`, and `ElementFrame` reads `DecorationLayouts` and `NoteAttachedStacker`. |
| 19d | Glyph run | `ui/renderer`: `GlyphRun`, `ScaledGlyph` | ⏳ | Renderers | After 19c: `GlyphRun` reads `RenderingUtils.MUSIC_FONT`. |
| 19e | Element renderers | `ui/renderer`: `StaffElementRenderer`, `RestRenderer`, `BarRenderer`, `ArticulationRenderer`; `shape`: `AccentShape` | ⏳ | Renderers | After 19c. `AccentShape` is here because it is the ink of the accent articulation; no renderer names it. |
| 19f | Staff end renderers | `ui/renderer`: `StaffHeaderRenderer`, `KeySignatureRenderer` | ⏳ | Renderers | After 19c: they draw a `StaffHeader` and a `CautionaryKeySignature`. |
| 19g | Span renderers | `ui/renderer`: `BeamGroupRenderer`, `TieRenderer`, `HairpinRenderer`, `TrillRenderer`, `TupletRenderer`, `EndingRenderer`; `shape`: `HairpinShape`, `TupletBracketShape`, `EndingBracketShape` | ⏳ | Renderers | After 19d and 18i3 to 18i5: `TrillRenderer` draws a `GlyphRun`, and the renderers read the span geometry types. |
| 19h | Attachment renderers | `ui/renderer`: `AttachmentRenderer`, `PlacedAttachment`, `DecorationContentRenderer`, `AnnotationRenderer`, `MetronomeRenderer`, `TempoChangeRenderer`, `BeatChangeRenderer`, `SongTempoMarkRenderer`, `DynamicMarkingRenderer`, `FermataRenderer` | ⏳ | Renderers | After 19c and 18m: each renderer draws a `DecorationLayout`. |
| 19i | Lyric renderers | `ui/renderer`: `LyricTextRenderer`, `LyricConnectorRenderer` | ⏳ | Renderers | After 19c and 18k: they draw a `LyricBoxLayout` and a `LyricConnectorLayout`. |
| 19j | Attribution renderer | `ui/renderer`: `AttributionRenderer` | ⏳ | Renderers | After 19h: it draws through `DecorationContentRenderer`. |
| 26c | Alerts | `ui`: `LocalizedMessage`, `OptionDialogs` | ⏳ | UI base | *Independent.* Above row 20 because the selection, the edit modes, the dialogs and the actions read both types. |
| 26d | Mode | `ui`: `Mode` | ⏳ | UI base | *Independent.* Above row 20 because the selection and the actions read it. |
| 26e | Fit refusals | `ui`: `FitRefusals` | ⏳ | Actions | After 18o: it reads `EditFitGate`. Above row 20 because the selection and the dialogs read it. |
| 20 | Selection | `ui/selection` | ⏳ | Actions | After 26c, 26d and 26e. *Up the table:* `UIAction` (24a), `Actions` (24j) and `LineComponent` (25s). |
| 21 | Clipboard | `ui/clipboard`; `message/notification`: `ClipboardDidChangeNotification` | ⏳ | Clipboard | *Independent.* It imports only `dom` and `message`. |
| 22 | Edit modes | `ui/edit`; `message/notification`: `GraceModeStateDidChangeNotification`, `InsertionPointModeDidChangeNotification`, `PreviewElementDidChangeNotification` | ⏳ | Actions | After 20 and 26c: it reads `SelectionCoordinator`, `LocalizedMessage` and `OptionDialogs`. *Up the table:* `PrefsKey` (28a), `UIAction` (24a), `Actions` (24j), `MidiController` (26f10), `EntryGesture` (25k), `InsertionPointOverlay` and `InsertionMarkerOverlay` (25l), `PreviewElementManager` and `AcceptedInsertion` (25r), `LineComponent` (25s), and `ScoreViewController` (25v). |
| 26f1 | Edit operations | `ui`: `MusicEditOperations`, `SlideOperations`, `EditResult` | ⏳ | Actions | After 20: the operations read `ElementSelection`, `RangeQueries` and `SelectionCoordinator`. Above row 24a because the actions and the score view read these types. |
| 28a | Preferences | `prefs`; `util`: `LengthUnit`; `message/notification`: `PrefsDidChangeNotification`, `RecentDocumentsDidChangeNotification` | ⏳ | Platform | *Independent.* `LengthUnit` is a `PrefsValue`, and `PrefsUpgrade` reads it. |
| 28c | File names and types | `songscribe`: `FileExtensions`; `util`: `FileUtils` | ⏳ | Platform | *Independent.* |
| 28d | Document fonts | `font`: `DocumentFonts`, `FontKey`, `ReferenceInk`, `SourceSans3Font` | ⏳ | Platform | After 28a: `DocumentFonts` reads `Prefs`, and `FontKey` reads `SystemPrefsKey`. |
| 26f2 | macOS bridge | `ui/platform/mac`: `ObjC`, `MacCursor`, `MacWindowControls` | ⏳ | Platform | *Independent.* `MacCursor` and `MacWindowControls` read `ObjC` and no other type of the application. Above row 23a because the appearance, the menus, the preview element and the main window read these types. |
| 26f3 | Appearance | `ui`: `Appearance`, `AppearanceManager`; `util`: `SystemShadeDetector` | ⏳ | Platform | After 26f2 and 28a: `SystemShadeDetector` reads `ObjC`, `Appearance` is a `PrefsValue`, and `AppearanceManager` reads `Prefs`. Above row 23a because `PreferencesDialog` reads `Appearance`. |
| 26f4 | UI utilities | `util`: `UIUtils` | ⏳ | Platform | After 26f3, 19c and 28d: it reads `AppearanceManager`, `RenderingUtils` and `SourceSans3Font`. Above row 23a because the UI rows read it throughout. *Up the table:* `UIAction` (24a). |
| 26f5 | Tooltip UI | `ui`: `ScreenScaleToolTipUI` | ⏳ | UI base | *Independent.* No type reads it: `FlatLaf.properties` installs it by name. |
| 25a | Text inputs | `ui/component`: `MyJTextField`, `MyJTextArea`, `SelectionHidingCaret`, `TextFocusDelegate`; `message/notification`: `TextEditingDidChangeNotification` | ⏳ | Components | *Independent.* Above row 23a because the dialogs read the fields. `TextFocusDelegate` posts the notification, and so does `LyricEditor` (25p). |
| 25b | Non-blank inputs | `ui/component`: `NonBlankGuard`, `NonBlankTextField`, `NonBlankTextArea` | ⏳ | Components | After 25a, 26c and 28b: the two fields extend the fields of row 25a, and `NonBlankGuard` reads `LocalizedMessage`, `OptionDialogs` and `StringUtils`. Above row 23a because the dialogs read the fields. |
| 25c | Numeric inputs | `ui/component`: `NumericRange`, `NumericRangeVerifier`, `NumericSpinner`, `NumericTextField`, `InputUtils` | ⏳ | Components | After 25a, 26c and 28b: `NumericTextField` extends `MyJTextField`, `NumericRangeVerifier` reads `LocalizedMessage` and `OptionDialogs`, and `InputUtils` reads `StringUtils`. Above row 23a because the dialogs read these types. `InputUtils` is here because the numeric inputs are its only readers in `ui/component`. |
| 25d | Leaf widgets | `ui/component`: `ChevronMenuButton`, `TickSlider`, `ThemeAwareMatteBorder` | ⏳ | Components | *Independent.* No type here reads another, and none takes a type from another row. Above row 23a because the dialogs read all three. |
| 25e | Duration list cell | `ui/component`: `BaseLabel`, `DurationListCellRenderer` | ⏳ | Components | After 19c: `DurationListCellRenderer` reads `RenderingUtils`. Above row 23a because the mark dialogs read it. |
| 25f | Title text | `ui/component/score`: `TitleKind`, `TitleText`, `TitlePreview` | ⏳ | Components | *Independent.* Above row 23a because the song settings read `TitleKind` and `TitlePreview`. *Up the table:* `TitleKind` reads `SongSettingsDialog.Section` (23g). |
| 25g | Activation gate | `ui/component`: `ActivationGate`; `message/notification`: `ApplicationDidBecomeActiveNotification`, `ApplicationDidEnterBackgroundNotification` | ⏳ | Components | *Independent.* Above row 23a because `AboutDialog` reads it. `ActivationGate` is the only poster of the two notifications. |
| 25h | Splash window | `ui/component`: `SplashWindow` | ⏳ | Components | *Independent.* Above row 23a because `AboutDialog` reads it. |
| 26f6 | Key display | `ui`: `KeyDisplay`, `KeyCellRenderer` | ⏳ | Components | After 19c and 25e: `KeyDisplay` reads `RenderingUtils`, and `KeyCellRenderer` reads `BaseLabel`. Above row 23a because `KeyChangeDialog` reads `KeyCellRenderer`. |
| 23a | Dialog window | `ui/dialog`: `BaseDialog`, `Modality`, `DialogGeometry`, `DialogGeometryStore`; `message/notification`: `DialogVisibilityDidChangeNotification` | ⏳ | Dialogs | After 29, 28a and 25d: `BaseDialog` holds a `Bindings` and reads `ThemeAwareMatteBorder`, and `DialogGeometryStore` reads `Prefs`. |
| 23b | Dialog contract | `ui/dialog`: `StandardDialog`, `DialogOps`, `DialogController`, `DocumentDialogController`, `AfterCommit`, `ValidationResult`, `ValidationFailure` | ⏳ | Dialogs | After 23a: `StandardDialog` extends `BaseDialog`. |
| 23c | Other-value prompt | `ui/dialog`: `OtherValueComboBox`, `OtherValue`, `OtherValuePrompt`, `OtherValueController`, `OtherValueDialog`, `ConfValues` | ⏳ | Dialogs | After 23b and 25b: `OtherValueController` extends `DialogController`, and `OtherValueDialog` reads `NonBlankTextField`. |
| 23d | Mark dialogs | `ui/dialog`: `MarkDialog`, `AttachmentDialogController`, `AttachmentTarget`, `MetronomeDialogController`, `AnnotationController`, `AnnotationDialog`, `AnnotationDraft`, `BeatChangeController`, `BeatChangeDialog`, `TempoChangeController`, `SongTempoController`, `TempoDialog`, `TempoSection` | ⏳ | Dialogs | After 23c, 25b, 25c, 25d and 25e: `TempoSection` holds an `OtherValueComboBox`, and `AnnotationDialog` reads `ConfValues`. `SongTempoController` is here because it shares `TempoDialog` with `TempoChangeController`. The dialogs read `NonBlankTextArea` (25b), `NumericRange` and `NumericSpinner` (25c), `ChevronMenuButton` (25d) and `DurationListCellRenderer` (25e). |
| 23e | Key change dialog | `ui/dialog`: `KeyChangeDialog`, `KeyChangeDialogController` | ⏳ | Dialogs | After 23b, 18o and 26f6: the controller validates with `KeyEditFitCalculator`, and `KeyChangeDialog` reads `KeyCellRenderer`. |
| 23f | Font chooser | `ui/dialog/fontchooser` and its subpackages `listeners`, `model`, `panes`; `ui/dialog`: `FontDialog`, `FontDialogController`, `FontChoice` | ⏳ | Dialogs | After 23b, 25a and 25c. `FontChooser` reads `BaseDialog.LabelPosition`, and `SizePane` reads the control names of `FontDialog`. The panes read `MyJTextField` and `MyJTextArea` (25a), and `NumericRange` and `NumericSpinner` (25c). |
| 23g | Song settings | `ui/dialog`: `SongSettingsDialog`, `SongSettingsController`, `SongSettingsInput`, `SongSettingsOutput`, `LyricsContext`, `SongSettingsTitleTab`, `SongSettingsFontTab`, `SongSettingsAttributionTab`, `SongSettingsDateInputRow`, `SongSettingsLayout`, `FontSettingRow` | ⏳ | Dialogs | After 23f, 28d, 18o, 19j, 25a, 25b, 25c and 25f: `FontSettingRow` opens `FontDialog`, the tabs hold `DocumentFonts`, the controller validates with `LyricEditFitCalculator`, and the attribution tab draws with `AttributionRenderer`. The tabs read `MyJTextField` and `MyJTextArea` (25a), `NonBlankTextArea` (25b), `NumericTextField`, `NumericRange` and `InputUtils` (25c), and `TitleKind` and `TitlePreview` (25f). |
| 23h | Preferences dialog | `ui/dialog`: `PreferencesDialog` | ⏳ | Dialogs | After 23a, 28a, 25d and 26f3: it extends `BaseDialog` directly, with no `DialogOps`, it writes `Prefs`, and it reads `TickSlider` and `Appearance`. *Up the table:* `MidiController` and `PlaybackVolume` (26f10), and `PlaybackController` (26f11). |
| 23i | About window | `ui/dialog`: `AboutDialog` | ⏳ | Dialogs | After 25g and 25h: it reads `ActivationGate` and `SplashWindow`. It is a `JDialog` and takes no type from rows 23a to 23h. |
| 23j | File chooser | `ui/dialog`: `PlatformFileDialog`, `PropertiesStateStore` | ⏳ | Dialogs | After 28c: `PlatformFileDialog` converts an `ExtensionFileFilter`. `MainFrame` is the only caller of both types. |
| 26f7 | Output | `ui`: `Output` | ⏳ | UI base | *Independent.* It takes no type from another row. Above row 24a because `PrintAction`, the score view and the main window read it. |
| 26f8 | Zoom | `ui`: `ZoomController`; `ui/platform/mac`: `PinchZoomGesture` | ⏳ | UI base | *Independent.* The two types read `ScoreView` and no other type of another row. `PinchZoomGesture` is here because it changes the zoom of a `ScoreView`. Above row 24a because the zoom actions read `ZoomController`. |
| 24a | Action base | `ui/action`: `UIAction`, `SelectableUIAction`, `StickyUIAction`, `ActionGroup` | ⏳ | Actions | After 20, 22, 23a, 28a and 26f1: `UIAction` reads `ElementSelection`, `InsertionPointMode`, `BaseDialog`, `Prefs` and `MusicEditOperations`. *Up the table:* `ScoreViewController` (25v), `MidiController` (26f10) and `PlaybackController` (26f11). |
| 24b | Entry mode and element type | `ui/action`: `ModeAction`, `CycleModeAction`, `RestModeAction`, `ElementTypeAction`, `FinalDoubleBarlineAction`, `DurationActionGroup`, `NonDurationActionGroup`; `message/notification`: `ElementTypeWasSelectedNotification`, `BarWasSelectedNotification`, `DurationWasSelectedNotification`, `ModeDidChangeNotification`, `RestModeDidChangeNotification` | ⏳ | Actions | After 24a. These actions post the five notifications. |
| 24c | Note modifiers | `ui/action`: `PreviewElementAction`, `NoteOnlyAction`, `DotAction`, `AccidentalAction`, `ArticulationAction`, `DynamicMarkingAction`, `FermataAction` | ⏳ | Actions | After 24a: each of them answers a write through `UIAction.ElementModifiable`. *Up the table:* `AccidentalAction` reads `MidiController` (26f10). |
| 24d | Span and notation commands | `ui/action`: `TrillAction`, `TupletAction`, `HairpinAction`, `FirstSecondEndingAction`, `StemDirectionAction`, `ToggleNotationAction` | ⏳ | Actions | After 24a, 20 and 26f1: `TrillAction` and `HairpinAction` read `RangeQueries`, and `StemDirectionAction` and `ToggleNotationAction` read `MusicEditOperations`. |
| 24e | Edit commands | `ui/action`: `UndoRedoAction`, `UndoAction`, `RedoAction`, `CutAction`, `CopyAction`, `PasteAction`, `DeleteAction`, `SelectAllElementsAction`, `DeselectAction`, `InsertLineAction`, `EditLyricAction` | ⏳ | Actions | After 24a. No action imports `ui/clipboard`, so the row does not wait for 21. *Up the table:* `LyricEditor` (25p) and `ScoreViewController` (25v). |
| 24f | Dialog openers | `ui/action`: `DialogOpenAction`, `SongSettingsOpenAction`, `PreferencesOpenAction`, `AboutOpenAction`, `AnnotationAction`, `BeatChangeAction`, `TempoChangeAction`, `KeyChangeAction` | ⏳ | Actions | After 24a, 23d, 23e, 23g, 23h and 23i: each action opens a dialog of one of those rows. *Up the table:* `InsertionPointOverlay` (25l). |
| 24g | File commands | `ui/action`: `NewAction`, `OpenAction`, `OpenRecentAction`, `ClearRecentsAction`, `SaveAction`, `SaveAsAction`, `RevertToSavedAction`, `PrintAction`, `QuitAction`, `CloseWindowAction` | ⏳ | Actions | After 24a, 28a and 26f7: `ClearRecentsAction` reads `RecentDocumentsManager`, and `PrintAction` reads `Output`. |
| 24h | Window and view commands | `ui/action`: `ZoomAction`, `ZoomStopAction`, `ZoomWindowAction`, `MinimizeWindowAction`, `FocusScoreAction`, `ToggleMessagesAction` | ⏳ | Actions | After 24a and 26f8: the zoom actions read `ZoomController`. |
| 24i | Launch | `ui/action`: `LaunchAction` | ⏳ | Actions | *Independent.* It extends `AbstractAction` and takes no type from rows 24a to 24h. |
| 24j | Action registry | `ui/action`: `Actions` | ⏳ | Actions | It holds an instance of each action of rows 24a to 24h, so it is reviewed after all of them. *Up the table:* `ScoreViewController` (25v). |
| 26f9 | Menus | `ui/menu`; `ui/platform/mac`: `MacNativeMenuController` | ⏳ | Actions | After 24j, 23a, 26f2 and 28a: the menus read `Actions`, `MenuController` reads `RecentDocumentsManager`, and `MacNativeMenuController` reads `ObjC` and handles `DialogVisibilityDidChangeNotification`. `MacNativeMenuController` is here because `MenuController` is its only reader. Above row 25i because `TupletPopupButton` reads `TupletMenuItems`, and `MainFrame` reads `MenuController`. |
| 25i | Song document | `ui/component`: `SongDocument` | ⏳ | Components | *Independent.* It takes no type from another row. |
| 25j | Toolbar buttons | `ui/component/toolbar`: `Toolbar`; `ui/component`: `ToolbarButton`, `ToolbarToggleButton`, `StickyToggleButton` | ⏳ | Score view | After 24a: each button takes a `UIAction` or a `SelectableUIAction`. `Toolbar` is here because each button reads its button size. |
| 25k | Score component base | `ui/component/score`: `ScoreComponent`, `EntryGesture` | ⏳ | Score view | *Independent.* *Up the table:* `PlaybackController` (26f11). |
| 25l | Overlays | `ui/component/score`: `OverlayHost`, `LineOverlayComponent`, `InsertionMarkerOverlay`; `ui/component`: `InsertionPointOverlay` | ⏳ | Score view | After 19c: `InsertionMarkerOverlay` reads `ScoreColors`. `InsertionPointOverlay` is here because `InsertionPointMode` shows it together with the marker. *Up the table:* `LineComponent` (25s). |
| 25m | Starting mark prompt | `ui/component`: `StartingMarkPrompt` | ⏳ | Components | After 26c: it reads `LocalizedMessage` and `OptionDialogs`. |
| 25n | Lint marks | `ui/component/score`: `LintCallout`, `LintCalloutController`, `LintToolTipPlacement`; `message/notification`: `LintCalloutWasDismissedNotification`, `LintMarkWasHoveredNotification` | ⏳ | Score view | *Independent.* `LintCalloutController` posts the first notification, and `LineComponent` (25s) posts the second. |
| 25o | Messages panel | `ui/component`: `ReportPanel`; `message/notification`: `LintMarkSelectionDidChangeNotification` | ⏳ | Score view | After 29 and 25n: `ReportPanel` reads `ObservableValue` and `ValueProperty`, and it handles `LintCalloutWasDismissedNotification`. |
| 25p | Lyric editor | `ui/component`: `LyricEditor` | ⏳ | Score view | After 25a, 26c and 26e: it extends `MyJTextField` and reads `OptionDialogs` and `FitRefusals`. *Up the table:* `LineComponent` (25s). |
| 25q | Pitch moves | `ui/component/score`: `NoteDragHandler`, `PitchShifter` | ⏳ | Score view | After 22, 26d and 28a: `NoteDragHandler` reads `EditModeManager` and `Mode`, and both types read `Prefs`. *Up the table:* `PreviewElementManager` (25r), `LineComponent` (25s) and `MidiController` (26f10). |
| 25r | Preview element | `ui/component/score`: `PreviewElementManager`, `PreviewElementInserter`, `AcceptedInsertion`, `PreviewOverlayRegistry`, `PreviewCursorHider`, `RecordedInkOverlay`, `PreviewElementOverlay`, `GraceGlissandoPreviewOverlay` | ⏳ | Score view | After 19e, 22, 23a, 24b, 25g, 25l, 25m, 26e and 26f2: the overlays extend `LineOverlayComponent` and record `StaffElementRenderer` into a `DisplayList`, `PreviewElementInserter` reads `EditModeManager`, `StartingMarkPrompt` and `FitRefusals`, and `PreviewElementManager` handles the notifications of rows 22, 23a, 24b and 25g. `PreviewCursorHider` reads `MacCursor` (26f2). *Up the table:* `LineComponent` (25s), and `PlaybackController` and `PlaybackStateDidChangeNotification` (26f11). |
| 25s | Line component | `ui/component/score`: `LineComponent`, `LineRenderer`, `LineSelectionHandler` | ⏳ | Score view | After 19c, 19e to 19j, 22, 23d, 23e, 23g, 24j, 25k, 25n, 25p, 25q, 25r and 28a: `LineComponent` extends `ScoreComponent`, `LineRenderer` calls the renderers of rows 19e to 19j, and a double-click opens the dialogs of rows 23d, 23e and 23g. *Up the table:* `ComponentNames` (25z), `MidiController` (26f10) and `PlaybackController` (26f11). |
| 25t | Text blocks | `ui/component/score`: `LyricsComponent`, `UnderLyricsComponent`, `BanglaLyricsComponent`, `TranslationComponent`, `FootnotesComponent`, `TitleComponent` | ⏳ | Score view | After 25k, 25f and 24j: each component extends `ScoreComponent`, and `TitleComponent` draws a `TitleText` and reads `Actions`. |
| 25u | Score panels | `ui/component/score`: `ScorePanel`, `MainPanel`, `StaffPanel`, `LinePanel`, `TextPanel`, `StaffLinesLayout` | ⏳ | Score view | After 25s, 25t and 25f: the panels hold the components of rows 25s and 25t, and `MainPanel` reads `TitleKind`. |
| 25v | Score view | `ui/component`: `ScoreView`, `ScoreViewState`, `ScoreViewController`, `ScoreInputHandler`, `InputHandlerCallback`; `message/notification`: `MusicSelectionDidChangeNotification` | ⏳ | Score view | After 25u, and after each row above that it reads: 20, 21, 22, 26f1, 26f7, 26f8, 24d, 24j, 28a, 29, 25i, 25l, 25m, 25n, 25p, 25q, 25r and 25s. `ScoreView` is the only poster of the notification. *Up the table:* `ComponentNames` (25z); `PlaybackController` and `PlaybackState` (26f11). |
| 25w | Status bar | `ui/component`: `StatusBar`, `ZoomStatusBarPanel` | ⏳ | Score view | After 25v, 25d, 24j, 22, 29 and 26f8: `StatusBar` reads `ThemeAwareMatteBorder` and handles `PreviewElementDidChangeNotification`, and `ZoomStatusBarPanel` reads `Bindings`, `Actions` and `ZoomController`. |
| 25x | Popup buttons | `ui/component`: `BasePopupButton`, `PopupMenuButton`, `PopupToolbarButton`, `BarlinePopupButton`, `StaffAnnotationPopupButton`, `TupletPopupButton`; `message/notification`: `MenuWillOpenNotification` | ⏳ | Score view | After 25j, 25v, 24j and 26f9: `BasePopupButton` extends `ToolbarToggleButton`, `TupletPopupButton` reads `ScoreViewController` and `TupletMenuItems`, and three buttons read `Actions`. *Up the table:* `MainToolbarPanel` (25y). |
| 25y | Toolbars | `ui/component/toolbar`, without `Toolbar`; `ui/component`: `ModeCycleButton` | ⏳ | Score view | After 25x, 25d, 24b, 24j and 22: the toolbars hold the buttons of rows 25j and 25x, `MainToolbarPanel` reads `ThemeAwareMatteBorder`, and `ModeCycleButton` reads `ModeAction` and `GraceModeManager`. `ModeCycleButton` is here because `MainToolbarPanel` is its only reader. *Up the table:* `ComponentNames` (25z) and `PlaybackController` (26f11). |
| 25z | Main window | `ui/component`: `MainFrame`, `ComponentNames` | ⏳ | Score view | `MainFrame` builds the components of rows 25g, 25h, 25i, 25o, 25v, 25w and 25y, so it is reviewed after all of them. Also after 23j, 24g, 24j, 28a, 28c, 26f1, 26f2, 26f7 and 26f9: it reads `PlatformFileDialog`, `SaveAction`, `Actions`, `Prefs`, `FileUtils`, `MusicEditOperations`, `MacWindowControls`, `Output` and `MenuController`. `ComponentNames` is here because it names the components of the main window. *Up the table:* `MidiController` (26f10), `PlaybackController` (26f11) and `SongScribe` (30). |
| 26f10 | MIDI output | `ui/playback`: `MidiController`, `PlaybackVolume` | ⏳ | Playback | After 29, 28a and 26c: `MidiController` reads `ObservableValue`, `ValueProperty`, `Prefs` and `LocalizedMessage`, and `PlaybackVolume` is a `SliderStep`. It is here because the playback rows go together. |
| 26f11 | Playback | `ui/playback`: `PlaybackController`, `PlaybackState`, `SequencerAction`, `PlayStopAction`, `RewindAction`, `LoopPlaybackAction`, `PlayWithRepeatsAction`; `message/notification`: `PlaybackStateDidChangeNotification` | ⏳ | Playback | After 26f10, 24a, 20, 19c, 26c and 28a: `PlaybackController` reads `MidiController`, `ElementSelection`, `LineInvariants`, `OptionDialogs` and `Prefs`, and `SequencerAction` extends `UIAction`. `PlaybackController` is the only poster of the notification, and it holds the four actions. |
| 28e | Leaf utilities | `songscribe`: the generated `Strings` and `Version`, and `strings.properties`; `util`: `Copyable`, `Debounce`, `DesktopUtils`, `GraphicUtils`, `LogUtils`, `ModifierState`, `Utils` | ⏳ | Closing | After 23a, 24j, 25z, 26f11 and 28a, which own the static senders on the message bus: this pass makes the bus an object. The utilities are swept as encountered. |
| 30 | Application entry point | `songscribe`: `SongScribe`; `error` | ⏳ | Closing | It starts every system above it and nothing consumes it, so it is reviewed after all of them. `RuntimeError` is here because this row decides the fatal-error path. |

Legend: ⏳ not started · 🔄 in progress · ⛔ blocked

**Next free number: 35.** A number is never used twice, and a row whose pass
completed is deleted.

## Reviewed

What completed passes covered, and each type that a pass created, which counts as
reviewed. A type that is neither here nor in a row's *Where* column is not
reviewed.

- Whole packages: `binding`, `engraving`, `hit`, `lifecycle`, `lint`, `message/mutation`, `midi`, `report`,
  `smufl`, `ui/binding`
- `font`: `AttributionFonts`, `DocumentFont`, `FontDescription`, `FontSize`, `InstalledFonts`,
  `LocalFonts`, `LyricBoxMetrics`, `MusescoreIconFont`, `TextMeasurement`
- `ui/action`: `ActionPresentation`, `MirroredUIAction`, `PreferenceToggleAction`,
  `ScoreFocusedEditAction`, `ToggleUIAction`
- `ui`: `FlatLafKey`, `PinchZoom`, `ViewScale`, `ViewScale.ZoomPercent`, `ZoomStop`, and `FlatLaf.properties`
- `lookandfeel` (subproject): `AppLookAndFeel`, `Shade`
- `codegen` (subproject): `CheckConstantUse`, `ConstantClass`, `FlatLafKeys`, `GenerateConstantClass`,
  `InvalidPropertiesException`
- `ui/component`: `LinePlacement`, `ReportStatus`, `SplitWordPrompt`, `WidestTextLabel`,
  `ZoomAnchor`
- `ui/playback`: `NotePreview`, `SequencePlayer`
- `ui/component/score`: `BalancedWrap`
- `ui/renderer`: `DisplayList`, `RecordingGraphics2D`, `SlideRenderer`
- `util`: `ClipScope`, `GraphicsState`
- `ui/playback`: `ScalePlayer`
- `dom`: `NoteOffsetLimits`, `NoteOffsetLimits.Cause`, `ChangePlace`, `ReportedPlace`
- `layout`: `AccidentalGeometry`, `AnnotationSquiggle`, `BeamScoring`, `Beaming`, `CautionaryKeySignature`,
  `CollisionRegion`, `ColumnGap`, `DecorationContent`, `DotGeometry`, `DotRow`, `DynamicGeometry`, `ElementAtColumn`,
  `ElementColumn`, `ElementColumnBuilder`, `Footprint`, `GlyphItem`, `HairpinEndpoints`,
  `HairpinEndpoints.RequiredRoom`, `HorizontalNudges`, `HorizontalPlacement`,
  `LineColumns`, `LineCrossingLimits`, `LineEndAnchor`, `LineKeys`, `LineStack`, `LyricFontMetrics`, `LyricMeasurement`,
  `LyricPlace`, `LyricRowGeometry`, `LyricWidths`, `MarkRegions`, `MetronomeContent`, `NoteGeometry`,
  `OpeningNoteOffsetLimits`, `PageModel`, `SlideLayout`, `SpanEnd`, `StaffFit`, `StaffHeader`, `StemGeometry`,
  `TextBlock`, `TextItem`, `TieLayout`, `TypesetItem`, `VerticalBand`
- `shape`: `BezierBow`, `BezierBow.Baseline`, `BezierBow.SlurShape`
- `message`: `HandlerPriority`, `Message`, `MessageCenter`, `MessageSubscription`
- `undo`: `OpNames`, `UndoHistory`
- `message/notification`: `ActiveScriptDidChangeNotification`, `DocumentDidLoadNotification`,
  `DocumentWasSavedNotification`, `EditWasRefusedNotification`, `EditWasReplayedNotification`,
  `LintInputsDidChangeNotification`, `ModifiedStateDidChangeNotification`,
  `SongDidChangeNotification`, `SongWasEditedNotification`, `UndoStateDidChangeNotification`,
  `ZoomWillChangeNotification`
- `io`: `DamagedDocumentException`, `DocumentValidation`, `FileInputSource`, `HardenedXmlFactories`, `IndexPair`,
  `LaterBodyReader`, `LegacyBodyReader`, `LegacyVersion`, `LyricNumbers`, `MetronomePrint`,
  `OriginalBodyReader`, `SongFileLoader`, `SongFileWriter`, `SongFormat`, `SongLoadResult`, `StoredLyric`,
  `TagName`
- `io/musicxml`: `AccidentalMapping`, `AnnotationXml`, `ArticulationMapping`, `BarlineStyleMapping`,
  `BeatUnitMapping`, `BuildContext`, `CreatorType`, `CreditType`, `DirectionBuilder`, `DirectionContent`,
  `DirectionMarks`, `DroppedMarks`, `DynamicMapping`, `EndingNumber`, `FontFields`,
  `ForeignSoftwareException`, `HeaderBuilder`, `HeaderMapper`, `LyricBuilder`, `LyricsSourceMapping`,
  `MeasureBuilder`, `MeasureMapper`, `MiscellaneousField`, `MusicSourceMapping`, `MusicXmlBinding`,
  `MusicXmlLookup`, `MusicXmlParser`, `MusicXmlReader`, `MusicXmlSerializer`,
  `MusicXmlTags`, `MusicXmlUnits`, `MusicXmlWriter`, `NewerMajorVersionException`, `NoteBuilder`,
  `NoteMapper`, `NoteSite`, `NoteSpanBuilder`, `NoteTypeMapping`, `PitchSpelling`, `ProxyMusicAccess`,
  `RelativeTenths`, `ScoreHeader`, `ScorePartwiseBuilder`, `SongMapper`, `SoftwareProvenance`,
  `SpanPairing`, `StemMapping`, `SupportedFeature`, `SyllabicMapping`, `Ticks`, `Unbound`,
  `UnsupportedVersionException`, `WalkedChild`, `WedgeTypeMapping`, `WrittenNotes`, `XmlToken`
- `dom`: `Accidental`, `AccidentalChain`, `AccidentalScanView`, `AccidentalState`,
  `Annotation`, `AnnotationAttachment`, `Articulation`, `ArticulationInk`,
  `ArticulationType`, `AtRepeat`, `Attachment`, `AttachmentKind`, `AttachmentLoadPass`, `Attribution`,
  `Attribution.Lines`, `Attribution.WordedLines`,
  `BarAppearance`,
  `BarElement`, `Beam`, `BeamLevel`, `BeatChange`, `BeatChangeAttachment`, `BeatUnit`,
  `BeatsPerMinute`, `BreathMarkElement`, `BreathMarkLoadPass`, `ChainEdit`,
  `ChainedAccidental`, `ChangeHeading`, `ChangeLines`, `ChangeReason`, `ChangeReport`,
  `ConflictingHostSyllableException`, `Credit`, `CreditForm`, `CreditSource`, `CreditedName`, `Cursor`, `DeliveredEdit`, `DetachedRun`, `DiatonicPitch`, `Direction`, `Displacement`, `DocPx`, `DocumentScale`, `DocumentScale.SsFont`, `Dots`, `Dottable`,
  `DottableGlyphAppearance`, `DynamicAttachment`, `EditableRun`, `EditAnswer`, `EditOutcome`, `EditRecorder`, `EditSession`,
  `ElementAppearance`, `ElementBounds`,
  `ElementChange`, `ElementInLine`, `ElementLocation`, `ElementSubstitution`, `ElementType`, `ElementWrite`, `Ending`, `EndingSectionRule`,
  `FermataAttachment`, `FileDate`, `GlissandoLoadPass`, `GlyphAppearance`, `GracePairLyrics`,
  `Hairpin`, `IndexedList`, `IntrinsicHeight`, `Key`, `KeyChangeElement`, `KeyChangeSite`,
  `KeyChangeStranding`, `KeyEdit`, `KeyInheritance`, `KeySignatureAppearance`, `KeySignatureExtent`, `KeyedMarks`,
  `Line`, `LineBudget`, `LineContent`, `LineDraft`, `LineJudgedPendingSpan`, `LineRange`, `LineRest`, `LineSpans`, `LineWidth`, `LoadSession`, `Lyric`, `LyricAt`, `LyricChain`,
  `LyricEdit`, `LyricLoadPass`, `LyricPosition`, `LyricRun`, `LyricWrite`, `LyricsSource`, `MarkDamage`,
  `MarkEnds`,
  `MetronomeAttachment`, `MetronomeMarks`, `ModificationRule`, `ModificationRules`,
  `ModificationSession`, `MonthStyle`, `MusicCredit`, `MusicSource`, `MutationReplayer`,
  `NestingCounter`, `NotatableValue`,
  `NoteElement`, `NoteValue`, `NoteheadAppearance`, `OffsetMark`, `OpName`, `PartialDate`, `PendingBeam`, `PendingEnding`,
  `PendingHairpin`, `PendingMarks`, `PendingSpan`, `PendingTie`, `PendingTrill`, `PendingTuplet`, `PersonYears`, `PitchClass`, `PixelDistance`, `PlainGlyphAppearance`,
  `PlayOrder`, `ProjectedEdit`, `ProjectedElements`, `ProjectedLine`, `ProjectedSong`, `ProvisionalInsertion`, `ProvisionalPitchShift`, `ProvisionalStamps`,
  `QuarterNotesPerMinute`, `RecordedChange`, `RedundantKeyRule`, `RefusedSongException`, `RepeatSections`,
  `ReportedChange`, `RestElement`, `SamePitchGracePairException`, `SamePitchRule`, `Script`, `Size`, `Slide`, `Song`, `SongLoad`, `SongMetadata`,
  `SongNumber`, `SongStartRule`, `SongSubtitle`, `SongTitle`, `Span`, `SpanLoadPass`, `SpanOutcome`, `Spanning`,
  `SpeedOutOfRangeException`, `SplitWords`, `Ss`, `StaffElement`, `StaffElementRun`, `StartingMark`, `Stem`, `StoredLayout`, `StrandedKeyChangeException`, `StructuralElement`,
  `Syllabic`, `SyllabicSequence`, `SyllableEnd`, `SyllableText`, `Tempo`,
  `TempoChangeAttachment`, `TempoMap`, `TempoMarking`, `TerminalLoadPass`, `TerminalMaintainer`, `TerminalType`, `TextRule`, `Tie`, `TieLoadPass`, `TieReach`,
  `TieRule`, `Trill`, `Tuplet`, `TupletGrade`, `TupletLoadPass`, `TupletNormalTime`,
  `TupletValidator`, `UserOffset`, `ViewPx`

## Carry-forward findings

Facts a completed or in-flight pass established that a later pass owns. Nothing
speculative belongs here, and nothing that the *current* pass could fix belongs
here either — a finding inside a pass's own reach is fixed in that pass, while
the reason for it is still in hand.

- **→ The work of GitHub issue #877.** A grace note with no glissando is valid, and how it sounds is
  not decided: do not ask about it, and do not change it, without the support of unpaired grace notes.
  `MidiSequenceBuilder.play` (`midi/MidiSequenceBuilder.java:151`) holds the pitch of every grace note,
  with or without a glissando, and `strike` (`:203`) slides the next struck note from it and strikes
  that note softer. `play` forgets the pitch at the first element of a line and where playback jumps
  (`:163-165`), but not at a rest or a bar line. The contract of `MidiSequenceBuilder.build` speaks only
  of a grace note with a glissando. No test states how one without a glissando sounds. The issue's text
  names `LineTrackBuilder.addNoteMessages`, which is now this code.
- **→ Pass 26f11.** `e2e/PlaybackTest` was added by pass 27, and its driver `e2e/PlaybackDriver` changed
  by it. Both are untriaged: their subject is playback on the score, through `PlaybackController`.
- **→ Any pass that changes `dom/Beam`.** `Beam.Member.stub()` (`dom/Beam.java:442`) answers
  `Stub.NONE` when no run of the member is single (`hasStub`, `:458`). A member that is alone in a run
  always has a stub, but the type does not say so, so `NoteSpanBuilder.hookValue`
  (`io/musicxml/NoteSpanBuilder.java:108`) needs a `NONE` arm, which throws
  `IllegalStateException("a member alone in a run always has a stub")` (`:112`); `beamValues`
  (`:102`) reaches it only when `run.isSingle()`. `ui/renderer/BeamGroupRenderer.java:218-223` also
  switches on `stub()`, so `NONE` has a real reader there. A type that hands the writer a member known
  to be alone in its run (for example from `MemberRun.isSingle`, `dom/Beam.java:527`) would remove the
  writer's arm.
- **→ Pass 23a.** `ui/dialog/ResolutionDialog.form` is orphaned: no
  `ResolutionDialog` exists in Java anywhere in `src`, and the 9KB GUI-designer
  file was last touched by `6c849acd`, the pre-2.0 legacy import. Dead through
  the entire rewrite.
- **→ Pass 28a.** `Prefs.resetAll()` has no production caller and is the only
  producer of `PrefsKey.ALL`; delete both, with `PrefsTest.testResetAllNotifiesEveryView`, the
  `PrefsKey.ALL` branches in `UIAction.prefsDidChange` and `ScoreViewController.prefsDidChange` that
  exist only to catch it, and the comment in `ScoreViewController.prefsDidChange` that names `resetAll()`.
  `Prefs.reset` has no production caller either. The load pipeline is part of `Prefs`'s constructor, so a
  test cannot build one: extract a `PrefsStore`, constructed from a path, that the pipeline runs against.
  `Prefs.reset` goes when tests can build their own store, together with the word `reset` in the class
  Javadoc of `Prefs` and in the Javadoc of `putMap`. Until then the clean-up of tests calls it. The store
  needs a test of an empty file, of text that is not JSON, and of JSON that is not an object: each starts
  with no stored values.
- **→ Pass 28a.** Pass 29 sealed the value types of `binding` (`binding/ObservableValue.java:29`,
  `binding/Property.java:25`, `binding/StoredProperty.java:29`), so the `PrefsStore` that this row
  extracts cannot implement one. It offers its values as `ViewProperty`, and `ViewProperty.stored()`
  gives the `StoredProperty` that `Prefs.intProperty`, `booleanProperty` and `choiceProperty` return.
  The compiler does not enforce one rule: every property of one key comes from one `ViewProperty`
  (`Prefs.storedView`, `prefs/Prefs.java`), so that a write through one notifies the others. Keep one
  view for each key however the values are stored.
- **→ Pass 28a.** `prefs/JsonValuesTest` was added by pass 29, for a list with an item that is not a JSON
  primitive, and `prefs/PrefsTest` was changed by it. Both are untriaged.
- **→ Pass 25.** `ui/component/InputUtilsTest` was added by pass 29, for the two-line filter of the title
  field (`ui/component/InputUtils.java`), and is untriaged. The pass also changed `e2e/AppDriver` (the
  simulated click releases the mouse button) and `e2e/ScoreDriver` (it reads the selection).
- **→ Pass 28a.** A value of the wrong kind in a `prefs.json` that was edited by hand, such as text
  where a number belongs, loads. The first read of it through `Prefs.getInt`, `getBoolean`,
  `intProperty` or `booleanProperty` then throws `ClassCastException`, which can be at the start of
  the application. `Prefs.loadStore` must leave such a value out, so that the preference reads as its
  default, as it does for a damaged list. It waits because the load cannot tell the right kind: a
  `PrefsKey` does not carry the type of its value, and whether it does is this row's decision. The
  kind of the default does not give it either: the default of `playbackVolume` is a number, while
  `Prefs.choiceProperty` stores the choice as text. A reader of a choice preference must also supply
  the type of the value, as in `Prefs.choiceProperty(PrefsKey.APPEARANCE, Appearance.class)` and
  `Prefs.getChoice(PrefsKey.APPEARANCE, Appearance.class)`. `AppearanceManager`, `PreferencesDialog`
  and the e2e helper `AppearanceDriver` read `PrefsKey.APPEARANCE` in this way.
- **→ Pass 28a.** `RecentDocumentsManager.resetForTest`/`reloadForTest` are
  deleted — both had zero callers once the test vault was retired. What remains
  is the shaping: `loadFromPrefs`'s logic (stored strings in, existing paths
  out) wants to be a static `readRecents` function, not a constructor step. The
  extraction is still there, now with its test justification removed from the
  Javadoc rather than acted on.
- **→ Pass 25r, Pass 25z.** `MainFrame.clearStartupErrorsForTest` and
  `PreviewElementManager.resetOverlaysForTest` are deleted, along with seven
  more dead members on `PreviewElementManager` and two on
  `PreviewOverlayRegistry`. The state they reached is untouched and still
  process-global: extract a `StartupErrorQueue` that `MainFrame` owns an
  instance of (25z); move overlay ownership onto `OverlayHost`/`ScoreView` so a
  discarded view takes its overlays with it (25r).
- **→ Pass 25r.** `PreviewElementManager` subscribes in its constructor, and
  `SongScribe.buildMainWindow` (`SongScribe.java:211`) constructs the one
  instance and drops it, since the bus holds it strongly. A headless conversion
  never calls `buildMainWindow`, so it subscribes no preview handler. The
  instance exists only to be subscribed: all of its state — `hover`,
  `currentMouseLine`, `currentMouseXSs` — is `private static`, and 31 static
  methods, which 11 other files call, read and write it. That is the state of a
  singleton with no singleton to own it. Make it instance state of one owned
  instance, per `guides/conventions/singletons.md`, or move it to the owner the
  overlay finding above names, so a discarded view takes its hover state with it.
- **→ Pass 30.** The fatal-error path assumes a display, and the open question is
  **how does an entry point without a display report and terminate a fatal
  error?** `RuntimeError.exit` routes unconditionally through
  `OptionDialogs.showFatalErrorMessage`, i.e. a modal `JOptionPane`, and it
  is called from far more than a throwing `@Handler`. Answered once at the
  boundary, four production members stop being back doors:
  `OptionDialogs.setSuppressDialogs` — `public`, documented "for testing" —
  `RuntimeError.setExitHandlerForTesting`, `RuntimeError.resetAlertShownForTesting`
  and `SongScribe.logBanner`. None is dead: `UnitTest`, `E2ETest` and
  `RuntimeErrorTestHelper` call the first three, and `logBanner` is `public` for
  `UnitTest` and `E2ETest` alone — no caller outside its own class is production.
  They are test-only production surface rather than removable code, and the
  boundary this pass installs is what the test bases should be using instead.

  The message bus takes the same answer: `MessageCenter.exitOnPublicationError`,
  the application's policy for a handler that throws, calls `RuntimeError.exit`.
- **→ Pass 30.** A fatal exit (`RuntimeError.exit`, which calls `System.exit` outside
  `Shutdown.requestQuit`) runs only the JVM-phase tasks, through the shutdown hook
  (`lifecycle/Shutdown.java:116-121`, contract at `:79-91`). The hook exists only once `Shutdown`
  is class-initialized (`lifecycle/Shutdown.java:38`). It runs no confirm task and no EDT task, so
  a dirty document is not offered for saving, and the only JVM task today,
  `MidiController::closeMidi` (`ui/playback/MidiController.java:245`), runs on the hook thread.
  Row 30 states whether that is the intended behavior of a fatal error.
- **→ Pass 24j.** `Actions` holds about 70 `public static` non-final fields that
  `Actions.initialize(MainFrame)` fills, under four suppressions: `NullAway.Init`,
  `StaticVariableMayNotBeInitialized`, `StaticNonFinalField` and
  `StaticVariableUsedBeforeInitialization`. A field read before `initialize()`
  is null while its type says it cannot be. That is the *constructible before
  usable* lifecycle defect in `design.md`.
- **→ Pass 21.** `ui/clipboard/FragmentTest` (the glissando of a copied note, and the bar in front of
  a key change that restates the key) and `ui/clipboard/PasteSpanReconciliationTest` (one test of
  an accepted span in place of two) were changed by pass 12c and are untriaged. Pass 12d also
  changed `FragmentTest`, for the leading barline that a reduced fragment drops.
- **→ Pass 23e, Pass 23g.** `ui/dialog/KeyChangeDialogControllerTest` (23e) was changed by pass 12d, and
  `ui/dialog/SongSettingsControllerTest` (23g) by pass 12e. Pass 15b changed both again. Both are
  untriaged.
- **→ Pass 25o.** `ui/component/ReportPanelStatusTest` was changed by pass 15b and is untriaged.
- **→ Pass 25o.** `EditWasReplayedNotification(Song, MutationBatch)` is one type for undo and for
  redo, and `ReportPanel.editWasReplayed` (`ui/component/ReportPanel.java:193`) is its only handler.
  It reads neither the song nor the batch: it clears the change report. A direction (undo or redo)
  on the message is state with no reader, so pass 15b refused it. Add one only together with a
  handler that branches on it. The poster is `EditSession.deliver` (`dom/EditSession.java:209`); both
  replays reach it through `DeliveredEdit.undo` and `DeliveredEdit.redo` (`dom/DeliveredEdit.java:63`,
  `:76`).
- **→ Pass 25i, Pass 25z.** `SongDocument` (`SongDocument.java:69`) (25i) builds the song's one `UndoHistory`.
  `MainFrame.java:873` (25z) and `RevertToSavedAction.java:62` (row 24g) are the only handlers of
  `ModifiedStateDidChangeNotification`.
- **→ Pass 22, 23b, 23d, 23e, 23g, 24a, 24b, 24c, 24d, 24e, 25p, 25r, 25v, 26f1.** The name of an undo step is an `OpName` (`dom/OpName.java`), made
  only from a `Strings` key. A key is turned into an `OpName` where the edit is named.
  `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves one of these
  keeps the type. The producers outside `undo` and `dom`:
  - rows 24a to 24e, actions (24a holds `UIAction`; 24b holds `ElementTypeAction`; 24c holds the
    accidental, articulation, dynamic, fermata and dot actions; 24d holds the trill, ending,
    notation, stem and tuplet actions; 24e holds the paste, cut and line actions):
    `UIAction.setUndoOpName(@Nullable OpName)` (`ui/action/UIAction.java:425`) and
    its 13 callers (`TrillAction.java:59`, `ElementTypeAction.java:239`, `PasteAction.java:48`,
    `FirstSecondEndingAction.java:42`, `InsertLineAction.java:62`, `ToggleNotationAction.java:160`,
    `AccidentalAction.java:161`, `ArticulationAction.java:85`, `StemDirectionAction.java:75`,
    `CutAction.java:50`, `DynamicMarkingAction.java:104`, `FermataAction.java:49`,
    `DotAction.java:92`); the `getUndoOpName` overrides `TupletAction.java:122` and
    `ElementTypeAction.java:288`; `TupletAction.baseAddKey()` (`:127`) holds a key until then.
  - rows 23b, 23d, 23e and 23g, dialog controllers: `AnnotationController.java:49`,
    `BeatChangeController.java:44`, `TempoChangeController.java:48`, `SongTempoController.java:58`
    and the abstract `AttachmentDialogController.opName(AttachmentOp)` (`:74`) (23d);
    `KeyChangeDialogController.java:140-152` (23e); `SongSettingsController.java:101` (23g); and
    `DocumentDialogController.edit(OpName, …)` (`:69`) (23b).
  - rows 25p, 25r and 25v: `ScoreViewController.java:549`, `:582`, `:621` (25v);
    `LyricEditor.java:810` (25p); `PreviewElementInserter.java:191` (25r).
  - rows 22 and 26f1: `ui/MusicEditOperations.java:285` (`Applicable.nameKey()` holds a key until
    then) and `ui/SlideOperations.java:115` (26f1); `ui/edit/PasteModeManager.java:92` (22).
- **→ Pass 25r, Pass 25v.** `PreviewElementManager` follows a zoom because its constructor observes
  `ScoreView.zoomPercent()` (`ui/component/score/PreviewElementManager.java:109-110`). Keep that observation
  out of `ScoreView`: a `ScoreView` with no main window, as a headless conversion makes it, must subscribe no
  preview handler. Design pass 26b put it there on purpose.
- **→ Pass 25v.** `ScoreView.applyZoomPercentAndReanchor` (`ui/component/ScoreView.java:858`) reads the
  largest scroll position after the new layout, because a zoom can show or hide a scroll bar. No test covers
  that: `ZoomAnchorTest` gives the largest scroll position to `ZoomAnchor` directly.
- **→ Pass 25v.** `ScoreView.setActiveScript` (`ui/component/ScoreView.java:599`) has no caller, so
  nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans a control that
  changes the script shown. `SongDocument` holds the active script.
- **→ Pass 25r.** In `e2e/BarlineClickTest`,
  `testAnOpeningRepeatClickedOnTheNoteAfterAClosingRepeatLeavesOneSignAndOneUndoRestoresTheNote` and
  `testTheFallKeyAfterAJoinInASpaceLeavesTheNextNoteAsItWas` are untriaged: their subject is the
  click of `PreviewElementInserter`.
- **→ Pass 25s.** `e2e/SongSettingsDialogTest.testADoubleClickOnTheBlockOpensTheAttributionTab` is
  untriaged: its subject is the double-click on the attribution block, which opens Song Settings.
- **→ Pass 25o.** `e2e/ChangeReportTest` is untriaged: its subject is the change report in the
  Messages panel.
- **→ Pass 25o.** `ui/component/ReportPanel` reads `report/ReportRow` and is not reviewed;
  `ReportStatus` is reviewed (pass 32), so row 25o takes `ReportPanel` alone. Pass 32 settled the rows
  it reads; do not reopen them. A row holds its source (`ChangeRow(ReportedChange)`,
  `LintRow(LintFinding)`) and derives every text from it, so a test or a caller never builds a row
  from texts. `ReportRow.location()` is `@Nullable` on purpose: a change may have no place
  (`ReportedChange.where()`), and `CellRenderer` (`getListCellRendererComponent`) hides the place
  line for `null`. `LintRow.location()` is total and stays answerable after an edit removes the
  element, because `LintFinding.location()` holds the place from when the finding was made.
  `ReportPanel.showRows` restores the selection of a change row by record equality of
  `ReportedChange` (`heading`, `reason`, `where`): an equal row of the new report is the same row to
  the user, and it has no other identity. Its `index >= 0` guard is reached by an edit that removes
  the change. `showSelectedMark` passes `null` to `LintMarkSelectionDidChangeNotification` for a row
  that is not a lint row. The badge `switch` over `ReportRow` in `CellRenderer` is exhaustive, so a
  new variant must be handled there and in `ReportStatus.from`. The panel's Javadoc states that a load
  whose `ReportStatus` is `EMPTY` hides the panel.
- **→ Pass 21.** `Fragment.Reduction.withoutLeadingBreathMark` (`ui/clipboard/Fragment.java`) was
  added by pass 31 and has no test.
- **→ Pass 22.** `EditModeManager.renewPreviewElement` (`ui/edit/EditModeManager.java`) renews the
  preview note after an insertion through `ScoreActions.replacePreviewElement`, which does not ask
  what is under the pointer, because the layout does not hold the placed element yet. Pass 31
  made this change. `e2e/GraceEntryTest.testAGraceNotePressedBetweenTwoNotesWaitsThereForItsHost`
  covers the provisional placement; no test covers the renewal after an edit.
- **→ Pass 24d.** `e2e/CommandUndoTest.testUndoAndRedoOfTheCommandMoveItsCheckMarkOnTheSameSelection`
  is untriaged: its subject is the check mark of `TrillAction` and `TupletAction` after Undo and Redo.
- **→ Pass 25o, Pass 25p.** These e2e tests were promoted from manual checks and are untriaged against the
  design regime: `MessagesPanelDriver` (the driver), `MessagesPanelTest` and `ChangeReportTest` test the
  Messages panel (25o); `LyricEditorDriver` (the driver) and `LyricEditorTest` test the lyric editor
  (25p). Of `LyricEditorTest`, pass 9 triaged only the five methods that cross a line break:
  `testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore`,
  `testAHyphenOnALinesLastNoteOpensTheNextLineAndScrollsItIntoView`,
  `testAWordTypedAcrossTheBreakDrawsItsHyphenToTheLineEndAndInFrontOfTheNextSyllable`,
  `testAnUnderscoreOnTheLastNoteDrawsAMelismaOnTheNextLine` and
  `testBothLinesHighlightEachNoteOfAMelismaAcrossTheBreakWhilePlaying`. Pass 32 changed and added the parts of
  `MessagesPanelDriver`, `MessagesPanelTest` and `ChangeReportTest` that check a row's drawn text and
  place, with the fixture `SongFixture.RETIRED_ACCIDENTAL`; the rest of each is untriaged.
- **→ Pass 23d, Pass 23e, Pass 23g, Pass 23h.** These e2e tests were promoted from manual dialog
  checks and are untriaged: `AttachmentDialogDriver` (the driver) and
  `AttachmentDialogTest` (23d); `KeyChangeDriver` (the driver) and `KeyChangeTest` (23e);
  `SongSettingsDialogTest` (23g); `PreferencesDialogTest` (23h). Pass 27 added
  `PreferencesDialogTest.testAClickOnAnInstrumentStoresItAndTheScalePlaysOnIt`, which is untriaged too.
- **→ Pass 22.** `e2e/GraceEntryTest` was promoted from a manual grace-mode check and is
  untriaged. Pass 13 added the grace pitch cases, and pass 18c2 the case of a grace note pressed
  between two notes; they are untriaged too.
- **→ Pass 23c, Pass 23d.** Pass 18c2 added two cases to `e2e/SongTempoDialogTest` (23d), for when
  the checkbox is enabled and when the (none) row can be chosen, and changed
  `ui/dialog/TempoSectionTest` (23d) and `ui/dialog/OtherValueComboBoxTest` (23c). All three are
  untriaged.
- **→ Pass 28b.** The *Notes* cells of rows 25b and 25c say that `NonBlankGuard` and `InputUtils` read
  `StringUtils`, and each row waits for row 28b for that reason. The close out of pass 28b corrects
  the two cells for what the two types read after the pass. It also adds each type that the pass
  created in `ui/component/score` to *Reviewed*, because rows 25f to 25v name the types of that
  package one by one.
- **→ Pass 29.** The *Notes* cell of row 29 says that `Controls` reads `TickSlider` (25d) and that
  `Widgets` reads `TitlePreview` (25f), and row 25d is *Independent*. The close out of pass 29
  corrects the cells of rows 29, 25a, 25c and 25d for which type reads which after the pass: a
  widget of row 25c or 25d that reads a `binding` type waits for row 29. It also adds each type that
  the pass created in `ui/playback` to *Reviewed*, because rows 26f10 and 26f11 name the types of that
  package one by one.
- **→ Pass 25x.** `MenuWillOpenNotification` is posted by `BasePopupButton.popupMenuWillBecomeVisible`,
  and no handler takes it as its parameter type. Unless a catch-all handler reads it, it is dead.
- **→ Pass 20.** `Selection.Range.splicedFor` (`ui/selection/Selection.java:120`) is an exhaustive
  switch over `Mutation` with no `default` arm. A new mutation that moves element indices compiles
  there only after the selection pass decides how it splices.
- **→ Pass 24a, Pass 24c.** An action never writes the live element. `UIAction.ElementModifiable.writeFor`
  (`ui/action/UIAction.java:186`) answers an `ElementWrite<? super E>` for an element; `plan`
  applies it to a stand-in clone through `ElementWrite.applied`, and the plan's mutation lands it
  through `Line.write`. The six implementers (`DotAction`, `NoteOnlyAction`, `ArticulationAction`,
  `DynamicMarkingAction`, `AccidentalAction`, `FermataAction`) hold no `ElementField` set. An
  action the actions pass adds answers a write: the element setters are package-private in `dom`,
  so a direct write does not compile outside `dom`.
- **→ Pass 24c.** `e2e/CommandUndoTest.testOneUndoTakesBackTheChangeToTheNoteAndRedoMakesItAgain` is
  untriaged: its subject is the undo of a note command of the toolbar.
- **→ Pass 25q, Pass 25r, Pass 25v.** Two decisions of pass 13 bind the score components. The
  first binds row 25q. The second binds rows 25r and 25v.
  - The live pitch drag is `dom/ProvisionalPitchShift`: `moveBy` writes staff positions only, so
    no accidental sign changes while the mouse moves, and `commit()` records one undo step across
    every line of the group. `commit()` records nothing and leaves no undo step when the last
    `moveBy` distance is zero, so a caller commits at every release and never tests for movement
    itself. It has no `abort()`, because nothing cancels a drag. It has two callers:
    `NoteDragHandler` holds one from the press to the release
    (`ui/component/score/NoteDragHandler.java:143`, `:250`), and `PitchShifter.shiftPitch`
    (`ui/component/score/PitchShifter.java:62`) makes, moves and commits one for an arrow key. A
    cancelable drag adds the abort to the type, never a second live-write path in the UI.
  - The previews write their detached copies through `ElementWrite.writeDetached`
    (`ui/component/score/PreviewElementInserter.java:278-279`,
    `ui/component/score/PreviewElementManager.java:723`, `ui/edit/EditModeManager.java:245`), and
    `ScoreViewController.invalidateMetadataViews` (`ui/component/ScoreViewController.java:425`) is
    an exhaustive switch over the `DocumentMutation` records, so the planned editor for the under,
    Bangla and translated lyrics (`TODOS.md`) classifies its record there, as will an editor of the
    footnotes or the row height adjustment, which no plan names yet. `LyricsChange`, `FootnotesChange`
    and `RowHeightAdjustmentChange` have no edit that makes them today. The only reader of the row
    height adjustment is `HeaderBuilder` (`io/musicxml/HeaderBuilder.java:208`), so it changes nothing
    on screen; *Settled promises* (*Spacing*) states that it stays so until a UI edits it.
- **→ Pass 25q, Pass 25r.** `e2e/PitchMoveSignsTest` and
  `e2e/PreviewTest.testThePreviewFollowsThePointerWithItsDotAndSignAndTheStatusBarNamesEachPitchOnce` are
  untriaged: their subjects are the signs after a pitch drag or an arrow-key move (25q), and the hover
  preview (25r).
- **→ Pass 22.** `ui/edit/EditModeManager.java:245-246` writes the renewed preview element through
  `ElementWrite.writeDetached`. `ui/edit/GraceModeManager` holds the live grace note as a
  `dom/ProvisionalInsertion` (`ui/edit/GraceModeManager.java:88`), which commits or aborts it, and
  writes the glissando of a paired grace note through `Line.write` inside one modification bracket
  (`:612-628`). The edit-mode pass keeps the three routes: an element setter is package-private in
  `dom`, so no other one compiles.
- **→ Pass 28e.** The message bus becomes an object, in the pass that closes the last row with a
  static sender. `MessageCenter` builds the one production bus in a static field
  (`message/MessageCenter.java:35-36`, held by the private record `Installed`), and the
  package-private `MessageCenter.setBus` (`:45`) swaps it for the whole process for
  `src/test/java/songscribe/message/MessageCenterTestHelper.java` alone. The target:
  `SongScribe.main` builds one `new MessageCenter()`, whose public constructor fixes the
  exit-on-error policy inside `message`, and hands it to `MainFrame`, which hands it on to what it
  builds; a package-private constructor takes an `IPublicationErrorHandler` for the test helper;
  `MessageSubscription` takes the `MessageCenter` with its listener, and the process listeners move
  onto the instance. `setBus`, `Installed`, the static field, `NoOpMessageBus` and the helper's
  per-class swap then go, and each test class builds its own `MessageCenter`. Pass 14c decided
  that a request with one handler is a method call (no command goes through the bus), so the
  senders left are the notification posters. It waits because these senders have no constructor
  to hand the instance through, and whether each is an object is its own row's question:
  `prefs/Prefs` and `prefs/RecentDocumentsManager` (row 28a), `ui/playback/PlaybackController`
  (row 26f11), `ui/dialog/BaseDialog`'s visible-dialog counter (row 23a), `ui/action/Actions`
  (row 24j) and `MainFrame`'s `InstanceHolder` (row 25z). `dom/Song` builds its own `EditSession`
  (`dom/Song.java:106`, `:136`), so the instance reaches `EditSession` through `Song`. "A handler
  that throws is fatal" is one line of wiring and gets no test. Pass 30's entry on the fatal-error
  path is unaffected.
- **→ Pass 23a, Pass 24j, Pass 25z, Pass 26f11, Pass 28a.** Each of these rows owns a static sender on
  the message bus (see the **→ Pass 28e** entry on the bus as an object): `BaseDialog`'s
  visible-dialog counter (23a), `Actions` (24j), `MainFrame`'s `InstanceHolder` (25z),
  `PlaybackController` (26f11), `Prefs` and `RecentDocumentsManager` (28a). Decide whether the class is
  an object; if so, hand it its collaborators through its constructor, the `MessageCenter` among
  them.
- **→ Pass 25z.** `MainFrame.performStartupAction` (`ui/component/MainFrame.java:420`) is `static`,
  and its one caller is the static `MainFrame.main` (`:293`). It reaches the frame through
  `getInstance()` at `:429` and `:435`, to call `showOpenDialog()` and
  `openFile(File)`. Whether the startup action belongs to the frame object, and with it this
  `getInstance()` route, is the question of `MainFrame`'s `InstanceHolder` (`:440`) in the entry
  above.
- **→ Pass 24a.** `ui/action/PreferenceToggleActionTest` and
  `e2e/PlaybackTest.testTheButtonTogglesItsSelectedState` are untriaged: their subject is an action bound to a preference.
- **→ Pass 20.** `ui/selection/SelectionCoordinatorTest` and `e2e/SelectAllElementsTest` were added
  by pass 14c, and `ui/selection/RangeQueriesTest` was changed by it. Pass 18d added the cases of the
  redraw and of a line that moves to `SelectionCoordinatorTest`. The other cases are untriaged: their
  subject is the selection.
- **→ Pass 25v.** `e2e/ScoreModeKeysTest` and four methods of `e2e/CommandUndoTest`
  (`testMakeFirstSecondEndingAddsTheEndingOverTheSelectionAndOneUndoRemovesIt`,
  `testACrescendoOverThreeNotesAddsTheHairpinAndOneUndoRemovesIt`,
  `testToggleBeamOverTwoEighthNotesBeamsThemAndOneUndoRemovesTheBeam` and
  `testToggleTieOnTwoNotesOfOnePitchTiesThemAndOneUndoRemovesTheTie`) are untriaged: their subjects are the mode keys of the score, and the span and tie
  edits that the score's actions request.
- **→ Pass 25r.** `PreviewElementManager.songDidChange` (`ui/component/score/PreviewElementManager.java:170-171`)
  runs at `HandlerPriority.BELOW_LOW` through `AFTER_LAYOUT_INVALIDATION_PRIORITY` (`:96`), and
  its Javadoc (`:92-95`) needs only "after `ScoreViewController`'s handler", which runs at
  `ABOVE_HIGH` (`ui/component/ScoreViewController.java:123`, `:305`, `:310`). Pass 14a checked
  `reanchorPreviewElement` and `EditModeManager.songDidChange`: nothing the reanchor reads is
  written by a `LOW` handler there. These `SongDidChangeNotification` handlers were not traced:
  `ui/component/TupletPopupButton.java:78` (`LOW`), `ui/action/TrillAction.java:91` (`LOW`),
  `ui/action/TupletAction.java:105` (`LOW`), `ui/selection/SelectionCoordinator.java:582` (`HIGH`)
  and `ui/selection/ActionReflector.java:229` (`LOW`, and `message/HandlerPriority.java:13-14`
  names it as relying on `LOW`). At one level their order is undefined. `BELOW_LOW` has no other
  production use, so a move to `LOW` deletes the level.
- **→ Pass 20.** `SelectionCoordinator.dispose` has no production caller, only a test and a Javadoc link.
  Its owner `ScoreView` is a process listener (`ui/component/ScoreView.java:223`), so
  `SelectionCoordinator` and `ActionReflector` look like process-lifetime classes implementing
  `Disposable` (`lifecycle/Disposable.java:26-27` bars that). The owner decides whether each has an
  owner, and whether it stays reachable.
- **→ Pass 20.** `SelectionCoordinator.spliceElementRange` (`ui/selection/SelectionCoordinator.java:349`)
  folds the selected range over `notification.getBatch().mutations()` with
  `Selection.Range.splicedFor(Mutation)` by hand. A `Range.splicedFor(MutationBatch)` would own the
  fold, including the end-of-range backstop the method's Javadoc keeps. It belongs on `Range`,
  which pass 20 owns, and not on `MutationBatch`, which would then depend on `ui/selection`.
- **→ Pass 20.** `RangeQueries.trillOver` (`ui/selection/RangeQueries.java:497`) narrows the selection to
  its first and last pitched note with two loops of its own, then calls `Trill.spanning`. Which selected
  elements a span covers is a rule of the span: `RangeQueries.firstSecondEnding` (`:485`) only delegates
  to `Ending.spanningContentOf` (`dom/Ending.java:150`), which narrows with
  `StaffElementRun.firstIndexFrom`. The correct structure is a factory of `Trill` that takes the
  selected range, to which `trillOver` delegates.
- **→ Pass 22.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. This row's caller: `ui/edit/EditModeManager.java:110`.
- **→ Pass 24b, Pass 24j.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/action/Actions.java:406` (24j),
  `ui/action/NonDurationActionGroup.java:43` and `ui/action/DurationActionGroup.java:36` (24b).
- **→ Pass 25n, Pass 25o, Pass 25r, Pass 25v, Pass 25w, Pass 25x, Pass 25y, Pass 25z.** The bus holds a
  process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/component/score/LintCalloutController.java:75` (25n),
  `ui/component/ReportPanel.java:179` (25o), `ui/component/score/PreviewElementManager.java:104` (25r),
  `ui/component/ScoreViewController.java:152` and `ui/component/ScoreView.java:223` (25v),
  `ui/component/StatusBar.java:91` (25w), `ui/component/TupletPopupButton.java:48` (25x),
  `ui/component/ModeCycleButton.java:61` (25y), `ui/component/MainFrame.java:241` (25z).
- **→ Pass 26f9, Pass 26f11.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/menu/MenuController.java:82` and
  `ui/platform/mac/MacNativeMenuController.java:56` (26f9), and
  `ui/playback/PlaybackController.java:133`, the nested `PrefsListener` (26f11).
- **→ Pass 25v.** `ScoreViewController.songDidChange` collects the lines a change reaches in its
  own loop over `batch.mutations()` (`ui/component/ScoreViewController.java:378`), and
  `invalidateLyricTextViews` filters the batch in its own loop (`:453`). Pass 14b refused a
  method on `MutationBatch` that folds a caller's function over the mutations: its whole
  contract would come from the function, so the batch would own no invariant in it. The
  per-mutation reaches have their owners, `dom/TieReach.reach` and `KeyInheritance.keyMoveReach`.
  `MutationBatch` takes a query only when it can be stated without a caller, as `linesTouched`,
  `deletes` and `hasMutationOf` are.
- **→ Pass 25n, Pass 25o, Pass 25v, Pass 25x, Pass 25z.** The types of these rows that read the
  notifications below are `LintCalloutController` (25n), `ReportPanel` (25o), `ScoreView` and
  `ScoreViewController` (25v), `TupletPopupButton` (25x) and `MainFrame` (25z).
  `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` hold no
  song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the
  song because no handler of the three read it; the song is on `SongDidChangeNotification`,
  which is posted with the mutations of that song. A handler of a load reaches the new song
  through the view. A pass gives either notification a song only together with a handler that
  reads it.
- **→ Pass 28d.** `DocumentFonts` (`font/DocumentFonts.java`) was changed by the `/check` of pass 16d1. For
  each `FontKey` it holds the `DocumentFont` that the document states (a name and a `FontSize`) and the
  installed `Font` that draws it, resolved once when it is built: `get` answers the stated font, which a
  save writes, and `getFont` the drawing font, a substitute where the name is not installed. Equality is
  of the stated fonts. `stating(Map<FontKey, DocumentFont>)` builds it from what a file states and takes
  `defaultFont(FontKey)` for a role the map lacks. `HeaderBuilder` writes the name and the size from
  `get`, and bold and italic from `getFont`. `withFont(FontKey, DocumentFont)` has six callers, two in
  each song settings tab. `DocumentFont` and `FontSize` are reviewed; the row reviews the rest of
  `DocumentFonts` against that split.
- **→ Pass 23f, Pass 23g.** The `/check` of pass 16d1 (commit d88aa4fb1) changed `ui/dialog/FontSettingRow`
  and the three song settings tabs (`SongSettingsTitleTab`, `SongSettingsFontTab`,
  `SongSettingsAttributionTab`), which are in row 23g, and `ui/dialog/fontchooser/panes/SizePane`, which
  is in row 23f. Each tab holds a `DocumentFont` for each role.
  `FontSettingRow` writes the chooser's font only when it differs from the font the chooser opened with,
  so a name that is not installed survives OK and a cancelled chooser. `SizePane` takes its bounds from
  `FontSize.MIN` and `FontSize.MAX`. `ui/dialog/SongSettingsControllerTest` was changed again and is
  untriaged.
- **→ Pass 26f1.** `Line.addTie` (`dom/Line.java:666`) returns without a change for an anchor that is already
  tied, and its Javadoc states that. No reader reaches the return: `SpanPairing` gives one `PendingTie` for
  each note that starts a tie, and `LineIO` holds its tie anchors in a set (`io/LineIO.java:124`). The one
  caller that can is `MusicEditOperations.toggleTieBetween` (`ui/MusicEditOperations.java:182-190`), when
  `toggleTie` (`:154`) runs for a range that `RangeQueries.canToggleTie` would refuse. Row 26f1, with the
  contract of `canToggleTie` from row 20, decides whether every route to `toggleTieBetween` is gated; if so,
  an untied anchor becomes the precondition of `addTie`, the return becomes a throw, and the Javadoc
  sentence goes.
- **→ Pass 25v (Score view).** `ScoreView.openFile` (`ui/component/ScoreView.java:281-347`) is the one
  place that turns a `SongLoadResult` into an alert: one exhaustive `switch` over the ten results, each case
  writing its own log line and yielding `refuse(...)` (`:349`), which shows the error alert under
  `Strings.ALERT_TITLE_FILE_ERROR` and returns `false`. Pass 16e kept it so, and rejected two alternatives: a
  wrapper type around the load result (only this method would read it, and it would dispatch the same cases
  again), and a result variant for a line wider than every page (`PageModel.fitsEveryPageSize`, tested in the
  `Success` case at `:289`), which would give `io` its first dependency on `layout`. `Success` means "the file
  reads", not "the file opens". Do not add a second switch, a wrapper, or an alert with its own title: the
  title is a settled promise (see *Files that cannot open* in *Settled promises*). `OpenFileTest` holds
  three methods for a refused file on purpose: one that proves the wiring (an invalid MusicXML file), the line too wide for every
  page (the one refusal of a file that loaded), and a foreign file that names no software (the one case that
  chooses its text). `SongFileLoaderTest` proves which result each file gives. Add no e2e method for another
  result, and no unit test that lists the alert of each result: choosing a message for a result is display
  wiring.
- **→ Pass 25z (Main window).** `MainFrame.openFilters` builds the Open dialog's filters from
  `SongFormat.values()` and labels each through an exhaustive `switch`, so a format the loader reads cannot
  be missing from the dialog; the labels stay in `MainFrame` because the user reads them, and the save
  dialog keeps `FileExtensions.MUSICXML`, which is what a save appends. A failed save stays one
  `IOException` out of `SongFileWriter.write` with one handler in `MainFrame.writeSong`: pass 16e refused a
  sealed result for the save, because a caller that ignores a returned value compiles and would go on to
  `document.markSavedTo`.
- **→ Pass 24g (File commands), and pass 25z for `MainFrame`.** No code asks whether a file exists before it
  opens it. `OpenRecentAction.performAction` (`ui/action/OpenRecentAction.java`) and the
  `OPEN_MOST_RECENT` case of `MainFrame.performStartupAction` (`ui/component/MainFrame.java`) only call
  `MainFrame.openFile`; `SongFileLoader` answers `SongLoadResult.FileNotFound`, `ScoreView.openFile` shows
  the alert, and `MainFrame.openFileAndUpdateRecents` drops the file from the recents. Pass 16e deleted an
  existence check from each, because a file can vanish between a check and the read, and each check showed
  its own alert. Do not add one back: the *Settled promises* lines on a missing file depend on it.
- **→ Pass 25v.** *Settled promises* (*Page and display*) says that a score at 100% is life-size on
  every display. Each conversion of `ViewScale` (`ui/ViewScale.java`) holds `DISPLAY_FACTOR`, which comes
  from `GraphicUtils.physicalDpi()`, the physical dpi of the main display when the app started. A window on
  another display, or a main display changed while the app runs, is not life-size. The score view
  decides whether its scale follows the screen that holds its window, as MuseScore's does
  (`QScreen::physicalDotsPerInch` of the window's screen).
- **→ Pass 18i3, 18i4, 18i5, 18l, 18n.** `Footprint` (`layout/Footprint.java:28`) is absolute on the
  line; `StaffExtents.ySet` and `yGet` clamp it to the line as it is. `CollisionRegion`
  (`layout/CollisionRegion.java:27`) is an offset from its mark's top-left corner;
  `CollisionRegion.footprintAt(markXSs)` converts. `CollisionRegion` holds no `Footprint`, because a
  relative X would then sit in a type that every reader takes as absolute. Do not merge them, and do
  not make `CollisionRegion` a `BBox`: `BBox` is glyph ink about a glyph origin, and a region is a
  reservation that need not be ink, such as a text line box. Settled at pass 18c1.
- **→ Pass 18i3, 18i4, 18i5, 18l, 18n.** The components of `Footprint` and `CollisionRegion` stay bare
  `double`s with the `Ss` suffix. Operations that build one from another value are on the records:
  `Footprint.spanning(leftXSs, rightXSs)`, `expandedBy` and `rightXSs`; `CollisionRegion.footprintAt`,
  `bottomYSs`, `rightXSs` and `translateYSs`. The sites that remain construct from named locals or
  constants (for example `NoteAttachedStacker.java:230,301`, `StackingLayer.java:78`,
  `VerticalStackingCalculator.java:100,149`, `DynamicGeometry.java:93`). A role type for each component
  was refused because each construction site would wrap a bare `double` in place (for example
  `StackingLayer.java:78`), so a transposed argument still compiles: the role types prevent nothing.
  Do not reopen it for a call site that transposes two arguments.
- **→ Pass 18n.** `NoteGeometry.centeredOverNotehead` (`NoteGeometry.java:102`) and `ElementAtColumn`
  move to `NoteAttachedStacker`'s package: `NoteAttachedStacker` is the only caller (`:388`, `:420`,
  `:470`), and `ElementAtColumn` exists for this operation alone. `getNoteheadCenterXSs` and
  `centeredOffsetSs` stay in `NoteGeometry`, because `DynamicGeometry.java:77` and
  `TrillGeometry.java:39` call `centeredOffsetSs`. Settled at the map of pass 18c.
  `guides/subsystems/line-layout.md:29` lists `ElementAtColumn` under its membership; delete that line
  when the type moves. Until then `ElementAtColumn` sits in `songscribe.layout` unchanged: a record of
  `E extends StaffElement element` and `double columnXSs`, with two users, `NoteGeometry.java:102` and
  `NoteAttachedStacker`.
- **→ Pass 18m.** `LayoutResult.getBeamLayout` (`LayoutResult.java:204`) is `@Nullable`, and its
  readers fall back to a stem-tip estimate on null: `BeamGroupRenderer.java:74-84,141-147,179-183`,
  `StaffElementRenderer.java:195-200`, `HitRegionBuilder.java:228-232`. No production path reaches the
  null: `LayoutResult.builder` has one production caller (`LayoutEngine.java:168`), `calculateBeams`
  puts a layout for every beam in the line's registry (`:408`), and `LineComponent` lays the line out
  before it paints (`ui/component/score/LineComponent.java:278-280`). The estimate breaks the rule of
  `guides/subsystems/line-layout.md` that the renderer measures nothing. Decide it with
  `getStemLayout` (`:212`), which has the same form, at step 3.
- **→ Pass 18m.** `layout/EndingInkRectTest` belongs to Layout result: no type of the row carries its
  name, and it is not a test of `EndingBracketGeometry` (18i5).
- **→ Pass 18i5.** `EndingBracketGeometry.computeCollisionRegions` (`EndingBracketGeometry.java:184`)
  returns the regions of the whole ending (both brackets) as one `MarkRegions`, measured from
  `inkLeftXSs`; every region of an ending describes ink. A producer of a mark's regions keeps two facts,
  which `MarkRegions` rejects when broken: its highest region starts at vertical offset 0 and its leftmost
  at horizontal offset 0.
- **→ Pass 18i5.** The ending system owns the whole horizontal ink of an ending, as one `Footprint` of the
  `BracketRange.Pair`: `HairpinEndpoints.footprint` and `TrillGeometry.inkExtentSs` return a `Footprint`
  too. Today `EndingBracketGeometry.inkLeftXSs` gives the left edge, and
  `LayoutResult.DecorationLayout.Volta.widthSs` (`layout/LayoutResult.java:632-635`) computes the right edge
  from the second bracket and `HALF_STROKE_SS`. `Volta` reads the footprint. Settled at the map of row 18i.
- **→ Pass 18i4.** `SpanEnd` stays one type, in the hairpin system. Its three readers are
  `HairpinEndpoints`, the tuplet's `StructuralStacker.boundEdgeXSs` and `TieLayout.attachedXSs`.
  `HairpinEndpoints` and `TieLayout.attachedXSs` also call its `inwardSign()`. Settled at the map of row 18i.
  `SpanEnd` holds only what its three readers share; the predicate for a hairpin that meets another stays in
  `HairpinEndpoints`.
- **→ Pass 18i4.** The tuplet system owns the slope and the clearance of the bracket: `computeTupletSlopeDySs`
  (`layout/stacking/StructuralStacker.java:302`), `boundEdgeXSs`, `computeTupletClearanceLeftYSs` (`:172`),
  and the records `BracketLine` (`:218`) and `ScriptObstacle` (`:276`) move to `layout`. The stacker keeps
  `rawObstacleTopSs` and `scriptObstacles`, and passes the obstacles in. `columnTipTopSs` (`:230-232`) reads
  `StackingUtils.STAFF_TOP_Y_SS` and `TUPLET_STAFF_PADDING_SS`; step 2 of that pass places the two. Settled
  at the map of row 18i.
- **→ Pass 18i4.** One rule gives the bound edge of one column for a `SpanEnd`: at the left, the notehead
  width less the stem thickness for an up-stem, and otherwise 0; at the right, the notehead width.
  `StructuralStacker.boundEdgeXSs` (`:357-374`) is that rule. `TupletGeometry.bracketLeftEdgeXSs`
  (`TupletGeometry.java:109-113`) states it again and then subtracts `ARM_EXTENSION_SS`. The two are not
  equal: the first reads the first column that is not a rest, and the second reads the tuplet's anchor, so
  they differ where the tuplet starts on a rest. The up-stem test goes on the note element, and
  `Tuplet.anchorStemUp` (`dom/Tuplet.java:134`) delegates to it. Settled at the map of row 18i.
- **→ Pass 18i4.** `StructuralStacker.computeTupletSlopeDySs` has a `size() < 2` guard that its own comment
  says the load already rejects. Decide it at step 3.
- **→ Pass 18m.** `SlideLayout` and `TieLayout` (`layout/TieLayout.java`) are top-level types, and each is
  both the computed geometry of its mark and the result that `LayoutResult` stores. Do not nest either in
  `LayoutResult`: the two would then depend on each other. Do not move the computation of either to a class
  of its own. The constructor of `SlideLayout.Glissando` is private, and only the factory beside it stops a
  glissando that is too short to draw. The constructor of `TieLayout` is private, and only `TieLayout.of`
  (`:115`) seats a tie and refuses one with no room. A public record `TieLayout` beside a class that computes
  it was refused: every reader and test could then build a tie that no rule seated.
  `LayoutResult.tieLayouts()` therefore holds no layout for a tie that `of` refused.
- **→ Pass 18j.** One placing operation in Horizontal spacing writes a column's X: it runs the solve,
  pins at the staff end the terminal of the last line or the bar before a cautionary, and applies the
  notator's nudges. It answers the element that it pinned, which `HorizontalPlacement` records.
  `ElementColumn` holds the X that spacing solved and the nudge apart. `LayoutEngine.placeColumnsHorizontally`
  and `positionTerminalFlushRight` write the first with `setSpacedXSs`, and `HorizontalNudges.apply` writes the
  second with `setNudgeSs`. `HairpinEndpoints.footprint` compares the first with the sum, `getXSs()`,
  and `LayoutResult.spacedXSs` reads the first, so the placing operation must keep the two apart.
  The operation computes the place of the cautionary and the `LineCrossingLimits` of the ties once. The limit
  of the offsets and `TieLayout.of` read the same values, so the result of a layout step no longer depends on
  whether it runs before or after `HorizontalNudges.apply`.
  `LineCrossingLimits.exitAnchor` (`LineEndAnchor`) says whether the
  exit of a line stands against the staff or after the music. `CautionaryKeySignature.placeIn` records it,
  and the offsets hold a note back to the right for its broken tie only where the exit stands against the
  staff.
  The nudges limit each beam member to at least `HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs`
  right of the member before it
  (`HorizontalNudges.keepApart`, `limitFacingPair`), because `BeamScoring.solve`
  requires stems strictly increasing in X and otherwise ends the app. They limit the two notes of a tie by the same rule, and a note of a tie that
  crosses a line break by the `LineCrossingLimits` of the line before the nudges, because a tie needs room
  (see *Settled promises → Marks moved by hand*). The placing operation keeps that limit in its nudge step, runs before
  `calculateBeams`, and keeps `HorizontalNudges.of` as the one computation that the load also calls
  through `LayoutEngine.horizontalNudges` and `OpeningNoteOffsetLimits`. `solveLine` stays the
  read-only solve. `MeasuredLine.solution` hands it out, and
  `InsertionSpacingCalculator` reads the cautionary and the X of the bar before it from that, and builds its
  own springs (`buildIdealSprings`) over the columns without the song's
  final bar. Seven test classes write `setSpacedXSs` too (`CautionaryKeySignatureTest`, `EndingBracketGeometryTest`,
  `HairpinEndpointsTest`, `HorizontalSpacingCalculatorTest`, `LineCrossingLimitsTest`,
  `LyricLayoutBuilderTest`, `TieLayoutTest`).
- **→ Pass 18j.** `HorizontalSpacingCalculator.solveLine` decides a line's cautionary once, and its
  `LineSolution` hands out the cautionary, the `StaffFit` and the X of a bar pinned before the cautionary. Do
  not derive any of the three again from a solved line.
- **→ Pass 18j.** `HorizontalSpacingCalculator` holds the solve, the room for hairpins and the glissando
  floor together. A hairpin's room yields and is not a strut, and it never widens the gap of a paired grace
  note past its natural length. `LyricPlace` sizes the room for a pair's
  syllable over every distance from `calculateMinimumPairDistanceSs` to `naturalGraceHostDistanceSs`,
  which adds `OpticalSpacing.correctionSs` to the ideal distance and no hairpin. A change to how the solve
  spaces that gap changes this method with it, or a compressed or justified line cuts a melisma short.
- **→ Pass 18j, 18k.** `LyricLayoutBuilder.LineEdges` holds the `LineCrossingLimits` of the line; define no
  second pair of entry and exit X. `LyricPlace.minDistanceToCautionaryBarLineSs` is the one statement of the
  room that a mark into the next line needs before a cautionary's barline: the solve and
  `CautionaryKeySignature.WithOwnBarLine` both read it.
- **→ Pass 18j, 18k.** Pass 18h changed `HorizontalSpacingCalculatorTest`, `LayoutEngineTest` and
  `LyricLayoutBuilderTest` in `layout`; the changes are untriaged. The cases of `LayoutEngineTest` for a pinned
  bar (`testABarThatClosesALineIsPinnedOnlyWhenTheLineFits`, `testABarThatANoteFollowsIsNotPinned`) test the
  placing of columns (18j). Pass 18i2 added four cases to `HorizontalSpacingCalculatorTest` for the hairpin
  clause of `HorizontalSpacingCalculator.solveLine`, with the test helper `HairpinCase`; they are untriaged.
- **→ Pass 18j, 18k.** `LyricPlace` (`layout/LyricPlace.java`) is the one answer to where a lyric stands:
  one column, or a paired grace note and its host. Its nested `GraceSyllable` holds the placement rules of
  a pair's syllable. Spacing asks it through `ColumnGap`, and `LyricLayoutBuilder` asks it. Never test
  `isGraceNote()` to place a lyric. The rules about glyphs (`GapKind`, `rightExtentFacingSs`, `leftInkSs`,
  `graceCompressionFloorSs`) keep asking `isGraceNote()`. `LyricWidths` owns the word gap, the gap after a
  syllable, the hyphen cell and `MIN_MELISMA_LENGTH_SS`; do not move these four to the solver or to lyric
  placement.
- **→ Pass 18j, 18k.** `ElementColumn.LyricSlot` is the one value for what stands under a column in the lyric
  row: a measured syllable, a carrier, a missing lyric with the width of its "?", or nothing. Keep it one sealed
  type, and add no nullable field for one of them beside it. `ElementColumnBuilder` decides the slot; spacing and
  `LyricLayoutBuilder` read it and never ask again whether a lyric is missing.
- **→ Pass 18j, 18o.** `LineColumns` is the columns of a committed line only. The projected columns of
  `MeasuredLine` stay a `List<ElementColumn>`: the column of a key change there holds a stand-in, so a lookup by
  element is not valid. Spacing and lyric code that reads columns by index takes the list of
  `LineColumns.columns()`.
- **→ Pass 18m.** `LayoutResult` (`layout/LayoutResult.java`) owns the floor that makes a line's painted
  extents reach every staff position, as two private constants, and `paintLineHeightSs` is the one line
  height, which `StaffLinesLayout` and `LineComponent` read. Pass 18e refused `engraving/Staff` as the home
  of the floor, because only the painted extents apply it.
- **→ Pass 18k.** `HorizontalSpacingCalculatorTest` and `LayoutEngineTest` were added by pass 9 and are
  untriaged. Both test lyric placement: the first reads `LyricLayoutBuilder` for a syllable that opens a
  melisma, and the second tests a hyphen that enters a line. Pass 18d added the cases of the "?" of a
  missing lyric to the first; the cases from pass 9 are still untriaged. Pass 18d also changed
  `layout/LyricLayoutBuilderTest` (the "?" is placed from the slot of its column); it is untriaged. Pass 18e
  added cases to all three, for a paired and an unpaired grace note and for the end of a melisma; they are
  untriaged.
- **→ Pass 18l.** `layout/stacking/InnerEdge.java:24` imports `LayoutResult`, and nothing in the file uses it.
- **→ Pass 18l.** `StaffExtents.yGet` (`StaffExtents.java:216`) returns `0.0` for "nothing reserved", a
  sentinel that its own Javadoc names as the identity for the `min`/`max` every caller folds it into; it
  points to `clearance` for a caller that must tell the two apart.
- **→ Pass 18m.** `LayoutResult` holds the `StaffHeader`, the placed cautionary and the `HorizontalPlacement`
  (the nudges, the `StaffFit` and the pinned element). A reader that holds a layout asks it (`staffHeader()`,
  `cautionaryPlacement()`, `isPinnedAtStaffEnd`) and derives none of them.
- **→ Pass 18m.** `LayoutResult` delegates to `LayoutHitTester` (`LayoutResult.java:117,140`, seven
  delegates at `:342-413`). Remove the delegation, so that its callers hold a tester:
  `LineComponent.java:637,644,651`, `PreviewElementOverlay.java:81`, `InsertionMarkerOverlay.java:82`,
  `PreviewElementManager.java:456,457`, `InsertionPointMode.java:338`. The tester reads the line from the
  result; give no method a line of its own again. Hit resolution (18p) comes after
  Layout result. `LayoutResult.elementHitRectSs` (`:197-199`)
  delegates in the same way to `ElementHitGeometry`, a type of Hit resolution. Its callers are
  `HitRegionBuilder.java:95`, `LineSelectionHandler.java:169`, and in the e2e tree
  `ScoreDriver.java:650`, `MessagesPanelTest.java:523` and `MessagesPanelDriver.java:309`.
- **→ Pass 18m, and 18n.** The tuplet's layout entry stores its arm edges, as
  `LayoutResult.DecorationLayout.Volta` holds `BracketRange.Pair` (`LayoutResult.java:613-641`), and
  `TupletGeometry.BracketFrame.from(…, LayoutResult)` (`TupletGeometry.java:125-128`) goes. The column-based
  statics of `TupletGeometry` stay in Tuplet geometry (18i4). The stacker (18n) writes the edges when it
  places the tuplet, and the renderer and the hit region read them.
- **→ Pass 18n.** `layout/stacking/StackingUtils` is a `final` class of 13
  constants and 6 static methods over stacking geometry — the `*Utils` shape
  `design.md` names wherever it's found.
- **→ Pass 18n.** `layout/stacking/StackingContext` carries `botContentExtentSs`, a
  running maximum that only `NoteAttachedStacker` writes (`seedNoteBounds`,
  `seedTieArcIntoExtents`, `updateBelowStaffContentExtent`) and only
  `VerticalStackingCalculator.calculate` reads, once, after the note-attached and structural
  stackers and before `SystemStacker`.
  The note-attached stacker owns the value, so it reports it itself and
  `StackingContext` holds only the read-only inputs: the `LineColumns` of the line and the builder.
  `NoteAttachedStacker` seeds and stacks in two calls, `seedNotesAndTies` and `stackArticulations`, and
  `VerticalStackingCalculator.calculate` copies the layer between them, so that the height of a line counts
  an articulation only where it is drawn. Do not merge the two. The content below the staff holds an
  articulation at its natural place.
- **→ Pass 18n.** `AnnotationPlacementTest` (an annotation on a bar) was changed by pass 12c, and
  `layout/MovedMarkHeightTest` (the height of a line whose marks stand away from their natural place)
  by pass 12e. Both are untriaged. Pass 18e added rows to the second for a dynamic, a fermata, a tempo
  change, a beat change and each articulation; they are untriaged.
- **→ Pass 18n.** `StackingLayer` reserves the `MarkRegions` of a mark in two ways.
  `reserveAbove(MarkRegions regions, double xSs, int staffPosition, double marginSs)`
  (`StackingLayer.java:184`) is the one way that reserves each region separately, so that the space
  beside a shorter region stays open to later marks. `reserveAtAnchor(MarkRegions regions, double xSs,
  StaffAnchor anchor)` (`:75`) reserves one flat box that bounds the regions, above or below the staff;
  its one caller places an annotation (`SystemStacker.java:178`), which has one region. Each takes the
  regions of the mark and the X of its left edge, and nothing else about its footprint: the X of the
  returned placement is `xSs`, its Y is the top edge of the mark, and its width and height are
  `MarkRegions.widthSs()` and `heightSs()`. A caller passes no separate footprint or width beside the
  regions, because the two could disagree. Callers of `reserveAbove`: `StructuralStacker.java:475`,
  `SystemStacker.java:106,119,204`. In `reserveAbove`, the `int staffPosition` sits between `xSs` and
  `marginSs` on purpose, so that the two `double`s are not adjacent and cannot be swapped silently; do
  not reorder.
- **→ Pass 18o.** The preview and marker X, `LayoutHitTester.previewXSs` and
  `LayoutHitTester.insertionMarkerXSs`, move with the private methods they share into the edit-placement
  type, with no change of behavior. `LayoutHitTester.besideElementsXSs` calls
  `InsertionSpacingCalculator.calculateInsertion` for the first and the appended element. `LayoutHitTester` keeps the hit tests and `findInsertionIndex`.
  - Give the measured place of the preview one owner, which serves both of these. `LayoutHitTester.insertion`
    projects the song and measures the whole line again each time the insertion index, the staff position or the
    hover state changes while the mouse is past the last element. `GraceModeManager.HostPlace` holds the same
    measurement for the host of a grace note until the layout or the preview changes. Do not add a cache to
    `LayoutHitTester`, and do not take the place from the columns of the old layout, because the new element can
    change the room that the line needs.
  - `LayoutHitTester.besideElementsXSs` reaches through the `InsertionResult` into the columns of its
    `MeasuredLine` for the inserted column. Make the result offer that column.
  - No caller reads all three values of `InsertionResult`.
  - `LayoutHitTester.centeredInRoomSs` takes the start and the end of the room as two adjacent `double`s that can
    be swapped.
  - Build no column for an element that is on no line. The preview before the first element and after the last
    takes its column from the projection of the insertion, so that its lyric slot comes from
    `StaffElementRun.isSyllableMissingAt`, as the slot of the committed element does. A column built for the
    preview alone would state that rule a second time. `LayoutHitTester.onHoveredElementXSs` needs only the
    reach, and reads `ElementColumn.Extents.of(previewElement, Beaming.UNBEAMED)`.
- **→ Pass 18o, 18p, 19e, 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`LayoutHitTester.onHoveredElementXSs`, `layout/LayoutHitTester.java:215`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; `StaffElementRenderer.noteBeaming`,
  `ui/renderer/StaffElementRenderer.java:323`), so a pair would have to accept any `Beaming` for any note, and a
  wrong pairing would still compile.
- **→ Pass 18o.** `dom/ProvisionalInsertion` keeps its own list of provisional accidental states and does
  not use `dom/ProvisionalStamps`, because it holds the states from one user action to the next, and a
  `ProvisionalStamps` lives only inside one try-with-resources statement. Do not merge them.
- **→ Pass 18o.** `layout/LayoutHitTesterTest` was added by pass 18c2 and is untriaged: its subject is the
  place of the insertion preview. Pass 18f added cases to it and to `layout/InsertionSpacingCalculatorTest`, for a
  note with a stored sideways offset, a missing lyric and a line with no room; they are untriaged too. Pass 18h
  changed both, for the preview and the appended element at the end of a line; the changes are untriaged.
  Pass 18i2 added `testANoteInsertedInsideACrescendoBetweenDynamicsLandsWhereTheCommittedLayoutPutsIt` and
  `testANoteInsertedBetweenADynamicAndTheCrescendoAfterItLandsWhereTheCommittedLayoutPutsIt` to
  `InsertionSpacingCalculatorTest`; they are untriaged.
- **→ Pass 18o.** `InsertionSpacingCalculator.calculateInsertion` measures from where the element in front of
  the inserted one stands before the edit, and its contract promises nothing when that element moves. A
  hairpin can move it. With *mf* on the first note of a two-note crescendo and *ff* on the note after the
  crescendo, a crotchet inserted in front of the *ff* lands 0.73 staff space right of its preview, together
  with the last note of the crescendo, because the wedge then needs its room between its own two notes.
- **→ Pass 18o.** An insertion reads the line's cautionary and the X of a bar before it from
  `MeasuredLine.solution()`. `LineKeys` is built only by its two `from` factories: keys that the song does not
  hold come from a `ProjectedLine`.
- **→ Pass 19c, Pass 19d, Pass 19e, Pass 19f, Pass 19g, Pass 19h, Pass 19i, Pass 19j.** Paint
  state has two scopes in `util`, by decision of pass 19a. `GraphicsState.save(g2)`
  (`util/GraphicsState.java:53`) restores the paint, font, stroke and transform. It takes no list of
  properties, and gets none. `ClipScope.narrow(g2, shape)` (`util/ClipScope.java:51`) narrows the clip for a
  block, never replaces it, and restores the clip and the transform. A scope that hands its block a
  `g2.create()` child was refused, because a call on the parent still compiles: add none. Neither scope
  restores rendering hints or the composite. A block that must hand those back paints on a copy of the
  graphics, as `LineOverlayComponent.paintComponent` does.
- **→ Pass 19c, Pass 19e.** The preview element is drawn by running the real renderers under
  `DisplayList.record` (`ui/renderer/DisplayList.java:162`), by decision of pass 19b: `StaffElementRenderer`
  and `ArticulationRenderer`, with the renderers and helpers that they call for a note, a rest, a barline or
  a breath mark (`ui/component/score/PreviewElementOverlay.java:101`). Code on that path must not set a clip,
  so it cannot use `ClipScope.narrow`, and it must not use an image, `clearRect`, `copyArea` or attributed
  text: each throws `UnsupportedOperationException` while the pointer moves over the score
  (`ui/renderer/RecordingGraphics2D.java:470-488` for the clip). The replay paints all ink in the preview
  color, whatever color the renderer set. A SMuFL glyph is recorded as glyph ink only when it is drawn as a
  string of that one glyph in the music font, at any size. Any other string or glyph vector is replayed as
  a filled outline, and its bounds are those of the outline.
- **→ Pass 22, Pass 25l, Pass 25r.** `e2e/LineOverlayTest` was added by pass 19b. It checks that the
  component of an overlay covers every pixel that the overlay paints, which is the contract of
  `LineOverlayComponent.PlacedInk.boundsSs`, for the insertion marker (25l) and for the preview element and
  the preview glissando (25r). The pass also changed `e2e/PixelCapture` (it paints a component into an image
  with a margin) and `e2e/ScoreDriver`: `awaitHostCanBePlaced` waits until a grace note can take its host,
  and `e2e/GraceEntryTest` and `e2e/ClickGestureTest` now call it (22). Those two are untriaged.
  `LineOverlayTest.testTheGlissandoRunsFromTheGraceNoteToTheHost` failed one time before that wait existed
  (seed -1016183275521521532): no glissando overlay showed. The cause is not confirmed. One state fits it:
  the release of the mouse button had not reached the application, and no glissando shows while the button
  is down. `ScoreDriver.isGraceEntryInProgress` is true also while the button is down. If the method fails
  again at the overlay, its message says whether a host can be placed, whether the preview is visible, and
  where it is.
- **→ Pass 25r.** `PreviewElementManager.trackMouse` clears the preview when a grace entry is in progress and
  no host can be placed (`ui/component/score/PreviewElementManager.java:438`). No test reaches that exit:
  pass 19b found no sequence of user actions that arrives there with a visible preview.
- **→ Pass 25g.** `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne`
  (`src/test/java/songscribe/e2e/ClickGestureTest.java:108`) failed one time during pass 19b (seed
  -3666209204793921821) and passed on the next run. The click reached the application and brought it to
  the front, and then for 10 seconds no component had the focus or the glass pane still blocked clicks:
  the run did not say which. The cause is not known. The timeout message of `AppDriver.awaitReturn`
  (`src/test/java/songscribe/e2e/AppDriver.java:695`) now names the focus owner, the focused window, the
  active window and the state of the glass pane, so read it at the next failure.
- **→ Pass 19c.** `ElementRenderer` (`ui/renderer/ElementRenderer.java`) has five implementers
  (`LyricTextRenderer`, `ArticulationRenderer`, `RestRenderer`, `BarRenderer`, `StaffElementRenderer`), and no
  code uses it as a type. Each caller names the renderer that it calls.
- **→ Pass 19f.** `StaffHeader` and `CautionaryKeySignature` have no common supertype, by decision of pass 18h:
  add none for the two renderers. `StaffHeaderRenderer` does not implement `ElementRenderer`, because the header
  is no element. The metrics of the header are private to `StaffHeader`; the renderer reads its positions.
- **→ Pass 20, 25r, 25s.** `e2e/StaffHeaderPointerTest` was added by pass 18h and is untriaged: its subject is
  the preview, a pending paste and a drag over the staff header.
- **→ Pass 25r.** `e2e/BarlineClickTest.testAClickReplacesTheBarlineBeforeACautionaryWithADoubleOneAndBack`
  is untriaged: its subject is the click that replaces the barline of a cautionary.
- **→ Pass 23e.** Pass 18h added the double-click on a cautionary to `e2e/KeyChangeTest` and changed
  `e2e/KeyChangeDriver`; the changes are untriaged.
- **→ Pass 18q, 19e, 19g.** `StemGeometry.computeBaseStem`, `unbeamedStemLengthSs` and `stemCenterXSs`
  require a note whose type has a stem, as `NoteElement.stemmedNotehead()` states. A note with no stem
  must not reach them: `ElementColumn.Extents`, `LayoutEngine.calculateUnbeamedStems` and
  `StaffElementRenderer.renderStem` check for a stem, `StemGeometry.flagBBoxLocalSs` checks for a flag, and the
  beam code of `LayoutEngine` and `BeamGroupRenderer` passes only members of a beam.
  Do not add a `StemmedNoteElement` subtype to carry the fact: which types have a stem would then be stated
  by the element type and again by the class that its factory builds, and every `isNoteWithStem()` check
  would stay, as an `instanceof`.
- **→ Pass 18o.** `layout/MeasuredLineTest` (a rest in the place of the second note of a glissando)
  holds a case that pass 12c changed, and `layout/EditFitGateTest` (named `AccidentalFitGateTest` until
  pass 18d) and `layout/KeyEditFitCalculatorTest` (whether an edit fits on a line) were changed by pass
  12d. Pass 18d added cases to the last two and to `layout/InsertionSpacingCalculatorTest`, and added
  `layout/LyricEditFitCalculatorTest`. All five are untriaged. Pass 18e added cases to
  `KeyEditFitCalculatorTest`, for which refusal names a key change that overfills two lines.
- **→ Pass 18q.** `LayoutEngine` (478 lines) holds beam, stem, slide and placement work together. 18j takes
  the placing work out of it. The computation of a tie is `TieLayout.of`, and `calculateTies` keeps only the
  loop.
- **→ Pass 18q.** The test helper `LineLayouts` drives `LayoutEngine` through `layOut` for fifteen test
  classes (`AnnotationPlacementTest`, `BeamLayoutTest`, `CautionaryKeySignatureTest`,
  `ElementColumnBuilderTest`, `EndingInkRectTest`, `HorizontalNudgesTest`, `HorizontalSpacingCalculatorTest`,
  `InsertionSpacingCalculatorTest`, `LayoutEngineTest`, `LayoutHitTesterTest`, `LineCrossingLimitsTest`, `MovedMarkHeightTest`,
  `NoteOffsetReadTest`, `StemGeometryTest`, `TieLayoutTest`). Pass 18h
  added `ClosedLine`, `linesClosedByABar`, `atOverfullWidth` and `barTypesBeforeTheSongsEnd` to the test
  helpers; every list of bar types stays in `dom/StaffElementFactory`. Its
  `narrowestSongToFit`, `committedLineFits` and `assertAcceptedExactlyWhereTheLineLeftFits` drive no
  engine: they serve the fit tests (`CautionaryKeySignatureTest`, `EditFitGateTest`, `InsertionSpacingCalculatorTest`,
  `KeyEditFitCalculatorTest`, `LyricEditFitCalculatorTest`, `MeasuredLineTest`,
  `KeyChangeDialogControllerTest`, `SongSettingsControllerTest`) and `LayoutHitTesterTest`.
- **→ Pass 18m.** The constructor of `LayoutResult` uses `HitRegistry.EMPTY` (`layout/LayoutResult.java:116`)
  as a placeholder until `withHitRegistry` (`:147`) attaches the registry of the line. A built line always
  has the region of its staff line, so nothing else needs an empty registry. Without the placeholder,
  `HitRegistry.EMPTY` has no reader: delete it.
- **→ Pass 18p.** Until pass 18m removes it, the delegate `LayoutResult.elementHitRectSs`
  (`layout/LayoutResult.java:197-199`) is the one caller of `ElementHitGeometry.elementHitRectSs`
  (`layout/ElementHitGeometry.java:44`, package-private). Decide where the click rectangle of an element is
  built. It is the region of an element (`layout/HitRegionBuilder.java:95`) and also the box of a flagged
  lint mark (`ui/component/score/LineSelectionHandler.java:169`), so `HitRegionBuilder` is not its only
  reader. It cannot move to `hit`, which may not import `layout`.
- **→ Pass 18p, Pass 19c, Pass 19e, Pass 19g, Pass 19h, Pass 20, Pass 25q, Pass 25s, Pass 25v.** `hit/HitTarget` is the one name of a thing on a staff line,
  for a click and for the selection. `Selection.Target` stores its `Selectable` part, and
  `Selectable.isLiveOn` stays on the target. Do not add a second hierarchy in `ui/selection`: each kind
  would repeat the components of a `HitTarget` kind, with a conversion at each boundary. The five span
  kinds (`Hairpin`, `Ending`, `Beam`, `Trill`, `Tuplet`) and the four kinds that name a place on an
  element (`Lyric`, `Slide`, `Articulation`, `Attachment`) have no common supertype below `Selectable`, so
  that a new kind does not compile until each consumer decides what to do with it. What a press, a
  double-click or Delete does stays a switch at the consumer, because `hit` imports no UI type.
  A slide target is made only by `HitTarget.ofSlide(note)`: the constructor of `Slide` is private, and the
  glissando of a grace note is a `GraceGlissando`, which is not `Selectable` and holds no note.
  `HitRegistry.hitTest(Point2D.Double)` is the one point query; the pair of a shape and a target is private
  to the registry, so no caller holds a region. A "?" is the kind `MissingLyric`, not `Selectable`.
  `Slide.requireSlide` and `Attachment.requireAttachment` hold the one throw for a target whose occupant is
  gone; a consumer writes none.
- **→ Pass 25s.** `e2e/ScoreMarkSelectionTest`, the driver `e2e/HitRegionDriver`, and
  `testABelowStaffAnnotationMovesTheNextLineDown` and
  `testTwoLinesTypedWithBelowStaffSelectedAreKeptAsTwoLines` of `e2e/AttachmentDialogTest` are untriaged:
  their subject is the press on a mark of the score.

- **→ Pass 18j.** These take adjacent values of one type that a call can swap without a compile error. The
  methods that take a left and a right `ElementColumn` take a `ColumnGap` (`layout/ColumnGap.java`), which
  is that pair; add no second type for it. They are in `HorizontalSpacingCalculator`
  (`calculateMinimumPairDistanceSs`, `graceCompressionFloorSs`, `idealGraceHostDistanceSs`,
  `naturalGraceHostDistanceSs`, `whitespaceSs`, `appendCorrectionBreakdown`, `leftInkSs`, `restFactorFor`,
  `glissandoReservationFloorSs`), in `OpticalSpacing` (`correctionSs`, `verticalOverlapSs`,
  `oppositeStemCorrectionSs`, `sameDirectionCorrectionSs`, `downstemAfterBarlineCorrectionSs`). Also
  `OpticalSpacing.saturatedMagnitudeSs`.
  `HorizontalNudges.limitFacingPair` is not one of them: it takes a `Link`, two columns that a beam or a tie
  keeps in line order. Do not make it a `ColumnGap`, which is two neighboring columns with their lyric places.
  `HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs` is not one of them either, and neither is what
  it passes its two columns to (`rightExtentFacingSs`, `GapKind.from`, `isBeamInternalGap`, `isTightBeamGap`,
  `bothShorterThanEighth`): `HorizontalNudges.Link` calls it with two columns that need not be neighbors, and
  a `ColumnGap` is always two neighbors.
- **→ Pass 18m.** `LayoutResult.DecorationLayout.Plain` (`LayoutResult.java:529`) and `Sloped` (`:575`)
  need a type for the box. `Typeset` stores no width or height: it answers both from
  `content.regions()`, so that the box of a typeset decoration is the box of its content. A box type
  must not give `Typeset` stored dimensions.
- **→ Pass 18m.** `LayoutResult` reserves `AnnotationSquiggle.depthBelowBaselineSs()` below the bottom of the
  box of every annotation (`LayoutResult.java:93-94`). That is an upper bound: the squiggle hangs from the
  last baseline, which is higher. Do not tighten it as a cleanup. `paintBelowMidlineSs` returns the value,
  and it sets the spacing between staff lines (`ui/component/score/StaffLinesLayout.java:100`), so a change
  alters how songs are laid out and is a question for the user.
- **→ Pass 19h.** `DecorationContentRenderer.draw` is the one loop that draws every `DecorationContent`; it
  switches on `TextItem` and `GlyphItem`. Do not merge the two into one record of a string and a font: the
  `SMuFLGlyph` would become a private-use `String` inside `layout`, and the music font would be a second
  producer of `DocumentScale.SsFont`. Do not merge `TextBlock` and `MetronomeContent`: only a text block has a
  last baseline (`TextBlock.lastBaselineOffsetSs`), which `AnnotationSquiggle.centerline(TextBlock)` reads.
  `AnnotationRenderer` builds the path of the squiggle on each paint, and only for an annotation with a lint
  finding; add no cache.
- **→ Pass 18i4.** `StructuralStacker.BracketLine` (`layout/stacking/StructuralStacker.java:218`) has five
  adjacent `double`s.
- **→ Pass 26f3.** Pass 26a rewrote `ui/AppearanceManager` and `util/SystemShadeDetector` in its check,
  without a review of them as a system. It refused a recovery when a theme change fails
  (`AppearanceManager.applyShade`, `:92`): a write of the old preference left the preference and the windows
  in disagreement, so the failure goes to the handler for uncaught exceptions. It wrote no unit test for the
  order of registration and read (`trackPreferredShade`, `:74`) or for a failed native read
  (`SystemShadeDetector.readShade`, `:140`), because neither can be arranged through the public API.
  `e2e/SystemAppearanceTest` and its driver `e2e/AppearanceDriver` were changed by pass 26a and are untriaged.
- **→ Pass 23h.** `e2e/PreferencesDialogTest.testTheScaleButtonKeepsItsPlayingColorAfterAThemeChange` was
  added by pass 26a and is untriaged.
- **→ Pass 25p, Pass 25l.** Pass 26a added `e2e/ThemeChangeTest`.
  `testTheOpenLyricFieldLooksTheSameAfterAThemeChange` (25p) and
  `testTheInsertionPointMessageLooksTheSameAfterAThemeChange` (25l) are untriaged.
- **→ Pass 25d.** Pass 26a gave `ui/component/ThemeAwareMatteBorder` one constructor (`:48`), which
  takes a set of `Side` (`:38`) and a `FlatLafKey<Color>`. It refused an `Insets` parameter, because
  its four `int`s can still be transposed, and a constructor that takes the name of a stock FlatLaf
  color, because that color has a custom key in `FlatLaf.properties` instead.
- **→ Pass 25f.** Pass 26a refused a unit type on `FlatLafKey`. Every numeric theme value but one is a
  pixel count that goes to a Swing `int` parameter, and `TitleKind`
  (`ui/component/score/TitleKind.java:90`) wraps that one, `SCORE_SUBTITLE_GAP`, in `Ss`.
- **→ Pass 26f4.** Pass 26a kept `UIUtils.spacingBorder(FlatLafKey<Insets>)` (`util/UIUtils.java:353`) in
  `UIUtils`, because Java cannot declare a member of `FlatLafKey<T>` for one `T` only.
- **→ Pass 28e.** The build finds a key of `Strings` that nothing reads by a search of `src/main/java` for the
  text `Strings.<CONSTANT>` (`codegen/src/main/java/songscribe/codegen/CheckConstantUse.java`). The match is
  textual on purpose: javac inlines the constants, and an annotation processor sees only the units that are
  compiled again.
- **→ Pass 18n.** `NoteAttachedStacker.seedTieArcIntoExtents` (`layout/stacking/NoteAttachedStacker.java:316`)
  reserves `TieLayout.outerCurve()` (`layout/TieLayout.java:197`), which leaves out the outline. The painted
  ink of a tie reaches `TieLayout.OUTLINE_THICKNESS_SS / 2` past that curve. State in the contract of
  `NoteAttachedStacker` that a tie reserves its painted ink, outline included, and make the reservation do
  so. A mark over a tie then stands 0.025 staff space farther away, so the visual gate of the pass covers it.
  State in the same contract that a mark clears the tie of its note by its padding. Move
  `testAFermataRestsOnTheTieOfItsNote` and `testTheInkOfAnAccentClearsTheTieOfItsNoteByItsPadding`
  (`src/test/java/songscribe/layout/TieLayoutTest.java:461,483`) to a new `NoteAttachedStackerTest`, measure
  them from the edge of the ink, and add rows for a staccato and for a trill, which clear a tie by the same
  rule and have no test.
- **→ Pass 18n.** `DynamicGrouper.Member.OfDynamic` stays a class with a private constructor: a record's
  public constructor would take a geometry and an index of different elements. `StructuralStacker` places a
  dynamics group of any size by one path, `resolvePlacement` and `DynamicPlacement`; add no path for a group
  of one, because a change of a wedge's anchor or of a dynamic's side would then move a lone mark and not a
  grouped one.
- **→ Pass 18n, Pass 19e.** `ArticulationRenderer` takes `layout.xSs()` as the left edge of the ink, which
  is right only while the width of an articulation's layout is the width of `ArticulationInk.boundsSs`. No
  type carries that: a change of the width that the stacker gives an articulation must change the renderer.
- **→ Pass 19g.** `HairpinShape.Tip` stays in `shape`, apart from `layout`'s `SpanEnd`: `shape` imports no
  project package. `Hairpin.Kind.closedTip()` returns it.
- **→ Pass 18j, Pass 19g.** `src/test/resources/fixtures/hairpins.musicxml` is the only fixture with a
  hairpin, so `scripts/compare-rendering.sh` sees a hairpin only there. It is written by hand. Its last two
  lines show a wedge shorter than the minimum only while their notes fill a line of the fixture's page
  width; a change of spacing that gives those lines room makes them show a full wedge, and nothing reports
  it.

## Settled promises

How the app acts, as the user decided or accepted it. **No pass asks the user about one of these
again, under any name.** `reference/classification.md` of the `/design-pass` skill states the search
that each pass makes here. A pass adds each promise that the user decides, and replaces a line only
when the user changes the decision.

**Ties**

- A tie between two notes on ledger lines, above or below the staff, is drawn as a tie that curves out of the
  staff from the top or bottom staff line, when the two stems have the same direction. A tie between two notes
  in a space beyond a ledger line attaches at the sides of the noteheads, also where its ends are level with
  the next ledger line.
- A tie between two notes with stems in opposite directions is above the noteheads when the notes are
  above or on the middle line of the staff, and below the noteheads when the notes are below it. Above
  and below the staff it attaches at the sides of the noteheads, on a ledger line as in a space. The one
  exception is a dotted first note on a ledger line above the staff: the tie goes over its dot.
- Neither the middle of a tie nor either end touches one of the five staff lines. The curve can cross a staff
  line between an end and the middle. A ledger line is not a staff line here: the other lines of this list
  say where an end may be level with one.
- A tie above a dotted note on a line passes over the dot, and its ends are never on a staff line or on a ledger
  line: they are just past the line above the dot, or 1.0 staff space above the note where no line is there.
- A tie that meets no staff line is as high as a LilyPond tie of its width, which approaches 1.0 staff space.
- A tie between undotted notes on the top or bottom staff line that curves into the staff, because the stems are
  flipped, is drawn as on an inner staff line: beside the noteheads, and completely in the space next to the line.
- A tie, a hyphen and a melisma line that continue on the next line all stop 0.25 staff space before the
  barline in front of the accidentals, when the line ends in a cautionary key signature.
- A tie and a melisma line that continue from the line before start 1.0 staff space right of the staff
  header.
- A barline or a repeat that ends a line before a cautionary key signature stands with the accidentals at
  the end of the staff, on a line that fits. The pointer inserts nothing behind it: a note, a paste or
  another element goes in front of it.
- A click with a double barline, or any other bar, on the barline that a cautionary draws replaces it, and
  a click with a single barline changes it back.

**Hairpins**

- A hairpin keeps its minimum length, 2 staff spaces, while the line has room. On a line that would otherwise
  run past the margin it gets shorter, down to almost a stroke. This holds for every hairpin, over any number
  of notes. A hairpin never makes a line too long and never causes an edit to be refused.
- A hairpin between notes that were moved together by hand keeps its minimum length, or the length that
  spacing gave it on a full line. Its right end can then pass its last note and cross the next hairpin. A
  right end beside a dynamic stays in its place, so such a hairpin gets shorter.

**Lines and the end of a song**

- A new first line takes the key of the old first line, and the old first line keeps its key.
- A line that becomes the first one keeps the key that it ran in.
- A new last line takes the final barline, with its annotation and its hand-placed position. A change
  of the kind of final barline keeps both too.
- When the last line is deleted, a closing repeat that ends the new last line stays a closing
  repeat, so `:|:` becomes `:|`. Any other ending becomes a final double barline.
- The deletion of the sole line leaves a new line in the key of the sole line, with a final double
  barline.
- A key edit that gives a key change the key in front of it deletes that key change.

**Lyrics**

- The insertion of a line between two syllables of a word asks first, and then deletes the word.
  The deletion of a line that holds some syllables of a word asks in the same way, whether the other
  syllables are on the line before or on the line after. This holds in every script.
- The insertion of a line into a melisma stops the melisma on the last note before the line, and
  asks nothing.
- A syllable stays clear of the "?" of a missing lyric: the spacing reserves room for the "?".
- A grace note that a glissando joins to the next note shares one syllable with that note. A grace note with
  no glissando and the note after it each center their own syllable.
- A file is refused as damaged when the note after a paired grace note holds a syllable, and the grace
  note holds a syllable or a melisma that does not stop there. SongScribe never writes such a file.
- A syllable that moves from a note to the paired grace note in front of it keeps its melisma, which
  ends on the same note as before. This holds for an edit and for a load.
- The title that Song Settings takes from the lyrics joins the syllables of a word with no hyphen,
  except between the parts of a compound word or where the text of a syllable has one. A melisma
  ends its word.
- A title from lyric words capitalizes each word after the first, and each part of a hyphenated word
  after its first part. It drops a comma, semicolon, colon, hyphen, dash, period or ellipsis from its
  end, and keeps a question mark, an exclamation mark and a closing quotation mark or bracket.

**Page and display**

- At 100% zoom, the whole score, the page and the notes together, is life-size on every display.
  A song holds the same number of staff spaces across its page on every display, so the main display
  never decides whether a file opens or where its margins fall.
- A staff space is 1.75 mm. The app keeps no rule for a file made before this scale: every such file
  was made during development and is converted outside the app.
- A file whose line is too wide for the narrowest page size at its least margin is refused with a
  message of its own, not as damaged. The app never narrows the line and never opens the file at
  another width.
- The gap around the equals sign of a metronome mark is the same on both sides, and it is the same in
  every tempo mark and beat change.
- The attribution block stands as low as its lines permit. Each of its lines keeps its own clearance
  from the marks below it, so a mark beside a short line does not push the block up.
- The insertion preview draws a note's stem as the note gets it on insertion.
- On a line with room, the insertion preview after the last element stands where the element lands. The
  preview of a grace note's host stands where the host lands, so its glissando has the length that it has
  after placement.
- While a grace note waits for its host between the two notes of a glissando, that glissando is hidden. It
  comes back when the user cancels.
- When a file opens, a glissando between two ordinary notes that sound the same pitch is removed, and the
  Messages panel reports it with the reason "Its two notes sound the same pitch."
- A fall starts 0.4 staff space right of its note's head, or of its last dot. LilyPond's 0.5 is too wide.

**Spacing**

- When an edit is refused because it leaves another line too long, one text serves every cause, an
  accidental or the "?" of a missing lyric: "This change would make another line too long."
- The space between two neighboring elements is at least one staff space. A file with a smaller value
  is refused as damaged.
- A file whose line width is not positive, or that holds a number that is not finite, is refused as
  damaged.
- A song keeps the row height adjustment that its file states, through open, undo and save. Nothing on
  screen uses it, and it gets an effect only when a UI edits it. Do not ask again before that UI exists.

**Marks SongScribe never writes**

- A file is refused when it holds a mark that SongScribe never writes: an unknown note type, beat
  unit, accidental glyph, barline style, dynamic or stem direction, a hairpin of type `continue`, or a volta ending numbered
  other than 1 or 2, or a word that is not on the MusicXML list for its element, or an absent value
  that SongScribe always writes (a note's type or pitch letter, the type of an ending or a hairpin, the
  style of a barline, the beat unit and speed of a tempo mark, the two notes of a beat change, a lyric's
  number, an annotation's `halign`, a key's `<fifths>`, the `<part>`; in the header, `<defaults>`, `<page-layout>`, `<page-width>`, `<miscellaneous>`, `<word-font>`,
  `<lyric-font>`, a credit's `<credit-type>` or `<credit-words>`, and a font element's `font-family` or
  `font-size`). The app does not open it with the mark dropped.
- Before its first line a file may hold only attributes that state no key and one direction that
  states the song's tempo. Anything else there — a note, a barline, a key, a second direction, or a
  hairpin or an annotation in that direction — refuses the file.

**Files that cannot open**

- A MusicXML file that SongScribe refuses for its content shows one alert, "Invalid format": a file that
  is not well formed, holds a damaged value, or holds a mark SongScribe never writes. "Damaged" is shown
  only for an old `.mssw` file. Every "refused as damaged" line above holds, for a MusicXML file, as this
  alert. A file of other software, of an unsupported version, or with a stranded key change keeps its own
  alert. A file of other software or of an unsupported version shows its own alert whatever the file
  holds after its header.
- A `.musicxml` file written by a SongScribe of a newer major version than the running app's shows the
  newer-version alert, the same as a newer `.mssw` file, whatever the file holds after its header. A
  newer minor or patch version opens.
- A file that no longer exists when the open reads it shows "The file … could not be opened because it
  no longer exists". Every other file that cannot be read shows the permission alert.
- Every alert for a file that cannot open has the title "File Error", a file of an unsupported SongScribe
  version included.
- A missing file chosen from Open Recent asks to save first when the open song has unsaved changes, as every
  other open does, and then shows the missing-file alert; the file leaves the Open Recent menu.
- At start-up, a most recent file that is missing shows the same missing-file alert as any other open, and
  the file leaves the Open Recent menu at once.

**Fonts**

- A new song starts with the built-in fonts. The user has no preference for them.
- A font size below 6 or above 128 refuses the file as damaged. No old song holds such a size.
- A decimal font size, such as 12.5, is rounded to the nearest whole size wherever the file states it:
  in `<defaults>`, a credit or a font field. A half rounds up, so 12.5 gives 13. The range check
  applies to the rounded size, so 5.6 opens as 6. The file opens.
- A role whose font fields state the name without the size, or the reverse, refuses the file as
  damaged. A role that states neither takes the font of `<defaults>`, of its credit, or the default.
- A song keeps the font name its file states when no installed font has that name, and a save writes
  that name back.

**Credits and dates**

- Roles that one person holds in one form share a credit, in the order Words, Music, Arrangement,
  Translation. The Javadoc of `Attribution` and `CreditForm` states the layout of the credits.
- Words and music by Sri Chinmoy alone are always credited "by".
- A blank composer is Sri Chinmoy, and a blank lyricist is the composer.
- No edit moves the credits. Only a file gives them an offset, up or down and never sideways, and no
  drag of the credits is planned.
- A song by Sri Chinmoy alone is from 1940 to 2007. A song by any other name, one that holds him and
  another person included, is from 1000 to 9999.
- When a composer or a lyricist becomes Sri Chinmoy, and the year of that person's date is then out of
  range, Song Settings warns the user and clears the date. The dialog stays open. The same holds when
  a blank lyricist takes the composer. A words date that the dialog hides is cleared with no warning.
- A load drops a date whose year is out of the range of its person, and the change report names it. An
  old `.mssw` file names no person, so the range is that of Sri Chinmoy.
- The score shows "1975", "May 1975" and "May 4, 1975".
- A damaged date in a file keeps each part that is valid, and the change report names the change. A day
  past the end of the month becomes the last day. A year that is not four digits gives no date.

**Grace notes**

- The head of a grace note is the ordinary black notehead, `noteheadBlack`, drawn at the size that the
  head share of `NotePartScales.GRACE` owns. Do not use the font's `noteheadBlackSmall`: it is wider than
  the ordinary head.
- The stem of a grace note is 2.8 staff spaces long, as in LilyPond.
- The flag of a grace note is the ordinary flag drawn at 67%, the proportion in LilyPond.
- The gap between a grace note and its accidental is the same as for an ordinary note.
- A file is refused as damaged when a glissando joins a grace note to a host of the same pitch, whatever
  its lyrics.
- A grace note with no glissando may sound the pitch of the note after it, and the app keeps it, on a load
  and after an edit. The app will later support grace notes that are not paired with a host.
- Toggle Glissando on the host of a grace note removes the glissando and keeps the grace note.
- When an edit deletes a paired grace note at the pitch of its host, the Messages panel gives the reason "A
  glissando cannot join a grace note to a note of the same pitch."

**Dots**

- The dots of a rest are centered in the space above the middle line, wherever the rest stands.
- The gap between a rest and its first dot is measured from the rest's ink at the height of the dot, not
  from its bounding box, so the gap is the same for every rest.

**Song text**

- Text with nothing visible is no text, as text of ordinary spaces is, for every song text: an
  annotation, a text-only tempo mark, a credited name, a place, a title, a subtitle, a syllable, the
  lyrics text below the score, the Bangla lyrics, the translation and the footnotes. Text has nothing
  visible when it holds only spaces of any kind, no-break spaces included, and characters that draw
  nothing, such as zero-width characters. Beside visible text such characters stay, at the ends of the
  text too.
- No empty line stands ahead of the text of a title. Enter in front of a one-line title, Enter in an
  empty title, or a space typed in place of the first line beeps and changes nothing. The line that the
  user is about to type may be empty, and a space typed into an empty title stays. A deletion is never
  refused: an empty first line that it leaves goes when the user types on the second line or leaves the
  field.
- The file name that Save suggests for a song that was never saved holds one space in place of each
  run of white space, line breaks included, and of the characters of the title that a file name cannot
  hold (`/ \ : * ? < > |`): "AC/DC" and "AC / DC" both suggest "AC DC".
- A song always has a title. A file with no title, or with one that shows nothing, opens with the title
  "Untitled", and the Messages panel says that the title was added.

**Attachments and playback**

- An annotation above the staff keeps only the first of its lines.
- A fermata plays its note for half again its written length.
- Each dynamic sounds at a fixed share of the master velocity of the song.
- After a repeat, each note plays at the speed written at its own place in the score.
- Playback ends where the written length of the last note or rest ends.
- When a note has a grace note that slides into it and also its own glissando or fall, the slide from the
  grace note keeps its full length. The note's own slide gives up the time.
- When a note is tied into a first ending that playback skips, the note stops at the end of its own
  time, and the first note of the second ending is struck, also at the same pitch.
- A playback that starts at a selected note inside a chain of tied notes strikes the selected note.
- How a grace note with no glissando sounds in playback is not decided. It waits for the support of
  unpaired grace notes (GitHub issue #877).
- In Preferences, a click on the instrument that is already selected plays one note on it. While the
  instrument scale plays, that click does nothing, and the scale goes on without a restart.
- In Preferences, the label and the tooltip of the scale button name what the next click does, to play
  the scale or to stop it. They follow the scale however it started or stopped. The words are in
  `strings.properties`, and the user approved them.
- The instrument scale of Preferences and the playback of the score never sound together: the scale
  button stops the score, and Play stops the scale. The scale also stops at Stop, at a new or opened
  song, at a change of tab, and when the Preferences window loses the focus. It stays silent when the
  user comes back.
- While the instrument scale plays, the mouse selects and drags in the score as it does in silence. Only
  playback of the score refuses the mouse.

**Preferences**

- A preferences file that is empty, is not JSON or does not hold a JSON object does not stop the app: it
  starts with the default settings. A preference that holds a damaged list reads as its default, and the
  other preferences keep their values.

**Endings**

- A breath mark on the last note of a second ending does not change its bracket: the bracket runs to the bar
  after the breath mark, and closes there with a stroke down. At a single barline it stays open, as it does
  with no breath mark.
- A first and second ending made over a selection ignores the breath marks, grace notes and key changes at
  the two ends of the selection.

**Marks moved by hand**

- The user will move marks by hand again. Nothing in the app moves one today.
- A mark that stands on a note or spans several notes moves sideways, and up or down.
- A line is less high when the user moves its highest articulation toward the staff.
- A note, a rest, a key change inside a line and a breath mark move sideways only.
- The tempo at the start of the song cannot be moved.
- A mark that an old `.mssw` file holds moved up or down appears in its normal place.
- A mark that a MusicXML file holds moved up or down is read as MusicXML defines it, upward for a
  positive value, whatever version wrote the file. Versions before pass 33 wrote the opposite sign; the
  user confirmed that no file of theirs holds a moved mark, so nothing converts an old file.
- A file whose sideways offset would carry a beamed note closer to a neighbor of its beam than the
  smallest gap between two adjacent notes opens with the offset limited to that gap. The Messages panel
  shows "A note's position was changed" with the reason "The file moved a beamed note too close to the
  next note of its beam, so it was moved back to the smallest gap.", and the song opens modified. The app
  does not end.
- After the song is open, a lyric script switch or an edit that brings such a note within the gap again
  only limits where the note is drawn, silently; the stored offset does not change.
- A file whose sideways offset would leave the tie of a note no room, to the other note or to the place
  where the tie crosses a line break, is treated in the same two ways. Two tied notes on a line keep at
  least the smallest gap between two adjacent notes. On a line that fits, the part of a tie at a line break
  keeps at least 0.5 staff space. The reason is "A tied note was moved to make room for the tie."
- When the app lets the user move a note sideways, the UI prevents a move that leaves a tie of the note no
  room.
- On a line that a file makes too full, a tie that has no room because its note stands past the end of the
  staff is not drawn. It stays in the song.

**Dragging notes**

- While the user drags a note or a selection to another pitch, the accidental signs stay as they were.
  The song decides them once, at the release.

**Tuplets**

- A tuplet is never offered on a selection that holds a bar or a breath mark, at its end or inside it. A
  tuplet therefore never begins or ends on one, and a saved tuplet always has both brackets on notes.
- A tuplet holds at least one note, and a rest may stand at any place in it: "rest, rest, note" is offered
  as a triplet, and three rests are not. A note changed into a rest of the same value keeps the tuplet
  while one note remains. A loaded or pasted tuplet of rests only is dropped with the reason "The tuplet
  held no notes, only rests."
- A loaded or pasted tuplet that begins or ends on anything but a note or a rest is dropped with the
  reason "A tuplet must consist of only notes and/or rests." A grace note at either end is refused in
  the same way, so a tuplet's bracket always starts and stops on a main note or a rest.
- A loaded tuplet whose number is not a tuplet grade, or whose ratio cannot be read, is dropped and
  reported; its notes stay and the file opens.

**Undo names**

- When an edit has no name of its own, its changes of the highest rank name it. Changes of one kind
  name it together, so two notes taken out are "Remove Notes". Note changes of mixed kinds are
  "Edit Notes", and line changes of mixed kinds "Edit Lines". Of changes to different kinds of thing,
  such as a beam and a tuplet, or the tempo and the fonts, the first change names the edit.
- A step that takes something out of the song is named "Remove …", whatever it takes: "Remove
  Note", "Remove Beam", "Remove Lyric", "Remove Ending".
- In the lyric editor, clearing a melisma line from a note is "Remove Lyric". Emptying a syllable and
  typing `_`, so that the note gets a melisma line, is "Edit Lyric".

## Blockers

**None.** Every track that held a pass back has landed on `develop`: the dialog
redesign, and the `ui-dialog-interface` track that owned `ui/dialog`. Passes 23a
to 23j begin on the package that track left behind.
