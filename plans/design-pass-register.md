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

**A row number is the only way to start a pass.** `/design-pass 13` takes row 13,
resolving its *Where* column into the target. Work that is not on this table gets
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

## The order, and why

**Each system is reviewed after whatever it takes its types from, and before
whatever consumes it.** A pass changes the types its consumers use, so a consumer
reviewed first is reviewed against types that are about to move.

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
the order it belongs — so a row numbered 29 can sit between 22 and 23. **Table
position is the order; the number is only identity.** Read the order down the
table, never up the numbers.

## Register

| #  | System | Where | Status | Notes |
|----|---|---|---|---|
| 16d2 | Reader body | `io/musicxml`: `MusicXmlReader`, `SongMapper`, `MeasureMapper`, `NoteMapper`, `ProxyMusicAccess`; `io`: `ReadAnnotation` | ⏳ | The body of the live boundary — converts measures into domain types, and orders the header and the body. Takes the items both halves share. Tests (`io/musicxml`): `ReaderCase`, `FileWithNoLineReadTest`, `GraceGlissandoReadTest`, `MusicXmlDamagedNumberReadTest`, `MusicXmlTempoReadTest`, `UnknownLyricNumberReadTest`, `MusicXmlNoteBoundsTest`, `MusicXmlLyricChainTest`, `MusicXmlDroppedMarkReadTest`, `MusicXmlUnwrittenMarkReadTest`, `ProxyMusicAccessSupportsTest`, `MusicXmlAnnotationTest`, `MusicXmlTieTest`, `MusicXmlOffsetRoundTripTest`, `UnstorableCharacterRoundTripTest`. |
| 16e | Song files | `io`: `SongFileLoader`, `SongLoadResult`, `SongFileWriter` | ⏳ | The disk boundary: open and save, for either format. Tests: `io/SongFileLoaderTest`, `io/SongFileWriterTest`. |
| 17 | Legacy I/O | `io` | - | Skip this. |
| 18 | Layout | `layout`, `layout/stacking`, `hit` | ⏳ | *(undecomposed)* — visibly several systems: columns, spring spacing, lyric layout, beams, accidentals, hit testing, the layout result, geometry primitives. Split on the read. |
| 19 | Rendering | `ui/renderer` | ⏳ | *(undecomposed)* |
| 20 | Selection | `ui/selection` | ⏳ | |
| 21 | Clipboard | `ui/clipboard`; `message/notification`: `ClipboardDidChangeNotification` | ⏳ | |
| 22 | Edit modes | `ui/edit`; `message/notification`: `GraceModeStateDidChangeNotification`, `InsertionPointModeDidChangeNotification`, `PreviewElementDidChangeNotification` | ⏳ | |
| 29 | Bindings | `binding`, `ui/binding` | ⏳ | Consumers today: `ui/dialog` (13 files), `ui/component` (2: `ScoreView`, which already owns a `Bindings`, and `ZoomStatusBarPanel`), `prefs` (1). `plans/bindings-outside-dialogs.md` adds `Actions` as an owner; `dom` is no consumer. |
| 23 | Dialogs | `ui/dialog`, `ui/dialog/fontchooser`; `message/notification`: `DialogVisibilityDidChangeNotification` | ⏳ | *(undecomposed)* — `ui/dialog/fontchooser` has three subpackages: `listeners`, `model`, `panes`. |
| 24 | Actions | `ui/action`; `message/notification`: `ElementTypeWasSelectedNotification`, `BarWasSelectedNotification`, `DurationWasSelectedNotification`, `ModeDidChangeNotification`, `RestModeDidChangeNotification` | ⏳ | *(undecomposed)* — 60 files. |
| 25 | Score components | `ui/component`, `ui/component/score`, `ui/component/toolbar`; `message/notification`: `ApplicationDidBecomeActiveNotification`, `ApplicationDidEnterBackgroundNotification`, `LintCalloutWasDismissedNotification`, `LintMarkSelectionDidChangeNotification`, `LintMarkWasHoveredNotification`, `MenuWillOpenNotification`, `MusicSelectionDidChangeNotification`, `TextEditingDidChangeNotification` | ⏳ | *(undecomposed)* |
| 26 | UI shell | `ui`, `ui/menu`, `ui/platform/mac`, `ui/playback`; `message/notification`: `PlaybackStateDidChangeNotification`, `ZoomDidChangeNotification` | ⏳ | *(undecomposed)* — `ui/platform` itself holds no files; everything is in `ui/platform/mac`, which holds six. |
| 27 | MIDI | `midi` | ⏳ | |
| 28  | Leaf utilities | `songscribe`: `FileExtensions`, and the generated `Strings` and `Version`; `font`: `DocumentFonts`, `FontKey`, `ReferenceInk`, `SourceSans3Font`; plus `util`, `error`, `shape`, `prefs`; `message/notification`: `PrefsDidChangeNotification`, `RecentDocumentsDidChangeNotification` | ⏳ | Swept as encountered; a pass of their own only if one earns it. `strings.properties` is this row's too. |
| 30 | Application entry point | `songscribe`: `SongScribe` | ⏳ | It starts every system above it and nothing consumes it, so it is reviewed after all of them. |

Legend: ⏳ not started · 🔄 in progress · ⛔ blocked

**Next free number: 34.** A number is never used twice, and a row whose pass
completed is deleted.

## Reviewed

What completed passes covered, and each type that a pass created, which counts as
reviewed. A type that is neither here nor in a row's *Where* column is not
reviewed.

- Whole packages: `engraving`, `lifecycle`, `lint`, `message/mutation`, `report`, `smufl`
- `font`: `AttributionFonts`, `DocumentFont`, `FontDescription`, `FontSize`, `InstalledFonts`,
  `LocalFonts`, `LyricBoxMetrics`, `MusescoreIconFont`, `TextMeasurement`
- `ui/action`: `ActionPresentation`, `MirroredUIAction`, `PreferenceToggleAction`,
  `ScoreFocusedEditAction`, `ToggleUIAction`
- `ui/component`: `LinePlacement`, `ReportStatus`, `SplitWordPrompt`
- `binding`: `ObservableView`
- `message`: `HandlerPriority`, `Message`, `MessageCenter`, `MessageSubscription`
- `undo`: `OpNames`, `UndoHistory`
- `message/notification`: `ActiveScriptDidChangeNotification`, `DocumentDidLoadNotification`,
  `DocumentWasSavedNotification`, `EditWasRefusedNotification`, `EditWasReplayedNotification`,
  `LintInputsDidChangeNotification`, `ModifiedStateDidChangeNotification`,
  `SongDidChangeNotification`, `SongWasEditedNotification`, `UndoStateDidChangeNotification`
