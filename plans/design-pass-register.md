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

**A row number is the only way to start a pass.** `/design-pass 1` takes row 1,
resolving its *Where* column into the target. Work that is not on this table gets
a row before it gets a pass, which is what keeps the ordering above true rather
than aspirational.

**Every package under `src/main/java/songscribe` is named by some row's *Where*
column.** A package no row names is a gap in the register, not a package exempt
from review; adding a package to the tree means adding a row or extending one in
the same change. `export` and `converter` carry no row because they no longer
exist — a rewritten export or converter subsystem gets a row when it lands.

## The record is working memory

**A pass's record is deleted when the pass completes.** It exists to survive a
context clear while the work is open, and nothing else. Once the pass is done,
git holds what it said, `docs/` holds the design it produced, and a record left
behind is a second account of the system that drifts from the first.

Two things must leave the record before it goes: anything a **later** pass owns,
which moves to *Carry-forward findings* below, and anything about the system's
**shape**, which belongs in `docs/` and is written there inside the pass that
learned it. A finding that is neither — resolved, or this pass's own — leaves
with the file.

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
separate documents in `docs/`, and separate reasons to change. `Song`, `Line`,
spans and ties share a package and share nothing else.

**Systems are named from a read, not from file names.** The rows below are
decomposed only where a pass has already read the code. A row still marked
*(undecomposed)* is a directory awaiting that read — splitting it now from
directory listings would be predicting boundaries before seeing them, which is
the error this file exists to avoid.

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
| 0  | **Keys** | `dom`: `Key`, `KeyChangeElement`, `KeyChangeSite`, `KeySignatureExtent`, `KeyChangeStranding`; plus `layout`, `io`, `io/musicxml`, `midi`, `ui` | ✅ | On `develop`. Settled key state wherever it lived, including in `Song` and `Line`. The design it arrived at is `guides/subsystems/key-changes.md`. |
| 1  | Units and scale | `dom`: `Ss`, `DocPx`, `ViewPx`, `DocumentScale`, `PixelDistance`; plus `font`, `util` | ✅ | On `develop`. The document scale is a compile-time constant, so staff spaces and document pixels cannot diverge. The size-rounds-up / position-rounds-nearest rule is carried by the sealed `PixelDistance` over `DocPx` and `ViewPx`, with `Ss` outside it by construction. Text measurement is collected into `font.TextMeasurement`, the one place toolkit pixels cross into staff spaces and the one measuring instrument; `MyFontUtils` dissolved into four `font` classes and was deleted. The design it arrived at is `guides/conventions/spatial-units.md` and `guides/subsystems/zoom.md`. |
| 2  | **Glyph registry** | `smufl` | ✅ | Every lookup is total. A font that cannot answer fails the application, so no caller holds a glyph whose measurements are unknown. Stem anchors are asked for by `StemmedNotehead` rather than by glyph, which is what makes the one genuinely partial measurement total. The registry now holds only glyphs the application draws. Outside `smufl`, an element type declares its own appearance, so which glyph an element is drawn with cannot be asked of a type that has no answer, and the barline and repeat stroke sequence is stated once instead of in six places. The design it arrived at is `smufl/package-info.java`. |
| 3  | Staff geometry | `engraving` | ✅ | Every stroke width is base × named multiplier, with no bare literal standing in for one. `EngravingConstants` collects the LilyPond base thickness and everything derived from it that has no single owner; `StemMetrics`, `BeamMetrics`, `LedgerLine`, `StaffPosition` and `BarStroke` are new types that each own one measurement, replacing `LineThickness` and `SMuFLConstants`, both dissolved. `StaffPosition` carries its own `MIN`/`MAX` range and clamps into it, so the two callers that used to check a raw `int` cannot skip the check. The accidental-advance rule — ink width plus natural kerning — moved off `StaffHeaderMetrics` onto `Key.DrawnAccidental` in `dom`, which is total over its own value and its neighbour's rather than partial in its contract. The ledger-line threshold, stated twice before, is now `LedgerLine.forEachOffsetSs`, read by both its callers. The design it arrived at is `engraving/package-info.java`. |
| 4  | Durations and element types | `dom`: `BeatUnit`, `NoteValue`, `ElementType`, `ElementLocation`, `ElementAppearance`, `NoteheadAppearance`, `GlyphAppearance`, `BarAppearance`, `KeySignatureAppearance`, `Size` | ✅ | The vocabulary every element is built from. `Duration` is now `BeatUnit`, an enum over `(NoteValue, dotted)`; `ElementType` carries a `Kind` and an `ElementAppearance` — sealed over `NoteheadAppearance`, `GlyphAppearance`, `BarAppearance` and `KeySignatureAppearance` — supplied through the constructor, so the appearance mapping is total and the bounds computation is one exhaustive switch with no lookup that can miss. Every appearance arm has its own element leaf (`NoteElement`, `GlyphElement`, `BarElement`, `KeyChangeElement`), sealed under `StaffElement`/`StructuralElement`; the notehead and volta accessors that used to live on `ElementType` moved to the appearance types that actually carry them. `ElementLocation` stays a plain address record — its guard and its transposable `matches` method are both gone, since nothing produces the out-of-range value they existed to catch. Seven runtime guards, six `@Nullable`s and two sentinel values retired; four types introduced (`Kind`, `NoteValue`, `ElementBounds`, `PreviewHover`), each replacing a set of parallel fields or a partial lookup with a total one. |
| 5  | Elements | `dom`: `StaffElement`, `LineElement`, `StructuralElement`, `NoteElement`, `Articulation`, `ArticulationType`, `IntrinsicHeight`, `ArticulationInk`, `BreathMarkElement`, `RestElement`, `DiatonicPitch`, `PitchClass`, `Direction`, `Stem`, `Slide`, `Dots`, `Dottable`, `DottableGlyphAppearance`, `PlainGlyphAppearance` | ✅ | Everything except key state, which pass 0 settled. |
| 6  | Line | `dom`: `Line`, `ElementChange`, `ProjectedElements`, `StaffElementRun`, `BreathMarkLoadPass` | ✅ | Everything except key state, which pass 0 settled. |
| 6b | Accidentals | `dom`: `Accidental`, `AccidentalChain`, `AccidentalScanView`, `AccidentalState`, `ChainedAccidental`, `ChainEdit`, `Cursor`, `ProjectedEdit` | ✅ | The chain walk: which accidental each note sounds and draws, decided again after every edit. It reads lines and the mutations an edit records, and `Song` runs it, so it comes after row 6 and before row 12. `ChainedAccidental` is the walk's decision and one of the three `AccidentalState`s; its package-private constructor, and `NoteElement`'s package-private `stamp`, make every decision on a note the walk's own. A note otherwise takes an intent (`choose`, `adopt`, `pitchAs`) or puts back its own earlier state (`NoteElement.SavedAccidental`). `ChainEdit` is a final class whose range is a `Cursor` and a length, and whose reach is a `Reach` enum, so a transposed line and element index does not compile. A key change inside an edited range rekeys the walk instead of stopping it. `Line.keyAt` is deleted, and `Line.keyBefore` is the one key query. The design it arrived at is `guides/subsystems/accidentals.md`. |
| 7  | Spans | `dom`: `Span`, `SpanOutcome`, `LineSpans`, `Spanning`, `Displacement`, `Beam`, `Hairpin`, `Ending`, `Trill`, `Tuplet`, `TupletNormalTime`, `TupletValidator`, `SpanLoadPass`, `TupletLoadPass`, `PendingSpan`, `PendingHairpin`, `PendingEnding`, `PendingTuplet`, `LineContent`, `BeamLevel`, `TupletGrade`, `NotatableValue`, `ChangeReport`, `ReportedChange`, `ModificationRule`, `ModificationRules`, `EndingSectionRule` | ✅ | One framework with many members; anchored to elements, owned by `Line`. Each kind carries `displacement()` as its merge policy and `SpanAddition`/`SpanRemoval` as mutation records. The design it arrived at is in `guides/subsystems/span-invalidation.md`, `guides/subsystems/hairpin-editing.md`, `guides/subsystems/ties.md` and `guides/subsystems/change-report.md`. |
| 8  | Ties | `dom`: `Tie`, `TieLoadPass`, `TieRule`, `TieReach` | ✅ | `Tie.judge` is the one judgment of whether a tie holds, and `TieLoadPass` on a load and `TieRule` after an edit both ask it. A deletion primitive unties a tie into what it removes, and reports nothing. `TieRule` reports each other tie that it removes, and removes a beam that holds both notes of a tie that stays. The design is in the Javadoc of `Tie`, `TieRule`, `TieLoadPass` and `Line`. |
| 9  | Lyrics | `dom`: `Lyric`, `LyricChain`, `LyricPosition`, `LyricRun`, `DetachedRun`, `LyricAt`, `LyricEdit`, `LyricWrite`, `AtRepeat`, `GracePairLyrics`, `GraceGlissandoLoadPass`, `Syllabic`, `SyllabicSequence`, `SyllableEnd`, `SyllableText`; plus `io`: `StoredLyric` | ✅ | Words and melismas run the length of the song: `LyricPosition` steps across a line break through `Line.nextRun` and `previousRun`, and stops at a repeat, so every walk, repair and editor key crosses a line edge with no edge case of its own. `Lyric` is sealed over `Syllable` and `Carrier`; a syllable's place in its word and its melisma is one `SyllableEnd`, its text is a non-blank `SyllableText`, and `Syllabic` is derived, never stored. `LyricChain` is the one chain over one script, and `LyricChain.commit` is the one route for a single-lyric edit. `DetachedLyricRun` is `DetachedRun`, and `EditableRun` dissolved into `Line`. The design it arrived at is `guides/subsystems/lyrics.md`. |
| 10 | Attachments | `dom`: `Attachment`, `AttachmentKind`, `KeyedMarks`, `Annotation`, `AnnotationAttachment`, `BeatChangeAttachment`, `DynamicAttachment`, `FermataAttachment`, `MetronomeAttachment`, `TempoChangeAttachment` | ✅ | An element holds at most one attachment of each kind. `StaffElement` is the one route, over a package-private `KeyedMarks` keyed by `AttachmentKind`, which a note's articulations share. A put keeps the hand-placed offsets of the attachment it replaces. `AttachmentKind` carries the `ElementField` that an edit of its kind writes. An attachment holds no link to its element: a selection names the element and the kind, so it stays on an attachment that a put replaced. Annotation placement and alignment are `dom` types (`Direction`, `Annotation.Alignment`), so no file in `dom` imports proxymusic, and an annotation below the staff is drawn below the lyrics. The glyph measurements that only `layout` reads are in `layout`. `AttachmentRemoval` dissolved. The design is in the Javadoc of `AttachmentKind`, `StaffElement`, `KeyedMarks` and `HitTarget.Attachment`. |
| 11 | Tempo and beat | `dom`: `Tempo`, `BeatsPerMinute`, `QuarterNotesPerMinute`, `TempoMarking`, `BeatChange`, `TempoMap`, `MetronomeMarks`, `StartingMark`; plus `io`: `MetronomePrint` | ✅ | `TempoMap` is the one answer to which beat and which speed are in force at an element. It is built in one walk over the song, and playback, the tuplet rules and the MusicXML writer all ask it by `ElementLocation`. A beat change scales the speed. `QuarterNotesPerMinute` holds a speed as an exact fraction and states the range that a song keeps. An element holds one metronome mark, a tempo change or a beat change, because both are the one `AttachmentKind.METRONOME`. A tuplet takes a mark on its first note only (`Tuplet.forbidsMetronomeMarkAt`). An edit that takes a speed out of range is refused and reversed whole, and `Song.edit` answers `EditOutcome`. `MetronomeMarks.settle` runs at the close of an edit and of a load: it removes and reports a mark on the first element and each redundant mark. `StartingMark` finds a mark that an edit would leave first, and `StartingMarkPrompt` asks the user before the edit. `ElementType.canHold` states which attachments a type holds. `SongTempoMark` and `TempoResolver` dissolved. The design it arrived at is `guides/subsystems/song-tempo.md`. |
| 12 | Song | `dom`: `Song`, `SongMetadata`, `Attribution`, `AttributionFormatter`, `AttributionLine`, `SongAttribution`, `ModificationSession`, `TerminalMaintainer`, `PartialDate`, `IndexedList`, `LineDraft`, `ProvisionalInsertion`, `Replay`, `SamePitchRule`, `KeyInheritance`, `EditSession`, `LoadSession`, `NestingCounter`, `SongStart`, `SongStartRule`, `RepeatSections`, `ChangeHeading`, `RecordedChange`, `ChangeLines`, `LineRange`, `EditOutcome`, `EditAnswer`, `MutationReplayer`, `FontTarget` | ⏳ | The large model, less key state, which pass 0 settled. Decouple from everything above it as far as it will go. Pass 6 moved the terminal-write policy onto `TerminalMaintainer` as three checks `Song` exposes, and made `Song.maintainKeyInvariant` private. |
| 33 | Load | `dom`: `SongLoad`, `RawLoad`, `KeyedLoad`, `StampedLoad`, `PlacedLoad`, `PendingMarks`, `PendingBeam`, `PendingTrill`, `TerminalLoadPass`, `LeadingBarLoadPass`, `StrandedKeyChangeException`, `UserOffset`, `AttachmentLoadPass`, `RefusedSongException`, `SpeedOutOfRangeException` | ⏳ | The one route from what a file reader builds to a song open for editing. It builds a `Song` and runs the load passes of rows 6 to 9, so it follows row 12, and the readers of row 16 consume it. |
| 31 | Lint | `lint` | ⏳ | `guides/subsystems/lint.md`. Its checks walk a `Song`, so it follows row 12. |
| 32 | Report | `report` | ⏳ | The rows of the Messages panel. It takes `LintMark` and `LintFinding` from `lint`, so it follows row 31. |
| 13 | Mutations | `message/mutation` | ⏳ | Shapes follow the model. |
| 14 | Message bus | `message`, `message/notification`, `message/command` | ⏳ | *(undecomposed)* — `plans/message-subscription-delegate.md` settles part of what a read of `message` would otherwise have to discover, so this pass inherits rather than derives: one bus with no scope stack; a publication-error policy the application entry point installs, defaulting to log-only; `MessageSubscription` as the only route to a registration, with `MessageCenter.subscribe`/`unsubscribe` package-private behind it; and a registration whose end is its owner's `dispose()`. That plan is remediation, not a pass, and it leaves `message/notification`, `message/command` and the 28-plus-28 message types they carry untouched. |
| 15 | Undo and lifecycle | `undo`, `lifecycle` | ⏳ | Two halves: `undo` holds the undo steps and their names, and replays a step through `dom.MutationReplayer`, and `lifecycle` builds `Shutdown` and `Disposable`. `guides/conventions/lifecycle.md`. How those two are built is this pass's; what the application does about a fatal error is row 30's, so this pass is not the one expected to answer it. `plans/message-subscription-delegate.md` makes the thing every `Disposable` implementor acquires a `MessageSubscription` field and rewrites the class Javadoc sentence that says so, so this pass reads a `Disposable` whose content is already settled and does not re-derive it. |
| 16 | MusicXML I/O | `io/musicxml` | ⏳ | The live boundary — converts into domain types. |
| 17 | Legacy I/O | `io` | - | Skip this. |
| 18 | Layout | `dom`: `CollisionRegion`; plus `layout`, `layout/stacking`, `hit` | ⏳ | *(undecomposed)* — visibly several systems: columns, spring spacing, lyric layout, beams, accidentals, hit testing, the layout result, geometry primitives. Split on the read. |
| 19 | Rendering | `ui/renderer` | ⏳ | *(undecomposed)* |
| 20 | Selection | `ui/selection` | ⏳ | |
| 21 | Clipboard | `ui/clipboard` | ⏳ | |
| 22 | Edit modes | `ui/edit` | ⏳ | |
| 29 | Bindings | `binding`, `ui/binding` | ⏳ | Consumers today: `ui/dialog` (13 files), `ui/component` (2: `ScoreView`, which already owns a `Bindings`, and `ZoomStatusBarPanel`), `prefs` (1). `plans/bindings-outside-dialogs.md` makes `Song` a binding owner too, so if that plan's Phase 1 lands first, `dom` becomes a consumer and this row moves above row 12. |
| 23 | Dialogs | `ui/dialog`, `ui/dialog/fontchooser` | ⏳ | *(undecomposed)* — takes the package as the finished `ui-dialog-interface` track left it. That track deleted `ui/dialog/backend`, so this pass never sees it. `ui/dialog/fontchooser` has three subpackages: `listeners`, `model`, `panes`. |
| 24 | Actions | `ui/action` | ⏳ | *(undecomposed)* — 60 files. |
| 25 | Score components | `ui/component`, `ui/component/score`, `ui/component/toolbar` | ⏳ | *(undecomposed)* |
| 26 | UI shell | `ui`, `ui/menu`, `ui/platform/mac`, `ui/playback` | ⏳ | *(undecomposed)* — `ui/platform` itself holds no files; everything is in `ui/platform/mac`, which holds six. |
| 27 | MIDI | `midi` | ⏳ | |
| 28  | Leaf utilities | `songscribe`: `FileExtensions`, and the generated `Strings` and `Version`; plus `util`, `error`, `shape`, `prefs` | ⏳ | Swept as encountered; a pass of their own only if one earns it. `strings.properties` is this row's too. |
| 30 | Application entry point | `songscribe`: `SongScribe` | ⏳ | It starts every system above it and nothing consumes it, so it is reviewed after all of them. It reads a `lifecycle` that row 15 has settled. Two questions are this row's: how a fatal error is reported by an entry point that may have no display, and whether `SongScribe.logBanner` stays `public` for the test bases alone. |

