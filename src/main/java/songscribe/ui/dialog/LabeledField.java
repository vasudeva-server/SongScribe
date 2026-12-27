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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

import songscribe.ui.FlatLafKey;

/** A field of a form together with its label. */
public final class LabeledField extends JPanel {

    private LabeledField() {
        setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    public static LabeledField stacked(String labelText, JComponent field) {
        var label = new JLabel(labelText);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        var indent = FlatLafKey.DIALOG_LABEL_INDENT.get();
        label.setBorder(BorderFactory.createEmptyBorder(0, indent, 0, 0));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Stacked in a panel of its own, because the layout manager of the container that takes
        // the row is the caller's choice, and only a BoxLayout stacks bare children.
        var row = new LabeledField();
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.add(label);
        row.add(field);

        return row;
    }

    public static LabeledField beside(String labelText, JComponent field) {
        return beside(new JLabel(labelText), field);
    }

    /**
     * Takes a label that is already built, so that the caller can column-align it before it is
     * laid out.
     */
    public static LabeledField beside(JLabel label, JComponent field) {
        var row = new LabeledField();
        row.setLayout(
            new FlowLayout(FlowLayout.LEFT, FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get(), 0)
        );
        row.setBorder(BorderFactory.createEmptyBorder());

        label.setLabelFor(field);
        row.add(label);
        row.add(field);

        return row;
    }

    /**
     * A row whose field takes the width that the label leaves. For a field taller than one row,
     * use {@link #scrolled} instead.
     *
     * @param label the row's label, already aligned or width-matched by the caller
     */
    public static LabeledField filled(JLabel label, JComponent field) {
        label.setLabelFor(field);
        return filledRow(label, field);
    }

    /**
     * As {@link #filled}, with the field in a scroll pane. A pass that also writes the label's
     * geometry must run after this.
     *
     * @param label the row's label, already aligned or width-matched by the caller
     */
    public static LabeledField scrolled(JLabel label, JComponent field) {
        var scroll = new JScrollPane(field);

        // BorderLayout.WEST stretches a label to the full height of the field beside it,
        // which would center the text against the middle of a multi-row field. Top-align
        // it and nudge it down onto the first text line, past the scroll pane's border and
        // the field's own top inset.
        label.setVerticalAlignment(SwingConstants.TOP);
        label.setBorder(BorderFactory.createEmptyBorder(
            scroll.getInsets().top + field.getInsets().top, 0, 0, 0
        ));

        // The field, not the scroll pane: a viewport takes no focus and no caret.
        label.setLabelFor(field);
        return filledRow(label, scroll);
    }

    private static LabeledField filledRow(JLabel label, JComponent filler) {
        var horizontalGap = FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get();
        var row = new LabeledField();
        row.setLayout(new BorderLayout(horizontalGap, 0));

        // Carry the leading gap on the row rather than the label so the label's width
        // stays exactly the shared column width, matching the leading inset that the
        // FlowLayout of a neighboring row gives.
        row.setBorder(BorderFactory.createEmptyBorder(0, horizontalGap, 0, 0));

        row.add(label, BorderLayout.WEST);
        row.add(filler, BorderLayout.CENTER);

        return row;
    }
}
