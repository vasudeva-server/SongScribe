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
package songscribe.dom;

import songscribe.Strings;
import songscribe.font.FontKey;

/**
 * Why the song made a change on its own, as the user is told about it.
 *
 * <p>A reason holds values only, because a finished {@link ChangeReport} holds no model object.
 */
public sealed interface ChangeReason
    permits ChangeReason.FontSizeLimited, ChangeReason.General, ChangeReason.HairpinEndpoint,
    ChangeReason.MarginTooSmall, ChangeReason.NotASongNumber, ChangeReason.OfDate, ChangeReason.RatioDerived,
    MarkDamage, Tie.Judgment.Reason, TupletValidator.Reason {

    /**
     * The text is plain, not markup.
     */
    String text();

    enum General implements ChangeReason {
        ACCIDENTALS_CONVERTED(Strings.REPORT_ACCIDENTALS_DETAIL),
        BAR_CANNOT_HOLD(Strings.REPORT_REASON_BAR_CANNOT_HOLD),
        BAR_INSIDE_TUPLET(Strings.REPORT_REASON_BAR_INSIDE_TUPLET),
        BAR_INSIDE_TUPLET_KEY(Strings.REPORT_REASON_BAR_INSIDE_TUPLET_KEY),
        BEAMED_NOTE_TOO_CLOSE(Strings.REPORT_REASON_BEAMED_NOTE_TOO_CLOSE),
        BEAM_INSERTION_NOT_BEAMABLE(Strings.REPORT_REASON_BEAM_INSERTION_NOT_BEAMABLE),
        BEAM_NOT_BEAMABLE(Strings.REPORT_REASON_BEAM_NOT_BEAMABLE),
        BEAM_TIED_NOTES(Strings.REPORT_REASON_BEAM_TIED_NOTES),
        BEAM_TOO_FEW_NOTES(Strings.REPORT_REASON_BEAM_TOO_FEW_NOTES),
        BEAM_UNBEAMABLE_ELEMENT(Strings.REPORT_REASON_BEAM_UNBEAMABLE_ELEMENT),
        BEAT_CHANGE_REDUNDANT(Strings.REPORT_REASON_BEAT_CHANGE_REDUNDANT),
        BREATH_MARK_HOST(Strings.REPORT_REASON_BREATH_MARK_HOST),
        BREATH_MARK_INSIDE_TUPLET(Strings.REPORT_REASON_BREATH_MARK_INSIDE_TUPLET),
        DYNAMIC_INSIDE_HAIRPIN(Strings.REPORT_REASON_DYNAMIC_INSIDE_HAIRPIN),
        ENDING_BAR_AFTER_END(Strings.REPORT_REASON_ENDING_BAR_AFTER_END),
        ENDING_NOT_VALID(Strings.REPORT_REASON_ENDING_NOT_VALID),
        ENDING_NO_OPEN_SECTION(Strings.REPORT_REASON_ENDING_NO_OPEN_SECTION),
        ENDING_OVERLAP(Strings.REPORT_REASON_ENDING_OVERLAP),
        ENDING_SPLIT_NOT_RIGHT_REPEAT(Strings.REPORT_REASON_ENDING_SPLIT_NOT_RIGHT_REPEAT),
        ENDPOINT_DELETED(Strings.REPORT_REASON_ENDPOINT_DELETED),
        FERMATA_INSIDE_TUPLET(Strings.REPORT_REASON_FERMATA),
        FINAL_BARLINE_NOT_LAST(Strings.REPORT_REASON_FINAL_BARLINE_NOT_LAST),
        GLISSANDO_NO_ROOM(Strings.REPORT_REASON_GLISSANDO_NO_ROOM),
        GLISSANDO_NO_SECOND_NOTE(Strings.REPORT_REASON_GLISSANDO_NO_SECOND_NOTE),
        GLISSANDO_SAME_PITCH(Strings.REPORT_REASON_GLISSANDO_SAME_PITCH),
        GRACE_GLISSANDO_HOST(Strings.REPORT_REASON_GRACE_GLISSANDO_HOST),
        GRACE_GLISSANDO_SAME_PITCH(Strings.REPORT_REASON_GRACE_GLISSANDO_SAME_PITCH),
        HAIRPIN_NON_SINGLE_BAR(Strings.REPORT_REASON_HAIRPIN_NON_SINGLE_BAR),
        HAIRPIN_OPPOSITE_OVERLAP(Strings.REPORT_REASON_HAIRPIN_OPPOSITE_OVERLAP),
        HAIRPIN_TOO_FEW_NOTES(Strings.REPORT_REASON_HAIRPIN_TOO_FEW_NOTES),
        HIDDEN_TEMPO_NO_DESCRIPTION(Strings.REPORT_REASON_HIDDEN_TEMPO_NO_DESCRIPTION),
        LEADING_BAR(Strings.REPORT_REASON_LEADING_BAR),
        LEADING_BAR_KEY(Strings.REPORT_REASON_LEADING_BAR_KEY),
        /** For a file that states the width of its lines and no margins. */
        LINE_TOO_SHORT(Strings.REPORT_REASON_LINE_TOO_SHORT),
        /** For a file that states the width of its lines and no margins. */
        LINE_TOO_WIDE_FOR_PAGE(Strings.REPORT_REASON_LINE_TOO_WIDE_FOR_PAGE),
        LYRICS_OF_NO_SCRIPT(Strings.REPORT_LYRICS_DETAIL),
        LYRIC_CHAIN_ACROSS_REPEAT(Strings.REPORT_LYRIC_CHAINS_DETAIL),
        /** The top and the bottom margin that the file states are too large together. */
        MARGINS_LEAVE_LOW_CONTENT(Strings.REPORT_REASON_MARGINS_LEAVE_LOW_CONTENT),
        /** The left and the right margin that the file states are too large together. */
        MARGINS_LEAVE_SHORT_LINE(Strings.REPORT_REASON_MARGINS_LEAVE_SHORT_LINE),
        MARK_FIRST_ELEMENT(Strings.REPORT_REASON_MARK_FIRST_ELEMENT),
        MELISMA_AT_SONG_END(Strings.REPORT_MELISMAS_SONG_END_DETAIL),
        MELISMA_NO_ROOM(Strings.REPORT_REASON_MELISMA_NO_ROOM),
        MELISMA_ON_GRACE_NOTE(Strings.REPORT_MELISMAS_DETAIL),
        METRONOME_MARK_INSIDE_TUPLET(Strings.REPORT_REASON_METRONOME_MARK_INSIDE_TUPLET),
        NO_SONG_TITLE(Strings.REPORT_REASON_SONG_TITLE),
        /** The file states its margins incompletely or in contradiction. */
        PAGE_MARGINS_UNUSABLE(Strings.REPORT_REASON_PAGE_MARGINS_UNUSABLE),
        PASTE_FRAGMENT_DROPPED(Strings.REPORT_REASON_PASTE_FRAGMENT_DROPPED),
        PASTE_STRADDLED(Strings.REPORT_REASON_PASTE_STRADDLED),
        REPEATS_JOINED(Strings.REPORT_REASON_REPEATS_JOINED),
        REPLACED(Strings.REPORT_REASON_REPLACED),
        SYLLABLES_NOT_PLACED(Strings.REPORT_SYLLABLES_DETAIL),
        SYLLABLE_ON_REST(Strings.REPORT_SYLLABLES_REST_DETAIL),
        TEMPO_CHANGE_REDUNDANT(Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT),
        TIED_NOTE_NO_ROOM(Strings.REPORT_REASON_TIED_NOTE_NO_ROOM),
        TRILL_ENDPOINT_UNUSABLE(Strings.REPORT_REASON_TRILL_ENDPOINT_UNUSABLE),
        TRILL_REST_OR_BREATH_MARK(Strings.REPORT_REASON_TRILL_REST_OR_BREATH_MARK),
        TUPLET_INTERIOR_CHANGED(Strings.REPORT_REASON_TUPLET_INTERIOR_CHANGED),
        WORD_AT_SONG_END(Strings.REPORT_WORDS_SONG_END_DETAIL),
        WORD_CUT(Strings.REPORT_WORDS_DETAIL);

        private final Strings.PlainKey key;

        General(Strings.PlainKey key) {
            this.key = key;
        }

        @Override
        public String text() {
            return key.get();
        }
    }

    /** The element at an end of a hairpin cannot hold that end. */
    enum HairpinEndpoint implements ChangeReason {
        /** The element held the end until the song changed. */
        NO_LONGER_USABLE(Strings.REPORT_REASON_HAIRPIN_ENDPOINT_VERB_NO_LONGER),
        UNUSABLE(Strings.REPORT_REASON_HAIRPIN_ENDPOINT_VERB_CANNOT);

        private final Strings.PlainKey verbKey;

        HairpinEndpoint(Strings.PlainKey verbKey) {
            this.verbKey = verbKey;
        }

        @Override
        public String text() {
            return Strings.REPORT_REASON_HAIRPIN_ENDPOINT.format(verbKey.get());
        }
    }

    /** A limit of the sizes that a font of a role can have. */
    enum FontSizeLimit {
        LEAST,
        GREATEST
    }

    /**
     * The file states a font size outside the range of its role.
     *
     * @param limit the limit that the size became
     */
    record FontSizeLimited(FontKey role, FontSizeLimit limit) implements ChangeReason {

        @Override
        public String text() {
            var sizes = role.sizes();

            return switch (limit) {
                case LEAST -> Strings.REPORT_REASON_FONT_SIZE_TOO_SMALL.format(roleName(), sizes.least().points());
                case GREATEST -> Strings.REPORT_REASON_FONT_SIZE_TOO_LARGE.format(roleName(), sizes.greatest().points());
            };
        }

        private String roleName() {
            var key = switch (role) {
                case TITLE -> Strings.REPORT_FONT_ROLE_TITLE;
                case SUBTITLE -> Strings.REPORT_FONT_ROLE_SUBTITLE;
                case LYRICS -> Strings.REPORT_FONT_ROLE_LYRICS;
                case BLOCK_TEXT -> Strings.REPORT_FONT_ROLE_BLOCK_TEXT;
                case ATTRIBUTION -> Strings.REPORT_FONT_ROLE_ATTRIBUTION;
                case SUB_ATTRIBUTION -> Strings.REPORT_FONT_ROLE_SUB_ATTRIBUTION;
                case ANNOTATION -> Strings.REPORT_FONT_ROLE_ANNOTATION;
                case BANGLA -> Strings.REPORT_FONT_ROLE_BANGLA;
                case FOOTNOTE -> Strings.REPORT_FONT_ROLE_FOOTNOTE;
                case PAGE_NUMBER -> Strings.REPORT_FONT_ROLE_PAGE_NUMBER;
            };

            return key.get();
        }
    }

    /** The file states a margin that is below its least value. */
    record MarginTooSmall(MarginName name) implements ChangeReason {

        @Override
        public String text() {
            var key = switch (name) {
                case TOP -> Strings.REPORT_REASON_MARGIN_TOO_SMALL_TOP;
                case BOTTOM -> Strings.REPORT_REASON_MARGIN_TOO_SMALL_BOTTOM;
                case LEFT -> Strings.REPORT_REASON_MARGIN_TOO_SMALL_LEFT;
                case RIGHT -> Strings.REPORT_REASON_MARGIN_TOO_SMALL_RIGHT;
                case INSIDE -> Strings.REPORT_REASON_MARGIN_TOO_SMALL_INSIDE;
                case OUTSIDE -> Strings.REPORT_REASON_MARGIN_TOO_SMALL_OUTSIDE;
            };

            return key.get();
        }
    }

    /**
     * The file states a number of the song that is no song number.
     *
     * @param stated the number, as the file states it
     */
    record NotASongNumber(String stated) implements ChangeReason {

        @Override
        public String text() {
            return Strings.REPORT_REASON_SONG_NUMBER.format(stated);
        }
    }

    /** What a date of the song is the date of. */
    enum DatedPart {
        MUSIC,
        WORDS
    }

    /** Why a date of the song is not the date that its file states. */
    sealed interface OfDate extends ChangeReason {}

    /**
     * The file states a date that is no date.
     *
     * @param stated the date, as the file states it
     */
    record NoDate(DatedPart part, String stated) implements OfDate {

        @Override
        public String text() {
            var key = switch (part) {
                case MUSIC -> Strings.REPORT_REASON_DATE_MUSIC;
                case WORDS -> Strings.REPORT_REASON_DATE_WORDS;
            };

            return key.format(stated);
        }
    }

    /**
     * The file states a date that is no date, and the part of it that is a date was
     * kept: the year, or the year and the month.
     *
     * @param stated the whole date, as the file states it
     */
    record DatePartKept(DatedPart part, String stated) implements OfDate {

        @Override
        public String text() {
            var key = switch (part) {
                case MUSIC -> Strings.REPORT_REASON_DATE_MUSIC_PART;
                case WORDS -> Strings.REPORT_REASON_DATE_WORDS_PART;
            };

            return key.format(stated);
        }
    }

    /**
     * The file states a day that the month does not have, so the day was changed to the last one.
     *
     * @param stated the whole date, as the file states it
     * @param date   the date with the changed day
     */
    record DayChanged(DatedPart part, String stated, PartialDate.Stated date) implements OfDate {

        @Override
        public String text() {
            var key = switch (part) {
                case MUSIC -> Strings.REPORT_REASON_DATE_MUSIC_DAY;
                case WORDS -> Strings.REPORT_REASON_DATE_WORDS_DAY;
            };

            return key.format(stated, date.isoDate());
        }
    }

    /**
     * @param date a date that {@code years} does not contain
     */
    record DateOutOfRange(DatedPart part, PartialDate.Stated date, PersonYears years) implements OfDate {

        @Override
        public String text() {
            var key = switch (part) {
                case MUSIC -> Strings.REPORT_REASON_DATE_MUSIC_RANGE;
                case WORDS -> Strings.REPORT_REASON_DATE_WORDS_RANGE;
            };

            return key.format(date.isoDate(), years.firstYear(), years.lastYear());
        }
    }

    /**
     * The file states no ratio for a tuplet, so the ratio was derived.
     */
    record RatioDerived(TupletGrade grade, TupletNormalTime ratio) implements ChangeReason {

        @Override
        public String text() {
            return Strings.REPORT_UPDATED_DETAIL.format(grade.number(), ratio.normalNotes());
        }
    }
}