- `io`: `DamagedDocumentException`, `DocumentValidation`, `FileInputSource`, `HardenedXmlFactories`, `IndexPair`,
  `LaterBodyReader`, `LegacyBodyReader`, `LegacyVersion`, `LyricNumbers`, `MetronomePrint`,
  `OriginalBodyReader`, `StoredLyric`, `TagName`
- `io/musicxml`: `AccidentalMapping`, `AnnotationXml`, `BarlineStyleMapping`, `BeatUnitMapping`,
  `BuildContext`, `CreatorType`, `CreditType`, `DirectionBuilder`, `EndingNumber`, `FontFields`,
  `ForeignSoftwareException`, `HeaderBuilder`, `HeaderMapper`, `LyricBuilder`, `LyricsSourceMapping`,
  `MeasureBuilder`, `MiscellaneousField`, `MusicSourceMapping`, `MusicXmlBinding`, `MusicXmlLookup`, `MusicXmlParser`, `MusicXmlSerializer`,
  `MusicXmlTags`, `MusicXmlUnits`, `MusicXmlWriter`, `NewerMajorVersionException`, `NoteBuilder`,
  `NoteSpanBuilder`, `NoteTypeMapping`, `PitchSpelling`, `RelativeTenths`, `ScoreHeader`, `ScorePartwiseBuilder`,
  `SoftwareProvenance`, `SupportedFeature`, `SyllabicMapping`, `Ticks`,
  `UnsupportedVersionException`, `WedgeTypeMapping`, `WrittenNotes`, `XmlToken`
- `dom`: `Accidental`, `AccidentalChain`, `AccidentalScanView`, `AccidentalState`,
  `Annotation`, `AnnotationAttachment`, `Articulation`, `ArticulationInk`,
  `ArticulationType`, `AtRepeat`, `Attachment`, `AttachmentKind`, `AttachmentLoadPass`, `Attribution`,
  `AttributionLines`, `BarAppearance`,
  `BarElement`, `Beam`, `BeamLevel`, `BeatChange`, `BeatChangeAttachment`, `BeatUnit`,
  `BeatsPerMinute`, `BreathMarkElement`, `BreathMarkLoadPass`, `ChainEdit`,
  `ChainedAccidental`, `ChangeHeading`, `ChangeLines`, `ChangeReason`, `ChangeReport`,
  `ConflictingHostSyllableException`, `Credit`, `CreditForm`, `CreditSource`, `CreditedName`, `Cursor`, `DeliveredEdit`, `DetachedRun`, `DiatonicPitch`, `Direction`, `Displacement`, `DocPx`, `DocumentScale`, `Dots`, `Dottable`,
  `DottableGlyphAppearance`, `DynamicAttachment`, `EditAnswer`, `EditOutcome`, `EditRecorder`, `EditSession`,
  `ElementAppearance`, `ElementBounds`,
  `ElementChange`, `ElementInLine`, `ElementLocation`, `ElementSubstitution`, `ElementType`, `ElementWrite`, `Ending`, `EndingSectionRule`,
  `FermataAttachment`, `FileDate`, `GlissandoLoadPass`, `GlyphAppearance`, `GracePairLyrics`,
  `Hairpin`, `IndexedList`, `IntrinsicHeight`, `Key`, `KeyChangeElement`, `KeyChangeSite`,
  `KeyChangeStranding`, `KeyEdit`, `KeyInheritance`, `KeySignatureAppearance`, `KeySignatureExtent`, `KeyedMarks`,
  `Line`, `LineContent`, `LineDraft`, `LineJudgedPendingSpan`, `LineRange`, `LineRest`, `LineSpans`, `LineWidth`, `LoadSession`, `Lyric`, `LyricAt`, `LyricChain`,
  `LyricEdit`, `LyricLoadPass`, `LyricPosition`, `LyricRun`, `LyricWrite`, `LyricsSource`, `MarkDamage`,
  `MarkEnds`,
  `MetronomeAttachment`, `MetronomeMarks`, `ModificationRule`, `ModificationRules`,
  `ModificationSession`, `MonthStyle`, `MusicCredit`, `MusicSource`, `MutationReplayer`,
  `NestingCounter`, `NotatableValue`,
  `NoteElement`, `NoteValue`, `NoteheadAppearance`, `OffsetMark`, `OpName`, `PartialDate`, `PendingBeam`, `PendingEnding`,
  `PendingHairpin`, `PendingMarks`, `PendingSpan`, `PendingTie`, `PendingTrill`, `PendingTuplet`, `PersonYears`, `PitchClass`, `PixelDistance`, `PlainGlyphAppearance`,
  `ProjectedEdit`, `ProjectedElements`, `ProjectedLine`, `ProjectedSong`, `ProvisionalInsertion`, `ProvisionalPitchShift`,
  `QuarterNotesPerMinute`, `RecordedChange`, `RedundantKeyRule`, `RefusedSongException`, `RepeatSections`,
  `ReportedChange`, `RestElement`, `SamePitchRule`, `Script`, `Size`, `Slide`, `Song`, `SongLoad`, `SongMetadata`,
  `SongNumber`, `SongStartRule`, `SongSubtitle`, `SongTitle`, `Span`, `SpanLoadPass`, `SpanOutcome`, `Spanning`,
  `SpeedOutOfRangeException`, `SplitWords`, `Ss`, `StaffElement`, `StaffElementRun`, `StartingMark`, `Stem`, `StoredLayout`, `StrandedKeyChangeException`, `StructuralElement`,
  `Syllabic`, `SyllabicSequence`, `SyllableEnd`, `SyllableText`, `Tempo`,
  `TempoChangeAttachment`, `TempoMap`, `TempoMarking`, `TerminalLoadPass`, `TerminalMaintainer`, `TerminalType`, `Tie`, `TieLoadPass`, `TieReach`,
  `TieRule`, `Trill`, `Tuplet`, `TupletGrade`, `TupletLoadPass`, `TupletNormalTime`,
  `TupletValidator`, `UserOffset`, `ViewPx`

## Carry-forward findings

Facts a completed or in-flight pass established that a later pass owns. Nothing
speculative belongs here, and nothing that the *current* pass could fix belongs
here either — a finding inside a pass's own reach is fixed in that pass, while
the reason for it is still in hand.

