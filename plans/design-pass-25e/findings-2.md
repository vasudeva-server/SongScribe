# Findings — pass 25e, steps 2 and 3: List cells and key display

Paths are under `src/main/java/songscribe/`. Line numbers are those of the tree at the gate.

## Class design

### Decisions

None.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

**C1. `BaseLabel` holds no text, and paints nothing of its own.**

- Structure: the constructor loses its `text` parameter (`ui/component/BaseLabel.java:35`).
  `NoteLabel` stops storing the glyph string in the label's text
  (`ui/component/DurationListCellRenderer.java:111`, `:119`, `:128`) and derives it from its
  `duration` field where it paints. The override `BaseLabel.paintComponent` (`BaseLabel.java:57-63`)
  is deleted. Each subclass still calls `super.paintComponent(g)` and then draws.
- Evidence:
  - The text is painted and then erased. `BaseLabel.paintComponent` calls `super.paintComponent`,
    which paints the label's text, and then fills the whole cell with the background
    (`BaseLabel.java:59-61`). `KeyLabel` passes `""` (`ui/KeyCellRenderer.java:180`). `NoteLabel`
    passes a string that is a function of `duration`, a field it already holds
    (`DurationListCellRenderer.java:103`, `:111`), and reads it back only with `getText()` at `:128`.
  - With no text, the fill and the `g.setColor(getForeground())` at `BaseLabel.java:62` repeat what
    Swing does. `jet_brains_find_symbol ComponentUI/update, search_deps` answers: it fills an opaque
    component with its background, then paints. `jet_brains_find_symbol JComponent/getComponentGraphics,
    search_deps` answers: the graphics a component paints with already has the component's
    foreground and font.
  - The fill also paints when the cell is not opaque. `jet_brains_find_symbol
    FlatComboBoxUI/paintCurrentValue, search_deps` answers: FlatLaf makes the closed combo's cell
    non-opaque so that it paints no background outside the combo's border. The fill at
    `BaseLabel.java:60-61` paints that background anyway.
- Ruled out: `BaseLabel extends JComponent`. A `JComponent` has no UI delegate, so `BaseLabel` would
  have to fill its background by hand, and test `isOpaque()` first to honor FlatLaf's non-opaque
  display cell. That is the code this item deletes.

**C2. Each renderer holds one cell per value, built with the renderer; a cell's content is final, and
only its colors are set per call.**

**Decision:**

- `BaseLabel()` takes no argument and only calls `setOpaque(true)`.
- `NoteLabel(BeatUnit duration)` holds `private final BeatUnit duration` and sets the sizes. It has no
  `configure`.
- `KeyLabel(CellCache content)` holds `private final CellCache content` and sets the size. It has no
  `configure`.
- `DurationListCellRenderer` holds `private final Map<BeatUnit, NoteLabel> cells`, an `EnumMap` filled
  from `BeatUnit.values()` in the field initializer or the constructor.
- `KeyCellRenderer` holds `private final Map<Key, KeyLabel> cells`, filled by one
  `new KeyLabel(content)` for each entry of the static `CELL_CACHE`, so no lookup of `CELL_CACHE` by
  key remains. `CELL_CACHE` and the static sizes stay as they are. The cells belong to the renderer
  instance and are not static, so no static initializer builds a Swing component.
- Each `getListCellRendererComponent` does `var cell = cells.get(value)`, throws `RuntimeError.exit` on
  a null answer (`guides/conventions/null-handling.md`, *Reacting to null*), calls
  `cell.applySelectionColors(list, isSelected)`, and returns `cell`. The colors are applied on every
  call, because `FlatComboBoxUI.paintCurrentValue` overwrites the background and the foreground of the
  cell it gets.

- Evidence: the two siblings differ. `DurationListCellRenderer.java:57-58` holds a `@Nullable` cell
  that is null until the first call, because the constructor of the label needs a list
  (`:88-92`), and `NoteLabel` states the same three steps twice, in its constructor and in
  `configure` (`:105-121`). `KeyCellRenderer.java:100` builds a new `KeyLabel` on every call.
  FlatLaf supports a renderer that answers varying components: `FlatComboBoxUI.CellPaddingBorder.install`
  first uninstalls from the previous component.
