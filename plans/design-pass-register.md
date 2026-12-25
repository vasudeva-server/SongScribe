# Design pass register

**Type:** Register · long-lived  <br>
**Created:** 2026-08-14  <br>
**Status:** In progress

Which systems have still to go through the design regime in `~/.claude/guides/design.md`,
in what order they are taken, and which row waits for which. Three lists have a file of their own:

- *Reviewed*, what the completed passes covered: `plans/design-pass-register/reviewed.md`
- *Carry-forward findings*, what a finished pass found that a later pass owns: `plans/design-pass-register/carry-forward.md`
- *Settled promises*, how the app acts, as the user decided it: `plans/design-pass-register/settled-promises.md`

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
findings document per reviewed step, `<pass>` being the first number of the row's
*#* cell — owns the detail of one row.

**A row is the only thing a pass starts on.** `/design-pass` takes the first row down
the table that *Lanes* lets start, and `/design-pass 13` takes row 13, resolving its *Where* column
into the target. Work that is not on this table gets
a row before it gets a pass, which is what keeps the ordering above true rather
than aspirational.

**Every package under `src/main/java/songscribe` is named by some row's *Where*
column or by `reviewed.md`.** A package that neither names is a gap in the register, not a package exempt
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
which moves to `carry-forward.md`; any change to the system's
membership, entry point or cross-type rules, which goes to its file in
`guides/subsystems/` inside the pass that learned it; and each decision of the
user about how the app acts, which goes to `settled-promises.md`. A finding that is none of these —
resolved, or this pass's own — leaves with the file.

## What a Notes cell holds

**A *Notes* cell holds only what the row's pass acts on**: the reason for the
row's place in the order, its scope, or where its pass resumes.

**A cell that starts with *Independent* marks a row that waits for no row in the
table.** It starts on its own branch when *Lanes* lets it: rows with the mark that
are in different lanes run at the same time, and the rows of one lane run one at a
time. The mark is correct also for a row that is not the topmost of its lane.

**A cell that starts with *After* names each row that its row waits for**, with
the reason, which is one of the three in *When a row waits*. When a pass completes,
its close out writes *Independent* in each row that waited only for it.

**A type that the row only reads stands in a sentence that says *reads***, with the
number of its row. Such a row is never named after *After*.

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

**Rows 25v, 25z, 26f4, 28e and 30 run while no pass of another lane is open.**
The UI rows read their types throughout, as *Dependencies up the table* states,
so a change to one of those types reaches the files of every lane.

**Before step 9, bring the branch of the pass up to date with `develop`.** The user
merges the pass after its report, before the close out of another lane starts, and
the pass does not ask for the merge. Each close out changes
the same three places: the *Register* table, `reviewed.md` and `carry-forward.md`.

**A row that a split makes takes the lane of the row it replaces.** A new row
gets a lane in the change that adds it. A row whose territory is in no lane gets
a new lane, with a line in the table above.

## The order, and why

**The table puts each system below whatever it takes its types from, and above
whatever consumes it.** A pass changes the types its consumers use, so a consumer
reviewed first is reviewed against types that are about to move. The position
decides which free row of a lane is taken first. It does not make a row wait.

### When a row waits

**A row waits for a row above it for one of three reasons only:**

- it extends or implements a type of that row: a subclass, or a type that is a
  `PrefsValue`;
- the pass of that row moves code into or out of its types, as row 18n waits for
  row 18i4;
- it is an aggregate, which holds or starts every system above it: rows 18q, 24j,
  25z, 28e and 30.

**A row that only reads a type of an unreviewed row does not wait.** Its pass
reviews its system against that type as it is, and the later pass, when it changes
the type, corrects the row in the same pass. A merge conflict between two open
passes costs less than a pass that waits.

### Dependencies up the table

**Some rows read a type of a row below them, and no order removes that.** The UI
packages read each other in both directions: an action reads the main frame, and
the main frame holds the actions. Such a dependency is accepted. It is not a
defect of the table, and a pass does not wait for the row below.

A *Notes* cell that says *Up the table* names each such type that a read found,
with its row. The pass of the upper row reviews its system against that type as
it is. The pass of the lower row, when it changes the type, corrects the upper
row in the same pass. The two passes can run at the same time: the one that merges
later corrects the conflict.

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
findings would be too tangled to attribute. A row can also hold several small
systems of one family, where a read grouped them.

The tell that a row is really several passes: its types have separate invariants,
separate files in `guides/`, and separate reasons to change. `Song`, `Line`,
spans and ties share a package and share nothing else.

