# Findings — step 3, unrepresentable states and placement — `LyricEditor`

All paths are under `src/main/java/songscribe/`. Line numbers with no file are in
`ui/component/LyricEditor.java`.

**Guards and `@Nullable` retired: 8** (C7, C8, C9, C10, C11, C15 and, in C3, the throw). **Types
introduced to carry an invariant: 0.**

## Decisions

### D1. The form of `ScoreView.removeLyricEditor`

**Decision:** Structure B. `ScoreView.removeLyricEditor()` takes no parameter. It reads
`activeLyricEditor` into a local, throws `IllegalStateException` when the local is `null` (a null
guard, not `Objects.requireNonNull`, which `guides/conventions/null-handling.md` forbids), takes the
editor's bounds, removes it, clears the field and repaints the bounds. `LyricEditor.close()` calls
`score.removeLyricEditor()`. The Javadoc precondition becomes "a lyric editor is open".

`removeLyricEditor(LyricEditor)` (`ui/component/ScoreView.java`, `removeLyricEditor`) removes the
argument and clears `activeLyricEditor`. Its Javadoc requires the argument to be the active editor,
and no type holds that. `ide_find_references` on `ScoreView#removeLyricEditor` answers one caller,
`LyricEditor.close` (`:1034`), which passes `this`. `addLyricEditor` has one caller, `openOn`
(`:224`).

- **Structure A — keep the parameter and the precondition.**
  - Pro: the call names the editor that closes.
  - Con: with an argument that is not the active editor, `remove` does nothing, the field is cleared,
    and the active editor stays in the overlay with no field to find it by.
- **Structure B — `removeLyricEditor()` removes the active editor.** It reads the field into a local,
  requires it non-null (`Objects.requireNonNull`), removes it, clears the field and repaints.
  - Pro: the field and the overlay child cannot be separated, because one value drives both.
  - Con: a call from an editor that is already superseded removes the newer editor. The one caller,
    `close()`, is run once for each editor (C9).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### C1. `openOn` is the one route to an editor, and the constructor is private

The public constructor (`:255`) makes an editor that is in no overlay and has no filter, key
listener or outside-click listener. `openOn` (`:222-244`) adds them. `ide_find_references` answers
one caller for the constructor (`:223`) and one for `attachListeners` (`:235`).

Structure: the constructor and `attachListeners` are private. `openOn` stays static and stays the
sequence that it is.

The other structure, a constructor that adds and attaches, is ruled out: it passes `this` to
`ScoreView` and to `Toolkit` before construction ends.

### C2. The editor holds a `LyricPosition<Line>`, and both open methods take one

**Decision:** the structure below, and `ScoreView.editLyricOnSelection` also passes
`new LyricPosition<>(holder.requireParentLine(), holder)` to `deselectAndOpenOn`, in place of the
line and the index. Inside the editor, `line` becomes `position.run()`, `element` becomes
`position.element()`, and `line.getElementIndex(element)` becomes `position.index()`.

The editor holds `line` and `element` (`:186-187`) and builds the pair again in `position()`
(`:870-872`). `openOrDismiss` (`:851`) takes a `LyricPosition<Line>` apart for `openOn`.
`deselectAndOpenOn(ScoreView, Line, int)` (`:865-868`) turns an index back into an element, and
`ui/component/ScoreView.java` (`editLyricOnSelection`) and `LineComponent.clickedOrdinarily` turn
their element into that index.

Structure: the field `private final LyricPosition<Line> position` replaces `line`, `element` and
the method `position()`. `openOn(ScoreView, LyricPosition<Line>)` is private.
`deselectAndOpenOn(ScoreView, LyricPosition<Line>)` stays public. `LineComponent` passes
`new LyricPosition<>(line, element)` at the double-click on a lyric and
`LyricPosition.at(line, targetIndex)` in `editLyricOnDoubleClickedElement`.

`LyricPosition` owns the invariant that the element is on the run (`dom/LyricPosition.java:33-37`).
The other structures are ruled out: `(Line, StaffElement)` is two parameters that can disagree with
nothing to refuse it, and `StaffElement` alone makes `openOrDismiss` drop the run that it has and
read it again through `requireParentLine()`.

### C3. `EditLyricAction` calls `ScoreView.editLyricOnSelection`

**Decision:** the structure below. The comment of `editLyricOnSelection` that names "the mode gate
that EditLyricAction spells out" is made true in the same edit.

`EditLyricAction.performAction` (`ui/action/EditLyricAction.java:69-80`) and
`ScoreView.editLyricOnSelection` hold the same sequence: the selected syllable holder, its line,
and `deselectAndOpenOn`.

