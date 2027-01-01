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

import java.util.function.Supplier;
import javax.swing.InputVerifier;
import javax.swing.JComponent;
import javax.swing.text.JTextComponent;

import songscribe.ui.OptionDialogs;

/**
 * Keeps focus in a text field while its {@link EntryRule} refuses the text, and warns the user why.
 *
 * <p>A button that takes focus — OK, say — does not fire while the text is refused.
 * {@link songscribe.ui.dialog.StandardDialog} exempts Cancel and Remove; a dismissing button
 * outside that family must exempt itself.
 */
final class EntryVerifier extends InputVerifier {

    private final JTextComponent field;
    private final Supplier<? extends EntryRule> rule;

    private EntryVerifier(JTextComponent field, Supplier<? extends EntryRule> rule) {
        this.field = field;
        this.rule = rule;
    }

    static EntryVerifier install(JTextComponent field, Supplier<? extends EntryRule> rule) {
        var verifier = new EntryVerifier(field, rule);
        field.setInputVerifier(verifier);

        return verifier;
    }

    @Override
    public boolean verify(JComponent input) {
        return rule.get().acceptsInput(field.getText());
    }

    @Override
    public boolean shouldYieldFocus(JComponent source, JComponent target) {
        return acceptsOrWarns();
    }

    boolean acceptsOrWarns() {
        var current = rule.get();
        var text = field.getText();

        if (current.acceptsInput(text)) {
            return true;
        }

        OptionDialogs.showWarningMessage(field, current.alertTitleKey(), current.alertMessage(text));
        return false;
    }
}
