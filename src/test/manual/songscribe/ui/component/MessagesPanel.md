# Messages Panel

Exercises: `ReportPanel`, `LintCallout`, `LintCalloutController`, `LineComponent`,
`LineSelectionHandler`, `LintToolTipPlacement`, `MainFrame`, `ToggleMessagesAction`,
`PlayStopAction`, `ScoreViewController`, `Fragment`, `SongStart`, `ReportStatus`

## Showing a finding in the score

Every check here starts from a new song built with these edits, which give one lint mark of
each kind: on line 1, insert four notes, the third and fourth on the same pitch, and tie the
third to the fourth; insert a left repeat between the first and second notes, with no right
repeat after it; give the first and second notes the syllable "la" and leave the third without
one; on the fourth note, add an annotation reading "D.C. al Fine". Add lines below until line 1
can be scrolled out of the window. The panel lists three lint rows.

1. Click the repeat's row. The repeat's tooltip shows below the bar, its left edge on the
   bar's left edge.
2. Click the missing-lyric row. The tooltip shows below the "?" under the third note, its
   left edge on the "?"'s left edge.
3. Click the annotation's row. The tooltip shows below the annotation text, its left edge on
   the text's left edge.
32. Zoom in until the annotation is out of view to the right while the start of line 1 is in
    view, then click the annotation's row. The score leaves a small space between the
    annotation and the right edge of the window, and the tooltip shows below the annotation,
    its left edge on the annotation's left edge.

## Hiding the tooltip

In each step that starts with a row's tooltip showing, keep the pointer in the list until the
step is done, because the selection clears when the pointer leaves the list.

9. With a row's tooltip showing, switch to another application. The tooltip hides, and on
   return the row is deselected.

## Marks in the score

14. The repeat, the missing lyric and the annotation each show a distinct mark. The missing
    lyric's mark and the annotation's mark are drawn in the lint color.
15. On a repeat bar that has a lint mark, playing draws the bar in the playing color instead
    of the lint color.

## Hover tooltip

18. Resting the pointer on a lint mark shows its tooltip below the mark's item, its left edge
    on the item's left edge. Every hover shows the same standard tooltip.
19. A mark near the bottom of the screen shows its tooltip above the item, its left edge on
    the item's left edge.
20. A mark near the right edge of the screen shows its tooltip pushed left, back onto the
    screen.

## Panel contents

27. When the song has both change rows and lint rows, the change rows are listed before the
    lint rows.

## Start of the song

31. Delete the notes before a barline, so that the barline would be first in the song. The
    panel's change row reads "Barlines at the start of the song were removed".

## Toolbar status icon

39. With a song that has a lint row, with or without change rows, the button shows the red
    speech bubble with an exclamation mark. It stays red in both the light and the dark
    theme.
41. Switch between the light and the dark theme. The empty and change-rows icons take the new
    theme's toolbar color.
