# Findings — step 2, class design — `LyricEditor`

All paths are under `src/main/java/songscribe/`. Line numbers with no file are in
`ui/component/LyricEditor.java`.

Items C1, C2 and C4 dissolve or rename a type, so this document holds step 2 only, and
step 3 runs on the tree that step 2 leaves.

## Decisions

### D1. Is `Placeholder` a type of its own, or the carrier that the editor opened on?

**Decision:** Structure C. `Placeholder` is deleted. The editor holds
`private final @Nullable Lyric openingLyric`, the element's lyric for `activeScript`, read once in the
constructor (the local at `:298`), and nothing in the editor reads
`element.getLyricForScript(activeScript)` after that. The stand-in text is a private function of the
editor over `Lyric.Carrier.Kind.isMelisma()`. The stand-in is intact when `openingLyric` is a
`Lyric.Carrier` and the field text equals that carrier's stand-in text. The neutral write is
`new LyricWrite.Store(carrier)`, with the opening carrier, for an intact stand-in, and otherwise
`LyricWrite.syllable(commitSyllable(), end)`, where `end` is the opening syllable's end, or `WORD_END`
where the opening lyric is not a syllable. Escape (`:666`) tests `openingLyric == null`, and
`commitOpName` (`:792`) passes `openingLyric` to `OpNames.lyricName`. No re-entry guard is added to
the commit paths: a focus loss reaches the editor only from the event queue, and no nested event loop
runs inside the bracket of `:863`.

`Placeholder` (`:192`) is a sealed interface of two records with no components, `Hyphen`
(`:198`) and `Melisma` (`:208`). `placeholderFor` (`:838-844`) makes it from the kind of the
`Lyric.Carrier` on the element at open, and the constructor then drops that carrier (`:297-298`).
The one field `placeholder` (`:241`) is read for its text (`:319`, `:804`) and for a log line
(`:813`). A neutral commit over an intact placeholder needs the carrier's kind again, and
`neutralCommitSpec` gets it with a second read of the element (`:895`, `:903-909`).

- **Structure A — `Placeholder` stays a type.** The editor holds which stand-in it shows, and
  reads the stored carrier again when it commits. Step 3 then gives the type its form, a closed
  enum of two values with the text as a field.
  - Pro: the type says exactly what the field shows: one of two texts.
  - Con: the carrier that the editor opened on has two representations, the field and the second
    read at `:895`. They agree only while nothing changes the element's lyric under the open
    editor. When they disagree, `:903-909` pairs an intact placeholder with whatever carrier kind
    is stored now, and `:916-924` pairs an intact placeholder (`commitSyllable()` is `null`,
    `:800`) with a stored syllable and erases it. I did not establish whether a command can change
    the lyric under an open editor: `ScoreViewController.textEditingDidChange`
    (`ui/component/ScoreViewController.java:253`) turns off only the score's key bindings.
- **Structure B — `Placeholder` dissolves into `Lyric.Carrier`.** The editor holds
  `@Nullable Lyric.Carrier openingCarrier`, `null` on the same terms as `placeholder` is now. The
  stand-in text is a function of `openingCarrier.kind().isMelisma()`. A neutral commit over an
  intact stand-in stores `openingCarrier` and reads nothing from the element.
  - Pro: one representation. The `Carrier` arm of the switch at `:903-915` no longer needs the
    stored lyric, and an intact stand-in can never be committed against a syllable.
  - Con: `Lyric.Carrier.Kind` (`dom/Lyric.java`, enum `Kind`) has four values and the stand-in has
    two texts, so the editor keeps a two-way function over a four-valued type, where A keeps a
    two-valued type. With an element that changed under the editor, B writes the opening carrier
    back over what is stored now, where A keeps the stored kind.
- **Structure C — the editor holds the lyric that it opened on.** One field of type
  `@Nullable Lyric` answers the stand-in, the neutral write, Escape and the name of the undo step.
  - Pro: one representation of the opening lyric, where A reads it four times (`:298`, `:666`,
    `:792`, `:895`) and B three.
  - A, B and C act the same in every state that the app can reach.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### C1. `CommitSpec` dissolves into `LyricWrite`

