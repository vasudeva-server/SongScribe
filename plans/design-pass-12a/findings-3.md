# Design pass 12a — Change report entries: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

Item numbers are those of the step 3 findings of row 12 before the row was split. An item that this document names and does not hold is in `plans/design-pass-<row>/findings-3.md`: item 9 in `12a`; items 10, 13, 14, 15 and 18 in `12b`; items 5 and 8 in `12c`; items 11, 12b and 12c in `12d`; items 1 to 4, 6, 7, 12a, 16 and 17 in `12e`. When that row is closed, the register's *Carry-forward findings* holds its decision. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| Types introduced | 1 | `ChangeReason` (item 9) |

## Decisions

None.

## Confirmations

### 9. A typed reason for each change in the report

A `String` carries the reason through `SpanOutcome.Remove`, `Spanning.Refused`, `TupletValidator.Result.Invalid`, `LineSpans.Removal`, `PasteSpanReconciliation.LostSpan`, `Fragment.StrandedSpan.reasonKey`, `Span.removeReported`, `reportedAs`, `reportedAt` and `outcomeWhen`, the `illFormedReason` of `Ending` and `Trill`, `RecordedChange.attachmentRemoved`, `MetronomeMarks.remove`, and the enums `Tie.Judgment.Reason` and `MeasureMapper.Damage`. At one point on the way it changes from a string key to resolved text, with the same type. Any string compiles at each of those places.

The correct structure:

- `ChangeReason`, a sealed interface in `dom` that answers its text. One enum holds each other reason with no argument. A record holds each reason with arguments: a date that is no date, a date that was kept in part, a date out of the range of its person, and the derived ratio of a tuplet.
- Each member in the list above takes or holds a `ChangeReason`.
- An owner that has its own list of reasons keeps its enum, and the enum is a kind of `ChangeReason`. These are `Tie.Judgment.Reason`, `TupletValidator.Reason` and `MeasureMapper.Damage`. The last one moves to `dom` as `MarkDamage`, because a sealed interface permits only types of its own package.
- `RecordedChange` becomes a final class with no public constructor. It has one factory for each kind of change, and the factory states the heading with its reason. The five producers that build one outside `Span` and `Spanning` get a factory: a removed tie, a removed breath mark, a removed final barline, an updated tuplet, and a damaged mark of a file. The last one takes the heading of the mark's kind and a `MarkDamage`, because each kind of mark can be damaged in several ways. So only a damage can stand beside a heading that the caller chooses.
- `ReportedChange` holds the `ChangeReason` in place of its text, and `ReportRows` resolves the text, as it does for the heading.

A record is ruled out for `RecordedChange`: the canonical constructor of a public record is public, so any package can pair any heading with any reason. The final class has a `toString`, because `MeasureMapper.drop` logs the entry. It has no `equals`, because `ChangeReport.Builder` only appends entries. `ReportedChange` stays a record.

For `LineRange`, `ChangeReport.Builder.resolve` asks each line for its `index()`. A line that left the song is then refused, where `List.indexOf` gives -1 and the panel shows "Line 0". The builder needs no song, so its constructor loses the parameter. The builder resolves the lines in `EditSession.deliver`, so that refusal would cost the edit its undo step and its notification. I found no producer of such a line, and `Song.report` already states that the caller names no line that the same edit removes.

### What stays, and the defects

- **`@Nullable`s that stay.** The place of a `RecordedChange` and of a `ReportedChange`. Each is honestly partial.