- Ruled out: a new label on every call, in both. `getListCellRendererComponent` runs for every row at
  every paint of the popup, and `KeyCellRenderer.java:111-115` states that `CellCache` exists so that
  a render allocates nothing.
- Ruled out: one cell per renderer, built by a no-argument constructor and given its value by
  `configure`. `duration` and `content` then have no value until the first call, which needs a
  `@Nullable` field with a null test in `paintComponent`, or a sentinel value.
- Ruled out: one cell built lazily that takes its value in the constructor, as
  `DurationListCellRenderer.java:57-58`, `:88-92` does today. It keeps a `@Nullable` field and a second
  path, construct or configure.

**C3. A renderer and its label stay two types.** This is what was not merged.

- Structure: `DurationListCellRenderer` with its private `NoteLabel`, and `KeyCellRenderer` with its
  private `KeyLabel`, as today.
**Decision:** the two types stay.

- Ruled out: one class that extends `BaseLabel` and implements `ListCellRenderer`. By C2 a renderer
  holds several cells, so it cannot be one of them. `ReportPanel.CellRenderer`
  (`ui/component/ReportPanel.java:380`) has an empty state to start from, and these cells have none.

**C4. `BaseLabel` owns the colors of a cell, the colors of an unselected cell included.**

**Decision:** `public final void applySelectionColors(JList<?> list, boolean isSelected)` of
`BaseLabel` decides both colors of every cell, and the renderers call it directly (C2). It is public,
because `KeyCellRenderer` is in another package and is no subclass of `BaseLabel`. `KeyLabel` names
its unselected colors as D1 states.

- Structure: one method of `BaseLabel` decides the background and the foreground of every cell, and
  `KeyCellRenderer.java:182-183` is deleted. The form in which `KeyLabel` names its unselected colors
  is decision D1.
- Evidence: `KeyLabel`'s constructor calls `super(…)`, which applies the selection colors
  (`BaseLabel.java:38`), and then decides both colors again at `KeyCellRenderer.java:182-183` with
  the same `isSelected` test and other unselected colors. What varies between the two labels is only
  the pair of colors of an unselected cell: the list's own, or black on white.

**C5. `KeyCellRenderer.createCombo()` builds the key combo, and nothing else constructs the renderer.**

**Decision:** as the structure below states. `createCombo()` builds a Swing component, so
`LeafDrawingTest.java:61` calls it inside `AppDriver.readOnEventThread`. `setName(KEYS_COMBO)` and
`Controls.selectedItem` stay in the dialog.

- Structure: `public static JComboBox<Key> createCombo()` in `KeyCellRenderer` builds the combo over
  `Key.allKeys()`, sets the renderer, forces the light colors, and fits the popup to the cell height.
  The constructor of `KeyCellRenderer` becomes private. `cellHeightViewPx()`
  (`KeyCellRenderer.java:88-90`) is deleted, and its one reader moves into `createCombo`.
  `KeyChangeDialog.java:59`, `:64-69` become one call. `LeafDrawingTest.java:61` takes the renderer
  from `KeyCellRenderer.createCombo().getRenderer()`.
- Evidence: `KeyLabel` paints black on white (`KeyCellRenderer.java:182-183`), which is right only in
  a combo that `UIUtils.forceLightModeCombo` styled, and the Javadoc of that method
  (`util/UIUtils.java:359-363`) states the reverse obligation. `KeyChangeDialog.java:64-69` is the
  one place that joins the two, and it also passes the renderer's cell height to
  `UIUtils.fitPopupToScreen`. `ide_find_references songscribe.ui.KeyCellRenderer` answers: one
  production constructor call, `KeyChangeDialog.java:64`, and one reader of `cellHeightViewPx`,
  `KeyChangeDialog.java:69`. The sibling already has this form: `DurationListCellRenderer.createCombo`
  (`DurationListCellRenderer.java:71-76`).
