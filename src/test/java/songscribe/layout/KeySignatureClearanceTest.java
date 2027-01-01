/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.layout;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Attachment;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Direction;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.LineDraft;
import songscribe.dom.NoteElement;
import songscribe.dom.OffsetMark;
import songscribe.dom.Song;
import songscribe.dom.SongFactory.LineBuilder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.smufl.BBox;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.MID_LINE_KEY_CHANGE_INDEX;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.noteLine;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * A hairpin, a dynamic, an ending, a tempo change, a beat change or an annotation above the staff
 * stands clear of the ink of every key sign under it: the signs of a key change inside a line, of a
 * cautionary, and of the key signature that opens a line. With no mark over them, the signs of a key
 * change and of a cautionary add nothing to the height of their line, above or below, and the credits
 * ignore them.
 */
class KeySignatureClearanceTest extends UnitTest {

    /** Reaches from the last note of a short line past the end of the staff. */
    private static final String LONG_TEXT = "molto ".repeat(40);

    private static final int NOTE_BEFORE_KEY_CHANGE_INDEX = 0;

    private static final int NOTE_AFTER_KEY_CHANGE_INDEX = MID_LINE_KEY_CHANGE_INDEX + 1;

    /** After the note behind the key change, a repeat and one more note follow. */
    private static final int SECOND_ENDING_NOTE_INDEX = NOTE_AFTER_KEY_CHANGE_INDEX + 2;

    /** Its stem points down, and reaches lower than every key sign. */
    private static final StaffPosition STEM_DOWN_POSITION = StaffPosition.MIDDLE_LINE;

    /** Its stem points up, so its notehead is the lowest ink of the note. */
    private static final StaffPosition STEM_UP_POSITION = new StaffPosition(1);

    private record KeyChangeCase(Key source, Key target) {

        /** The signs of a key change and of a cautionary are the same. */
        Key.AccidentalRun signs() {
            return target.signatureRunFrom(source);
        }

        @Override
        public String toString() {
            return source + " to " + target;
        }
    }

    static Stream<KeyChangeCase> keyChangeCases() {
        return Stream.of(Key.values()).flatMap(source -> Stream.of(Key.values())
            .filter(target -> target != source)
            .map(target -> new KeyChangeCase(source, target)));
    }

    /** Draws the highest sharp that a key signature can have, as its last sign. */
    private static final KeyChangeCase HIGHEST_SHARP = new KeyChangeCase(Key.NO_ACCIDENTALS, Key.THREE_SHARPS);

    /** Draws the highest flat that a key signature can have, as its last sign. */
    private static final KeyChangeCase HIGHEST_FLAT = new KeyChangeCase(Key.NO_ACCIDENTALS, Key.TWO_FLATS);

    /** Draws the highest natural that a cancellation can have, as its last sign. */
    private static final KeyChangeCase HIGHEST_NATURAL = new KeyChangeCase(Key.THREE_SHARPS, Key.NO_ACCIDENTALS);

    /**
     * Where the key signs stand. No line with a mark is the first of its song, because the song's
     * tempo mark and the credits on that one would push the mark up.
     */
    private enum SignPlace {

        KEY_CHANGE("a key change", List.of(HIGHEST_SHARP, HIGHEST_FLAT, HIGHEST_NATURAL)) {
            @Override
            Line lineFor(KeyChangeCase keys) {
                return lineWithKeyChange(keys, 0);
            }

            @Override
            List<BBox> signsSs(Line line, LayoutResult layout) {
                return keyChangeInkSs(line, layout);
            }
        },

        /** Every gap is at its least, so that a mark of a fixed width reaches over a sign. */
        KEY_CHANGE_ON_A_FULL_LINE("a key change on a full line", KEY_CHANGE.keys) {
            @Override
            Line lineFor(KeyChangeCase keys) {
                return LineLayouts.overfullSong(
                    fillerCount -> lineWithKeyChange(keys, fillerCount).getSong(), 1).getLine(1);
            }

            @Override
            List<BBox> signsSs(Line line, LayoutResult layout) {
                return keyChangeInkSs(line, layout);
            }
        },

