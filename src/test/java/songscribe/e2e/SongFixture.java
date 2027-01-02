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

package songscribe.e2e;

import java.util.Map;

import songscribe.dom.BeatsPerMinute;
import songscribe.dom.ElementLocation;

/**
 * The songs that the e2e tests load, each with the places in it that a test acts on. A song has
 * quarter notes and no lyric, unless its description says otherwise. A place is where the element
 * is when the song is loaded: an edit in front of it moves the element, not the place.
 */
enum SongFixture {

    /** F♭, a barline, F, G♭, and a second G♭ whose accidental is in parentheses. */
    ACCIDENTAL_LOAD("accidental-load", Map.of()),

    /** Three notes in a file that states margins for the odd pages and none for the even ones. */
    CONTRADICTORY_MARGINS("contradictory-margins", Map.of()),

    /**
     * The song of {@link #HAND_PLACED_ANNOTATION} with a second line that holds no element.
     */
    ANNOTATION_ABOVE_EMPTY_LINE("annotation-above-empty-line", Map.of(
        Place.ANNOTATED_NOTE, onFirstLine(1))),

    /** A note below the staff, with an accent below it. */
    ARTICULATION_BELOW_NOTE("articulation-below-note", Map.of(
        Place.ACCENT_NOTE, onFirstLine(0))),

    /**
     * An old-format file of one line: a tempo change stands on a barline, and a fermata on a
     * breath mark.
     */
    ATTACHMENTS_ON_BAR_AND_BREATH_MARK("attachments-on-bar-and-breath-mark", Map.of()),

