# Design pass 12e — The document: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

Item numbers are those of the step 3 findings of row 12 before the row was split. An item that this document names and does not hold is in `plans/design-pass-<row>/findings-3.md`: item 9 in `12a`; items 10, 13, 14, 15 and 18 in `12b`; items 5 and 8 in `12c`; items 11, 12b and 12c in `12d`; items 1 to 4, 6, 7, 12a, 16 and 17 in `12e`. When that row is closed, the register's *Carry-forward findings* holds its decision. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| Guards retired | 17 | Items 2, 3, 6 and 7, listed below |
| Mode checks retired | 3 | Item 4: `repairsItself()` in `Song.addLine` and `Song.removeLine` |
| `@Nullable`s retired | 7 | Items 4 (5) and 12a (2): the two value parameters of `Song.mutateMetadata` |
| Types introduced | 2 | `LineRest` (item 2), `SongBuild.Result` (item 17) |

The guards, by item:

- **Item 2:** `Song.setDefaultRestLengthSs` (`dom/Song.java:411`) and `HeaderBuilder.lineWidthSs` (`io/musicxml/HeaderBuilder.java:262`).
- **Item 3:** `dom/Song.java:240` and `:313`, `dom/KeyInheritance.java:213`, `:233`, `:247` and `:363`, `dom/TerminalMaintainer.java:109`, `PlacedLoad.repair`, `io/SongIO.java:190`, and the line count of 0 in `ScorePartwiseBuilder.build`.
- **Item 6:** `dom/Song.java:473` and `:491`, `dom/LineDraft.java:51` and `:62`.
- **Item 7:** `dom/Song.java:305`.

## Decisions

### 16. The words of the lyrics, in place of a text that is written and then parsed

`Song.getLyricsText` has one caller, and its result has one use: `SongMetadata.titleFromLyrics` parses it. The text marks a syllable with `-`, a compound with `--` and a melisma with `_`, and the parser loses two of those facts (defect 1).

The correct structure:

- `Song.lyricWords(Script)` answers the words of the lyrics, in song order. A word joins its syllables across carriers and line breaks, and a compound keeps its hyphen. `Song` is the owner, because a word can cross a line. The operation reads only the syllables: the end of a syllable states whether its word continues, and a carrier has no text. So it repeats no walk of `LyricChain`.
- `SongTitle.fromLyricWords(List<String> words, int maxWords)` joins the first words and starts each word after the first with a capital, as today. It drops a last character that is not a letter, as today. A part of a compound after the first starts with a capital too, as today: "self-giving" becomes "self-Giving".
- `LyricsContext` holds the words, and the _Take_ button is enabled when there is one.
- Delete `getLyricsText` and `titleFromLyrics`.

If you refuse item 14, the second operation stays on `SongMetadata`.

**A question about the count.** The user asks for the first N words. How many words is a compound, such as "self-giving"?

- **One.** "Self-giving love" is two words.
- **One for each part, as today.** "Self-giving love" is three words. `lyricWords` then answers each word with its count of parts.

A title keeps a compound whole with both answers, as today.

The four private normalizers at the end of `Song` (`dom/Song.java:811`–`:825`) stay. Each has one caller, the setter of its field, and states the rule of that field.

### 17. Three values that only a load writes

`Song.setLineWidthSs`, `setDefaultRestLengthSs` and `setAttributionUserYOffsetSs` (`dom/Song.java:410`–`:419`, `:231`) record no mutation and are public. A comment says that only a load calls them. An edit that calls one has no undo step, and nothing refuses it.

The correct structure:

- `SongBuild.build` answers a `SongBuild.Result(PendingMarks marks, Ss lineWidth, LineRest lineRest, double attributionUserYOffsetSs)`. A reader answers the value that the song has for each one that its file does not state, so the legacy reader answers all three from the song.
- `SongLoad.run` gives the three values to the song. The three setters of `Song` become package-private, and no class outside `dom` can call them.

A public `LoadSession` with the three writes is ruled out: a reader that keeps the session can still write after `SongLoad.run` opens the song for editing, and that write has no undo step.

If you refuse item 2, `lineRest` is a `double`.

`SongBuild` belongs to row 33 of the register, _Load_. Does this pass make the change, or does row 33?

- **This pass.** No real downside.
- **Row 33.** The three setters stay public until that pass.

