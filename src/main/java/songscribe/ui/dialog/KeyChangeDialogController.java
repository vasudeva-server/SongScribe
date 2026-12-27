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
package songscribe.ui.dialog;

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.KeyChangeSite;
import songscribe.dom.KeyEdit;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.layout.KeyEditFitCalculator;
import songscribe.layout.LyricMeasurement;
import songscribe.ui.FitRefusals;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.MainFrame;
import songscribe.undo.OpNames;

/**
 * Decides and writes a key change for {@link KeyChangeDialog}.
 *
 * <p><strong>An edit that cannot be drawn is refused before it is written.</strong> A key change
 * claims horizontal space on every line it re-keys, and can add accidentals to other lines. The
 * dialog stays open on the refused choice.
 */
public final class KeyChangeDialogController extends DialogController<Key, Key> {

    private final KeyChangeSite site;
    private final LyricMeasurement lyricMeasurement;

    public KeyChangeDialogController(KeyChangeSite site, LyricMeasurement lyricMeasurement) {
        this.site = site;
        this.lyricMeasurement = lyricMeasurement;
    }

    /**
     * @param line the line whose own key is edited. For a cautionary key at the end of a line, this
     *             is the line after that one.
     */
    public static void editLineKey(MainFrame mainFrame, Line line) {
        open(mainFrame, new KeyChangeSite.LineKey(line));
    }

    /**
     * @param keyChange is on a line
     */
    public static void editKeyChange(MainFrame mainFrame, KeyChangeElement keyChange) {
        open(mainFrame, new KeyChangeSite.ExistingKeyChange(keyChange));
    }

    /**
     * @param insertionIndex an index that {@link Line#canInsertKeyChangeAt} accepts
     */
    public static void addKeyChange(MainFrame mainFrame, Line line, int insertionIndex) {
        open(mainFrame, new KeyChangeSite.NewPosition(line, insertionIndex));
    }

    private static void open(MainFrame mainFrame, KeyChangeSite site) {
        var score = mainFrame.getScoreView();
        var controller = new KeyChangeDialogController(site, score.getLyricMeasurement());
        new KeyChangeDialog(mainFrame, controller.ops()).show();
    }

    @Override
    protected Key read() {
        return site.keyInEffect();
    }

    @Override
    protected boolean wouldChange(Key values) {
        return site.wouldChangeAnything(values);
    }

    /**
     * A key change that does not fit is refused. The refusal says "this line" when the line of an
     * inserted or existing key change is full. It says that the change pushes one or more lines past
     * the margin when a line whose key is changed at its start is full, or when another line that
     * takes the new key is full. It says "another line" when the full line keeps its key.
     */
    @Override
    protected @Nullable ValidationFailure validate(Key values) {
        return switch (KeyEditFitCalculator.judge(KeyEdit.of(site, values), lyricMeasurement)) {
            case FITS -> null;
            case EDITED_LINE_FULL -> refusal(editedLineFull());
            case OTHER_LINE_FULL -> refusal(LocalizedMessage.of(Strings.ERROR_LINE_FULL_KEY_CHANGE));
            case LINE_IN_SAME_KEY_FULL -> refusal(LocalizedMessage.of(Strings.ERROR_LINE_FULL_OTHER_LINE));
        };
    }

    private static ValidationFailure refusal(LocalizedMessage message) {
        return new ValidationFailure(Strings.ALERT_TITLE_LINE_TOO_FULL, message);
    }

    private LocalizedMessage editedLineFull() {
        return switch (site) {
            case KeyChangeSite.LineKey _ -> LocalizedMessage.of(Strings.ERROR_LINE_FULL_KEY_CHANGE);
            case KeyChangeSite.ExistingKeyChange _, KeyChangeSite.NewPosition _ ->
                FitRefusals.elementDoesNotFit(ElementType.Kind.KEY_CHANGE);
        };
    }

    /**
     * A commit is one undo step. Undo names it "Add Key Change" when it puts a new key change inside
     * a line, "Remove Key Change" when it takes one out because the chosen key is the key in force
     * before it, and "Edit Key" for every other edit, which includes every edit of the key at the
     * start of a line.
     */
    @Override
    protected AfterCommit commit(Key values) {
        var edit = KeyEdit.of(site, values);

        return AfterCommit.from(site.line().getSong().edit(label(edit), edit::apply));
    }

    private static OpName label(KeyEdit edit) {
        return switch (edit.effect()) {
            case ADDS_KEY_CHANGE -> OpNames.addName(ElementType.KEY_CHANGE);
            case REMOVES_KEY_CHANGE -> OpNames.removeName(List.of(ElementType.KEY_CHANGE));
            case REWRITES_KEY -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_KEY);
        };
    }
}
