# Design pass 12 — Song: inventory and class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`. "No caller" means that a reference search over both trees found none, Javadoc links aside.

## What it found

### The systems in the row

The 29 types fall into six groups. Each group has its own invariants and its own reason to change.

| Group | Types |
| --- | --- |
| The document | `Song`, `IndexedList`, `LineDraft` |
| Edit and load recording | `ModificationSession`, `EditSession`, `LoadSession`, `NestingCounter`, `EditOutcome`, `EditAnswer`, `ProvisionalInsertion` |
| Replay | `Replay`, `MutationReplayer`, `FontTarget` |
| Song-wide invariants | `TerminalMaintainer`, `KeyInheritance`, `SongStart`, `SongStartRule`, `SamePitchRule`, `RepeatSections` |
| Credits and dates | `SongMetadata`, `SongAttribution`, `Attribution`, `AttributionFormatter`, `AttributionLine`, `PartialDate` |
| The change report | `ChangeHeading`, `RecordedChange`, `ChangeLines`, `LineRange` |

### State on `Song` that nothing reads, or that nothing can change

1. `language`**,** `getLanguage()` **and the enum** `LANGUAGE` (`dom/Song.java:69`, `:150`, `:307`). The field is final and always `NONE`. `getLanguage()` has no caller.
2. `formatVersion` (`:189`, `:515`, `:1047`). `SongIO.DocumentReader.finishBuild` writes it (`io/SongIO.java:600`). `getFormatVersion()` has no caller.
3. `hasBeenDynamicallyLaidOut` (`:183`, `:511`, `:1043`). `finishBuild` writes it (`io/SongIO.java:599`). The getter has no caller.
4. `getLineWidthPx()` (`:507`) and `currentTerminalType()` (`:794`) have no caller. `TerminalMaintainer` calls its own `currentTerminalType`.
5. `rowHeightAdjustmentSs` (`:162`). `HeaderMapper.applyMiscField` reads it from a file (`io/musicxml/HeaderMapper.java:314`) and `HeaderBuilder.buildMiscellaneous` writes it back (`io/musicxml/HeaderBuilder.java:188`). No layout code reads it, and no control changes it.
6. `activeScript` (`:177`). `setActiveScript` (`:430`) has two callers, both in `MissingLyricCheckTest`. In the running application the script is always `LATIN`, and `ActiveScriptDidChangeNotification` is never posted. Layout, the lyric editor and `MissingLyricCheck` read it. `guides/concepts/lyrics.md` describes the active script as a concept.

### Changes that are recorded for undo, but that no edit makes

The setters below record a mutation. Their production callers are the two file readers, where nothing is recorded, and `MutationReplayer`, which replays a record that no edit can make.

| Setter | Record | Planned editor |
|---|---|---|
| `setUnderLyrics`, `setBanglaLyrics`, `setTranslatedLyrics` (`:560`–`:575`) | `LyricsChange` | `TODOS.md`, *Follow-up in-place lyric editor* |
| `setFootnotes` (`:577`) | `MetadataChange` with `FOOTNOTES` | none found |
| `setRowHeightAdjustmentSs` (`:582`) | `LayoutChange` | none found |
| `setLineWidthSs` (`:600`) | `LayoutChange` | `specs/184b-page-setup.md`, which removes the setter and the stored width |

`ScoreView.updatePageLayout` also calls `setLineWidthSs`. Its two callers are `ScoreView.setSong` and, through `ScoreActions`, `ScoreViewController.prefsDidChange`. Both pass the song's own width, so the call changes nothing.

The records have live consumers that nothing reaches: the `FOOTNOTES` arms of `UndoController.metadataOpNameKey` and `ScoreViewController.invalidateMetadataViews`, and the two `activeScriptDidChange` handlers in `ScoreView` and `ReportPanel`.

### What `Song` hears on the message bus

`Song` implements `Disposable` and subscribes in its one private constructor (`:236`) for three handlers only.

1. `documentWasSaved` (`:258`) sets `modified` to false. The one poster, `MainFrame.writeSong`, calls `song.setModified(false)` two statements before it posts. `UndoController.documentWasSaved` also recomputes the flag.
2. `layoutDidChange` (`:1057`). Nothing constructs a `LayoutDidChangeNotification`. The class and the handler are dead.
3. `metadataDidChange` (`:1052`). The one poster is `SongSettingsController.commit` (`ui/dialog/SongSettingsController.java:103`), which holds the song. `Song` is the one subscriber. The message names no song, so each `Song` that is not disposed takes the metadata. `Song.postWithModification` (`:955`) exists only for this call.

The subscription is why a song has a disposal obligation: `SongLoad.run`, `ScoreView.openFile`, `ScoreView.setSong` and `SongSettingsControllerTest` each call `dispose()`. `plans/bindings-outside-dialogs.md`, which has four open decisions, would give `Song` a `Bindings` that `dispose()` ends. `Song` holds no `Bindings` today.

**The modified flag has five writers**: `EditSession.deliver`, `UndoController.recomputeModified`, `MainFrame.writeSong`, `ScoreView.setSong` and `Song.documentWasSaved`. After a load, a save, an undo or a redo, `recomputeModified` derives the flag from the undo stack and from whether the load changed the song, and it has the last word.

### What the target takes from other packages

The register places `lint`, `message`, `undo` and `lifecycle` after this row, and `font`, `util` and `error` before it or beside it.

| From | Where | Why |
|---|---|---|
| `lint` | `Song.linter` (`:209`), `getLinter()` (`:414`) | The song builds and holds its `Linter`. `LintingNotification`'s constructor runs it. `ReportRows`, `UIAction`, `Output`, `LineSelectionHandler`, `LineRenderer` and `LineComponent` read the report through the song. |
| `undo` | `EditSession.beginModification` (`dom/EditSession.java:153`) | Reads `UndoController.getPendingOpName()`, a static, when a bracket has no label. |
| `lifecycle` | `Song implements Disposable` | The subscription above. |
| `error` | `TerminalMaintainer.currentTerminalType` (`dom/TerminalMaintainer.java:186`) | `RuntimeError.exit` on an empty last line. |
| `message` | `Song`, `ModificationSession`, `EditSession` | Posts and mutation records. |
| `font` | `AttributionLine`, `AttributionFormatter`, `FontTarget` | `FontKey`, `DocumentFonts`. |
| `songscribe.Strings` | `Song`, `AttributionFormatter`, `SongStart`, `RecordedChange`, `ChangeHeading` | User-facing text. |
| `util` | `Song`, `SongMetadata`, `SongAttribution`, `AttributionFormatter` import `StringUtils` | Text cleaning. |
| `util` | `PartialDate` imports `DateUtils`, and `DateUtils` imports `PartialDate` | A cycle. `DateUtils` holds only the ISO form of a `PartialDate` and its limits. |

**A process-global.** `Song.defaultLineWidthProvider` (`:126`) is a static that `setDefaultLineWidthProvider` replaces. `SongScribe.buildMainWindow` is the one writer. Each `Song` reads it at construction (`:167`). Production builds a new song in three places: `ScoreView:190`, `MainFrame.initContent` (`:646`) and `MainFrame.handleNewFile` (`:943`). A load also reads it, through `Song.newInLoad`, and keeps it when the file states no width.

### What a line needs from its song

`Line` holds a concrete `Song` and calls `lineCount`, `applyChange`, `getLine`, `indexOfLine`, `keyInheritance`, the three `checkTerminalPolicyFor…` methods, `isTerminal` and `isReplaying`. `LineSpans.sweep` and `Span.addTo` ask `line.getSong().isReplaying()`. `SongStart.isSongStartSlot` asks for `indexOfLine` and `firstNonEmptyLineIndex` for `Line.isSongStartAt`. `Span.removeReported` asks `line().getSong().report`. `Line.getSong()` is public, and `layout`, `ui`, `midi` and `lint` reach the whole song through it.

`UnitTest.minimalSongMock()` mocks the `final` class `Song` for `detachedLine`, `lineOf` and `lineWithAnnotation`. It stubs ten members and a mock `KeyInheritance`, and `SongMockChanges.runEveryChange` stubs `applyChange`. `MockEnvHelper.setupMockEnv` makes a second mock of `Song`, for the actions.

The three `checkTerminalPolicyFor…` methods on `Song` (`:782`–`:792`) are public. Their only callers are `Line.addElement`, `Line.replaceStructurally` and `Line.removeRange`, in the same package.

