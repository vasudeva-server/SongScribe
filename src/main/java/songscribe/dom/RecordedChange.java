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

/**
 * One change the song made on its own during an edit or a load, before its report is built.
 */
public final class RecordedChange {

    private final ChangeHeading heading;

    private final ChangeReason reason;

    private final @Nullable ChangeLines where;

    /**
     * Not public, so that another package cannot pair a heading with a reason that does not belong
     * to it.
     *
     * @param where {@code null} only for a change with no place in the song
     */
    RecordedChange(ChangeHeading heading, ChangeReason reason, @Nullable ChangeLines where) {
        this.heading = heading;
        this.reason = reason;
        this.where = where;
    }

    ChangeHeading heading() {
        return heading;
    }

    ChangeReason reason() {
        return reason;
    }

    /**
     * @return {@code null} only for a change with no place in the song
     */
    @Nullable ChangeLines where() {
        return where;
    }

    @Override
    public String toString() {
        return heading + " (" + reason + ')';
    }

    /**
     * One entry stands for every accidental conversion in the file.
     */
    public static RecordedChange accidentalsConverted() {
        return new RecordedChange(
            ChangeHeading.ACCIDENTALS_CONVERTED,
            ChangeReason.General.ACCIDENTALS_CONVERTED,
            null);
    }

    /**
     * @param stated the date of the music, as the file states it
     */
    public static RecordedChange musicDateDropped(String stated) {
        return dateDropped(new ChangeReason.NoDate(ChangeReason.DatedPart.MUSIC, stated));
    }

    /**
     * The entry for a date of the music that kept its year, or its year and month.
     *
     * @param stated the whole date, as the file states it
     */
    public static RecordedChange musicDatePartDropped(String stated) {
        return dateDropped(new ChangeReason.DatePartKept(stated));
    }

    /**
     * @param stated the date of the words, as the file states it
     */
    public static RecordedChange wordsDateDropped(String stated) {
        return dateDropped(new ChangeReason.NoDate(ChangeReason.DatedPart.WORDS, stated));
    }

    /**
     * @param date a date of the music that {@code years} does not contain
     */
    public static RecordedChange musicDateOutOfRange(PartialDate date, PersonYears years) {
        return dateDropped(new ChangeReason.DateOutOfRange(ChangeReason.DatedPart.MUSIC, date, years));
    }

    /**
     * @param date a date of the words that {@code years} does not contain
     */
    public static RecordedChange wordsDateOutOfRange(PartialDate date, PersonYears years) {
        return dateDropped(new ChangeReason.DateOutOfRange(ChangeReason.DatedPart.WORDS, date, years));
    }

    private static RecordedChange dateDropped(ChangeReason reason) {
        return new RecordedChange(ChangeHeading.DATES_REMOVED, reason, null);
    }

    /**
     * One entry for {@code line}, however many hidden tempos it held and showed.
     *
     * @param line {@code null} when the song has no line to name
     */
    public static RecordedChange hiddenTempoShown(@Nullable Line line) {
        return new RecordedChange(
            ChangeHeading.HIDDEN_TEMPOS_SHOWN,
            ChangeReason.General.HIDDEN_TEMPO_NO_DESCRIPTION,
            line == null ? null : ChangeLines.on(line));
    }