## Confirmations

### 1. `DocumentFonts` is immutable

`DocumentFonts.setFont` (`font/DocumentFonts.java:70`, `:74`) is public, and `Song.getFonts()` hands out the instance that the song holds. Any holder can change the fonts of the song with no undo step. A `FontChange` also keeps two instances that a caller can change later.

The correct structure:

- `DocumentFonts` has no setter. `withFont(FontKey, Font)` and `withFont(FontKey, String psName, int size)` each answer a new value.
- `defaultFonts()` is the one way to a first value. The public constructors go.
- `FontKey` holds the two preference keys of its default font, in place of the array `FONT_PREFS_KEYS` (`:39`). `defaultFonts()` fills each `FontKey`, so a set with a missing role cannot exist, and a new role does not compile without its default.
- `HeaderMapper`, `ViewIO.ViewReader.getDocumentFonts` and `SongSettingsDialog.gatherFonts` build their fonts with `withFont`.
- `SongSettingsInput.copy` answers itself, as `Copyable` states for an immutable type. `DialogOps` requires the interface of the dialog input.

A defensive copy in `Song.getFonts` and `Song.setFonts` is ruled out: the two values of a `FontChange` stay mutable, so a holder of a `SongDidChangeNotification` can still change what an undo restores.

The check in `getFont` for a role with no font (`:63`) stays, because `EnumMap.get` can answer null and NullAway demands the check.

### 2. The MusicXML reader refuses a number that the song cannot hold

Two header values are corrected after the boundary, and no one is told.

- **The line width.** `HeaderMapper.mapDefaults` (`io/musicxml/HeaderMapper.java:188`) sets any width from a file. `HeaderBuilder.lineWidthSs` (`io/musicxml/HeaderBuilder.java:262`) then replaces a width that is not positive with `Song.FALLBACK_LINE_WIDTH_SS` when the song is saved. Until then, the song has a staff of no width.
- **The default rest length.** `Song.setDefaultRestLengthSs` raises a value below 1.0 to 1.0.

The writer writes neither value. The clamp, with the same minimum, is in the commit that added the rest length (`9d5b2dcb`), so no release wrote a smaller one. `HeaderBuilder` never writes a width that is not positive, and the width of a new song comes from one of two page sizes. Only a damaged file has such a value.

The correct structure:

- `LineRest`, a record in `dom` over the rest length in staff spaces. Its constructor refuses a value below the minimum, and `LineRest.DEFAULT` replaces `Song.DEFAULT_REST_LENGTH_SS`. `HeaderMapper` turns the refusal into `DocumentValidation.corrupt`, as `MeasureMapper.applyFifths` does with the refusal of `Key`. The minimum is then private to the type that owns it.
- `HeaderMapper` refuses a width that is not a positive, finite number.
- `DocumentValidation.parseDoubleOrThrow` refuses a number that is not finite. This also covers the row height adjustment and the font sizes. `ProxyMusicAccess.decimal` converts the width and the attribution offset from a `BigDecimal`, and a value outside the range of a `double` becomes `Infinity`, so both callers in `HeaderMapper` (`:182`, `:272`) refuse it too.
- Delete `DocumentValidation.parseFloatOrThrow`. It has no caller.
- Delete `Song.FALLBACK_LINE_WIDTH_SS`, `HeaderBuilder.lineWidthSs` and the clamp.
- `Song` holds its width as an `Ss`, as it receives and answers it.

The width gets no type of its own. `specs/184b-page-setup.md` deletes the stored width, and page setup then owns the range. The upper limit stays in `ScoreView.openFile`, which refuses a width that no page can hold with its own message.

A minimum that `HeaderMapper` checks against a public constant of `Song` is ruled out: `Song.setDefaultRestLengthSs` then accepts a value that breaks the rule.

A load that keeps the default value and reports it, as a damaged date does, is ruled out. A rest length of "x" refuses the file today, and a rest length of "0.5" would then open it, so one field would have two results for damage.

### 3. A song open for editing has at least one line

The class invariants of `Song`, `KeyInheritance` and `TerminalMaintainer` each speak of line 0 or of the last line. `new Song` and `Song.removeLine` keep one line, and a load does not.

The correct structure:

