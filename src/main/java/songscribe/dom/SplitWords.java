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

import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The words that the insertion or the deletion of a line splits, in every script.
 *
 * <p>A word is split when the new line comes between two of its syllables, or when the deleted line
 * holds some of its syllables and another line holds the others. The edit deletes each such word
 * whole, on every line, so no part of a word stays. A word that crosses a line with no syllable on
 * it is not split when that line is deleted.
 *
 * <p>The answer is true of the song before the edit.
 */
public final class SplitWords {

    /**
     * Where the split words stand, as seen from the new or the deleted line.
     */
    public enum Place {
        END_OF_PREVIOUS_LINE,
        START_OF_NEXT_LINE,
        BOTH
    }

    private record Word(Script script, LyricPosition<Line> firstSyllable) {

        void delete() {
            firstSyllable.run().lyricChain(script).deleteWord(firstSyllable);
        }
    }

    private final Set<Word> fromPreviousLine = new LinkedHashSet<>();

    private final Set<Word> intoNextLine = new LinkedHashSet<>();

    private SplitWords() {
    }

    /**
     * @param index {@code 0..}{@link Song#lineCount()}, the index that the new line takes
     */
    public static SplitWords ofLineInsertion(Song song, int index) {
        var words = new SplitWords();

        if (index == 0) {
            return words;
        }

        var previousLine = song.getLine(index - 1);

        for (var script : Script.values()) {
            var crossing = previousLine.lyricChain(script).wordAcross(previousLine.elementCount());

            if (crossing != null) {
                words.fromPreviousLine.add(new Word(script, crossing.first()));
            }
        }

        return words;
    }

    public static SplitWords ofLineDeletion(Line line) {
        var words = new SplitWords();

        for (var script : Script.values()) {
            var chain = line.lyricChain(script);
            var entering = chain.wordAcross(0);
            var leaving = chain.wordAcross(line.elementCount());

            if (entering != null && entering.after().run() == line) {
                words.fromPreviousLine.add(new Word(script, entering.first()));
            }

            if (leaving != null && leaving.before().run() == line) {
                var word = new Word(script, leaving.first());

                if (!words.fromPreviousLine.contains(word)) {
                    words.intoNextLine.add(word);
                }
            }
        }

        return words;
    }

    /**
     * @return {@code null} when the edit splits no word. A word that runs through the whole deleted
     *     line counts at the end of the previous line only.
     */
    public @Nullable Place place() {
        if (fromPreviousLine.isEmpty()) {
            return intoNextLine.isEmpty() ? null : Place.START_OF_NEXT_LINE;
        }

        return intoNextLine.isEmpty() ? Place.END_OF_PREVIOUS_LINE : Place.BOTH;
    }

    /**
     * Must be called inside the edit's modification bracket, before the line is inserted or deleted.
     */
    void delete() {
        fromPreviousLine.forEach(Word::delete);
        intoNextLine.forEach(Word::delete);
    }
}