**Decision:** as written below, and the syllable arm of `neutralCommitSpec` loses its branch on an
emptied text (`:917-920`), because `LyricWrite.syllable(null, end)` is `Erase` for every `end`.
Every neutral write that is not the kept carrier is the one expression
`LyricWrite.syllable(commitSyllable(), end)`, where `end` is the syllable's end, or `WORD_END` where
there is no syllable. `plainWordFinal` is deleted. At `:605` the write is made after the `setText("")`
of `:602`.

`CommitSpec` (`:373-396`) is "the shape of a commit without its text". Its one method,
`write(@Nullable SyllableText)`, returns a `LyricWrite`, and `CommitSpec.Carrier.write` (`:381-383`)
ignores its argument. The text it waits for is `commitSyllable()`, which `writeEdit` (`:846-848`)
reads in the same call that receives the spec, with no change of state between the caller and
that read: at `:605` (after the `setText("")` of `:602`), `:870`, `:874`, `:984`, `:1015` and
`:1087`.

Structure: delete `CommitSpec`. `neutralCommitSpec` (`:894-926`) and `plainWordFinal` (`:928-930`)
return a `LyricWrite`: `new LyricWrite.Store(new Lyric.Carrier(kind))` for the kept carrier, and
`LyricWrite.syllable(commitSyllable(), end)` for the rest. `advanceTo` (`:877`) takes a `LyricWrite`,
and `writeEdit` is `new LyricEdit.Write(write)` at its two callers (`:878`, `:1087`).
`LyricWrite.syllable` (`dom/LyricWrite.java`, `syllable`) already erases on a `null` text, which is
what `CommitSpec.Syllable.write` passes through.

The other structure, keeping `CommitSpec`, has this con: two types model one write, and the
`Carrier` case carries a parameter that it cannot use.

`CommitSpec` is private (`:373`), so nothing outside `LyricEditor.java` uses it.

### C2. `Closing` dissolves into two operations, and the `ENDED` post stays in the editor

`dismiss(Closing)` (`:1100-1126`) takes a mode that every caller passes as a constant:
`EDITING_ENDS` at `:671`, `:941`, `:1096` and `ui/component/ScoreView.java:645`, and
`MOVES_TO_ANOTHER_LYRIC` at `:938` only (`ide_find_references` on `LyricEditor#dismiss`, 5 usages).
The mode selects one statement, the post at `:1123-1125`.

Structure: delete `Closing` (`:146-149`). A private `close()` holds `:1101-1121`. A package-private
`endEditing()` calls `close()` and posts `TextEditingDidChangeNotification(TextEditing.ENDED)`.
`:671`, `:941`, `:1096` and `ScoreView.cancelPendingEntry` call `endEditing()`. `:938` calls
`close()`.

The con that rules out the enum: `ScoreView.java:645` can pass `MOVES_TO_ANOTHER_LYRIC`, which
closes the editor and leaves the score's key bindings off
(`ScoreViewController.textEditingDidChange`, `ui/component/ScoreViewController.java:253-255`), with
no editor to turn them on again.

The post stays in the editor, and `editingFocusLost` (`:478-485`) still does not call `super`.
`BaseTextField.editingFocusLost` (`ui/component/BaseTextField.java:70-75`) lets an override post
`ENDED` itself "when the editing ends". The con that rules out a call of `super` there: a loss of
focus is not the end of this editing. `finish()` refuses at `:1089-1092` and takes the focus back
with the editor still open, and Enter (`:658-659`) and Escape (`:661-672`) end the editing with no
focus event that reaches `:484`, because `:480` returns once the editor has no parent.

### C3. `ScoreView` owns which lyric editor is open

**Decision:** `ScoreView` owns the field and the overlay child, with one package-private operation that
adds the editor and sets the field, and one that removes it, clears the field and repaints the freed
bounds. `setActiveLyricEditor` is deleted.

No type carries the invariant that `ScoreView.activeLyricEditor`
(`ui/component/ScoreView.java:164`) is the editor in the overlay, or `null`. The editor writes the
field through the public `ScoreView.setActiveLyricEditor` (`ScoreView.java:909`), next to its own
`score.addOverlay` (`:259-260`) and `parent.remove` (`:1118-1119`). `ide_find_references` on
`ScoreView#setActiveLyricEditor` answers 2 usages, both in `LyricEditor.java`.