Legend: ⏳ not started · 🔄 in progress · ✅ complete · ⛔ blocked

## Carry-forward findings

Facts a completed or in-flight pass established that a later pass owns. Nothing
speculative belongs here, and nothing that the *current* pass could fix belongs
here either — a finding inside a pass's own reach is fixed in that pass, while
the reason for it is still in hand.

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
- **→ Pass 28.** `strings.properties` has `dialog.song.settings.year` above
  `dialog.converter.converting`, breaking the within-group alphabetical order the
  strings guide requires.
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

  The message bus is not an instance of this finding.
  `plans/message-subscription-delegate.md` makes the publication-error policy
  log-only by default and has `SongScribe.main` install the dialog policy, and it
  deletes `MessageBusScope`, `MessageCenter.pushBus`, `popBus` and `SCOPE_STACK`
  outright, so none of them is a member this row inherits.
- **→ Pass 16.** `MusicXmlCrossLineSpanTest` was added by pass 6 and is
  untriaged: its subject is the MusicXML reader, which is row 16's.
- **→ Pass 16.** `Line.addTie` (`dom/Line.java`) returns without a change when its anchor is
  already tied. In production, only `TieLoadPass.run` can reach that return, and only when the
  MusicXML reader gives two `PendingTie`s on one anchor. Row 16 decides whether the reader can
  give that. If it cannot, the return is dead, and the contract of `addTie` can require an untied
  anchor. If it can, the second tie is a duplicate in the file, and the reader states what it
  does with one.