### Invariants that no type carries

1. **The recording mode of a song is spread over five booleans**: `isModifying`, `isMutationTrackingSuspended`, `isReplaying`, `enforcesEditInvariants` and `isInAutoMaintenance`. The question "does the song repair itself after this change?" is written by hand as `enforcesEditInvariants() && !isReplaying()` in `Song.addLine` (`:686`), `Song.removeLine` (`:719`), `Song.applyChange` (`:993`, negated) and `TerminalMaintainer.isPolicyBypassed` (`dom/TerminalMaintainer.java:175`, negated, with auto-maintenance).
2. **An open edit is stored twice in** `EditSession`: `modificationDepth` and the nullable `openEdit`, which a comment (`dom/EditSession.java:73`) says agree. `requireOpenEdit` guards the pair in `endModification` and `closeBracket`, where no caller can fail it.
3. **Two nesting mechanisms in one class**: `replayMode` is a `NestingCounter`, and `suspensionDepth` is a bare `int` with its own `try`/`finally` (`dom/EditSession.java:65`, `:130`).
4. `ModificationSession` **has three operations that one subclass refuses** with `IllegalStateException`: `replay`, `postWithModification` and `endLoad`.
5. **A rule has two routes to one report.** `ModificationRule.apply` gets a `ChangeReport.Builder`, and `Song.report` writes to the same builder. `SamePitchRule` uses the parameter. `SongStartRule` and `EndingSectionRule` use the song. `TieRule.judge` uses both: the parameter for a tie, and the song, through `Span.removeReported`, for a beam.
6. **A** `ProvisionalInsertion` **ends in exactly one of** `commit` **and** `abort`, by contract only. The two callers are `GraceModeManager.enterGraceNotePaired` and `GraceModeManager.abort`. A second call is not refused. Its element is a `StaffElement`, though every producer passes a grace note. Two checks exist only for that: `soundsPitchOfHostToInsert` answers false for an element that is not a note, and `GraceModeManager.enterGraceNote` throws on one.
7. **A** `LineDraft` **still hands out its** `Line` **after it is placed** (`dom/LineDraft.java:42`). `append` and `place` refuse a placed draft at runtime.
8. **A terminal type is any** `ElementType`**.** `newTerminalElement`, `terminalElementReplacing`, `replaceTerminal` and `canReplaceTerminal` each test `isValidSongTerminal()`, for a set of two: `FINAL_DOUBLE_BARLINE` and `REPEAT_RIGHT`.
9. **A month and a day are two adjacent** `int`**s**, in `PartialDate.of` and `YearMonthDay`. `0` means "absent" in `of`. 31 February is accepted. The limits are checked in `DateUtils.parseIsoDate` and again in the `PartialDate` records. `AttributionFormatter.MONTH_KEYS` and `SongSettingsDateInputRow.MonthChoice` each map a month number to its name.
10. **The year is a free** `String`**.** `PartialDate.isoDate` states that `parseIsoDate` is its inverse, but `parseIsoDate` accepts only four digits. A year of another form is written to the file and is read back as no date, so the date is lost. `SongIO.DocumentReader.parseLegacyDateLine` gives such a year: when a legacy date line names no month, the whole line becomes the year, and when it names one, the year is the rest of the line. The song settings dialog has a numeric field of four characters with the range 1942 to 2007. `SongSettingsDateInputRow.getDate` states that the year it gives may be out of range. `requireYear` has no producer through `of`, which turns a blank year into `EmptyDate`.
11. `SongMetadata` **has 11 components**, with `title`, `number`, `place` adjacent and of one type, and `composer`, `lyricist`, and two adjacent booleans. Seven of them repeat the components of `SongAttribution`. The constructor builds a `SongAttribution` to normalize them, and `attribution()` builds another. Four production sites call it positionally: `Song:136`, `SongIO.finishBuild`, `HeaderMapper.applyHeadMetadata` and `SongSettingsDialog.gatherMetadata`. Beside `getMetadata()`, `Song` adds eleven getters that forward to the record and one derivation, `getNumberedTitle`. Most have only `HeaderBuilder` as a caller. `LyricsSource` and `SRI_CHINMOY` are nested in `Song`, so both credit records depend on `Song`.
12. `LineRange` **has two** `int`**s of one type** and does not check their order. Its one producer is `ChangeReport.Builder.resolve`, which uses `List.indexOf`, so a line that left the song would give `-1`.
13. `RecordedChange`**'s public constructor takes any heading with any text.** `description` is resolved text, while `attachmentRemoved` takes a string key of the same type. Eleven static factories serve one heading or text each. Eight other production types use the constructor: `Span`, `Spanning`, `Tie`, `SongStart`, `BreathMarkLoadPass`, `TerminalLoadPass`, `TupletLoadPass` and `MeasureMapper`.
14. `Attribution` **is a** `LineElement` **that refuses the X offset** (`dom/Attribution.java:36`). Its setters stay open. The song holds one instance as identity and Y offset: `SystemStacker` keys a layout with it, `AttributionRenderer` looks that layout up, `HitRegionBuilder.addAttribution` finds it by class, and `VerticalStackingCalculator` reads it. `HeaderMapper` writes the Y offset and `HeaderBuilder` reads it. No edit changes the offset. Pass 11 removed this shape for the tempo mark: see `DecorationLayouts.songTempoMark`.
15. **Whether the translation is credited is derived twice.** `Song.showTranslation` (`:390`) says that it is the single derivation. `SongSettingsAttributionTab.buildPreviewState` derives it again from the values in the dialog.

### Names

- `Attribution` is a drawn block, `SongAttribution` is who and when, and `AttributionLine` is one line of text.
- `SongStart` is a class of four static methods over a `Song`. `AttributionFormatter` is one of static methods over a `SongAttribution`.
- `TerminalMaintainer` is public. No code outside `dom` names it.

### Every `@Nullable`

| Where | Answer |
|---|---|
| `Song.indexOfLine`, `IndexedList.positionOf` | Honestly partial: a line or an element that is not in the list. |
| `Song.firstNonEmptyLineIndex`, `Song.firstElement`, `SongStart.leadingBar` | Honestly partial. |
| `Song.mutateMetadata`'s `current` and `newValue` | Derivable: neither caller passes null. |
| `Song.edit`, `editForResult` and the session's `label` | Null keeps the pending name in `UndoController`: the `undo` dependency. |
| `IndexedList.positions` | A cache, internal. |
| `EditSession.openEdit` | Duplicates `modificationDepth`. |
| `EditSession.OpenEdit.opName` | Null selects the label derived from the record type. |
| `KeyInheritance.startingKeyBefore` and the parameter it feeds | A value carried by hand from before the change to after it. |
| `KeyInheritance.inheritedKeyOf` | Honestly partial: line 0, or a line in no song. |
| `KeyInheritance.keyMoveOf` and its helpers, `InheritanceChain.stop` | Honestly partial. |
| `TerminalMaintainer.maintainOnLastLineChange`'s `previousLastLine`, `outgoingTerminalType`, `terminalTypeToInstall` | Null means "no terminal moves". A suppressed inspection (`:70`) marks a check that repeats. |
| `SongStart.removedEntry`'s `movedKey` | Null means "no key moved": it selects the text. |
| `RepeatSections.sectionStart`, `OpenSection.opener`, `OpenSection.start` | The first is honestly partial. A null `opener` means "the song start", a mode. |
| `RecordedChange.where`, `hiddenTempoShown`'s `line` | Null means "no place in the song". |
| `AttributionFormatter.sharedAuthor` | Honestly partial, private. |
| `MutationReplayer`'s field values and `cast` | Row 13 owns it: `MetadataChange` holds `Object`. |

### Every guard, and who can reach it