**Systems are named from a read, not from file names.** Every row in the table
came from a read of the code. A row that names a directory which no pass has read
carries the mark *(undecomposed)* — splitting it from
directory listings would be predicting boundaries before seeing them, which is
the error this file exists to avoid.

**Step 1 of a pass runs only for a row marked *(undecomposed)*.** It is the read:
it maps the row into its systems. Any other row is the target of one pass, by an
earlier read.

**A pass whose findings document needs more than eight decisions goes back to step 1,
maps its row and splits it**, because the row is still more than one pass.

**A map that names more than one pass replaces the row with one
row for each, in the order they are taken**, and the pass goes on as the first of
them. A decision of the map that a later row acts on goes to `carry-forward.md`,
tagged with that row.

**A split suffixes; it never renumbers.** When a read decomposes row 14, it
becomes 14a, 14b, 14c, and every row below keeps the number it had. **A row
number is permanent identity.** The findings in `carry-forward.md` are tagged with it by
passes that are finished and cannot be asked what they meant, so renumbering
would re-point every one of those tags at the wrong system. A suffixed row that
splits again suffixes again: 14b1, 14b2. A finding tagged with the number of a row that
was split belongs to its parts: each part's pass takes the findings about its types.

**A merge joins the numbers; it never drops one.** The *#* cell of a row that holds
several systems holds each of their numbers, joined with ` + `, as in
`18i3 + 18i4 + 18i5`. The first number names the pass: `/design-pass 18i3`, with its
record in `plans/design-pass-18i3/`. Any number of the cell resolves to the row, in a
command and in a *Notes* cell, and the pass claims the findings of `carry-forward.md`
that are tagged with any of them. A split of such a row deals its numbers out to the
new rows, and suffixes a number only where its own system splits.

A row added after the table was written takes the next free number, wherever in
the order it belongs — so a row numbered 29 can sit between 22 and 28a. **Table
position is the order; the number is only identity.** Read the order down the
table, never up the numbers.

## Register

