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

package songscribe.io;

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;
import songscribe.dom.SyllableText;

/**
 * Populates per-note lyrics from a legacy {@code <lyrics>} blob, placing syllables on notes
 * exactly as the pre-2.0 program did.
 *
 * <p>Each line of the blob belongs to the score line at the same index. Within a line, a space,
 * a hyphen, an underscore and the line end each close a token, and every closed token takes the
 * next note or grace note, skipping every other element. An empty token takes its note without
 * text: it carries an open melisma, or passes under an open word. An underscore that closes a
 * syllable and leads, past further underscores, to a word character closes it with a hyphen and
 * takes one more note without text. {@code --} joins a compound word; at the start of a line it
 * continues the previous line's word.
 *
 * <p>A syllable that has no text, that lands on an element that cannot bear one, or that finds no
 * note left in its line is dropped. A blob line past the last score line is ignored. A word whose
 * next syllable is dropped ends on the syllable before it.
 */
public final class LegacyLyricsImporter {

    private static final String LINE_CONTINUATION_MARKER = "--";

    private static final char LINE_END = '\n';
    private static final char WORD_BREAK = ' ';
    private static final char HYPHEN = '-';
    private static final char EXTENDER = '_';

    private LegacyLyricsImporter() {
    }

    /**
     * @param changes receives a dropped syllable on the line of each dropped syllable, and an ended
     *     word on the line of each syllable that ends its word because its next syllable is dropped
     */
    public static void importLegacyLyrics(List<? extends Line> lines, String lyricsBlock, ReaderChanges changes) {
        if (lyricsBlock.isBlank()) {
            return;
        }

        var writer = new LyricWriter(changes);
        var lineStart = 0;

        for (var line : lines) {
            if (lineStart > lyricsBlock.length()) {
                break;
            }

            var lineEnd = lyricsBlock.indexOf(LINE_END, lineStart);

            if (lineEnd < 0) {
                lineEnd = lyricsBlock.length();
            }

            if (lineEnd > lineStart) {
                importLine(new SlotCursor(line), lyricsBlock, lineStart, lineEnd, writer);
            }

            lineStart = lineEnd + 1;

            if (!lyricsBlock.startsWith(String.valueOf(EXTENDER), lineStart)) {
                writer.closeMelisma();
            }
        }

        writer.closeMelisma();
    }

    private static void importLine(SlotCursor cursor, String block, int lineStart, int lineEnd, LyricWriter writer) {
        var textStart = block.startsWith(LINE_CONTINUATION_MARKER, lineStart)
            ? lineStart + LINE_CONTINUATION_MARKER.length()
            : lineStart;
        var tokenStart = textStart;

        for (var i = textStart; i <= lineEnd && cursor.hasNext(); i++) {
            var c = charInLine(block, i, lineEnd);

            if (c != WORD_BREAK && c != LINE_END && c != HYPHEN && c != EXTENDER) {
                continue;
            }

            var token = block.substring(tokenStart, i);

            if (c == HYPHEN) {
                var next = charInLine(block, i + 1, lineEnd);

                if (next == HYPHEN) {
                    writer.place(cursor, token, SyllableEnd.CONTINUES_COMPOUND);
                    i++;
                } else if (next == LINE_END) {
                    writer.place(cursor, token, SyllableEnd.CONTINUES);
                    i++;
                } else {
                    writer.place(cursor, token, SyllableEnd.CONTINUES);
                }
            } else if (c == EXTENDER) {
                var end = extenderEnd(block, i + 1);

                // The pre-2.0 program gave a line-initial underscore no note: it only continued
                // the previous line's chain.
                if (i > textStart) {
                    writer.place(cursor, token, end);
                }

                if (!token.isEmpty() && end == SyllableEnd.CONTINUES && cursor.hasNext()) {
                    writer.place(cursor, "", SyllableEnd.CONTINUES);
                }
            } else {
                writer.place(cursor, token, SyllableEnd.WORD_END);
            }

            tokenStart = i + 1;
        }

        if (!cursor.hasNext() && holdsSyllableText(block, tokenStart, lineEnd)) {
            writer.dropSyllable(cursor.line());
        }
    }

    private static char charInLine(String block, int index, int lineEnd) {
        return index >= lineEnd ? LINE_END : block.charAt(index);
    }

    private static boolean holdsSyllableText(String block, int from, int lineEnd) {
        for (var i = from; i < lineEnd; i++) {
            var c = block.charAt(i);

            if (c != WORD_BREAK && c != HYPHEN && c != EXTENDER) {
                return true;
            }
        }

        return false;
    }

