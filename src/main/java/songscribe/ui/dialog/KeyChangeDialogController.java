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

/**
 * Everything {@link KeyChangeDialog} is not allowed to know: which line the notator pointed at,
 * what key is in effect there, whether the change will still fit, and which commit route writes it.
 *
 * <p>Each of the key-editing gestures has its own entry point, and a {@link KeyChangeSite} names
 * the place the change is bound to.
 *
 * <p><strong>An edit that cannot be drawn is refused before it is written.</strong> A key change
 * claims horizontal space on every line it re-keys, and can add accidentals to other lines. A
 * refusal names the line with no room: "this line" only for the line that holds the key change, and
 * the accidentals when they are what does not fit. The dialog stays open on the refused choice.
 */
public final class KeyChangeDialogController extends DialogController<Key, Key> {

    private final KeyChangeSite site;
    private final LyricMeasurement lyricMeasurement;

    public KeyChangeDialogController(KeyChangeSite site, LyricMeasurement lyricMeasurement) {
        this.site = site;
        this.lyricMeasurement = lyricMeasurement;
    }

    /**
     * Serves both a double-click on the header and one on the cautionary at the end of the line
     * <em>before</em> it, which depicts this line's key: the caller resolves which line it is
     * about.
     */
    public static void editLineKey(MainFrame mainFrame, Line line) {
        open(mainFrame, new KeyChangeSite.LineKey(line));
    }

    /**
     * @param keyChange the key change the notator double-clicked, which is on a line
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
        new KeyChangeDialog(mainFrame, controller.ops()).setVisible(true);
    }

    /**
     * The key already in effect where this change is bound: what the combo opens on.
     */
    @Override
    protected Key read() {
        return site.keyInEffect();
    }

    @Override
    protected boolean dataWasModified(Key values) {
        return site.wouldChangeAnything(values);
    }

    /**
     * Refuses a key change that will not fit, and takes no other view of the notator's choice.
     * The refusal names the line with no room: "this line" only for the line that holds the key
     * change, and the accidentals when they are what does not fit.
     */
    @Override
    protected ValidationResult validate(Key values) {
        return switch (KeyEditFitCalculator.judge(KeyEdit.of(site, values), lyricMeasurement)) {
            case FITS -> ValidationResult.valid();
            case EDITED_LINE_FULL -> refusal(editedLineFull());
            case OTHER_LINE_FULL -> refusal(new LocalizedMessage(Strings.ERROR_LINE_FULL_KEY_CHANGE));
            case ACCIDENTALS_FULL -> refusal(new LocalizedMessage(Strings.ERROR_LINE_FULL_OTHER_LINE));
        };
    }

    private static ValidationResult refusal(LocalizedMessage message) {
        return ValidationResult.invalid(new ValidationFailure(Strings.ALERT_TITLE_LINE_TOO_FULL, message));
    }

    private LocalizedMessage editedLineFull() {
        return switch (site) {
            case KeyChangeSite.LineKey _ -> new LocalizedMessage(Strings.ERROR_LINE_FULL_KEY_CHANGE);
            case KeyChangeSite.ExistingKeyChange _, KeyChangeSite.NewPosition _ ->
                FitRefusals.elementDoesNotFit(ElementType.Kind.KEY_CHANGE);
        };
    }

    /**
     * @param values the key the notator chose, already known to fit
     */
    @Override
    protected AfterCommit commit(Key values) {
        var edit = KeyEdit.of(site, values);

        return AfterCommit.from(site.line().getSong().edit(label(), edit::apply));
    }

    /**
     * The name of the edit in the Undo menu: "Add" when the commit gives the song a key change or a
     * line its own key, "Change" when it changes one that exists.
     */
    private OpName label() {
        return switch (site) {
            case KeyChangeSite.LineKey(var line) -> lineKeyLabel(line);
            case KeyChangeSite.ExistingKeyChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_KEY);
            case KeyChangeSite.NewPosition _ -> OpName.of(Strings.ACTION_EDIT_OP_ADD_KEY);
        };
    }

    /**
     * Read before the mutation, so it describes what the notator did, not what the line stores.
     */
    private static OpName lineKeyLabel(Line line) {
        return OpName.of(line.getKey() != null
            ? Strings.ACTION_EDIT_OP_CHANGE_KEY
            : Strings.ACTION_EDIT_OP_ADD_KEY);
    }
}
