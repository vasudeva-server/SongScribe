/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.io.musicxml;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementWrite;
import songscribe.dom.OffsetMark;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.UserOffset;
import songscribe.util.SealedTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * That a write and a read keep how far the user moved each kind of mark, on both axes, and each
 * kind of staff element, which moves sideways only. A kind that MusicXML has no position for comes
 * back where layout puts it.
 *
 * <p>The writer rounds a position to two decimals of a tenth,
 * {@link java.math.RoundingMode#HALF_UP}, so an offset that is a whole number of those survives
 * unchanged and any other comes back rounded to the nearest one.
 */
class MusicXmlOffsetRoundTripTest extends UnitTest {

    /** The emitted {@code <supports>} entry for note {@code relative-x}, whatever its attribute order. */
    private static final Pattern NOTE_RELATIVE_X_SUPPORTS = Pattern.compile(
        "<" + MusicXmlTags.SUPPORTS + "[^>]*" + MusicXmlTags.ATTR_RELATIVE_X + "[^>]*/>");

    /** Fractions of a staff space, so a case fails if either side of the tenths conversion rounds them. */
    private static final double X_OFFSET_SS = 0.25;
    private static final double Y_OFFSET_SS = -1.75;
    private static final UserOffset OFFSET = new UserOffset(new Ss(X_OFFSET_SS), new Ss(Y_OFFSET_SS));

    /** An offset the writer's precision cannot hold: 1.234 tenths, which it keeps as 1.23. */
    private static final double UNREPRESENTABLE_OFFSET_SS = 0.1234;
    private static final double ROUNDED_OFFSET_SS = 0.123;
    private static final double OFFSET_TOLERANCE_SS = 1e-9;

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.io.musicxml.MovedMarkCase#cases")
    void testAMarkKeepsBothDistancesWhenMusicXmlHasAPositionForIt(MovedMarkCase testCase) throws Exception {
        var song = testCase.songWith().apply(OFFSET);
        var expected = testCase.writtenOn().isEmpty() ? UserOffset.NONE : OFFSET;

        var restored = testCase.markIn(roundTrip(song));

        assertThat(restored).isInstanceOf(testCase.kind());
        assertThat(restored.getUserOffset()).isEqualTo(expected);
    }

    @Test
    void testTheMarkCasesCoverEveryKindOfMark() {
        assertThat(MovedMarkCase.cases().<Class<?>>map(MovedMarkCase::kind).collect(Collectors.toSet()))
            .isEqualTo(SealedTypes.leavesOf(OffsetMark.class));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.io.musicxml.MovedElementCase#cases")
    void testAStaffElementKeepsItsHorizontalDistanceWhenMusicXmlHasAPositionForIt(MovedElementCase testCase)
        throws Exception {
        var song = testCase.songWith(X_OFFSET_SS);
        var expected = testCase.writtenOn() == null ? 0 : X_OFFSET_SS;

        var restored = testCase.elementIn(roundTrip(song));

        assertThat(restored).isInstanceOf(testCase.kind());
        assertThat(restored.getUserXOffset().value()).isEqualTo(expected);
    }

    @Test
    void testTheElementCasesCoverEveryKindOfStaffElement() {
        assertThat(MovedElementCase.cases().<Class<?>>map(MovedElementCase::kind).collect(Collectors.toSet()))
            .isEqualTo(SealedTypes.leavesOf(StaffElement.class));
    }

    /**
     * A document without the {@code <supports element="note" attribute="relative-x">}
     * entry was written when {@code relative-x} carried the layout position, so the
     * reader must leave the offset at zero rather than take that position for a nudge.
     */
    @Test
    void testRelativeXIsIgnoredWhenTheDocumentDoesNotVouchForIt() throws Exception {
        var note = crotchet();
        ElementWrite.writeDetached(note, new ElementWrite.SetUserXOffset(new Ss(X_OFFSET_SS)));
        var xml = writeToString(songOfLines(List.of(note)));

        var withoutDeclaration = NOTE_RELATIVE_X_SUPPORTS.matcher(xml).replaceAll("");
        assertThat(withoutDeclaration).isNotEqualTo(xml);

        var restored = parse(withoutDeclaration).getLine(0).getElement(0);

        assertThat(restored.getUserXOffset().value()).isZero();
    }

    @Test
    void testAnOffsetFinerThanTheWritersPrecisionComesBackRoundedToIt() throws Exception {
        var testCase = MovedMarkCase.crescendo();
        var song = testCase.songWith().apply(
            new UserOffset(new Ss(UNREPRESENTABLE_OFFSET_SS), new Ss(UNREPRESENTABLE_OFFSET_SS)));

        var restored = testCase.markIn(roundTrip(song)).getUserOffset();

        assertThat(restored.xSs().value()).isCloseTo(ROUNDED_OFFSET_SS, within(OFFSET_TOLERANCE_SS));
        assertThat(restored.ySs().value()).isCloseTo(ROUNDED_OFFSET_SS, within(OFFSET_TOLERANCE_SS));
    }
}
