# Reviewed

What completed passes covered, and each type that a pass created, which counts as
reviewed. A type that is neither here nor in a row's *Where* column is not
reviewed.

- Whole packages: `binding`, `engraving`, `error`, `hit`, `layout/stacking`, `lifecycle`, `lint`, `message/mutation`, `midi`, `prefs`,
  `report`, `smufl`, `ui/binding`, `ui/clipboard`, `ui/edit`, `ui/menu`, `ui/platform/mac`, `ui/playback`
- `font`: `AttributionFonts`, `DocumentFont`, `DocumentFonts`, `FontDescription`, `FontKey`, `FontSize`,
  `InkBounds`, `InstalledFonts`, `LocalFonts`, `LyricBoxMetrics`, `MusescoreIconFont`, `ReferenceInk`, `SourceSans3Font`,
  `TextMeasurement`
- `ui/action`: `AboutOpenAction`, `AccidentalAction`, `ActionContext`, `ActionGroup`, `ActionPresentation`, `ActionReflector`, `Actions`,
  `AnnotationAction`, `ArticulationAction`, `AvailabilityRules`, `BarTypeAction`, `BeatChangeAction`, `BreathMarkAction`,
  `ClearRecentsAction`, `CopyAction`, `CutAction`, `CycleModeAction`, `DeleteAction`, `DeselectAction`,
  `DialogOpenAction`, `DotAction`, `DurationTypeAction`, `DynamicMarkingAction`, `EditLyricAction`,
  `ElementModifierAction`, `ElementTypeAction`, `FermataAction`, `FinalDoubleBarlineAction`, `FirstSecondEndingAction`,
  `FocusScoreAction`, `GraceNoteAction`, `HairpinAction`, `InsertLineAction`, `KeyChangeAction`, `LineRule`,
  `MarkDialogOpenAction`, `MinimizeWindowAction`, `MirroredUIAction`, `ModeAction`, `ModeActions`, `NewAction`, `NoteEntrySelection`,
  `NoteOnlyAction`, `OpenAction`, `OpenRecentAction`, `PasteAction`, `PreferenceToggleAction`, `PreferencesOpenAction`,
  `PrintAction`, `QuitAction`, `RangeEditAction`, `RedoAction`, `RestModeAction`, `RevertToSavedAction`, `SaveAction`,
  `SaveAsAction`, `ScoreFocusedAction`, `ScoreFocusedEditAction`, `SelectAllElementsAction`, `SelectableUIAction`,
  `SelectionActionApplier`, `SelectionMirroredUIAction`, `SelectionRequirement`, `SongSettingsOpenAction`,
  `StemDirectionAction`, `StickyUIAction`, `TempoChangeAction`, `ToggleMessagesAction`, `ToggleNotationAction`,
  `ToggleUIAction`, `TrillAction`, `TupletAction`, `UIAction`, `UndoAction`, `UndoRedoAction`, `ZoomAction`,
  `ZoomStopAction`, `ZoomWindowAction`
- `ui`: `AcceleratorText`, `Appearance`, `AppearanceManager`, `BundledImages`, `ComponentKeyBinding`, `DialogWindows`, `EditResult`, `FatalErrorAlert`, `FitRefusals`, `FlatLafKey`,
  `KeyCellRenderer`, `KeyDisplay`, `LocalizedMessage`, `Mode`, `MusicEditOperations`, `OptionDialogs`, `Output`, `PinchZoom`,
  `SvgIcons`, `SystemShadeDetector`, `ToolTip`, `UIUtils`, `UsableArea`, `ViewScale`, `ViewScale.ZoomPercent`, `VisibleDialogs`, `ZoomStop`, and
  `FlatLaf.properties`
- `lookandfeel` (subproject): `AppLookAndFeel`, `Shade`
- `codegen` (subproject): `CheckConstantUse`, `ConstantClass`, `FlatLafKeys`, `GenerateConstantClass`,
  `InvalidPropertiesException`, `KeyType`