- **→ Any pass that changes `dom/Beam`.** `Beam.Member.stub()` (`dom/Beam.java:440`) answers
  `Stub.NONE` when no run of the member is single (`hasStub`, `:456`). A member that is alone in a run
  always has a stub, but the type does not say so, so `NoteSpanBuilder.hookValue`
  (`io/musicxml/NoteSpanBuilder.java:108`) needs a `NONE` arm, which throws
  `IllegalStateException("a member alone in a run always has a stub")` (`:112`); `beamValues`
  (`:102`) reaches it only when `run.isSingle()`. `ui/renderer/BeamGroupRenderer.java:205` also
  switches on `stub()`, so `NONE` has a real reader there. A type that hands the writer a member known
  to be alone in its run (for example from `MemberRun.isSingle`, `dom/Beam.java:525`) would remove the
  writer's arm.
- **→ Pass 18.** What is drawn for a grace note today is an ordinary
  `noteheadBlack` at a reduced font size, not `noteheadBlackSmall` — so
  Bravura's `noteheadBlackSmall` stem anchors do not belong to the glyph the
  notehead actually uses. The open question is whether grace notes should be
  drawn with `noteheadBlackSmall` at all, which is a change to the notehead,
  its flag and its accidentals together, not a one-line fix. The grace stem
  anchor is derived by scaling in two places, `NoteGeometry.GRACE_STEM_UP_SE`
  and `ElementType.computeGraceNoteBoundsSs`, with nothing making them agree.
  `StemmedNotehead.BLACK_SMALL` and `SMuFLGlyph.NOTEHEAD_BLACK_SMALL` are
  deleted, so re-adding them is part of that future change rather than a
  prerequisite for it.
- **→ Pass 28.** `util/StringUtilsTest` was changed by pass 12b and is untriaged.
- **→ Pass 23.** `ui/dialog/ResolutionDialog.form` is orphaned: no
  `ResolutionDialog` exists in Java anywhere in `src`, and the 9KB GUI-designer
  file was last touched by `6c849acd`, the pre-2.0 legacy import. Dead through
  the entire rewrite.
- **→ Pass 28.** `Prefs.resetAll()` has no production caller and is the only
  producer of `PrefsKey.ALL`; delete both, and the `key == PrefsKey.ALL`
  branches in `BaseDialog.GeometryResetSubscriber.prefsDidChange` and
  `ScoreViewController.prefsDidChange` that exist only to catch it.
  `removeObsoleteKeysForTest`/`removeSystemDefaultKeysFromStoreForTest`/
  `writeTypedForTest`/`migrateForTest` and the unflagged `getRawStored`/
  `putRawStored` are visibility relaxations over a load pipeline welded to
  `Prefs`'s constructor — extract a `PrefsStore`, constructed from a path, that
  the pipeline runs against, so a test can build one directly.
- **→ Pass 28.** `RecentDocumentsManager.resetForTest`/`reloadForTest` are
  deleted — both had zero callers once the test vault was retired. What remains
  is the shaping: `loadFromPrefs`'s logic (stored strings in, existing paths
  out) wants to be a static `readRecents` function, not a constructor step. The
  extraction is still there, now with its test justification removed from the
  Javadoc rather than acted on.
- **→ Pass 25.** `MainFrame.clearStartupErrorsForTest` and
  `PreviewElementManager.resetOverlaysForTest` are deleted, along with seven
  more dead members on `PreviewElementManager` and two on
  `PreviewOverlayRegistry`. The state they reached is untouched and still
  process-global: extract a `StartupErrorQueue` that `MainFrame` owns an
  instance of; move overlay ownership onto `OverlayHost`/`ScoreView` so a
  discarded view takes its overlays with it.
- **→ Pass 25.** `PreviewElementManager` subscribes in its constructor, and
  `SongScribe.buildMainWindow` (`SongScribe.java:210`) constructs the one
  instance and drops it, since the bus holds it strongly. A headless conversion
  never calls `buildMainWindow`, so it subscribes no preview handler. The
  instance exists only to be subscribed: all of its state — `hover`,
  `currentMouseLine`, `currentMouseXSs` — is `private static`, and 29 static
  methods, called from 12 files, read and write it. That is the state of a
  singleton with no singleton to own it. Make it instance state of one owned
  instance, per `guides/conventions/singletons.md`, or move it to the owner the
  overlay finding above names, so a discarded view takes its hover state with it.
- **→ Pass 18.** `NoteGeometry.getLedgerLineBaseExtentSs` and `getLedgerLineExtentSs`
  (L639, L649) have no caller in either tree; only a Javadoc `{@link}` at L811
  names them. Dead.
- **→ Pass 18.** `layout/stacking/StackingUtils` is a `final` class of 13
  constants and 6 static methods over stacking geometry — the `*Utils` shape
  `design.md` names wherever it's found.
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
  `MidiController::closeMidi` (`ui/playback/MidiController.java:212`), runs on the hook thread.
  Row 30 states whether that is the intended behavior of a fatal error.
- **→ Pass 18.** `ElementColumn.setXSs` is package-private, and three `layout`
  methods write a column's X through it: `LayoutEngine.placeColumnsHorizontally`
  writes the solved X, then `LayoutEngine.positionTerminalFlushRight` and
  `LayoutEngine.applyHorizontalNudges` move it after the solve. Four test
  fixtures write it too (`EndingBracketGeometryTest`, `LyricLayoutBuilderTest`,
  `HairpinEndpointsTest`, `HorizontalSpacingCalculatorTest`). The open question is whether the flush-right snap and
  the nudges belong inside the solve, so a column's X is written once by one
  owner, or whether X stays mutable across passes with that order stated as a
  contract.
- **→ Pass 18.** `layout/stacking/StackingContext` carries `botContentExtentSs`, a
  running maximum that only `NoteAttachedStacker` writes (`seedNoteBounds`,
  `seedTieArcIntoExtents`, `updateBelowStaffContentExtent`) and only
  `VerticalStackingCalculator.calculate` reads, once, after the note-attached and structural
  stackers and before `SystemStacker`.
  The note-attached stacker owns the value, so it reports it itself and
  `StackingContext` holds only the read-only inputs: columns, line and builder.
- **→ Pass 24.** `Actions` holds about 70 `public static` non-final fields that
  `Actions.initialize(MainFrame)` fills, under four suppressions: `NullAway.Init`,
  `StaticVariableMayNotBeInitialized`, `StaticNonFinalField` and
  `StaticVariableUsedBeforeInitialization`. A field read before `initialize()`
  is null while its type says it cannot be. That is the *constructible before
  usable* lifecycle defect in `design.md`.
- **→ Pass 18.** `HorizontalSpacingCalculatorTest` and `LayoutEngineTest` were added by pass 9
  and are untriaged: their subject is the line layout.
- **→ Pass 18.** `layout/TextBlockAttributionTest` was rewritten by pass 12b and is untriaged: its
  subject is the layout of the attribution block.