- Ruled out: the dialog keeps the three calls. A second combo that sets `new KeyCellRenderer()` and
  omits `forceLightModeCombo` shows, in dark mode, white popup rows under a dark closed combo, and
  nothing in the types prevents it.

**C6. `KeyLabel` holds the `CellCache` of its key, not a copy of its three components.**

**Decision:** `KeyLabel` holds `private final CellCache content`, given to its constructor (C2).
`paintComponent` reads the three components from it.

- Structure: one field `private final CellCache content`. `paintComponent` reads
  `content.glyphVector()`, `content.glyphInk()` and `content.labelLayout()`.
- Evidence: `KeyCellRenderer.java:170-172` declares the three components of the record at `:116-120`
  again, and `:193-195` copies them.

**C7. `KeyCellRenderer` is final.**

- Evidence: `KeyCellRenderer.java:46` is `public class`. `ide_find_references
  songscribe.ui.KeyCellRenderer` answers no subclass. `DurationListCellRenderer.java:42` is final.

**C8. `KeyDisplay.FLAT_TONICS` and `KeyDisplay.SHARP_TONICS` are private.**

- Evidence: `ui/KeyDisplay.java:42`, `:47` are package-private. `ide_find_references
  songscribe.ui.KeyDisplay` answers: the one code reference is `KeyDisplay.getDisplayName` at
  `KeyCellRenderer.java:146`, so no other class reads a field of it.

**C9. `KeyDisplay` stays a type of its own.** This is what was not dissolved.

- Structure: `KeyDisplay.getDisplayName(Key)` stays where it is, with its one caller,
  `KeyCellRenderer.java:146`.
- Ruled out, onto `Key`: the result is an `AttributedString` built from the UI's label font and the
  Bravura font (`KeyDisplay.java:67-76`), and `dom/Key.java` reads no Swing font.
- Ruled out, into `KeyCellRenderer`: the contract, the name of a key as styled text, names no cell
  and no caller, and `KeyCellRenderer` already holds the glyph table, the measuring and the painting
  of a cell.

## Unrepresentable states and placement

**Decision:** 6 guards are retired. 2 lookup guards stay, the `cells.get(value) == null` guard of each
renderer (S8). 1 type is introduced to carry an invariant, `CellColors` (D1).

**Guards retired: 6**, one `@Nullable` among them — S1 (the display-index branch), C2 (the
`@Nullable` cell and its null test), S2 (the cast), S3 (`full.isEmpty()`), S5 (`glyph == null`), S6
(two switch arms that no value reaches). **Types introduced to carry an invariant: 1**, `CellColors`.

### Decisions

**D1. The form in which a label names the colors of an unselected cell** (the owner is C4).

**Decision:** neither A nor B. One overridable method answers both colors as one value.

- `public record CellColors(Color background, Color foreground)` is nested in `BaseLabel`. It is public
  because the constant below is in `KeyCellRenderer`, which is no subclass.
- `protected CellColors unselectedColors(JList<?> list)` on `BaseLabel` answers
  `new CellColors(list.getBackground(), list.getForeground())`.
- `applySelectionColors(JList<?> list, boolean isSelected)` sets the selection colors of the list when
  selected, and otherwise the pair of `unselectedColors(list)`.
- `KeyCellRenderer` holds the constant `SCORE_COLORS = new CellColors(Color.WHITE, Color.BLACK)`, and
  `KeyLabel` overrides `unselectedColors` to return it. `forceLightModeCombo` (S7) builds its style
  string from `SCORE_COLORS`, so white and black are stated once.
- `NoteLabel` overrides nothing.
- Ruled out: A, because nothing joins its two overrides. B, because the black-on-white pair is right
  only together with the combo style of `forceLightModeCombo` (`util/UIUtils.java:364-373`): B states
  the cell's half in `ui/component` and the combo's half in `ui/KeyCellRenderer`, and the two can then
  differ with no compile error. The cell must force the foreground itself, because
  `BasicComboPopup.configureList` copies the combo's foreground to the list only once.