- `ui/component`: `ActivationGate`, `AttachedPopup`, `BarlinePopupButton`, `BasePopupButton`, `BaseTextArea`, `BaseTextField`, `BeatUnitCellRenderer`, `ChevronMenuButton`, `Columns`,
  `ComponentNames`, `DigitsFilter`, `EditFilter`, `InsertionPointBanner`, `LinePlacement`, `ListCellLabel`, `ListCellLabel.CellColors`,
  `LyricEditor`, `MainFrame`, `MainToolbarPanel`, `MaxLinesFilter`, `MessagesSplit`, `ModeCycleButton`, `NonBlankGuard`, `NonBlankTextArea`, `NonBlankTextField`, `NumericRange`,
  `NumericRangeVerifier`, `NumericSpinner`, `NumericTextField`, `OpenRequests`, `ReportPanel`, `ReportStatus`, `Rows`,
  `ScoreInputHandler`, `ScoreKeyBindings`, `ScoreView`, `ScoreViewController`, `ScoreViewRefresh`,
  `SelectionHidingCaret`, `SongDocument`, `SplitWordPrompt`, `StaffAnnotationPopupButton`, `StartingMarkPrompt`, `Startup`, `Startup.Theme`, `StartupError`,
  `StartupErrorQueue`, `StatusBar`, `TextEditingFocusListener`, `ThemeAwareMatteBorder`, `TickSlider`, `Toolbar`,
  `ToolbarButton`, `ToolbarSurfacePanel`, `ToolbarToggleButton`, `TupletPopupButton`, `WidestTextLabel`, `ZoomAnchor`,
  `ZoomStatusBarPanel`
- `ui/dialog`: `AfterCommit`, `AnnotationController`, `AnnotationDialog`, `AnnotationDraft`, `AttachmentDialogController`,
  `BaseDialog`, `BeatChangeController`, `BeatChangeDialog`, `ConfList`, `DialogController`, `DialogGeometry`,
  `DialogGeometryStore`, `DialogOps`, `FileDialogStateStore`, `FontSettingRow`, `Gap`, `KeyChangeDialog`, `KeyChangeDialogController`, `LabeledField`, `MarkDialog`,
  `MetronomeDialogController`, `OtherValue`, `OtherValueComboBox`, `OtherValueController`, `OtherValueDialog`,
  `OtherValuePrompt`, `PlatformFileDialog`, `PreferencesDialog`, `SingleValueController`, `SongSettings`, `SongSettingsAttributionTab`, `SongSettingsController`,
  `SongSettingsDateInputRow`, `SongSettingsDialog`, `SongSettingsFontTab`, `SongSettingsInput`,
  `SongSettingsPreviewPadding`, `SongSettingsPreviewRow`, `SongSettingsPreviewSection`, `SongSettingsTitleTab`,
  `SongTempoController`, `StandardDialog`, `StandardTitledBorder`,
  `SubmitOutcome`, `TabbedContent`, `TempoChangeController`, `TempoDialog`, `TempoSection`, `TitledSection`,
  `ValidationFailure`
- `ui/component/score`: `AcceptedInsertion`, `BalancedWrap`, `EntryGesture`, `FootnotesComponent`,
  `GraceGlissandoPreviewOverlay`, `HeadedTextLines`,
  `InsertionMarkerOverlay`, `LineComponent`, `LineOverlayComponent`, `LinePointer`, `LineRenderer`, `LineSelectionHandler`,
  `LintCallout`, `LintCalloutController`, `LintMarkHit`, `LintToolTipPlacement`, `LyricBlocksComponent`, `LyricsKind`,
  `MainPanel`, `NoteDragHandler`, `PointerLookup`, `Press`, `PreviewCursorHider`, `PreviewEffect`, `PreviewElementInserter`,
  `PreviewElementManager`, `PreviewElementOverlay`, `PreviewFollower`, `RecordedInkOverlay`, `ScoreComponent`,
  `ScorePanel`, `SelectionDragTracker`, `StaffLinesLayout`, `StaffPanel`, `TextBlockComponent`, `TextBlockContent`,
  `TextBlockStack`, `TextLines`, `TitleComponent`, `TitleKind`, `TitlePreview`, `TitleText`
- `ui/selection`: `RangeQueries`, `Selection`, `SelectionCache`, `SelectionCoordinator`, `TupletMenuState`
- `ui/renderer`: `AnnotationRenderer`, `ArticulationRenderer`, `AttachmentRenderer`, `AttributionRenderer`, `BarRenderer`,
  `BeamGroupRenderer`, `ColorPriority`, `DecorationContentRenderer`, `DisplayList`,
  `DotRowRenderer`, `ElementFrame`, `EndingRenderer`, `GlyphAttachmentRenderer`, `HairpinRenderer`, `KeySignatureRenderer`,
  `LineHighlights`, `LineInvariants`, `LyricConnectorRenderer`, `LyricTextRenderer`, `MetronomeRenderer`, `MiddleLine`, `NoteRenderer`,
  `PlacedAttachment`, `RecordingGraphics2D`, `RestRenderer`, `RoundStrokes`, `ScaledGlyph`, `ScoreColors`,
  `SelectionProvider`, `SlideRenderer`, `SongTempoMarkRenderer`, `StaffElementRenderer`, `StaffHeaderRenderer`, `TieRenderer`,
  `TrillRenderer`, `TupletRenderer`
