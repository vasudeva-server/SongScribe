# Undo

Read `ModificationSession` first.

## Membership

- `ModificationSession`
- `EditOutcome`
- `songscribe.message.mutation`
- `ModificationRule`
- `ModificationRules`
- `DeliveredEdit`
- `MutationReplayer`
- `ProvisionalInsertion`
- `ProvisionalPitchShift`
- `ElementWrite`
- `SongDidChangeNotification`
- `EditWasRefusedNotification`
- `OpName`
- `EditListener`
- `ModifiedStateDidChangeNotification`
- `songscribe.undo`
- `UndoRedoAction`

## Rules

- Judge state that no single change can judge in a `ModificationRule`, in `MetronomeMarks` for a
  tempo change or a beat change, or in `LineStarts` for a line start and its barline, never in a
  record emitter, because only the close of the outermost bracket sees the whole edit.
- Add a `ModificationRule` only for state that cannot be judged against the projection of its
  own line.
- Write an element that is on a line only through `Line.write` with `ElementWrite` values, because
  the write names the field it changes, and the record, the span sweep, the key maintenance and the
  chain walk read the field and nothing else. Write an element that is on no line, or a clone, with
  `ElementWrite.writeDetached` or `ElementWrite.applied`.
- Show a change that undo does not know yet only through `ProvisionalInsertion` or
  `ProvisionalPitchShift`, because each ends in a commit that records the whole change as one undo
  step. Add a cancel to the type, never a second live write in the UI.
- Name the undo step of an edit of `MusicEditOperations` where the edit opens its bracket, and
  never in the action that calls it, because a key binding or a second caller reaches the same edit
  without that action.
- Never give a switch over `Mutation` a `default` arm, because a new record must fail to compile at
  each consumer until that consumer classifies it.
- Record an `AccidentalRestamp` only for a state that the chain walk decided, and an accidental that
  the notator chose as an `ElementWrite`, because a restamp never names an undo step that holds a
  change of another kind, and takes the label of the change that caused it.
- Ask the `MutationBatch` of a `SongDidChangeNotification` which lines the change touched or
  deleted and whether it holds a kind of record (`linesTouched`, `deletes`, `hasMutationOf`),
  because a handler that repeats the loop gives the partition of `Mutation` a second reading.
