# Design pass 12a — Change report entries: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

Item numbers are those of the step 3 findings of row 12 before the row was split. An item that this document names and does not hold is in `plans/design-pass-<row>/findings-3.md`: item 9 in `12a`; items 10, 13, 14, 15 and 18 in `12b`; items 5 and 8 in `12c`; items 11, 12b and 12c in `12d`; items 1 to 4, 6, 7, 12a, 16 and 17 in `12e`. When that row is closed, the register's *Carry-forward findings* holds its decision. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| Guards retired | 0 | The target holds no guard. Item 9 removes the free text that any producer can pass, and item 9b removes the -1 of `List.indexOf`. Neither is a runtime check today. |
| Types introduced | 1 | `ChangeReason` (item 9) |

## Decisions

None.

## Confirmations

**Decision:** Approved as written.

### 9. A typed reason for each change in the report

A `String` carries the reason through these members:

- `SpanOutcome.Remove`, `Spanning.Refused`, `TupletValidator.Result.Invalid`, `LineSpans.Removal`, `PasteSpanReconciliation.LostSpan` and `Fragment.StrandedSpan.reasonKey`;
- `Span.removeReported`, `reportedAs`, `reportedAt` and `outcomeWhen`;
- `Ending.illFormedReason` and `illFormedReasonAfter`, `Trill.illFormedReason`, and the private `refused` of `Ending`, `Hairpin` and `Beam`;
- `RecordedChange.attachmentRemoved`, and `MetronomeMarks.remove` and `redundancyReasonKey`;
- the enums `Tie.Judgment.Reason`, `TupletValidator.Reason` and `MeasureMapper.Damage`.

At one point on the way it changes from a string key to resolved text, with the same type. Any string compiles at each of those places.

The correct structure:

- `ChangeReason`, a sealed interface in `dom` that answers its text. One enum holds each other reason with no argument. A record holds each reason with arguments: a date that is no date, a date that was kept in part, a date out of the range of its person, and the derived ratio of a tuplet. Each record holds values only, because a finished report holds no model object.
- Each member in the list above takes or holds a `ChangeReason`. The log of `SpanLoadPass` (`dom/SpanLoadPass.java:107`) prints the reason, where it prints the key today.
- An owner that has its own list of reasons keeps its enum, and the enum is a kind of `ChangeReason`. These are `Tie.Judgment.Reason`, `TupletValidator.Reason` and `MeasureMapper.Damage`.
  - `TupletValidator.Reason` is private today. It becomes package-private, because the `permits` clause of `ChangeReason` names it. `Tuplet.outcomeFor` (`dom/Tuplet.java:207`) uses its `FERMATA`.
  - `Damage` moves to `dom` as `MarkDamage`, because a sealed interface permits only types of its own package.
- `MarkDamage.WRONG_ELEMENT` owns the reason "the file places it on an element that cannot carry it". `RecordedChange.attachmentsNotHeld` uses it for a holder that is not a bar, and only a load reaches that case:
  - Only a breath mark and a key change refuse an attachment and are not a bar (`ElementType.canHold`).
  - The edit caller is `PreviewElementInserter.modifyExistingElement` (`ui/component/score/PreviewElementInserter.java:362`). `handleClick` returns before it for a breath mark over an element (`PreviewElementManager.isBreathMarkInsertionBlocked`).
  - No toolbar action gives the type `KEY_CHANGE`. In production, only `KeyChangeElement` and `StaffElementRun.canInsertKeyChangeAt` name it.
- `Tie.Judgment.Reason.DAMAGED_ANCHOR` goes. It is a damaged mark of a file, and not a judgment of a tie: `Tie.judge` never answers it, and `TieLoadPass.run` (`dom/TieLoadPass.java:54`) is its one use (`jet_brains_find_referencing_symbols`). That pass reports `TIES_REMOVED` with `MarkDamage.WRONG_ELEMENT` through the factory for a damaged mark. To keep the constant is ruled out: two owners would then state one reason.
- `RecordedChange` becomes a final class, and its constructor is package-private. It has one factory for each kind of change, and the factory states the heading with its reason. The two factories for attachments take the heading from the kind of the attachment. Six producers outside `Span` and `Spanning` build one today:
  - a removed tie, a removed breath mark, a removed final barline and an updated tuplet each get a factory;
  - a damaged mark of a file gets a public factory, which takes the heading of the mark's kind and a `MarkDamage`, because each kind of mark can be damaged in several ways;
  - `SongStart.removedEntry` (`dom/SongStart.java:143`) calls the constructor until item 11 replaces it with `RecordedChange.leadingBarsRemoved`.