- **→ Pass 12.** `Line` holds a concrete `Song` (`dom/Line.java:75`) and calls ten of its
  members: `lineCount`, `applyChange`, `getLine`, `indexOfLine`, `keyInheritance`,
  `checkTerminalPolicyForInsertion`, `checkTerminalPolicyForReplacement`,
  `checkTerminalPolicyForRemoval`, `isTerminal` and `isReplaying`; `LineSpans` also calls
  `isReplaying`. `UnitTest.minimalSongMock()` therefore mocks the whole `Song` class. Row 12
  decides the narrow interface a line needs from its song. `Line.nextRun` and `previousRun`,
  which carry lyric chains across a line break, reach the neighboring lines through
  `indexOfLine`, `lineCount` and `getLine`, so the narrow interface must give a line its
  neighbors.
- **→ Pass 13.** `ElementModification` (`message/mutation`) states as prose that
  `beforeElement` and `afterElement` are snapshots of one element, but its public record
  constructor accepts any pair. `Line.java:520` is the one production site;
  `ChainEditTest.java:49` builds one by hand. So `ChainEdit.modified` and
  `ChainEdit.isRestamp` keep branches for pairs that no production code records: an
  `after` that is not a note, and `endsInForce(after)` that differs from
  `endsInForce(before)`. They answer such a pair correctly, so they are not defects. The
  correct structure: `ElementModification` becomes a final class with a private
  constructor and one factory that takes the element and the mutator and makes both
  clones itself. It is not a record, for the JLS §8.10.4 reason `ChainedAccidental`'s
  class Javadoc states. `ChainEdit.modified` then reads one element type.