- `SongIO.DocumentReader` starts with one `LineDraft` when the file has no line, before it applies the document key. Its v1.0 route already makes that draft at the first note (`io/SongIO.java:364`).
- `RawLoad.settle` adds an empty line to a song that has none, before the keys are settled. This covers a MusicXML file that starts no new system. This program wrote such a file for each song with no line, so the file is not damaged. A file that has a note or a barline before its first system is damaged, and `MeasureMapper.requireCurrentDraft` refuses it already.
- The load stages then give the line its key and its terminal, as they do for each first line and each last line. Nothing is reported, because the file loses nothing.
- These checks go, because no caller can reach them: `Song.getStartingKey` (`dom/Song.java:240`), `Song.isEmpty` (`:313`), `KeyInheritance.repairLineZeroKey` (`dom/KeyInheritance.java:213`) with its `Key.DEFAULT` arm (`:233`), `propagateInheritedKeys` (`:247`, the first half), `rebuildAfterParsing` (`:363`), `TerminalMaintainer.installAfterParsing` (`dom/TerminalMaintainer.java:109`), `PlacedLoad.repair` (`if (!lines.isEmpty())`) and `SongIO.DocumentReader.applyDocumentKeyToFirstLine` (`io/SongIO.java:190`). The `Key.DEFAULT` arm needs a song whose only line has no key and inherits none. `Song.removeLine` inserts the new line before it removes the sole line, and a replay applies the same records in order, so no edit or replay reaches that state.
- `ScorePartwiseBuilder.buildEmptySongMeasure` goes, with the test for a line count of 0.
- The check in `TerminalMaintainer.isTerminal` stays: `Line.addElement` asks whether the line ends in the terminal, and a reader appends to its first draft while the song has no line. The null of `RecordedChange.hiddenTempoShown` stays too: `MeasureMapper` reports the hidden tempo of a song before the load adds the line.

A load that refuses such a file is ruled out: a v1.0 file that holds a title, a key and no notes is not damaged, and neither is the MusicXML file that this program saved from it.

This item does not need item 4. `Song.removeLine` can leave no line under a suspension of mutation tracking, but the two suspensions in production, the constructor of `Song` and `ProvisionalInsertion`, remove no line.

### 4. The repairs of a line edit are separate from the recorded change

`Song.addLine(int, Line)` and `Song.removeLine` (`dom/Song.java:490`, `:526`) each serve an edit and a replay, and ask `repairsItself()` to find out which one called. `Line` already keeps the two apart: its edits repair, and its primitives do not.

The correct structure:

- `Song.insertEmptyLine` is the edit. It inserts the line and, when the line is last, moves the terminal to it. `Song.removeLine` is the edit that unties, keeps one line and keeps the terminal.
- Two package-private primitives, `insertLine(int, Line)` and `takeOutLine(int)`, record the one change and repair nothing. `MutationReplayer` and item 6 use them.
- `TerminalMaintainer.maintainOnLastLineChange(@Nullable Line, Line)` becomes two operations:
  - `moveTerminal(Line from, Line to)`, for `insertEmptyLine`. `to` is empty, because an edit inserts only an empty line.
  - `ensureTerminalAtEndOf(Line)`, for `removeLine` and for a load. It does nothing when the line ends in a terminal already.

This retires three mode checks, the null that means "no terminal moves", and the suppressed inspection (`dom/TerminalMaintainer.java:68`).

One result changes. When a right repeat becomes the terminal because the line after it was deleted, the song today replaces it with an equal right repeat (`:82`–`:95`). It then stays the same element, as it already does in a load. The edit records no `ElementReplacement` for it. No reader of the batch needs that record, because the same batch holds the `LineDeletion`: `ScoreViewController` rebuilds every line for it, `EndingSectionRule` judges every ending for it, and an equal barline changes no accidental and no tie. A span that ends on the repeat keeps its end.

### 6. A draft places itself in its own song

`LineDraft` is built for a song, and `Song.addLine(LineDraft)` takes a draft of any song (`dom/Song.java:472`).

The correct structure:

- `LineDraft.place()` is public. It appends its line to the song that it was built for, through `Song.insertLine` of item 4.
- Delete `Song.addLine(LineDraft)`, the check of the line's song, `LineDraft.placed` and its two checks. A draft of another song cannot be expressed.
- That a draft is placed once, and only in a load or a suspension, is a precondition for step 4.

