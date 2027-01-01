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

package songscribe.ui.component;

import java.time.Duration;
import java.util.Collections;
import java.util.IdentityHashMap;

import net.engio.mbassy.listener.Handler;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.TieReach;
import songscribe.message.HandlerPriority;
import songscribe.message.MessageCenter;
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
import songscribe.message.mutation.PageSetupChange;
import songscribe.message.mutation.RowHeightAdjustmentChange;
import songscribe.message.mutation.SongMetadataChange;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TempoChange;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;
import songscribe.message.notification.EditWasRefusedNotification;
import songscribe.message.notification.EntryStateDidChangeNotification;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.message.notification.SongWasEditedNotification;
import songscribe.message.notification.TextEditingDidChangeNotification;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.component.score.MainPanel;
import songscribe.ui.playback.PlaybackState;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.util.Debounce;

/**
 * Brings the score view up to date after a change that the message bus reports.
 *
 * <h2>Lifecycle</h2>
 * Process-lifetime; never disposed.
 */
final class ScoreViewRefresh {

    private static final Duration REPAINT_DEBOUNCE_DELAY = Duration.ofMillis(300);

    /**
     * Must stay above {@link HandlerPriority#HIGH}: every other handler of a song change that reads
     * the selection must run later, or it reads positions that no longer exist.
     */
    private static final int SELECTION_REVALIDATION_PRIORITY = HandlerPriority.ABOVE_HIGH;

    private final ScoreView score;
    private final SelectionCoordinator selectionCoordinator;
    private final Debounce repaintDebounce;

    ScoreViewRefresh(ScoreView score, SelectionCoordinator selectionCoordinator, MessageCenter messageCenter) {
        this.score = score;
        this.selectionCoordinator = selectionCoordinator;
        repaintDebounce = Debounce.rescheduling(REPAINT_DEBOUNCE_DELAY, score::repaint);

        messageCenter.addProcessListener(this);
    }

    @Handler
    public void entryStateDidChange(EntryStateDidChangeNotification message) {
        score.getPreviewManager().rebuildPreviewElement();
    }

    @Handler
    public void textEditingDidChange(TextEditingDidChangeNotification message) {
        score.textEditingDidChange(message.textEditing());
    }

    @Handler(priority = SELECTION_REVALIDATION_PRIORITY)
    public void songDidChange(SongDidChangeNotification message) {
        // Stays the first statement, so that nothing below reads the selection before it is
        // brought up to date with this batch.
        selectionCoordinator.revalidate(message);

        var mainPanel = score.getMainPanel();

        var batch = message.getBatch();
        var changesEveryLine = batch.hasMutationOf(PageSetupChange.class) || batch.hasMutationOf(FontChange.class);

        if (changesEveryLine) {
            mainPanel.allTextsDidChange();

            // The score view itself paints the outlines and the footer, which would otherwise stay as
            // they were until the debounced repaint, after the music has moved.
            score.repaint();
        }

        // Three mutually exclusive cases for the staff, checked widest first: a line insert or
        // delete rebuilds the LineComponent list; a change that reaches every line invalidates every
        // LineComponent's layout; and a line-scoped change invalidates only the LineComponents the
        // change affects: every line a mutation writes, which a lyric chain repair can carry onto
        // the line before or after the edited one, every line a tie crossing a line break reaches,
        // and every line a key move reaches.
        //
        // The rebuild is tested ahead of the every-line case because it subsumes it — it
        // recreates every LineComponent, layout and all — while the reverse is not true, and a batch
        // that changes fonts or the page setup and inserts a line carries both.
        if (batch.hasMutationOf(LineInsertion.class) || batch.hasMutationOf(LineDeletion.class)) {
            // rebuildLineComponents() is the only add/remove primitive for LineComponents;
            // per-line invalidation cannot add a component for an inserted line or remove one
            // for a deleted line. Coarse (recreates every LineComponent) but correct for both
            // forward edits and undo/redo replay, which funnel through this same handler.
            mainPanel.rebuildLineComponents();
        } else if (changesEveryLine || batch.hasMutationOf(RowHeightAdjustmentChange.class)) {
            mainPanel.invalidateLineLayouts();
        } else {
            var touched = batch.linesTouched();

            if (!touched.isEmpty()) {
                var reach = Collections.<Line>newSetFromMap(new IdentityHashMap<>());
                reach.addAll(touched);
                var keyInheritance = message.getSong().keyInheritance();

                // Without the lines a key move reaches, those lines keep stale spacing or the old key.
                for (var mutation : batch.mutations()) {
                    reach.addAll(TieReach.reach(mutation));
                    reach.addAll(keyInheritance.keyMoveReach(mutation));
                }

                mainPanel.invalidateLineLayouts(reach);
            }
        }

        // Additive, not a fourth case in the chain: a Song Settings commit carries metadata
        // alongside fonts and tempo and can arrive in the same batch as a line-scoped mutation
        // elsewhere in the song, where the chain above would invalidate that line and leave
        // line 0 — which lays out the attribution and the tempo mark — holding its stale layout.
        invalidateMetadataViews(message, mainPanel);
        invalidateLyricTextViews(message, mainPanel);

        // Nothing paginates here. Every branch above ends in a revalidate, and the validation asks for
        // the pages of the song as it is then.

        repaintDebounce.trigger();
    }

