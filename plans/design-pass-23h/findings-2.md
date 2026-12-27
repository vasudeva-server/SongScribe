# Findings — pass 23h, steps 2 and 3: `PreferencesDialog`

No item creates, splits, dissolves or renames a type, so this document holds both steps.
Paths are relative to `src/main/java/songscribe/` unless they start with `guides/` or `plans/`.

## Class design

### Decisions

None.

### Confirmations

**Decision:** confirmed as written.

**C1. What stays: `InstrumentsTab` is one type, and the scale button gets no type of its own.**
The alternative is a nested type that holds `scaleButton`, `scaleAction`, `ScaleState`,
`describeScaleAction` and `startScale`, beside a tab that holds only the list. The con that rules it
out: the list and the scale decide one thing together, so each type would have to ask the other.
`previewChangedInstrument` (`ui/dialog/PreferencesDialog.java:641`) starts the scale again when it
plays and sounds one note when it does not, the click listener of the list (`:633`) is silent while
the scale plays, and `showUnselectable` and `showLoaded` (`:542`, `:553`) enable the list and the
scale action together from one `InstrumentState`.

**C2. What stays: the four radio groups of `GeneralTab` are not abstracted.** Each group is a set
of fields, a `Controls.radioGroup` with an exhaustive `switch` over its enum
(`ui/dialog/PreferencesDialog.java:193`, `:201`, `:209`, `:218`), and a section method. The
alternative is one type that builds the radios of an enum from a table of label keys and names.
The cons that rule it out: the `switch` is what fails to compile when an enum gains a constant, and
a table keyed by constant gives that up for a lookup that can miss; and the sections differ in
layout — the appearance group is a centered row of icon items (`:254`), the startup group has a
prompt label (`:277`), and two groups share one row (`:226`) — so the type would hold only the
construction and leave each layout outside it.

**C3. No dead member.** Every private method, field and nested type of `PreferencesDialog` is
referenced inside the file: read from the whole body with
`jet_brains_find_symbol("/PreferencesDialog", include_body=true)`. The eighteen public name
constants (`ui/dialog/PreferencesDialog.java:103` to `:120`) are each read by a `setName` call in
the tab that owns the control.

**C4. What varies is the tab, and `BaseDialog.Tab` already carries it.** `GeneralTab`, `PlayTab` and
`InstrumentsTab` each extend `Tab` and override only the lifecycle methods they need
(`ui/dialog/BaseDialog.java`, `Tab`). `ScaleState` is the one type for the two presentations of the
scale button, and nothing else in the target varies.

## Unrepresentable states and placement

**Guards retired: 0. Types introduced: 0.** `PreferencesDialog` and its nested types hold no guard
and no `@Nullable` (C13), so no item retires one, and no item adds a type.

### Decisions

None.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

**C5. `NotePreview` takes the chosen instrument itself.** The constructor becomes
`NotePreview(int pitch)` and assigns `instrument = MidiController.chosenProgram()`
(`ui/playback/NotePreview.java:50`). Each of the six callers drops the argument:
`ui/dialog/PreferencesDialog.java:650`, `ui/component/score/NoteDragHandler.java:252`,
`ui/component/score/PitchShifter.java:79`, `ui/component/score/LineSelectionHandler.java:438`,
`ui/action/AccidentalAction.java:233` and `ui/edit/EditModeManager.java:124`.
Evidence: `ide_find_references` on `songscribe.ui.playback.NotePreview`, scope
`project_production_files`, answered those six constructions, and every one passes
`MidiController.chosenProgram()`. The same query on the constructor with scope
`project_test_files` answered none. `guides/subsystems/playback.md:17` requires the instrument of
anything that sounds to come from `chosenProgram` or `programFor`, never from the stored program.
The read stays on the thread where it is today, because each caller already evaluates
`chosenProgram()` as the argument of the constructor. `NotePreview` already reads
`MidiController.midiReceiver` and `MidiController.selectInstrument`, so it gains no collaborator.
The alternative keeps the parameter. Its con: the one expression is repeated at six sites, and a
seventh can pass `Prefs.get(PrefsKey.INSTRUMENT)`, which sounds an instrument that the sound file
lacks, with only the guide to stop it.

