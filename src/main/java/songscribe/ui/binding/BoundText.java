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
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import org.jspecify.annotations.Nullable;

import songscribe.binding.ObservableValue;
import songscribe.binding.ObservableView;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;

/**
 * The views of one text control, and the route that a stray {@code setText} on that control
 * takes to them.
 *
 * <p>It is kept as a client property of the control, not in a field:
 * {@code JTextField}'s own constructor calls {@code setText}, which reaches the override before
 * any subclass field initializer has run, and an absent client property is exactly the "not
 * bound yet" answer the override needs.
 */
public final class BoundText {

    private static final String BOUND_TEXT_KEY = "songscribe.ui.binding.BoundText";

    private final JTextComponent field;
    private final ObservableView<String> typedText;
    private final ViewProperty<String> property;

    private boolean applying = false;

    private BoundText(JTextComponent field) {
        this.field = field;
        typedText = new ObservableView<>(field::getText);
        property = new ViewProperty<>(field::getText, this::write, WriteNotification.FROM_WRITE);
        notifyAtUserEdits(typedText);
    }

    /** Every call for one field answers the same object. */
    static BoundText of(JTextComponent field) {
        var existing = existing(field);

        if (existing != null) {
            return existing;
        }

        var boundText = new BoundText(field);
        field.putClientProperty(BOUND_TEXT_KEY, boundText);

        return boundText;
    }

    private static @Nullable BoundText existing(JTextComponent field) {
        return (@Nullable BoundText) field.getClientProperty(BOUND_TEXT_KEY);
    }

    ObservableValue<String> typedText() {
        return typedText;
    }

    ViewProperty<String> property(Timing timing) {
        if (timing == Timing.WHILE_TYPING) {
            notifyAtUserEdits(property);
        }

        return property;
    }

    private void notifyAtUserEdits(ObservableView<String> view) {
        field.getDocument().addDocumentListener(new DocumentListener() {

            @Override
            public void insertUpdate(DocumentEvent event) {
                notifyOfUserEdit();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                notifyOfUserEdit();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                notifyOfUserEdit();
            }

            private void notifyOfUserEdit() {
                // Swing reports a setText as a removal and an insertion, and at the first of the
                // two the field is empty.
                if (!applying) {
                    view.notifyObservers();
                }
            }
        });
    }

    private void write(String text) {
        applying = true;

        try {
            field.setText(text);
        } finally {
            applying = false;
        }

        typedText.notifyObservers();
    }

    /**
     * The {@code setText} override of a {@link RoutesTextWrites} control writes the control through
     * this only, and an override in a subclass of that control writes through {@code super.setText}.
     * The text reaches the control once, and each view of the control notifies once.
     *
     * @param text {@code null} to empty the control
     * @param documentWrite the {@code super.setText} of the control
     */
    public static void setText(JTextComponent field, @Nullable String text, Consumer<String> documentWrite) {
        var written = text == null ? "" : text;
        var boundText = existing(field);

        if (boundText == null || boundText.applying) {
            documentWrite.accept(written);
        } else {
            boundText.property.set(written);
        }
    }
}