- **→ Pass 18.** These tests were changed by pass 12c and are untriaged: `AnnotationPlacementTest`
  (an annotation on a bar), `InsertionSpacingCalculatorTest` (a rest in the place of the second
  note of a glissando) and `VoltaAlignmentFixtureTest` (it compares only the `<part>` element of
  the document with the fixture).
- **→ Pass 18.** `layout/AccidentalFitGateTest` and `layout/KeyEditFitCalculatorTest` were changed by
  pass 12d and are untriaged: their subject is whether an edit fits on a line.
- **→ Pass 18.** `layout/MovedMarkHeightTest` was changed by pass 12e and is untriaged: its subject is
  the height of a line whose marks stand away from their natural place.
- **→ Pass 21.** `ui/clipboard/FragmentTest` (the glissando of a copied note, and the bar in front of
  a key change that restates the key) and `ui/clipboard/PasteSpanReconciliationTest` (one test of
  an accepted span in place of two) were changed by pass 12c and are untriaged. Pass 12d also
  changed `FragmentTest`, for the leading barline that a reduced fragment drops.
- **→ Pass 23.** `ui/dialog/KeyChangeDialogControllerTest` was changed by pass 12d, and
  `ui/dialog/SongSettingsControllerTest` by pass 12e. Pass 15b changed both again. Both are
  untriaged.
- **→ Pass 25.** `ui/component/ReportPanelStatusTest` was changed by pass 15b and is untriaged.
- **→ Pass 25.** `EditWasReplayedNotification(Song, MutationBatch)` is one type for undo and for
  redo, and `ReportPanel.editWasReplayed` (`ui/component/ReportPanel.java:193`) is its only handler.
  It reads neither the song nor the batch: it clears the change report. A direction (undo or redo)
  on the message is state with no reader, so pass 15b refused it. Add one only together with a
  handler that branches on it. The poster is `EditSession.deliver` (`dom/EditSession.java:209`); both
  replays reach it through `DeliveredEdit.undo` and `DeliveredEdit.redo` (`dom/DeliveredEdit.java:63`,
  `:76`).
- **→ Pass 25.** `SongDocument` (`SongDocument.java:69`) builds the song's one `UndoHistory`.
  `MainFrame.java:878` and `RevertToSavedAction.java:62` (row 24) are the only handlers of
  `ModifiedStateDidChangeNotification`.