        CAUTIONARY("a cautionary", KEY_CHANGE.keys) {
            @Override
            Line lineFor(KeyChangeCase keys) {
                return songOfThreeLines(keys, STEM_DOWN_POSITION).getLine(1);
            }

            @Override
            List<BBox> signsSs(Line line, LayoutResult layout) {
                return cautionaryInkSs(layout);
            }
        },

        /** A line never opens with naturals. */
        OPENING_KEY_SIGNATURE("the key signature that opens the line", List.of(HIGHEST_SHARP, HIGHEST_FLAT)) {
            @Override
            Line lineFor(KeyChangeCase keys) {
                return buildSong(noteLine(keys.source()), noteLine(keys.target())).getLine(1);
            }

            @Override
            List<BBox> signsSs(Line line, LayoutResult layout) {
                var staffHeader = layout.staffHeader();

                return inkSs(staffHeader.key().signatureRun(), staffHeader.keySignatureXSs());
            }
        };

        private final String description;
        private final List<KeyChangeCase> keys;

        SignPlace(String description, List<KeyChangeCase> keys) {
            this.description = description;
            this.keys = keys;
        }

        abstract Line lineFor(KeyChangeCase keys);

        abstract List<BBox> signsSs(Line line, LayoutResult layout);
    }

    /** @param addTo gives the mark to a line that {@link SignPlace#lineFor} answers */
    private record MarkOverSigns(String mark, SignPlace place, Function<Line, OffsetMark> addTo) {}

    private record ClearanceCase(MarkOverSigns marked, KeyChangeCase keys) {

        @Override
        public String toString() {
            return marked.mark() + " over " + marked.place().description + ", " + keys;
        }
    }

    static Stream<ClearanceCase> clearanceCases() {
        return marksOverSigns().flatMap(
            marked -> marked.place().keys.stream().map(keys -> new ClearanceCase(marked, keys)));
    }

