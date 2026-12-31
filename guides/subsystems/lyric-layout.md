# Lyric Layout

Read `LyricLayoutBuilder` first.

## Membership

- `LyricLayoutBuilder`
- `LyricBoxLayout`
- `LyricConnectorLayout`
- `LineStartMarkLayout`
- `LyricLineBarIcon`
- `LyricLineBarIconRenderer`
- `LyricFitCalculator`
- `LyricLift`
- `LyricPlace`
- `LyricMeasurement`
- `LyricFontMetrics`
- `LyricRowGeometry`
- `LyricWidths`
- `LyricMetrics`
- `LyricBoxMetrics`
- `LyricTextRenderer`
- `LyricConnectorRenderer`
- `LyricBlocksComponent`

## Rules

- Rebuild the columns in a test that exercises a second script, because columns built for the
  first one still carry its lyrics.
- Ask `LyricPlace` whether a lyric stands on one column or on a paired grace note and its host, in
  spacing and in drawing, and never test `isGraceNote()` to place a lyric, because a grace note with no
  glissando takes its own syllable.
- Read what stands under a column in the lyric row from its `ElementColumn.LyricSlot`, in spacing and in
  drawing, and never ask the run again whether a syllable is missing, because the columns of a projected
  edit answer for the projection, and the committed line can answer differently.
- Ask `LyricPlace` for the room of a rest in the lyric row and for where the hyphen of an unfinished word
  ends, because spacing and drawing must agree on both.
- Put the mark of a line start at the musical start and never at the syllable behind it, on the page and
  in the open editor, because the line begins at the rest and not at the syllable.
- Take the mark that enters a line from the layout of the line before, at the load too, and never work it
  out from the lyrics of the line alone, because those do not always say that a melisma enters it.