- **→ Pass 22, 23, 24, 25, 26.** The name of an undo step is an `OpName` (`dom/OpName.java`), made
  only from a `Strings` key. A key is turned into an `OpName` where the edit is named.
  `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves one of these
  keeps the type. The producers outside `undo` and `dom`:
  - row 24, actions: `UIAction.setUndoOpName(@Nullable OpName)` (`ui/action/UIAction.java:425`) and
    its 13 callers (`TrillAction.java:59`, `ElementTypeAction.java:239`, `PasteAction.java:48`,
    `FirstSecondEndingAction.java:42`, `InsertLineAction.java:62`, `ToggleNotationAction.java:160`,
    `AccidentalAction.java:160`, `ArticulationAction.java:85`, `StemDirectionAction.java:75`,
    `CutAction.java:50`, `DynamicMarkingAction.java:104`, `FermataAction.java:49`,
    `DotAction.java:92`); the `getUndoOpName` overrides `TupletAction.java:122` and
    `ElementTypeAction.java:288`; `TupletAction.baseAddKey()` (`:127`) holds a key until then.
  - row 23, dialog controllers: `AnnotationController.java:49`, `BeatChangeController.java:44`,
    `TempoChangeController.java:48`, `SongTempoController.java:58`,
    `SongSettingsController.java:101`, `KeyChangeDialogController.java:141-153`, the abstract
    `AttachmentDialogController.opName(AttachmentOp)` (`:74`), and
    `DocumentDialogController.edit(OpName, …)` (`:69`).
  - row 25: `ScoreViewController.java:558`, `:590`, `:629`; `LyricEditor.java:817`;
    `PreviewElementInserter.java:190`.
  - rows 22 and 26: `ui/MusicEditOperations.java:285` (`Applicable.nameKey()` holds a key until
    then), `ui/SlideOperations.java:115`, `ui/edit/PasteModeManager.java:92`.
- **→ Pass 25.** `ScoreView.setActiveScript` (`ui/component/ScoreView.java:706`) has no caller, so
  nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans a control that
  changes the script shown. `SongDocument` holds the active script.
- **→ Pass 25.** `e2e/RepeatJoinClickTest` was added by pass 12c and is untriaged: its subject is the
  click of `PreviewElementInserter`.
- **→ Pass 25.** `e2e/AttributionBlockTest` was changed by pass 12b and is untriaged: its subject is
  the double-click on the attribution block, which opens Song Settings.
- **→ Pass 25.** `e2e/LeadingBarlineReportTest` was added by pass 31 (moved out of
  `MessagesPanelMarksTest`) and is untriaged: its subject is the change report in the Messages panel.
- **→ Pass 25.** `ui/component/ReportPanel` reads `report/ReportRow` and is not reviewed;
  `ReportStatus` is reviewed (pass 32), so row 25 takes `ReportPanel` alone. Pass 32 settled the rows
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
  made this change, and it has no test.
- **→ Pass 24.** `e2e/CheckMarkAfterUndoTest` was added by pass 31 and is untriaged: its subject is
  the check mark of `TrillAction` and `TupletAction` after Undo and Redo.
- **→ Pass 25.** These e2e tests were promoted from manual checks and are untriaged against the
  design regime: `MessagesPanelDriver` (the driver), `MessagesPanelMarksTest`,
  `MessagesPanelSelectionTest`, `MessagesPanelToggleTest` and `AttachmentNotHeldReportTest` test the
  Messages panel; `LyricEditorDriver` (the driver), `LyricEditorAtRepeatTest`, `LyricEditorCommitTest`
  and `LyricEditorLineFitTest` test the lyric editor. Pass 9 triaged only
  `LyricEditorAcrossLineBreakTest`. Pass 32 changed and added the parts of `MessagesPanelDriver`,
  `MessagesPanelMarksTest` and `AttachmentNotHeldReportTest` that check a row's drawn text and place,
  with the fixture `SongFixture.RETIRED_ACCIDENTAL`; the rest of each is untriaged.
- **→ Pass 23.** These e2e tests were promoted from manual dialog checks and are untriaged:
  `AttachmentDialogDriver` (the driver), `AttachmentDialogCommitTest`,
  `AnnotationDialogKeepsOffsetTest`, `CancelKeepsTupletsTest`, `KeyChangeDriver`
  (the driver), `KeyChangeDialogTest`, `KeyMoveStrandsKeyChangeTest`, `PreferencesDialogTest`
  and `SongSettingsDialogTest`.
- **→ Pass 22.** `e2e/GraceEntryTest` was promoted from a manual grace-mode check and is
  untriaged. Pass 13 added the grace pitch cases; they are untriaged too.
- **→ Pass 23.** `TempoSectionTest` tests the wiring of a widget in a unit test: when the checkbox
  is enabled, and when the (none) row can be chosen. `guides/conventions/dialogs.md` puts tests on
  the controller, and wiring belongs in an e2e test.
- **→ Pass 27.** `dom` imports `midi` for `MidiSequenceBuilder.PPQ` (`dom/NoteValue.java:28`). The
  tick resolution is a fact about note values: `NoteValue` states every length in terms of it. The
  correct structure: `dom` declares it and `midi` reads it.
- **→ Pass 27.** Two branches of `MidiSequenceBuilder` have no test. In `buildSequenceWithRepeats`,
  a closing repeat that also ends a second ending must not start a third pass
  (`isEndingClosingMarker`). In `addLineSkippingFirstEndings`, playback can start inside a first
  ending, so the skipped span starts at the start note and not at the bracket. `MidiRepeatTest` has
  one ending, whose second bracket ends on a note, and it always plays from the start of the song.
  `MidiPlaybackSpeedTest` plays from a given note, but in a song with no ending.
- **→ Pass 25.** `MenuWillOpenNotification` is posted by `BasePopupButton.popupMenuWillBecomeVisible`,
  and no handler takes it as its parameter type. Unless a catch-all handler reads it, it is dead.
- **→ Pass 20.** `Selection.Range.splicedFor` (`ui/selection/Selection.java:120`) is an exhaustive
  switch over `Mutation` with no `default` arm. A new mutation that moves element indices compiles
  there only after the selection pass decides how it splices.
- **→ Pass 24.** An action never writes the live element. `UIAction.ElementModifiable.writeFor`
  (`ui/action/UIAction.java:186`) answers an `ElementWrite<? super E>` for an element; `plan`
  applies it to a stand-in clone through `ElementWrite.applied`, and the plan's mutation lands it
  through `Line.write`. The six implementers (`DotAction`, `NoteOnlyAction`, `ArticulationAction`,
  `DynamicMarkingAction`, `AccidentalAction`, `FermataAction`) hold no `ElementField` set. An
  action the actions pass adds answers a write: the element setters are package-private in `dom`,
  so a direct write does not compile outside `dom`.
- **→ Pass 24.** `e2e/NoteActionUndoTest` was added by pass 13 and is untriaged: its subject is the
  undo of a note command of the toolbar.
- **→ Pass 25.** Two decisions of pass 13 bind the score components.
  - The live pitch drag is `dom/ProvisionalPitchShift`: `moveBy` writes staff positions only, so
    no accidental sign changes while the mouse moves, and `commit()` records one undo step across
    every line of the group. `commit()` records nothing and leaves no undo step when the last
    `moveBy` distance is zero, so a caller commits at every release and never tests for movement
    itself. It has no `abort()`, because nothing cancels a drag. It has two callers:
    `NoteDragHandler` holds one from the press to the release
    (`ui/component/score/NoteDragHandler.java:145`, `:255`), and `PitchShifter.shiftPitch`
    (`ui/component/score/PitchShifter.java:61`) makes, moves and commits one for an arrow key. A
    cancelable drag adds the abort to the type, never a second live-write path in the UI.
  - The previews write their detached copies through `ElementWrite.writeDetached`
    (`ui/component/score/PreviewElementInserter.java:254`,
    `ui/component/score/PreviewElementManager.java:731`, `ui/edit/EditModeManager.java:249`), and
    `ScoreViewController.invalidateMetadataViews` (`ui/component/ScoreViewController.java:433`) is
    an exhaustive switch over the `DocumentMutation` records, so the planned editor for the under,
    Bangla and translated lyrics (`TODOS.md`) classifies its record there, as will an editor of the
    footnotes or the row height adjustment, which no plan names yet. `LyricsChange`, `FootnotesChange`
    and `RowHeightAdjustmentChange` have no edit that makes them today. The only reader of the row
    height adjustment is `HeaderBuilder` (`io/musicxml/HeaderBuilder.java:208`), so it changes nothing
    on screen; *Settled promises* (*Spacing*) states that it stays so until a UI edits it.
- **→ Pass 25.** `e2e/PitchMoveSignsTest` and `e2e/PreviewHoverTest` were added by pass 13 and are
  untriaged: their subjects are the signs after a pitch drag or an arrow-key move, and the hover
  preview.
- **→ Pass 22.** `ui/edit/EditModeManager.java:249-250` writes the renewed preview element through
  `ElementWrite.writeDetached`. `ui/edit/GraceModeManager` holds the live grace note as a
  `dom/ProvisionalInsertion` (`ui/edit/GraceModeManager.java:84`), which commits or aborts it, and
  writes the glissando of a paired grace note through `Line.write` inside one modification bracket
  (`:566-576`). The edit-mode pass keeps the three routes: an element setter is package-private in
  `dom`, so no other one compiles.
- **→ Pass 18.** `hit/HitTargetLivenessTest` was changed by pass 13 and is untriaged: its cases
  write each decoration through `Line.write` on a song whose rules keep it, and check liveness
  across the undo of an edit in place of a snapshot copy.
- **→ Pass 28.** The message bus becomes an object, in the pass that closes the last row with a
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
  `prefs/Prefs` and `prefs/RecentDocumentsManager` (row 28), `ui/playback/PlaybackController`
  (row 26), `ui/dialog/BaseDialog`'s visible-dialog counter (row 23), `ui/action/Actions`
  (row 24) and `MainFrame`'s `InstanceHolder` (row 25). `dom/Song` builds its own `EditSession`
  (`dom/Song.java:104`, `:134`), so the instance reaches `EditSession` through `Song`. "A handler
  that throws is fatal" is one line of wiring and gets no test. Pass 30's entry on the fatal-error
  path is unaffected.
- **→ Pass 23, Pass 24, Pass 25, Pass 26, Pass 28.** Each of these rows owns a static sender on
  the message bus (see the **→ Pass 28** entry on the bus as an object): `BaseDialog`'s
  visible-dialog counter (23), `Actions` (24), `MainFrame`'s `InstanceHolder` (25),
  `PlaybackController` (26), `Prefs` and `RecentDocumentsManager` (28). Decide whether the class is
  an object; if so, hand it its collaborators through its constructor, the `MessageCenter` among
  them.
- **→ Pass 25.** `MainFrame.performStartupAction` (`ui/component/MainFrame.java:415`) is `static`,
  and its one caller is the static `MainFrame.main` (`:288`). It reaches the frame through
  `getInstance()` at `:424`, `:431` and `:434`, two of them to call `showOpenDialog()` and
  `openFile(File)`. Whether the startup action belongs to the frame object, and with it this
  `getInstance()` route, is the question of `MainFrame`'s `InstanceHolder` (`:448`) in the entry
  above.
- **→ Pass 24.** `ui/action/PreferenceToggleActionTest` and `e2e/PlaybackPreferenceToggleTest` were
  added by pass 14c and are untriaged: their subject is an action bound to a preference.
- **→ Pass 20.** `ui/selection/SelectionCoordinatorTest` and `e2e/SelectAllElementsTest` were added
  by pass 14c, and `ui/selection/RangeQueriesTest` was changed by it. They are untriaged: their
  subject is the selection.
- **→ Pass 25.** `e2e/ScoreModeKeysTest`, `e2e/SpanEditTest` and `e2e/TieToggleTest` were added by
  pass 14c and are untriaged: their subjects are the mode keys of the score, and the span and tie
  edits that the score's actions request.
- **→ Pass 25.** `PreviewElementManager.songDidChange` (`ui/component/score/PreviewElementManager.java:162-163`)
  runs at `HandlerPriority.BELOW_LOW` through `AFTER_LAYOUT_INVALIDATION_PRIORITY` (`:88`), and
  its Javadoc (`:84-87`) needs only "after `ScoreViewController`'s handler", which runs at
  `ABOVE_HIGH` (`ui/component/ScoreViewController.java:124`, `:306`, `:311`). Pass 14a checked
  `reanchorPreviewElement` and `EditModeManager.songDidChange`: nothing the reanchor reads is
  written by a `LOW` handler there. These `SongDidChangeNotification` handlers were not traced:
  `ui/component/TupletPopupButton.java:78` (`LOW`), `ui/action/TrillAction.java:91` (`LOW`),
  `ui/action/TupletAction.java:105` (`LOW`), `ui/selection/SelectionCoordinator.java:625` (`HIGH`)
  and `ui/selection/ActionReflector.java:229` (`LOW`, and `message/HandlerPriority.java:13-14`
  names it as relying on `LOW`). At one level their order is undefined. `BELOW_LOW` has no other
  production use, so a move to `LOW` deletes the level.
- **→ Pass 20.** `SelectionCoordinator.dispose` has no production caller, only a test and a Javadoc link.
  Its owner `ScoreView` is a process listener (`ui/component/ScoreView.java:263`), so
  `SelectionCoordinator` and `ActionReflector` look like process-lifetime classes implementing
  `Disposable` (`lifecycle/Disposable.java:26-27` bars that). The owner decides whether each has an
  owner, and whether it stays reachable.
- **→ Pass 20.** `SelectionCoordinator.spliceElementRange` (`ui/selection/SelectionCoordinator.java:381`)
  folds the selected range over `notification.getBatch().mutations()` with
  `Selection.Range.splicedFor(Mutation)` by hand. A `Range.splicedFor(MutationBatch)` would own the
  fold, including the end-of-range backstop the method's Javadoc keeps. It belongs on `Range`,
  which pass 20 owns, and not on `MutationBatch`, which would then depend on `ui/selection`.
- **→ Pass 22.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. This row's caller: `ui/edit/EditModeManager.java:110`.
- **→ Pass 24.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. This row's callers: `ui/action/Actions.java:406`,
  `ui/action/NonDurationActionGroup.java:43`, `ui/action/DurationActionGroup.java:36`.
- **→ Pass 25.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. This row's callers: `ui/component/score/PreviewElementManager.java:94`,
  `ui/component/score/LintCalloutController.java:75`, `ui/component/ScoreViewController.java:153`,
  `ui/component/StatusBar.java:92`, `ui/component/ModeCycleButton.java:61`,
  `ui/component/MainFrame.java:236`, `ui/component/ReportPanel.java:179`,
  `ui/component/TupletPopupButton.java:48`, `ui/component/ScoreView.java:263`.
- **→ Pass 26.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. This row's callers: `ui/menu/MenuController.java:82`,
  `ui/platform/mac/MacNativeMenuController.java:56`.
- **→ Pass 25.** `ScoreViewController.songDidChange` collects the lines a change reaches in its
  own loop over `batch.mutations()` (`ui/component/ScoreViewController.java:386`), and
  `invalidateLyricTextViews` filters the batch in its own loop (`:460`). Pass 14b refused a
  method on `MutationBatch` that folds a caller's function over the mutations: its whole
  contract would come from the function, so the batch would own no invariant in it. The
  per-mutation reaches have their owners, `dom/TieReach.reach` and `KeyInheritance.keyMoveReach`.
  `MutationBatch` takes a query only when it can be stated without a caller, as `linesTouched`,
  `deletes` and `hasMutationOf` are.
- **→ Pass 25.** `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` hold no
  song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the
  song because no handler of the three read it; the song is on `SongDidChangeNotification`,
  which is posted with the mutations of that song. A handler of a load reaches the new song
  through the view. A pass gives either notification a song only together with a handler that
  reads it.
- **→ Pass 16d2.** The map of row 16d split the reader into the header (`16d1`, `HeaderMapper` alone) and the body (`16d2`). It settled that
  each item both halves share belongs to `16d2`: `ProxyMusicAccess` (the header calls `require` at eleven
  places and `firstJaxbValue` at two in `HeaderMapper.mapCredit`; it no longer calls `jaxbValues`; `SongMapper` calls `supports`, `:42`); `SongMapper`,
  whose one rule — the stored layout before the song, `applyTo` before the measures (`:37-42`) — names
  members of both halves; the `MusicXmlUnits` wrappers (below); and the two mixed tests,
  `MusicXmlDamagedNumberReadTest` (page width, line rest, row height, a note offset, and the font rows) and
  `UnstorableCharacterRoundTripTest` (title and Bengali lyrics, an annotation and two tempos). The map
  also settled that the span pairing of `MeasureMapper` (`resolve*` and the `Open*` records,
  `MeasureMapper.java:195`, which read its `pending*` and `changes` fields) is part of `16d2`, not a
  system of its own. Step 2 of `16d2` decides whether the pairing becomes its own type.
- **→ Pass 16d2.** `ReadAnnotation.fromText` returns null for a corrupt annotation, and its contract
  states this only in `@return`. Step 3 of `16d2` decides whether a type carries the corrupt case.
- **→ Pass 16d2.** `MusicXmlDroppedMarkReadTest` (added by pass 6), `MusicXmlAnnotationTest` (pass 12c,
  with an annotation on a bar, and pass 33, whose offset cases state both distances) and
  `MusicXmlOffsetRoundTripTest` (rewritten by pass 33) are untriaged. Their subject is what the reader
  takes from a file.
- **→ Pass 16d2.** `Line.addTie` (`dom/Line.java`) returns without a change when its anchor is
  already tied. In production, only `TieLoadPass.run` can reach that return, and only when the
  MusicXML reader gives two `PendingTie`s on one anchor. Row 16d2 decides whether the reader can
  give that. If it cannot, the return is dead, and the contract of `addTie` can require an untied
  anchor. If it can, the second tie is a duplicate in the file, and the reader states what it
  does with one.
- **→ Pass 16d2.** The reader reads `relative-y` as positive upward, as MusicXML defines it, for every
  file version and with no `SupportedFeature`. Versions before pass 33 wrote it positive downward,
  but the user confirmed that their files hold no moved mark. `relative-x` of a `<note>` stays behind
  `SupportedFeature.NOTE_RELATIVE_X`, because files of version 2.0.0 hold the layout position of the
  note there.
- **→ Pass 16d2.** Detached elements are written through `ElementWrite.writeDetached`, which checks
  and writes in place. The readers do: `io/musicxml/NoteMapper.java:185-192`,
  `io/musicxml/MeasureMapper.java:446`, `:596`, `io/StaffElementIO.java:487-620`,
  `io/DocumentValidation.java:65`. The MusicXML pass keeps a reader's element construction on that
  route. It never calls a setter, because none is public. A load that writes an element already on
  a line goes through `Line.write` under `LoadSession`, which records nothing
  (`io/musicxml/MeasureMapper.java:1047`, `io/FormatMigrator.java:63-65`,
  `io/LegacyLyricsImporter.java:339`, `io/DocumentValidation.java:67`).
- **→ Pass 16d2.** `DocumentValidation.attachUnique` (both overloads, `io/DocumentValidation.java:52`, `:75`)
  writes the model: it puts an attachment on an element, on the line (`line.write`, `:67`) or detached
  (`ElementWrite.writeDetached`, `:65`). Every other member of `DocumentValidation` refuses or parses a
  value. It leaves for a type of the reader, beside `ReadAnnotation`, and row 16d2 decides it together with
  how a reader writes an element, detached or on a line. Callers: `musicxml/MeasureMapper.java:829`,
  `:841`, `ReadAnnotation.java:63`, `OriginalBodyReader.java:168`, `StaffElementIO.java:398-568`.
  `DocumentValidationTest` does not test its two paths — the refusal of a second attachment of one kind,
  and the write to a detached element — so 16d2 tests them where they land.
- **→ Pass 16d2.** `MusicXmlUnits.parseIntOrThrow` and `parseDoubleOrThrow` are not unit conversions: each
  trims the text and calls the `DocumentValidation` member of the same name. `parseIntOrThrow` has one
  caller, `musicxml/MeasureMapper.java:875`. `parseDoubleOrThrow` has three, all in the header:
  `HeaderMapper.applyLineRest`, the `ROW_HEIGHT_ADJUSTMENT` case of `HeaderMapper.applyMiscField`, and
  `HeaderMapper.fontSize`.
  `NoteMapper.java:203` trims the note type token in the same way
  (`ProxyMusicAccess.requireNoteTypeToken(pmNote).trim()`). Row 16d2 decides whether a SongScribe-written
  file ever needs the `trim()`, then deletes the wrappers or makes them a reader member. The header's
  three calls of `parseDoubleOrThrow` change with them.
- **→ Pass 16d2.** The tables hand the reader the graph's own enums: `AccidentalMapping`,
  `BarlineStyleMapping`, `SyllabicMapping`, `WedgeTypeMapping`, `PitchSpelling` and (as `String`, because
  `NoteType.getValue()` is a `String`) `NoteTypeMapping` and `BeatUnitMapping`. Each `fromMusicXml`
  refuses a value the writer never writes with `DamagedDocumentException`, naming the element; do not add
  a lookup that skips one. `ProxyMusicAccess.pitch`, `barStyle`, `endingMarker` and `wedgeType` throw for an
  absent value that the writer always writes; the accidental and the repeat stay optional.
  `SupportedFeature.declaredIn` takes `ProxyMusicAccess.supports(score)` (`SongMapper.java:42`), so the
  vocabulary never calls `ProxyMusicAccess`. `RelativeTenths` carries a document offset as one value.
- **→ Pass 16d2.** `MusicXmlParser.parse` (`io/musicxml/MusicXmlParser.java:127`) has a full contract
  of its refusals: `DamagedDocumentException` for a damaged document, and
  `ForeignSoftwareException`, `UnsupportedVersionException` and `NewerMajorVersionException`
  (all `SAXException`s) for who wrote it, judged before the body is read. `MusicXmlReader.read(File)`
  (`MusicXmlReader.java:48`) declares `IOException`, `SAXException` and `RefusedSongException` and has no
  Javadoc contract of its refusals, so its
  callers (`SongFileLoader`, which tells the four apart) cannot learn the refusals from it. Row 16d2
  writes the contract of `read` so that it carries them. `MusicXmlParserTest` already covers each
  refusal at the parser.
- **→ Pass 16d2.** Pass 16d1 made the header refuse a file that lacks a value that every SongScribe
  since `SoftwareProvenance.MIN_VERSION` writes, through `ProxyMusicAccess.require`, and the body follows the same rule
  (`guides/subsystems/musicxml.md`). The header reads `<page-width>` with `MusicXmlUnits.statedSs`
  (`HeaderMapper.java:148`), which answers null for an absent value and is wrapped in `require`;
  `offsetSs` (`MusicXmlUnits.java:119`) reads that null as 0, because the writer omits an offset at its
  default. `HeaderMapper.read(ScorePartwise)`, `SongMapper.map` and `MusicXmlReader.read(File)` take no
  line width: the stored layout of a MusicXML file is always the file's. 16d2 does not add one back.
- **→ Pass 16e.** `SongFileLoader.load(File, LineWidth)` takes the width for a `.mssw` song alone,
  because a `.mssw` document states none; the MusicXML route, `loadMusicXml(File)`, takes no width.
  `LineWidth` (`dom/LineWidth.java`, reviewed by pass 16d1) is the type of the width everywhere
  (`SongDocument`, `ScoreView`, `PageModel.getDefaultLineWidth`, `Song(LineWidth)`) and refuses a width
  that is not finite or not positive. Row 16e decides whether `load` keeps the width of a legacy file as
  a parameter, or the legacy loader asks the page model for it.
- **→ Pass 28.** `DocumentFonts` (`font/DocumentFonts.java`) was changed by the `/check` of pass 16d1. For
  each `FontKey` it holds the `DocumentFont` that the document states (a name and a `FontSize`) and the
  installed `Font` that draws it, resolved once when it is built: `get` answers the stated font, which a
  save writes, and `getFont` the drawing font, a substitute where the name is not installed. Equality is
  of the stated fonts. `stating(Map<FontKey, DocumentFont>)` builds it from what a file states and takes
  `defaultFont(FontKey)` for a role the map lacks. `HeaderBuilder` writes the name and the size from
  `get`, and bold and italic from `getFont`. `withFont(FontKey, DocumentFont)` has six callers, two in
  each song settings tab. `DocumentFont` and `FontSize` are reviewed; the row reviews the rest of
  `DocumentFonts` against that split.
- **→ Pass 23.** The `/check` of pass 16d1 (commit d88aa4fb1) changed `ui/dialog/FontSettingRow`, the
  three song settings tabs (`SongSettingsTitleTab`, `SongSettingsFontTab`, `SongSettingsAttributionTab`)
  and `ui/dialog/fontchooser/panes/SizePane`. Each tab holds a `DocumentFont` for each role.
  `FontSettingRow` writes the chooser's font only when it differs from the font the chooser opened with,
  so a name that is not installed survives OK and a cancelled chooser. `SizePane` takes its bounds from
  `FontSize.MIN` and `FontSize.MAX`. `ui/dialog/SongSettingsControllerTest` was changed again and is
  untriaged.
- **→ Pass 16e.** One refusal type serves both formats for a damaged document:
  `io/DamagedDocumentException`. Who wrote a `.musicxml` file has three refusals,
  `ForeignSoftwareException`, `UnsupportedVersionException` and `NewerMajorVersionException`, with no
  common supertype but `SAXException`, because `SongFileLoader.loadMusicXml` takes each by name to build
  a different result (`SongFileLoader.java:147-152`). Pass 16b2 settled that a `.musicxml` document is
  judged by who wrote it before its body is read, so `SongFileLoader.load` returns `WrongSoftware`,
  `UnsupportedVersion` or `NewerVersion` whatever the file holds after its header (stated in its
  `@return`). `SongLoadResult.NewerVersion` carries a `SAXException`, the supertype of both formats'
  causes (`SongIO.NewerVersionException` for `.mssw` at `:138`, `NewerMajorVersionException` for
  `.musicxml` at `:151`); keep one `NewerVersion` result for both formats. The loader runs each format
  through one private `read` (`:108`) that is told which result means "damaged": `ParseError` for
  `.mssw`, `InvalidFileFormat` for MusicXML (`:89`, `:93`); `InvalidFileFormat` carries the exception.
  Row 16e decides nothing about which alert a refusal shows: the user settled it (see *Files that
  cannot open* in *Settled promises*).
- **→ Pass 16e.** `io/SongFileLoader`, `io/SongLoadResult` and `io/SongFileWriter` are not legacy code:
  they open and save a file of either format, and are the one entry that the UI calls for each
  direction (`MainFrame.java:1026`, `ScoreView.java:317`). Row 17 skips `io`, so row 16e reviews them.
  A load failure reaches the UI as a sealed `SongLoadResult`, while a save failure reaches it as a bare
  `IOException` (`io/SongFileWriter.java:54`). Step 2 of row 16e decides whether that difference is
  right. The class promise of `SongFileLoader`, that opening a file never writes to it
  (`io/SongFileLoader.java:38-39`), is a rule about the pair.
- **→ Pass 16e.** The save path owns what a failed conversion means. `MusicXmlSerializer.marshal`
  converts only `JAXBException` and `XMLStreamException` to `IllegalStateException`;
  `SongFileWriter.musicXml` (`:75-86`) catches `RuntimeException | LinkageError` and throws
  `IOException("The song cannot be written as MusicXML")`, because JAXB surfaces a graph it cannot
  serialize as a `ClassCastException`, and a failed one-time set-up of the MusicXML classes arrives
  as a `LinkageError`; that failure shows the ordinary save-failure message on every save, reachable
  only in a damaged installation. `SongFileWriter.replace` (`:88-123`) attaches a failed deletion of
  the temporary file to the first failure with `addSuppressed`, and throws it alone only after a
  successful move (`:122`). 16b1 wrote no test for either path; 16e decides.

## Settled promises

How the app acts, as the user decided or accepted it. **No pass asks the user about one of these
again, under any name.** `reference/classification.md` of the `/design-pass` skill states the search
that each pass makes here. A pass adds each promise that the user decides, and replaces a line only
when the user changes the decision.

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

**Spacing**

- The space between two neighboring elements is at least one staff space. A file with a smaller value
  is refused as damaged.
- A file whose line width is not positive, or that holds a number that is not finite, is refused as
  damaged.
- A song keeps the row height adjustment that its file states, through open, undo and save. Nothing on
  screen uses it, and it gets an effect only when a UI edits it. Do not ask again before that UI exists.

**Marks SongScribe never writes**

- A file is refused when it holds a mark that SongScribe never writes: an unknown note type, beat
  unit, accidental glyph or barline style, a hairpin of type `continue`, or a volta ending numbered
  other than 1 or 2, or a word that is not on the MusicXML list for its element, or an absent value
  that SongScribe always writes (a note's type or pitch letter, the type of an ending or a hairpin, the
  style of a barline, the beat unit and speed of a tempo mark, the two notes of a beat change; in the
  header, `<defaults>`, `<page-layout>`, `<page-width>`, `<miscellaneous>`, `<word-font>`,
  `<lyric-font>`, a credit's `<credit-type>` or `<credit-words>`, and a font element's `font-family` or
  `font-size`). The app does not open it with the mark dropped.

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

**Attachments and playback**

- An annotation above the staff keeps only the first of its lines.
- A fermata plays its note for half again its written length.
- Each dynamic sounds at a fixed share of the master velocity of the song.
- After a repeat, each note plays at the speed written at its own place in the score.
- Playback ends where the written length of the last note or rest ends.

**Marks moved by hand**

- The user will move marks by hand again. Nothing in the app moves one today.
- A mark that stands on a note or spans several notes moves sideways, and up or down.
- A note, a rest, a key change inside a line and a breath mark move sideways only.
- The tempo at the start of the song cannot be moved.
- A mark that an old `.mssw` file holds moved up or down appears in its normal place.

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
redesign, and the `ui-dialog-interface` track that owned `ui/dialog`. Pass 23
begins on the package that track left behind.