Structure: `ScoreView` owns the sequence, and `performAction` is one call of
`editLyricOnSelection()`. The throw at `:73-76` goes with the sequence: the action is enabled only
with a holder (`enableFromSelection`, `:64-66`). It also has `Flag.DISABLE_WHEN_PLAYING`, so the
playback test of the method changes nothing for it. The `PlaybackController` and holder tests of
`editLyricOnSelection` stay, because the Enter key reaches them
(`ui/component/ScoreInputHandler.java:258`, its one caller).

Leaving the two copies is ruled out: a change to how the selection opens the editor then has two
places. The record names rows 24d and 25v for the two files, and neither holds a plan that this
change waits for.

### C4. `editedLyric()` replaces `getActiveElement` and `getActiveScript`

Both (`:399-405`) have one production reader, which reads both to build a `HitTarget.Lyric`
(`ui/component/score/LineRenderer.java:102-104`).

Structure: `public HitTarget.Lyric editedLyric()` on the editor, and the two getters are deleted.
`e2e/LyricEditorDriver.java:116` reads `editedLyric().element()`.

The two getters are ruled out: the element and the script are one identity, and two accessors let a
caller pair one with a value from another source, such as `ScoreView.getActiveScript()`.

### C5. `AccentedLetter` holds its key code

`isLongAKeyPress` and `isNTildeKeyPress` (`:568-577`) hold one key code each, apart from the
constant that it selects, and `keyPressed` (`:505-509`) tests them in a chain.

Structure: `AccentedLetter` gets the field `keyCode`. A static
`@Nullable AccentedLetter typedBy(KeyEvent)` on it holds the test of
`isAccentShortcutKeyPress` (`:579-585`), with the comment on Ctrl, Meta and AltGraph.
`keyPressed` calls it once. The two predicates and `isAccentShortcutKeyPress` are deleted.

### C6. The keys `-` and `_` are each one constant

The key listener tests `'-'` and `'_'` (`:542`, `:544`), and `HYPHEN_TEXT` and `UNDERSCORE_TEXT`
(`:112-113`) hold the same characters as strings.

Structure: `HYPHEN_KEY` and `UNDERSCORE_KEY` are `char` constants. The `case` labels use them, and
`standInText` returns `String.valueOf` of one of them. The two string constants are deleted.

### C7. `outsideClickListener` is final and not `@Nullable`

**Decision:** the structure below. The sentence of the Javadoc of `installOutsideClickListener` on
why registration waits (the listener strongly references the editor) moves to the registration in
`attachListeners`.

It is `null` between the constructor and `attachListeners` (`:200`, `:632`), a state that nothing
outside `openOn` can see once C1 is built.

Structure: a `final AWTEventListener` field, initialized with the listener that
`installOutsideClickListener` makes (`:616-630`). `attachListeners` registers it, and `close()`
removes it with no test and assigns nothing. A second removal of an AWT listener does nothing.

The nullable field is ruled out: no behavior reads its absence.

### C8. The listener's parent test and its ancestor test are deleted

- `getParent() != null` at `:627`. The listener is registered after `addLyricEditor` (`:224`,
  `:235`). The one path out of the overlay is `close()` (`ide_find_references` on
  `removeLyricEditor`: 1), which removes the listener first (`:1021-1024`). `ScoreView` calls
  `removeAll` nowhere.
- `|| isAncestorOf(source)` at `:623`. The editor is a `JTextField` to which nothing adds a child,
  so only `source == this` can be true.

`focused` stays the test of that listener.

### C9. The parent test of `close()` is deleted

`:1026-1028`. The callers of `close()` are `openOrDismiss` (`:850`) and `endEditing`. The callers
of `endEditing` are Escape (`:606`), `openOrDismiss` (`:853`), `finish` (`:1008`) and
`ScoreView.cancelPendingEntry`. Escape and Enter are bindings of the focused editor, which a removed
editor is not. `editingFocusLost` tests the parent itself (`:415`), the outside-click listener is
removed by `close()`, and the two `ScoreView` callers read the field that `close()` clears. So no
caller reaches `close()` twice. The Javadoc of `endEditing` loses "if it is still open".

### C10. `recomputeBounds` asks for the layout with the total query

`:640-644` returns in silence when `getLayoutResult()` is `null`, and the editor keeps stale bounds.