| Guard | Producer |
|---|---|
| `Song.addLine(int, Line)`: the line's song is this song (`:676`) | None. `insertEmptyLine` and `removeLine` build the line, a replay gives back its own line, and a draft is built for its song. A draft of another song is possible only by a caller error. |
| `Song.addLine(LineDraft)`: not open for editing (`:658`) | None in production: both readers call it in a load. |
| `Song.locationOf`: the element is in this song (`:484`) | None found: `Linter.lint` and `ReportRows.lintRow` pass elements of the song they read. |
| `Song.getStartingKey`: no lines (`:407`) | None. `MeasureBuilder`, the one caller, writes a whole song. |
| `Song.isEmpty`: no lines (`:492`) | Redundant: `allMatch` is true on an empty stream. |
| `Song.setDefaultRestLengthSs`: at least 1.0 (`:593`) | `HeaderMapper.applyMiscField`, from a file. The value is changed without a report. |
| `EditSession.edit`: no open bracket (`:256`) | A caller error. The contract states it. |
| `EditSession.requireOpenEdit` in `applyChange` and `report` | A caller error. The contract of `Song.applyChange` states it. |
| `EditSession.NO_FONTS` | An edit that changes a font and a speed. No edit does: the song settings dialog changes no speed. |
| `TerminalMaintainer.requireValidTerminal`, and the same test in `replaceTerminal` | None. Every caller asks `canReplaceTerminal` or passes a terminal type. |
| `TerminalMaintainer.currentTerminalType`: empty last line | None in an edited song. |
| `TerminalMaintainer.installAfterParsing`: no lines | A file with no lines. |
| `TerminalMaintainer`'s three policy checks | The contracts of `Line.addElement`, `setElement` and `removeRange` state them. |
| `KeyInheritance.propagateInheritedKeys`: `lines.isEmpty()` (`:276`) | None: a `KeyMove` names a line of the song. The second half, line 0 with no key, occurs in a load. |
| `KeyInheritance.repairLineZeroKey`: `startingKeyBefore == null` gives `Key.DEFAULT` (`:262`) | The deletion of the sole line, below. |
| `PartialDate`'s three `require…` | The legacy reader, for a month or a day out of range. |
| `LineDraft.append` and `place` on a placed draft | None in production. |

**The sole line.** `SelectionCoordinator.canDeleteLine` permits its deletion. `Song.removeLine` then adds a fresh line in a second change. The list is empty between the two changes, so `startingKeyBefore` answers null for the second, and the fresh line is in `Key.DEFAULT`, whatever key the song was in. In a longer song, the line promoted to index 0 keeps its own key, or else takes the key it inherited, which is the key the deleted line ended in.

### Members with one production reader

- `Song.isModifying` (`:806`): `PreviewOverlayRegistry.previewTypeDidChange`.
- `Song.isMutationTrackingSuspended` (`:810`): `EditModeManager.replacePreviewElement`.
- `InheritanceChain.stop`: `KeyInheritance.propagateInheritedKeys`. Nothing in production reads `Stop.ownKey`; `InheritanceChainTest` compares it.

`Song.withoutMutationTracking` (`:834`) is public. Its production callers are `Song`'s constructor and `ProvisionalInsertion`, both in `dom`. Many tests in other packages use it to build a song.

### Production surface that only tests use

- `Song.withoutMutationTrackingResult` (`:838`): `EndingTest`, `SpanFactory`, `HairpinEndpointsTest` and the song mock. `EditSession` uses its own method internally.
- `Song.setActiveScript`: `MissingLyricCheckTest`.
- `SongStart.leadingBar`: `SongStartTest`. Two Javadoc invariants name it.

### Methods whose callers rely on a promise the design cannot enforce

| Member | Production callers |
|---|---|
| `Song.withModification`, `edit`, `editForResult`, `whenAccepted` | The edit paths in `ui` |
| `Song.applyChange` | `Line.applyChange`, `Song`'s own setters, `DocumentFontManager.setFonts` |
| `Song.insertEmptyLine`, `deleteLine`, `addLine`, `removeLine` | `ScoreViewController`, the two readers, `Replay` |
| `Song.isTerminal`, `isTerminalOfItsSong`, `canReplaceTerminal`, `replaceTerminal` | `Line`, `PreviewElementManager`, `PreviewElementInserter`, `ElementTypeAction`, `FinalDoubleBarlineAction`, `SelectionCoordinator`, `HorizontalSpacingCalculator`, `LayoutHitTester` |
| `Song.replay` through `MutationReplayer.undoBatch` and `redoBatch` | `UndoController`, `EditSession.refuse` |
| `KeyInheritance.inheritanceFrom` | `KeyChangeStranding`, `KeyEditFitCalculator`, `keyMoveReach`, `propagateInheritedKeys` |
| `KeyInheritance.keyMoveReach` | `ScoreViewController.keyMoveReach` |
| `RepeatSections.of` and its queries | `EndingSectionRule`, `Ending`, `PendingEnding`, `SpanLoadPass`, `TempoMap`, `PasteSpanReconciliation`, `MidiSequenceBuilder`, `BalancedRepeatsCheck` |
| `SongStart.removeLeadingBars` | `LeadingBarLoadPass`, `SongStartRule` |
| `ProvisionalInsertion.soundsPitchOfNextNote`, `soundsPitchOfHostToInsert`, `commit`, `abort` | `GraceModeManager` |
| `SongAttribution.normalizePlace`, `normalizePerson`, `resolveLyricist`; `SongMetadata.normalizeTitle`, `normalizeSubtitle` | The record constructors and the song settings tabs |
| `SongMetadata.titleFromLyrics` | `SongSettingsTitleTab.takeTitleFromLyrics`. No test. |
| `AttributionFormatter.lines` | `TextBlock.forAttribution`, `SongSettingsAttributionTab.buildPreviewState`. No test. |
| `Song.getLyricsText` | `SongSettingsController.read`. No test. |

### Guides

`guides/subsystems/undo.md`, `change-report.md`, `key-changes.md`, `lint.md`, `lyrics.md` and `span-invalidation.md`, and `guides/conventions/lifecycle.md` and `messages.md`. No guide covers the song as a whole, its credits, or its terminal.

### Tests

"Cases" counts parameterized case rows, and is approximate.

| Class | Tests | Cases | Subject |
|---|---|---|---|
| `EditRefusalTest` | 5 | 6 | `edit`, `editForResult`, `whenAccepted` |
| `ModificationSessionTest` | 4 | – | The gate on the rules, through the tie rule |
| `ProvisionalInsertionTest` | 2 | 5 | Both exits, and the pitch of a host |
| `RepeatSectionsTest` | 2 | 30 | The whole model |
| `SamePitchRuleTest` | 1 | 3 | The rule and its undo |
| `SongAccidentalWalkTest` | 1 | 15 | `Song.applyChange` runs the chain walk |
| `SongAttributionTest` | 5 | 17 | The normalizers |
| `SongMetadataTest` | 6 | 11 | The normalizers and the constructor |
| `SongStartRuleTest` | 1 | – | The rule and its undo |
| `SongStartTest` | 1 | – | `leadingBar` on an empty song |
| `InheritanceChainTest` | 2 | 7 | `inheritanceFrom`, `keyMoveReach` |
| `InheritedKeyPropagationTest` | 1 | 10 | The key invariant after an edit |

These classes belong to other rows, but they also test members of the target: `LineDeletionTest` (`deleteLine`, `removeLine`), `LineTest` (the terminal stays last), `ChangeReportResolutionTest` (`ChangeLines` to `LineRange`), `ChangeReportDeliveryTest` and `SongLoadTest`.

## What needs deciding

### Summary

`Song` is the entry point of the model, and it stays that. Today it also holds work that belongs to other owners: a linter, a bus subscription, a mirror of the undo state, a process-global default, a drawn element, and forwards to its own collaborators. The proposal gives each of those one owner.

**Boundaries and ownership.**

- `dom` stops reading `undo`, `lifecycle` and `lint`. `message` and `font` stay.
- The song holds no state that the view owns, and takes no message from the bus.
- A line reaches the recording session, the line list, the key inheritance and the terminal through its song. Items 7 to 9 state the form.

**What varies.**

| Axis | Type | Members |
|---|---|---|
| What a change leaves behind | `ModificationSession`, sealed | `EditSession`, `LoadSession` (item 9) |
| A rule judged once for each edit | `ModificationRule` | `SamePitchRule`, `SongStartRule`, `TieRule`, `EndingSectionRule` |
| How much of a date is known | `PartialDate`, sealed | four members (item 13) |
| Whether the song kept an edit | `EditOutcome`, `EditAnswer` | accepted, refused |
| Which bar ends the song | `TerminalType`, a new enum | two values (item 12) |

One more type is new, and nothing varies in it. `DeliveredEdit` is one edit that the song kept, with its undo and its redo (item 9).

