# Undo

Read `ModificationSession` first.

## Membership

- `ModificationSession`
- `EditSession`
- `LoadSession`
- `EditOutcome`
- `EditAnswer`
- `Mutation`
- `DocumentMutation`
- `ModificationRule`
- `ModificationRules`
- `MetronomeMarks`
- `SongDidChangeNotification`
- `EditWasRefusedNotification`
- `UndoStateDidChangeNotification`
- `UndoController`
- `MutationReplayer`
- `Replay`
- `ReplayTarget`
- `FontTarget`
- `OpNames`

## Rules

- Record every state change made inside a modification bracket as a `Mutation`, never by
  writing a collection or field directly, because undo replays the recorded batch and a
  change it did not record is silently missing from the round trip.
- Open a bracket outside the `UIAction` dispatch with `UndoController.withPendingOpName` or the
  label of `Song.withModification`, `Song.edit` or `Song.editForResult`, because a bracket that
  opens after dispatch has returned finds no name and falls back to the label derived from its
  dominant record.
- Judge state that no single change can judge in a `ModificationRule`, or in `MetronomeMarks` for
  a tempo change or a beat change, never in a record emitter, because only the close of the
  outermost bracket sees the whole edit.
- Add a `ModificationRule` only for state that cannot be judged against the projection of its
  own line, because the set is closed and nothing registers a rule from outside the model.
- Use `Song.whenAccepted` for a change to the selection, the preview element or the clipboard that
  belongs to an edit.
- Never change both a document font and a speed in one edit, because the song does not hold the
  document fonts and cannot reverse a `FontChange` in an edit that it refuses.
