# Design pass 12e — The document: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

Item numbers are those of the step 3 findings of row 12 before the row was split. An item that this document names and does not hold is in `plans/design-pass-<row>/findings-3.md`: item 9 in `12a`; items 10, 13, 14, 15, 16 and 18 in `12b`; items 5 and 8 in `12c`; items 11, 12b and 12c in `12d`; items 1, 2, 4, 6, 7, 12a and 17 in `12e`. When that row is closed, the register's *Carry-forward findings* holds its decision. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| Guards retired | 7 | Items 2, 6 and 7, listed below |
| Mode checks retired | 4 | Item 4: `repairsItself()` in `Song.addLine`, `Song.removeLine` (2) and `KeyInheritance.settleFirstLine` |
| `@Nullable`s retired | 8 | Items 4 (5) and 12a (2): the two value parameters of `Song.mutateMetadata`. The label of `Song.editForResult` |
| Types introduced | 2 | `LineRest` (item 2), `StoredLayout` (item 17) |

The guards, by item:

- **Item 2:** `Song.setDefaultRestLengthSs` (`dom/Song.java:411`) and `HeaderBuilder.lineWidthSs` (`io/musicxml/HeaderBuilder.java:262`).
- **Item 6:** `dom/Song.java:473` and `:491`, `dom/LineDraft.java:51` and `:62`.
- **Item 7:** `dom/Song.java:305`.

## Decisions

### 17. Three values that only a load writes

**Decision:** The three values precede the song. This pass makes the change.

`Song.setLineWidthSs`, `setDefaultRestLengthSs` and `setAttributionUserYOffsetSs` record no mutation and are public. A comment says that only a load calls them. An edit that calls one has no undo step, and nothing refuses it.

The correct structure:

- `StoredLayout(Ss lineWidth, LineRest lineRest, double attributionUserYOffsetSs)`, a record in `dom`, holds the values of a song that no edit changes. `Song` holds one in a final field, and the three setters go.
- `SongLoad.run`, `Song.newInLoad` and the private constructor take a `StoredLayout` in place of the `Ss` width. `new Song(Ss)` gives the values of a new song.
- `HeaderMapper` reads the header of the score before `SongLoad.run`, and resolves each value against the one that the song has when the file states none. It applies the rest of the header inside the build. The legacy loader passes the values of a new song.
- `SongBuild.build` answers the `PendingMarks`, as today.

Two other structures are ruled out:

- **`SongBuild.build` answers the three values.** The width enters the load as the value for a file that states none, so each reader must answer a getter of the song. Package-private setters stay callable in an edit by each class of `dom`.
- **A public `LoadSession` with the three writes.** A reader that keeps the session can still write after `SongLoad.run` opens the song for editing.

## Confirmations

**Decision:** Confirmed as written.

### 1. `DocumentFonts` is immutable

`DocumentFonts.setFont` (`font/DocumentFonts.java:70`, `:74`) is public, and `Song.getFonts()` hands out the instance that the song holds. Any holder can change the fonts of the song with no undo step. A `FontChange` also keeps two instances that a caller can change later.

The correct structure:

- `DocumentFonts` has no setter. `withFont(FontKey, Font)` and `withFont(FontKey, String psName, int size)` each answer a new value.
- `defaultFonts()` is the one way to a first value. The public constructors go.
- `FontKey` holds the two preference keys of its default font, in place of the array `FONT_PREFS_KEYS` (`:39`). `defaultFonts()` fills each `FontKey`, so a set with a missing role cannot exist, and a new role does not compile without its default.
- `HeaderMapper`, `ViewIO.ViewReader.getDocumentFonts` and `SongSettingsController.commit` build their fonts with `withFont`.
- `SongSettingsInput.copy` answers itself, as `Copyable` states for an immutable type. `DialogOps` requires the interface of the dialog input.
- The Song Settings dialog answers with a `DocumentFonts`: the one it was given, with the edited roles replaced through `withFont`. `SongSettingsOutput.EditedFonts`, its `ROLES` and both of its checks go, with `editedFontsOf` in `SongSettingsControllerTest`.
- `TextBlock.forAttributionLines` and the preview state of `SongSettingsAttributionTab` take a `DocumentFonts` in place of two `Font`s.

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

### 4. The repairs of a line edit are separate from the recorded change

