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
import javax.swing.AbstractAction;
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
import songscribe.message.MessageCenter;
import songscribe.ui.ComponentKeyBinding;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.component.ChevronMenuButton;
import songscribe.ui.component.Columns;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.NonBlankTextArea;
import songscribe.ui.component.Rows;

/**
 * Edits the annotation on an element.
 *
 * <p>An {@link Annotation} is never blank, so OK is unavailable while the text is blank; Remove,
 * not emptying the field, deletes an annotation.
 *
 * <p>While the chosen placement does not {@linkplain Annotation#allowsSeveralLines allow several
 * lines}, the text area shows one row and holds one line, and the lines it hides show again when
 * the placement allows several. Enter in the text then accepts the dialog. OK saves only the text
 * that shows, so a hidden line is not saved.
 */
@TestName("annotation")
public class AnnotationDialog extends MarkDialog<Annotation> {

    public static final String ALIGN_LEFT_RADIO = "align-left-radio";
    public static final String ALIGN_RIGHT_RADIO = "align-right-radio";
    public static final String ABOVE_STAFF_RADIO = "above-staff-radio";
    public static final String BELOW_STAFF_RADIO = "below-staff-radio";
    public static final String TEXT_AREA = "text-area";
    public static final String PRESETS_BUTTON = "presets-button";

    private static final String DEFAULT_ANNOTATION = "Fine";
    private static final int DOWN_ROWS = 3;
    private static final int UP_ROWS = 1;
    private static final Columns TEXT_COLUMNS = new Columns(24);
    private static final String ACCEPT_ACTION_KEY = "annotation-accept";
    private static final KeyStroke ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);

    private final NonBlankTextArea textArea;
    private final Property<String> text;
    private final Property<Annotation.Alignment> alignment;
    private final Property<Direction> placement;
    private final ComponentKeyBinding acceptBinding = new ComponentKeyBinding(
        ComponentKeyBinding.Scope.FOCUSED, ENTER, ACCEPT_ACTION_KEY, new AcceptAction());

    private AnnotationDraft draft = new AnnotationDraft("", Annotation.DEFAULT_PLACEMENT);

    public AnnotationDialog(
        MainFrame mainFrame,
        MessageCenter messageCenter,
        DialogOps<? extends @Nullable Annotation, Annotation> ops
    ) {
        super(mainFrame, Strings.DIALOG_ANNOTATION_TITLE.get(), ops);

        textArea = new NonBlankTextArea(messageCenter, new Rows(DOWN_ROWS), TEXT_COLUMNS);
        textArea.setName(TEXT_AREA);
        text = Controls.text(textArea, Timing.WHILE_TYPING);
        ((AbstractDocument) textArea.getDocument()).setDocumentFilter(new SingleLineWhileUpFilter());

        var presetsButton = new ChevronMenuButton(ConfList.ANNOTATIONS.read(), this::applyPreset);
        presetsButton.setName(PRESETS_BUTTON);
        presetsButton.setToolTipText(Strings.TOOLTIP_ANNOTATION_PRESETS.get());

        var leftRadio = new JRadioButton(Strings.LABEL_ALIGN_LEFT.get());
        leftRadio.setName(ALIGN_LEFT_RADIO);
        var centerRadio = new JRadioButton(Strings.LABEL_ALIGN_CENTER.get());
        var rightRadio = new JRadioButton(Strings.LABEL_ALIGN_RIGHT.get());
        rightRadio.setName(ALIGN_RIGHT_RADIO);
        alignment = Controls.radioGroup(Annotation.Alignment.class, choice -> switch (choice) {
            case LEFT -> leftRadio;
            case CENTER -> centerRadio;
            case RIGHT -> rightRadio;
        });

        var aboveRadio = new JRadioButton(Strings.DIALOG_ANNOTATION_ABOVE_STAFF.get());
        aboveRadio.setName(ABOVE_STAFF_RADIO);
        var belowRadio = new JRadioButton(Strings.DIALOG_ANNOTATION_BELOW_STAFF.get());
        belowRadio.setName(BELOW_STAFF_RADIO);
        placement = Controls.radioGroup(Direction.class, direction -> switch (direction) {
            case UP -> aboveRadio;
            case DOWN -> belowRadio;
        });

        requireValid(bindings().computed(() -> Annotation.hasText(text.get())));
        bindings().onNotify(placement, this::placementChanged);

        var alignmentSection = new TitledSection(Strings.DIALOG_ANNOTATION_ALIGNMENT.get());
        alignmentSection.add(leftRadio);
        alignmentSection.add(Gap.NORMAL.vertical());
        alignmentSection.add(centerRadio);
        alignmentSection.add(Gap.NORMAL.vertical());
        alignmentSection.add(rightRadio);

        var verticalSection = new TitledSection(Strings.DIALOG_ANNOTATION_VERTICAL.get());
        verticalSection.add(aboveRadio);
        verticalSection.add(Gap.NORMAL.vertical());
        verticalSection.add(belowRadio);

        alignmentSection.setAlignmentY(Component.TOP_ALIGNMENT);
        verticalSection.setAlignmentY(Component.TOP_ALIGNMENT);

        var sectionRow = new JPanel();
        sectionRow.setLayout(new BoxLayout(sectionRow, BoxLayout.X_AXIS));
        sectionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        sectionRow.add(alignmentSection);
        sectionRow.add(Gap.LARGE.horizontal());
        sectionRow.add(verticalSection);

        var annotationLabel = new JLabel(Strings.LABEL_ANNOTATION.get());
        annotationLabel.setLabelFor(textArea);
        var annotationRow = new JPanel(new BorderLayout(
            FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get(),
            0
        ));
        annotationRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        annotationRow.add(BorderLayout.WEST, alignedToTop(annotationLabel));
        annotationRow.add(BorderLayout.CENTER, new JScrollPane(textArea));
        annotationRow.add(BorderLayout.EAST, alignedToTop(presetsButton));

        var content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.add(annotationRow);
        content.add(Gap.LARGE.vertical());
        content.add(sectionRow);

        contentPanel.add(BorderLayout.CENTER, content);
    }

    @Override
    protected void populate(@Nullable Annotation existingChange) {
        var annotation = existingChange != null
            ? existingChange
            : Annotation.of(DEFAULT_ANNOTATION);

        draft = new AnnotationDraft(annotation.text(), annotation.placement());
        showDraft();
        applyPlacement();
        alignment.set(annotation.alignment());
        placement.set(annotation.placement());
    }

    @Override
    protected Annotation gather() {
        return Annotation.of(text.get(), alignment.get(), placement.get());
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
    }

    private void applyPlacement() {
        var oneLine = !Annotation.allowsSeveralLines(draft.placement());
        textArea.setRows(oneLine ? UP_ROWS : DOWN_ROWS);

        if (oneLine) {
            acceptBinding.bindTo(textArea);
        } else {
            acceptBinding.unbindFrom(textArea);
        }

        repackToContent();
    }

    /** Accepts the dialog from the text area. */
    private final class AcceptAction extends AbstractAction {

        @Override
        public void actionPerformed(ActionEvent event) {
            UIUtils.pressDefaultButton(textArea);
        }
    }

    /**
     * While the draft's placement allows one line, text that holds a line break goes in as its
     * first line: this covers a typed break and a paste alike.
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
            if (inserted == null || Annotation.allowsSeveralLines(draft.placement())) {
                return inserted;
            }

            return Annotation.holdsLineBreak(inserted) ? Annotation.firstLine(inserted) : inserted;
        }
    }
}