    /** A note with no lyric, a single barline, and a note with a lyric. */
    BARLINE_BETWEEN_NOTES("barline-between-notes", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.BARLINE, onFirstLine(1))),

    /**
     * Two lines in the key of C, each a beamed pair of eighth notes with stems up, so that each beam
     * is above the staff. On each line the higher note comes first, and the second line's notes are
     * an octave apart, so that its beam is the steeper one.
     */
    BEAMS_ABOVE_THE_STAFF("beams-above-the-staff", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.FIRST_NOTE_OF_SECOND_LINE, onSecondLine(0))),

    /**
     * Four lines. Each of the first three holds three eighth notes on the middle line, a triplet
     * under one beam; the fourth holds no element. On the first line the first note's horizontal
     * offset carries it far past the other two, and on the second line a larger one does. On the
     * third line no note has an offset.
     */
    BEAMED_TRIPLETS_NUDGED_PAST_NEIGHBORS("beamed-triplets-nudged-past-neighbors", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.FIRST_NOTE_OF_SECOND_LINE, onSecondLine(0),
        Place.FIRST_NOTE_OF_THIRD_LINE, onThirdLine(0))),

    /** Three notes; a beat change on the second halves the speed. */
    BEAT_CHANGE_ON_SECOND_NOTE("beat-change-on-second-note", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.MARKED_NOTE, onFirstLine(1))),

    /** Two lines: the first has two notes, the second one. Each note has a lyric. */
    BELOW_STAFF_ANNOTATION("below-staff-annotation", Map.of(
        Place.FIRST_NOTE, onFirstLine(0))),

    /** A note, a breath mark, a single barline, and a note on another pitch. */
    BREATH_MARK_BEFORE_BARLINE("breath-mark-before-barline", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.BREATH_MARK, onFirstLine(1),
        Place.BARLINE, onFirstLine(2),
        Place.LAST_NOTE, onFirstLine(3))),

    /** A note, a breath mark, and a note on another pitch. */
    BREATH_MARK_BETWEEN_NOTES("breath-mark-between-notes", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.BREATH_MARK, onFirstLine(1),
        Place.LAST_NOTE, onFirstLine(2))),

    /**
     * Three notes; the composer and the lyricist are Rabindranath Tagore; the music date is
     * March 14, 2008, and the words have no separate date.
     */
    DATE_AFTER_2007("date-after-2007", Map.of()),

    /** Four notes: the first has a fermata, then an accent, a fall and the dynamic mf. */
    DECORATED_NOTES("decorated-notes", Map.of(
        Place.FERMATA_NOTE, onFirstLine(0),
        Place.ACCENT_NOTE, onFirstLine(1),
        Place.FALL_NOTE, onFirstLine(2))),

    /**
     * Three notes. The song is number 7, titled "Morning light", with the subtitle "A song of
     * dawn". The music is "Traditional", with an arrangement; the words are from a text by
     * Rabindranath Tagore, dated June 2, 2005; the music is dated March 14, 2008; the place is set;
     * the song has a translation, which is unofficial. Each font is the built-in one of its role in
     * another size, in points: title 17, subtitle 12, lyrics and block text 13, attribution 9, sub-attribution 8,
     * annotation 7, Bangla 12, footnote 7 and page number 12.
     */
    EVERY_HEADER_PART("every-header-part", Map.of()),

    /**
     * Three notes in a song whose tempo is eighth note = {@value BeatsPerMinute#MIN}. The second
     * has a tempo change that doubles the speed, and the third a beat change that halves it.
     */
    FAST_SECTION_IN_SLOW_SONG("fast-section-in-slow-song", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.TEMPO_CHANGE_NOTE, onFirstLine(1))),

    /** Three notes, the second with a fermata and a tempo change. */
    FERMATA_AND_TEMPO_CHANGE_ON_SECOND_NOTE("fermata-and-tempo-change-on-second-note", Map.of(
        Place.MARKED_NOTE, onFirstLine(1))),

    /**
     * One line with room at its start for a grace note but not for its host. It has room for one
     * more quarter note, but not for two.
     */
    FULL_LINE("full-line", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.SECOND_NOTE, onFirstLine(1))),

    /**
     * Two quarter notes on one line, the first with a syllable so wide that the line has room for
     * its final double barline but none for a wider bar in its place. A load shows no warning.
     */
    FULL_TO_FINAL_BARLINE("full-to-final-barline", Map.of()),

    /** A grace eighth note at staff position 0 and its host, a quarter note at staff position 2, joined by a glissando. */
    GRACE_PAIR("grace-pair", Map.of(
        Place.GRACE_NOTE, onFirstLine(0),
        Place.HOST_NOTE, onFirstLine(1))),

    /**
     * Four lines. The first holds a crescendo over its first two notes and one more note. The third
     * starts with a note that has the dynamic f.
     */
    HAIRPINS("hairpins", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.SECOND_NOTE, onFirstLine(1),
        Place.DYNAMIC_NOTE, onThirdLine(0))),

    /**
     * Three notes in a song whose tempo is eighth note = twice {@value BeatsPerMinute#MIN}. The
     * third has a beat change that halves the speed.
     */
    HALVING_BEAT_CHANGE("halving-beat-change", Map.of(
        Place.BEAT_CHANGE_NOTE, onFirstLine(2))),

    /** Three notes, the second with a left-aligned annotation that has a user y offset. */
    HAND_PLACED_ANNOTATION("hand-placed-annotation", Map.of(
        Place.ANNOTATED_NOTE, onFirstLine(1),
        Place.BARE_NOTE, onFirstLine(2))),

    /**
     * A note with no lyric, a left repeat with no right repeat, and two notes with a lyric, the
     * last annotated "D.C. al Fine".
     */
    LINT_MARK_OF_EACH_KIND("lint-mark-of-each-kind", Map.of()),

    /**
     * Song number 1, with a title font other than the default and no subtitle. The first line is
     * full. The second holds one note, which has the song's only lyric, {@code ing}.
     */
    LONG_LAST_SYLLABLE("long-last-syllable", Map.of(
        Place.FIRST_NOTE_OF_SECOND_LINE, onSecondLine(0))),

    /**
     * One line: a rest, the words {@code one two}, a single barline, a rest, and the words
     * {@code strengths stretched} with a rest between them. A line of the lyrics starts at the first two
     * rests, and none at the third.
     */
    LYRIC_LINE_START_AT_REST("lyric-line-start-at-rest", Map.of(
        Place.LINE_START_REST, onFirstLine(4),
        Place.NOTE_AFTER_LINE_START_REST, onFirstLine(5))),

    /**
     * Two lines of four notes, each note with a word: {@code one two | three four} and
     * {@code five six seven eight}. A line of the lyrics starts at {@code one}, at {@code three},
     * which stands behind a single barline, and at {@code five}.
     */
    LYRIC_LINE_STARTS("lyric-line-starts", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.BARLINE, onFirstLine(2),
        Place.LINE_START_NOTE, onFirstLine(3),
        Place.LAST_NOTE_OF_FIRST_LINE, onFirstLine(4),
        Place.THIRD_NOTE_OF_SECOND_LINE, onSecondLine(2))),

    /** Two notes on each of more lines than the score view shows at once. */
    MANY_LINES("many-lines", Map.of(
        Place.SECOND_NOTE_OF_THIRD_LINE, onThirdLine(1))),

    /**
     * A quarter note, two triplets of eighth notes, and a quarter note. The first note of the first
     * triplet has a beat change, and the first note of the second triplet a tempo change.
     */
    MARKED_TRIPLETS("marked-triplets", Map.of(
        Place.BEAT_CHANGE_NOTE, onFirstLine(1),
        Place.TEMPO_CHANGE_NOTE, onFirstLine(4),
        Place.BARE_NOTE, onFirstLine(7))),

    /**
     * The song of {@link #TIE_ACROSS_LINE_BREAK} with a lyric on the last note of the first line.
     * It starts a melisma, which stops on the first note of the second line.
     */
    MELISMA_ACROSS_LINE_BREAK("melisma-across-line-break", Map.of(
        Place.LAST_NOTE_OF_FIRST_LINE, onFirstLine(1),
        Place.FIRST_NOTE_OF_SECOND_LINE, onSecondLine(0))),

    /** Three notes; the first and the last have the lyric {@value LyricEditorDriver#SYLLABLE}. */
    MIDDLE_NOTE_WITHOUT_LYRIC("middle-note-without-lyric", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.NOTE_WITHOUT_LYRIC, onFirstLine(1))),

    /** A note, a right repeat, a note, a left repeat with no right repeat, and a note. */
    NOTE_BETWEEN_REPEATS("note-between-repeats", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.REPEAT, onFirstLine(1),
        Place.FIRST_NOTE_AFTER_REPEAT, onFirstLine(2))),

    /** A note, a left repeat with no right repeat, and a rest. */
    NOTE_OPEN_REPEAT_REST("note-open-repeat-rest", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.REPEAT, onFirstLine(1),
        Place.REST, onFirstLine(2))),

    /**
     * The line of {@link #NOTE_OPEN_REPEAT_REST}, then more empty lines than the score view shows
     * at once.
     */
    OPEN_REPEAT_ABOVE_MANY_LINES("open-repeat-above-many-lines", Map.of()),

    /**
     * Two quarter notes on one line, the first with a syllable so wide that the line overflows, so
     * no edit that adds ink to the line fits. A load shows the overflow warning. Each note has a
     * syllable, so the song has no lint finding.
     */
    OVERFULL_LINE("overfull-line", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.SECOND_NOTE, onFirstLine(1))),

    /**
     * Four lines. The first is in C. The second is in A♭, and holds C, D♭, a barline, a key change
     * to D♭, E♭ and F. The third inherits D♭, and holds E♭, F, a barline, a key change to C and six
     * notes. The fourth inherits C.
     */
    REDUNDANT_KEY_CHANGES("redundant-key-changes", Map.of(
        Place.SECOND_NOTE_OF_SECOND_LINE, onSecondLine(1),
        Place.KEY_CHANGE_OF_SECOND_LINE, onSecondLine(3),
        Place.NOTE_AFTER_KEY_CHANGE_OF_SECOND_LINE, onSecondLine(4),
        Place.SECOND_NOTE_OF_THIRD_LINE, onThirdLine(1),
        Place.KEY_CHANGE_OF_THIRD_LINE, onThirdLine(3),
        Place.NOTE_AFTER_KEY_CHANGE_OF_THIRD_LINE, onThirdLine(4))),

    /** One note with no lyric, whose accidental is the retired natural-flat. */
    RETIRED_ACCIDENTAL("retired-accidental", Map.of()),

    /** Two notes, a left-right repeat and two notes; the second note has a lyric. */
    REPEAT_BETWEEN_NOTE_PAIRS("repeat-between-note-pairs", Map.of(
        Place.LAST_NOTE_BEFORE_REPEAT, onFirstLine(1),
        Place.FIRST_NOTE_AFTER_REPEAT, onFirstLine(3))),

    /**
     * A quarter rest, then seven quarter notes. No two neighbors are on one pitch, so none can be tied,
     * and there are enough notes to play for some seconds.
     */
    REST_AND_QUARTER_NOTES("rest-and-quarter-notes", Map.of(
        Place.REST, onFirstLine(0),
        Place.FIRST_NOTE, onFirstLine(1),
        Place.THIRD_NOTE, onFirstLine(3),
        Place.LAST_NOTE, onFirstLine(7))),

    /**
     * F♯ written with its sharp, G, and a second F♯ that writes no sign, because the first one's
     * sharp is in force, in the key of C.
     */
    SHARP_CHAIN_AROUND_G("sharp-chain-around-g", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.SECOND_NOTE, onFirstLine(1))),

    /**
     * Four notes. The second has a tempo change, the third a beat change that doubles the speed,
     * and the fourth a tempo change so fast that a doubling goes past the range of a tempo. The song
     * stays in range throughout.
     */
    SLOW_SECTION_BEFORE_DOUBLING("slow-section-before-doubling", Map.of(
        Place.BEAT_CHANGE_NOTE, onFirstLine(2),
        Place.FAST_NOTE, onFirstLine(3))),

    /** Three notes in a song whose tempo is eighth note = {@value BeatsPerMinute#MIN}. */
    SLOWEST_TEMPO("slowest-tempo", Map.of(
        Place.BARE_NOTE, onFirstLine(2))),

    /** One line of two notes in the key of C. */
    SOLE_LINE_IN_C("sole-line-in-c", Map.of()),

    /** Three notes, the second with a tempo change. */
    TEMPO_CHANGE_ON_SECOND_NOTE("tempo-change-on-second-note", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.MARKED_NOTE, onFirstLine(1))),

    /**
     * One note with a lyric, and every text below the staves: three lines of lyrics, Bangla lyrics, a
     * translation and three footnotes. The block text font is larger than the least size.
     */
    TEXT_BLOCKS("text-blocks", Map.of()),

    /** Three lines with no element, so nothing but the minimum distance keeps the staves apart. */
    THREE_EMPTY_LINES("three-empty-lines", Map.of()),

    /** Three notes on one pitch and no more, for a test that needs only notes. */
    THREE_NOTES("three-notes", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.SECOND_NOTE, onFirstLine(1),
        Place.BARE_NOTE, onFirstLine(2),
        Place.THIRD_NOTE, onFirstLine(2))),

    /**
     * The song of {@link #TWO_LINES_OF_TWO_NOTES} with a tie from the last note of the first line
     * to the first note of the second.
     */
    TIE_ACROSS_LINE_BREAK("tie-across-line-break", Map.of(
        Place.LAST_NOTE_OF_FIRST_LINE, onFirstLine(1),
        Place.FIRST_NOTE_OF_SECOND_LINE, onSecondLine(0))),

    /**
     * Four lines. The first starts with a quarter note whose glissando leads to the second note; the others
     * hold beams of one to three levels, flagged notes, another glissando and a fall.
     */
    BEAMS_STEMS_AND_SLIDES("beams-stems-and-slides", Map.of(
        Place.GLISSANDO_NOTE, onFirstLine(0))),

    /**
     * Five lines, the last with one note. The first holds four triplets: quarter notes, beamed eighth notes, one that starts
     * on a rest and one with a rest in the middle. The second holds a trill over one note and a trill
     * over three. The third holds a note and an ending with a closed second bracket, and the fourth a
     * left repeat, a note and an ending with an open second bracket.
     */
    SPAN_MARKS("span-marks", Map.of(
        Place.BRACKETED_TUPLET_NOTE, onFirstLine(0),
        Place.BEAMED_TUPLET_NOTE, onFirstLine(3),
        Place.REST_FIRST_TUPLET_START, onFirstLine(6),
        Place.REST_IN_MIDDLE_TUPLET_END, onFirstLine(11),
        Place.TRILL_NOTE, onSecondLine(2),
        Place.ENDING_NOTE, onThirdLine(1))),

    /**
     * Two lines on two pages of Letter size. The first has two notes, the second with an annotation
     * that the user moved so far up that the staff stands just above the bottom edge of the first
     * page. The second has one note.
     */
    STAFF_NEAR_PAGE_BOTTOM("staff-near-page-bottom", Map.of()),

    /**
     * One note with a syllable, so the song has no lint finding; the title is too long for the lines
     * that a title can have.
     */
    TITLE_THAT_DOES_NOT_FIT("title-that-does-not-fit", Map.of(Place.FIRST_NOTE, onFirstLine(0))),

    /** Three notes; the title font is one that no system has. */
    TITLE_FONT_NOT_INSTALLED("title-font-not-installed", Map.of()),

    /** Three notes; the title {@code Rock and roll} and the subtitle {@code A song of hope}. */
    TITLE_AND_SUBTITLE("title-and-subtitle", Map.of()),

    /** Two eighth notes on one pitch, with no beam. */
    TWO_EIGHTH_NOTES("two-eighth-notes", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.SECOND_NOTE, onFirstLine(1))),

    /** Two lines of two notes. */
    TWO_LINES_OF_TWO_NOTES("two-lines-of-two-notes", Map.of(
        Place.FIRST_NOTE, onFirstLine(0),
        Place.LAST_NOTE_OF_FIRST_LINE, onFirstLine(1),
        Place.FIRST_NOTE_OF_SECOND_LINE, onSecondLine(0),
        Place.SECOND_NOTE_OF_SECOND_LINE, onSecondLine(1))),

    /** Two notes on each line, with the lines on two pages at every page size. */
    TWO_PAGES("two-pages", Map.of()),

    /** Two notes, tied. */
    TWO_TIED_NOTES("two-tied-notes", Map.of(
        Place.SECOND_NOTE, onFirstLine(1))),

    /**
     * Two lines of two notes. One word, the song's only lyric, has a syllable on the last note of the
     * first line and another on the first note of the second.
     */
    WORD_ACROSS_LINE_BREAK("word-across-line-break", Map.of(Place.LAST_NOTE_OF_FIRST_LINE, onFirstLine(1)));

    /** A place that a test acts on, named for what stands there when the song is loaded. */
    enum Place {
        ACCENT_NOTE,
        ANNOTATED_NOTE,

        /**
         * A note that carries no attachment and takes one of any kind. It is never the song's first
         * element, which takes no tempo change and no beat change, and in a tuplet it is the first
         * note, because no later one takes them.
         */
        BARE_NOTE,

        BARLINE,
        BEAMED_TUPLET_NOTE,
        BEAT_CHANGE_NOTE,
        BRACKETED_TUPLET_NOTE,
        BREATH_MARK,
        DYNAMIC_NOTE,
        ENDING_NOTE,
        FALL_NOTE,
        FAST_NOTE,
        FERMATA_NOTE,
        FIRST_NOTE,
        FIRST_NOTE_AFTER_REPEAT,
        FIRST_NOTE_OF_SECOND_LINE,
        FIRST_NOTE_OF_THIRD_LINE,
        GLISSANDO_NOTE,
        GRACE_NOTE,
        HOST_NOTE,
        KEY_CHANGE_OF_SECOND_LINE,
        KEY_CHANGE_OF_THIRD_LINE,
        LAST_NOTE,
        LAST_NOTE_BEFORE_REPEAT,
        LAST_NOTE_OF_FIRST_LINE,

        /** A note where a line of the lyrics starts, which is not the first one of the song. */
        LINE_START_NOTE,

        /** A rest where a line of the lyrics starts, which is not the first one of the song. */
        LINE_START_REST,

        MARKED_NOTE,
        NOTE_AFTER_KEY_CHANGE_OF_SECOND_LINE,
        NOTE_AFTER_KEY_CHANGE_OF_THIRD_LINE,
        NOTE_AFTER_LINE_START_REST,
        NOTE_WITHOUT_LYRIC,
        REPEAT,
        REST,
        REST_FIRST_TUPLET_START,
        REST_IN_MIDDLE_TUPLET_END,
        SECOND_NOTE,
        SECOND_NOTE_OF_SECOND_LINE,
        SECOND_NOTE_OF_THIRD_LINE,
        TEMPO_CHANGE_NOTE,
        THIRD_NOTE,
        THIRD_NOTE_OF_SECOND_LINE,
        TRILL_NOTE
    }

    private final String fileName;
    private final Map<Place, ElementLocation> places;

    SongFixture(String fileName, Map<Place, ElementLocation> places) {
        this.fileName = fileName;
        this.places = places;
    }

    /** The name that {@link songscribe.Fixtures} takes, which has no extension. */
    String fileName() {
        return fileName;
    }

    /** @param place a place that this song has */
    ElementLocation at(Place place) {
        var location = places.get(place);

        if (location == null) {
            throw new IllegalArgumentException(this + " has no " + place);
        }

        return location;
    }

    private static ElementLocation onFirstLine(int elementIndex) {
        return new ElementLocation(ScoreDriver.FIRST_LINE, elementIndex);
    }

    private static ElementLocation onSecondLine(int elementIndex) {
        return new ElementLocation(ScoreDriver.SECOND_LINE,elementIndex);
    }

    private static ElementLocation onThirdLine(int elementIndex) {
        return new ElementLocation(ScoreDriver.THIRD_LINE,elementIndex);
    }
}
