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
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.LineDraft;
import songscribe.dom.Song;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.smufl.BBox;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.MID_LINE_KEY_CHANGE_INDEX;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * A mark above the staff stands clear of the ink of every sign under it: a hairpin and an ending over
 * the signs of a key change inside a line, and a tempo change over the signs of a cautionary. With no
 * mark over them, the signs add nothing to the height of their line, above or below.
 */
class KeySignatureClearanceTest extends UnitTest {

    /** Reaches from the last note of a short line past the end of the staff. */
    private static final String LONG_TEMPO_TEXT = "molto ".repeat(40);

    private static final int NOTE_AFTER_KEY_CHANGE_INDEX = MID_LINE_KEY_CHANGE_INDEX + 1;

    /** After the note behind the key change, a repeat and one more note follow. */
    private static final int SECOND_ENDING_NOTE_INDEX = NOTE_AFTER_KEY_CHANGE_INDEX + 2;

    /** Puts the key change past the tempo mark, which would else rise over the signs, and under the credits. */
    private static final int NOTES_BEFORE_THE_CREDITS = 6;

    private static final double CREDITS_OVER_KEY_CHANGE_WIDTH_SS = 42.0;

    private record KeyChangeCase(Key source, Key target) {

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

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testAHairpinStandsClearOfTheSignsOfAKeyChangeUnderIt(KeyChangeCase testCase) {
        var line = lineWithKeyChange(testCase);
        var range = new ElementRange(0, NOTE_AFTER_KEY_CHANGE_INDEX);
        var hairpin = addInEdit(line.getSong(), () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, range));

        var layout = LineLayouts.layOut(line);
        var placed = layout.decorationLayouts().requireDecorationLayout(hairpin);
        var hairpinSs = new BBox(
            placed.xSs(), placed.ySs(), placed.xSs() + placed.widthSs(), placed.ySs() + placed.heightSs());

