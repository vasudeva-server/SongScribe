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

import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.JLabel;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.ValueProperty;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginPosition;
import songscribe.dom.Ss;
import songscribe.message.MessageCenter;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.Columns;
import songscribe.ui.component.EntryRule;
import songscribe.ui.component.LengthTextField;

/**
 * The controls of one margin.
 *
 * <p>An accepted text with which the focus leaves the field becomes the committed margin, and the field
 * shows it in the unit of the dialog. A refused text stays in the field, and the committed margin stays
 * as it was.
 */
final class MarginField {

    /** What a page with the margin in it must meet. */
    @FunctionalInterface
    interface PageRule {

        /** @return {@code null} when the page may have the margin */
        @Nullable ValidationFailure refusalOf(MarginPosition position, Ss margin);
    }

    /** What every margin field of one dialog obeys. */
    record Rules(DisplayLength display, PageRule page) {}

    /** Accepts a margin that is at least its least value and that the page may have. */
    private final class FieldRule implements EntryRule {

        @Override
        public boolean acceptsInput(String text) {
            return acceptedMargin(text) != null;
        }

        @Override
        public Strings.PlainKey alertTitleKey() {
            return Strings.ALERT_TITLE_PAGE_SETUP;
        }

        @Override
        public LocalizedMessage alertMessage(String refused) {
            var current = entry.get();
            var margin = current.marginOf(refused);
            var failure = margin == null ? null : rules.page().refusalOf(current.position(), margin);

            return failure == null ? current.alertMessage(refused) : failure.message();
        }
    }

    private static final Columns COLUMNS = new Columns(7);

    private final JLabel nameLabel = new JLabel();
    private final Rules rules;
    private final ValueProperty<MarginEntry> entry;
    private final LengthTextField field;

    MarginField(MessageCenter messageCenter, Rules rules, MarginPosition position) {
        this.rules = rules;
        entry = new ValueProperty<>(new MarginEntry(
            position, MarginMirroring.NONE, MarginLimits.least(position), rules.display()));
        var fieldRule = new FieldRule();
        field = new LengthTextField(messageCenter, COLUMNS, () -> fieldRule);
        field.addFocusListener(new FocusAdapter() {

            @Override
            public void focusLost(FocusEvent event) {
                var accepted = acceptedMargin(field.getText());

                // A refused text stays, so that the user can correct it.
                if (accepted != null) {
                    populate(accepted);
                }
            }
        });

        nameLabel.setLabelFor(field);
        nameLabel.setText(entry.get().labelText());
        field.setText(entry.get().shownText());
    }

    JLabel nameLabel() {
        return nameLabel;
    }

    LengthTextField field() {
        return field;
    }

    private @Nullable Ss acceptedMargin(String text) {
        var current = entry.get();
        var margin = current.marginOf(text);

        return margin != null && rules.page().refusalOf(current.position(), margin) == null ? margin : null;
    }

    /**
     * @return the margin of the last population, or of the last accepted text with which the focus left
     *     the field. A computed value that reads this follows it
     */
    Ss committedMargin() {
        return entry.get().populated();
    }

    /**
     * The verifier of the field does not stop every way to use another control, because an accessibility
     * client such as VoiceOver clicks a button through {@code AbstractButton.doClick}, which asks for no
     * focus. A value is thus needed also while the field refuses the text.
     *
     * @return the margin that the text says, which can be one that the page may not have, or the
     *     committed margin while the text is no length or is below the least value
     */
    Ss margin() {
        var typed = entry.get().marginOf(field.getText());

        return typed != null ? typed : committedMargin();
    }

    /** Keeps the text when {@code margin} is the committed margin. */
    void replaceCommitted(Ss margin) {
        if (!margin.equals(committedMargin())) {
            populate(margin);
        }
    }

    /**
     * @param margin at least the least value of the margin
     */
    void populate(Ss margin) {
        entry.set(entry.get().withPopulated(margin));
        field.setText(entry.get().shownText());
    }

    /** Changes only what the label and the alert call the margin. The text and the margin stay. */
    void setMirroring(MarginMirroring mirroring) {
        entry.set(entry.get().withMirroring(mirroring));
        nameLabel.setText(entry.get().labelText());
    }
}