Structure: `recomputeBounds` reads `lineComponent.requireLayoutResult()`, which lays the line out
when it must. `openOn` then needs no forced layout: its `ensureLayout()` call and comment
(`:226-229`) are deleted, and so is `LineComponent.ensureLayout`
(`ide_find_references`: that one caller).

Keeping the guard is ruled out: it hides a stale position, where the total query answers it.

### C11. The field `fontMetrics` is deleted

`:208` is a second copy of `getFontMetrics(getFont())`. It is assigned with `setFont` in
`refreshForZoom` (`:314-315`) and read only by `recomputeBounds` (`:669-679`).

Structure: `recomputeBounds` reads `getFontMetrics(getFont())` into a local.

The field is ruled out: it agrees with the font only while every `setFont` also writes it.

### C12. Members that only the file reads are private

`advance`, `retreat`, `MAX_LENGTH_CHARS`, `LEADING_PAINT_SLACK_VIEW_PX`, `LeadingSlackFieldView`
and `paintingWithLeadingSlack` become private. `recomputeBounds` becomes package-private, for
`ScoreView.fitLyricEditorToZoom`. A text search of `src/**/*.java` for the constants and the view
names finds `LyricEditor.java` only, and `ide_find_references` on `recomputeBounds` and `retreat`
finds no caller outside `ui/component`.

### C13. What stays: the editor builds its `LyricMeasurement` from the cached metrics

`:708` calls the record constructor with `score.getLyricFontMetrics()` and `activeScript`.
`ScoreView.getLyricMeasurement()` uses the script shown now, and the editor uses the one that it
opened on. `LyricMeasurement.of(Song, Script)` is ruled out: it makes new font metrics at each
commit.

### C14. What stays: `focused`, and the parent test of `editingFocusLost`

**Decision:** `focused` stays a field, written only in `editingFocusGained` and read only by the
outside-click listener (`:627`), where it means that the deferred focus request of `openOn` has
landed. The parent test of `editingFocusLost` stays, and its `!focused` test goes (C15).

`:415`. `close()` moves the focus before it removes the editor (`:1032-1034`), and the loss is
delivered after the removal with `focused` still set, so the parent test is reached.

### C15. `showingLyricFitAlert` is the one mechanism against re-entry through the alert

**Decision:** `showingLyricFitAlert` stays. In `finish()`, the lines `focused = false` (`:997`) with
its comment (`:995-996`) and `focused = true` (`:1002`) are deleted, and the refusal branch keeps
`requestFocusInWindow()` and `return false`. In `editingFocusLost` (`:415`) the test `!focused` is
deleted and `getParent() == null` stays. The `→ Step 4` entry of the record on the comment in
`finish()` goes with these lines.

`:214`, `:698-701`. The alert takes the focus, and `editingFocusLost` enters `finish`, which the flag
refuses. The `advance` path already runs this way, with `focused` set while the alert shows
(`advanceTo`, `:816`), so the toggle in `finish()` is redundant. After the fit check passes, no event
is dispatched before `close()`, and the parent test stops the focus loss after the removal. With the
toggle gone, `!focused` is dead: a field loses a focus only after it gained it, and
`editingFocusGained` sets `focused` (`:409`).

One flag for both, `focused` cleared around the alert, is ruled out: `finishPendingEntry` calls
`finish` with no test of the focus (`ui/component/ScoreView.java:634`), so a quit during the alert
opens a second one.

### C16. What stays: `dropNextTypedChar`

`:220`. It drops the one key typed event that macOS sends after a consumed Alt-A, as its comment
states. No type can name an event that has not arrived.

### C17. What stays: the honestly partial values

`openingLyric` (an element can have no lyric), the results of `commitSyllable` and
`intactStandInCarrier`, the result of `commitEdit` (a refused edit), the neighbor queries and the
parameter of `openOrDismiss` (the end of the song), and the `@Nullable` shapes of the `FieldView`
override with its two `null` tests (`:370`, `:383`).

### C18. What stays: the tests of input

The event id filter (`:617`), the menu shortcut test (`:525`), the empty text of the filter
(`:452`), and `next == null` and `stop == null` in the key rules, each with a key that produces it.

### C19. What stays: the tests of `ScoreView.activeLyricEditor` by its readers

`ScoreView.finishPendingEntry`, `cancelPendingEntry` and `fitLyricEditorToZoom`, and
`LineRenderer.buildInvariants`, `PreviewElementManager.mousePositionOn` and the two double-click
paths of `LineComponent`. No editor open is a real state. The double-click paths can meet an open
editor, because the outside-click listener ignores a press while `focused` is false (`:627`), as it
is until the deferred focus request of `openOn` lands (`:240`).
