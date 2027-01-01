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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSeparator;

import com.formdev.flatlaf.FlatClientProperties;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Property;
import songscribe.checks.TestName;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginPosition;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetupDraft;
import songscribe.dom.PaperSize;
import songscribe.dom.Ss;
import songscribe.error.RuntimeError;
import songscribe.message.MessageCenter;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.MainFrame;

/**
 * Edits the paper and the margins of the song.
 *
 * <p>The choice of another paper makes the margins legal for it at once. A text that its field refuses
 * stays in the field.
 */
@TestName("page-setup")
public class PageSetupDialog extends StandardDialog<PageSetupDraft, PageSetupDraft> {

    public static final String LETTER_RADIO = "letter-radio";
    public static final String A4_RADIO = "a4-radio";
    public static final String TOP_MARGIN_FIELD = "top-margin-field";
    public static final String BOTTOM_MARGIN_FIELD = "bottom-margin-field";
    public static final String LEFT_MARGIN_FIELD = "left-margin-field";
    public static final String RIGHT_MARGIN_FIELD = "right-margin-field";
    public static final String FACING_PAGES_CHECK = "facing-pages-check";
    public static final String FIRST_PAGE_LEFT_CHECK = "first-page-left-check";
    public static final String LINE_WIDTH_LABEL = "line-width-label";

    private final DisplayLength display;
    private final Property<PaperSize> paper;
    private final Property<Boolean> facingPages;
    private final JCheckBox firstPageLeftCheck =
        new JCheckBox(Strings.DIALOG_PAGE_SETUP_FIRST_PAGE_LEFT.get());
    private final Map<MarginPosition, MarginField> marginFields = new EnumMap<>(MarginPosition.class);

    /**
     * @param display the unit of every length that the dialog shows
     */
    public PageSetupDialog(
        MainFrame mainFrame,
        MessageCenter messageCenter,
        DialogOps<PageSetupDraft, PageSetupDraft> ops,
        DisplayLength display
    ) {
        super(mainFrame, Strings.DIALOG_PAGE_SETUP_TITLE.get(), ops);
        this.display = display;

        var letterRadio = new JRadioButton(Strings.LABEL_PREFS_PAGE_SIZE_LETTER.get());
        letterRadio.setName(LETTER_RADIO);
        var a4Radio = new JRadioButton(Strings.LABEL_PREFS_PAGE_SIZE_A4.get());
        a4Radio.setName(A4_RADIO);
        paper = Controls.radioGroup(PaperSize.class, size -> switch (size) {
            case LETTER -> letterRadio;
            case A4 -> a4Radio;
        });
        // A radio group must have a selection before the first read.
        paper.set(PaperSize.LETTER);

        var rules = new MarginField.Rules(display, this::pageRefusalOf);

        for (var position : MarginPosition.values()) {
            var marginField = new MarginField(messageCenter, rules, position);
            marginField.field().setName(fieldName(position));
            marginFields.put(position, marginField);
        }

        var facingPagesCheck = new JCheckBox(Strings.DIALOG_PAGE_SETUP_FACING_PAGES.get());
        facingPagesCheck.setName(FACING_PAGES_CHECK);
        facingPages = Controls.selected(facingPagesCheck);
        firstPageLeftCheck.setName(FIRST_PAGE_LEFT_CHECK);

        var lineWidthLabel = new JLabel();
        lineWidthLabel.setName(LINE_WIDTH_LABEL);

        bindings().bind(Widgets.enabled(firstPageLeftCheck), facingPages);
        bindings().onNotify(facingPages, this::facingPagesChanged);
        bindings().onNotify(paper, this::paperChanged);
        bindings().bind(Widgets.labelText(lineWidthLabel), bindings().computed(this::lineWidthText));

        var paperSection = new TitledSection(Strings.DIALOG_PAGE_SETUP_PAPER_SIZE.get());
        paperSection.add(paperRow(letterRadio, Strings.DIALOG_PAGE_SETUP_DIMENSIONS_LETTER));
        paperSection.add(Gap.NORMAL.vertical());
        paperSection.add(paperRow(a4Radio, Strings.DIALOG_PAGE_SETUP_DIMENSIONS_A4));

        var marginsSection = new TitledSection(Strings.DIALOG_PAGE_SETUP_MARGINS.get());
        marginsSection.add(marginGrid());
        marginsSection.add(Gap.LARGE.vertical());
        marginsSection.add(facingPagesCheck);
        marginsSection.add(Gap.NORMAL.vertical());
        marginsSection.add(firstPageLeftCheck);
        marginsSection.add(Gap.LARGE.vertical());
        var separator = new JSeparator();
        separator.setAlignmentX(Component.LEFT_ALIGNMENT);
        marginsSection.add(separator);
        marginsSection.add(Gap.LARGE.vertical());
        lineWidthLabel.setBorder(LabeledField.leadingGap());
        marginsSection.add(lineWidthLabel);

        var content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.add(paperSection);
        content.add(TitledSection.gap());
        content.add(marginsSection);

        contentPanel.add(BorderLayout.CENTER, content);
    }

