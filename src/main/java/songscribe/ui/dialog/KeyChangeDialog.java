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
import songscribe.binding.Property;
import songscribe.checks.TestName;
import songscribe.dom.Key;
import songscribe.ui.KeyCellRenderer;
import songscribe.ui.binding.Controls;
import songscribe.ui.component.MainFrame;

/**
 * Names the key that a change establishes. It opens on the key in effect where the change is bound.
 *
 * <p>OK stays enabled. On an untouched dialog, it closes the dialog and writes nothing.
 *
 * <p>There is no entry for "inherit the key of the previous line": {@link songscribe.dom.Line#setKey}
 * turns a key equal to the inherited one back into inheritance.
 */
@TestName("key-change")
public class KeyChangeDialog extends StandardDialog<Key, Key> {

    public static final String KEYS_COMBO = "keys-combo";

    private final Property<Key> selectedKey;

    public KeyChangeDialog(MainFrame mainFrame, DialogOps<Key, Key> ops) {
        super(mainFrame, Strings.get(Strings.DIALOG_KEY_CHANGE_TITLE), ops);

        // The fifteen keys are the whole domain and never vary by gesture, so populate() only
        // chooses within the combo's model.
        var keysCombo = KeyCellRenderer.createCombo();
        keysCombo.setName(KEYS_COMBO);
        selectedKey = Controls.selectedItem(keysCombo);

        contentPanel.add(LabeledField.stacked(Strings.get(Strings.LABEL_KEY_SELECT_PROMPT), keysCombo));
    }

    @Override
    protected void populate(Key values) {
        selectedKey.set(values);
    }

    @Override
    protected Key gather() {
        return selectedKey.get();
    }
}