- `songscribe`: `SongScribe`, the generated `Strings` and `Version`, and `strings.properties`
- `util`: `AppDirectories`, `ClipScope`, `Copyable`, `Debounce`, `FileUtils`, `GraphicsState`, `LengthUnit`, `LogUtils`, `ModifierState`,
  `RenderingQuality`
- `ui/platform`: `MainDisplay`
- `dom`: `NoteOffsetLimits`, `NoteOffsetLimits.Cause`, `ChangePlace`, `ReportedPlace`
- `layout`: `AccidentalGeometry`, `AnnotationSquiggle`, `BeamScoring`, `Beaming`, `CautionaryKeySignature`,
  `CollisionRegion`, `ColumnDisplacement`, `ColumnGap`, `DecorationContent`, `DotGeometry`, `DotRow`, `DynamicGeometry`,
  `ElementColumn`, `ElementColumn.MeasuredElement`, `ElementColumnBuilder`, `Footprint`, `GlyphItem`, `HairpinEndpoints`,
  `HairpinEndpoints.RequiredRoom`, `HorizontalNudges`, `HorizontalPlacement`,
  `LineColumns`, `LineCrossingLimits`, `LineEndAnchor`, `LineKeys`, `LineStack`, `LyricBoxLayout`, `LyricConnectorLayout`,
  `LyricFontMetrics`, `LyricLayoutBuilder`, `LyricMeasurement`,
  `LyricPlace`, `LyricRowGeometry`, `LyricWidths`, `MarkRegions`, `MetronomeContent`, `NoteGeometry`,
  `OpeningNoteOffsetLimits`, `PageModel`, `SlideLayout`, `SpanEnd`, `StaffFit`, `StaffHeader`, `StaffSpacing`, `StemGeometry`,
  `TextBlock`, `TextItem`, `TieLayout`, `TypesetItem`, `VerticalBand`, `BeamEnds`, `BracketRange`,
  `EndingBracketGeometry`, `TrillGeometry`, `TupletGeometry`, `GapKind`, `HorizontalSpacingCalculator`,
  `LyricLift`, `OpticalSpacing`, `Spring`, `SpringSolveResult`, `SpringSpacer`, `SprungGap`, `Chord`, `LinearRun`,
  `ShapeProfile`, `StaffExtents`, `SupportPadding`, `DecorationLayout`, `DecorationLayouts`, `LayoutResult`,
  `LintMarkGeometry`, `EditFitGate`, `HitRegionBuilder`, `InsertionPlacement`, `KeyEditFitCalculator`, `KeyEditTarget`,
  `LayoutElementMemo`, `LayoutHitTester`, `LyricFitCalculator`, `MeasuredLine`, `PreviewPlacement`, `PreviewSlot`,
  `SweepRange`, `SweepRange.Band`, `LayoutEngine`, `BeamLayout`
