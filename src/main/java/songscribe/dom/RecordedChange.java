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

import songscribe.font.FontKey;

/**
 * One change the song made on its own during an edit or a load, before its report is built.
 */
public final class RecordedChange {

    private final ChangeHeading heading;

    private final ChangeReason reason;

    private final @Nullable ChangePlace where;

    /**
     * @param where {@code null} only for a change with no place in the song
     */
    RecordedChange(ChangeHeading heading, ChangeReason reason, @Nullable ChangePlace where) {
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
    @Nullable ChangePlace where() {
        return where;
    }

    @Override
    public String toString() {
        return heading + " (" + reason + ')';
    }

    public static RecordedChange accidentalsConverted() {
        return new RecordedChange(
            ChangeHeading.ACCIDENTALS_CONVERTED,
            ChangeReason.General.ACCIDENTALS_CONVERTED,
            null);
    }

    static RecordedChange dateChanged(ChangeReason.OfDate reason) {
        return new RecordedChange(ChangeHeading.DATES_CHANGED, reason, null);
    }

    /**
     * @param limit the limit of the range of {@code role} that the size became
     */
    public static RecordedChange fontSizeChanged(FontKey role, ChangeReason.FontSizeLimit limit) {
        return new RecordedChange(
            ChangeHeading.FONT_SIZES_CHANGED,
            new ChangeReason.FontSizeLimited(role, limit),
            null);
    }

    /**
     * @param line {@code null} when the song has no line to name
     */
    public static RecordedChange hiddenTempoShown(@Nullable Line line) {
        return new RecordedChange(
            ChangeHeading.HIDDEN_TEMPOS_SHOWN,
            ChangeReason.General.HIDDEN_TEMPO_NO_DESCRIPTION,
            line == null ? null : ChangeLines.on(line));
    }

    public static RecordedChange lyricDropped(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRICS_REMOVED,
            ChangeReason.General.LYRICS_OF_NO_SCRIPT,
            ChangeLines.on(line));
    }

