# The Score View

Read `ScoreView` first.

## Membership

- `ScoreView`
- `ScoreViewController`
- `ScoreViewState`
- `ScoreInputHandler`
- `InputHandlerCallback`
- `ScoreActions`
- `RenderContext`
- `songscribe.ui.component.score`

## Rules

- Register a score component's mouse listener on the component itself, never on an ancestor that
  works out where the click landed, because the toolkit hands a click to the deepest component
  under the point that has listeners.
- Enable an action only when the precondition of the request it calls holds, because the request
  exits the application on a broken precondition and nothing else guards it.