- `shape`: `AccentShape`, `BezierBow`, `BezierBow.Baseline`, `BezierBow.SlurShape`, `HairpinShape`
- `message`: `HandlerPriority`, `Message`, `MessageCenter`, `MessageSubscription`
- `undo`: `OpNames`, `UndoHistory`
- `message/notification`: `ActiveScriptDidChangeNotification`, `ApplicationDidEnterBackgroundNotification`, `ClipboardDidChangeNotification`,
  `CommandAvailabilityDidChangeNotification`, `DialogVisibilityDidChangeNotification`, `DocumentDidLoadNotification`,
  `DocumentWasSavedNotification`, `EditWasRefusedNotification`, `EditWasReplayedNotification`,
  `EntryStateDidChangeNotification`, `GraceEntryDidChangeNotification`, `InsertionPointModeDidChangeNotification`,
  `LintCalloutWasDismissedNotification`, `LintInputsDidChangeNotification`, `LintMarkSelectionDidChangeNotification`,
  `LintMarkWasHoveredNotification`, `MidiAvailabilityDidChangeNotification`, `ModeDidChangeNotification`, `ModifiedStateDidChangeNotification`,
  `MouseInputDidBecomeAvailableNotification`, `MusicSelectionDidChangeNotification`, `PlaybackStateDidChangeNotification`,
  `PositionedPreviewDidChangeNotification`,
  `SongDidChangeNotification`, `SongWasEditedNotification`, `TextEditingDidChangeNotification`,
  `UndoStateDidChangeNotification`, `ZoomWillChangeNotification`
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
  `MusicXmlTags`, `MusicXmlUnits`, `MusicXmlVersion`, `MusicXmlWriter`, `NewerMajorVersionException`, `NoteBuilder`,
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
  `ConflictingHostSyllableException`, `Credit`, `CreditForm`, `CreditSource`, `CreditedName`, `Cursor`, `DeliveredEdit`, `DetachedRun`, `DiatonicPitch`, `Direction`, `Displacement`, `DocPx`, `DocumentScale`, `DocumentScale.SsFont`, `Dots`, `DottableElement`,
  `DottableGlyphAppearance`, `DynamicAttachment`, `EditableRun`, `EditListener`, `EditOutcome`, `EditSession`,
  `ElementAppearance`, `ElementBounds`,
  `ElementChange`, `ElementInLine`, `ElementLocation`, `ElementRangeInLine`, `ElementSubstitution`, `ElementType`, `ElementWrite`, `Ending`, `EndingSectionRule`,
  `FermataAttachment`, `FileDate`, `Fragment`, `FragmentPaste`, `FragmentPaste.Outcome`, `GlissandoLoadPass`, `GlyphAppearance`, `GlyphAttachment`, `GracePairLyrics`,
  `Hairpin`, `IndexedList`, `IntrinsicHeight`, `Key`, `Key.AccidentalRun`, `KeyChangeElement`, `KeyChangeSite`,
  `KeyChangeStranding`, `KeyEdit`, `KeyInheritance`, `KeySignatureAppearance`, `KeyedMarks`,
  `Line`, `LineBudget`, `LineContent`, `LineDraft`, `LineJudgedPendingSpan`, `LineRange`, `LineRest`, `LineSpans`, `LineWidth`, `LoadSession`, `Lyric`, `LyricAt`, `LyricChain`,
  `LyricEdit`, `LyricLoadPass`, `LyricPosition`, `LyricRun`, `LyricWrite`, `LyricsSource`, `MarkDamage`,
  `MarkEnds`,
  `MetronomeAttachment`, `MetronomeMarks`, `ModificationRule`, `ModificationRules`,
  `ModificationSession`, `MonthStyle`, `MusicCredit`, `MusicSource`, `MutationReplayer`,
  `NestingCounter`, `NotatableValue`,
  `NoteElement`, `NoteValue`, `NoteheadAppearance`, `OffsetMark`, `OpName`, `PartialDate`, `PasteSpanReconciliation`, `PendingBeam`, `PendingEnding`,
  `PendingHairpin`, `PendingMarks`, `PendingSpan`, `PendingTie`, `PendingTrill`, `PendingTuplet`, `PersonYears`, `PitchClass`, `PixelDistance`, `PlainGlyphAppearance`,
  `PlayOrder`, `ProjectedEdit`, `ProjectedElements`, `ProjectedLine`, `ProjectedSong`, `ProvisionalInsertion`, `ProvisionalPitchShift`, `ProvisionalStamps`,
  `QuarterNotesPerMinute`, `RecordedChange`, `RedundantKeyRule`, `RefusedSongException`, `RepeatSections`,
  `ReportedChange`, `RestElement`, `SamePitchGracePairException`, `SamePitchRule`, `Script`, `Size`, `Slide`, `Song`, `SongLoad`, `SongMetadata`,
  `SongNumber`, `SongStartRule`, `SongSubtitle`, `SongTitle`, `Span`, `SpanAttachmentRule`, `SpanLoadPass`, `SpanOutcome`, `Spanning`,
  `SpeedOutOfRangeException`, `SplitWords`, `Ss`, `StaffElement`, `StaffElementRun`, `StartingMark`, `Stem`, `StemGroup`, `StoredLayout`, `StrandedKeyChangeException`,
  `Syllabic`, `SyllabicSequence`, `SyllableEnd`, `SyllableText`, `Tempo`,
  `TempoChangeAttachment`, `TempoMap`, `TempoMarking`, `TerminalLoadPass`, `TerminalMaintainer`, `TerminalType`, `TextRule`, `Tie`, `TieLoadPass`, `TieReach`,
  `TieRule`, `Trill`, `Tuplet`, `TupletContentLoadPass`, `TupletGrade`, `TupletLoadPass`, `TupletNormalTime`,
  `TupletValidator`, `UserOffset`, `ViewPx`