- **→ Pass 13.** Recording completeness (the first rule in `guides/subsystems/undo.md`)
  is a contract on the modification bracket, and no type enforces it. Every setter on a
  live element is public, for example `NoteElement.setStaffPosition`
  (`NoteElement.java:82`), `choose` (`:332`), `pitchAs` (`:336`) and `adopt` (`:340`).
  A write outside a `Line.modifyElement` mutator (`Line.java:493`, `:507`) is not
  recorded, so undo does not see it, and `Song.applyChange` runs no chain walk for it:
  the note keeps a stale or undecided accidental state, and
  `NoteElement.chainedAccidental()` throws later. No production caller does this by
  mistake today. Two write live notes outside a recorded change on purpose:
  `PitchShifter.moveGroup` (`ui/component/score/PitchShifter.java:145`) moves staff
  positions live during a drag, and `commitPitchShift` puts them back and records the
  move; `GraceModeManager.enterGraceNote` (`ui/edit/GraceModeManager.java:406`) and
  `abort` (`:565`) insert and remove a grace note untracked and stamp its neighbors
  plainly through `AccidentalChain.Restamp.stamp`. Row 13 decides the route by which a
  write to a live element is recorded, and the form those two sites take for a change
  that is deliberately not recorded. A fix for accidental intent alone is a special case
  of this rule, not a fix.