**What is deliberately not abstracted.**

- No interface between `Line` and `Song` (item 7). `Song` is the one implementor in production.
- No type for "a line that is in no song". A draft and a line that a `LineDeletion` holds are both a `Line`. `Song.indexOfLine` answers the one honest partial question.
- No hierarchy over the header values of a song. `MetadataField`, `LayoutField` and `LyricsField` belong to row 13.
- `EditOutcome` and `EditAnswer` stay two types. An `EditAnswer` with no value would need a null in `Accepted.value`.
- `ChangeLines` and `LineRange` stay two types. They are one place at two times: `Line` objects before the report is built, and indices after it, because a finished report holds no model object.

**Types that stay as they are.** `IndexedList`, `RepeatSections`, `ChangeHeading`, `AttributionLine`, `SamePitchRule`, `SongStartRule`, `EditOutcome`, `EditAnswer`, `ChangeLines` and `NestingCounter` each hold one concept. Items 10 and 8 change a signature of the rules and of the counter, and nothing else.

**The forks.** No item is a choice between structures. Each item states one structure, and the con that rules out each other one. Items 6, 11, 13, 14, 15 and 16 each hold a question that only you can answer.

```mermaid
classDiagram
    class Song {
        header values
        lines
    }
    class ModificationSession {
        <<sealed>>
        recording mode
    }
    class EditSession
    class LoadSession
    class KeyInheritance
    class TerminalMaintainer {
        auto-maintenance scope
    }
    class TerminalType {
        <<enum>>
    }
    class Line
    class SongMetadata {
        number, title, subtitle
        unofficialTranslation
    }
    class SongAttribution
    class PartialDate {
        <<sealed>>
    }
    class DeliveredEdit {
        undo()
        redo()
    }
    class MutationReplayer
    class ModificationRule {
        <<interface>>
    }
    class SongLoad
    class UndoController
    class Linter
    class ScoreView

    Song *-- ModificationSession
    Song *-- KeyInheritance
    Song *-- TerminalMaintainer
    Song *-- "1..*" Line
    Song *-- SongMetadata
    SongMetadata *-- SongAttribution
    SongAttribution *-- PartialDate
    ModificationSession <|-- EditSession
    ModificationSession <|-- LoadSession
    EditSession ..> ModificationRule : runs
    EditSession ..> DeliveredEdit : builds
    EditSession ..> MutationReplayer : runs in replay mode
    DeliveredEdit --> EditSession : replays through
    TerminalMaintainer ..> TerminalType
    Line --> Song
    SongLoad ..> LoadSession : owns the report
    SongLoad ..> Song : builds
    UndoController o-- DeliveredEdit
    ScoreView --> Song
    ScoreView *-- Linter
    Linter ..> Song : reads
```

`Linter` points at the song, and `UndoController` holds the edits that the song delivered. The song points at neither.

### Where each uncarried invariant goes

The numbers are those of _Invariants that no type carries_ in the inventory.

| Invariant | Owner | Item |
|---|---|---|
| 1. Recording mode in five booleans | `ModificationSession`; the auto-maintenance scope goes to `TerminalMaintainer` | 8 |
| 2. An open edit stored twice | `EditSession.OpenEdit` holds its own depth | 8 |
| 3. Two nesting mechanisms | `NestingCounter` is the one mechanism | 8 |
| 4. Three operations that one subclass refuses | `LoadSession` for the end of a load, `DeliveredEdit` for a replay | 9 |
| 5. Two routes to one report | `Song.report` is the one route | 10 |
| 6. A provisional insertion ends once | `ProvisionalInsertion`, which holds a `NoteElement` | 20 |
| 7. A placed draft still hands out its line | The line list of the song: `Song.contains` | 20 |
| 8. A terminal type is any `ElementType` | `TerminalType` | 12 |
| 9. Month and day are two `int`s | `java.time` types inside `PartialDate` | 13 |
| 10. The year is a free `String` | `PartialDate` | 13 |
| 11. `SongMetadata` repeats `SongAttribution` | `SongMetadata` holds a `SongAttribution` | 14 |
| 12. `LineRange` is unchecked | `ChangeReport.Builder`, its one producer | 19 |
| 13. `RecordedChange` takes any heading with any text | `RecordedChange` | 19 |
| 14. `Attribution` refuses the X offset | No element: `Song` holds the offset, `DecorationLayouts` the layout | 15 |
| 15. The translation credit is derived twice | `SongMetadata` | 14 |

### 1. Dead members

**Decision:** Approved as written.

Delete these. Each has no caller, or no producer.

- `Song.LANGUAGE`, `Song.language` and `getLanguage()` (`dom/Song.java:69`, `:150`, `:307`).
- `Song.formatVersion`, its getter and setter (`:189`, `:515`, `:1047`), and the write in `SongIO.DocumentReader.finishBuild`.
- `Song.hasBeenDynamicallyLaidOut`, its getter and setter (`:183`, `:511`, `:1043`), and the write in `finishBuild`.
- `Song.getLineWidthPx()` (`:507`) and `Song.currentTerminalType()` (`:794`).
- `Song.layoutDidChange` (`:1056`) and the class `LayoutDidChangeNotification`.

### 2. The song takes no message from the bus

**Decision:** Approved as written.

`Song` subscribes for three handlers (`dom/Song.java:236`, `:257`, `:1051`, `:1056`). One is dead and one repeats a call that its only poster already made.

The third is a design flaw. `SongMetadataDidChangeNotification` names no song, so each `Song` that is not disposed takes the metadata of the dialog (`dom/Song.java:1052`). The application has no second such song, only because `ScoreView.openFile`, `ScoreView.setSong` and `SongLoad.run` each dispose one. The poster, `SongSettingsController.commit`, holds the song and is already inside `edit(...)` (`ui/dialog/SongSettingsController.java:103`).

The correct structure:

- `SongSettingsController.commit` calls `song.setMetadata(values.metadata())`.
- Delete `SongMetadataDidChangeNotification`, `Song.metadataDidChange`, `Song.documentWasSaved`, `Song.postWithModification` (`:955`) and the two `postWithModification` methods of the sessions.
- Delete `Song.subscription`, `implements Disposable` and `dispose()`. Delete the `dispose()` calls in `SongLoad.run`, `ScoreView.openFile`, `ScoreView.setSong` and `SongSettingsControllerTest`.

A bus message is the wrong carrier here, because the sender has the receiver in its hand. That rules out a message that names its song.

**Planned work.** Phase 1 of `plans/bindings-outside-dialogs.md` gives `Song` a `Bindings` that `Song.dispose()` ends. That plan then adds `Disposable` back, for a reason that exists at that time. Item 3 takes the modified flag off the song, so that `Bindings` does not carry it.

Item 9 depends on this item: one of the three refused operations goes here.

### 3. One owner for the modified flag

**Decision:** Approved as written.

`Song.modified` (`dom/Song.java:191`) has five writers. `UndoController.recomputeModified` derives the value from the undo stack and the clean step, and it writes last after an edit, an undo, a redo, a save and a load. The other four writes are overwritten or repeat it.

The correct structure:

- `UndoController.isModified()` derives the answer from `cleanStep`, `cleanValid` and the undo stack. It is static, as `canUndo` is.
- `Song` has no flag, no getter and no setter. Delete all five writes.
- `MainFrame.showSaveDialog`, `MainFrame.updateTitle` and `RevertToSavedAction` ask `UndoController`.
- `MainFrame.writeSong` tells `UndoController` about the save with a direct call, before it posts `DocumentWasSavedNotification`. `UndoController.documentWasSaved` is deleted. So `RevertToSavedAction.documentWasSaved` and `MainFrame.documentWasSaved` always read the new answer.

A flag on `Song` that only `UndoController` writes is ruled out. It is a stored copy of a value that `UndoController` can derive at any time, and `Song.setModified` stays public for a writer in another package.

**Planned work.** Phase 2 of the bindings plan publishes `song.modified()` for `MainFrame.updateTitle`. It then publishes the value from `UndoController`.

### 4. The view owns the linter

**Decision:** Approved as written. Item 16 gives the active script to the view, so `Linter.getReport` also lints again when the script is not the script of its last report.

