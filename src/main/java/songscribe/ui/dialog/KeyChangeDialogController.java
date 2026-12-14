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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.KeyChangeSite;
import songscribe.dom.KeyEdit;
import songscribe.dom.Line;
import songscribe.layout.KeyEditFitCalculator;
import songscribe.layout.LyricMeasurement;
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
 * claims horizontal space on every line it re-keys, and {@link #validate} measures all of them.
 * The dialog stays open on the refused choice.
 */
public final class KeyChangeDialogController extends DialogController<Key, Key> {

    private static final Logger LOG = LoggerFactory.getLogger(KeyChangeDialogController.class);

    private final KeyChangeSite site;
    private final Line line;
    private final LyricMeasurement lyricMeasurement;

    public KeyChangeDialogController(KeyChangeSite site, LyricMeasurement lyricMeasurement) {
        this.site = site;
        line = site.line();
        this.lyricMeasurement = lyricMeasurement;
    }

    /**
     * Serves both a double-click on the header and one on the cautionary at the end of the line
     * <em>before</em> it, which depicts this line's key: the caller resolves which line it is
     * about.
     */
    public static void editLineKey(MainFrame mainFrame, Line line) {
        open(mainFrame, KeyChangeSite.lineKey(line));
    }

    /**
     * @param keyChange the key change the notator double-clicked, which must be an element of
     *                  {@code line}
     */
    public static void editKeyChange(MainFrame mainFrame, Line line, KeyChangeElement keyChange) {
        var keyChangeIndex = line.getElementIndex(keyChange);

        open(mainFrame, KeyChangeSite.existingKeyChange(line, keyChangeIndex));
    }

    /**
     * The position has already been accepted by {@link Line#canInsertKeyChangeAt}, so this is for
     * a position with no key change on it; {@link #editKeyChange} is for one that has.
     *
     * @param insertionIndex the index it will land at, an index the insertion predicate accepted
     */
    public static void addKeyChange(MainFrame mainFrame, Line line, int insertionIndex) {
        open(mainFrame, KeyChangeSite.newPosition(line, insertionIndex));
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
     * The two refusals name different lines — see {@link #lineKeyRefusal()}.
     */
    @Override
    protected ValidationResult validate(Key values) {
        if (KeyEditFitCalculator.fits(KeyEdit.of(site, values), lyricMeasurement)) {
            return ValidationResult.valid();
        }

        var message = switch (site.binding()) {
            case LINE_KEY -> lineKeyRefusal();
            case EXISTING_KEY_CHANGE, NEW_POSITION -> midLineKeyRefusal();
        };

        return ValidationResult.invalid(new ValidationFailure(Strings.ALERT_TITLE_LINE_TOO_FULL, message));
    }

    /**
     * @param values the key the notator chose, already known to fit
     */
    @Override
    protected AfterCommit commit(Key values) {
        var edit = KeyEdit.of(site, values);

        return AfterCommit.of(line.getSong().edit(label(), edit::apply));
    }

    private String label() {
        return switch (site.binding()) {
            case LINE_KEY -> lineKeyLabel();
            case EXISTING_KEY_CHANGE -> Strings.get(Strings.ACTION_EDIT_OP_CHANGE_KEY);
            case NEW_POSITION -> Strings.get(Strings.ACTION_EDIT_OP_ADD_KEY);
        };
    }

    /**
     * Read before the mutation, so it describes what the notator did, not what the line stores.
     */
    private String lineKeyLabel() {
        return Strings.get(line.getKey() != null
            ? Strings.ACTION_EDIT_OP_CHANGE_KEY
            : Strings.ACTION_EDIT_OP_ADD_KEY);
    }

    /**
     * <b>Deliberately does not say "this line"</b>: the refusal can be for a line the notator did
     * not click, such as the previous line's cautionary or a line down the inheritance chain.
     */
    private static LocalizedMessage lineKeyRefusal() {
        return new LocalizedMessage(Strings.ERROR_LINE_FULL_KEY_CHANGE);
    }

    /**
     * A mid-line key change occupies a column on the line the notator is looking at, so the
     * message says "this line" and names what did not fit.
     */
    private static LocalizedMessage midLineKeyRefusal() {
        return new LocalizedMessage(
            Strings.ERROR_LINE_FULL_ELEMENT,
            List.of(new LocalizedMessage(ElementType.Kind.KEY_CHANGE.labelKey())));
    }
}