    /**
     * How a syllable closed by an underscore ends: the run of underscores, including one that
     * continues on the next line, leads either to a word, which the syllable continues through a
     * hyphen, or to anything else, over which it holds a melisma.
     */
    private static SyllableEnd extenderEnd(String block, int from) {
        var index = from;

        while (index < block.length() && (block.charAt(index) == EXTENDER || startsContinuedExtender(block, index))) {
            index++;
        }

        if (index >= block.length()) {
            return SyllableEnd.MELISMA;
        }

        var c = block.charAt(index);

        return c == WORD_BREAK || c == LINE_END || c == HYPHEN ? SyllableEnd.MELISMA : SyllableEnd.CONTINUES;
    }

    private static boolean startsContinuedExtender(String block, int index) {
        return block.charAt(index) == LINE_END && index + 1 < block.length() && block.charAt(index + 1) == EXTENDER;
    }

    /**
     * The notes and grace notes of one line, in order: the elements a legacy token can take.
     */
    private static final class SlotCursor {

        private final Line line;
        private final int elementCount;
        private int nextIndex = 0;

        SlotCursor(Line line) {
            this.line = line;
            elementCount = line.effectiveElementCount();
            skipToSlot();
        }

        boolean hasNext() {
            return nextIndex < elementCount;
        }

        Line line() {
            return line;
        }

        Slot next() {
            var predecessor = nextIndex > 0 ? line.getElement(nextIndex - 1) : null;
            var slot = new Slot(line.getElement(nextIndex), predecessor);
            nextIndex++;
            skipToSlot();
            return slot;
        }

        private void skipToSlot() {
            while (nextIndex < elementCount && !line.getElement(nextIndex).getType().bearsSyllableText()) {
                nextIndex++;
            }
        }
    }

    /**
     * @param predecessor {@code null} when the element is first in its line
     */
    private record Slot(StaffElement element, @Nullable StaffElement predecessor) {

        boolean bearsSyllable() {
            return element.canBearSyllable(predecessor);
        }
    }

    /**
     * The last syllable kept, while it continues its word and no later syllable has been kept.
     */
    private record OpenWord(StaffElement element, Lyric.Syllable syllable, Line line) {
    }

    /**
     * Writes tokens onto slots, holding the melisma and the word that are open across tokens and
     * lines.
     */
    private static final class LyricWriter {

        private static final Script SCRIPT = Script.LATIN;

        private final ReaderChanges changes;

        private @Nullable StaffElement melismaStart = null;
        private @Nullable StaffElement lastCarrier = null;
        private @Nullable OpenWord openWord = null;

        LyricWriter(ReaderChanges changes) {
            this.changes = changes;
        }

        /**
         * @param token empty for a slot without text
         * @param end ignored for an empty token
         */
        void place(SlotCursor cursor, String token, SyllableEnd end) {
            var slot = cursor.next();

            if (token.isEmpty()) {
                if (melismaStart != null) {
                    putLyric(slot.element(), new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA));
                    lastCarrier = slot.element();
                }

                return;
            }

            closeMelisma();
            var text = SyllableText.from(token);

            if (text == null || !slot.bearsSyllable()) {
                dropSyllable(cursor.line());
                return;
            }

            var syllable = new Lyric.Syllable(text, end);
            putLyric(slot.element(), syllable);
            openWord = end.continuesWord() ? new OpenWord(slot.element(), syllable, cursor.line()) : null;

            if (end == SyllableEnd.MELISMA) {
                melismaStart = slot.element();
            }
        }

        /**
         * The word open before the dropped syllable ends there, because the syllable it continued
         * into is gone and the next kept syllable belongs to another word.
         */
        void dropSyllable(Line line) {
            changes.syllableDropped(line);
            var word = openWord;

            if (word == null) {
                return;
            }

            putLyric(word.element(), word.syllable().withEnd(SyllableEnd.WORD_END));
            changes.wordEnded(word.line());
            openWord = null;
        }

        /**
         * Stops the open melisma on its last carrier, or ends the word of a melisma that carried
         * over no note.
         */
        void closeMelisma() {
            var start = melismaStart;

            if (start == null) {
                return;
            }

            if (lastCarrier != null) {
                putLyric(lastCarrier, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));
            } else if (start.getLyricForScript(SCRIPT) instanceof Lyric.Syllable syllable) {
                putLyric(start, syllable.withEnd(SyllableEnd.WORD_END));
            }

            melismaStart = null;
            lastCarrier = null;
        }

        /**
         * Requires that {@code element} is on a line.
         */
        private static void putLyric(StaffElement element, Lyric lyric) {
            element.requireParentLine().write(element, new ElementWrite.PutLyric(SCRIPT, lyric));
        }
    }
}
