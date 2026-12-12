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
     * Each removed mark gets one entry, on {@code line}.
     */
    public static RecordedChange redundantMarkRemoved(Line line, MetronomeAttachment mark) {
        var heading = switch (mark) {
            case TempoChangeAttachment ignored -> ChangeHeading.TEMPO_CHANGES_REMOVED;
            case BeatChangeAttachment ignored -> ChangeHeading.BEAT_CHANGES_REMOVED;
        };
        var reason = switch (mark) {
            case TempoChangeAttachment ignored -> Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT;
            case BeatChangeAttachment ignored -> Strings.REPORT_REASON_BEAT_CHANGE_REDUNDANT;
        };

        return new RecordedChange(heading, Strings.get(reason), ChangeLines.on(line));
    }
}