| #  | System | Where | Status | Lane | Notes |
|----|---|---|---|---|---|
| 17 | Legacy I/O | `io` | - | - | Skip this. |
| 18i3 + 18i4 + 18i5 | Span mark geometry | `layout`: `TrillGeometry`, `TupletGeometry`, `EndingBracketGeometry`, `BracketRange`; `layout/stacking`: the tuplet slope and clearance of `StructuralStacker`, with `BracketLine` and `ScriptObstacle` | ⏳ | Layout | *Independent.* |
| 18j | Horizontal spacing | `layout`: `HorizontalSpacingCalculator`, `Spring`, `SpringSolveResult`, `SpringSpacer`, `OpticalSpacing`, `LyricLift` | ⏳ | Layout | *Independent.* |
| 18k | Lyric placement | `layout`: `LyricLayoutBuilder`, `LyricBoxLayout`, `LyricConnectorLayout` | ⏳ | Layout | *Independent.* |
| 18l | Skyline | `layout`: `StaffExtents`, `ShapeProfile`, `SupportPadding`, `Chord`; `layout/stacking`: `AlignedSide`, `InnerEdge`, `Outline`, `StaffAnchor` | ⏳ | Layout | *Independent.* |
| 18m | Layout result | `layout`: `LayoutResult`, `DecorationLayouts` | ⏳ | Layout | After 18i5, which takes the right edge of an ending's ink out of `LayoutResult.DecorationLayout.Volta`. |
| 18n | Stacking | `layout/stacking`: `StackingLayer`, `StackingContext`, `StackingUtils`, `NoteAttachedStacker`, `StructuralStacker`, `SystemStacker`, `DynamicGrouper`, `VerticalStackingCalculator` | ⏳ | Layout | After 18i4, which takes the slope and the clearance of the tuplet bracket out of `StructuralStacker`. |
| 18o + 18p | Edit placement and hit resolution | `layout`: `MeasuredLine`, `InsertionSpacingCalculator`, `EditFitGate`, `KeyEditFitCalculator`, `LyricEditFitCalculator`, `HitRegionBuilder`, `LayoutHitTester`, `SweepRange`, `ElementHitGeometry` | ⏳ | Layout | *Independent.* The pass takes the preview placement out of `LayoutHitTester` and puts it with the edit placement. `InsertionSpacingCalculator.calculateInsertion` reads a `LayoutResult` (18m). |
| 18q | Layout engine | `layout`: `LayoutEngine` | ⏳ | Layout | After 18i3 to 18p: it takes every system of row 18. |
| 19c | Render context | `ui/renderer`: `LineInvariants`, `ElementFrame`, `ColorPriority`, `ScoreColors`, `SelectionProvider`, `ElementRenderer`, `RenderingUtils` | ⏳ | Renderers | *Independent.* `LineInvariants` reads `LayoutResult` (18m), and `ElementFrame` reads `DecorationLayouts` (18m) and `NoteAttachedStacker` (18n). |
| 19e + 19f | Element and staff end renderers | `ui/renderer`: `StaffElementRenderer`, `RestRenderer`, `BarRenderer`, `ArticulationRenderer`, `StaffHeaderRenderer`, `KeySignatureRenderer`; `shape`: `AccentShape` | ⏳ | Renderers | After 19c: the four element renderers implement `ElementRenderer`. `StaffHeaderRenderer` and `KeySignatureRenderer` read the render context (19c), and they draw a `StaffHeader` and a `CautionaryKeySignature`. `AccentShape` is here because it is the ink of the accent articulation; no renderer names it. |
| 19d + 19g | Glyph run and span renderers | `ui/renderer`: `GlyphRun`, `ScaledGlyph`, `BeamGroupRenderer`, `TieRenderer`, `HairpinRenderer`, `TrillRenderer`, `TupletRenderer`, `EndingRenderer`; `shape`: `HairpinShape`, `TupletBracketShape`, `EndingBracketShape` | ⏳ | Renderers | *Independent.* `GlyphRun` reads `RenderingUtils.MUSIC_FONT` (19c), and the renderers read the span geometry types (18i3 to 18i5). |
| 19h + 19i + 19j | Attachment, lyric and attribution renderers | `ui/renderer`: `AttachmentRenderer`, `PlacedAttachment`, `DecorationContentRenderer`, `AnnotationRenderer`, `MetronomeRenderer`, `TempoChangeRenderer`, `BeatChangeRenderer`, `SongTempoMarkRenderer`, `DynamicMarkingRenderer`, `FermataRenderer`, `LyricTextRenderer`, `LyricConnectorRenderer`, `AttributionRenderer` | ⏳ | Renderers | After 19c: `LyricTextRenderer` implements `ElementRenderer`. The renderers read the render context (19c). Each attachment renderer reads a `DecorationLayout` (18m), and the two lyric renderers read `LyricBoxLayout` and `LyricConnectorLayout` (18k). |
| 26c + 26d + 26f7 | Alerts, mode and output | `ui`: `LocalizedMessage`, `OptionDialogs`, `Mode`, `Output` | ⏳ | UI base | *Independent.* `Output` takes no type from another row. Above row 20a because the selection, the edit modes, the dialogs and the actions read the alert types or `Mode`. `PrintAction`, the score view and the main window read `Output`. |
| 20a | Selection | `ui/selection`: `Selection`, `ElementSelection`, `SelectionCoordinator`, `SelectionCache`, `SelectionDragTracker` | ⏳ | Actions | *Independent.* `SelectionCoordinator` reads `Mode` (26d). *Up the table:* `ActionReflector` (20c), `UIAction` (24a) and `LineComponent` (25s). |
| 20b + 26f1 | Range eligibility and edit operations | `ui/selection`: `RangeQueries`, `TupletToggleInfo`; `ui`: `MusicEditOperations`, `SlideOperations`, `EditResult` | ⏳ | Actions | *Independent.* The operations read `ElementSelection` and `SelectionCoordinator` (20a). Above row 24a because the actions and the score view read these types. |
| 26e + 20c | Fit refusals and actions on a selection | `ui`: `FitRefusals`; `ui/selection`: `ActionReflector`, `SelectionActionApplier` | ⏳ | Actions | *Independent.* `FitRefusals` and `SelectionActionApplier` read `EditFitGate` (18o), `SelectionActionApplier` reads `LocalizedMessage` and `OptionDialogs` (26c), and `ActionReflector` reads `SelectionCoordinator` (20a). Above row 22 because `GraceModeManager` reads `ActionReflector`, and above row 23a because the dialogs read `FitRefusals`. *Up the table:* `UIAction` (24a) and `Actions` (24j). |
| 21 | Clipboard | `ui/clipboard`; `message/notification`: `ClipboardDidChangeNotification` | ⏳ | Clipboard | *Independent.* It imports only `dom` and `message`. |
| 22 | Edit modes | `ui/edit`; `message/notification`: `GraceModeStateDidChangeNotification`, `InsertionPointModeDidChangeNotification`, `PreviewElementDidChangeNotification` | ⏳ | Actions | *Independent.* It reads `SelectionCoordinator` (20a), `ActionReflector` (20c), and `LocalizedMessage` and `OptionDialogs` (26c). *Up the table:* `PrefsKey` (28a), `UIAction` (24a), `Actions` (24j), `MidiController` (26f10), `EntryGesture` (25k), `InsertionPointOverlay` and `InsertionMarkerOverlay` (25l), `PreviewElementManager` and `AcceptedInsertion` (25r), `LineComponent` (25s), and `ScoreViewController` (25v). |
| 28a + 28c + 28d | Preferences, file types and document fonts | `prefs`; `songscribe`: `FileExtensions`; `util`: `LengthUnit`, `FileUtils`; `font`: `DocumentFonts`, `FontKey`, `ReferenceInk`, `SourceSans3Font`; `message/notification`: `PrefsDidChangeNotification`, `RecentDocumentsDidChangeNotification` | ⏳ | Platform | *Independent.* `LengthUnit` is a `PrefsValue`, and `PrefsUpgrade` reads it. `DocumentFonts` reads `Prefs`, and `FontKey` reads `SystemPrefsKey`. |
| 26f2 + 26f3 | macOS bridge and appearance | `ui/platform/mac`: `ObjC`, `MacCursor`, `MacWindowControls`; `ui`: `Appearance`, `AppearanceManager`; `util`: `SystemShadeDetector` | ⏳ | Platform | After 28a: `Appearance` is a `PrefsValue`. `AppearanceManager` reads `Prefs` (28a). `MacCursor`, `MacWindowControls` and `SystemShadeDetector` read `ObjC`. Above row 23a because `PreferencesDialog` reads `Appearance`, and the menus, the preview element and the main window read the bridge. |
| 26f4 | UI utilities | `util`: `UIUtils` | ⏳ | Platform | *Independent.* It reads `AppearanceManager` (26f3), `RenderingUtils` (19c) and `SourceSans3Font` (28d). Above row 23a because the UI rows read it throughout. *Up the table:* `UIAction` (24a). |
| 26f5 | Tooltip UI | `ui`: `ScreenScaleToolTipUI` | - | - | Skip this. |
| 25a + 25b + 25c | Text and numeric inputs | `ui/component`: `MyJTextField`, `MyJTextArea`, `SelectionHidingCaret`, `TextFocusDelegate`, `NonBlankGuard`, `NonBlankTextField`, `NonBlankTextArea`, `NumericRange`, `NumericRangeVerifier`, `NumericSpinner`, `NumericTextField`, `InputUtils`; `message/notification`: `TextEditingDidChangeNotification` | ⏳ | Components | *Independent.* `NonBlankGuard` and `NumericRangeVerifier` read `LocalizedMessage` and `OptionDialogs` (26c), and `NonBlankGuard` and `InputUtils` read `StringUtils` (28b). Above row 23a because the dialogs read the inputs. `TextFocusDelegate` posts the notification, and so does `LyricEditor` (25p). `InputUtils` is here because the numeric inputs are its only readers in `ui/component`. |
| 25d + 25f | Leaf widgets and title text | `ui/component`: `ChevronMenuButton`, `TickSlider`, `ThemeAwareMatteBorder`; `ui/component/score`: `TitleKind`, `TitleText`, `TitlePreview` | ⏳ | Components | *Independent.* No widget takes a type from another row. Above row 23a because the dialogs read the three widgets, and the song settings read `TitleKind` and `TitlePreview`. *Up the table:* `TitleKind` reads `SongSettingsDialog.Section` (23g). |
| 25e + 26f6 | List cells and key display | `ui/component`: `BaseLabel`, `DurationListCellRenderer`; `ui`: `KeyDisplay`, `KeyCellRenderer` | ⏳ | Components | *Independent.* `DurationListCellRenderer` and `KeyDisplay` read `RenderingUtils` (19c). The label of each cell renderer extends `BaseLabel`. Above row 23a because the mark dialogs read `DurationListCellRenderer`, and `KeyChangeDialog` reads `KeyCellRenderer`. |
| 25g + 25i + 25m | Activation gate, song document and starting mark prompt | `ui/component`: `ActivationGate`, `SongDocument`, `StartingMarkPrompt`; `message/notification`: `ApplicationDidBecomeActiveNotification`, `ApplicationDidEnterBackgroundNotification` | ⏳ | Components | *Independent.* `StartingMarkPrompt` reads `LocalizedMessage` and `OptionDialogs` (26c). `SongDocument` takes no type from another row. Above row 25r because `PreviewElementManager` handles the two notifications, and `PreviewElementInserter` reads `StartingMarkPrompt`. `ActivationGate` is the only poster of the notifications. |
| 25h | Splash window | `ui/component`: `SplashWindow` | - | - | Skip this. |
| 23a | Dialog window | `ui/dialog`: `BaseDialog`, `Modality`, `DialogGeometry`, `DialogGeometryStore`; `message/notification`: `DialogVisibilityDidChangeNotification` | ⏳ | Dialogs | *Independent.* `BaseDialog` reads `Bindings` (29) and `ThemeAwareMatteBorder` (25d), and `DialogGeometryStore` reads `Prefs` (28a). |
| 23b + 23c | Dialog contract and other-value prompt | `ui/dialog`: `StandardDialog`, `DialogOps`, `DialogController`, `DocumentDialogController`, `AfterCommit`, `ValidationResult`, `ValidationFailure`, `OtherValueComboBox`, `OtherValue`, `OtherValuePrompt`, `OtherValueController`, `OtherValueDialog`, `ConfValues` | ⏳ | Dialogs | After 23a: `StandardDialog` extends `BaseDialog`. `OtherValueDialog` reads `NonBlankTextField` (25b). |
| 23d + 23e | Mark and key change dialogs | `ui/dialog`: `MarkDialog`, `AttachmentDialogController`, `AttachmentTarget`, `MetronomeDialogController`, `AnnotationController`, `AnnotationDialog`, `AnnotationDraft`, `BeatChangeController`, `BeatChangeDialog`, `TempoChangeController`, `SongTempoController`, `TempoDialog`, `TempoSection`, `KeyChangeDialog`, `KeyChangeDialogController` | ⏳ | Dialogs | After 23b: `MarkDialog` and `KeyChangeDialog` extend `StandardDialog`, and `AttachmentDialogController`, `SongTempoController` and `KeyChangeDialogController` extend `DialogController`. `TempoSection` reads `OtherValueComboBox`, and `AnnotationDialog` reads `ConfValues` (23c). `SongTempoController` is here because it shares `TempoDialog` with `TempoChangeController`. The mark dialogs read `NonBlankTextArea` (25b), `NumericRange` and `NumericSpinner` (25c), `ChevronMenuButton` (25d) and `DurationListCellRenderer` (25e). `KeyChangeDialogController` reads `KeyEditFitCalculator` (18o), and `KeyChangeDialog` reads `KeyCellRenderer` (26f6). |
| 23f | Font chooser | `ui/dialog/fontchooser` and its subpackages `listeners`, `model`, `panes`; `ui/dialog`: `FontDialog`, `FontDialogController`, `FontChoice` | - | - | Skip this. |
| 23g | Song settings | `ui/dialog`: `SongSettingsDialog`, `SongSettingsController`, `SongSettingsInput`, `SongSettingsOutput`, `LyricsContext`, `SongSettingsTitleTab`, `SongSettingsFontTab`, `SongSettingsAttributionTab`, `SongSettingsDateInputRow`, `SongSettingsLayout`, `FontSettingRow` | ⏳ | Dialogs | After 23a and 23b: the tabs extend `BaseDialog.Tab`, `SongSettingsDialog` extends `StandardDialog`, and the controller extends `DocumentDialogController`. The controller reads `LyricEditFitCalculator` (18o), and the attribution tab reads `AttributionRenderer` (19j). The tabs read `DocumentFonts` (28d), `MyJTextField` and `MyJTextArea` (25a), `NonBlankTextArea` (25b), `NumericTextField`, `NumericRange` and `InputUtils` (25c), and `TitleKind` and `TitlePreview` (25f). `FontSettingRow` reads `FontDialog`, whose row, 23f, no pass takes. |
| 23h | Preferences dialog | `ui/dialog`: `PreferencesDialog` | ⏳ | Dialogs | After 23a: it extends `BaseDialog` directly, with no `DialogOps`. It writes `Prefs` (28a), and it reads `TickSlider` (25d) and `Appearance` (26f3). *Up the table:* `MidiController` and `PlaybackVolume` (26f10), and `PlaybackController` (26f11). |
| 23i | About window | `ui/dialog`: `AboutDialog` | - | - | Skip this. |
| 23j | File chooser | `ui/dialog`: `PlatformFileDialog`, `PropertiesStateStore` | ⏳ | Dialogs | *Independent.* `PlatformFileDialog` reads `ExtensionFileFilter` (28c), which it converts. `MainFrame` is the only caller of both types. |
| 26f8 | Zoom | `ui`: `ZoomController`; `ui/platform/mac`: `PinchZoomGesture` | ⏳ | UI base | *Independent.* The two types read `ScoreView` and no other type of another row. `PinchZoomGesture` is here because it changes the zoom of a `ScoreView`. Above row 24a because the zoom actions read `ZoomController`. |
| 24a | Action base | `ui/action`: `UIAction`, `SelectableUIAction`, `StickyUIAction`, `ActionGroup` | ⏳ | Actions | *Independent.* `UIAction` reads `ElementSelection` (20a), `SelectionActionApplier` (20c), `InsertionPointMode` (22), `BaseDialog` (23a), `Prefs` (28a) and `MusicEditOperations` (26f1). *Up the table:* `ScoreViewController` (25v), `MidiController` (26f10) and `PlaybackController` (26f11). |
| 24b + 24c | Entry tools and note modifiers | `ui/action`: `ModeAction`, `CycleModeAction`, `RestModeAction`, `ElementTypeAction`, `FinalDoubleBarlineAction`, `DurationActionGroup`, `NonDurationActionGroup`, `PreviewElementAction`, `NoteOnlyAction`, `DotAction`, `AccidentalAction`, `ArticulationAction`, `DynamicMarkingAction`, `FermataAction`; `message/notification`: `ElementTypeWasSelectedNotification`, `BarWasSelectedNotification`, `DurationWasSelectedNotification`, `ModeDidChangeNotification`, `RestModeDidChangeNotification` | ⏳ | Actions | After 24a: the actions extend its types, the two groups extend `ActionGroup`, and each note modifier answers a write through `UIAction.ElementModifiable`. The actions for the mode and the element type post the five notifications. *Up the table:* `AccidentalAction` reads `MidiController` (26f10). |
| 24d + 24e | Commands on the selection | `ui/action`: `TrillAction`, `TupletAction`, `HairpinAction`, `FirstSecondEndingAction`, `StemDirectionAction`, `ToggleNotationAction`, `UndoRedoAction`, `UndoAction`, `RedoAction`, `CutAction`, `CopyAction`, `PasteAction`, `DeleteAction`, `SelectAllElementsAction`, `DeselectAction`, `InsertLineAction`, `EditLyricAction` | ⏳ | Actions | After 24a: each action extends `UIAction`. `TrillAction` and `HairpinAction` read `RangeQueries` (20b), and `StemDirectionAction` and `ToggleNotationAction` read `MusicEditOperations` (26f1). No action imports `ui/clipboard`. *Up the table:* `LyricEditor` (25p) and `ScoreViewController` (25v). |
| 24f + 24g + 24h + 24i | Dialog, file and window commands | `ui/action`: `DialogOpenAction`, `SongSettingsOpenAction`, `PreferencesOpenAction`, `AboutOpenAction`, `AnnotationAction`, `BeatChangeAction`, `TempoChangeAction`, `KeyChangeAction`, `NewAction`, `OpenAction`, `OpenRecentAction`, `ClearRecentsAction`, `SaveAction`, `SaveAsAction`, `RevertToSavedAction`, `PrintAction`, `QuitAction`, `CloseWindowAction`, `ZoomAction`, `ZoomStopAction`, `ZoomWindowAction`, `MinimizeWindowAction`, `FocusScoreAction`, `ToggleMessagesAction`, `LaunchAction` | ⏳ | Actions | After 24a and 22: each action except `LaunchAction` extends `UIAction`, and `KeyChangeAction` implements `InsertionPointMode.Client`. `LaunchAction` extends `AbstractAction`. The dialog openers read the dialogs that they open (23d, 23e, 23g and 23h). `AboutOpenAction` reads `AboutDialog`, whose row, 23i, no pass takes. `ClearRecentsAction` reads `RecentDocumentsManager` (28a), `PrintAction` reads `Output` (26f7), and the zoom actions read `ZoomController` (26f8). *Up the table:* `InsertionPointOverlay` (25l). |
| 24j | Action registry | `ui/action`: `Actions` | ⏳ | Actions | After 24a to 24h: it holds an instance of each of their actions. *Up the table:* `ScoreViewController` (25v). |
| 26f9 | Menus | `ui/menu`; `ui/platform/mac`: `MacNativeMenuController` | ⏳ | Actions | *Independent.* The menus read `Actions` (24j), `MenuController` reads `RecentDocumentsManager` (28a), and `MacNativeMenuController` reads `ObjC` (26f2) and `DialogVisibilityDidChangeNotification` (23a). `MacNativeMenuController` is here because `MenuController` is its only reader. Above row 25j because `TupletPopupButton` reads `TupletMenuItems`, and above row 25z because `MainFrame` reads `MenuController`. |
| 25k + 25l | Score component and overlay bases | `ui/component/score`: `ScoreComponent`, `EntryGesture`, `OverlayHost`, `LineOverlayComponent`, `InsertionMarkerOverlay`; `ui/component`: `InsertionPointOverlay` | ⏳ | Score view | *Independent.* `InsertionMarkerOverlay` reads `ScoreColors` (19c). `InsertionPointOverlay` is here because `InsertionPointMode` shows it together with the marker. *Up the table:* `LineComponent` (25s) and `PlaybackController` (26f11). |
| 25n + 25o | Lint marks and Messages panel | `ui/component/score`: `LintCallout`, `LintCalloutController`, `LintToolTipPlacement`; `ui/component`: `ReportPanel`; `message/notification`: `LintCalloutWasDismissedNotification`, `LintMarkWasHoveredNotification`, `LintMarkSelectionDidChangeNotification` | ⏳ | Score view | *Independent.* `ReportPanel` reads `ObservableValue` and `ValueProperty` (29). `LintCalloutController` posts `LintCalloutWasDismissedNotification`, which `ReportPanel` handles, and `LineComponent` (25s) posts `LintMarkWasHoveredNotification`. |
| 25p | Lyric editor | `ui/component`: `LyricEditor` | ⏳ | Score view | After 25a: it extends `MyJTextField`. It reads `OptionDialogs` (26c) and `FitRefusals` (26e). *Up the table:* `LineComponent` (25s). |
| 25q | Pitch moves | `ui/component/score`: `NoteDragHandler`, `PitchShifter` | ⏳ | Score view | *Independent.* `NoteDragHandler` reads `EditModeManager` (22) and `Mode` (26d), and both types read `Prefs` (28a). *Up the table:* `PreviewElementManager` (25r), `LineComponent` (25s) and `MidiController` (26f10). |
| 25r | Preview element | `ui/component/score`: `PreviewElementManager`, `PreviewElementInserter`, `AcceptedInsertion`, `PreviewOverlayRegistry`, `PreviewCursorHider`, `RecordedInkOverlay`, `PreviewElementOverlay`, `GraceGlissandoPreviewOverlay` | ⏳ | Score view | After 25l: the overlays extend `LineOverlayComponent`. They read `StaffElementRenderer` (19e), which they record into a `DisplayList`. `PreviewElementInserter` reads `EditModeManager` (22), `StartingMarkPrompt` (25m) and `FitRefusals` (26e), `PreviewElementManager` reads the notifications of rows 22, 23a, 24b and 25g, and `PreviewCursorHider` reads `MacCursor` (26f2). *Up the table:* `LineComponent` (25s), and `PlaybackController` and `PlaybackStateDidChangeNotification` (26f11). |
| 25s | Line component | `ui/component/score`: `LineComponent`, `LineRenderer`, `LineSelectionHandler` | ⏳ | Score view | After 25k: `LineComponent` extends `ScoreComponent`. The row reads types of rows 19c, 22, 24j, 25n, 25p, 25q, 25r and 28a. `LineRenderer` reads the renderers of rows 19e to 19j, and a double-click opens the dialogs of rows 23d, 23e and 23g. *Up the table:* `ComponentNames` (25z), `MidiController` (26f10) and `PlaybackController` (26f11). |
| 25t + 25u | Text blocks and score panels | `ui/component/score`: `LyricsComponent`, `UnderLyricsComponent`, `BanglaLyricsComponent`, `TranslationComponent`, `FootnotesComponent`, `TitleComponent`, `ScorePanel`, `MainPanel`, `StaffPanel`, `LinePanel`, `TextPanel`, `StaffLinesLayout` | ⏳ | Score view | After 25k: each text block extends `ScoreComponent`. `TitleComponent` reads `TitleText` (25f) and `Actions` (24j), and `MainPanel` reads `TitleKind` (25f). Below row 25s because the panels read the components of that row, which they hold. |
| 25v | Score view | `ui/component`: `ScoreView`, `ScoreViewState`, `ScoreViewController`, `ScoreInputHandler`, `InputHandlerCallback`; `message/notification`: `MusicSelectionDidChangeNotification` | ⏳ | Score view | After 19c, 22, 25l and 25r: `ScoreView` implements `SelectionProvider` (19c), `ScoreActions` (22) and `OverlayHost` (25l), and row 25r moves the ownership of the overlays to `OverlayHost` or `ScoreView`. The row reads types of rows 20a, 20b, 21, 24d, 24j, 25i, 25m, 25n, 25p, 25q, 25s, 25u, 26f1, 26f7, 26f8, 28a and 29. `ScoreView` is the only poster of the notification. *Up the table:* `ComponentNames` (25z); `PlaybackController` and `PlaybackState` (26f11). |
| 25j + 25w + 25x + 25y | Toolbars, buttons and status bar | `ui/component/toolbar`; `ui/component`: `ToolbarButton`, `ToolbarToggleButton`, `StickyToggleButton`, `StatusBar`, `ZoomStatusBarPanel`, `BasePopupButton`, `PopupMenuButton`, `PopupToolbarButton`, `BarlinePopupButton`, `StaffAnnotationPopupButton`, `TupletPopupButton`, `ModeCycleButton`; `message/notification`: `MenuWillOpenNotification` | ⏳ | Score view | *Independent.* The toolbar buttons read `UIAction` and `SelectableUIAction` (24a), and `ZoomStatusBarPanel`, the toolbars and three popup buttons read `Actions` (24j). `StatusBar` and `MainToolbarPanel` read `ThemeAwareMatteBorder` (25d), `StatusBar` reads `PreviewElementDidChangeNotification` (22), and `ZoomStatusBarPanel` reads `Bindings` (29) and `ZoomController` (26f8). `TupletPopupButton` reads `ScoreViewController` (25v) and `TupletMenuItems` (26f9), and the status bar reads types of row 25v. `ModeCycleButton` reads `ModeAction` (24b) and `GraceModeManager` (22), and it is here because `MainToolbarPanel` is its only reader. *Up the table:* `ComponentNames` (25z) and `PlaybackController` (26f11). |
| 25z | Main window | `ui/component`: `MainFrame`, `ComponentNames` | ⏳ | Score view | After 25g, 25i, 25o, 25v, 25w and 25y: `MainFrame` builds the components of those rows. It reads `PlatformFileDialog` (23j), `SaveAction` (24g), `Actions` (24j), `Prefs` (28a), `FileUtils` (28c), `MusicEditOperations` (26f1), `MacWindowControls` (26f2), `Output` (26f7) and `MenuController` (26f9). It also builds `SplashWindow`, whose row, 25h, no pass takes. `ComponentNames` is here because it names the components of the main window. *Up the table:* `MidiController` (26f10), `PlaybackController` (26f11) and `SongScribe` (30). |
| 26f10 | MIDI output | `ui/playback`: `MidiController`, `PlaybackVolume` | ⏳ | Playback | After 28a: `PlaybackVolume` is a `SliderStep`, which is a `PrefsValue`. `MidiController` reads `ObservableValue` and `ValueProperty` (29), `Prefs` (28a) and `LocalizedMessage` (26c). It is here because the playback rows go together. |
| 26f11 | Playback | `ui/playback`: `PlaybackController`, `PlaybackState`, `SequencerAction`, `PlayStopAction`, `RewindAction`, `LoopPlaybackAction`, `PlayWithRepeatsAction`; `message/notification`: `PlaybackStateDidChangeNotification` | ⏳ | Playback | After 24a: `SequencerAction` extends `UIAction`. `PlaybackController` reads `MidiController` (26f10), `ElementSelection` (20a), `LineInvariants` (19c), `OptionDialogs` (26c) and `Prefs` (28a). `PlaybackController` is the only poster of the notification, and it holds the four actions. |
| 28e | Leaf utilities | `songscribe`: the generated `Strings` and `Version`, and `strings.properties`; `util`: `Copyable`, `Debounce`, `DesktopUtils`, `GraphicUtils`, `LogUtils`, `ModifierState`, `Utils` | ⏳ | Closing | After 23a, 24j, 25z, 26f11 and 28a, which own the static senders on the message bus: this pass makes the bus an object. The utilities are swept as encountered. |
| 30 | Application entry point | `songscribe`: `SongScribe`; `error` | ⏳ | Closing | After every row above it: it starts each of their systems, and nothing consumes it. `RuntimeError` is here because this row decides the fatal-error path. |

Legend: ⏳ not started · 🔄 in progress · ⛔ blocked · - skipped: no pass takes the
row, and no row waits for it

**Next free number: 35.** A number is never used twice, and a row whose pass
completed is deleted.

## Blockers

**None.** Every track that held a pass back has landed on `develop`: the dialog
redesign, and the `ui-dialog-interface` track that owned `ui/dialog`. Passes 23a
to 23j begin on the package that track left behind.