**C6. `ScalePlayer.start` takes the chosen instrument itself.** `start(MidiProgram program)`
becomes `start()`, and `buildSequence` reads `MidiController.chosenProgram()`
(`ui/playback/ScalePlayer.java`, `start` and `buildSequence`). `InstrumentsTab.startScale`
(`ui/dialog/PreferencesDialog.java:655`) drops the argument. Evidence: `ide_find_references` on
`songscribe.ui.playback.ScalePlayer#start` answered one usage, that line, and it passes
`MidiController.chosenProgram()`. `SequencePlayer.replaceSequence`
(`ui/playback/SequencePlayer.java:164`), in the same package, already reads
`MidiController.chosenProgram()` itself, so a type of `ui/playback` that reads the choice with no
parameter is the form the package has. The alternative keeps the parameter. Its con is the one of
C5: the rule of `guides/subsystems/playback.md:17` holds only by convention at the call site, and
a caller can pass the stored program, which the sound file can lack.

**C7. The key of the scale action is a typed constant.** `InstrumentsTab` gets
`private static final KeyStroke SCALE_KEY = KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0)`.
`ScaleAction` puts it as its `ACCELERATOR_KEY` (`ui/dialog/PreferencesDialog.java:677`), which
`ToolTip.describe` reads for the tooltip (`ui/ToolTip.java`, `describe`), and the
`ComponentKeyBinding` takes the constant (`:513`). The line
`var spaceKey = (KeyStroke) scaleAction.getValue(Action.ACCELERATOR_KEY)` (`:512`) is deleted. The
alternative, which is the code today, stores the key in the action's untyped map and reads it back
with a cast in the same class. Its con: the cast fails at runtime, not at compile time, when the
value of the map entry changes.

**C8. The appearance icons are loaded by the helper that exists.** `createAppearanceItem` takes the
file name of the icon and the radio, and calls `GraphicUtils.getScaledSVGIcon(String, int)`
(`util/GraphicUtils.java:183`) with the size from
`FlatLafKey.DIALOG_PREFERENCES_GENERAL_APPEARANCE_ICON_SIZE`. The three calls of
`GraphicUtils.getScaledSVGIcon(new FlatSVGIcon("icons/appearance-….svg"), iconSize)`
(`ui/dialog/PreferencesDialog.java:261`, `:265`, `:269`) repeat the body of that helper. Evidence:
`ide_search_text` for `new FlatSVGIcon(` in code under `src/main/java` answered four matches: the
helper and these three.

**C9. The column weight of the instruments panel is a named constant.** `gc.weightx = 0.5`
(`ui/dialog/PreferencesDialog.java:472`, `:487`, `:524`) becomes
`gc.weightx = EQUAL_COLUMN_WEIGHT`, a `private static final double` of `InstrumentsTab` with the
value 0.5. The second and third assignments write the value the field already holds, so only the
first stays.

**C10. What stays: `showLoaded` runs at most once, and `InstrumentState` carries that.** The method
(`ui/dialog/PreferencesDialog.java:553`) adds the binding of the preference to the selection, a
handler on the preference and a mouse listener. It is reached only from `showInstruments` (`:534`)
on a `Loaded` state, which runs once in `initContents` and once at each notification of
`MidiController.instruments()` (`:483`). `InstrumentState` moves from `Loading` to `Unavailable` or
`Loaded` once (`ui/playback/MidiController.java:82`), and `ide_find_references` on
`MidiController#publishInstruments` answered three calls, all in `openMidi`. The alternative binds
the selection once in `initContents`, with a transform that reads the loaded instruments at each
conversion. Its con: `bindBidirectional` writes the stored value to the control when it is called
and afterwards only when a side notifies (`binding/Bindings.java`, `bindBidirectional`), and the
arrival of the instruments replaces the list data with no notification of the preference, so the
list would show no selected row after the load.

