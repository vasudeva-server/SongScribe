# Design pass 9, step 4: references

One line per reference: file, referencing symbol, member referenced. References in `plans/` are left out.

## `dom/Lyric.java`

### `Lyric/Syllabic`

- `src/main/java/songscribe/dom/SyllableEnd.java` — `SyllableEnd/syllabicAfter` — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/SyllabicSequence.java` — `SyllabicSequence/advance` — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/SyllabicSequence.java` — `SyllabicSequence/advance/syllabics` — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/MeasureBuilder.java` — `MeasureBuilder/appendElementContent/syllabics` — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forSyllabic/syllabic` — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics/syllabics` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/InsertedRunCase/expectedSyllabic` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/insertedRunCases` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnElementThatCanTakeNoSyllableLeavesAWordWhole` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInterruptingElementBreaksTheWord` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/lineBreakInsertions` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInsertionAtALineBreakBreaksAWordCrossingItAsWithinALineAndUndoRestoresTheWord` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/Probe/syllabic` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/LineBreakInsertion/openingSyllabic` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/LineBreakInsertion/closingSyllabic` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllabicAt[0]` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllabicAt[1]` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllabicAt[2]` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllabicAt[2]/found` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/WriteCase/expectedSuccessor` — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` — `Lyric/Syllabic`

### `Lyric/Extend`

- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric/extend` — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/link[0]` — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType/link` — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType` — `Lyric/Extend`
- `src/test/java/songscribe/e2e/LyricEditorAcrossLineBreakTest.java` — `LyricEditorAcrossLineBreakTest/testTheEditorsKeysCrossALineBreak` — `Lyric/Extend`
- `src/test/java/songscribe/e2e/LyricEditorAcrossLineBreakTest.java` — `LyricEditorAcrossLineBreakTest/extendOn` — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType/link` — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType` — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/startElement11` — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/lyricExtend` — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11/carrierEnd` — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaFromALinesLastNoteClosesOnTheNextLine` — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaExtendedBackFromALinesFirstNoteRunsFromTheLyricOnTheLineBefore` — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnElementThatCanTakeNoSyllableLeavesAMelismaRunning` — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInterruptingElementBreaksTheMelisma` — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/Probe/extend` — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/extendAt` — `Lyric/Extend`

### `Lyric/stripCompoundMarker`

- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric/stripped` — `Lyric/stripCompoundMarker`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11/stripped` — `Lyric/stripCompoundMarker`

### `Lyric/StrippedText`

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/stripCompoundMarker` — `Lyric/StrippedText`

### `Lyric/COMPOUND_WORD_MARKER`

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/COMPOUND_WORD_MARKERS` — `Lyric/COMPOUND_WORD_MARKER`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/syllableText` — `Lyric/COMPOUND_WORD_MARKER`

### `Lyric/LEGACY_COMPOUND_WORD_MARKER`

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/COMPOUND_WORD_MARKERS` — `Lyric/LEGACY_COMPOUND_WORD_MARKER`

### `Lyric/COMPOUND_WORD_MARKERS`

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/stripCompoundMarker` — `Lyric/COMPOUND_WORD_MARKERS`

### `Lyric/Syllable/sustainsMelisma`

- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/extendAt` — `Lyric/Syllable/sustainsMelisma`

### `Lyric/Carrier/sustainsMelisma`

- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/extendAt` — `Lyric/Carrier/sustainsMelisma`

## `dom/SyllableEnd.java`

### `SyllableEnd/startsMelisma`

- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/opensLyricSpan` — `SyllableEnd/startsMelisma`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText` — `SyllableEnd/startsMelisma`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics` — `SyllableEnd/startsMelisma`

## `dom/LyricRun.java`

### `LyricRun/opensLyricSpan`

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpan` — `LyricRun/opensLyricSpan`

### `LyricRun/PairMelisma`