If you refuse item 4, `place()` calls `Song.addLine(int, Line)`.

`Song.contains` in place of the flag, as step 2 named it, is ruled out. It keeps two checks that no caller can fail.

### 7. An element answers its own location and whether it is the terminal

- `Song.locationOf(StaffElement)` (`dom/Song.java:301`) uses the song only to find the line, and the line finds itself. It moves to `StaffElement.location()`. `Line.index()` refuses a line that is in no song, so the check in `locationOf` goes.
- `Song.isTerminalOfItsSong(StaffElement)` is static over an element (`:603`). It moves to `StaffElement.isSongTerminal()`.
- `Song.isTerminal(StaffElement, Line)` takes an element and the line it is on, and nothing keeps the two in agreement. Its three outside callers (`PreviewElementManager:590`, `HorizontalSpacingCalculator:415`, `LayoutHitTester:227`) change as follows, and the method is deleted:
  - `PreviewElementManager` asks `line.isTerminalAt(lastIdx)`, and `LayoutHitTester` asks `line.isTerminalAt(i)`.
  - `HorizontalSpacingCalculator` asks `lastElement.isSongTerminal()`, because it has the element of a column and no index. That element can be a projected clone. The test compares the element with the last element of its line by identity, so a clone answers false, with a parent line or without one, as today.

### 12a. One "set and record" helper on `Song`

`setMetadata`, `setFonts`, `mutateMetadata`, `mutateLayout` and `mutateLyrics` (`dom/Song.java:357`–`:450`) each write "when the value is equal, stop; else record the change in a bracket". One private method holds it: `change(Object current, Object newValue, Mutation mutation, Runnable apply)`. It compares with `equals`. Its parameters are not null, because no caller passes null. `mutateLyrics` calls it inside its labeled bracket, and a bracket that records nothing delivers nothing.

### What stays, and the defects

- **A defect.** **A title taken from the lyrics joins or splits words.** `Song.getLyricsText` (`dom/Song.java:157`) writes `_` for a melisma and for each of its carriers, and no space after them. `SongMetadata.titleFromLyrics` (`dom/SongMetadata.java:145`) ignores `_`. So the words "me" (with a melisma) and "you" become "meyou". A word that crosses a line break gets `-` and then a line feed, so "be-loved" becomes "be Loved". A word that ends a line gets a space and a line feed, and the parser counts each of them, so the title has fewer words than the user asked for. Item 16.
- **A defect.** **A file with no line opens as a song with no line.** Neither reader adds a line, and no load stage does. The score has no staff, and the MusicXML writer saves the song as one measure with no new system (`ScorePartwiseBuilder.buildEmptySongMeasure`), which opens with no line again. The key that a legacy file states is lost, because `SongIO.DocumentReader.applyDocumentKeyToFirstLine` (`io/SongIO.java:190`) has no line to give it to. Item 3.
- **A defect.** **A number that is not finite passes the MusicXML reader.** `DocumentValidation.parseDoubleOrThrow` (`io/DocumentValidation.java:81`) accepts `NaN` and `Infinity`. `HeaderMapper` then gives the song a rest length or a row height adjustment that is no number (`io/musicxml/HeaderMapper.java:316`, `:322`), and turns a font size of `NaN` into 0 (`:349`). Item 2.
- **Guards that no production caller can reach.** Each one is deleted by the item that names it.

  | Guard | Why no caller reaches it |
  |---|---|
  | `LineDraft.append` and `place` on a placed draft (`dom/LineDraft.java:51`, `:62`) | `MeasureMapper`, `SongIO` and `LineIO` append before they place, and place once. |
  | `Song.addLine(LineDraft)`, open for editing (`dom/Song.java:473`) | Both readers place in a load. |
  | `Song.addLine(int, Line)`, a line of another song (`:491`) | Each caller passes a line that this song built. |
  | `Song.locationOf`, an element of another song (`:305`) | `Linter.lint` and `ReportRows.lintRow` pass elements of the song they read. |
  | `Song.isEmpty`, no lines (`:313`) | `allMatch` is true on an empty stream. |
- **`@Nullable`s that stay.** `Song.indexOfLine`, `firstNonEmptyLineIndex`, `firstElement` and `IndexedList.positionOf`. Each is honestly partial.
