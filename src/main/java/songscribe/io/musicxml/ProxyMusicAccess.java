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

import java.util.ArrayList;
import java.util.List;

import jakarta.xml.bind.JAXBElement;
import org.audiveris.proxymusic.AccidentalValue;
import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.Barline;
import org.audiveris.proxymusic.Encoding;
import org.audiveris.proxymusic.Key;
import org.audiveris.proxymusic.Lyric;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Pitch;
import org.audiveris.proxymusic.Print;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.StartStopDiscontinue;
import org.audiveris.proxymusic.StemValue;
import org.audiveris.proxymusic.Supports;
import org.audiveris.proxymusic.Wedge;
import org.audiveris.proxymusic.WedgeType;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;

import songscribe.io.DamagedDocumentException;
import songscribe.io.DocumentValidation;
import songscribe.io.TagName;

/**
 * The reads of the generated ProxyMusic object graph that are more than a null
 * check: the ones that must reject the document, the ones that convert, and the
 * {@code JAXBElement} list unwrapping.
 *
 * <p>NullAway checks nothing across ProxyMusic's generated classes, so every absent value in the
 * graph is handled by hand.
 *
 * <p><b>Never import {@code org.audiveris.proxymusic.*}</b> — the package declares
 * its own {@code String} and {@code Double}, so a wildcard import makes every
 * {@code String} reference ambiguous. Single-type imports only.
 */
final class ProxyMusicAccess {

    private ProxyMusicAccess() {}

    /**
     * An absent value is a damaged document, never a default: the default would be saved back as
     * if the file had stated it.
     *
     * @param detail names the absent element or attribute
     */
    static <T> T require(@Nullable T value, String detail) throws DamagedDocumentException {
        if (value == null) {
            throw new DamagedDocumentException(detail);
        }

        return value;
    }

    static boolean isYes(@Nullable YesNo value) {
        return value == YesNo.YES;
    }

    /**
     * {@code JAXBElement} refuses a null name at construction, so every element has one.
     */
    static String elementName(JAXBElement<?> element) {
        return element.getName().getLocalPart();
    }

    /**
     * Members of another name or an unexpected type are skipped, not thrown on: these lists are
     * open-ended in the schema.
     */
    static <T> List<T> jaxbValues(List<JAXBElement<?>> elements, String name, Class<T> type) {
        var values = new ArrayList<T>();

        for (var element : elements) {
            var value = element.getValue();

            if (name.equals(elementName(element)) && type.isInstance(value)) {
                values.add(type.cast(value));
            }
        }

        return values;
    }

    /** {@code null} when there is none. */
    static <T> @Nullable T firstJaxbValue(List<JAXBElement<?>> elements, String name, Class<T> type) {
        var values = jaxbValues(elements, name, type);
        return values.isEmpty() ? null : values.getFirst();
    }

    static ScorePartwise.Part firstPart(ScorePartwise score) throws DamagedDocumentException {
        var parts = score.getPart();

        if (parts.isEmpty()) {
            throw new DamagedDocumentException("<score-partwise> has no <part>");
        }

        return parts.getFirst();
    }

    private static Encoding encoding(ScorePartwise score) throws DamagedDocumentException {
        var identification = require(
            score.getIdentification(), "<score-partwise> is missing its <identification> element");
        return require(identification.getEncoding(), "<identification> is missing its <encoding> element");
    }

    static List<Supports> supports(ScorePartwise score) throws DamagedDocumentException {
        return jaxbValues(
            encoding(score).getEncodingDateOrEncoderOrSoftware(), MusicXmlTags.SUPPORTS, Supports.class);
    }

    /**
     * Absence takes no fallback: {@code 0} is C major, a key the document never stated.
     */
    static int keyFifths(Key key) throws DamagedDocumentException {
        return require(key.getFifths(), "<key> is missing its <fifths> element").intValue();
    }

    static boolean startsNewSystem(Print print) {
        return isYes(print.getNewSystem());
    }

    static BarStyle barStyle(Barline barline) throws DamagedDocumentException {
        var barStyle = require(barline.getBarStyle(), "<barline> is missing its <bar-style> element");
        return require(barStyle.getValue(), "<bar-style> states no style");
    }

    static WedgeType wedgeType(Wedge wedge) throws DamagedDocumentException {
        return require(wedge.getType(), "<wedge> is missing its type attribute");
    }

    /** {@code null} when there is no repeat. */
    static @Nullable BackwardForward repeatDirection(Barline barline) {
        var repeat = barline.getRepeat();
        return repeat == null ? null : repeat.getDirection();
    }

    /**
     * {@code null} when it carries none.
     */
    static @Nullable EndingMarker endingMarker(Barline barline) throws DamagedDocumentException {
        var ending = barline.getEnding();

        if (ending == null) {
            return null;
        }

        var token = ending.getNumber();
        var number = XmlToken.forToken(EndingNumber.class, token);

        if (number == null) {
            throw new DamagedDocumentException("Unrecognised <ending number>: '" + token + '\'');
        }

        var type = require(ending.getType(), "<ending> is missing its type attribute");
        return new EndingMarker(
            number, type, new RelativeTenths(ending.getRelativeX(), ending.getRelativeY()));
    }

    record EndingMarker(EndingNumber number, StartStopDiscontinue type, RelativeTenths relative) {}

    static String requireNoteTypeToken(Note note) throws DamagedDocumentException {
        var noteType = require(note.getType(), "<note> is missing its <type> element");
        return require(noteType.getValue(), "<note> is missing its <type> element");
    }

    static boolean isRest(Note note) {
        return note.getRest() != null;
    }

    static boolean isGrace(Note note) {
        return note.getGrace() != null;
    }

    /**
     * Only for a note that is not a rest: {@link #isRest} tells a rest apart. {@code <alter>} is
     * not consulted: pitch is recovered from step and octave.
     */
    static Pitch pitch(Note note) throws DamagedDocumentException {
        var pitch = require(note.getPitch(), "<note> is missing its <pitch> element");
        require(pitch.getStep(), "<pitch> is missing its <step> element");
        return pitch;
    }

    /** {@code null} when the note carries none. */
    static @Nullable AccidentalValue accidentalValue(Note note) {
        var accidental = note.getAccidental();
        return accidental == null ? null : accidental.getValue();
    }

    /** {@code null} when the note has no {@code <stem>}. */
    static @Nullable StemValue stemValue(Note note) throws DamagedDocumentException {
        var stem = note.getStem();
        return stem == null ? null : require(stem.getValue(), "<stem> states no direction");
    }

    static int lyricNumber(Lyric lyric) throws DamagedDocumentException {
        var number = require(lyric.getNumber(), "<lyric> is missing its number attribute");
        return DocumentValidation.parseIntOrThrow(new TagName(MusicXmlTags.ATTR_NUMBER), number);
    }
}