- **→ Pass 12.** `ModificationSessionTest` (`dom`) holds the four tests of the gate that
  `EditSession.endModification` puts on every rule, through the tie rule. Row 12
  owns `ModificationSession` and may rewrite them.
- **→ Pass 12.** One of those four, `testOneUndoRestoresTheEditAndWhatARuleRemovedForIt`, is
  a promise of every rule: what a rule changes joins the edit's batch. Three tests pin the same
  promise again for one rule each: `EndingSectionRuleTest.testUndoRestoresTheEndingAndRedoRemovesItAgain`,
  `SongStartRuleTest.testDeletingTheFirstNoteBeforeABarlineRemovesTheBarlineMovesItsKeyAndUndoRestoresBoth`
  and `HairpinTest.testAnEditThatBringsAStructuralBarInsideAHairpinRemovesItReportedAndUndoRestoresIt`.
  Triage the undo half of each as a duplicate.
- **→ Pass 18.** `ElementColumn.setXSs` is package-private, and five `layout`
  methods write a column's X through it: `LayoutEngine.placeColumnsHorizontally`
  writes the solved X, then `LayoutEngine.positionTerminalFlushRight` and
  `LayoutEngine.applyHorizontalNudges` move it after the solve, and
  `InsertionSpacingCalculator.calculateInsertion` and
  `projectedWidthWithLastShiftSs` set it on columns of their own. Four test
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
  `plans/design-findings-fixes.md` deletes `lowestNoteBotSs`, which nothing read.