- `ReportedChange` holds the `ChangeReason` in place of its text, and `ReportRows` resolves the text, as it does for the heading.

`Spanning.Refused.reportedAt` and `RecordedChange.attachmentRemoved` become package-private. All their callers are in `dom`: `dom/TupletLoadPass.java:135` and `dom/SpanLoadPass.java:109`, and `dom/MetronomeMarks.java:113` and `attachmentsNotHeld`.

What this carries: no producer passes free text, and another package pairs a heading with a reason only through the factory for a damaged mark. What it does not carry: `Span.reportedAs`, `reportedAt` and `removeReported` take any `ChangeReason`. The span fixes the heading. A reason type for each span kind is ruled out, because the kinds share reasons: an endpoint that was deleted (`dom/Span.java:176`), a replaced span (`dom/LineSpans.java:442`), and the two reasons of a paste (`ui/clipboard/PasteSpanReconciliation.java:193`, `:273`).

A record is ruled out for `RecordedChange`: the canonical constructor of a public record is public, so `MeasureMapper.dropDamaged` (`io/musicxml/MeasureMapper.java:1282`), in another package, could still pair its heading with any reason. The final class has a `toString`, because `MeasureMapper.drop` logs the entry. It has no `equals`: `ChangeReport.Builder` only appends entries, and no test compares two of them (`ide_find_references` on `RecordedChange` in the test files gives `SongLoadTest` and `ChangeReportResolutionTest`, which only build one).

`ReportedChange` stays a record. `Song.report` takes a `RecordedChange`, so no `ReportedChange` reaches it. `ChangeReport.Builder.build` is the one production producer of a `ReportedChange`, and of a `ChangeReport` that is not empty (`ide_find_references` on `ReportedChange` and on the constructor of `ChangeReport`, in the production files).

### 9b. `LineRange` comes from the index of each line

`ChangeReport.Builder.resolve` asks `List.indexOf` (`dom/ChangeReport.java:113`). For a line that left the song it gives -1, and the panel shows "Line 0".

The correct structure: it asks each line for its `index()`, which throws for a line that is not in its song. The builder needs no song then, so its constructor loses the parameter.

The builder resolves the lines in `EditSession.deliver`, so that throw would cost the edit its undo step and its notification. No producer can cause it:

- **Edit.** `Song.deleteLine` has one production caller, `ScoreViewController.handleDelete` (`ui/component/ScoreViewController.java:870`), and only undo and redo call `removeLine` besides it. In that edit, `KeyChangeStranding.ofLineDeletion` never names the deleted line, and `removeLine` reports nothing about it. Each rule, and `MetronomeMarks.settle`, reports on lines that are in the song when it runs. `TieRule` skips a line that is not.
- **Undo and redo.** A replay removes lines, but it reports nothing. `LineSpans.sweep` returns at once in a replay (`dom/LineSpans.java:204`), `Span.addTo` then removes no other span (`dom/Span.java:125`), and no rule runs (`EditSession.owesRules`). Its report is empty, so it resolves no line.
- **Load.** The readers report on the line of a `LineDraft` before the song holds it. Each draft is placed before the report is built (`io/musicxml/MeasureMapper.java:366`, `io/SongIO.java:593`).

`Song.indexOfLine` with its null, which step 2's item 19 names, is ruled out: a null place means "no place in the song", so the panel would show a change that has a place as one that has none.

### What stays

- **`@Nullable`s that stay.** The place of a `RecordedChange` and of a `ReportedChange`, and the result of `ChangeReport.Builder.resolve` between them. Each is honestly partial: some changes have no place, and no invariant can give them one. The producers of null are `accidentalsConverted`, `dateDropped`, `hiddenTempoShown` for a song with no line, a hairpin of `MeasureMapper` that no note follows (`io/musicxml/MeasureMapper.java:982`), `MeasureMapper.at`, and `FragmentPaste.landedLines`. `ReportRows` is the one production reader (`report/ReportRows.java:43`, `:84`).
- **The null line of `RecordedChange.hiddenTempoShown`.** `plans/design-pass-12e/findings-3.md` holds it.
- **The order of the lines in `ChangeLines` and `LineRange`, which neither record checks.** No producer can reverse it. `ChangeLines.on` gives one line. `Tie.judge` gives the anchor's line and the line of an element after it (`dom/Tie.java:202`). `MeasureMapper.through` gives the line of an open mark and the line of its end, which the reader meets later (`io/musicxml/MeasureMapper.java:1294`). A guard there would be dead.