`Song.addLine(int, Line)` and `Song.removeLine` (`dom/Song.java:490`, `:526`) each serve an edit and a replay, and ask `repairsItself()` to find out which one called. `Line` already keeps the two apart: its edits repair, and its primitives do not.

The correct structure:

- `Song.insertEmptyLine` is the edit. It inserts the line and, when the line is last, moves the terminal to it. `Song.removeLine` is the edit that unties, keeps one line and keeps the terminal.
- Two package-private primitives, `insertLine(int, Line)` and `takeOutLine(int)`, record the one change and repair nothing. `MutationReplayer` and item 6 use them.
- `TerminalMaintainer.maintainOnLastLineChange(@Nullable Line, Line)` becomes two operations:
  - `moveTerminal(Line from, Line to)`, for `insertEmptyLine`. `to` is empty, because an edit inserts only an empty line. The terminal keeps its annotation and the hand-placed offsets: the new one is built from the outgoing one, as the method does now.
  - `ensureTerminalAtEndOf(Line)`, for `removeLine` and for a load. It does nothing when the line ends in a terminal already. A line that ends in `:|:` gets a right repeat, which keeps the annotation.

- `Song.insertEmptyLine` and `Song.removeLine` give the first line its key, so `KeyInheritance.settleFirstLine` no longer asks `repairsItself()`.

This retires four mode checks, the null that means "no terminal moves", and the suppressed inspection (`dom/TerminalMaintainer.java:68`).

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
- `TerminalMaintainer.isTerminal(StaffElement, Line)` takes the same two parameters, and its callers (`Line.isTerminalAt` and two policy checks of `TerminalMaintainer`) each pass the element at an index of the line. It becomes `isTerminalAt(Line, int)`.

### 12a. One "set and record" helper on `Song`

`setFonts`, `mutateMetadata`, `mutateLayout` and `mutateLyrics` (`dom/Song.java:365`–`:425`) each write "when the value is equal, stop; else record the change in a bracket". One private method holds it: `change(Object current, Object newValue, Mutation mutation, Runnable apply)`. It compares with `equals`. Its parameters are not null, because no caller passes null. `mutateLyrics` calls it inside its labeled bracket, and a bracket that records nothing delivers nothing.

### What stays, and the defects

- **A defect.** **A number that is not finite passes the MusicXML reader.** `DocumentValidation.parseDoubleOrThrow` (`io/DocumentValidation.java:81`) accepts `NaN` and `Infinity`. `HeaderMapper` then gives the song a rest length or a row height adjustment that is no number (`io/musicxml/HeaderMapper.java:316`, `:322`), and turns a font size of `NaN` into 0 (`:349`). Item 2.
- **Guards that no production caller can reach.** Each one is deleted by the item that names it.

  | Guard | Why no caller reaches it |
  |---|---|
  | `LineDraft.append` and `place` on a placed draft (`dom/LineDraft.java:51`, `:62`) | `LineIO`, `OriginalBodyReader`, `MeasureMapper` and `NoteMapper` append before `SongIO` or `MeasureMapper` places the draft, and each draft is placed once. `RawLoad.settle` places an empty draft that it makes. |
  | `Song.addLine(LineDraft)`, open for editing (`dom/Song.java:473`) | Both readers place in a load. |
  | `Song.addLine(int, Line)`, a line of another song (`:491`) | Each caller passes a line that this song built. |
  | `Song.locationOf`, an element of another song (`:305`) | `Linter.lint` and `ReportRows.lintRow` pass elements of the song they read. |
- **The four private normalizers at the end of `Song`** (`dom/Song.java:811`–`:825`) stay. Each has one caller, the setter of its field, and states the rule of that field.
- **`@Nullable`s that stay.** `Song.indexOfLine`, `firstNonEmptyLineIndex`, the label of `Song.edit`, and `IndexedList.positionOf`. Each is honestly partial. `IndexedList.positions` is a cache, and null means that a write made it stale.
- **A parameter with one value.** The label of `Song.editForResult` is always null: its one caller is `MusicEditOperations`. The parameter is deleted, also on `ModificationSession.editForResult`.
- **A dead member.** `Song.firstElement` (`dom/Song.java:331`) has no caller. `ide_find_references` answers one Javadoc link, in `MetronomeMarks.settle`, which then names the element in words. It is deleted.