- **→ Pass 24.** `Actions` holds about 70 `public static` non-final fields that
  `Actions.initialize(MainFrame)` fills, under four suppressions: `NullAway.Init`,
  `StaticVariableMayNotBeInitialized`, `StaticNonFinalField` and
  `StaticVariableUsedBeforeInitialization`. A field read before `initialize()`
  is null while its type says it cannot be. That is the *constructible before
  usable* lifecycle defect in `design.md`.
- **→ Pass 16.** `HeaderMapper` holds ten `head*` fields and `subtitle` as
  scratch state: `mapMovement`, `mapIdentification` and `mapCredit` fill them, and
  `applyHeadMetadata` folds them into one `SongMetadata`. The comment banner over
  the group and the label comments on single fields (`// Composition date`) are
  the sign of a missing type: an accumulator for `SongMetadata`'s components that
  the mapping methods write into and that builds the record once.
- **→ Pass 12.** `Song` builds and exposes the one `Linter` of the song
  (`dom/Song.java:209`, `:414`), so `dom` imports `lint` while every `lint` check walks a
  `Song` (`getLines`, `elementAt`, `locationOf`, `getActiveScript`). Row 12 decides who owns
  the linter. If `Song` keeps it, row 31 is reviewed against a `Song` that depends on it.
- **→ Pass 16.** `SyllabicMapping.forExtendType` (`io/musicxml/SyllabicMapping.java:87`)
  reads a missing `type` as `StoredLyric.Extend.START`, "as for a legacy self-closed
  `<extend/>`". Only SongScribe-authored files are read, and nobody confirmed that a
  SongScribe writer ever wrote `<extend/>` with no `type`. If none did, the null branch is
  dead and the parameter is not `@Nullable`. If one did, the Javadoc names that writer.