        assertClear(List.of(hairpinSs), keyChangeInkSs(line, layout));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testAnEndingStandsClearOfTheSignsOfAKeyChangeUnderIt(KeyChangeCase testCase) {
        var line = lineWithKeyChange(testCase);
        var range = new ElementRange(MID_LINE_KEY_CHANGE_INDEX - 1, SECOND_ENDING_NOTE_INDEX);
        var ending = addInEdit(line.getSong(), () -> endingOver(line, range));

        var layout = LineLayouts.layOut(line);
        var volta = layout.decorationLayouts().endings().get(ending);
        assertThat(volta).isNotNull();

        assertClear(regionsSs(volta.brackets().collisionRegions(), volta), keyChangeInkSs(line, layout));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testATempoChangeStandsClearOfTheSignsOfACautionaryUnderIt(KeyChangeCase testCase) {
        var tempoChange = new TempoChangeAttachment(new Tempo(
            BeatUnit.CROTCHET, Tempo.DEFAULT.beatsPerMinute(), new TempoMarking.TextOnly(LONG_TEMPO_TEXT)));
        var lastNote = crotchet();
        ElementWrite.writeDetached(lastNote, new ElementWrite.PutAttachment(tempoChange));

        // The line is not the first, because the song's tempo mark and the credits on that one would
        // push the tempo change up.
        var song = buildSong(
            line -> {
                line.line().setKey(testCase.source());
                line.append(crotchet());
            },
            line -> line.append(lastNote),
            line -> {
                line.line().setKey(testCase.target());
                line.append(crotchet());
            });

        var layout = LineLayouts.layOut(song.getLine(1));
        var placement = layout.cautionaryPlacement();
        assertThat(placement).isNotNull();
        var placed = layout.decorationLayouts().requireMetronome(tempoChange);

        assertClear(
            regionsSs(placed.content().regions(), placed), inkSs(placement.run(), placement.accidentalsXSs()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheSignsOfAKeyChangeWithNoMarkOverThemAddNoHeight(KeyChangeCase testCase) {
        // Neither line is the first, whose tempo mark and credits can stand over the signs.
        var changed = buildSong(
            line -> {
                line.line().setKey(testCase.source());
                line.append(crotchet());
            },
            line -> notesAroundKeyChange(line, testCase.target()));
        var unchanged = buildSong(
            line -> {
                line.line().setKey(testCase.source());
                line.append(crotchet());
            },
            line -> {
                line.append(crotchet());
                line.append(singleBarline());
                line.append(crotchet());
            });

        var changedLayout = LineLayouts.layOut(changed.getLine(1));
        var unchangedLayout = LineLayouts.layOut(unchanged.getLine(1));

        assertThat(changedLayout.aboveMidlineSs()).isEqualTo(unchangedLayout.aboveMidlineSs());
        assertThat(changedLayout.belowMidlineSs()).isEqualTo(unchangedLayout.belowMidlineSs());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheSignsOfACautionaryWithNoMarkOverThemAddNoHeight(KeyChangeCase testCase) {
        var changed = LineLayouts.layOut(songOfThreeLines(testCase.source(), testCase.target()).getLine(1));
        var unchanged = LineLayouts.layOut(songOfThreeLines(testCase.source(), testCase.source()).getLine(1));

        assertThat(changed.cautionaryPlacement()).isNotNull();
        assertThat(changed.aboveMidlineSs()).isEqualTo(unchanged.aboveMidlineSs());
        assertThat(changed.belowMidlineSs()).isEqualTo(unchanged.belowMidlineSs());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheCreditsIgnoreTheSignsOfACautionaryUnderThem(KeyChangeCase testCase) {
        var changed = firstLineWithCautionary(testCase.source(), testCase.target());
        var unchanged = firstLineWithCautionary(testCase.source(), testCase.source());
        var placement = changed.cautionaryPlacement();
        assertThat(placement).isNotNull();

        assertCreditsReachOver(changed, inkSs(placement.run(), placement.accidentalsXSs()));
        assertThat(creditsOf(changed).ySs()).isEqualTo(creditsOf(unchanged).ySs());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeCases")
    void testTheCreditsIgnoreTheSignsOfAKeyChangeUnderThem(KeyChangeCase testCase) {
        var changedLine = atLineWidth(CREDITS_OVER_KEY_CHANGE_WIDTH_SS, () -> buildSong(line -> {
            line.line().setKey(testCase.source());
            notesBeforeTheCredits(line);
            notesAroundKeyChange(line, testCase.target());
        })).getLine(0);
        var unchangedLine = atLineWidth(CREDITS_OVER_KEY_CHANGE_WIDTH_SS, () -> buildSong(line -> {
            line.line().setKey(testCase.source());
            notesBeforeTheCredits(line);
            line.append(crotchet());
            line.append(singleBarline());
            line.append(crotchet());
        })).getLine(0);

        var changed = LineLayouts.layOut(changedLine);
        var keyChange = (KeyChangeElement) changedLine.getElement(NOTES_BEFORE_THE_CREDITS + MID_LINE_KEY_CHANGE_INDEX);

        assertCreditsReachOver(changed, inkSs(keyChange.drawnRun(), changed.getElementXSs(keyChange)));
        assertThat(creditsOf(changed).ySs()).isEqualTo(creditsOf(LineLayouts.layOut(unchangedLine)).ySs());
    }

    private static LayoutResult firstLineWithCautionary(Key firstKey, Key nextKey) {
        var song = buildSong(
            line -> {
                line.line().setKey(firstKey);
                line.append(crotchet());
            },
            line -> {
                line.line().setKey(nextKey);
                line.append(crotchet());
            });

        return LineLayouts.layOut(song.getLine(0));
    }

    private static void notesBeforeTheCredits(LineDraft line) {
        for (var i = 0; i < NOTES_BEFORE_THE_CREDITS; i++) {
            line.append(crotchet());
        }
    }

    private static DecorationLayout creditsOf(LayoutResult layout) {
        var credits = layout.decorationLayouts().attribution();
        assertThat(credits).isNotNull();

        return credits;
    }

    private static void assertCreditsReachOver(LayoutResult layout, List<BBox> signsSs) {
        var credits = creditsOf(layout);
        var creditsSs = new BBox(
            credits.xSs(), credits.ySs(), credits.xSs() + credits.widthSs(), credits.ySs() + credits.heightSs());

        assertThat(signsSs)
            .as("the fixture reaches the case only if the credits reach over a sign")
            .anyMatch(signSs -> isOver(creditsSs, signSs));
    }

    /** One note on each line. The second line inherits the key of the first. */
    private static Song songOfThreeLines(Key firstKey, Key lastKey) {
        return buildSong(
            line -> {
                line.line().setKey(firstKey);
                line.append(crotchet());
            },
            line -> line.append(crotchet()),
            line -> {
                line.line().setKey(lastKey);
                line.append(crotchet());
            });
    }

    /** A note, a barline, the key change, a note, a repeat that closes the section, and two notes. */
    private static Line lineWithKeyChange(KeyChangeCase testCase) {
        return buildSong(line -> {
            line.line().setKey(testCase.source());
            notesAroundKeyChange(line, testCase.target());
            line.append(repeatRight());
            line.append(crotchet());
            line.append(crotchet());
        }).getLine(0);
    }

    private static List<BBox> keyChangeInkSs(Line line, LayoutResult layout) {
        var keyChange = (KeyChangeElement) line.getElement(MID_LINE_KEY_CHANGE_INDEX);

        return inkSs(keyChange.drawnRun(), layout.getElementXSs(keyChange));
    }

    private static List<BBox> inkSs(Key.AccidentalRun run, double leftXSs) {
        return run.accidentals().stream()
            .map(accidental -> accidental.inkBoundsSs().translateXSs(leftXSs))
            .toList();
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