    private static Stream<MarkOverSigns> marksOverSigns() {
        return Stream.of(
            new MarkOverSigns("a hairpin", SignPlace.KEY_CHANGE, line -> addInEdit(line.getSong(),
                () -> hairpinOver(line, Hairpin.Kind.CRESCENDO,
                    new ElementRange(NOTE_BEFORE_KEY_CHANGE_INDEX, NOTE_AFTER_KEY_CHANGE_INDEX)))),
            new MarkOverSigns("a dynamic", SignPlace.KEY_CHANGE_ON_A_FULL_LINE, line -> attach(
                line, NOTE_AFTER_KEY_CHANGE_INDEX,
                new DynamicAttachment(DynamicAttachment.DynamicType.MEZZO_PIANO))),
            new MarkOverSigns("an ending", SignPlace.KEY_CHANGE, line -> addInEdit(line.getSong(),
                () -> endingOver(line, new ElementRange(MID_LINE_KEY_CHANGE_INDEX - 1, SECOND_ENDING_NOTE_INDEX)))),
            new MarkOverSigns("a tempo change", SignPlace.KEY_CHANGE,
                KeySignatureClearanceTest::attachLongTempoChange),
            new MarkOverSigns("a beat change", SignPlace.KEY_CHANGE_ON_A_FULL_LINE, line -> attach(
                line, NOTE_BEFORE_KEY_CHANGE_INDEX,
                new BeatChangeAttachment(new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)))),
            new MarkOverSigns("an annotation", SignPlace.KEY_CHANGE,
                line -> attachLongAnnotation(line, Annotation.Alignment.LEFT)),
            new MarkOverSigns("a tempo change", SignPlace.CAUTIONARY,
                KeySignatureClearanceTest::attachLongTempoChange),
            new MarkOverSigns("an annotation", SignPlace.CAUTIONARY,
                line -> attachLongAnnotation(line, Annotation.Alignment.LEFT)),
            new MarkOverSigns("a centered annotation", SignPlace.OPENING_KEY_SIGNATURE,
                line -> attachLongAnnotation(line, Annotation.Alignment.CENTER)),
            new MarkOverSigns("a right-aligned annotation", SignPlace.OPENING_KEY_SIGNATURE,
                line -> attachLongAnnotation(line, Annotation.Alignment.RIGHT))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clearanceCases")
    void testAMarkStandsClearOfTheKeySignsUnderIt(ClearanceCase testCase) {
        var marked = testCase.marked();
        var place = marked.place();
        var line = place.lineFor(testCase.keys());
        var mark = marked.addTo().apply(line);

        var layout = LineLayouts.layOut(line);

        assertClear(
            regionsSs(layout.decorationLayouts().requireDecorationLayout(mark)), place.signsSs(line, layout));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheSignsOfAKeyChangeWithNoMarkOverThemAddNoHeight(KeyChangeCase testCase) {
        assertThat(layOutKeyChange(testCase, STEM_DOWN_POSITION).aboveMidlineSs())
            .isEqualTo(layOutBarlineOnly(testCase, STEM_DOWN_POSITION).aboveMidlineSs());

        var changed = layOutKeyChange(testCase, STEM_UP_POSITION);
        assertSignsBelowTheStaffReachPastTheNotes(testCase, changed);
        assertThat(changed.belowMidlineSs())
            .isEqualTo(layOutBarlineOnly(testCase, STEM_UP_POSITION).belowMidlineSs());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheSignsOfACautionaryWithNoMarkOverThemAddNoHeight(KeyChangeCase testCase) {
        var noChange = new KeyChangeCase(testCase.source(), testCase.source());
        var changedAbove = layOutSecondOfThreeLines(testCase, STEM_DOWN_POSITION);
        assertThat(changedAbove.cautionaryPlacement()).isNotNull();
        assertThat(changedAbove.aboveMidlineSs())
            .isEqualTo(layOutSecondOfThreeLines(noChange, STEM_DOWN_POSITION).aboveMidlineSs());

        var changedBelow = layOutSecondOfThreeLines(testCase, STEM_UP_POSITION);
        assertSignsBelowTheStaffReachPastTheNotes(testCase, changedBelow);
        assertThat(changedBelow.belowMidlineSs())
            .isEqualTo(layOutSecondOfThreeLines(noChange, STEM_UP_POSITION).belowMidlineSs());
    }

    @Test
    void testTheKeyChangeCasesHoldASignThatReachesBelowTheStaff() {
        assertThat(keyChangeCases())
            .as("the checks of the height below the staff reach the case only with such a sign")
            .anyMatch(testCase -> lowestInkYSs(testCase.signs()) > Staff.STAFF_HALF_SS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheCreditsIgnoreTheSignsOfACautionaryUnderThem(KeyChangeCase testCase) {
        var changed = firstLineWithCautionary(testCase.source(), testCase.target());
        var unchanged = firstLineWithCautionary(testCase.source(), testCase.source());

        assertCreditsReachOver(changed, cautionaryInkSs(changed));
        assertThat(creditsOf(changed).ySs()).isEqualTo(creditsOf(unchanged).ySs());
    }

    /**
     * The line is filled with notes in front of the key change, which puts the key change under the credits at
     * the end of the staff, and past the tempo mark, which would else rise over the signs.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheCreditsIgnoreTheSignsOfAKeyChangeUnderThem(KeyChangeCase testCase) {
        var notesInFront = mostNotesInFrontOfKeyChange(testCase);
        var changedLine = LineLayouts.atLeastLineWidth(() -> firstLineWithKeyChange(testCase, notesInFront));
        var unchangedLine = LineLayouts.atLeastLineWidth(() -> buildSong(line -> {
            line.line().setKey(testCase.source());
            appendCrotchets(line, notesInFront);
            line.append(crotchet());
            line.append(singleBarline());
            line.append(crotchet());
        }).getLine(0));

        var changed = LineLayouts.layOut(changedLine);
        var keyChange = (KeyChangeElement) changedLine.getElement(notesInFront + MID_LINE_KEY_CHANGE_INDEX);

        assertCreditsReachOver(changed, inkSs(keyChange.drawnRun(), changed.getElementXSs(keyChange)));
        assertThat(creditsOf(changed).ySs()).isEqualTo(creditsOf(LineLayouts.layOut(unchangedLine)).ySs());
    }

    private static LayoutResult firstLineWithCautionary(Key firstKey, Key nextKey) {
        return LineLayouts.layOut(buildSong(noteLine(firstKey), noteLine(nextKey)).getLine(0));
    }

    /** The most notes with which {@link #firstLineWithKeyChange} fits at the least line width. */
    private static int mostNotesInFrontOfKeyChange(KeyChangeCase keys) {
        return LineLayouts.fewestFillers(
            count -> !LineLayouts.committedLineFits(firstLineWithKeyChange(keys, count))) - 1;
    }

    /** The first line of a song: {@code notesInFront} notes, then a key change with a note on each side. */
    private static Line firstLineWithKeyChange(KeyChangeCase keys, int notesInFront) {
        return buildSong(line -> {
            line.line().setKey(keys.source());
            appendCrotchets(line, notesInFront);
            notesAroundKeyChange(line, keys.target());
        }).getLine(0);
    }

    private static void appendCrotchets(LineDraft line, int count) {
        for (var i = 0; i < count; i++) {
            line.append(crotchet());
        }
    }

    private static DecorationLayout creditsOf(LayoutResult layout) {
        var credits = layout.decorationLayouts().attribution();
        assertThat(credits).isNotNull();

        return credits;
    }

    private static void assertCreditsReachOver(LayoutResult layout, List<BBox> signsSs) {
        var creditsSs = boxSs(creditsOf(layout));

        assertThat(signsSs)
            .as("the fixture reaches the case only if the credits reach over a sign")
            .anyMatch(signSs -> isOver(creditsSs, signSs));
    }

    /** One note on each line, at {@code position}. The second line inherits the key of the first. */
    private static Song songOfThreeLines(KeyChangeCase keys, StaffPosition position) {
        return buildSong(
            line -> {
                line.line().setKey(keys.source());
                line.append(note(position.value()));
            },
            line -> line.append(note(position.value())),
            line -> {
                line.line().setKey(keys.target());
                line.append(note(position.value()));
            });
    }

    private static LayoutResult layOutSecondOfThreeLines(KeyChangeCase keys, StaffPosition position) {
        return LineLayouts.layOut(songOfThreeLines(keys, position).getLine(1));
    }

    /** The second line of a song, whose tempo mark and credits can stand over the signs of its first. */
    private static LayoutResult layOutAfterTheFirst(KeyChangeCase keys, LineBuilder second) {
        return LineLayouts.layOut(buildSong(noteLine(keys.source()), second).getLine(1));
    }

    private static LayoutResult layOutKeyChange(KeyChangeCase keys, StaffPosition position) {
        return layOutAfterTheFirst(keys, line -> notesAroundKeyChange(line, keys.target(), position));
    }

    /** The line of {@link #layOutKeyChange} without its key change. */
    private static LayoutResult layOutBarlineOnly(KeyChangeCase keys, StaffPosition position) {
        return layOutAfterTheFirst(keys, line -> {
            line.append(note(position.value()));
            line.append(singleBarline());
            line.append(note(position.value()));
        });
    }

    /** @param layout of a line whose first element is a note, and whose other notes are at its position */
    private static void assertSignsBelowTheStaffReachPastTheNotes(KeyChangeCase keys, LayoutResult layout) {
        var lowestSignYSs = lowestInkYSs(keys.signs());

        if (lowestSignYSs > Staff.STAFF_HALF_SS) {
            var note = (NoteElement) layout.line().getElement(0);
            var headBottomYSs = note.getStaffPosition().toSs() + note.getType().getNoteheadBottomOffsetSs();
            var lowestNoteInkYSs = Math.max(headBottomYSs, layout.requireStemLayout(note).tipYSs());

            assertThat(lowestSignYSs)
                .as("the fixture reaches the case only if the sign reaches lower than the notes")
                .isGreaterThan(lowestNoteInkYSs);
        }
    }

    /** @return 0 when {@code run} holds no sign */
    private static double lowestInkYSs(Key.AccidentalRun run) {
        return run.accidentals().stream()
            .mapToDouble(accidental -> accidental.inkBoundsSs().bottomSs())
            .max()
            .orElse(0);
    }

    /**
     * The second line of a song: a note, a barline, the key change, a note, a repeat that closes the
     * section, two notes, and the fillers.
     */
    private static Line lineWithKeyChange(KeyChangeCase keys, int fillerCount) {
        return buildSong(noteLine(keys.source()), line -> {
            notesAroundKeyChange(line, keys.target());
            line.append(repeatRight());
            line.append(crotchet());
            line.append(crotchet());
            LineLayouts.fillers(fillerCount).forEach(line::append);
        }).getLine(1);
    }

    private static OffsetMark attach(Line line, int noteIndex, Attachment attachment) {
        line.getSong().withModification(
            () -> line.write(line.getElement(noteIndex), new ElementWrite.PutAttachment(attachment)));

        return attachment;
    }

    /** On the first note of {@code line}, from which the text runs right. */
    private static OffsetMark attachLongTempoChange(Line line) {
        // Not the speed of the song, because the edit removes a tempo change that changes no speed.
        return attach(line, 0, new TempoChangeAttachment(new Tempo(
            BeatUnit.CROTCHET, new BeatsPerMinute(BeatsPerMinute.MAX), new TempoMarking.TextOnly(LONG_TEXT))));
    }

    /** On the first note of {@code line}. */
    private static OffsetMark attachLongAnnotation(Line line, Annotation.Alignment alignment) {
        return attach(line, 0, new AnnotationAttachment(Annotation.of(LONG_TEXT, alignment, Direction.UP)));
    }

    private static List<BBox> keyChangeInkSs(Line line, LayoutResult layout) {
        var keyChange = (KeyChangeElement) line.getElement(MID_LINE_KEY_CHANGE_INDEX);

        return inkSs(keyChange.drawnRun(), layout.getElementXSs(keyChange));
    }

    private static List<BBox> cautionaryInkSs(LayoutResult layout) {
        var placement = layout.cautionaryPlacement();
        assertThat(placement).isNotNull();

        return inkSs(placement.run(), placement.accidentalsXSs());
    }

    private static List<BBox> inkSs(Key.AccidentalRun run, double leftXSs) {
        return run.accidentals().stream()
            .map(accidental -> accidental.inkBoundsSs().translateXSs(leftXSs))
            .toList();
    }

    private static BBox boxSs(DecorationLayout placed) {
        return new BBox(
            placed.xSs(), placed.ySs(), placed.xSs() + placed.widthSs(), placed.ySs() + placed.heightSs());
    }

    private static List<BBox> regionsSs(DecorationLayout placed) {
        return switch (placed) {
            case DecorationLayout.Typeset<?> typeset -> regionsSs(typeset.content().regions(), placed);
            case DecorationLayout.Volta volta -> regionsSs(volta.brackets().collisionRegions(), placed);
            case DecorationLayout.Plain plain -> List.of(boxSs(plain));
            case TupletGeometry.PlacedMark ignored ->
                throw new IllegalArgumentException("no case of this test holds a tuplet");
        };
    }

    private static List<BBox> regionsSs(MarkRegions regions, DecorationLayout placed) {
        return regions.all().stream()
            .map(region -> {
                var footprint = region.footprintAt(placed.xSs());

                return new BBox(
                    footprint.xSs(),
                    placed.ySs() + region.yOffsetSs(),
                    footprint.rightXSs(),
                    placed.ySs() + region.bottomYSs());
            })
            .toList();
    }

    private static void assertClear(List<BBox> markRegionsSs, List<BBox> signsSs) {
        assertThat(markRegionsSs)
            .as("the fixture reaches the case only if the mark reaches over a sign")
            .anySatisfy(regionSs -> assertThat(signsSs).anyMatch(signSs -> isOver(regionSs, signSs)));

        for (var regionSs : markRegionsSs) {
            assertThat(signsSs)
                .filteredOn(signSs -> isOver(regionSs, signSs))
                .allSatisfy(signSs -> assertThat(regionSs.bottomSs()).isLessThan(signSs.topSs()));
        }
    }

    private static boolean isOver(BBox regionSs, BBox signSs) {
        return regionSs.leftSs() < signSs.rightSs() && signSs.leftSs() < regionSs.rightSs();
    }
}
