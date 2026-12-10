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
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.EnumMap;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Property;
import songscribe.checks.TestName;
import songscribe.dom.Annotation;
import songscribe.dom.Direction;
import songscribe.ui.FlatLafKey;
import songscribe.ui.FlatLafProps;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.component.ChevronMenuButton;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.NonBlankTextArea;

/**
 * Edits the annotation on an element.
 *
 * <p><strong>The text is never blank.</strong> This dialog is where that is enforced; Remove,
 * not emptying a field, deletes an annotation.
 *
 * <p>An annotation placed {@link Direction#UP} has one line, so the text area shows one row and
 * holds one line while that placement is chosen. An {@link AnnotationDraft} keeps the lines that
 * the {@code UP} placement hides, so a switch back to {@link Direction#DOWN} shows them again.
 */
@TestName("annotation")
public class AnnotationDialog extends AttachmentDialog<Annotation> {

    public static final String ALIGN_LEFT_RADIO = "align-left-radio";
    public static final String ALIGN_RIGHT_RADIO = "align-right-radio";
    public static final String BELOW_STAFF_RADIO = "below-staff-radio";
    public static final String TEXT_AREA = "text-area";
    public static final String PRESETS_BUTTON = "presets-button";

    private static final String DEFAULT_ANNOTATION = "Fine";
    private static final String ANNOTATION_FILE = "annotations";
    private static final int DOWN_ROWS = 3;
    private static final int UP_ROWS = 1;
    private static final int TEXT_COLUMNS = 24;
    private static final String ACCEPT_ACTION_KEY = "annotation-accept";
    private static final KeyStroke ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);

    private final NonBlankTextArea textArea = new NonBlankTextArea(DOWN_ROWS, TEXT_COLUMNS);
    private final Property<String> text;
    private final Property<Annotation.Alignment> alignment;
    private final Property<Direction> placement;

    private AnnotationDraft draft = AnnotationDraft.of(DEFAULT_ANNOTATION, Annotation.DEFAULT_PLACEMENT);

    public AnnotationDialog(MainFrame mainFrame, DialogOps<? extends @Nullable Annotation, Annotation> ops) {
        super(mainFrame, Strings.get(Strings.DIALOG_ANNOTATION_TITLE), ops);

        textArea.setName(TEXT_AREA);
        text = Controls.text(textArea, Timing.WHILE_TYPING);
        ((AbstractDocument) textArea.getDocument()).setDocumentFilter(new SingleLineWhileUpFilter());

        var presetsButton = new ChevronMenuButton(ConfValues.read(ANNOTATION_FILE), this::applyPreset);
        presetsButton.setName(PRESETS_BUTTON);
        presetsButton.setToolTipText(Strings.get(Strings.TOOLTIP_ANNOTATION_PRESETS));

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

        requireValid(bindings().computed(() -> Annotation.hasText(text.get())));
        bindings().onNotify(placement, this::placementChanged);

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
        annotationLabel.setLabelFor(textArea);
        var annotationRow = new JPanel(new BorderLayout(
            FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP),
            0
        ));
        annotationRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        annotationRow.add(BorderLayout.WEST, alignedToTop(annotationLabel));
        annotationRow.add(BorderLayout.CENTER, new JScrollPane(textArea));
        annotationRow.add(BorderLayout.EAST, alignedToTop(presetsButton));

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
        var annotation = existingChange != null
            ? existingChange
            : Annotation.of(DEFAULT_ANNOTATION);

        draft = AnnotationDraft.of(annotation.text(), annotation.placement());
        showDraft();
        applyPlacement();
        alignment.set(annotation.alignment());
        placement.set(annotation.placement());
    }

    /**
     * Where it sits is the attachment's, so an edit here cannot move it — see {@link Annotation}.
     */
    @Override
    protected Annotation gather() {
        return Annotation.of(draft.withEdit(text.get()).savedText(), alignment.get(), placement.get());
    }

    private static JPanel alignedToTop(JComponent component) {
        var column = new JPanel(new BorderLayout());
        column.add(BorderLayout.NORTH, component);

        return column;
    }

    private void placementChanged() {
        draft = draft.withEdit(text.get()).withPlacement(placement.get());
        showDraft();
        applyPlacement();
    }

    private void applyPreset(String preset) {
        draft = draft.withPreset(preset);
        showDraft();
    }

    private void showDraft() {
        text.set(draft.shownText());
        textArea.rememberCurrentText();
    }

    /**
     * Sizes the text area for the draft's placement, and makes Enter accept the dialog while the
     * placement allows one line only.
     */
    private void applyPlacement() {
        var oneLine = draft.placement() == Direction.UP;
        textArea.setRows(oneLine ? UP_ROWS : DOWN_ROWS);

        if (oneLine) {
            textArea.getInputMap().put(ENTER, ACCEPT_ACTION_KEY);
            textArea.getActionMap().put(ACCEPT_ACTION_KEY, new AcceptAction());
        } else {
            textArea.getInputMap().remove(ENTER);
            textArea.getActionMap().remove(ACCEPT_ACTION_KEY);
        }

        repackToContent();
    }

    private final class AcceptAction extends AbstractAction {

        @Override
        public void actionPerformed(ActionEvent event) {
            var defaultButton = textArea.getRootPane().getDefaultButton();

            if (defaultButton != null) {
                defaultButton.doClick();
            }
        }
    }

    /**
     * While the draft's placement is {@link Direction#UP}, text that holds a line break goes in as
     * its first line: this covers a typed break and a paste alike.
     */
    private final class SingleLineWhileUpFilter extends DocumentFilter {

        @Override
        public void insertString(FilterBypass bypass, int offset, @Nullable String string, @Nullable AttributeSet attributes)
            throws BadLocationException {
            super.insertString(bypass, offset, singleLine(string), attributes);
        }

        @Override
        public void replace(
            FilterBypass bypass,
            int offset,
            int length,
            @Nullable String replacement,
            @Nullable AttributeSet attributes
        ) throws BadLocationException {
            super.replace(bypass, offset, length, singleLine(replacement), attributes);
        }

        private @Nullable String singleLine(@Nullable String inserted) {
            if (inserted == null || draft.placement() != Direction.UP) {
                return inserted;
            }

            var holdsLineBreak = inserted.indexOf('\n') >= 0 || inserted.indexOf('\r') >= 0;

            return holdsLineBreak ? Annotation.firstLine(inserted) : inserted;
        }
    }
}