- **A. Two overridable methods on `BaseLabel`**: `protected Color unselectedBackground(JList<?> list)`
  and `protected Color unselectedForeground(JList<?> list)`, which answer the list's colors.
  `KeyLabel` overrides both with `Color.WHITE` and `Color.BLACK`. C2 makes this safe: the colors are
  applied in `configure`, never in a constructor.
  - Pro: no new type. `BaseLabel` knows nothing of the score.
  - Con: nothing ties the two overrides together. A label that overrides only the background paints
    the list's light foreground on white in dark mode.
- **B. An enum in `ui/component`, given to the constructor of `BaseLabel`**: `CellColors { LIST,
  SCORE }`, with one method that answers the background and one that answers the foreground of an
  unselected cell for a list. `NoteLabel` passes `LIST`, and `KeyLabel` passes `SCORE`.
  - Pro: the two colors cannot be chosen apart.
  - Con: `BaseLabel`'s package gains a closed list of palettes that it must extend for each new
    look, and the type retires no runtime check.
- Ruled out: two `Color` parameters on the method at `BaseLabel.java:47`. Two adjacent parameters of
  one type are transposable, which `.claude/rules/java.md` forbids under *Signature Rules for
  Contracts*.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

**S1. The display-index branch of `BaseLabel` is deleted, with the `index` parameter.**

**Decision:** `public final void applySelectionColors(JList<?> list, boolean isSelected)`, with no
`index`. The labels have no `configure` (C2), and each renderer calls the method directly.

- Structure: `applySelectionColors(JList<?> list, boolean isSelected)`. The background is the
  selection background when `isSelected`, and otherwise the unselected background of D1. `UIUtils.COMBO_DISPLAY_INDEX` stays, because the Javadoc at
  `ui/dialog/OtherValueComboBox.java:273` links it.
- Evidence: the branch at `BaseLabel.java:48-52` differs from its `else` only when `index` is -1 and
  `isSelected` is true. `jet_brains_find_symbol FlatComboBoxUI/paintCurrentValue, search_deps`
  answers: the closed combo's cell is asked for with `( listBox, selectedItem, -1, false, false )`,
  and FlatLaf then sets the background and the foreground of the returned component itself. The
  other callers are the popup list, whose index is 0 or more, and `LeafDrawingTest.java:65`, `:72`,
  which pass 0.

**S2. `DurationListCellRenderer implements ListCellRenderer<BeatUnit>`.**

- Structure: `getListCellRendererComponent(JList<? extends BeatUnit> list, BeatUnit value, …)`. The
  cast at `DurationListCellRenderer.java:86` and the raw `JList` at `:80` go.
- Evidence: `:42` implements `ListCellRenderer<Object>`. `ide_find_references
  songscribe.ui.component.DurationListCellRenderer` answers: the one production constructor call is
  `:73`, on a `JComboBox<BeatUnit>`, and `LeafDrawingTest.java:72` passes a `BeatUnit`.
  `KeyCellRenderer.java:46` has the typed form.

**S3. The `full.isEmpty()` guard of `KeyDisplay.getDisplayName` is deleted.**

- Evidence: `KeyDisplay.java:63-65`. `full` starts with `tonicFor(key)` (`:58-60`), which answers an
  element of `FLAT_TONICS` or `SHARP_TONICS` (`:83-84`), and each element at `:42-49` holds a letter.

**S4. Whether a tonic has an accidental is read from the tonic.**

- Structure: `getDisplayName` tests `tonic.length() > 1` at `KeyDisplay.java:70`. `tonicHasAccidental`
  (`:98-106`), `MIN_FLAT_COUNT_WITH_ACCIDENTAL` and `MIN_SHARP_COUNT_WITH_ACCIDENTAL` (`:51-52`) are
  deleted.
- Evidence: the two thresholds restate the tables at `:42-49`: the first flat tonic with a glyph is
  at index 2, and the first sharp one at index 6. Nothing makes them agree, and `:71` already reads
  the glyph as the last character of the tonic.
- Ruled out: a record `Tonic(letter, accidental)`. It adds a type for a fact that the string already
  holds, and `getDisplayName` would still join the two into the one string that it styles by index.