`Song` builds its `Linter` (`dom/Song.java:209`) and `Linter` reads the `Song`, so `dom` and `lint` depend on each other. The lint runs in the constructor of `LintingNotification` (`message/notification/LintingNotification.java:39`). `EditSession.deliver` builds a `SongDidChangeNotification`, which is one, so an edit in `dom` starts the lint.

The correct structure: the report is computed when a reader asks for it, and no message starts a lint.

- `ScoreView` holds one `Linter` for its song, and builds a new one in `setSong`. A `Linter` lints when it is built, so it always holds a report.
- `Song` states its revision: the count of the edits that it delivered. `EditSession.deliver` advances it before the follow-ups run. A refused edit and a change under a suspension do not advance it.
- `Linter.getReport` lints again when the revision of the song is not the revision of its last report.
- The constructor of `LintingNotification` only stores the song. `Song.linter` and `getLinter()` are deleted.
- `UIAction`, `LineComponent`, `LineSelectionHandler`, `LineRenderer` and `Output` read the report from the view. `ReportRows.of` takes the report as a parameter.
- The second rule of `guides/subsystems/lint.md` says that the song lints only when a `LintingNotification` is built. That is then false, so the rule is rewritten.

One result changes. A follow-up of an edit (`Song.whenAccepted`) reads the report of the song after the edit. Today it reads the report from before it.

Two other structures are ruled out:

- **The song keeps the linter.** `dom` still imports `lint`, while `lint` walks the song.
- **The view lints in a message handler.** The lint must then run before each handler that reads the report, and only a handler priority orders them. A handler with a higher priority reads the old report, and nothing refuses it.

Item 16 touches this item. `MissingLyricCheck` reads the active script, and a change of the script is not an edit. If the view owns the script, the linter also compares the script.

### 5. `dom` does not read the pending name of `UndoController`

**Decision:** Approved as written.

`EditSession.beginModification` reads the static `UndoController.getPendingOpName()` when a bracket has no label (`dom/EditSession.java:153`). `UndoController` is also the one production reader of `SongDidChangeNotification.getOpName()`. So a value goes from `undo` into `dom` and back.

The correct structure:

- `OpenEdit.opName` and `SongDidChangeNotification` hold only the label that the caller of the bracket gave. Null means "no label was given".
- `UndoController.songDidChange` resolves the name: the label, else its own pending name, else the name of the dominant record.
- The Javadoc of `Song.edit` and `Song.editForResult` no longer names `UndoController`.

The name does not change. `setPendingOpName` has one caller, `withPendingOpNameResult`, which restores the earlier name in a `finally`. A bracket also closes in the stack frame that opened it, and `MessageCenter.post` delivers before it returns. So the pending name when the notification arrives is the name at the open of the outermost bracket.

This is the only structure that removes the dependency. A resolver that `dom` receives as a parameter keeps the round trip.

### 6. The default line width is a constructor parameter

**Decision:** Approved, and this pass makes the change. Issue 632 (`specs/184b-page-setup.md`) keeps the constructor parameter and the route through the load, and changes the parameter from a width to a page setup.

`Song.defaultLineWidthProvider` is a static that `setDefaultLineWidthProvider` replaces (`dom/Song.java:126`–`:130`). Each song reads it once, at construction (`:167`).

<span id="rd-c1">The correct structure:</span>

- `new Song(Ss lineWidth)`. `ScoreView`, `MainFrame.initContent` and `MainFrame.handleNewFile` pass `PageModel.getDefaultLineWidthSs()`.
- A load takes the width too, because a legacy file states none. The width goes from `ScoreView.openFile` through `SongFileLoader.load`, the reader and `SongLoad.run` to `Song.newInLoad`. The MusicXML writer always writes the page width, so a `.musicxml` file replaces the default.
- Delete the static and its setter. `FALLBACK_LINE_WIDTH_SS` then has one reader, the guard in `HeaderBuilder.lineWidthSs` against a width that is not positive. Both are for step 3.

A scope and a setter are ruled out, because both keep a global that only a constructor reads. Every caller that builds a song can give the width.

**Planned work.** `specs/184b-page-setup.md` replaces the stored width with a page setup. The parameter then becomes the page setup of a new document. Does this pass make the change now, or does it leave the static to spec 184b?

### 7. What a line holds of its song

**Decision:** Approved as written.

`Line` holds a concrete `Song` (`dom/Line.java:75`) and calls ten of its members. Three of them, the `checkTerminalPolicyFor…` methods, are public on `Song` only for `Line` (`dom/Song.java:782`–`:792`). `UnitTest.minimalSongMock()` mocks the whole class.

A line needs four things, and each has an owner already:

| Need | Members today | Owner |
|---|---|---|
| Its place and its neighbors | `indexOfLine`, `lineCount`, `getLine` | The line list of the song |
| Recording | `applyChange`, `isReplaying`, and `report` for `Span` | `ModificationSession` |
| The key it inherits | `keyInheritance().inheritedKeyOf` | `KeyInheritance` |
| The terminal | `isTerminal`, the three checks | `TerminalMaintainer` |

The correct structure adds no interface between a line and its song:

- `Line` keeps its `Song`, and asks the owners through it: a new package-private `terminal()`, the session's questions of item 8, and `keyInheritance()`. The last one stays public, because `ScoreViewController.keyMoveReach` and `KeyEditFitCalculator` call it.
- Delete the three public `checkTerminalPolicyFor…` forwards.
- `Line.nextLine` and `previousLine` keep reading the line list through `indexOfLine`, `lineCount` and `getLine`.
- `Line.getSong()` stays public. The production callers in `ui` and `layout` use it for `edit`, `whenAccepted`, `report`, the line width and the active script.

Two other structures are ruled out:

- **A split of** `Song` **into the document and a** `SongLines`**.** Recording runs through both halves. `Line.applyChange`, `Line.untieAnchorBefore`, `LineSpans.sweep`, `Span.addTo` and `Span.removeReported` each reach the session, so `SongLines` holds a reference back to its `Song`. `Song.applyChange` (`dom/Song.java:986`–`:1007`) records, then repairs the keys and runs the chain walk, so it spans both types. `TempoMap.of` reads the tempo and the lines, so it still takes the `Song`.
- **A package-private interface that** `Song` **implements.** Its one other implementor is a test double, so it is production surface for tests. It must also declare `song()` for the callers of `Line.getSong()`, so a test double must still answer a `Song`.

This item depends on items 8, 9 and 11. They decide which questions a line asks of the session and of `KeyInheritance`. What replaces `minimalSongMock` is for step 5.

### 8. The session owns the recording mode

**Decision:** Approved as written.

Five booleans state the mode (`isModifying`, `isMutationTrackingSuspended`, `isReplaying`, `enforcesEditInvariants`, `isInAutoMaintenance`). Four sites combine them by hand: `dom/Song.java:686`, `:719`, `:993` and `dom/TerminalMaintainer.java:175`.

The model asks three questions about the mode:

| Question | Consumers |
| --- | --- |
| Does the song hold its invariants now? The answer is no in a load and in a suspension. | `Song.addLine(LineDraft)`, `KeyInheritance.repairLineZeroKey` |
| Does the song make repairs and record them? The answer is also no in a replay. | `Song.addLine(int, Line)`, `Song.removeLine`, `Song.applyChange`, `TerminalMaintainer.isPolicyBypassed` |
| Is a replay in progress? | `Line.untieAnchorBefore`, `LineSpans.sweep`, `Span.addTo` |

`repairLineZeroKey` must stay with the first question, because it must also run in a replay. It removes the entry of line 0 from `inheritedKeys`, and no record holds that entry. If the entry stays, a redo gives line 0 a key that equals the entry, and `Line.setKey` changes that key to null.

The correct structure:

- `ModificationSession` answers each of the three questions, and a consumer combines nothing. The names and the form of the answers are for step 3.
- The auto-maintenance scope moves from `Song` (`dom/Song.java:203`) into `TerminalMaintainer`. Every guarded `Line` change inside the two scopes of `Song.addLine` and `Song.removeLine` is made by `TerminalMaintainer.maintainOnLastLineChange` (`dom/TerminalMaintainer.java:72`, `:78`, `:95`, `:99`). `isPolicyBypassed` is its one reader. Delete `Song.isInAutoMaintenance`.
- `EditSession.OpenEdit` holds the depth of its bracket. `modificationDepth` goes, so nothing can disagree with `openEdit` (`dom/EditSession.java:59`, `:74`).
- `suspensionDepth` (`:65`) becomes a `NestingCounter`, as `replayMode` is. Delete `withoutMutationTrackingResult` from `Song` and from the sessions, because only tests call it. `NestingCounter` then needs no form that answers a value.
- `Song.isModifying` and `Song.isMutationTrackingSuspended` each have one reader, in `ui`. Both stay, because `PreviewOverlayRegistry.previewTypeDidChange` and `EditModeManager.replacePreviewElement` ask a question about the session that has no other form.