    private static void invalidateMetadataViews(SongDidChangeNotification message, MainPanel mainPanel) {
        var firstLineAffected = false;

        for (var mutation : message.getBatch().mutations()) {
            switch (mutation) {
                case SongMetadataChange _ -> {
                    firstLineAffected = true;
                    mainPanel.titlesDidChange();

                    // The metadata says whether the translation is official, which its header states.
                    mainPanel.lyricsDidChange();
                }

                case TempoChange _ -> firstLineAffected = true;

                case FootnotesChange _ -> mainPanel.footnotesDidChange();

                // Lists every other kind of change, so that a new kind does not compile until
                // someone classifies it.
                case ElementInsertion _, ElementDeletion _, ElementReplacement _, ElementModification _,
                     LineInsertion _, LineDeletion _, LineKeyChange _, SpanAddition _, SpanRemoval _,
                     TieAddition _, TieRemoval _, AccidentalRestamp _, RowHeightAdjustmentChange _,
                     LyricsChange _, FontChange _, PageSetupChange _ -> { }
            }
        }

        if (firstLineAffected) {
            mainPanel.invalidateFirstLineLayout();
        }
    }

    private static void invalidateLyricTextViews(SongDidChangeNotification message, MainPanel mainPanel) {
        if (message.getBatch().hasMutationOf(LyricsChange.class)) {
            mainPanel.lyricsDidChange();
        }
    }

    @Handler
    public void editWasRefused(EditWasRefusedNotification message) {
        // The message does not name the lines that the edit touched. Their layouts can hold an
        // attachment that the reversal replaced with a copy, or a grace note that the reversal took
        // off the line.
        score.getMainPanel().invalidateLineLayouts();

        score.deferredAlerts().show(() -> OptionDialogs.showErrorMessage(
            null,
            Strings.ALERT_TITLE_SPEED_OUT_OF_RANGE,
            LocalizedMessage.of(Strings.ERROR_EDIT_SPEED_OUT_OF_RANGE)));
    }

    @Handler
    public void songWasEdited(SongWasEditedNotification message) {
        if (message.lostLineStart()) {
            score.deferredAlerts().show(LineStartPrompt::tellOfLoss);
        }
    }

    @Handler
    public void playbackStateDidChange(PlaybackStateDidChangeNotification message) {
        if (message.getState() == PlaybackState.PLAYING) {
            return;
        }

        score.repaint();
    }
}
