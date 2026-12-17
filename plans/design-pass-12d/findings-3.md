# Design pass 12d — Song-wide invariants: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

Item numbers are those of the step 3 findings of row 12 before the row was split. An item that this document names and does not hold is in `plans/design-pass-<row>/findings-3.md`: item 9 in `12a`; items 10, 13, 14, 15, 16 and 18 in `12b`; items 5 and 8 in `12c`; items 11, 12b and 12c in `12d`; items 1, 2, 4, 6, 7, 12a and 17 in `12e`. When that row is closed, the register's *Carry-forward findings* holds its decision. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| `@Nullable`s retired | 4 | Items 11 (2) and 12b (2): `OpenSection.opener` and its constructor parameter |
| Types deleted | 1 | `SongStart` (item 11) |

## Decisions

None.

## Confirmations

### 11. `SongStart` dissolves into the types that own its operations

| Operation | Owner | Why |
|---|---|---|
| `isSongStartSlot(Line, int)` | `Line.isSongStartAt`, its one caller | It is a function of the line and an index of it. |
| `removeLeadingBars(Song)` | `SongStartRule` | That type owns the rule that no barline stands first. `LeadingBarLoadPass` calls it there. |
| `removedEntry(Line, @Nullable Key)` | `RecordedChange`, as `leadingBarsRemoved(Line, LeadingBars)` | It owns which reason goes with which heading. Both callers hold the `LeadingBars`, which states whether a key moved, so no null selects the text. |
| `leadingBar(Song)` | None | Only `SongStartTest` calls it. It goes with its test. Two Javadoc invariants name it, and step 4 writes them without it. |

If you refuse item 9, `leadingBarsRemoved` is a factory on the record of today.

### 12b. Who opened a repeat section

In `RepeatSections.OpenSection` (`dom/RepeatSections.java:148`), a null `opener` means "the song start", and `nested` means nothing for that case. A private sealed type with two members, the song start and a bar with its nesting, states both.

### 12c. A terminal type makes its own element

`TerminalMaintainer.newTerminalElement` and `terminalElementReplacing` (`dom/TerminalMaintainer.java:49`, `:53`) are functions of a `TerminalType`. They move onto it as `newElement()` and `elementReplacing(StaffElement)`. The forward `Song.newTerminalElement` is deleted.

### What stays, and the defects

- **Guards that stay.** The three policy checks of `TerminalMaintainer`. They keep the invariant of the song against each `Line` primitive. `TerminalMaintainer.currentTerminalType`, with no terminal (`dom/TerminalMaintainer.java:179`). It is an impossible state, and it stops the application. Item 7 of row 12e changes the parameters of `TerminalMaintainer.isTerminal`, because it spans both rows.
- **`@Nullable`s that stay.** `ElementType.terminalType`, `KeyInheritance.inheritedKeyOf`, `keyMoveOf`, `InheritanceChain.stop` and `RepeatSections.sectionStart`. Each is honestly partial.
