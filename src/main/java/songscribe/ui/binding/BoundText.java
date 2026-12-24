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
package songscribe.ui.binding;

import java.util.function.Consumer;
import javax.swing.text.JTextComponent;

import org.jspecify.annotations.Nullable;

import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;

/**
 * The one property over a text control, and the route that a stray {@code setText} on that
 * control takes into it.
 *
 * <p>It is kept as a client property of the control, not in a field:
 * {@code JTextField}'s own constructor calls {@code setText}, which reaches the override before
 * any subclass field initializer has run, and an absent client property is exactly the "not
 * bound yet" answer the override needs.
 *
 * <p><b>Threading:</b> EDT-only, like everything in this package.
 */
public final class BoundText {

    /** Its value is a {@link BoundText}; nothing outside this class may write it. */
    private static final String BOUND_TEXT_KEY = "songscribe.ui.binding.BoundText";

    private final JTextComponent field;
    private final ViewProperty<String> property;

    private boolean applying = false;

    private BoundText(JTextComponent field, WriteNotification writeNotification) {
        this.field = field;
        property = new ViewProperty<>(field::getText, this::write, writeNotification);
    }

    /** Called once for a field: a field has at most one property, because a stray write is routed into one only. */
    static BoundText associate(JTextComponent field, WriteNotification writeNotification) {
        var boundText = new BoundText(field, writeNotification);
        field.putClientProperty(BOUND_TEXT_KEY, boundText);

        return boundText;
    }

    ViewProperty<String> property() {
        return property;
    }

    /** Writes the control and not the property, so the property does not notify for the write itself. */
    void write(String text) {
        applying = true;

        try {
            field.setText(text);
        } finally {
            applying = false;
        }
    }

    /**
     * The whole body of the {@code setText} override of a {@link RoutesTextWrites} control. The
     * text reaches the document exactly once, through the property when the control has one.
     *
     * @param text {@code null} to empty the control
     * @param documentWrite the {@code super.setText} of the control
     */
    public static void setText(JTextComponent field, @Nullable String text, Consumer<String> documentWrite) {
        var written = text == null ? "" : text;
        var boundText = (@Nullable BoundText) field.getClientProperty(BOUND_TEXT_KEY);

        if (boundText == null || boundText.applying) {
            documentWrite.accept(written);
        } else {
            boundText.property.set(written);
        }
    }
}