Structure: the owner is `ScoreView`. It gets one operation that adds the editor as an overlay and
sets the field, and one that removes the overlay, clears the field and repaints the freed bounds.
`setActiveLyricEditor` is deleted. Step 3 decides the form of the two operations.

The con that rules out the editor as owner: `activeLyricEditor` and the overlay child list
(`ScoreView.addOverlay`, `ScoreView.java:920-928`) are both state of `ScoreView`, which reads the
field as "an editor is open" (`ScoreView.java:634`, `:644`). With the editor as owner, the invariant
between the two is not carried by an operation that writes both, so any class of `ui.component` can
clear the field under an open editor or set one that is in no overlay. `LineRenderer.buildInvariants`
(`ui/component/score/LineRenderer.java:101-104`) then hides the wrong syllable, and
`LineComponent.clickedOrdinarily` (`ui/component/score/LineComponent.java:454`) opens a second editor
over the first.

A scan of the overlay's children in place of the field is ruled out because the field is read on every
paint (`ScoreView.java:162-163`).

### C4. `MyPlainDocument` is renamed `NewlineStrippingDocument`

`:495-504`. The name says nothing of what the type is: a document that deletes each line break from
inserted text. One use, at `:328`.

### C5. `LyricEditor` owns the invariant that an editor that exists is open

No type carries it. The public constructor (`:291-326`) returns an editor that is in no overlay, is
not the score's active editor, and has no filter, key listener or outside-click listener, which
`openOn` (`:257-283`) and the public `attachListeners` (`:538-615`) add afterwards.
`ide_find_references` on the constructor answers one caller, `:258`, and on `attachListeners` one
caller, `:271`. The owner is `LyricEditor`, through `openOn`. Step 3 decides the form.

### C6. What stays: no Swing-free type for what a key commits

The editor keeps the rules that turn a key into a `LyricEdit`: `neutralCommitSpec` (`:894-926`),
`handleHyphen` (`:974-995`), `handleCompound` (`:1001-1016`), `handleUnderscore` (`:1018-1039`) and
the Space case (`:595-606`).

The other structure is a type with no Swing in it that takes the stored lyric and the state of the
field and returns the edit and the next position. Its con: its inputs are the field's text, caret
and selection (`:997-999`, `:1027`, `:1033`, `:1041-1043`), the stand-in state (`:803-805`), the
stored lyric and the position, which is more than four of the editor's own values, and each rule
ends in an act on the field or the score (`:602`, `:880`, `:1048`, `:994`). By *Extraction* in
`~/.claude/guides/design.md` that is a contract defined by its caller. The rules about words and
melismas that have no caller in them are already on `LyricChain.commit` (`dom/LyricChain.java`,
`commit`), which every path here goes through at `:863`.

### C7. What stays: nothing varies, and the nested view types stay where they are

There is one kind of lyric editor, so there is no hierarchy and no interface. `AccentedLetter`
(`:118`), `FirstWordFilter` (`:510`), `LyricTextFieldUI` (`:401`) and `LeadingSlackFieldView`
(`:412`) are each one concept with one use, all inside this file (`ide_find_references` on
`LyricEditor.LeadingSlackFieldView`: 1 usage, `:404`).

### C8. What stays: the script that the editor captured at open

`activeScript` (`:230`) stays a field of the editor. `LineInvariants.editedLyricElement()` reads it
through `getActiveScript` (`LineRenderer.java:104`, the one usage). What an open editor does when
the shown script changes belongs to the pass that gives `ScoreView.setActiveScript` a caller, as
the record's *Findings claimed* states.

### C9. Dead members: none

`ide_find_references` on each member of `LyricEditor` that is not private answers at least one
production caller: `openOn` 2, `deselectAndOpenOn` 4, the constructor 1, `attachListeners` 1,
`recomputeBounds` 4, `advance` 1, `retreat` 1, `finish` 4, `dismiss` 5, `refreshForZoom` 2,
`getActiveElement` 1 and one in the test driver, `getActiveScript` 1, `MAX_LENGTH_CHARS` 3,
`LEADING_PAINT_SLACK_VIEW_PX` 5.