    /**
     * Each line that lost a lyric gets one entry, however many it lost.
     */
    public static RecordedChange lyricDropped(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRICS_REMOVED,
            ChangeReason.General.LYRICS_OF_NO_SCRIPT,
            ChangeLines.on(line));
    }

    /**
     * Each line that lost a syllable of a legacy lyric blob gets one entry, however many it lost.
     */
    public static RecordedChange syllableDropped(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRICS_REMOVED,
            ChangeReason.General.SYLLABLES_NOT_PLACED,
            ChangeLines.on(line));
    }

    /**
     * Each line on which a word was ended, because the next syllable of the word was removed, gets
     * one entry, however many were.
     */
    public static RecordedChange wordEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.WORDS_ENDED,
            ChangeReason.General.WORD_CUT,
            ChangeLines.on(line));
    }

    /**
     * The line on which the word that the song's last syllable continued was ended gets one entry,
     * however many scripts held such a word.
     */
    public static RecordedChange songEndWordEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.WORDS_ENDED,
            ChangeReason.General.WORD_AT_SONG_END,
            ChangeLines.on(line));
    }

    /**
     * Each line on which a lyric was rewritten gets one entry, however many were.
     */
    public static RecordedChange lyricChainsEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRIC_CHAINS_ENDED,
            ChangeReason.General.LYRIC_CHAIN_ACROSS_REPEAT,
            ChangeLines.on(line));
    }

    /**
     * Each line that lost a glissando gets one entry, however many it lost.
     */
    public static RecordedChange glissandoRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GLISSANDOS_REMOVED,
            ChangeReason.General.GRACE_GLISSANDO_HOST,
            ChangeLines.on(line));
    }

    /**
     * Each line that lost a grace note on its follower's pitch gets one entry, however many it
     * lost.
     */
    public static RecordedChange samePitchGraceNoteRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GRACE_NOTES_REMOVED,
            ChangeReason.General.GRACE_NOTE_SAME_PITCH,
            ChangeLines.on(line));
    }

    /**
     * The line on which the melisma that the song's last lyric sustained was stopped gets one
     * entry, however many scripts held such a melisma.
     */
    public static RecordedChange songEndMelismaStopped(Line line) {
        return new RecordedChange(
            ChangeHeading.MELISMAS_ENDED,
            ChangeReason.General.MELISMA_AT_SONG_END,
            ChangeLines.on(line));
    }

    /**
     * Each line on which a lyric was rewritten gets one entry, however many were.
     */
    public static RecordedChange melismasShortened(Line line) {
        return new RecordedChange(
            ChangeHeading.MELISMAS_SHORTENED,
            ChangeReason.General.MELISMA_ON_GRACE_NOTE,
            ChangeLines.on(line));
    }

    /**
     * Each removed attachment gets one entry, on {@code line}.
     */
    static RecordedChange attachmentRemoved(Line line, Attachment attachment, ChangeReason reason) {
        var heading = switch (attachment) {
            case AnnotationAttachment ignored -> ChangeHeading.ANNOTATIONS_REMOVED;
            case DynamicAttachment ignored -> ChangeHeading.DYNAMICS_REMOVED;
            case FermataAttachment ignored -> ChangeHeading.FERMATAS_REMOVED;
            case TempoChangeAttachment ignored -> ChangeHeading.TEMPO_CHANGES_REMOVED;
            case BeatChangeAttachment ignored -> ChangeHeading.BEAT_CHANGES_REMOVED;
        };

        return new RecordedChange(heading, reason, ChangeLines.on(line));
    }

    /**
     * One entry, on {@code line}, for each attachment of {@code element} that {@code holder} cannot
     * hold ({@link ElementType#canHold}).
     *
     * @param element still holds the attachments
     * @param holder the type that {@code element} has, or that it is converted to; an edit passes
     *     only a bar, because the reason recorded for any other type says that the file placed the
     *     attachment there
     */
    public static List<RecordedChange> attachmentsNotHeld(Line line, StaffElement element, ElementType holder) {
        var reason = holder.isBar()
            ? ChangeReason.General.BAR_CANNOT_HOLD
            : MarkDamage.WRONG_ELEMENT;

        return element.attachmentsNotHeldBy(holder).stream()
            .map(attachment -> attachmentRemoved(line, attachment, reason))
            .toList();
    }

    /**
     * @param where the lines of the two notes the tie joined
     */
    static RecordedChange tieRemoved(Tie.Judgment.Reason reason, ChangeLines where) {
        return new RecordedChange(ChangeHeading.TIES_REMOVED, reason, where);
    }

    /**
     * Each line that lost a breath mark gets one entry, however many it lost.
     */
    static RecordedChange breathMarkRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.BREATH_MARKS_REMOVED,
            ChangeReason.General.BREATH_MARK_HOST,
            ChangeLines.on(line));
    }

    /**
     * Each removed final double barline gets one entry, on {@code line}.
     */
    static RecordedChange finalBarlineRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.FINAL_BARLINES_REMOVED,
            ChangeReason.General.FINAL_BARLINE_NOT_LAST,
            ChangeLines.on(line));
    }

    /**
     * @param tuplet a tuplet on {@code line} whose ratio the file does not state
     */
    static RecordedChange tupletUpdated(Line line, Tuplet tuplet) {
        return new RecordedChange(
            ChangeHeading.TUPLETS_UPDATED,
            new ChangeReason.RatioDerived(tuplet.getGrade(), tuplet.getRatio()),
            ChangeLines.on(line));
    }

    /**
     * @param heading the heading for the removal of the damaged mark's kind
     * @param where {@code null} when the mark has no place in the song
     */
    public static RecordedChange damagedMark(ChangeHeading heading, MarkDamage damage, @Nullable ChangeLines where) {
        return new RecordedChange(heading, damage, where);
    }
}
