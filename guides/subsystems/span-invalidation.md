# Span Invalidation

Read `LineSpans` first.

## Membership

- `Span`
- `SpanOutcome`
- `ElementChange`
- `ProjectedElements`
- `LineSpans`
- `SpanSweep`
- `Displacement`
- `Spanning`
- `TupletValidator`
- `EndingSectionRule`
- `SpanAttachmentRule`
- `SpanLoadPass`
- `PendingSpan`
- `LineJudgedPendingSpan`
- `MarkEnds`
- `TupletLoadPass`
- `TupletContentLoadPass`
- `PendingTuplet`

## Rules

- Change a line's elements only through the `Line` primitives, never through its element list,
  because each primitive has `LineSpans` judge the spans against the change before it lands.
- Add a `Beam`, `Hairpin`, `Ending` or `Trill` to a line only from the span a `spanning` factory
  returned, because the factory judges the kind's whole invariant and the editor, the paste and
  the load must agree on it.
- Express a reshaped span as the removal of the old span and the addition of a copy, never as a
  new kind of record, because only one addition and one removal exist for every kind.
- Leave an ill-formed span to its own removal with a reason, never repair it with a second
  change to another element, because the user did not ask for that change.
- Judge a tie or an ending's repeat section in a `ModificationRule`, never in
  `Span.outcomeFor`, because neither can be decided from one line's projection.
- Remove a span the user did not ask to remove with `Span.removeReported`, because every such
  removal must reach the report.
- Count the pitched notes of a span with `Span.pitchedNoteCount`, and compare the count with the
  span kind's own minimum (`Hairpin.MIN_PITCHED_NOTES`, `Tuplet.MIN_PITCHED_NOTES`), never with a
  constant that two kinds share, because a hairpin needs two pitched notes and a tuplet needs one.