- `src/main/java/songscribe/dom/GracePairLyrics.java` — `GracePairLyrics/pairMelisma` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `//Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-9/src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build/placeholderXSs` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `//Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-9/src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `HorizontalSpacingCalculator/graceLyricLeftOffsetSs[0]/link[0]` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `HorizontalSpacingCalculator/graceLyricLeftOffsetSs[0]/contentWidthSs` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `HorizontalSpacingCalculator/GraceSyllable/pairMelisma` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `HorizontalSpacingCalculator/graceLyricRightInkSs` — `LyricRun/PairMelisma`
- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `HorizontalSpacingCalculator/graceHostPairMelisma` — `LyricRun/PairMelisma`

### `LyricRun/moveHostSyllablesToGrace`

- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/repairGraceHostMelismas` — `LyricRun/moveHostSyllablesToGrace`
- `src/main/java/songscribe/ui/edit/GraceModeManager.java` — `GraceModeManager/enterGraceNotePaired` — `LyricRun/moveHostSyllablesToGrace`

### `LyricRun/syncGraceHostMelisma`

- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/repairGraceHostMelismas/link` — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/repairGraceHostMelismas` — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/moveHostSyllableToGrace/link` — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakChainAtCurrentElement` — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/edit/GraceModeManager.java` — `GraceModeManager/enterGraceNotePaired` — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/SlideOperations.java` — `SlideOperations/applySlides` — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/component/ScoreViewController.java` — `ScoreViewController/deleteSelectedTarget` — `LyricRun/syncGraceHostMelisma`

### `LyricRun/scripts`

- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/settleChainsAcross` — `LyricRun/scripts`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/endDanglingChains` — `LyricRun/scripts`

## `dom/LyricChain.java`

### `LyricChain/removeLyric`

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` — `LyricChain/removeLyric`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/tearDownPairMelisma` — `LyricChain/removeLyric`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/syncGraceHostMelisma` — `LyricChain/removeLyric`

### `LyricChain/adjustNeighborsForLyricDeletion`

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/applyDismissAdjustment` — `LyricChain/adjustNeighborsForLyricDeletion`
- `src/main/java/songscribe/ui/component/ScoreViewController.java` — `ScoreViewController/handleDelete` — `LyricChain/adjustNeighborsForLyricDeletion`

### `LyricChain/clearForwardCarriers`

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakChainAtCurrentElement` — `LyricChain/clearForwardCarriers`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` — `LyricChain/clearForwardCarriers`

### `LyricChain/breakChainAtCurrentElement`

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/breakChainCommitAndAdvance` — `LyricChain/breakChainAtCurrentElement`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` — `LyricChain/breakChainAtCurrentElement`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/applyDismissAdjustment` — `LyricChain/breakChainAtCurrentElement`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakMelismaChain` — `LyricChain/breakChainAtCurrentElement`

### `LyricChain/hyphenChainPredecessor`

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/derivePlaceholder` — `LyricChain/hyphenChainPredecessor`

