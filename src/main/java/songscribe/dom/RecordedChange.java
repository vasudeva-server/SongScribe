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

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;

/**
 * One change the song made on its own during an edit or a load, before its report is built.
 *
 * @param where {@code null} only for a change with no place in the song
 */
public record RecordedChange(ChangeHeading heading, String description, @Nullable ChangeLines where) {

    /**
     * One entry stands for every accidental conversion in the file.
     */
    public static RecordedChange accidentalsConverted() {
        return new RecordedChange(
            ChangeHeading.ACCIDENTALS_CONVERTED,
            Strings.get(Strings.REPORT_ACCIDENTALS_DETAIL),
            null);
    }

    /**
     * @param stated the date of the music, as the file states it
     */
    public static RecordedChange musicDateDropped(String stated) {
        return dateDropped(Strings.REPORT_REASON_DATE_MUSIC, stated);
    }

    /**
     * The entry for a date of the music that kept its year, or its year and month.
     *
     * @param stated the whole date, as the file states it
     */
    public static RecordedChange musicDatePartDropped(String stated) {
        return dateDropped(Strings.REPORT_REASON_DATE_MUSIC_PART, stated);
    }

    /**
     * @param stated the date of the words, as the file states it
     */
    public static RecordedChange wordsDateDropped(String stated) {
        return dateDropped(Strings.REPORT_REASON_DATE_WORDS, stated);
    }

    /**
     * @param date a date of the music that {@code years} does not contain
     */
    public static RecordedChange musicDateOutOfRange(PartialDate date, PersonYears years) {
        return dateOutOfRange(Strings.REPORT_REASON_DATE_MUSIC_RANGE, date, years);
    }

    /**
     * @param date a date of the words that {@code years} does not contain
     */
    public static RecordedChange wordsDateOutOfRange(PartialDate date, PersonYears years) {
        return dateOutOfRange(Strings.REPORT_REASON_DATE_WORDS_RANGE, date, years);
    }

    private static RecordedChange dateOutOfRange(String reasonKey, PartialDate date, PersonYears years) {
        return dateDropped(reasonKey, date.isoDate(), years.firstYear(), years.lastYear());
    }

    private static RecordedChange dateDropped(String reasonKey, Object... args) {
        return new RecordedChange(ChangeHeading.DATES_REMOVED, Strings.get(reasonKey, args), null);
    }

    /**
     * One entry for {@code line}, however many hidden tempos it held and showed.
     *
     * @param line {@code null} when the song has no line to name
     */
    public static RecordedChange hiddenTempoShown(@Nullable Line line) {
        return new RecordedChange(
            ChangeHeading.HIDDEN_TEMPOS_SHOWN,
            Strings.get(Strings.REPORT_REASON_HIDDEN_TEMPO_NO_DESCRIPTION),
            line == null ? null : ChangeLines.on(line));
    }

    /**
     * Each line that lost a lyric gets one entry, however many it lost.
     */
    public static RecordedChange lyricDropped(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRICS_REMOVED,
            Strings.get(Strings.REPORT_LYRICS_DETAIL),
            ChangeLines.on(line));
    }

    /**
     * Each line that lost a syllable of a legacy lyric blob gets one entry, however many it lost.
     */
    public static RecordedChange syllableDropped(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRICS_REMOVED,
            Strings.get(Strings.REPORT_SYLLABLES_DETAIL),
            ChangeLines.on(line));
    }

    /**
     * Each line on which a word was ended, because the next syllable of the word was removed, gets
     * one entry, however many were.
     */
    public static RecordedChange wordEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.WORDS_ENDED,
            Strings.get(Strings.REPORT_WORDS_DETAIL),
            ChangeLines.on(line));
    }

    /**
     * The line on which the word that the song's last syllable continued was ended gets one entry,
     * however many scripts held such a word.
     */
    public static RecordedChange songEndWordEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.WORDS_ENDED,
            Strings.get(Strings.REPORT_WORDS_SONG_END_DETAIL),
            ChangeLines.on(line));
    }

    /**
     * Each line on which a lyric was rewritten gets one entry, however many were.
     */
    public static RecordedChange lyricChainsEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRIC_CHAINS_ENDED,
            Strings.get(Strings.REPORT_LYRIC_CHAINS_DETAIL),
            ChangeLines.on(line));
    }

    /**
     * Each line that lost a glissando gets one entry, however many it lost.
     */
    public static RecordedChange glissandoRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GLISSANDOS_REMOVED,
            Strings.get(Strings.REPORT_REASON_GRACE_GLISSANDO_HOST),
            ChangeLines.on(line));
    }

    /**
     * Each line that lost a grace note on its follower's pitch gets one entry, however many it
     * lost.
     */
    public static RecordedChange samePitchGraceNoteRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GRACE_NOTES_REMOVED,
            Strings.get(Strings.REPORT_REASON_GRACE_NOTE_SAME_PITCH),
            ChangeLines.on(line));
    }

    /**
     * The line on which the melisma that the song's last lyric sustained was stopped gets one
     * entry, however many scripts held such a melisma.
     */
    public static RecordedChange songEndMelismaStopped(Line line) {
        return new RecordedChange(
            ChangeHeading.MELISMAS_ENDED,
            Strings.get(Strings.REPORT_MELISMAS_SONG_END_DETAIL),
            ChangeLines.on(line));
    }

    /**
     * Each line on which a lyric was rewritten gets one entry, however many were.
     */
    public static RecordedChange melismasShortened(Line line) {
        return new RecordedChange(
            ChangeHeading.MELISMAS_SHORTENED,
            Strings.get(Strings.REPORT_MELISMAS_DETAIL),
            ChangeLines.on(line));
    }

    /**
     * Each removed attachment gets one entry, on {@code line}.
     *
     * @param reasonKey the key of the string that says why the attachment was removed
     */
    public static RecordedChange attachmentRemoved(Line line, Attachment attachment, String reasonKey) {
        var heading = switch (attachment) {
            case AnnotationAttachment ignored -> ChangeHeading.ANNOTATIONS_REMOVED;
            case DynamicAttachment ignored -> ChangeHeading.DYNAMICS_REMOVED;
            case FermataAttachment ignored -> ChangeHeading.FERMATAS_REMOVED;
            case TempoChangeAttachment ignored -> ChangeHeading.TEMPO_CHANGES_REMOVED;
            case BeatChangeAttachment ignored -> ChangeHeading.BEAT_CHANGES_REMOVED;
        };

        return new RecordedChange(heading, Strings.get(reasonKey), ChangeLines.on(line));
    }

    /**
     * One entry, on {@code line}, for each attachment of {@code element} that {@code holder} cannot
     * hold ({@link ElementType#canHold}).
     *
     * @param element still holds the attachments
     * @param holder the type that {@code element} has, or that it is converted to
     */
    public static List<RecordedChange> attachmentsNotHeld(Line line, StaffElement element, ElementType holder) {
        var reasonKey = holder.isBar()
            ? Strings.REPORT_REASON_BAR_CANNOT_HOLD
            : Strings.REPORT_REASON_DAMAGED_WRONG_ELEMENT;

        return element.attachmentsNotHeldBy(holder).stream()
            .map(attachment -> attachmentRemoved(line, attachment, reasonKey))
            .toList();
    }
}
