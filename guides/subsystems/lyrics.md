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
- `LyricsContext`
- `LyricLayoutBuilder`
- `LyricBoxLayout`
- `LyricConnectorLayout`
- `LyricEditFitCalculator`
- `LyricLift`
- `LyricMeasurement`
- `LyricRenderMetrics`
- `LyricRowGeometry`
- `LyricBoxMetrics`
- `LyricTextRenderer`
- `LyricConnectorRenderer`
- `LyricsComponent`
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
- Write a repair of a syllabic or melisma chain on `LyricChain`, never at a call site, because a
  lyric written straight onto an element escapes the modification bracket and undo misses it.
- Make every edit of a single lyric through `LyricChain.commit`, so the lyric editor and the
  Delete key keep the words and melismas whole by one set of rules.
- Ask through `SplitWordPrompt` before a command inserts or deletes a line, because the edit deletes
  each word that it splits.
- Continue a word and a melisma across a line break and never across a repeat, so the keys that
  continue a chain stop at a repeat, and Tab does not.
