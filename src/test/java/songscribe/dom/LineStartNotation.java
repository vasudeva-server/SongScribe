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

package songscribe.dom;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import songscribe.dom.SongFactory.LineBuilder;

import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;

/**
 * A notation of the elements of a line with their lyrics and their line starts
 * ({@link LineStarts}), which a test writes a song in and reads it back in.
 *
 * <p>A line is a list of tokens with a space between them. A token has these parts, in this order:
 *
 * <ul>
 *   <li>{@code ^}, only in a song that a test writes: the element that the test is about, which
 *       {@link #marked} finds</li>
 *   <li>{@code *}: a line starts at the element, a note, a grace note or a rest</li>
 *   <li>the element: a token of {@link SongFactory#compactElement}, or {@code g} for the grace note of
 *       {@link StaffElementFactory#graceQuaver}</li>
 *   <li>{@code /}: the note has a glissando</li>
 *   <li>{@code =} and the Latin lyric, then {@code ;} and the Bengali lyric, each in the notation of
 *       {@link LyricNotes#notation(Line)}. What follows the last lyric is left out.</li>
 * </ul>
 *
 * <p>{@code *N=a N=b- g/=c N | *R N=;d} is a line of two line starts, the second at a rest.
 */
public final class LineStartNotation {

    private static final String SUBJECT_MARK = "^";
    private static final String LINE_START_MARK = "*";
    private static final String GRACE_TOKEN = "g";
    private static final String GLISSANDO_MARK = "/";
    private static final String LYRICS_SEPARATOR = "=";
    private static final String SCRIPT_SEPARATOR = ";";

    private LineStartNotation() {
    }

    /**
     * A song that is open for editing. Only its first note or rest starts a line without a
     * {@code *}, as {@link SongFactory#buildSong} states. Nothing else in it is settled, so the notation
     * can state a song that no edit leaves.
     */
    public static Song song(String... lines) {
        return SongFactory.buildSong(builders(lines));
    }

    /** One builder for each line of a song that starts in {@link Key#NO_ACCIDENTALS}. */
    public static LineBuilder[] builders(String... lines) {
        return IntStream.range(0, lines.length)
            .mapToObj(lineIndex -> (LineBuilder) draft -> {
                if (lineIndex == 0) {
                    draft.line().setKey(Key.NO_ACCIDENTALS);
                }

                elements(lines[lineIndex]).forEach(draft::append);
            })
            .toArray(LineBuilder[]::new);
    }

    /** New elements, on no line. */
    public static List<StaffElement> elements(String line) {
        return SongFactory.compactTokens(line).stream().map(LineStartNotation::element).toList();
    }

    /** Where the one element with a {@code ^} stands. */
    public static SongPlace marked(String... lines) {
        return IntStream.range(0, lines.length)
            .boxed()
            .flatMap(lineIndex -> markedOn(lineIndex, lines[lineIndex]))
            .findFirst()
            .orElseThrow();
    }

    private static Stream<SongPlace> markedOn(int lineIndex, String line) {
        var tokens = SongFactory.compactTokens(line);

        return IntStream.range(0, tokens.size())
            .filter(index -> tokens.get(index).startsWith(SUBJECT_MARK))
            .mapToObj(index -> new SongPlace(lineIndex, index));
    }

    /** Each line of the song as this notation writes it. */
    public static List<String> notation(Song song) {
        return song.getLines().stream().map(LineStartNotation::notation).toList();
    }

    /** The run as this notation writes it. A run that projects an edit gives what the edit leaves. */
    public static String notation(StaffElementRun run) {
        return IntStream.range(0, run.elementCount())
            .mapToObj(index -> tokenAt(run, index))
            .collect(Collectors.joining(" "));
    }

    private static StaffElement element(String token) {
        var rest = withoutPrefix(token, SUBJECT_MARK);
        var startsLine = rest.startsWith(LINE_START_MARK);
        var parts = withoutPrefix(rest, LINE_START_MARK).split(LYRICS_SEPARATOR, 2);
        var glides = parts[0].endsWith(GLISSANDO_MARK);
        var elementToken = glides
            ? parts[0].substring(0, parts[0].length() - GLISSANDO_MARK.length())
            : parts[0];
        var element = GRACE_TOKEN.equals(elementToken)
            ? graceQuaver()
            : SongFactory.compactElement(elementToken);

        if (startsLine) {
            ElementWrite.writeDetached((DottableElement) element, new ElementWrite.SetLinePlace(LinePlace.LINE_START));
        }

        if (glides) {
            ((NoteElement) element).setSlide(Slide.GLISSANDO);
        }

        if (parts.length > 1) {
            putLyrics(element, parts[1].split(SCRIPT_SEPARATOR, -1));
        }

        return element;
    }

    private static String withoutPrefix(String token, String prefix) {
        return token.startsWith(prefix) ? token.substring(prefix.length()) : token;
    }

    private static void putLyrics(StaffElement element, String[] lyrics) {
        for (var i = 0; i < lyrics.length; i++) {
            var lyric = LyricNotes.lyricOf(lyrics[i]);

            if (lyric != null) {
                element.putLyric(Script.values()[i], lyric);
            }
        }
    }

    private static String tokenAt(StaffElementRun run, int index) {
        var element = run.getElement(index);
        var lyrics = Arrays.stream(Script.values())
            .map(script -> LyricNotes.notation(run.lyricAt(index, script)))
            .collect(Collectors.joining(SCRIPT_SEPARATOR))
            .replaceFirst(SCRIPT_SEPARATOR + "+$", "");

        return (run.startsLineAt(index) ? LINE_START_MARK : "")
            + elementToken(element)
            + (element instanceof NoteElement note && note.hasGlissando() ? GLISSANDO_MARK : "")
            + (lyrics.isEmpty() ? "" : LYRICS_SEPARATOR + lyrics);
    }

    private static String elementToken(StaffElement element) {
        return switch (element.getType()) {
            case CROTCHET -> crotchetToken((NoteElement) element);
            case QUAVER -> "Q";
            case GRACE_QUAVER -> GRACE_TOKEN;
            case CROTCHET_REST -> "R";
            case BREATH_MARK -> "B";
            case SINGLE_BARLINE -> element.findAttachment(AttachmentKind.ANNOTATION) == null ? "|" : "|a";
            case DOUBLE_BARLINE -> "||";
            case REPEAT_LEFT -> "|:";
            case REPEAT_RIGHT -> ":|";
            case REPEAT_LEFT_RIGHT -> ":|:";
            case FINAL_DOUBLE_BARLINE -> "F";
            case KEY_CHANGE -> "K:" + ((KeyChangeElement) element).getKey().name();
            default -> throw new IllegalArgumentException("the notation has no token for " + element.getType());
        };
    }

    private static String crotchetToken(NoteElement note) {
        var position = note.getStaffPosition();

        return position.equals(crotchet().getStaffPosition()) ? "N" : String.valueOf(position.value());
    }
}