A mode object outside the session would be a second holder of what the session's own counters state. That rules it out.

### 9. No session refuses an operation

**Decision:** Approved as written. With item 17, `undo()` and `redo()` take no `FontTarget`.

`ModificationSession` declares `replay`, `postWithModification` and `endLoad`, and each throws in the subclass that lacks it (`dom/ModificationSession.java:79`, `:105`, `:120`). Item 2 deletes `postWithModification`.

The other two have one cause: the caller holds a `Song`, and a `Song` does not say which session it has. The correct structure gives each caller an object that exists only where the operation does.

- **The end of a load.** `Song.newInLoad` answers the `LoadSession` of the new song, and `SongLoad.run` holds it. The `LoadSession` answers its song and, at the end, its report. `Song.endLoad()` becomes `Song.openForEditing()`, which installs the `EditSession` and answers nothing.
- **A replay.** `DeliveredEdit`, a new type in `dom`, is one edit that the song kept: its mutations, with `undo()` and `redo()`. Only `EditSession.deliver` builds one. `SongDidChangeNotification` carries it, and `UndoController` keeps it in its step and calls it.
- `replay` and `endLoad` leave `ModificationSession`, and `Song.replay` is deleted.

`MutationReplayer.undoBatch` requires the song that the batch was recorded against. That is then true by construction. That the steps are replayed in order stays a precondition.

In production, only two places replay a batch. `UndoController` replays a batch that `EditSession.deliver` posted, and `EditSession.refuse` reverses its own open batch. `ModificationSessionTest` replays a part of a batch, which the new type does not permit: for step 5.

Three other structures are ruled out:

- **An entry on the song**, such as `Song.undo`, or `Song.replay` as today. It needs an arm for `LoadSession`, and that arm can only throw.
- **One session class, with a load as one of its modes.** A replay inside a load becomes a state that the type can express, and each operation branches on the load.
- **A separate type for a song in a load.** `Line` holds its `Song` (item 7), and the lines that a reader builds are the lines of the edited song.

This item uses item 17. If the document fonts stay in the view, `undo()` and `redo()` each take a `FontTarget`.

### 10. A rule has one route to the report

**Decision:** Approved as written.

`ModificationRule.apply` receives a `ChangeReport.Builder` (`dom/ModificationRule.java:38`), and `Song.report` writes to the same builder. `TieRule.judge` uses both in one method (`dom/TieRule.java:102`, `:106`).

The correct structure: `ModificationRule.apply(Song song, List<Mutation> batch)`. `ModificationRules.apply` loses the parameter too. `SamePitchRule` and `TieRule` call `song.report`.

The other direction is ruled out. `Span.removeReported` is also called by `LineSpans.sweep` and `LineSpans.removeOverlappingSameKind`, which run inside the `Line` primitives of every edit. `SongStart.removeLeadingBars` is also called by `LeadingBarLoadPass`. `FragmentPaste`, `PreviewElementInserter` and `ScoreViewController` report from `ui`. None of them has a builder, so they can only use the song.

### 11. The key of line 0 after a line is removed

**Decision:** Approved, with both questions answered for the case where the sole line of a song is deleted. `Song.removeLine` installs a final double barline on the fresh line, also when the deleted line ended in a right repeat. The fresh line takes the key that the deleted line held at its start, which is `getKey()` of line 0, and a key change later in the deleted line has no effect on it. Today's `Key.DEFAULT` is a defect.

**Defect.** `Song.removeLine` (`dom/Song.java:705`–`:727`) removes the sole line and then adds a fresh line in a second change. The list is empty between the two. `KeyInheritance.startingKeyBefore` then answers null (`dom/KeyInheritance.java:78`), and `repairLineZeroKey` gives the fresh line `Key.DEFAULT` (`:262`). The song loses its key, although the Javadoc of `startingKeyBefore` says that the key the song started in tells what the new first line establishes.

The cause is the empty list, and a value that `Song.applyChange` carries by hand from before each change to after it (`dom/Song.java:987`, `:991`).

The correct structure:

- `Song.removeLine` on the sole line first adds the fresh line after it, and then removes the old line. An edited song is never empty. The undo of the batch is never empty either.
- The key of line 0 is then derivable after the change in every case. After an insertion at index 0, the old first line is at index 1 and has its own key. After a deletion at index 0, the promoted line has its own key or an inherited key.
- Delete `KeyInheritance.startingKeyBefore` and the parameter of `maintainInvariant`. `Song.applyChange` carries nothing.
- Only a suspension can still empty a song. A line that an edit then adds to the empty song takes `Key.DEFAULT`, as it does today.

A stored "starting key" in `KeyInheritance` would also fix the defect. It is ruled out, because it is a second storage of the key that line 0 holds.

**Two questions about music.** The new order changes two results for the sole line.

The terminal: `maintainOnLastLineChange` moves the terminal type of the old last line to the new one (`dom/TerminalMaintainer.java:67`–`:72`, `:236`). So a sole line that ends in a right repeat leaves a fresh line with a right repeat. Today the fresh line always gets a final double barline. When a longer song loses its last line, the new last line also gets a final double barline, unless it already ends in a right repeat. <span id="rd-c2">Which is right for the sole line?</span> For the final double barline, `Song.removeLine` installs it on the fresh line by name.

The key: with this order, the fresh line takes the key that the deleted line ended in. A longer song already does that for the line it promotes. <span id="rd-c3">Which key must the fresh line take?</span>

- **The key that the deleted line ended in.** The new order gives it.
- **The key that the song started in.** The fresh line gets the running key of the old line before it is placed.
- **The default key, because the song starts again.** That is the result today, so it is then not a defect. The fresh line gets `Key.DEFAULT` by name.

### 12. A type for the bar that ends the song

**Decision:** Approved as written.

`newTerminalElement`, `terminalElementReplacing`, `replaceTerminal` and `canReplaceTerminal` each test `isValidSongTerminal()` on an `ElementType`, for a set of two values (`dom/TerminalMaintainer.java:56`, `:193`, `:197`).

The correct structure: an enum `TerminalType` with `FINAL_DOUBLE_BARLINE` and `REPEAT_RIGHT`. Each value knows its `ElementType`. `TerminalMaintainer` takes and answers a `TerminalType`.

`TerminalType` is the one statement of the set. An `ElementType` answers its `TerminalType`, or that it has none, and `ElementType.isValidSongTerminal()` is deleted. Its other callers ask the new question: `TerminalMaintainer.isTerminal`, `installAfterParsing` and the replacement check, `LayoutEngine.positionTerminalFlushRight`, and `ElementTypeAction.terminalType` and `admit`.

Three callers pass an `ElementType`: `PreviewElementManager.isPositionBlockedByTerminal` and `PreviewElementInserter.handleClick` pass the type of the preview element, which can be any type, and `ElementTypeAction.replaceTerminalIfSelected` passes its own. Each converts once, and an `ElementType` that is no terminal gives no `TerminalType`. That conversion replaces the validity half of `canReplaceTerminal`. Its form is for step 3.

A validated wrapper is ruled out, because the set is closed and has two members.

`TerminalMaintainer` becomes package-private. No code outside `dom` names it.

### 13. The parts of a date

**Decision:** Approved, with the "No" answer: a year always has four digits.