### `LyricChain/breakMelismaChain`

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` — `LyricChain/breakMelismaChain`

### `LyricChain/nextSyllableSlot`

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/forwardStretch/reached` — `LyricChain/nextSyllableSlot`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/nextSyllableSlot` — `LyricChain/nextSyllableSlot`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/link[0]` — `LyricChain/nextSyllableSlot`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testTheNextSyllableSlotCrossesALineBreakAndStopsAtARepeat` — `LyricChain/nextSyllableSlot`

### `LyricChain/write`

- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/link` — `LyricChain/write`
- `src/main/java/songscribe/dom/StaffElement.java` — `StaffElement/putLyric/link[3]` — `LyricChain/write`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/link[2]` — `LyricChain/write`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAWrittenSyllableSetsTheNextSyllableOnTheNextLineToContinueOrBeginAWord` — `LyricChain/write`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` — `LyricChain/write`

## `ui/component/LyricTargetResolver.java`

### `LyricTargetResolver (class)`

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/findNextEligible` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/findPreviousEligible` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/component/ScoreView.java` — `ScoreView/editLyricOnSelection/targetIndex` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/action/EditLyricAction.java` — `//Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-9/src/main/java/songscribe/ui/action/EditLyricAction.java` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/action/EditLyricAction.java` — `EditLyricAction/enableFromSelection` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/action/EditLyricAction.java` — `EditLyricAction/performAction/targetIndex` — `LyricTargetResolver`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/link[0]` — `LyricTargetResolver`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/link[1]` — `LyricTargetResolver`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/testTheNextElementThatCanBearASyllableIsFoundOnWhateverLineItIs` — `LyricTargetResolver`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/testThePreviousElementThatCanBearASyllableIsFoundOnWhateverLineItIs` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/component/score/LineComponent.java` — `//Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-9/src/main/java/songscribe/ui/component/score/LineComponent.java` — `LyricTargetResolver`
- `src/main/java/songscribe/ui/component/score/LineComponent.java` — `LineComponent/editLyricOnDoubleClickedElement/targetIndex` — `LyricTargetResolver`

### `LyricTargetResolver/resolveLyricTarget`

- `src/main/java/songscribe/ui/component/LyricTargetResolver.java` — `LyricTargetResolver (class Javadoc link)` — `LyricTargetResolver/resolveLyricTarget`
- `src/main/java/songscribe/ui/component/ScoreView.java` — `ScoreView/editLyricOnSelection` — `LyricTargetResolver/resolveLyricTarget`
- `src/main/java/songscribe/ui/action/EditLyricAction.java` — `EditLyricAction/enableFromSelection` — `LyricTargetResolver/resolveLyricTarget`
- `src/main/java/songscribe/ui/action/EditLyricAction.java` — `EditLyricAction/performAction` — `LyricTargetResolver/resolveLyricTarget`
- `src/main/java/songscribe/ui/component/score/LineComponent.java` — `LineComponent/editLyricOnDoubleClickedElement` — `LyricTargetResolver/resolveLyricTarget`

### `LyricTargetResolver/findNextEligible`

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/findNextEligible` — `LyricTargetResolver/findNextEligible`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` — `LyricTargetResolver/findNextEligible`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/link[0] (class Javadoc)` — `LyricTargetResolver/findNextEligible`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/testTheNextElementThatCanBearASyllableIsFoundOnWhateverLineItIs` — `LyricTargetResolver/findNextEligible`

### `LyricTargetResolver/findPreviousEligible`

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/findPreviousEligible` — `LyricTargetResolver/findPreviousEligible`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/link[1] (class Javadoc)` — `LyricTargetResolver/findPreviousEligible`
- `src/test/java/songscribe/ui/component/LyricTargetResolverTest.java` — `LyricTargetResolverTest/testThePreviousElementThatCanBearASyllableIsFoundOnWhateverLineItIs` — `LyricTargetResolver/findPreviousEligible`

### `LyricTargetResolver/canBearSyllable`

- `src/main/java/songscribe/ui/component/LyricTargetResolver.java` — `LyricTargetResolver/findNextEligible` — `LyricTargetResolver/canBearSyllable`
- `src/main/java/songscribe/ui/component/LyricTargetResolver.java` — `LyricTargetResolver/findPreviousEligible` — `LyricTargetResolver/canBearSyllable`

## `io/musicxml/SyllabicMapping.java`

### `SyllabicMapping/continuesWord`

- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` — `SyllabicMapping/continuesWord`

## `io/StaffElementIO.java`

### `StaffElementIO/StaffElementReader/syllableContinuesWord`

- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` — `StaffElementIO/StaffElementReader/syllableContinuesWord`

### `StaffElementIO/parseExtendType`

- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/startElement11` — `StaffElementIO/parseExtendType`

## `io/musicxml/LyricBuilder.java`

### `LyricBuilder/syllableText`

- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics` — `LyricBuilder/syllableText`
