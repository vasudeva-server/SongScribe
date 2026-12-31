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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Named;

import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Notes that carry a lyric, and the lyrics read back off a line, for tests that arrange words and
 * melismas. Every helper that takes no script writes and reads the {@link Script#LATIN} script.
 */
public final class LyricNotes {

    private static final String CONTINUES_MARK = "-";
    private static final String COMPOUND_MARK = "--";
    private static final String MELISMA_MARK = "_";
    private static final String MELISMA_CARRIER_MARK = "~";
    private static final String MELISMA_END_CARRIER_MARK = "|";
    private static final String NO_LYRIC = "";

    private LyricNotes() {
    }

    /**
     * The cases of every script, each named by its own description and its script.
     *
     * @param casesIn must make new elements on each call, because an element can be in one song only
     */
    public static <T> Stream<Named<T>> inEachScript(Function<? super Script, ? extends Stream<T>> casesIn) {
        return Stream.of(Script.values())
                     .flatMap(script -> casesIn.apply(script)
                                               .map(testCase -> Named.of(testCase + ", in " + script, testCase)));
    }

    /**
     * A paired grace note: a grace quaver with a glissando into the note after it.
     *
     * @param lyric {@code null} for a grace note that holds no lyric
     */
    public static NoteElement pairedGrace(@Nullable Lyric lyric) {
        return pairedGrace(Script.LATIN, lyric);
    }

    /** {@link #pairedGrace(Lyric)} in {@code script}. */
    public static NoteElement pairedGrace(Script script, @Nullable Lyric lyric) {
        var grace = StaffElementFactory.graceQuaver();
        grace.setSlide(Slide.GLISSANDO);

        return lyric == null ? grace : withLyric(grace, script, lyric);
    }

    /**
     * A line whose stored melisma runs from a paired grace note's syllable over its host and stops
     * on the next paired grace note, a stop a load moves before that grace note. Each call makes
     * new elements.
     */
    public static List<StaffElement> melismaStoppingOnAPairedGraceNote() {
        return melismaStoppingOnAPairedGraceNote(Script.LATIN);
    }

    /** {@link #melismaStoppingOnAPairedGraceNote()} in {@code script}. */
    public static List<StaffElement> melismaStoppingOnAPairedGraceNote(Script script) {
        return List.of(
            pairedGrace(script, new Lyric.Syllable(text("strei"), SyllableEnd.MELISMA)),
            carrier(script, Lyric.Carrier.Kind.MELISMA),
            pairedGrace(script, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END)),
            crotchet());
    }

    /**
     * A melisma's notes: {@code syllable}, {@code continuingCarriers} carriers that continue it,
     * and its stop. Each call makes new elements.
     */
    public static List<StaffElement> melisma(String syllable, int continuingCarriers) {
        var notes = new ArrayList<StaffElement>();
        notes.add(syllable(syllable, SyllableEnd.MELISMA));

        for (var i = 0; i < continuingCarriers; i++) {
            notes.add(carrier(Lyric.Carrier.Kind.MELISMA));
        }

        notes.add(carrier(Lyric.Carrier.Kind.MELISMA_END));

        return notes;
    }

    /**
     * A hyphenated word on three notes: {@code first}, a carrier and {@code last}. Each call makes
     * new elements.
     */
    public static List<StaffElement> wordWithCarrier(String first, String last) {
        return List.of(
            syllable(first, SyllableEnd.CONTINUES),
            carrier(Lyric.Carrier.Kind.HYPHEN),
            syllable(last, SyllableEnd.WORD_END));
    }

    /**
     * Each line's Latin lyrics, one entry for each element, in the notation of
     * {@link #notation(Line)}.
     */
    public static List<List<String>> notation(Song song) {
        return notation(Script.LATIN, song);
    }

    /** {@link #notation(Song)} in {@code script}. */
    public static List<List<String>> notation(Script script, Song song) {
        return song.getLines().stream().map(line -> notation(script, line)).toList();
    }

    /**
     * The Latin lyric of each element of {@code line}: a syllable is its text followed by
     * {@code -} when it continues its word, {@code --} when it continues a compound word, and
     * {@code _} when it starts a melisma; a carrier is {@code -} inside a hyphenated word,
     * {@code --} inside a compound word, {@code ~} when it continues a melisma and {@code |} when it
     * stops one; and an empty string is no lyric.
     */
    public static List<String> notation(Line line) {
        return notation(Script.LATIN, line);
    }

    /** {@link #notation(Line)} in {@code script}. */
    public static List<String> notation(Script script, Line line) {
        return notation(script, line.getElements());
    }

    /** The notation of {@link #notation(Line)} for each of {@code elements}, in order. */
    public static List<String> notation(List<? extends StaffElement> elements) {
        return notation(Script.LATIN, elements);
    }

    private static List<String> notation(Script script, List<? extends StaffElement> elements) {
        return elements.stream()
                       .map(element -> notation(element.getLyricForScript(script)))
                       .toList();
    }

    /**
     * The lyric that {@link #notation(Line)} writes as {@code notation}.
     *
     * @return {@code null} for the notation of no lyric
     */
    static @Nullable Lyric lyricOf(String notation) {
        return switch (notation) {
            case NO_LYRIC -> null;
            case CONTINUES_MARK -> new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN);
            case COMPOUND_MARK -> new Lyric.Carrier(Lyric.Carrier.Kind.COMPOUND);
            case MELISMA_CARRIER_MARK -> new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA);
            case MELISMA_END_CARRIER_MARK -> new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END);
            default -> syllableOf(notation);
        };
    }

    private static Lyric.Syllable syllableOf(String notation) {
        // A compound word's mark ends in the mark of a hyphenated word, and every text ends in the empty
        // mark of a word end, so the order decides.
        var end = Stream.of(
                SyllableEnd.CONTINUES_COMPOUND, SyllableEnd.CONTINUES, SyllableEnd.MELISMA, SyllableEnd.WORD_END)
            .filter(candidate -> notation.endsWith(endMark(candidate)))
            .findFirst()
            .orElseThrow();

        return new Lyric.Syllable(
            text(notation.substring(0, notation.length() - endMark(end).length())), end);
    }

    static String notation(@Nullable Lyric lyric) {
        return switch (lyric) {
            case null -> NO_LYRIC;
            case Lyric.Carrier carrier -> switch (carrier.kind()) {
                case HYPHEN -> CONTINUES_MARK;
                case COMPOUND -> COMPOUND_MARK;
                case MELISMA -> MELISMA_CARRIER_MARK;
                case MELISMA_END -> MELISMA_END_CARRIER_MARK;
            };
            case Lyric.Syllable syllable -> syllable.text().value() + endMark(syllable.end());
        };
    }

    private static String endMark(SyllableEnd end) {
        return switch (end) {
            case WORD_END -> NO_LYRIC;
            case MELISMA -> MELISMA_MARK;
            case CONTINUES -> CONTINUES_MARK;
            case CONTINUES_COMPOUND -> COMPOUND_MARK;
        };
    }

    /** The ends with which a syllable opens a connector to what follows it. */
    public static Stream<SyllableEnd> connectorOpeningEnds() {
        return Stream.of(SyllableEnd.values())
                     .filter(end -> end.continuesWord() || end.startsMelisma());
    }

    /**
     * An element with no syllable that can stand between a line's last syllable and the end of the line,
     * while the connector that the syllable opens still runs into the next line.
     */
    public enum UnsungFollower {
        REST(StaffElementFactory::crotchetRest),
        NOTE_WITHOUT_SYLLABLE(StaffElementFactory::crotchet);

        private final Supplier<StaffElement> element;

        UnsungFollower(Supplier<StaffElement> element) {
            this.element = element;
        }

        /** The followers of a syllable that ends in {@code end}, which must open a connector. */
        public static Stream<UnsungFollower> after(SyllableEnd end) {
            // A hyphen that a note with no syllable follows ends at that note, and never leaves the line.
            return Stream.of(values())
                         .filter(follower -> follower == REST || !end.continuesWord());
        }

        public StaffElement newElement() {
            return element.get();
        }
    }

    public static SyllableText text(String raw) {
        return assertNonNull(SyllableText.from(raw));
    }

    public static NoteElement syllable(String text, SyllableEnd end) {
        return syllable(Script.LATIN, text, end);
    }

    public static NoteElement syllable(Script script, String text, SyllableEnd end) {
        return withLyric(crotchet(), script, new Lyric.Syllable(text(text), end));
    }

    public static NoteElement carrier(Lyric.Carrier.Kind kind) {
        return carrier(Script.LATIN, kind);
    }

    public static NoteElement carrier(Script script, Lyric.Carrier.Kind kind) {
        return withLyric(crotchet(), script, new Lyric.Carrier(kind));
    }

    public static NoteElement withLyric(NoteElement note, Script script, Lyric lyric) {
        note.putLyric(script, lyric);

        return note;
    }

}