**S5. The glyph of a key is a function, not a second map.**

- Structure: `private static String glyphFor(Key key)` in `KeyCellRenderer` answers `"\uF377"` for
  `NO_ACCIDENTALS`, and otherwise the element at `accidentalCount() - 1` of the flat or the sharp
  array, which become two constants. The static initializer at `KeyCellRenderer.java:59-85`, the
  field `GLYPHS` (`:57`) and the guard at `:134-139` are deleted. The loop at `:131` calls
  `glyphFor(key)`.
- Evidence: `GLYPHS` is read once, at `:132`, in a loop over the same `Key.allKeys()` that filled it
  (`:76-83`), so `GLYPHS.get(key)` is never null there. The comment at `:135` names a glyph that is
  absent from the font, which the test does not detect.

**S6. `noteGlyphFor` moves to `BeatUnit` as `noteGlyph()`.**

- Structure: `public SMuFLGlyph noteGlyph()` in `dom/BeatUnit.java`, beside `metronomeGlyph()`, with a
  switch over `this`: `SEMI_BREVE` → `NOTE_WHOLE`; `MINIM`, `MINIM_DOTTED` → `NOTE_HALF_UP`;
  `CROTCHET`, `CROTCHET_DOTTED` → `NOTE_QUARTER_UP`; `QUAVER`, `QUAVER_DOTTED` → `NOTE_8TH_UP`.
  `DurationListCellRenderer.noteGlyphFor` (`DurationListCellRenderer.java:60-69`) is deleted.
- Evidence: the result is a function of the `BeatUnit` alone, and `BeatUnit.metronomeGlyph`
  (`dom/BeatUnit.java:64-71`) is the same mapping onto the metronome glyphs. `BeatUnit` has no value
  whose note value is `SIXTEENTH` or `THIRTY_SECOND`, so the arms at
  `DurationListCellRenderer.java:66-67` are reached by no value.
- Ruled out: a method on `NoteValue`. It keeps the two arms that no caller reaches.

**S7. `UIUtils.forceLightModeCombo` moves into `KeyCellRenderer` as a private method.**

**Decision:** as the structure below states, and the method builds its style string from
`SCORE_COLORS` (D1).

- Structure: `private static void forceLightModeCombo(JComboBox<?> combo)` in `KeyCellRenderer`,
  called by `createCombo` (C5). It is deleted from `util/UIUtils.java:364-373`.
- Evidence: `ide_find_references songscribe.util.UIUtils#forceLightModeCombo` answers one caller,
  `KeyChangeDialog.java:65`, which C5 moves into `KeyCellRenderer`. Its Javadoc
  (`UIUtils.java:359-363`) obliges a renderer to force the colors of the popup rows, and `KeyLabel`
  is the one renderer cell that does.
- Ruled out: it stays in `UIUtils`. A caller can then style a combo whose renderer does not force
  the row colors, which gives the mixed combo that C5 describes.

**S8. A lookup guard stays in `getListCellRendererComponent` of both renderers.**

**Decision:** the `CELL_CACHE.get(key)` guard at `KeyCellRenderer.java:185-191` goes with its lookup
(C2). The `cells.get(value) == null` guard stays in each renderer, and throws `RuntimeError.exit`.

- Evidence: `Map.get` is nullable to NullAway, and `guides/conventions/null-handling.md:40` requires
  `RuntimeError.exit` on an impossible state. No type can make the lookup of a key's cell total:
  `Key` is in `dom`, and cannot hold a `GlyphVector`.

**S9. The `@Nullable` of `DurationListCellRenderer.cell` is retired by C2.** No other `@Nullable` is
in the target.

**Decision:** the per-value map of C2 replaces the field, and retires its `@Nullable`.

**S10. `DOT_OFFSET` and `EIGHTH_DOT_OFFSET` are named `DOT_OFFSET_VIEW_PX` and
`EIGHTH_DOT_OFFSET_VIEW_PX`.**

- Evidence: `DurationListCellRenderer.java:100-101` hold view pixels, added to an x at `:142`. The
  sibling constants at `:46`, `:48` carry the suffix.
