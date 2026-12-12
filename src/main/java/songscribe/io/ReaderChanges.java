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
package songscribe.io;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.RecordedChange;
import songscribe.dom.Song;

/**
 * The changes a file reader makes to what the file says while it reads one file, collected so that
 * every reader reports them in the same order. One instance serves one read.
 */
public final class ReaderChanges {

    private boolean accidentalConverted = false;

    private final Set<Line> linesThatDroppedLyrics = new LinkedHashSet<>();
    private final Set<Line> linesThatDroppedSyllables = new LinkedHashSet<>();
    private final Set<Line> linesThatEndedWords = new LinkedHashSet<>();
    private final Set<Line> linesThatShowedHiddenTempos = new LinkedHashSet<>();
    private boolean songTempoShown = false;

    /**
     * Records that the reader converted a retired accidental to its replacement.
     */
    public void accidentalConverted() {
        accidentalConverted = true;
    }

    /**
     * Records that the reader dropped a lyric from a note on {@code line}.
     */
    public void lyricDropped(Line line) {
        linesThatDroppedLyrics.add(line);
    }

    /**
     * Records that the reader dropped a syllable of a legacy lyric blob that belongs to
     * {@code line}.
     */
    public void syllableDropped(Line line) {
        linesThatDroppedSyllables.add(line);
    }

    /**
     * Records that the reader ended a word on a syllable on {@code line} that continued it.
     */
    public void wordEnded(Line line) {
        linesThatEndedWords.add(line);
    }

    /**
     * Records that the reader showed the hidden tempo of the song itself.
     */
    public void songTempoShown() {
        songTempoShown = true;
    }

    /**
     * Records that the reader showed a hidden tempo change on an element of {@code line}.
     */
    public void hiddenTempoShown(Line line) {
        linesThatShowedHiddenTempos.add(line);
    }

    /**
     * Must be called once, after the reader has read the whole file.
     *
     * @effects reports through {@link Song#report}, in this order, one
     *     {@link RecordedChange#accidentalsConverted} entry when any accidental was converted, then
     *     one {@link RecordedChange#lyricDropped} entry for each line that lost a lyric, then one
     *     {@link RecordedChange#syllableDropped} entry for each line that lost a syllable, then one
     *     {@link RecordedChange#wordEnded} entry for each line on which a word was ended; each group
     *     is in the order in which its lines were first recorded; then one
     *     {@link RecordedChange#hiddenTempoShown} entry for each line that held a hidden tempo shown,
     *     where the song's own tempo counts for the song's first line, and has no place when the song
     *     has no line
     */
    public void reportTo(Song song) {
        if (accidentalConverted) {
            song.report(RecordedChange.accidentalsConverted());
        }

        reportEach(song, linesThatDroppedLyrics, RecordedChange::lyricDropped);
        reportEach(song, linesThatDroppedSyllables, RecordedChange::syllableDropped);
        reportEach(song, linesThatEndedWords, RecordedChange::wordEnded);
        reportHiddenTempos(song);
    }

    private void reportHiddenTempos(Song song) {
        var lines = new LinkedHashSet<@Nullable Line>();

        if (songTempoShown) {
            lines.add(song.getLines().isEmpty() ? null : song.getLines().getFirst());
        }

        lines.addAll(linesThatShowedHiddenTempos);

        for (var line : lines) {
            song.report(RecordedChange.hiddenTempoShown(line));
        }
    }

    private static void reportEach(Song song, Set<Line> lines, Function<Line, RecordedChange> changeOn) {
        for (var line : lines) {
            song.report(changeOn.apply(line));
        }
    }
}
