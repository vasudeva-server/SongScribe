# Messages Panel

Exercises: `ReportPanel`, `LintCallout`, `LintCalloutController`, `LineComponent`,
`LineSelectionHandler`, `LintToolTipPlacement`, `MainFrame`, `ToggleMessagesAction`,
`PlayStopAction`, `ScoreViewController`, `Fragment`, `SongStart`, `ReportStatus`, `ReportRows`

## The song for checks 9 and 14

These checks start from a new song built with these edits, which give one lint mark of each
kind: on line 1, insert four notes, the third and fourth on the same pitch, and tie the third
to the fourth; insert a left repeat between the first and second notes, with no right repeat
after it; give the first and second notes the syllable "la" and leave the third without one; on
the fourth note, add an annotation reading "D.C. al Fine". The panel lists three lint rows.

## Hiding the tooltip

In each step that starts with a row's tooltip showing, keep the pointer in the list until the
step is done, because the selection clears when the pointer leaves the list.

9. With a row's tooltip showing, switch to another application. The tooltip hides, and on
   return the row is deselected.

## Marks in the score

14. The repeat, the missing lyric and the annotation each show a distinct mark.

## Hover tooltip

18. Every hover on a lint mark shows the same standard tooltip.
