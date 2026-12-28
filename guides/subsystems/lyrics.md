# Lyrics

Read `LyricChain` first.

## Membership

- `Script`
- `Lyric`
- `SyllableEnd`
- `SyllableText`
- `Syllabic`
- `SyllabicSequence`
- `LyricChain`
- `LyricAt`
- `LyricEdit`
- `LyricWrite`
- `LyricPosition`
- `AtRepeat`
- `GracePairLyrics`
- `LyricRun`
- `LyricLoadPass`
- `ConflictingHostSyllableException`
- `SplitWords`
- `SplitWordPrompt`
- `LyricsChange`
- `LyricsField`
- `ActiveScriptDidChangeNotification`
- `LyricEditor`
- `EditLyricAction`
- `LyricLayoutBuilder`
- `LyricBoxLayout`
- `LyricConnectorLayout`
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
- `LyricBuilder`
- `SyllabicMapping`
- `LyricNumbers`
- `StoredLyric`
- `LegacyLyricsImporter`
- `CompleteLyricsCheck`

## Rules

- Lay out, paint and edit exactly one script at a time, and never treat a second script as a row
  below the first.
- Rebuild the columns in a test that exercises a second script, because columns built for the
  first one still carry its lyrics.
- Read a lyric in a rule about a run through the run and never from the element, because the
  projection of an edit holds lyrics that its elements do not hold yet.
- Make every edit of a single lyric through `LyricChain.commit`, so the lyric editor and the
  Delete key keep the words and melismas whole by one set of rules.
- Ask `LyricPlace` whether a lyric stands on one column or on a paired grace note and its host, in
  spacing and in drawing, and never test `isGraceNote()` to place a lyric, because a grace note with no
  glissando takes its own syllable.
- Read what stands under a column in the lyric row from its `ElementColumn.LyricSlot`, in spacing and in
  drawing, and never ask the run again whether a syllable is missing, because the columns of a projected
  edit answer for the projection, and the committed line can answer differently.
- Take the mark that enters a line from the layout of the line before, at the load too, and never work it
  out from the lyrics of the line alone, because those do not always say that a melisma enters it.
- Ask through `SplitWordPrompt` before a command inserts or deletes a line, because the edit deletes
  each word that it splits.
- Continue a word and a melisma across a line break and never across a repeat, so the keys that
  continue a chain stop at a repeat, and Tab does not.
- Give no focus to a control of the main window that must work while a lyric is edited, because a loss
  of focus ends the edit.
