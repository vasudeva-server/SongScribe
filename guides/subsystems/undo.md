# Undo

Read `ModificationSession` first.

## Membership

- `ModificationSession`
- `EditOutcome`
- `EditAnswer`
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
- `UndoStateDidChangeNotification`
- `songscribe.undo`
- `UndoRedoAction`

## Rules

- Judge state that no single change can judge in a `ModificationRule`, or in `MetronomeMarks` for
  a tempo change or a beat change, never in a record emitter, because only the close of the
  outermost bracket sees the whole edit.
- Add a `ModificationRule` only for state that cannot be judged against the projection of its
  own line.