**C11. What stays: the list is a `JList<String>` beside the list of `Instrument`.**
(`ui/dialog/PreferencesDialog.java:447`.) The alternative is a `JList<Instrument>` with a renderer,
which removes the index conversion of the `Transform` (`:563`) and of the click listener (`:623`).
Its con: while the instruments load, the list shows one row with the text of
`LABEL_PREFS_INSTRUMENTS_LOADING` (`:536`), which is no `Instrument`, so the element type would
need a second case for that row.

**C12. What stays: the four `String` components of `ScaleState.Keys`.**

**Decision:** the four `String` components stay. A wrapper type for each kind is refused: each
wrapper is constructed only at the two literal sites of the enum (`ui/dialog/PreferencesDialog.java:405`,
`:411`) and unwrapped only in the accessors of the same enum (`:430` to `:444`), so it protects no
call site outside the enum, and it leaves the three `Strings` keys transposable.

(`ui/dialog/PreferencesDialog.java:418`.) Three are keys of `Strings`, whose `get` takes a `String`,
and one is a stock key of `UIManager.getColor`. The alternative is a wrapper type for each kind.

**C13. No guard and no `@Nullable` in the target.** Read from the whole body of
`PreferencesDialog`: it holds no null check, no `throw`, no early return and no `@Nullable`. The
`switch` of `showInstruments` (`ui/dialog/PreferencesDialog.java:534`) is exhaustive over the sealed
`InstrumentState`. `loaded.get(instrumentList.locationToIndex(…))` (`:623`) cannot miss, because
`Loaded` holds at least one instrument (`ui/playback/MidiController.java`, `Loaded`), and the
listener is added only for a `Loaded` state. `Controls.selectedIndex` keeps a selection once the
list has one (`ui/binding/Controls.java`, `selectedIndex`), so `programs::get` (`:565`) gets no
`-1` from a click.

**C14. What stays: the `GridBagConstraints` of the panel inside `InstrumentsTab`.**

**Decision:** the `GridBagConstraints` stay. Nested `BoxLayout` panels and a `GridLayout` are
refused: both grid columns have `weightx` 0.5 (`ui/dialog/PreferencesDialog.java:472`, `:524`), so
the extra width of the tab is split equally between the list column and the button column, with the
list filling its column (`:489`). A horizontal `BoxLayout` gives the extra width by maximum size, so
the scroll pane takes all of it and the button row moves to the right edge, and a `GridLayout(1, 2)`
makes the columns equal in total width instead of equal in extra width. Each moves the list and the
button.

(`ui/dialog/PreferencesDialog.java:467`.) `guides/conventions/dialogs.md` says to apply constraints
through the tab's own `add`, never a `GridBagConstraints`. The panel is added to the tab through
that `add` (`:531`), and the constraints lay out the inside of the panel, as
`ui/dialog/TempoSection.java:102` and `ui/dialog/FontSettingRow.java:82` do.

**C15. What stays: `PlayTab.addSliderRow` takes the section.**

**Decision:** the present form stays. `createPlaybackSection` could instead loop over an ordered
table of label key and slider and add the separator between rows itself. That has no real downside,
and neither has the present form; both give the same section, so the one that is in the code stays.

(`ui/dialog/PreferencesDialog.java:388`.) Pass 23a decided that no method of the dialog framework
takes a container to add a row to (`plans/design-pass-23h/record.md`, *Findings claimed*). This
method is private to the tab, and adds a separator before every row but the first. The alternative
returns each row and has `createPlaybackSection` add the rows and the separators one by one. Its
con: the strut, the `JSeparator` and the second strut are then three statements repeated between
each pair of rows, or one more nested panel around them, which changes what `TitledSection` lays
out.

**C16. Every other operation is on its owner.** `MidiController.chosenProgram` and `programFor`
decide the instrument, `ScalePlayer` owns the scale and `playing()`, `Prefs.property` owns each
stored value, `TickSlider.step()` owns the step of a slider, and `ScaleState` owns the color, the
label and the tooltips of the button. `PreferencesDialog` holds no static helper that names another
type's value, after C5 and C6.
