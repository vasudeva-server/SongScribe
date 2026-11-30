# Lyric Editor

Exercises: `LyricEditor`, `LyricLayoutBuilder`, `LyricConnectorRenderer`, `PlaybackController`,
`HorizontalSpacingCalculator`, `LyricEditFitCalculator`

Every check here uses a song of three or more lines.

## A word or a melisma across a line break

1. Type a syllable on a line's last note and press `-`. Hyphens fill the space from the syllable
   to the end of the line, as they do between two syllables, and nothing shows in front of the
   next line's first syllable.
2. On a line that ends with a note, type on its last note a syllable long enough to reach almost
   to the end of the staff, and press `-`. The line closes up so that at least one hyphen shows
   after the syllable, inside the staff. If the line cannot close up enough, the alert that the
   lyric does not fit shows and the editor stays open.
3. Do check 1 on a line whose next line is out of view. The score scrolls to show the next line
   with the editor open on its first note.
4. Play a song with a melisma that crosses a line break. On the first line, the melisma runs from
   the syllable to the end of the line. On the next line, it starts just past the staff header, where
   a tie continued from the line before starts. While any note of the melisma plays,
   on either line, the syllable and the melisma on both lines are highlighted.

## At a repeat

5. Type a syllable on the last note before a repeat and press `-`, then `_`, then `=`. Each
   beeps and changes nothing. On the first note after a repeat, with an empty editor, press `_`.
   It beeps and changes nothing.