- `YearOnly` holds a `java.time.Year`, `MonthOfYear` a `java.time.YearMonth`, and `YearMonthDay` a `java.time.LocalDate`. A month needs a year, and a day needs a month. No `PartialDate` holds 31 February.
- A file with a day after the last day of the month gives that last day. A file with a day of 0 or less gives the year and the month.
- A load reports a date that it drops, a date of which it keeps a part, and a date whose day it changes. This holds for the legacy reader and for the MusicXML reader.
- The composer decides the range of the year of the music, and the lyricist decides the range of the year of the words. The range is 1940 to 2007 for Sri Chinmoy, and any four-digit year for anyone else. A blank composer is Sri Chinmoy, and a blank lyricist is the composer. A type in `dom` states this rule once, and the two readers and the song settings dialog ask it.
- When a composer or a lyricist becomes Sri Chinmoy and the year of that person's date is then out of range, the dialog warns the user and clears the year, the month and the day of that date. The warning says that the date was cleared. The same holds when a blank lyricist takes the composer. OK and Enter in the name field show the warning and leave the dialog open.
- A typed year that is out of range keeps the warning and the focus rule of `NumericRangeVerifier`, with the range of the person.
- A load drops a date whose year is out of the range of its person, and reports it. This holds for the legacy reader and for the MusicXML reader. The legacy reader reads no person, so Sri Chinmoy decides the range of its date.

A month and a day are two `int`s, and `0` means "absent" (`dom/PartialDate.java:47`). 31 February is accepted. `AttributionFormatter.MONTH_KEYS` (`dom/AttributionFormatter.java:40`) and `SongSettingsDateInputRow.MonthChoice` each map a month number to its name. `PartialDate` and `DateUtils` import each other.

**Defect.** `PartialDate.isoDate` states that `DateUtils.parseIsoDate` is its inverse (`dom/PartialDate.java:39`). The parser accepts a year of four digits only (`util/DateUtils.java:37`). `SongIO.DocumentReader.parseLegacyDateLine` gives a year of any text. Such a year is written to the file and is read back as no date.

<span id="rd-c4">The correct structure, in every case</span>:

- The month is a `java.time.Month`. One map from `Month` to its string key replaces `MONTH_KEYS` and the twelve month constants of `MonthChoice`. The "no month" choice of the dialog stays in the dialog.
- `PartialDate.of` takes no `0`. A caller that has no month builds the member that has no month.
- The conversion of ISO text moves to `FileDate`. `DateUtils` holds nothing else and is deleted, so the cycle goes.
- The song settings dialog offers the days 1 to 31 for every month (`ui/dialog/SongSettingsDateInputRow.java:63`), so a user can choose 31 February. The new types refuse that date, so the list of days must follow the month and the year. What happens to a chosen day that a new month does not have is for step 3.

**A question about the domain.** Can the year of a song be anything other than four digits, for example "1970s" or "c. 1975"?

- **No.** `YearOnly` holds a `java.time.Year`, `MonthOfYear` holds a `java.time.YearMonth`, and `YearMonthDay` holds a `java.time.LocalDate`, which refuses 31 February. The legacy reader converts at the file. A year that it cannot convert gives no date, and the load reports it with a new `ChangeHeading`. `isoDate` writes the year with four digits.
- **Yes.** The year is a wrapper type over the text. The ISO form cannot carry it, so the MusicXML writer and reader need a second form for such a year. The day is then checked against the month only.

### 14. `SongMetadata` holds a `SongAttribution`

**Decision:** Approved as written. `SongAttribution` takes the name `Attribution`, after item 15 deletes the element class of that name.

`SongMetadata` has 11 components, and seven repeat `SongAttribution` (`dom/SongMetadata.java:35`–`:47`, `dom/SongAttribution.java:34`–`:42`). The constructor builds a `SongAttribution` to normalize them and `attribution()` builds another (`dom/SongMetadata.java:62`, `:71`). `Song` adds eleven getters that forward to the record, and `getNumberedTitle`, which joins two of its values (`dom/Song.java:272`–`:400`).

The correct structure:

- `SongMetadata(number, title, subtitle, SongAttribution attribution, unofficialTranslation)`. The four positional call sites build the `SongAttribution` first. How the three adjacent strings are kept apart is for step 3.
- Delete the eleven forwards on `Song`. `HeaderBuilder` and the other readers call `song.getMetadata()`. `getNumberedTitle` and the static `numberedTitle` move to `SongMetadata`, which holds the number and the title.
- `LyricsSource` becomes a top-level type in `dom`. `SRI_CHINMOY` moves to `SongAttribution`. `Script` becomes a top-level type in `dom`. The two credit records then do not depend on `Song`.
- `SongMetadata` owns the rule for the translation credit. The rule also needs to know whether the song has a translation, which `SongMetadata` does not hold, so the caller states it. `Song.showTranslation` (`:390`) and `SongSettingsAttributionTab.buildPreviewState` both ask it. The form is for step 3.
- `AttributionFormatter` and `SongStart` have no instance and are not types of the design. Their operations go to the types whose values they read: for step 3.

Two parallel records are ruled out, because the repeat is what lets them disagree.

**Names.** After item 15, no drawn element is named `Attribution`. `SongAttribution` can then take the name `Attribution`, beside `AttributionLine`. <span id="rd-c5">Do you want that rename</span>?

### 15. The attribution block is not a `LineElement`

**Decision:** Approved. No drag of the block is planned, so the setter of the offset records nothing.

`Attribution` extends `LineElement` and refuses the X offset, while the inherited setter still stores one (`dom/Attribution.java:29`–`:38`). The song holds one instance as an identity and a Y offset (`dom/Song.java:160`). No edit changes the offset.

The correct structure, as pass 11 made for the tempo mark of the song:

- Delete the class `Attribution`. `Song` holds the Y offset of the attribution block as a value. `HeaderMapper` writes it in a load and `HeaderBuilder` reads it.
- `DecorationLayouts` holds the layout of the block in a field of its own, beside `songTempoMark`. `SystemStacker.stackAttribution` fills it, `AttributionRenderer` and `HitRegionBuilder.addAttribution` read it, and `VerticalStackingCalculator` reads the offset from the song.
- `DecorationLayouts.Builder.applyUserOffsets` moves each keyed layout by the offset of its element (`layout/DecorationLayouts.java:209`). It does not see a field, so it must also move the attribution block by the song's Y offset. The song tempo mark has no offset, so its field needs no move.
- `VerticalStackingCalculator.calculateContentAboveStaffSs` reads the moved layout from the field.
- `ATTRIBUTION_MARGIN_BOTTOM_SS` and `ATTRIBUTION_RIGHT_MARGIN_SS` move to `engraving`.
- The Javadoc of `LineElement` no longer names the attribution.

An override that also refuses the setter is ruled out. The type would still promise an X offset that it does not have.

**A question about planned work.** The block has a hit region (`HitRegionBuilder.addAttribution`), but no edit moves it, and only a file gives it an offset. <span id="rd-c6">Is a vertical drag of the block planned</span>? If it is, the setter of the offset records a mutation. If it is not, the setter records nothing.

### 16. State of the song that no edit changes

**Decision:** Approved, with these answers:

- `setLineWidthSs`: this pass makes the change. It becomes a load-time write that records nothing.
- `footnotes`: an editor is planned. Keep the setter, its record and `MetadataField.FOOTNOTES`.
- `rowHeightAdjustmentSs`: an editor is planned. Keep the field, the file value, the setter and its record. `LayoutChange` stays, and `LayoutField` keeps the one value `ROW_HEIGHT_ADJUSTMENT_SS`.
- `activeScript`: a control that changes the script is planned. The view owns the active script, as the "Yes" answer states.

Six setters record a mutation that no edit makes (`dom/Song.java:560`–`:604`). One field holds state of the view (`:177`).

- **The three lyric texts.** `TODOS.md` plans their editor. Keep the setters and `LyricsChange`.
- `setLineWidthSs`**.** Spec 184b deletes it. Until then, the width is written only in a load and at construction. The correct structure is a load-time write that records nothing, as `setDefaultRestLengthSs` is. Delete `LayoutField.LINE_WIDTH_SS` and its arm in `MutationReplayer`. `ScoreView.updatePageLayout` then writes nothing and needs no width, so its two callers call `relayoutPage`. <span id="rd-c7">Does this pass make the change now, or does it leave the setter to spec 184b</span>?
- `footnotes`**.** `FootnotesComponent` draws them, and the MusicXML writer saves them. <span id="rd-c8">Is an editor for footnotes planned</span>? If not, the setter records nothing, and `MetadataField.FOOTNOTES` goes with its arms in `UndoController.metadataOpNameKey`, `ScoreViewController.invalidateMetadataViews` and `MutationReplayer`.
- `rowHeightAdjustmentSs`**.** No layout code reads it. <span id="rd-c9">Must a file keep the value</span>? If not, delete the field, its reader in `HeaderMapper` and its writer in `HeaderBuilder`. If it must, the setter records nothing. If this pass also makes the change to the line width, `LayoutField` has no value left. `LayoutChange` and `LayoutField` are then deleted, and spec 184b adds them again with its seven fields.
- `activeScript`**.** A comment says that it is state of the session and not of the document (`:175`–`:176`). `setActiveScript` has no production caller, and `ActiveScriptDidChangeNotification` is never posted. <span id="rd-c10">Is a control that changes the shown script planned</span>?
  
  - **Yes.** The view owns the active script. Layout, the lyric editor and `MissingLyricCheck` receive it from the view. `Song.getLyricsText` takes it as a parameter.
  - **No.** Delete the field, the setter, the notification and the two handlers in `ScoreView` and `ReportPanel`. Every reader uses `Script.LATIN`. `guides/concepts/lyrics.md` then loses the term.

