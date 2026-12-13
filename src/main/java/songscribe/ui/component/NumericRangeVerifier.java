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

import songscribe.Strings;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;

/**
 * Keeps focus in a text field while its text is outside a {@link NumericRange}, and warns the
 * user why.
 *
 * <p>A button that takes focus — OK, say — does not fire while the text is outside the range.
 * {@link songscribe.ui.dialog.StandardDialog} exempts Cancel and Remove; a dismissing button
 * outside that family must exempt itself.
 */
final class NumericRangeVerifier extends InputVerifier {

    private final JTextComponent field;
    private final Supplier<NumericRange> range;

    private NumericRangeVerifier(JTextComponent field, Supplier<NumericRange> range) {
        this.field = field;
        this.range = range;
    }

    static NumericRangeVerifier install(JTextComponent field, Supplier<NumericRange> range) {
        var verifier = new NumericRangeVerifier(field, range);
        field.setInputVerifier(verifier);

        return verifier;
    }

    @Override
    public boolean verify(JComponent input) {
        return range.get().acceptsInput(field.getText());
    }

    @Override
    public boolean shouldYieldFocus(JComponent source, JComponent target) {
        return acceptsOrWarns();
    }

    /** Warns the user when the text is outside the range. */
    boolean acceptsOrWarns() {
        if (verify(field)) {
            return true;
        }

        var bounds = range.get().bounds();
        OptionDialogs.showWarningMessage(
            field,
            Strings.ALERT_TITLE_NUMBER_OUT_OF_RANGE,
            LocalizedMessage.of(Strings.ALERT_NUMBER_OUT_OF_RANGE, bounds.min(), bounds.max())
        );
        return false;
    }
}
