# Step 2 references

Call sites found before phases 1 to 3 delete or move the members they call. Phase 8 reads them.

## Lyric

- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/importLine` — `canonical constructor`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/syllableText/text` — `text`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/syllableText` — `compound`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` — `canonical constructor`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` — `canonical constructor`
- `src/main/java/songscribe/layout/ElementColumn.java` — `ElementColumn/getSyllable` — `text`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java` — `ElementColumnBuilder/buildColumnForBeam/measuredLyric` — `text`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java` — `ElementColumnBuilder/buildColumnForBeam` — `text`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java` — `ElementColumnBuilder/buildColumnForBeam/syllabic` — `syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/LyricEditor/existingText` — `text`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits/candidate` — `canonical constructor`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` — `text`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitOpName/beforeText` — `text`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/existingText` — `text`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/existingSyllabic` — `syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/existingCompound` — `compound`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec` — `isCarrier()`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/syllableEnd` — `syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/syllableEnd` — `compound`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen/backSyllabic` — `syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleUnderscore` — `text`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/applyDismissAdjustment` — `syllabic`
- `src/main/java/songscribe/ui/component/score/LineComponent.java` — `LineComponent/editableLyricElement` — `text`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/syllable[0]` — `canonical constructor`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/carrier` — `carrier`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/pairedGrace/grace` — `canonical constructor`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot` — `canonical constructor`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot` — `syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/carrying` — `carrier`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/bengaliSyllable` — `canonical constructor`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/openingSyllable` — `canonical constructor`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/closingSyllable` — `canonical constructor`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/closingCarrier` — `carrier`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/syllabicAt` — `syllabic`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/orderCases` — `syllabic`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/withLyric` — `canonical constructor`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1First` — `canonical constructor`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script2` — `canonical constructor`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1Replacement` — `canonical constructor`
- `src/test/java/songscribe/io/musicxml/LyricScriptRoundTripTest.java` — `LyricScriptRoundTripTest/testALyricNumberLoadsAsItsScriptAndWritesBackWithTheSameNumber` — `text`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenOpenedOnAGraceNoteReachesPastTheHostThatCanBearNoSyllable/opening` — `canonical constructor`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAMelismaLeftOpenAtTheEndOfALineReachesItsLastCarrierPastABareColumn/carrier` — `canonical constructor`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/openingLyric` — `canonical constructor`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/closingLyric` — `canonical constructor`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/closingLyric` — `canonical constructor`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/lyricOf` — `canonical constructor`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/syllableColumn` — `canonical constructor`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/column/measured` — `text`
- `src/test/java/songscribe/layout/VoltaAlignmentFixtureTest.java` — `VoltaAlignmentFixtureTest/labelFirstNote` — `canonical constructor`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/sung` — `canonical constructor`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/carrier` — `carrier`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/pairedGraceNote` — `canonical constructor`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare` — `canonical constructor`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote` — `canonical constructor`

## LyricRun

- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite` (type Javadoc `{@link}`) — `writeLyricForScript`
- `src/main/java/songscribe/dom/StaffElement.java` — `StaffElement/putLyric` (Javadoc `{@link}`) — `writeLyricForScript`
- `src/main/java/songscribe/lint/MissingLyricCheck.java` — `MissingLyricCheck/check/carried` — `lyricSpanEnd`
- `src/main/java/songscribe/lint/MissingLyricCheck.java` — `MissingLyricCheck/check/span` — `lyricSpanEnd`
- `src/main/java/songscribe/ui/component/ScoreViewController.java` — `ScoreViewController/handleDelete` — `adjustNeighborsForLyricDeletion`
- `src/main/java/songscribe/ui/renderer/LineInvariants.java` — `LineInvariants/isLyricSpanPlaying/spanEnd` — `lyricSpanEnd`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/SpanEndCase` (Javadoc `{@link}`) — `lyricSpanEnd`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/SpanEndCase/expected` — `LyricSpanEnd`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testASpanEndsAtTheFirstOfItsFourEnds` — `lyricSpanEnd`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/spanEndCases` — `LyricSpanEnd` canonical constructor
