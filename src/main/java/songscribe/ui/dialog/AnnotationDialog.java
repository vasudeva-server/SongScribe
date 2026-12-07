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
import java.util.EnumMap;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Property;
import songscribe.checks.TestName;
import songscribe.dom.Annotation;
import songscribe.dom.Direction;
import songscribe.ui.FlatLafKey;
import songscribe.ui.FlatLafProps;
import songscribe.ui.binding.Controls;
import songscribe.ui.component.MainFrame;

/**
 * Edits the annotation on an element.
 *
 * <p><strong>The text is never blank.</strong> This dialog is where that is enforced; Remove,
 * not emptying a field, deletes an annotation.
 */
@TestName("annotation")
public class AnnotationDialog extends AttachmentDialog<Annotation> {

    public static final String ALIGN_LEFT_RADIO = "align-left-radio";
    public static final String ALIGN_RIGHT_RADIO = "align-right-radio";
    public static final String BELOW_STAFF_RADIO = "below-staff-radio";
    public static final String TEXT_COMBO = "text-combo";

    private static final String DEFAULT_ANNOTATION = "Fine";
    private static final String ANNOTATION_FILE = "annotations";

    private final Property<String> text;
    private final Property<Annotation.Alignment> alignment;
    private final Property<Direction> placement;

    public AnnotationDialog(MainFrame mainFrame, DialogOps<? extends @Nullable Annotation, Annotation> ops) {
        super(mainFrame, Strings.get(Strings.DIALOG_ANNOTATION_TITLE), ops);

        var annotationCombo = new OtherValueComboBox(
            new OtherValuePrompt(
                Strings.get(Strings.DIALOG_ANNOTATION_TITLE),
                Strings.get(Strings.LABEL_ANNOTATION_OTHER_PROMPT)
            ),
            OtherValueComboBox.EmptyChoice.WITHHELD,
            List.of(ANNOTATION_FILE)
        );
        annotationCombo.setName(TEXT_COMBO);
        text = Controls.item(annotationCombo);

        var alignmentButtons = new EnumMap<Annotation.Alignment, AbstractButton>(Annotation.Alignment.class);
        var leftRadio = new JRadioButton(Strings.get(Strings.LABEL_ALIGN_LEFT));
        leftRadio.setName(ALIGN_LEFT_RADIO);
        alignmentButtons.put(Annotation.Alignment.LEFT, leftRadio);
        var centerRadio = new JRadioButton(Strings.get(Strings.LABEL_ALIGN_CENTER));
        alignmentButtons.put(Annotation.Alignment.CENTER, centerRadio);
        var rightRadio = new JRadioButton(Strings.get(Strings.LABEL_ALIGN_RIGHT));
        rightRadio.setName(ALIGN_RIGHT_RADIO);
        alignmentButtons.put(Annotation.Alignment.RIGHT, rightRadio);
        alignment = Controls.radioGroup(alignmentButtons);

        var placementButtons = new EnumMap<Direction, AbstractButton>(Direction.class);
        var aboveRadio = new JRadioButton(Strings.get(Strings.DIALOG_ANNOTATION_ABOVE_STAFF));
        placementButtons.put(Direction.UP, aboveRadio);
        var belowRadio = new JRadioButton(Strings.get(Strings.DIALOG_ANNOTATION_BELOW_STAFF));
        belowRadio.setName(BELOW_STAFF_RADIO);
        placementButtons.put(Direction.DOWN, belowRadio);
        placement = Controls.radioGroup(placementButtons);

        var alignmentSection = new TitledSection(Strings.get(Strings.DIALOG_ANNOTATION_ALIGNMENT));
        alignmentSection.add(leftRadio);
        addSeparator(alignmentSection);
        alignmentSection.add(centerRadio);
        addSeparator(alignmentSection);
        alignmentSection.add(rightRadio);

        var verticalSection = new TitledSection(Strings.get(Strings.DIALOG_ANNOTATION_VERTICAL));
        verticalSection.add(aboveRadio);
        addSeparator(verticalSection);
        verticalSection.add(belowRadio);

        alignmentSection.setAlignmentY(Component.TOP_ALIGNMENT);
        verticalSection.setAlignmentY(Component.TOP_ALIGNMENT);

        var sectionRow = new JPanel();
        sectionRow.setLayout(new BoxLayout(sectionRow, BoxLayout.X_AXIS));
        sectionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        sectionRow.add(alignmentSection);
        sectionRow.add(Box.createHorizontalStrut(
            FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP)));
        sectionRow.add(verticalSection);

        var annotationLabel = new JLabel(Strings.get(Strings.LABEL_ANNOTATION));
        annotationLabel.setLabelFor(annotationCombo);
        var annotationRow = new JPanel(new FlowLayout(
            FlowLayout.LEFT,
            FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP),
            0
        ));
        annotationRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        annotationRow.add(annotationLabel);
        annotationRow.add(annotationCombo);

        var content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.add(annotationRow);
        content.add(Box.createVerticalStrut(
            FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_VERTICAL_EXTRA_GAP)));
        content.add(sectionRow);

        contentPanel.add(BorderLayout.CENTER, content);
    }

    @Override
    protected void populateControls(@Nullable Annotation existingChange) {
        var annotation = existingChange != null ? existingChange : new Annotation(DEFAULT_ANNOTATION);

        text.set(annotation.text());
        alignment.set(annotation.alignment());
        placement.set(annotation.placement());
    }

    /**
     * Where it sits is the attachment's, so an edit here cannot move it — see {@link Annotation}.
     */
    @Override
    protected Annotation gather() {
        return new Annotation(text.get(), alignment.get(), placement.get());
    }
}