    @Override
    protected void populate(PageSetupDraft pageSetup) {
        var margins = pageSetup.margins();
        var mirroring = pageSetup.mirroring();

        // The paper comes first: its choice judges the margins that the fields show, which are legal
        // before they are populated, so the opening of the dialog changes no margin.
        paper.set(pageSetup.paper());
        firstPageLeftCheck.setSelected(mirroring == MarginMirroring.FIRST_PAGE_LEFT);
        facingPages.set(mirroring != MarginMirroring.NONE);
        marginFields.forEach((position, marginField) -> marginField.populate(margins.at(position)));
    }

    @Override
    protected PageSetupDraft gather() {
        return new PageSetupDraft(paper.get(), shownMargins(), mirroring());
    }

    private static String fieldName(MarginPosition position) {
        return switch (position) {
            case TOP -> TOP_MARGIN_FIELD;
            case BOTTOM -> BOTTOM_MARGIN_FIELD;
            case LEFT -> LEFT_MARGIN_FIELD;
            case RIGHT -> RIGHT_MARGIN_FIELD;
        };
    }

    private MarginField marginField(MarginPosition position) {
        var marginField = marginFields.get(position);

        if (marginField == null) {
            throw RuntimeError.exit("no margin field for " + position);
        }

        return marginField;
    }

    private static JPanel paperRow(JRadioButton radio, Strings.PlainKey dimensions) {
        var dimensionsLabel = new JLabel(dimensions.get());
        dimensionsLabel.putClientProperty(FlatClientProperties.STYLE_CLASS, "small");
        dimensionsLabel.putClientProperty(FlatClientProperties.STYLE, "foreground: $Label.disabledForeground");

        var row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.add(radio);
        row.add(Gap.LARGE.horizontal());
        row.add(dimensionsLabel);

        return row;
    }

    /**
     * Each name is below its field, which is wider than every name, so that a change of the names moves
     * nothing.
     */
    private JPanel marginGrid() {
        var grid = new JPanel(new GridBagLayout());
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        grid.setBorder(LabeledField.leadingGap());

        var rows = new MarginPosition[][] {
            {MarginPosition.TOP, MarginPosition.BOTTOM}, {MarginPosition.LEFT, MarginPosition.RIGHT}};
        var constraints = new GridBagConstraints();
        var columnGap = Gap.LARGE.horizontalSize();

        for (var i = 0; i < rows.length; i++) {
            constraints.insets = new Insets(i == 0 ? 0 : Gap.LARGE.verticalSize(), 0, 0, columnGap);
            constraints.gridy = 2 * i;

            for (var position : rows[i]) {
                grid.add(marginField(position).field(), constraints);
            }

            constraints.insets = new Insets(0, 0, 0, columnGap);
            constraints.gridy++;

            for (var position : rows[i]) {
                grid.add(marginField(position).nameLabel(), constraints);
            }
        }

        // Takes the spare width, so that the columns stay at the left of the section.
        constraints.weightx = 1;
        grid.add(Box.createHorizontalGlue(), constraints);

        return grid;
    }

    private PageMargins shownMargins() {
        return PageMargins.of(position -> marginField(position).margin());
    }

    private MarginMirroring mirroring() {
        if (!facingPages.get()) {
            return MarginMirroring.NONE;
        }

        return firstPageLeftCheck.isSelected()
            ? MarginMirroring.FIRST_PAGE_LEFT
            : MarginMirroring.FIRST_PAGE_RIGHT;
    }

    private void facingPagesChanged() {
        var mirroring = mirroring();
        marginFields.values().forEach(marginField -> marginField.setMirroring(mirroring));
    }

    private void paperChanged() {
        var legal = MarginLimits.legal(paper.get(), shownMargins());
        marginFields.forEach((position, marginField) -> marginField.replaceCommitted(legal.at(position)));
    }

    private PageMargins committedMargins() {
        return PageMargins.of(position -> marginField(position).committedMargin());
    }

    /**
     * Judges the margin with the committed margins of the other fields and not with their texts, because
     * a refused text in another field would otherwise hold the focus in this one, where the user cannot
     * correct it.
     */
    private @Nullable ValidationFailure pageRefusalOf(MarginPosition position, Ss margin) {
        return PageSetupController.refusalOf(paper.get(), committedMargins().with(position, margin), display);
    }

    private String lineWidthText() {
        var width = committedMargins().widthLeftOn(paper.get());

        return Strings.DIALOG_PAGE_SETUP_LINE_WIDTH.format(display.inUnit(width), display.unitName());
    }
}