- **→ Pass 16.** `LyricScriptRoundTripTest` and `LegacyLyricScriptTest` were changed by pass 9
  and are untriaged: their subject is `io/LyricNumbers`, which script a lyric number names.
- **→ Pass 18.** `HorizontalSpacingCalculatorTest` and `LayoutEngineTest` were added by pass 9
  and are untriaged: their subject is the line layout.
- **→ Pass 31.** `MissingLyricCheckTest`, `LintSongs` and `e2e/PlayBlockedByLintTest` are
  untriaged: their subject is the linter.
- **→ Pass 32.** `report/ReportRowsTest` is untriaged.
- **→ Pass 25.** These e2e tests were promoted from manual checks and are untriaged against the
  design regime: `MessagesPanelE2ETest` (the base), `MessagesPanelMarksTest`,
  `MessagesPanelSelectionTest` and `MessagesPanelToggleTest` test the Messages panel;
  `LyricEditorE2ETest` (the base), `LyricEditorAtRepeatTest`, `LyricEditorCommitTest` and
  `LyricEditorLineFitTest` test the lyric editor. Pass 9 triaged only
  `LyricEditorAcrossLineBreakTest`.
- **→ Pass 23.** These e2e tests were promoted from manual dialog checks and are untriaged:
  `AttachmentDialogE2ETest` (the base), `AttachmentDialogCommitTest`,
  `AnnotationOffsetSurvivesUndoTest`, `UnchangedCommitKeepsTupletsTest`, `KeyChangeE2ETest`
  (the base), `KeyChangeDialogTest`, `KeyMoveStrandsKeyChangeTest`, `PreferencesDialogTest`
  and `SongSettingsDialogTest`.
- **→ Pass 22.** `e2e/GraceEntryTest` was promoted from a manual grace-mode check and is
  untriaged.
- **→ Pass 12.** `Attribution.getUserXOffsetSs` (`dom/Attribution.java`) always answers `0.0`, but
  the setter that it inherits from `LineElement` still stores a value. So `Attribution` is a
  `LineElement` that refuses part of what a `LineElement` promises. Pass 11 removed the same fault
  from the song's tempo mark: it deleted the element type, and `DecorationLayouts` holds the mark
  outside the table that user offsets shift.
- **→ Pass 13.** `MetadataChange` (`message/mutation/MetadataChange.java:25`) holds its old and new
  value as `@Nullable Object`, and its constructor checks each type at runtime through
  `FieldTypeValidator`. A reader of a tempo change must therefore cast to `Tempo`. The correct
  structure gives each metadata field a change with typed values, so a tempo change holds two
  `Tempo`s.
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

## Blockers

**None.** Every track that held a pass back has landed on `develop`: the dialog
redesign, and the `ui-dialog-interface` track that owned `ui/dialog`. Pass 23
begins on the package that track left behind.
