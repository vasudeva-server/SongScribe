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

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.FootnotesChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.LyricsField;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.RowHeightAdjustmentChange;
import songscribe.message.mutation.SongMetadataChange;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TempoChange;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;

/**
 * Replays a recorded batch of {@link Mutation}s on one song, undoing or redoing it.
 *
 * <p>It repairs nothing: the batch already holds every repair the edit made, as records of its
 * own. Valid only in replay mode and inside a modification bracket.
 *
 * <p>That the batch is whole, was recorded against this song, and has no edit interleaved is the
 * caller's obligation; nothing here checks it.
 */
final class MutationReplayer {

    private final Song song;

    MutationReplayer(Song song) {
        this.song = song;
    }

    /**
     * @param mutations the whole batch of one edit, whose effect is the song's most recent
     *                  unreplayed change
     */
    void undo(List<? extends Mutation> mutations) {
        for (var i = mutations.size() - 1; i >= 0; i--) {
            applyUndo(mutations.get(i));
        }
    }

    /**
     * @param mutations the whole batch of one edit, whose effect is the song's next
     *                  unreplayed change
     */
    void redo(List<? extends Mutation> mutations) {
        mutations.forEach(this::applyRedo);
    }

    private void applyUndo(Mutation mutation) {
        switch (mutation) {
            case ElementInsertion(var line, var index, var _) ->
                line.removeRange(ElementRange.single(index));
            case ElementDeletion(var line, var range, var deletedElements) -> {
                for (var i = 0; i < deletedElements.size(); i++) {
                    line.addElement(range.begin() + i, deletedElements.get(i));
                }
            }
            case ElementReplacement(var line, var index, var oldElement, var _) ->
                line.setElementStructurally(index, oldElement);
            case ElementModification modification ->
                restoreElementState(modification.inverse());
            case LineInsertion(var lineIndex, var _) -> song.removeLineStructurally(lineIndex);
            case LineDeletion(var lineIndex, var deletedLine) -> song.insertLineStructurally(lineIndex, deletedLine);
            case LineKeyChange(var line, var oldKey, var _) -> line.writeKey(oldKey);
            case SpanAddition(var _, var span) -> span.removeFrom();
            case SpanRemoval(var _, var span) -> span.addTo();
            case TieAddition(var line, var anchor) -> line.removeTie(anchor);
            case TieRemoval(var line, var anchor) -> line.addTie(anchor);
            case AccidentalRestamp restamp -> restoreAccidentalState(restamp.inverse());
            case SongMetadataChange(var oldValue, var _) -> song.setMetadata(oldValue);
            case TempoChange(var oldValue, var _) -> song.setTempo(oldValue);
            case FootnotesChange(var oldValue, var _) -> song.setFootnotes(oldValue);
            case RowHeightAdjustmentChange(var oldValue, var _) -> song.setRowHeightAdjustmentSs(oldValue);
            case LyricsChange(var field, var oldValue, var _) -> applyLyricsField(field, oldValue);
            case FontChange(var oldValue, var _) -> song.setFonts(oldValue);
        }
    }

    private void applyRedo(Mutation mutation) {
        switch (mutation) {
            case ElementInsertion(var line, var index, var element) -> line.addElement(index, element);
            case ElementDeletion(var line, var range, var _) -> line.removeRange(range);
            case ElementReplacement(var line, var index, var _, var newElement) ->
                line.setElementStructurally(index, newElement);
            case ElementModification modification ->
                restoreElementState(modification);
            case LineInsertion(var lineIndex, var line) -> song.insertLineStructurally(lineIndex, line);
            case LineDeletion(var lineIndex, var _) -> song.removeLineStructurally(lineIndex);
            case LineKeyChange(var line, var _, var newKey) -> line.writeKey(newKey);
            case SpanAddition(var _, var span) -> span.addTo();
            case SpanRemoval(var _, var span) -> span.removeFrom();
            case TieAddition(var line, var anchor) -> line.addTie(anchor);
            case TieRemoval(var line, var anchor) -> line.removeTie(anchor);
            case AccidentalRestamp restamp -> restoreAccidentalState(restamp);
            case SongMetadataChange(var _, var newValue) -> song.setMetadata(newValue);
            case TempoChange(var _, var newValue) -> song.setTempo(newValue);
            case FootnotesChange(var _, var newValue) -> song.setFootnotes(newValue);
            case RowHeightAdjustmentChange(var _, var newValue) -> song.setRowHeightAdjustmentSs(newValue);
            case LyricsChange(var field, var _, var newValue) -> applyLyricsField(field, newValue);
            case FontChange(var _, var newValue) -> song.setFonts(newValue);
        }
    }

    /**
     * The element keeps its identity, so the records of the batch that name it stay valid, and so
     * does the selection.
     */
    private static void restoreElementState(ElementModification modification) {
        var line = modification.line();
        line.applyChange(modification, () -> line.getElement(modification.index()).copyStateFrom(modification.afterElement()));
    }

    private static void restoreAccidentalState(AccidentalRestamp restamp) {
        restamp.line().applyChange(restamp, () -> restamp.note().restoreAccidentalState(restamp.after()));
    }

    private void applyLyricsField(LyricsField field, String text) {
        switch (field) {
            case UNDER -> song.setUnderLyrics(text);
            case BANGLA -> song.setBanglaLyrics(text);
            case TRANSLATED -> song.setTranslatedLyrics(text);
        }
    }
}
