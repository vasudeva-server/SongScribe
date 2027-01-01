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
import javax.swing.border.Border;

import songscribe.ui.FlatLafKey;

/** A field of a form together with its label. */
public final class LabeledField extends JPanel {

    /** Implemented by a pane when the label describes a control inside the pane. */
    public interface Composite {

        JComponent labeledControl();
    }

    private LabeledField(JLabel label, JComponent control) {
        setAlignmentX(Component.LEFT_ALIGNMENT);
        label.setLabelFor(control);
    }

    public static LabeledField stacked(String labelText, JComponent field) {
        var label = new JLabel(labelText);
        var row = new LabeledField(label, field);
        row.stack(label, field);

        return row;
    }

    public static <P extends JComponent & Composite> LabeledField stackedComposite(String labelText, P pane) {
        var label = new JLabel(labelText);
        var row = new LabeledField(label, pane.labeledControl());
        row.stack(label, pane);

        return row;
    }

    private void stack(JLabel label, JComponent content) {
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        var indent = FlatLafKey.DIALOG_LABEL_INDENT.get();
        label.setBorder(BorderFactory.createEmptyBorder(0, indent, 0, 0));
        content.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Stacked in a panel of its own, because the layout manager of the container that takes
        // the row is the caller's choice, and only a BoxLayout stacks bare children.
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        add(label);
        add(content);
    }

    public static LabeledField beside(String labelText, JComponent field) {
        return beside(new JLabel(labelText), field);
    }

    public static LabeledField beside(JLabel label, JComponent field) {
        var row = new LabeledField(label, field);
        row.setLayout(
            new FlowLayout(FlowLayout.LEFT, FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get(), 0)
        );
        row.setBorder(BorderFactory.createEmptyBorder());

        row.add(label);
        row.add(field);

        return row;
    }

    /**
     * For a field one line high, which takes the width that the label leaves. A taller field
     * would have the label at its middle: use {@link #scrolled}.
     */
    public static LabeledField filled(JLabel label, JComponent field) {
        var row = new LabeledField(label, field);
        row.fill(label, field);

        return row;
    }

    /**
     * For a field taller than one line, which takes the width that the label leaves.
     *
     * @param label its border and vertical alignment are replaced, to put the text level with the
     *              first line of the field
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
        var row = new LabeledField(label, field);
        row.fill(label, scroll);

        return row;
    }

    private void fill(JLabel label, JComponent filler) {
        var horizontalGap = FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get();
        setLayout(new BorderLayout(horizontalGap, 0));

        // Carry the leading gap on the row rather than the label so the label's width
        // stays exactly the shared column width, matching the leading inset that the
        // FlowLayout of a neighboring row gives.
        setBorder(leadingGap());

        add(label, BorderLayout.WEST);
        add(filler, BorderLayout.CENTER);
    }

    /** For a row that is not a labeled field, so that its text lines up with the labels of those that are. */
    static Border leadingGap() {
        return BorderFactory.createEmptyBorder(0, FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get(), 0, 0);
    }
}