    public static RecordedChange syllableDropped(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRICS_REMOVED,
            ChangeReason.General.SYLLABLES_NOT_PLACED,
            ChangeLines.on(line));
    }

    static RecordedChange restSyllableDropped(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRICS_REMOVED,
            ChangeReason.General.SYLLABLE_ON_REST,
            ChangeLines.on(line));
    }

    public static RecordedChange wordEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.WORDS_ENDED,
            ChangeReason.General.WORD_CUT,
            ChangeLines.on(line));
    }

    public static RecordedChange songEndWordEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.WORDS_ENDED,
            ChangeReason.General.WORD_AT_SONG_END,
            ChangeLines.on(line));
    }

    public static RecordedChange lyricChainsEnded(Line line) {
        return new RecordedChange(
            ChangeHeading.LYRIC_CHAINS_ENDED,
            ChangeReason.General.LYRIC_CHAIN_ACROSS_REPEAT,
            ChangeLines.on(line));
    }

    static RecordedChange glissandoRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GLISSANDOS_REMOVED,
            ChangeReason.General.GLISSANDO_NO_SECOND_NOTE,
            ChangeLines.on(line));
    }

    static RecordedChange graceGlissandoRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GLISSANDOS_REMOVED,
            ChangeReason.General.GRACE_GLISSANDO_HOST,
            ChangeLines.on(line));
    }

    static RecordedChange samePitchGlissandoRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GLISSANDOS_REMOVED,
            ChangeReason.General.GLISSANDO_SAME_PITCH,
            ChangeLines.on(line));
    }

    public static RecordedChange samePitchGraceNoteRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.GRACE_NOTES_REMOVED,
            ChangeReason.General.GRACE_GLISSANDO_SAME_PITCH,
            ChangeLines.on(line));
    }

    public static RecordedChange songEndMelismaStopped(Line line) {
        return new RecordedChange(
            ChangeHeading.MELISMAS_ENDED,
            ChangeReason.General.MELISMA_AT_SONG_END,
            ChangeLines.on(line));
    }

    public static RecordedChange melismasShortened(Line line) {
        return new RecordedChange(
            ChangeHeading.MELISMAS_SHORTENED,
            ChangeReason.General.MELISMA_ON_GRACE_NOTE,
            ChangeLines.on(line));
    }

    /**
     * @param stated the text that the file states as the number, which is not a song number
     */
    static RecordedChange songNumberRemoved(String stated) {
        return new RecordedChange(
            ChangeHeading.SONG_NUMBER_REMOVED,
            new ChangeReason.NotASongNumber(stated),
            null);
    }

    static RecordedChange songTitleAdded() {
        return new RecordedChange(ChangeHeading.SONG_TITLE_ADDED, ChangeReason.General.NO_SONG_TITLE, null);
    }

    public static RecordedChange pageMarginsChanged(ChangeReason reason) {
        return new RecordedChange(ChangeHeading.PAGE_MARGINS_CHANGED, reason, null);
    }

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
     * @param element still holds the attachments
     * @param replacement the type that {@code element} is converted to: a bar, or a type that can
     *     hold every attachment of {@code element} ({@link ElementType#canHold})
     */
    static List<RecordedChange> attachmentsLostTo(ElementType replacement, Line line, StaffElement element) {
        return element.attachmentsNotHeldBy(replacement).stream()
            .map(attachment -> attachmentRemoved(line, attachment, ChangeReason.General.BAR_CANNOT_HOLD))
            .toList();
    }

    static RecordedChange tieRemoved(Tie.Judgment.Reason reason, ChangeLines where) {
        return new RecordedChange(ChangeHeading.TIES_REMOVED, reason, where);
    }

    static RecordedChange noteMovedBack(ElementInLine note, NoteOffsetLimits.Cause cause) {
        var reason = switch (cause) {
            case BEAM -> ChangeReason.General.BEAMED_NOTE_TOO_CLOSE;
            case TIE -> ChangeReason.General.TIED_NOTE_NO_ROOM;
            case MELISMA -> ChangeReason.General.MELISMA_NO_ROOM;
            case GLISSANDO -> ChangeReason.General.GLISSANDO_NO_ROOM;
        };

        return new RecordedChange(ChangeHeading.NOTE_POSITIONS_CHANGED, reason, note);
    }

    /**
     * For a breath mark with no note or rest before it.
     */
    static RecordedChange breathMarkRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.BREATH_MARKS_REMOVED,
            ChangeReason.General.BREATH_MARK_HOST,
            ChangeLines.on(line));
    }

    /**
     * @param removedKey the key change that was removed with the bar, or {@code null} when none was
     */
    static RecordedChange tupletBarRemoved(Line line, @Nullable KeyChangeElement removedKey) {
        var reason = removedKey == null
            ? ChangeReason.General.BAR_INSIDE_TUPLET
            : ChangeReason.General.BAR_INSIDE_TUPLET_KEY;

        return new RecordedChange(ChangeHeading.BARLINES_REMOVED, reason, ChangeLines.on(line));
    }

    static RecordedChange tupletBreathMarkRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.BREATH_MARKS_REMOVED,
            ChangeReason.General.BREATH_MARK_INSIDE_TUPLET,
            ChangeLines.on(line));
    }

    static RecordedChange finalBarlineRemoved(Line line) {
        return new RecordedChange(
            ChangeHeading.FINAL_BARLINES_REMOVED,
            ChangeReason.General.FINAL_BARLINE_NOT_LAST,
            ChangeLines.on(line));
    }

    /**
     * The one entry for the barlines removed from the start of {@code line}, however many there
     * are.
     */
    static RecordedChange leadingBarsRemoved(Line line, StaffElementRun.LeadingBars removed) {
        var reason = removed.movedKey() == null
            ? ChangeReason.General.LEADING_BAR
            : ChangeReason.General.LEADING_BAR_KEY;

        return new RecordedChange(ChangeHeading.LEADING_BARS_REMOVED, reason, ChangeLines.on(line));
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

    public static RecordedChange tupletNumberUnreadable(Line line) {
        return new RecordedChange(
            ChangeHeading.TUPLETS_UPDATED,
            MarkDamage.UNREADABLE_TUPLET_NUMBER,
            ChangeLines.on(line));
    }

    /**
     * @param heading the heading for the removal of the damaged mark's kind
     * @param where {@code null} when the file puts the mark before its first line
     */
    public static RecordedChange damagedMark(ChangeHeading heading, MarkDamage damage, @Nullable ChangeLines where) {
        return new RecordedChange(heading, damage, where);
    }
}