### 17. The song does not hold its document fonts

**Decision:** Approved. Document fonts have built-in defaults and no user preference, so the Javadoc of `DocumentFonts.defaultFonts()` (`font/DocumentFonts.java:79`) no longer names preference overrides.

`DocumentFontManager.setFonts` records a `FontChange` into the batch of the song, but the fonts are in the view. So `EditSession.refuse` cannot reverse a font change, and `NO_FONTS` throws (`dom/EditSession.java:51`, `:191`). The rule "never change a font and a speed in one edit" is kept only by `guides/subsystems/undo.md`. `Song.applyChange(DocumentMutation, Runnable)` is public for this one caller (`dom/Song.java:1014`).

The correct structure: `Song` holds its `DocumentFonts`.

- `Song.setFonts` records the `FontChange`.
- <span id="rd-c11">A new song starts with `DocumentFonts.defaultFonts()`, which ignores the user's preferences</span>. `MainFrame.handleNewFile` installs the same fonts today, so _File > New_ does not change.
- The fonts are not a constructor parameter, as the line width of item 6 is. Every new song starts with the same fonts, so no caller has another value to give.
- In a load, the reader sets the fonts on the song. Today `HeaderMapper.map` hands them back and `ScoreView.installDocumentFonts` installs them. Delete `ReaderBuild.fonts()`, the fonts of `SongLoadResult.Success` and the fonts parameter of `SongFileWriter.write`.
- `DocumentFontManager` reads the fonts from the song and keeps what it derives from them. Today `applyFonts` runs inside the mutator. It then runs when the view installs a song, and when the view hears a `FontChange`, before the view lays out the score.
- Delete `FontTarget`, `NO_FONTS`, the `fonts` parameter of `MutationReplayer`, the public `applyChange` overload and the rule in the guide. Delete `undo.ReplayTarget` too. With items 3 and 9, `UndoController` needs neither the song nor its fonts from the view, so `UndoController.initialize` takes no supplier.
- `DocumentFonts` is mutable (`DocumentFonts.setFont`). How the song keeps its own value from a change outside an edit is for step 3.

Fonts that stay in the view are ruled out. The batch of the song then holds a record that the song cannot reverse, so an edit that changes a font and a speed throws `IllegalStateException` from `NO_FONTS` when the song refuses it. No edit changes both today.

**Planned work.** Phase 4 of the bindings plan makes `documentFonts` a property of the view. It is then a property of the song.

### 18. `Replay` and `MutationReplayer` are one concept

**Decision:** Approved as written.

`Replay` (`dom/Replay.java:33`) forwards six calls to package-private members of `Line` and `Song`. `Song.replay` builds it (`dom/Song.java:852`) and `MutationReplayer` is its one user.

What the type gives today: the class Javadoc of `Line` names `Replay` as one of three routes that repair nothing, beside `LineDraft` and `ProvisionalInsertion`. A `Replay` exists only inside `Song.replay`, so the type states that these calls belong to a replay.

What it does not give: both classes are in `dom`, so `MutationReplayer` can call `Line.addElement(int, StaffElement)`, `Line.removeRange`, `Line.setElementStructurally`, `Song.addLine(int, Line)` and `Song.removeLine` with no `Replay`. The type prevents nothing.

`MutationReplayer` is a public class of static methods over a `Song`. `Song.replay` runs any body in replay mode, for any code in `dom`. `EditSession.refuse` calls the static, which comes back into the same session through `Song.replay`.

The correct structure:

- Dissolve `Replay` into `MutationReplayer`, which is then the one type for the replay of a batch. It becomes package-private, and its form is for step 3.
- Only `EditSession` runs it, in replay mode: for a `DeliveredEdit` (item 9) and for the refusal of an edit.
- The Javadoc of `Line` names `MutationReplayer` as the third route.

A `Replay` that prevents the calls is ruled out. It needs `MutationReplayer` in another package than `Line`, and the calls are package-private members of `dom`.

### 19. The types of the change report

**Decision:** Approved as written.

- `RecordedChange` has a public constructor that takes any heading with any text (`dom/RecordedChange.java:33`). `description` is resolved text, and `attachmentRemoved` takes a string key of the same type (`:156`). `RecordedChange` owns which text goes with which heading. The correct structure is one typed reason in place of the two strings, and no public constructor for free text. The form of the reason type, and what the eight outside producers call, is for step 3.
- `LineRange` (`dom/LineRange.java:32`) has one producer, `ChangeReport.Builder.resolve`, which uses `List.indexOf` (`dom/ChangeReport.java:113`). The builder owns the invariant. It asks `Song.indexOfLine`, which is the honest partial question: for step 3.

### 20. For later steps

**Decision:** Approved. Each line goes to the step it names.

Each line names the owner. The mechanism belongs to the step named.

- `ProvisionalInsertion` holds a `NoteElement`, because every producer passes a grace note (`dom/ProvisionalInsertion.java:46`, `:101`–`:103`). The two checks for another element go. That it ends in exactly one of `commit` and `abort`: for step 3.
- `LineDraft.placed` repeats what `Song.contains` answers (`dom/LineDraft.java:33`, `:42`): for step 3.
- `InheritanceChain.Stop.ownKey`, which only a test reads: for step 5.
- The guards of the inventory that no caller can reach, and the clamp in `Song.setDefaultRestLengthSs`: for step 3.
- `Song.mutateMetadata`'s nullable parameters, the nullable parameters of `TerminalMaintainer.maintainOnLastLineChange`, `RepeatSections.OpenSection.opener` and `RecordedChange.where`: for step 3.
- The normalizers of the lyric texts and `Song.getLyricsText`: placement, for step 3.
- `Song.withoutMutationTracking` as a public member, `SongStart.leadingBar` and the two mocks of `Song`: for step 5.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: "Review this decision in light of #632, which will be implemented in the future"
    by: user
    at: "2026-12-13T01:04:10.800Z"
  rd-c2:
    body: If I understand you correctly, and this only applies to the case where the sole line of the song is deleted, then the new first line should end as usual with a final double bar line, because essentially you're starting over.
    by: user
    at: "2026-12-13T01:15:33.555Z"
  rd-c3:
    body: Again, if I understand the case here is that there is a single line in the song which is being deleted and replaced with a new line, then the new line should take the key of the song itself, which is in the song's settings, which may have been changed from the default to something else.
    by: user
    at: "2026-12-13T01:21:29.106Z"
  rd-c4:
    body: Need to discuss this further
    by: user
    at: "2026-12-13T02:12:26.727Z"
  rd-c5:
    body: yes
    by: user
    at: "2026-12-13T02:13:30.685Z"
  rd-c6:
    body: Currently no. I assume if it is added in the future it isn't necessary to make allowance for than now?
    by: user
    at: "2026-12-13T02:14:29.876Z"
  rd-c7:
    body: Recommendation?
    by: user
    at: "2026-12-13T02:17:43.368Z"
  rd-c8:
    body: yes
    by: user
    at: "2026-12-13T02:17:54.406Z"
  rd-c9:
    body: yes, eventually manual row height adjustment will be added
    by: user
    at: "2026-12-13T02:18:24.106Z"
  rd-c10:
    body: yes
    by: user
    at: "2026-12-13T02:18:40.668Z"
  rd-c11:
    body: What user preferences?
    by: user
    at: "2026-12-13T02:22:26.127Z"
  rd-c12:
    body: Unless noted, your proposals are accepted.
    by: user
    at: "2026-12-13T02:24:03.325Z"
    scope: document
